package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val referralCode: String = "",
    val referredBy: String = "",
    val walletBalance: Double = 0.0,
    val pendingBalance: Double = 0.0,
    val totalEarned: Double = 0.0,
    val totalWithdrawn: Double = 0.0,
    val completedChallenges: Long = 0L,
    val referralCount: Long = 0L,
    val accountStatus: String = "ACTIVE",
    val fcmToken: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChallengeDraft(
    @DocumentId val id: String = "",
    val challengeId: String = "",
    val fragments: List<String> = List(12) { "" },
    val openedPost1: Boolean = false,
    val openedPost2: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Challenge(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val post1Url: String = "",
    val post1Title: String = "",
    val post1Description: String = "",
    val post2Url: String = "",
    val post2Title: String = "",
    val post2Description: String = "",
    val fragmentsCount: Long = 12L,
    val rewardAmount: Double = 10.0,
    val maxAttempts: Long = 5L,
    val hints: List<String> = List(12) { "" },
    val status: String = "PUBLISHED",
    val startDate: Timestamp? = null,
    val endDate: Timestamp? = null,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChallengeSecret(
    @DocumentId val id: String = "",
    val orderedFragments: List<String> = List(12) { "" },
    val expectedHash: String = "",
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChallengeSubmission(
    @DocumentId val id: String = "",
    val uid: String = "",
    val challengeId: String = "",
    val submittedFragments: List<String> = emptyList(),
    val submittedHash: String = "",
    val status: String = "PENDING",
    val attemptNumber: Long = 1L,
    val rewardCredited: Boolean = false,
    val reviewNote: String = "",
    @ServerTimestamp val submittedAt: Timestamp? = null,
    val verifiedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChallengeCompletion(
    @DocumentId val id: String = "",
    val uid: String = "",
    val challengeId: String = "",
    val rewardAmount: Double = 0.0,
    val transactionId: String = "",
    @ServerTimestamp val completedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SponsorWebsite(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val websiteUrl: String = "",
    val durationSeconds: Long = 30L,
    val rewardAmount: Double = 2.0,
    val dailyLimit: Long = 5L,
    val status: String = "ACTIVE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WebsiteSession(
    @DocumentId val id: String = "",
    val uid: String = "",
    val websiteId: String = "",
    val websiteTitle: String = "",
    val durationSeconds: Long = 30L,
    val rewardAmount: Double = 2.0,
    @ServerTimestamp val startedAt: Timestamp? = null,
    val completedAt: Timestamp? = null,
    val status: String = "STARTED",
    val transactionId: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WalletTransaction(
    @DocumentId val id: String = "",
    val uid: String = "",
    val transactionType: String = "HIDDEN_CODE_REWARD",
    val amount: Double = 0.0,
    val status: String = "COMPLETED",
    val referenceId: String = "",
    val idempotencyKey: String = "",
    val description: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WithdrawalRequest(
    @DocumentId val id: String = "",
    val uid: String = "",
    val accountHolderName: String = "",
    val upiId: String = "",
    val amount: Double = 0.0,
    val method: String = "UPI",
    val status: String = "PENDING",
    val adminNote: String = "",
    val paymentReference: String = "",
    @ServerTimestamp val requestedAt: Timestamp? = null,
    val processedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ReferralRecord(
    @DocumentId val id: String = "",
    val referrerUid: String = "",
    val referrerCode: String = "",
    val referredUid: String = "",
    val referredName: String = "",
    val status: String = "PENDING",
    val rewardAmount: Double = 5.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val completedChallenges: Long = 0L,
    val totalPoints: Long = 0L,
    val achievements: List<String> = emptyList(),
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val uid: String = "",
    val title: String = "",
    val message: String = "",
    val category: String = "EVENT",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val action: String = "",
    val targetId: String = "",
    val details: String = "",
    @ServerTimestamp val timestamp: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BloggerAppConfig(
    @DocumentId val id: String = "",
    val blogUrl: String = "",
    val blogId: String = "",
    val functionsBaseUrl: String = "",
    val challengeReward: Double = 10.0,
    val waitWinReward: Double = 2.0,
    val waitWinDurationSeconds: Long = 30L,
    val referralReward: Double = 5.0,
    val minWithdrawal: Double = 50.0,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class AchievementInfo(
    val id: String,
    val title: String,
    val description: String,
    val requirementText: String
)

object AchievementCatalog {
    val all = listOf(
        AchievementInfo("FIRST_HUNTER", "First Hunter", "Solve your first hidden-code hunt", "1 challenge"),
        AchievementInfo("CODE_EXPLORER", "Code Explorer", "Complete 3 hidden-code challenges", "3 challenges"),
        AchievementInfo("MYSTERY_SOLVER", "Mystery Solver", "Complete 10 hidden-code challenges", "10 challenges"),
        AchievementInfo("MASTER_DETECTIVE", "Master Detective", "Reach 250 total hunter points", "250+ points"),
        AchievementInfo("REFERRAL_CHAMPION", "Referral Champion", "Successfully refer 5 friends", "5 referrals"),
        AchievementInfo("SEVEN_DAY_STREAK", "Seven-Day Streak", "Stay active across 7 hunting days", "7-day streak")
    )
}
