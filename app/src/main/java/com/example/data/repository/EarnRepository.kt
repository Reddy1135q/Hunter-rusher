package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.AppNotification
import com.example.data.model.BloggerAppConfig
import com.example.data.model.LeaderboardEntry
import com.example.data.model.ReferralRecord
import com.example.data.model.SponsorWebsite
import com.example.data.model.WebsiteSession
import com.example.data.remote.CloudFunctionsClient
import com.example.data.remote.CloudVerifyResult
import com.example.data.remote.OperationType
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
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException

class EarnRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val cloudFunctions: CloudFunctionsClient = CloudFunctionsClient(auth)
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    fun observeActiveSponsors(): Flow<List<SponsorWebsite>> =
        db.collection("sponsorWebsites")
            .whereEqualTo("status", "ACTIVE")
            .snapshots()
            .map { snap ->
                snap.toObjects(SponsorWebsite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error -> logAndRethrow(error, OperationType.LIST, "sponsorWebsites") }

    fun observeUserSessions(uid: String): Flow<List<WebsiteSession>> =
        db.collection("websiteSessions")
            .whereEqualTo("uid", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(WebsiteSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.startedAt ?: Timestamp(0, 0) }
            }
            .catch { error -> logAndRethrow(error, OperationType.LIST, "websiteSessions", uid) }

    fun observeUserReferrals(uid: String): Flow<List<ReferralRecord>> =
        db.collection("referrals")
            .whereEqualTo("referrerUid", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(ReferralRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error -> logAndRethrow(error, OperationType.LIST, "referrals", uid) }

    fun observeLeaderboard(): Flow<List<LeaderboardEntry>> =
        db.collection("leaderboard")
            .snapshots()
            .map { snap ->
                snap.toObjects(LeaderboardEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareByDescending<LeaderboardEntry> { it.totalPoints }
                            .thenByDescending { it.completedChallenges }
                    )
            }
            .catch { error -> logAndRethrow(error, OperationType.LIST, "leaderboard") }

    fun observeNotifications(uid: String): Flow<List<AppNotification>> =
        db.collection("notifications")
            .whereEqualTo("uid", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error -> logAndRethrow(error, OperationType.LIST, "notifications", uid) }

    fun observeAppConfig(): Flow<BloggerAppConfig> =
        db.collection("appConfig").document("platform")
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(BloggerAppConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: BloggerAppConfig()
                } else {
                    BloggerAppConfig()
                }
            }
            .catch { error -> logAndRethrow(error, OperationType.GET, "appConfig/platform") }

    suspend fun startWebsiteSession(
        sponsor: SponsorWebsite,
        activeExistingSession: WebsiteSession?
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (activeExistingSession != null && activeExistingSession.status == "STARTED") {
            return Result.failure(IllegalStateException("An active session is already running."))
        }
        val sessionId = "sess_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "websiteSessions/$sessionId"
        return try {
            db.document(path).set(
                mapOf(
                    "uid" to uid,
                    "websiteId" to sponsor.id,
                    "websiteTitle" to sponsor.title.take(120),
                    "durationSeconds" to sponsor.durationSeconds,
                    "rewardAmount" to sponsor.rewardAmount,
                    "startedAt" to FieldValue.serverTimestamp(),
                    "status" to "STARTED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(sessionId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun completeWebsiteSession(
        sessionId: String,
        functionsBaseUrl: String
    ): Result<CloudVerifyResult> {
        val path = "websiteSessions/$sessionId"
        return try {
            db.document(path).update(
                mapOf(
                    "status" to "PENDING_VERIFICATION",
                    "completedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val fnResult = if (functionsBaseUrl.isNotBlank()) {
                cloudFunctions.verifyWaitAndWinViaFunction(functionsBaseUrl, sessionId)
            } else {
                CloudVerifyResult.QueuedForServer(
                    "30-second session recorded! Pending server timestamp verification."
                )
            }
            Result.success(fnResult)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        val path = "notifications/$notificationId"
        return try {
            db.document(path).update(mapOf("read" to true)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun logAndRethrow(
        error: Throwable,
        op: OperationType,
        path: String,
        expectedUid: String? = null
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val toLog = firestoreError ?: (error as? Exception)
        if (toLog != null && (expectedUid == null || auth.currentUser?.uid == expectedUid)) {
            handleFirestoreError(toLog, op, path)
        }
        throw error
    }
}
