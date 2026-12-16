package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AuditLog
import com.example.data.model.BloggerAppConfig
import com.example.data.model.Challenge
import com.example.data.model.ChallengeSecret
import com.example.data.model.ChallengeSubmission
import com.example.data.model.ReferralRecord
import com.example.data.model.SponsorWebsite
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.WebsiteSession
import com.example.data.model.WithdrawalRequest
import com.example.data.remote.BloggerApiService
import com.example.data.remote.BloggerPostSummary
import com.example.data.remote.unwrapFirestoreMessage
import com.example.data.repository.AdminRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlin.coroutines.cancellation.CancellationException

class AdminViewModel(
    private val adminRepository: AdminRepository,
    private val bloggerApi: BloggerApiService = BloggerApiService()
) : ViewModel() {

    val usersState: StateFlow<UiState<List<UserProfile>>> =
        adminRepository.observeAllUsers().toUiState("Failed to load users")

    val challengesState: StateFlow<UiState<List<Challenge>>> =
        adminRepository.observeAllChallenges().toUiState("Failed to load challenges")

    val submissionsState: StateFlow<UiState<List<ChallengeSubmission>>> =
        adminRepository.observeAllSubmissions().toUiState("Failed to load submissions")

    val sponsorsState: StateFlow<UiState<List<SponsorWebsite>>> =
        adminRepository.observeAllSponsors().toUiState("Failed to load sponsors")

    val sessionsState: StateFlow<UiState<List<WebsiteSession>>> =
        adminRepository.observeAllSessions().toUiState("Failed to load sessions")

    val withdrawalsState: StateFlow<UiState<List<WithdrawalRequest>>> =
        adminRepository.observeAllWithdrawals().toUiState("Failed to load withdrawals")

    val referralsState: StateFlow<UiState<List<ReferralRecord>>> =
        adminRepository.observeAllReferrals().toUiState("Failed to load referrals")

    val auditLogsState: StateFlow<UiState<List<AuditLog>>> =
        adminRepository.observeAuditLogs().toUiState("Failed to load audit logs")

    suspend fun getChallengeSecret(challengeId: String): ChallengeSecret? =
        adminRepository.getChallengeSecret(challengeId)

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
        secretFragments: List<String>
    ): Result<Unit> = adminRepository.saveChallengeWithSecret(
        existingChallengeId = existingChallengeId,
        title = title,
        description = description,
        post1Title = post1Title,
        post1Url = post1Url,
        post1Description = post1Description,
        post2Title = post2Title,
        post2Url = post2Url,
        post2Description = post2Description,
        rewardAmount = rewardAmount,
        maxAttempts = maxAttempts,
        status = status,
        hints = hints,
        secretFragments = secretFragments
    )

    suspend fun verifyChallengeSubmission(submission: ChallengeSubmission): Result<Boolean> =
        adminRepository.verifyChallengeSubmission(submission)

    suspend fun saveSponsorWebsite(
        existingId: String?,
        title: String,
        description: String,
        websiteUrl: String,
        durationSeconds: Long,
        rewardAmount: Double,
        dailyLimit: Long,
        status: String
    ): Result<Unit> = adminRepository.saveSponsorWebsite(
        existingId, title, description, websiteUrl, durationSeconds, rewardAmount, dailyLimit, status
    )

    suspend fun verifyOrRejectSession(session: WebsiteSession, approve: Boolean): Result<Unit> =
        adminRepository.verifyOrRejectSession(session, approve)

    suspend fun processWithdrawal(
        withdrawal: WithdrawalRequest,
        newStatus: String,
        paymentReference: String,
        adminNote: String
    ): Result<Unit> = adminRepository.processWithdrawal(withdrawal, newStatus, paymentReference, adminNote)

    suspend fun approveReferral(referral: ReferralRecord, approve: Boolean): Result<Unit> =
        adminRepository.approveReferral(referral, approve)

    suspend fun toggleUserStatus(user: UserProfile): Result<Unit> =
        adminRepository.toggleUserStatus(user)

    suspend fun savePlatformConfig(config: BloggerAppConfig): Result<Unit> =
        adminRepository.savePlatformConfig(config)

    suspend fun fetchBloggerPosts(blogId: String, apiKey: String): Result<List<BloggerPostSummary>> =
        bloggerApi.fetchRecentPosts(blogId, apiKey)

    private fun <T> Flow<T>.toUiState(fallbackError: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(UiState.Error(unwrapFirestoreMessage(firestoreError ?: error, fallbackError)))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )
}
