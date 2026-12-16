const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";
const ADMIN_UID = "admin_uid_001";
const ADMIN_EMAIL = "rameshreddy084036@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(ms = 2000) {
  return new Date(Date.now() - ms);
}

function validUserDoc(uid, email = "user@example.com") {
  const now = pastDate(5000);
  return {
    uid,
    fullName: "Alice Hunter",
    email,
    phone: "+919876543210",
    referralCode: "HC2026AB12",
    walletBalance: 0,
    pendingBalance: 0,
    totalEarned: 0,
    totalWithdrawn: 0,
    completedChallenges: 0,
    referralCount: 0,
    accountStatus: "ACTIVE",
    createdAt: now,
    updatedAt: now,
  };
}

function sampleHints() {
  return Array.from({ length: 12 }, (_, i) => `Hint ${i + 1}: Check paragraph ${i + 1}`);
}

function sampleFragments() {
  return ["GR", "ET", "67", "DF", "KI", "BG", "PP", "Ff", "Bls", "XX", "29", "QZ"];
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("challenges").where("status", "==", "PUBLISHED").get());
  await assertFails(unauthDb.collection("challengeSecrets").doc("ch1").get());
  await assertFails(unauthDb.collection("walletTransactions").where("uid", "==", ALICE_UID).get());
});

test("User profile creation enforces zero initial balances and blocks self-crediting", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUserDoc(ALICE_UID, "alice@example.com")));

  // Tampered initial balance must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      ...validUserDoc(ALICE_UID, "alice@example.com"),
      walletBalance: 500,
    })
  );

  // User can update fullName/phone, but cannot mutate walletBalance
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      fullName: "Alice Updated",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      walletBalance: 100,
      updatedAt: pastDate(1000),
    })
  );

  // Cross-user read & list denied
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
});

test("Email spoofing test: unverified admin email is rejected", async () => {
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();

  await assertFails(
    spoofDb.collection("challengeSecrets").doc("ch1").set({
      orderedFragments: sampleFragments(),
      expectedHash: "a".repeat(64),
      createdBy: "spoof_uid",
      createdAt: pastDate(2000),
      updatedAt: pastDate(2000),
    })
  );
});

test("Admin can publish challenges and secrets; regular users cannot read challengeSecrets", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  const now = pastDate(5000);
  await assertSucceeds(
    adminDb.collection("challenges").doc("ch_001").set({
      title: "Mystery Code Hunt #001",
      description: "Find 12 fragments across two Blogger posts",
      post1Url: "https://myblog.blogspot.com/post1",
      post1Title: "Forest Trail Clues",
      post1Description: "Contains fragments 1 to 6",
      post2Url: "https://myblog.blogspot.com/post2",
      post2Title: "Cipher Vault Clues",
      post2Description: "Contains fragments 7 to 12",
      fragmentsCount: 12,
      rewardAmount: 10,
      maxAttempts: 5,
      hints: sampleHints(),
      status: "PUBLISHED",
      startDate: now,
      endDate: new Date(Date.now() + 86400000),
      createdBy: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("challengeSecrets").doc("ch_001").set({
      orderedFragments: sampleFragments(),
      expectedHash: "b".repeat(64),
      createdBy: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();

  // Regular user can query PUBLISHED challenges, cannot run unfiltered query, cannot read secrets
  await assertSucceeds(aliceDb.collection("challenges").where("status", "==", "PUBLISHED").get());
  await assertFails(aliceDb.collection("challenges").get());
  await assertFails(aliceDb.collection("challengeSecrets").doc("ch_001").get());
  await assertFails(aliceDb.collection("challengeSecrets").get());
});

test("Challenge submissions & drafts enforce pending status and owner isolation", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const now = pastDate(5000);
    await db.collection("challenges").doc("ch_001").set({
      title: "Mystery Hunt",
      description: "Desc",
      post1Url: "https://example.com/1",
      post1Title: "Post 1",
      post1Description: "P1",
      post2Url: "https://example.com/2",
      post2Title: "Post 2",
      post2Description: "P2",
      fragmentsCount: 12,
      rewardAmount: 10,
      maxAttempts: 5,
      hints: sampleHints(),
      status: "PUBLISHED",
      startDate: now,
      endDate: new Date(Date.now() + 86400000),
      createdBy: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Save draft in user subcollection
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("challengeDrafts").doc("ch_001").set({
      challengeId: "ch_001",
      fragments: sampleFragments(),
      openedPost1: true,
      openedPost2: false,
      updatedAt: pastDate(1000),
    })
  );

  // Submit PENDING submission
  await assertSucceeds(
    aliceDb.collection("challengeSubmissions").doc("sub_1").set({
      uid: ALICE_UID,
      challengeId: "ch_001",
      submittedFragments: sampleFragments(),
      submittedHash: "c".repeat(64),
      status: "PENDING",
      attemptNumber: 1,
      rewardCredited: false,
      submittedAt: pastDate(1000),
    })
  );

  // Cannot self-verify submission
  await assertFails(
    aliceDb.collection("challengeSubmissions").doc("sub_2").set({
      uid: ALICE_UID,
      challengeId: "ch_001",
      submittedFragments: sampleFragments(),
      submittedHash: "c".repeat(64),
      status: "VERIFIED",
      attemptNumber: 1,
      rewardCredited: true,
      submittedAt: pastDate(1000),
    })
  );
});

test("Wait & Win sessions and Withdrawals enforce server verification and balance guards", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const now = pastDate(10000);
    await db.collection("users").doc(ALICE_UID).set({
      ...validUserDoc(ALICE_UID),
      walletBalance: 75,
      totalEarned: 75,
    });
    await db.collection("sponsorWebsites").doc("web_1").set({
      title: "Tech Digest",
      description: "Approved partner blog",
      websiteUrl: "https://example.org",
      durationSeconds: 30,
      rewardAmount: 2,
      dailyLimit: 5,
      status: "ACTIVE",
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Start Wait & Win session
  await assertSucceeds(
    aliceDb.collection("websiteSessions").doc("sess_1").set({
      uid: ALICE_UID,
      websiteId: "web_1",
      websiteTitle: "Tech Digest",
      durationSeconds: 30,
      rewardAmount: 2,
      startedAt: pastDate(35000),
      status: "STARTED",
      updatedAt: pastDate(35000),
    })
  );

  // Transition to PENDING_VERIFICATION
  await assertSucceeds(
    aliceDb.collection("websiteSessions").doc("sess_1").update({
      status: "PENDING_VERIFICATION",
      completedAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Cannot self-mark VERIFIED
  await assertFails(
    aliceDb.collection("websiteSessions").doc("sess_1").update({
      status: "VERIFIED",
      updatedAt: pastDate(500),
    })
  );

  // Withdrawal <= walletBalance and >= 50 succeeds
  await assertSucceeds(
    aliceDb.collection("withdrawals").doc("wd_1").set({
      uid: ALICE_UID,
      accountHolderName: "Alice Hunter",
      upiId: "alice@okaxis",
      amount: 50,
      method: "UPI",
      status: "PENDING",
      requestedAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Withdrawal exceeding balance or below ₹50 fails
  await assertFails(
    aliceDb.collection("withdrawals").doc("wd_2").set({
      uid: ALICE_UID,
      accountHolderName: "Alice Hunter",
      upiId: "alice@okaxis",
      amount: 200,
      method: "UPI",
      status: "PENDING",
      requestedAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    aliceDb.collection("withdrawals").doc("wd_3").set({
      uid: ALICE_UID,
      accountHolderName: "Alice Hunter",
      upiId: "alice@okaxis",
      amount: 20,
      method: "UPI",
      status: "PENDING",
      requestedAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Cannot write own walletTransactions
  await assertFails(
    aliceDb.collection("walletTransactions").doc("tx_1").set({
      uid: ALICE_UID,
      transactionType: "HIDDEN_CODE_REWARD",
      amount: 1000,
      status: "COMPLETED",
      referenceId: "hack",
      idempotencyKey: "hack_key",
      description: "Fake reward",
      createdAt: pastDate(1000),
    })
  );
});
