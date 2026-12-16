package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AppNotification
import com.example.data.model.BloggerAppConfig
import com.example.data.model.Challenge
import com.example.data.model.ChallengeCompletion
import com.example.data.model.ChallengeDraft
import com.example.data.model.ChallengeSubmission
import com.example.data.model.LeaderboardEntry
import com.example.data.model.ReferralRecord
import com.example.data.model.SponsorWebsite
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.WalletTransaction
import com.example.data.model.WebsiteSession
import com.example.data.model.WithdrawalRequest
import com.example.data.remote.CloudVerifyResult
import com.example.data.remote.unwrapFirestoreMessage
import com.example.data.repository.ChallengeRepository
import com.example.data.repository.EarnRepository
import com.example.data.repository.UserRepository
import com.example.data.repository.WalletRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

class MainViewModel(
    private val currentUserId: String,
    private val userRepository: UserRepository,
    private val challengeRepository: ChallengeRepository,
    private val earnRepository: EarnRepository,
    private val walletRepository: WalletRepository
) : ViewModel() {

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    init {
        viewModelScope.launch {
            _isAdmin.value = userRepository.checkIsAdmin(currentUserId)
        }
    }

    val profileState: StateFlow<UiState<UserProfile?>> =
        userRepository.observeProfile(currentUserId).toUiState("Failed to load profile")

    val challengesState: StateFlow<UiState<List<Challenge>>> =
        challengeRepository.observePublishedChallenges().toUiState("Failed to load challenges")

    val submissionsState: StateFlow<UiState<List<ChallengeSubmission>>> =
        challengeRepository.observeUserSubmissions(currentUserId).toUiState("Failed to load submissions")

    val completionsState: StateFlow<UiState<List<ChallengeCompletion>>> =
        challengeRepository.observeUserCompletions(currentUserId).toUiState("Failed to load completions")

    val sponsorsState: StateFlow<UiState<List<SponsorWebsite>>> =
        earnRepository.observeActiveSponsors().toUiState("Failed to load sponsor sites")

    val sessionsState: StateFlow<UiState<List<WebsiteSession>>> =
        earnRepository.observeUserSessions(currentUserId).toUiState("Failed to load sessions")

    val referralsState: StateFlow<UiState<List<ReferralRecord>>> =
        earnRepository.observeUserReferrals(currentUserId).toUiState("Failed to load referrals")

    val leaderboardState: StateFlow<UiState<List<LeaderboardEntry>>> =
        earnRepository.observeLeaderboard().toUiState("Failed to load leaderboard")

    val notificationsState: StateFlow<UiState<List<AppNotification>>> =
        earnRepository.observeNotifications(currentUserId).toUiState("Failed to load notifications")

    val transactionsState: StateFlow<UiState<List<WalletTransaction>>> =
        walletRepository.observeTransactions(currentUserId).toUiState("Failed to load transactions")

    val withdrawalsState: StateFlow<UiState<List<WithdrawalRequest>>> =
        walletRepository.observeWithdrawals(currentUserId).toUiState("Failed to load withdrawals")

    val appConfig: StateFlow<BloggerAppConfig> =
        earnRepository.observeAppConfig()
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(BloggerAppConfig())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), BloggerAppConfig())

    fun observeChallengeDraft(challengeId: String): Flow<ChallengeDraft?> =
        challengeRepository.observeDraft(currentUserId, challengeId)
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                emit(null)
            }

    suspend fun createProfile(fullName: String, phone: String, referralCode: String): Result<Unit> =
        userRepository.createProfile(fullName, phone, referralCode)

    suspend fun updateProfile(fullName: String, phone: String): Result<Unit> =
        userRepository.updateProfile(fullName, phone)

    suspend fun saveDraft(
        challengeId: String,
        fragments: List<String>,
        openedPost1: Boolean,
        openedPost2: Boolean
    ): Result<Unit> = challengeRepository.saveDraft(challengeId, fragments, openedPost1, openedPost2)

    suspend fun clearDraft(challengeId: String): Result<Unit> =
        challengeRepository.clearDraft(challengeId)

    suspend fun submitChallengeCode(
        challenge: Challenge,
        fragments: List<String>,
        attemptNumber: Int
    ): Result<CloudVerifyResult> =
        challengeRepository.submitCode(challenge, fragments, attemptNumber, appConfig.value.functionsBaseUrl)

    suspend fun startSponsorSession(
        sponsor: SponsorWebsite,
        activeSession: WebsiteSession?
    ): Result<String> = earnRepository.startWebsiteSession(sponsor, activeSession)

    suspend fun completeSponsorSession(sessionId: String): Result<CloudVerifyResult> =
        earnRepository.completeWebsiteSession(sessionId, appConfig.value.functionsBaseUrl)

    suspend fun requestWithdrawal(
        holderName: String,
        upiId: String,
        amount: Double,
        availableBalance: Double
    ): Result<Unit> = walletRepository.requestWithdrawal(
        holderName,
        upiId,
        amount,
        availableBalance,
        appConfig.value.minWithdrawal
    )

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            earnRepository.markNotificationRead(notificationId)
        }
    }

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
