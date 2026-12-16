package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.UserProfile
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.coroutines.cancellation.CancellationException

class UserRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google.")

    fun observeProfile(uid: String): Flow<UserProfile?> = flow {
        require(uid.isNotBlank()) { "UID cannot be blank" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun checkIsAdmin(uid: String): Boolean {
        val current = auth.currentUser ?: return false
        if (current.email.equals(BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true) && current.isEmailVerified) {
            return true
        }
        return try {
            val doc = db.collection("adminUsers").document(uid).get().await()
            doc.exists() && doc.getString("status") == "ACTIVE"
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    suspend fun createProfile(
        fullName: String,
        phone: String,
        referralCodeInput: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val email = auth.currentUser?.email.orEmpty()
        val path = "users/$uid"
        return try {
            require(fullName.trim().length in 1..80) { "Full name must be 1–80 characters." }
            require(phone.trim().length <= 20) { "Mobile number is too long." }

            val myCode = generateReferralCode(uid)
            val cleanRefInput = referralCodeInput.trim().uppercase()
            var referrerUid: String? = null

            if (cleanRefInput.isNotEmpty()) {
                val lookupSnap = db.collection("referralCodes").document(cleanRefInput).get().await()
                if (!lookupSnap.exists()) {
                    return Result.failure(IllegalArgumentException("Referral code '$cleanRefInput' was not found."))
                }
                val foundUid = lookupSnap.getString("uid").orEmpty()
                if (foundUid == uid) {
                    return Result.failure(IllegalArgumentException("Self-referral is not allowed."))
                }
                if (foundUid.isNotBlank()) {
                    referrerUid = foundUid
                }
            }

            val profileMap = buildMap<String, Any> {
                put("uid", uid)
                put("fullName", fullName.trim())
                put("email", email)
                put("phone", phone.trim())
                put("referralCode", myCode)
                if (referrerUid != null) put("referredBy", referrerUid)
                put("walletBalance", 0.0)
                put("pendingBalance", 0.0)
                put("totalEarned", 0.0)
                put("totalWithdrawn", 0.0)
                put("completedChallenges", 0L)
                put("referralCount", 0L)
                put("accountStatus", "ACTIVE")
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }

            val batch = db.batch()
            batch.set(db.collection("users").document(uid), profileMap)
            batch.set(
                db.collection("referralCodes").document(myCode),
                mapOf(
                    "uid" to uid,
                    "code" to myCode,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("leaderboard").document(uid),
                mapOf(
                    "uid" to uid,
                    "displayName" to fullName.trim(),
                    "completedChallenges" to 0L,
                    "totalPoints" to 0L,
                    "achievements" to emptyList<String>(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (referrerUid != null) {
                val referralId = "${referrerUid}_$uid"
                batch.set(
                    db.collection("referrals").document(referralId),
                    mapOf(
                        "referrerUid" to referrerUid,
                        "referrerCode" to cleanRefInput,
                        "referredUid" to uid,
                        "referredName" to fullName.trim(),
                        "status" to "PENDING",
                        "rewardAmount" to 5.0,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(fullName: String, phone: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            require(fullName.trim().length in 1..80) { "Full name must be 1–80 characters." }
            require(phone.trim().length <= 20) { "Phone number max 20 characters." }
            val batch = db.batch()
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "fullName" to fullName.trim(),
                    "phone" to phone.trim(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("leaderboard").document(uid),
                mapOf(
                    "displayName" to fullName.trim(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun generateReferralCode(uid: String): String {
        val clean = uid.filter { it.isLetterOrDigit() }.uppercase()
        val prefix = clean.take(4).padEnd(4, 'H')
        val suffix = clean.takeLast(4).padStart(4, '9')
        return "HC$prefix$suffix"
    }

    companion object {
        const val BOOTSTRAP_ADMIN_EMAIL = "rameshreddy084036@gmail.com"
    }
}
