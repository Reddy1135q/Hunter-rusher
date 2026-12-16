import * as crypto from "node:crypto";
import * as admin from "firebase-admin";
import { getFirestore, FieldValue, Timestamp } from "firebase-admin/firestore";
import { onRequest } from "firebase-functions/v2/https";

admin.initializeApp();

const DATABASE_ID = "ai-studio-android-codehunt-90ea6ecb-995a-4887-b99c-defa921c52c7";
const db = getFirestore(admin.app(), DATABASE_ID);

async function requireAuthUid(req: { headers: { authorization?: string } }): Promise<string> {
  const header = req.headers.authorization || "";
  if (!header.startsWith("Bearer ")) {
    throw new Error("UNAUTHENTICATED");
  }
  const token = header.slice("Bearer ".length).trim();
  const decoded = await admin.auth().verifyIdToken(token);
  return decoded.uid;
}

function hashFragments(fragments: string[]): string {
  const canonical = fragments.map((f) => f.trim()).join("|");
  return crypto.createHash("sha256").update(canonical, "utf8").digest("hex");
}

export const submitChallengeCode = onRequest(async (req, res) => {
  if (req.method !== "POST") {
    res.status(405).json({ error: "Method not allowed" });
    return;
  }

  try {
    const uid = await requireAuthUid(req);
    const { challengeId, fragments } = req.body as { challengeId?: string; fragments?: string[] };
    if (!challengeId || !Array.isArray(fragments) || fragments.length !== 12) {
      res.status(400).json({ verified: false, message: "Exactly 12 fragments and challengeId are required." });
      return;
    }

    const cleaned = fragments.map((f) => String(f).trim());
    const submittedHash = hashFragments(cleaned);

    const [challengeSnap, secretSnap, existingSubsSnap] = await Promise.all([
      db.collection("challenges").doc(challengeId).get(),
      db.collection("challengeSecrets").doc(challengeId).get(),
      db.collection("challengeSubmissions").where("uid", "==", uid).where("challengeId", "==", challengeId).get(),
    ]);

    if (!challengeSnap.exists || challengeSnap.get("status") !== "PUBLISHED") {
      res.status(404).json({ verified: false, message: "Challenge is not active." });
      return;
    }
    if (!secretSnap.exists) {
      res.status(500).json({ verified: false, message: "Secret key not configured." });
      return;
    }

    const maxAttempts = Number(challengeSnap.get("maxAttempts") || 5);
    const rewardAmount = Number(challengeSnap.get("rewardAmount") || 10);
    const endDate = challengeSnap.get("endDate") as Timestamp | undefined;
    if (endDate && endDate.toMillis() < Date.now()) {
      res.status(400).json({ verified: false, message: "Challenge has expired." });
      return;
    }

    const attemptNumber = existingSubsSnap.size + 1;
    if (attemptNumber > maxAttempts) {
      res.status(429).json({ verified: false, message: "Maximum attempts reached.", attemptsLeft: 0 });
      return;
    }

    const expectedHash = String(secretSnap.get("expectedHash") || "");
    const expectedFragments = (secretSnap.get("orderedFragments") as string[]) || [];
    const exactMatch =
      submittedHash === expectedHash &&
      expectedFragments.length === 12 &&
      cleaned.every((val, idx) => val === String(expectedFragments[idx]).trim());

    const subId = `sub_${crypto.randomBytes(8).toString("hex")}`;
    const completionId = `${uid}_${challengeId}`;
    const txId = `tx_ch_${subId}`;

    if (!exactMatch) {
      await db.collection("challengeSubmissions").doc(subId).set({
        uid,
        challengeId,
        submittedFragments: cleaned,
        submittedHash,
        status: "REJECTED",
        attemptNumber,
        rewardCredited: false,
        reviewNote: "Submitted sequence did not match.",
        submittedAt: FieldValue.serverTimestamp(),
        verifiedAt: FieldValue.serverTimestamp(),
      });
      res.status(200).json({
        verified: false,
        message: `Incorrect sequence. ${Math.max(0, maxAttempts - attemptNumber)} attempts remaining.`,
        attemptsLeft: Math.max(0, maxAttempts - attemptNumber),
      });
      return;
    }

    await db.runTransaction(async (tx) => {
      const userRef = db.collection("users").doc(uid);
      const compRef = db.collection("challengeCompletions").doc(completionId);
      const lbRef = db.collection("leaderboard").doc(uid);
      const [userSnap, compSnap, lbSnap] = await Promise.all([tx.get(userRef), tx.get(compRef), tx.get(lbRef)]);

      if (compSnap.exists) {
        throw new Error("ALREADY_COMPLETED");
      }

      const bal = Number(userSnap.get("walletBalance") || 0);
      const earned = Number(userSnap.get("totalEarned") || 0);
      const completed = Number(userSnap.get("completedChallenges") || 0) + 1;

      tx.set(db.collection("challengeSubmissions").doc(subId), {
        uid,
        challengeId,
        submittedFragments: cleaned,
        submittedHash,
        status: "VERIFIED",
        attemptNumber,
        rewardCredited: true,
        reviewNote: "Verified automatically.",
        submittedAt: FieldValue.serverTimestamp(),
        verifiedAt: FieldValue.serverTimestamp(),
      });

      tx.set(compRef, {
        uid,
        challengeId,
        rewardAmount,
        transactionId: txId,
        completedAt: FieldValue.serverTimestamp(),
      });

      tx.update(userRef, {
        walletBalance: bal + rewardAmount,
        totalEarned: earned + rewardAmount,
        completedChallenges: completed,
        updatedAt: FieldValue.serverTimestamp(),
      });

      tx.set(db.collection("walletTransactions").doc(txId), {
        uid,
        transactionType: "HIDDEN_CODE_REWARD",
        amount: rewardAmount,
        status: "COMPLETED",
        referenceId: challengeId,
        idempotencyKey: `challenge_${uid}_${challengeId}`,
        description: "Hidden Code Challenge reward",
        createdAt: FieldValue.serverTimestamp(),
      });

      const prevPoints = Number(lbSnap.get("totalPoints") || 0);
      const newPoints = prevPoints + Math.round(rewardAmount * 10);
      const badges = new Set<string>((lbSnap.get("achievements") as string[]) || []);
      if (completed >= 1) badges.add("FIRST_HUNTER");
      if (completed >= 3) badges.add("CODE_EXPLORER");
      if (completed >= 10) badges.add("MYSTERY_SOLVER");
      if (newPoints >= 250) badges.add("MASTER_DETECTIVE");

      tx.set(lbRef, {
        uid,
        displayName: userSnap.get("fullName") || "Hunter",
        completedChallenges: completed,
        totalPoints: newPoints,
        achievements: Array.from(badges),
        updatedAt: FieldValue.serverTimestamp(),
      });
    });

    res.status(200).json({
      verified: true,
      rewardAmount,
      message: `All 12 fragments verified! ₹${rewardAmount} credited to your wallet.`,
    });
  } catch (err) {
    const msg = err instanceof Error ? err.message : "Internal error";
    if (msg === "ALREADY_COMPLETED") {
      res.status(409).json({ verified: false, message: "Reward already claimed for this challenge." });
      return;
    }
    res.status(msg === "UNAUTHENTICATED" ? 401 : 500).json({ verified: false, message: msg });
  }
});

export const completeWaitAndWinSession = onRequest(async (req, res) => {
  if (req.method !== "POST") {
    res.status(405).json({ error: "Method not allowed" });
    return;
  }

  try {
    const uid = await requireAuthUid(req);
    const { sessionId } = req.body as { sessionId?: string };
    if (!sessionId) {
      res.status(400).json({ verified: false, message: "sessionId required" });
      return;
    }

    const result = await db.runTransaction(async (tx) => {
      const sessRef = db.collection("websiteSessions").doc(sessionId);
      const userRef = db.collection("users").doc(uid);
      const [sessSnap, userSnap] = await Promise.all([tx.get(sessRef), tx.get(userRef)]);

      if (!sessSnap.exists || sessSnap.get("uid") !== uid) {
        throw new Error("SESSION_NOT_FOUND");
      }
      const status = String(sessSnap.get("status"));
      if (status === "VERIFIED" || status === "REJECTED") {
        throw new Error("SESSION_FINALIZED");
      }

      const startedAt = sessSnap.get("startedAt") as Timestamp;
      const requiredSeconds = Number(sessSnap.get("durationSeconds") || 30);
      const rewardAmount = Number(sessSnap.get("rewardAmount") || 2);
      const elapsedSeconds = (Date.now() - startedAt.toMillis()) / 1000;

      if (elapsedSeconds < requiredSeconds - 1) {
        tx.update(sessRef, {
          status: "REJECTED",
          updatedAt: FieldValue.serverTimestamp(),
        });
        return { verified: false, rewardAmount: 0, message: "Server timestamp check failed: session too short." };
      }

      const txId = `tx_ww_${sessionId}`;
      const bal = Number(userSnap.get("walletBalance") || 0);
      const earned = Number(userSnap.get("totalEarned") || 0);

      tx.update(userRef, {
        walletBalance: bal + rewardAmount,
        totalEarned: earned + rewardAmount,
        updatedAt: FieldValue.serverTimestamp(),
      });
      tx.update(sessRef, {
        status: "VERIFIED",
        transactionId: txId,
        completedAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      });
      tx.set(db.collection("walletTransactions").doc(txId), {
        uid,
        transactionType: "WAIT_WIN_REWARD",
        amount: rewardAmount,
        status: "COMPLETED",
        referenceId: sessionId,
        idempotencyKey: `waitwin_${sessionId}`,
        description: `Wait & Win: ${sessSnap.get("websiteTitle")}`,
        createdAt: FieldValue.serverTimestamp(),
      });

      return {
        verified: true,
        rewardAmount,
        message: `Congratulations! You earned ₹${rewardAmount}.`,
      };
    });

    res.status(200).json(result);
  } catch (err) {
    const msg = err instanceof Error ? err.message : "Internal error";
    res.status(msg === "UNAUTHENTICATED" ? 401 : 400).json({ verified: false, message: msg });
  }
});
