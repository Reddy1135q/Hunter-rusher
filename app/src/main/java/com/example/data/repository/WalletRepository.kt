package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.WalletTransaction
import com.example.data.model.WithdrawalRequest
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

class WalletRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    fun observeTransactions(uid: String): Flow<List<WalletTransaction>> =
        db.collection("walletTransactions")
            .whereEqualTo("uid", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(WalletTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error -> logAndRethrow(error, OperationType.LIST, "walletTransactions", uid) }

    fun observeWithdrawals(uid: String): Flow<List<WithdrawalRequest>> =
        db.collection("withdrawals")
            .whereEqualTo("uid", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(WithdrawalRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.requestedAt ?: Timestamp(0, 0) }
            }
            .catch { error -> logAndRethrow(error, OperationType.LIST, "withdrawals", uid) }

    suspend fun requestWithdrawal(
        accountHolderName: String,
        upiId: String,
        amount: Double,
        availableBalance: Double,
        minWithdrawal: Double = 50.0
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val wdId = "wd_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "withdrawals/$wdId"
        return try {
            val cleanName = accountHolderName.trim()
            val cleanUpi = upiId.trim()
            require(cleanName.length in 2..80) { "Account holder name must be 2–80 characters." }
            require(cleanUpi.length in 5..80 && cleanUpi.contains("@")) {
                "Enter a valid UPI ID (e.g., name@okaxis)."
            }
            require(amount >= minWithdrawal) {
                "Minimum withdrawal is ₹${minWithdrawal.toInt()}."
            }
            require(amount <= availableBalance) {
                "Withdrawal amount exceeds available balance (₹${"%.2f".format(availableBalance)})."
            }

            db.document(path).set(
                mapOf(
                    "uid" to uid,
                    "accountHolderName" to cleanName,
                    "upiId" to cleanUpi,
                    "amount" to amount,
                    "method" to "UPI",
                    "status" to "PENDING",
                    "requestedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private fun logAndRethrow(
        error: Throwable,
        op: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val toLog = firestoreError ?: (error as? Exception)
        if (toLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(toLog, op, path)
        }
        throw error
    }
}
