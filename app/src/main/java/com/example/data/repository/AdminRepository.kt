package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.AuditLog
import com.example.data.model.BloggerAppConfig
import com.example.data.model.Challenge
import com.example.data.model.ChallengeSecret
import com.example.data.model.ChallengeSubmission
import com.example.data.model.ReferralRecord
import com.example.data.model.SponsorWebsite
import com.example.data.model.UserProfile
import com.example.data.model.WebsiteSession
import com.example.data.model.WithdrawalRequest
import com.example.data.remote.CodeHashUtil
import com.example.data.remote.OperationType
import com.example.data.remote.UrlSafety
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException

class AdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireAdminUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Admin must be signed in.")

    fun observeAllUsers(): Flow<List<UserProfile>> =
        db.collection("users").snapshots()
            .map { it.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { logAndRethrow(it, OperationType.LIST, "users") }

    fun observeAllChallenges(): Flow<List<Challenge>> =
        db.collection("challenges").snapshots()
            .map { snap ->
                snap.toObjects(Challenge::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { logAndRethrow(it, OperationType.LIST, "challenges") }

    fun observeAllSubmissions(): Flow<List<ChallengeSubmission>> =
        db.collection("challengeSubmissions").snapshots()
            .map { snap ->
                snap.toObjects(ChallengeSubmission::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.submittedAt ?: Timestamp(0, 0) }
            }
            .catch { logAndRethrow(it, OperationType.LIST, "challengeSubmissions") }

    fun observeAllSponsors(): Flow<List<SponsorWebsite>> =
        db.collection("sponsorWebsites").snapshots()
            .map { snap ->
                snap.toObjects(SponsorWebsite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { logAndRethrow(it, OperationType.LIST, "sponsorWebsites") }

    fun observeAllSessions(): Flow<List<WebsiteSession>> =
        db.collection("websiteSessions").snapshots()
            .map { snap ->
                snap.toObjects(WebsiteSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.startedAt ?: Timestamp(0, 0) }
            }
            .catch { logAndRethrow(it, OperationType.LIST, "websiteSessions") }

    fun observeAllWithdrawals(): Flow<List<WithdrawalRequest>> =
        db.collection("withdrawals").snapshots()
            .map { snap ->
                snap.toObjects(WithdrawalRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.requestedAt ?: Timestamp(0, 0) }
            }
            .catch { logAndRethrow(it, OperationType.LIST, "withdrawals") }

    fun observeAllReferrals(): Flow<List<ReferralRecord>> =
        db.collection("referrals").snapshots()
            .map { snap ->
                snap.toObjects(ReferralRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { logAndRethrow(it, OperationType.LIST, "referrals") }

    fun observeAuditLogs(): Flow<List<AuditLog>> =
        db.collection("auditLogs").snapshots()
            .map { snap ->
                snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.timestamp ?: Timestamp(0, 0) }
            }
            .catch { logAndRethrow(it, OperationType.LIST, "auditLogs") }

    suspend fun getChallengeSecret(challengeId: String): ChallengeSecret? =
        try {
            val snap = db.collection("challengeSecrets").document(challengeId).get().await()
            if (snap.exists()) snap.toObject(ChallengeSecret::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            else null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "challengeSecrets/$challengeId")
            null
        }

    suspend fun saveChallengeWithSecret(
        existingChallengeId: String?,
        title: String,
        description: String,
        post1Title: String,
        post1Url: String,
        post1Description: String,
        post2Title: String,
        post2Url: String,
        post2Description: String,
        rewardAmount: Double,
        maxAttempts: Long,
        status: String,
        hints: List<String>,
        secretFragments: List<String>,
        durationDays: Int = 14
    ): Result<Unit> {
        val adminUid = try { requireAdminUid() } catch (e: Exception) { return Result.failure(e) }
        val challengeId = existingChallengeId ?: "ch_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        return try {
            require(title.trim().length in 3..120) { "Title must be 3–120 characters." }
            require(UrlSafety.isSafeWebUrl(post1Url) && UrlSafety.isSafeWebUrl(post2Url)) {
                "Both Blogger article URLs must be valid http(s) URLs."
            }
            require(hints.size == 12 && hints.all { it.trim().isNotEmpty() }) {
                "Provide all 12 clues."
            }
            require(secretFragments.size == 12 && secretFragments.all { it.trim().isNotEmpty() }) {
                "Provide all 12 secret code fragments."
            }

            val cleanSecrets = secretFragments.map { it.trim() }
            val cleanHints = hints.map { it.trim() }
            val expectedHash = CodeHashUtil.hashFragments(cleanSecrets)
            val nowDate = Date()
            val endDate = Date(nowDate.time + durationDays.toLong() * 86_400_000L)

            val batch = db.batch()
            val chRef = db.collection("challenges").document(challengeId)
            if (existingChallengeId == null) {
                batch.set(
                    chRef,
                    mapOf(
                        "title" to title.trim(),
                        "description" to description.trim(),
                        "post1Title" to post1Title.trim().ifEmpty { "Blogger Post 1" },
                        "post1Url" to post1Url.trim(),
                        "post1Description" to post1Description.trim(),
                        "post2Title" to post2Title.trim().ifEmpty { "Blogger Post 2" },
                        "post2Url" to post2Url.trim(),
                        "post2Description" to post2Description.trim(),
                        "fragmentsCount" to 12L,
                        "rewardAmount" to rewardAmount,
                        "maxAttempts" to maxAttempts,
                        "hints" to cleanHints,
                        "status" to status,
                        "startDate" to Timestamp(nowDate),
                        "endDate" to Timestamp(endDate),
                        "createdBy" to adminUid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    chRef,
                    mapOf(
                        "title" to title.trim(),
                        "description" to description.trim(),
                        "post1Title" to post1Title.trim().ifEmpty { "Blogger Post 1" },
                        "post1Url" to post1Url.trim(),
                        "post1Description" to post1Description.trim(),
                        "post2Title" to post2Title.trim().ifEmpty { "Blogger Post 2" },
                        "post2Url" to post2Url.trim(),
                        "post2Description" to post2Description.trim(),
                        "rewardAmount" to rewardAmount,
                        "maxAttempts" to maxAttempts,
                        "hints" to cleanHints,
                        "status" to status,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val secretRef = db.collection("challengeSecrets").document(challengeId)
            batch.set(
                secretRef,
                mapOf(
                    "orderedFragments" to cleanSecrets,
                    "expectedHash" to expectedHash,
                    "createdBy" to adminUid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            addAuditLogToBatch(batch, adminUid, "SAVE_CHALLENGE", challengeId, "Saved $status challenge: ${title.trim()}")
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "challenges/$challengeId")
            Result.failure(e)
        }
    }

    suspend fun verifyChallengeSubmission(submission: ChallengeSubmission): Result<Boolean> {
        val adminUid = try { requireAdminUid() } catch (e: Exception) { return Result.failure(e) }
        return try {
            val secretSnap = db.collection("challengeSecrets").document(submission.challengeId).get().await()
            val challengeSnap = db.collection("challenges").document(submission.challengeId).get().await()
            val secret = secretSnap.toObject(ChallengeSecret::class.java)
                ?: return Result.failure(IllegalStateException("Challenge secret not found."))
            val reward = challengeSnap.getDouble("rewardAmount") ?: 10.0

            val matches = submission.submittedHash == secret.expectedHash &&
                submission.submittedFragments.map { it.trim() } == secret.orderedFragments.map { it.trim() }

            val completionId = "${submission.uid}_${submission.challengeId}"
            val txId = "tx_ch_${submission.id}"

            db.runTransaction { tx ->
                val userRef = db.collection("users").document(submission.uid)
                val subRef = db.collection("challengeSubmissions").document(submission.id)
                val compRef = db.collection("challengeCompletions").document(completionId)
                val lbRef = db.collection("leaderboard").document(submission.uid)

                val userSnap = tx.get(userRef)
                val compSnap = tx.get(compRef)
                val subSnap = tx.get(subRef)
                val lbSnap = tx.get(lbRef)

                if (subSnap.getString("status") != "PENDING") {
                    throw IllegalStateException("Submission already processed.")
                }

                if (!matches) {
                    tx.update(
                        subRef,
                        mapOf(
                            "status" to "REJECTED",
                            "rewardCredited" to false,
                            "reviewNote" to "Submitted fragment sequence did not match secret key.",
                            "verifiedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    return@runTransaction false
                }

                if (compSnap.exists()) {
                    tx.update(
                        subRef,
                        mapOf(
                            "status" to "REJECTED",
                            "rewardCredited" to false,
                            "reviewNote" to "Reward already claimed for this challenge.",
                            "verifiedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    return@runTransaction false
                }

                val currentBal = userSnap.getDouble("walletBalance") ?: 0.0
                val currentEarned = userSnap.getDouble("totalEarned") ?: 0.0
                val currentComp = userSnap.getLong("completedChallenges") ?: 0L
                val newComp = currentComp + 1L

                tx.update(
                    userRef,
                    mapOf(
                        "walletBalance" to currentBal + reward,
                        "totalEarned" to currentEarned + reward,
                        "completedChallenges" to newComp,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    subRef,
                    mapOf(
                        "status" to "VERIFIED",
                        "rewardCredited" to true,
                        "reviewNote" to "All 12 fragments verified!",
                        "verifiedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    compRef,
                    mapOf(
                        "uid" to submission.uid,
                        "challengeId" to submission.challengeId,
                        "rewardAmount" to reward,
                        "transactionId" to txId,
                        "completedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    db.collection("walletTransactions").document(txId),
                    mapOf(
                        "uid" to submission.uid,
                        "transactionType" to "HIDDEN_CODE_REWARD",
                        "amount" to reward,
                        "status" to "COMPLETED",
                        "referenceId" to submission.challengeId,
                        "idempotencyKey" to "challenge_${submission.uid}_${submission.challengeId}",
                        "description" to "Hidden Code Challenge reward",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                val prevPoints = lbSnap.getLong("totalPoints") ?: 0L
                val newPoints = prevPoints + (reward * 10).toLong()
                val existingBadges = (lbSnap.get("achievements") as? List<*>)
                    ?.mapNotNull { it as? String }?.toMutableSet() ?: mutableSetOf()
                if (newComp >= 1) existingBadges.add("FIRST_HUNTER")
                if (newComp >= 3) existingBadges.add("CODE_EXPLORER")
                if (newComp >= 10) existingBadges.add("MYSTERY_SOLVER")
                if (newPoints >= 250) existingBadges.add("MASTER_DETECTIVE")

                tx.set(
                    lbRef,
                    mapOf(
                        "uid" to submission.uid,
                        "displayName" to (userSnap.getString("fullName") ?: "Hunter"),
                        "completedChallenges" to newComp,
                        "totalPoints" to newPoints,
                        "achievements" to existingBadges.toList(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val notifRef = db.collection("notifications").document("notif_${UUID.randomUUID().toString().replace("-", "").take(12)}")
                tx.set(
                    notifRef,
                    mapOf(
                        "uid" to submission.uid,
                        "title" to "Challenge Solved!",
                        "message" to "₹${reward.toInt()} credited to your wallet for completing the code hunt.",
                        "category" to "CHALLENGE",
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                val logRef = db.collection("auditLogs").document("log_${UUID.randomUUID().toString().replace("-", "").take(12)}")
                tx.set(
                    logRef,
                    mapOf(
                        "adminUid" to adminUid,
                        "action" to "VERIFY_CHALLENGE_SUBMISSION",
                        "targetId" to submission.id,
                        "details" to "Verified and credited ₹$reward to ${submission.uid}",
                        "timestamp" to FieldValue.serverTimestamp()
                    )
                )
                true
            }.await().let { Result.success(it) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "challengeSubmissions/${submission.id}")
            Result.failure(e)
        }
    }

    suspend fun saveSponsorWebsite(
        existingId: String?,
        title: String,
        description: String,
        websiteUrl: String,
        durationSeconds: Long,
        rewardAmount: Double,
        dailyLimit: Long,
        status: String
    ): Result<Unit> {
        val adminUid = try { requireAdminUid() } catch (e: Exception) { return Result.failure(e) }
        val id = existingId ?: "sp_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        return try {
            require(UrlSafety.isSafeWebUrl(websiteUrl)) { "Enter a valid http(s) sponsor URL." }
            val batch = db.batch()
            val ref = db.collection("sponsorWebsites").document(id)
            if (existingId == null) {
                batch.set(
                    ref,
                    mapOf(
                        "title" to title.trim(),
                        "description" to description.trim(),
                        "websiteUrl" to websiteUrl.trim(),
                        "durationSeconds" to durationSeconds,
                        "rewardAmount" to rewardAmount,
                        "dailyLimit" to dailyLimit,
                        "status" to status,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    ref,
                    mapOf(
                        "title" to title.trim(),
                        "description" to description.trim(),
                        "websiteUrl" to websiteUrl.trim(),
                        "durationSeconds" to durationSeconds,
                        "rewardAmount" to rewardAmount,
                        "dailyLimit" to dailyLimit,
                        "status" to status,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            addAuditLogToBatch(batch, adminUid, "SAVE_SPONSOR", id, "Sponsor ${title.trim()} ($status)")
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "sponsorWebsites/$id")
            Result.failure(e)
        }
    }

    suspend fun verifyOrRejectSession(session: WebsiteSession, approve: Boolean): Result<Unit> {
        val adminUid = try { requireAdminUid() } catch (e: Exception) { return Result.failure(e) }
        return try {
            val txId = "tx_ww_${session.id}"
            db.runTransaction { tx ->
                val sessRef = db.collection("websiteSessions").document(session.id)
                val userRef = db.collection("users").document(session.uid)
                val sessSnap = tx.get(sessRef)
                val userSnap = tx.get(userRef)

                if (sessSnap.getString("status") == "VERIFIED" || sessSnap.getString("status") == "REJECTED") {
                    throw IllegalStateException("Session already finalized.")
                }

                if (!approve) {
                    tx.update(
                        sessRef,
                        mapOf(
                            "status" to "REJECTED",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    return@runTransaction
                }

                val currentBal = userSnap.getDouble("walletBalance") ?: 0.0
                val currentEarned = userSnap.getDouble("totalEarned") ?: 0.0
                tx.update(
                    userRef,
                    mapOf(
                        "walletBalance" to currentBal + session.rewardAmount,
                        "totalEarned" to currentEarned + session.rewardAmount,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    sessRef,
                    mapOf(
                        "status" to "VERIFIED",
                        "transactionId" to txId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    db.collection("walletTransactions").document(txId),
                    mapOf(
                        "uid" to session.uid,
                        "transactionType" to "WAIT_WIN_REWARD",
                        "amount" to session.rewardAmount,
                        "status" to "COMPLETED",
                        "referenceId" to session.id,
                        "idempotencyKey" to "waitwin_${session.id}",
                        "description" to "Wait & Win: ${session.websiteTitle}",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                val notifRef = db.collection("notifications").document("notif_${UUID.randomUUID().toString().replace("-", "").take(12)}")
                tx.set(
                    notifRef,
                    mapOf(
                        "uid" to session.uid,
                        "title" to "Wait & Win Verified!",
                        "message" to "₹${session.rewardAmount.toInt()} session reward credited to your wallet.",
                        "category" to "REWARD",
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                val logRef = db.collection("auditLogs").document("log_${UUID.randomUUID().toString().replace("-", "").take(12)}")
                tx.set(
                    logRef,
                    mapOf(
                        "adminUid" to adminUid,
                        "action" to "VERIFY_WAIT_WIN",
                        "targetId" to session.id,
                        "details" to "Credited ₹${session.rewardAmount} to ${session.uid}",
                        "timestamp" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "websiteSessions/${session.id}")
            Result.failure(e)
        }
    }

    suspend fun processWithdrawal(
        withdrawal: WithdrawalRequest,
        newStatus: String,
        paymentReference: String,
        adminNote: String
    ): Result<Unit> {
        val adminUid = try { requireAdminUid() } catch (e: Exception) { return Result.failure(e) }
        return try {
            db.runTransaction { tx ->
                val wdRef = db.collection("withdrawals").document(withdrawal.id)
                val userRef = db.collection("users").document(withdrawal.uid)
                val wdSnap = tx.get(wdRef)
                val userSnap = tx.get(userRef)

                val prevStatus = wdSnap.getString("status") ?: "PENDING"
                if (prevStatus == "PAID" || prevStatus == "REJECTED") {
                    throw IllegalStateException("Withdrawal is already in terminal state ($prevStatus).")
                }

                val walletBal = userSnap.getDouble("walletBalance") ?: 0.0
                val pendingBal = userSnap.getDouble("pendingBalance") ?: 0.0
                val totalWithdrawn = userSnap.getDouble("totalWithdrawn") ?: 0.0

                // Reserve funds on transition from PENDING -> APPROVED/PROCESSING if not yet reserved
                var nextWallet = walletBal
                var nextPending = pendingBal
                var nextWithdrawn = totalWithdrawn

                if (prevStatus == "PENDING" && newStatus in listOf("UNDER_REVIEW", "APPROVED", "PROCESSING", "PAID")) {
                    if (walletBal < withdrawal.amount) {
                        throw IllegalStateException("User has insufficient available balance.")
                    }
                    nextWallet = walletBal - withdrawal.amount
                    nextPending = pendingBal + withdrawal.amount
                }

                if (newStatus == "PAID") {
                    require(paymentReference.trim().isNotEmpty()) {
                        "Payment reference is required before marking PAID."
                    }
                    nextPending = (nextPending - withdrawal.amount).coerceAtLeast(0.0)
                    nextWithdrawn = totalWithdrawn + withdrawal.amount
                    val txId = "tx_wd_${withdrawal.id}"
                    tx.set(
                        db.collection("walletTransactions").document(txId),
                        mapOf(
                            "uid" to withdrawal.uid,
                            "transactionType" to "WITHDRAWAL",
                            "amount" to -withdrawal.amount,
                            "status" to "COMPLETED",
                            "referenceId" to withdrawal.id,
                            "idempotencyKey" to "withdrawal_${withdrawal.id}",
                            "description" to "UPI Payout (${withdrawal.upiId}) Ref: ${paymentReference.trim()}",
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else if (newStatus == "REJECTED" && prevStatus != "PENDING") {
                    // Release previously reserved funds back to walletBalance
                    nextPending = (pendingBal - withdrawal.amount).coerceAtLeast(0.0)
                    nextWallet = walletBal + withdrawal.amount
                }

                tx.update(
                    userRef,
                    mapOf(
                        "walletBalance" to nextWallet,
                        "pendingBalance" to nextPending,
                        "totalWithdrawn" to nextWithdrawn,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val updatePayload = buildMap<String, Any> {
                    put("status", newStatus)
                    if (adminNote.isNotBlank()) put("adminNote", adminNote.trim())
                    if (paymentReference.isNotBlank()) put("paymentReference", paymentReference.trim())
                    if (newStatus in listOf("PAID", "REJECTED")) {
                        put("processedAt", FieldValue.serverTimestamp())
                    }
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                tx.update(wdRef, updatePayload)

                val notifRef = db.collection("notifications").document("notif_${UUID.randomUUID().toString().replace("-", "").take(12)}")
                tx.set(
                    notifRef,
                    mapOf(
                        "uid" to withdrawal.uid,
                        "title" to "Withdrawal $newStatus",
                        "message" to "Your ₹${withdrawal.amount.toInt()} withdrawal status is now $newStatus.",
                        "category" to "WITHDRAWAL",
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                val logRef = db.collection("auditLogs").document("log_${UUID.randomUUID().toString().replace("-", "").take(12)}")
                tx.set(
                    logRef,
                    mapOf(
                        "adminUid" to adminUid,
                        "action" to "WITHDRAWAL_$newStatus",
                        "targetId" to withdrawal.id,
                        "details" to "Amount ₹${withdrawal.amount}, Ref: ${paymentReference.trim()}",
                        "timestamp" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "withdrawals/${withdrawal.id}")
            Result.failure(e)
        }
    }

    suspend fun approveReferral(referral: ReferralRecord, approve: Boolean): Result<Unit> {
        val adminUid = try { requireAdminUid() } catch (e: Exception) { return Result.failure(e) }
        return try {
            db.runTransaction { tx ->
                val refDoc = db.collection("referrals").document(referral.id)
                val referrerDoc = db.collection("users").document(referral.referrerUid)
                val refSnap = tx.get(refDoc)
                val userSnap = tx.get(referrerDoc)
                if (refSnap.getString("status") != "PENDING") {
                    throw IllegalStateException("Referral already processed.")
                }
                if (!approve) {
                    tx.update(refDoc, mapOf("status" to "REJECTED", "updatedAt" to FieldValue.serverTimestamp()))
                    return@runTransaction
                }
                val bal = userSnap.getDouble("walletBalance") ?: 0.0
                val earned = userSnap.getDouble("totalEarned") ?: 0.0
                val count = userSnap.getLong("referralCount") ?: 0L
                tx.update(
                    referrerDoc,
                    mapOf(
                        "walletBalance" to bal + referral.rewardAmount,
                        "totalEarned" to earned + referral.rewardAmount,
                        "referralCount" to count + 1L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(refDoc, mapOf("status" to "VERIFIED", "updatedAt" to FieldValue.serverTimestamp()))
                tx.set(
                    db.collection("walletTransactions").document("tx_ref_${referral.id}"),
                    mapOf(
                        "uid" to referral.referrerUid,
                        "transactionType" to "REFERRAL_REWARD",
                        "amount" to referral.rewardAmount,
                        "status" to "COMPLETED",
                        "referenceId" to referral.id,
                        "idempotencyKey" to "referral_${referral.id}",
                        "description" to "Referral bonus for ${referral.referredName}",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                val logRef = db.collection("auditLogs").document("log_${UUID.randomUUID().toString().replace("-", "").take(12)}")
                tx.set(
                    logRef,
                    mapOf(
                        "adminUid" to adminUid,
                        "action" to "APPROVE_REFERRAL",
                        "targetId" to referral.id,
                        "details" to "Credited ₹${referral.rewardAmount} to ${referral.referrerUid}",
                        "timestamp" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "referrals/${referral.id}")
            Result.failure(e)
        }
    }

    suspend fun toggleUserStatus(user: UserProfile): Result<Unit> {
        val adminUid = try { requireAdminUid() } catch (e: Exception) { return Result.failure(e) }
        val nextStatus = if (user.accountStatus == "ACTIVE") "SUSPENDED" else "ACTIVE"
        return try {
            val batch = db.batch()
            batch.update(
                db.collection("users").document(user.uid),
                mapOf("accountStatus" to nextStatus, "updatedAt" to FieldValue.serverTimestamp())
            )
            addAuditLogToBatch(batch, adminUid, "USER_STATUS_$nextStatus", user.uid, "Changed ${user.email} to $nextStatus")
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${user.uid}")
            Result.failure(e)
        }
    }

    suspend fun savePlatformConfig(config: BloggerAppConfig): Result<Unit> {
        val adminUid = try { requireAdminUid() } catch (e: Exception) { return Result.failure(e) }
        return try {
            val batch = db.batch()
            batch.set(
                db.collection("appConfig").document("platform"),
                mapOf(
                    "blogUrl" to config.blogUrl.trim(),
                    "blogId" to config.blogId.trim(),
                    "functionsBaseUrl" to config.functionsBaseUrl.trim(),
                    "challengeReward" to config.challengeReward,
                    "waitWinReward" to config.waitWinReward,
                    "waitWinDurationSeconds" to config.waitWinDurationSeconds,
                    "referralReward" to config.referralReward,
                    "minWithdrawal" to config.minWithdrawal,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            addAuditLogToBatch(batch, adminUid, "UPDATE_PLATFORM_CONFIG", "platform", "Updated Blogger & reward settings")
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "appConfig/platform")
            Result.failure(e)
        }
    }

    private fun addAuditLogToBatch(
        batch: com.google.firebase.firestore.WriteBatch,
        adminUid: String,
        action: String,
        targetId: String,
        details: String
    ) {
        val id = "log_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        batch.set(
            db.collection("auditLogs").document(id),
            mapOf(
                "adminUid" to adminUid,
                "action" to action,
                "targetId" to targetId,
                "details" to details,
                "timestamp" to FieldValue.serverTimestamp()
            )
        )
    }

    private fun logAndRethrow(error: Throwable, op: OperationType, path: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val toLog = firestoreError ?: (error as? Exception)
        if (toLog != null) handleFirestoreError(toLog, op, path)
        throw error
    }
}
