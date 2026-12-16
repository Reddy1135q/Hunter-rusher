package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.Challenge
import com.example.data.model.ChallengeCompletion
import com.example.data.model.ChallengeDraft
import com.example.data.model.ChallengeSubmission
import com.example.data.remote.CloudFunctionsClient
import com.example.data.remote.CloudVerifyResult
import com.example.data.remote.CodeHashUtil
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

class ChallengeRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val cloudFunctions: CloudFunctionsClient = CloudFunctionsClient(auth)
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Sign in required.")

    fun observePublishedChallenges(): Flow<List<Challenge>> =
        db.collection("challenges")
            .whereEqualTo("status", "PUBLISHED")
            .snapshots()
            .map { snap ->
                snap.toObjects(Challenge::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                logAndRethrowIfNeeded(error, OperationType.LIST, "challenges")
            }

    fun observeChallenge(challengeId: String): Flow<Challenge?> =
        db.collection("challenges").document(challengeId)
            .snapshots()
            .map { snap ->
                if (snap.exists()) snap.toObject(Challenge::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                else null
            }
            .catch { error ->
                logAndRethrowIfNeeded(error, OperationType.GET, "challenges/$challengeId")
            }

    fun observeDraft(uid: String, challengeId: String): Flow<ChallengeDraft?> =
        db.collection("users").document(uid)
            .collection("challengeDrafts").document(challengeId)
            .snapshots()
            .map { snap ->
                if (snap.exists()) snap.toObject(ChallengeDraft::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                else null
            }
            .catch { error ->
                logAndRethrowIfNeeded(error, OperationType.GET, "users/$uid/challengeDrafts/$challengeId", uid)
            }

    fun observeUserSubmissions(uid: String): Flow<List<ChallengeSubmission>> =
        db.collection("challengeSubmissions")
            .whereEqualTo("uid", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(ChallengeSubmission::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.submittedAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                logAndRethrowIfNeeded(error, OperationType.LIST, "challengeSubmissions", uid)
            }

    fun observeUserCompletions(uid: String): Flow<List<ChallengeCompletion>> =
        db.collection("challengeCompletions")
            .whereEqualTo("uid", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(ChallengeCompletion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.completedAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                logAndRethrowIfNeeded(error, OperationType.LIST, "challengeCompletions", uid)
            }

    suspend fun saveDraft(
        challengeId: String,
        fragments: List<String>,
        openedPost1: Boolean,
        openedPost2: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/challengeDrafts/$challengeId"
        return try {
            val normalized = List(12) { idx ->
                fragments.getOrElse(idx) { "" }.trim().take(24)
            }
            db.document(path).set(
                mapOf(
                    "challengeId" to challengeId,
                    "fragments" to normalized,
                    "openedPost1" to openedPost1,
                    "openedPost2" to openedPost2,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun clearDraft(challengeId: String): Result<Unit> =
        saveDraft(challengeId, List(12) { "" }, openedPost1 = false, openedPost2 = false)

    suspend fun submitCode(
        challenge: Challenge,
        fragments: List<String>,
        attemptNumber: Int,
        functionsBaseUrl: String
    ): Result<CloudVerifyResult> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val subId = "sub_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "challengeSubmissions/$subId"
        return try {
            require(fragments.size == 12) { "All 12 fragments must be provided." }
            val cleaned = fragments.map { it.trim() }
            require(cleaned.all { it.isNotEmpty() && it.length <= 24 }) {
                "Each of the 12 fragments must be 1–24 characters."
            }
            require(attemptNumber in 1..challenge.maxAttempts.toInt()) {
                "Maximum attempts (${challenge.maxAttempts}) reached for this challenge."
            }

            // Save draft first so user never loses entered fragments
            saveDraft(challenge.id, cleaned, openedPost1 = true, openedPost2 = true)

            // Try live Cloud Function verification first if configured
            if (functionsBaseUrl.isNotBlank()) {
                val fnResult = cloudFunctions.verifyChallengeViaFunction(functionsBaseUrl, challenge.id, cleaned)
                if (fnResult is CloudVerifyResult.Verified || fnResult is CloudVerifyResult.Rejected) {
                    return Result.success(fnResult)
                }
            }

            // Record PENDING submission in Firestore for server/admin verification
            val hash = CodeHashUtil.hashFragments(cleaned)
            db.document(path).set(
                mapOf(
                    "uid" to uid,
                    "challengeId" to challenge.id,
                    "submittedFragments" to cleaned,
                    "submittedHash" to hash,
                    "status" to "PENDING",
                    "attemptNumber" to attemptNumber.toLong(),
                    "rewardCredited" to false,
                    "submittedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(
                CloudVerifyResult.QueuedForServer(
                    "All 12 fragments submitted (Attempt #$attemptNumber). Awaiting trusted server verification."
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private fun logAndRethrowIfNeeded(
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
