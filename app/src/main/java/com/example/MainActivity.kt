package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.UiState
import com.example.data.repository.AdminRepository
import com.example.data.repository.ChallengeRepository
import com.example.data.repository.EarnRepository
import com.example.data.repository.UserRepository
import com.example.data.repository.WalletRepository
import com.example.ui.auth.AuthAndOnboardingScreen
import com.example.ui.auth.CompleteProfileScreen
import com.example.ui.auth.signOutUser
import com.example.ui.components.HunterCard
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.ChallengeDetailScreen
import com.example.ui.screens.ChallengesListScreen
import com.example.ui.screens.EarnHubScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.WalletScreen
import com.example.ui.theme.CodeHunterTheme
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.ElectricBlueContainer
import com.example.ui.theme.NavyAbyss
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavySurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CodeHunterTheme {
                AppContent()
            }
        }
    }
}

private enum class BottomTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("Home", Icons.Filled.Home, Icons.Outlined.Home),
    CHALLENGES("Hunt", Icons.Filled.Explore, Icons.Outlined.Explore),
    EARN("Earn", Icons.Filled.Bolt, Icons.Outlined.Bolt),
    WALLET("Wallet", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    PROFILE("Profile", Icons.Filled.Person, Icons.Outlined.Person),
    ADMIN("Admin", Icons.Filled.AdminPanelSettings, Icons.Outlined.AdminPanelSettings)
}

private sealed interface AppRoute {
    data object MainTabs : AppRoute
    data class ChallengeDetail(val challengeId: String) : AppRoute
    data object Notifications : AppRoute
}

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthAndOnboardingScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            AuthenticatedHunterApp(
                currentUser = user
            )
        }
    }
}

@Composable
private fun AuthenticatedHunterApp(currentUser: FirebaseUser) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val mainViewModel: MainViewModel = viewModel(
        key = currentUser.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                MainViewModel(
                    currentUserId = currentUser.uid,
                    userRepository = UserRepository(db),
                    challengeRepository = ChallengeRepository(db),
                    earnRepository = EarnRepository(db),
                    walletRepository = WalletRepository(db)
                )
            }
        }
    )

    val profileState by mainViewModel.profileState.collectAsStateWithLifecycle()
    val isAdmin by mainViewModel.isAdmin.collectAsStateWithLifecycle()

    val onSignOut: () -> Unit = {
        signOutUser(credentialManager, scope)
    }

    when (val pState = profileState) {
        UiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(NavyDeep, NavyAbyss))),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = ElectricBlue)
            }
        }

        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(NavyAbyss)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                HunterCard {
                    Text("Unable to load profile", style = MaterialTheme.typography.titleLarge, color = CrimsonError)
                    Spacer(Modifier.height(6.dp))
                    Text(pState.message, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    Spacer(Modifier.height(12.dp))
                    androidx.compose.material3.Button(onClick = onSignOut) {
                        Text("Sign Out")
                    }
                }
            }
        }

        is UiState.Success -> {
            val profile = pState.data
            if (profile == null) {
                CompleteProfileScreen(
                    defaultName = currentUser.displayName.orEmpty(),
                    email = currentUser.email.orEmpty(),
                    onSubmitProfile = { fullName, phone, refCode ->
                        mainViewModel.createProfile(fullName, phone, refCode)
                    },
                    onSignOut = onSignOut
                )
            } else if (profile.accountStatus == "SUSPENDED" && !isAdmin) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(NavyAbyss)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    HunterCard {
                        Text("Account Suspended", style = MaterialTheme.typography.headlineSmall, color = CrimsonError)
                        Spacer(Modifier.height(8.dp))
                        Text("Your account has been suspended by the administrator for policy review.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        Spacer(Modifier.height(14.dp))
                        androidx.compose.material3.Button(onClick = onSignOut) {
                            Text("Sign Out")
                        }
                    }
                }
            } else {
                HunterMainShell(
                    profile = profile,
                    isAdmin = isAdmin,
                    mainViewModel = mainViewModel,
                    onSignOut = onSignOut
                )
            }
        }
    }
}

@Composable
private fun HunterMainShell(
    profile: com.example.data.model.UserProfile,
    isAdmin: Boolean,
    mainViewModel: MainViewModel,
    onSignOut: () -> Unit
) {
    val challengesState by mainViewModel.challengesState.collectAsStateWithLifecycle()
    val submissionsState by mainViewModel.submissionsState.collectAsStateWithLifecycle()
    val completionsState by mainViewModel.completionsState.collectAsStateWithLifecycle()
    val sponsorsState by mainViewModel.sponsorsState.collectAsStateWithLifecycle()
    val sessionsState by mainViewModel.sessionsState.collectAsStateWithLifecycle()
    val referralsState by mainViewModel.referralsState.collectAsStateWithLifecycle()
    val leaderboardState by mainViewModel.leaderboardState.collectAsStateWithLifecycle()
    val notificationsState by mainViewModel.notificationsState.collectAsStateWithLifecycle()
    val transactionsState by mainViewModel.transactionsState.collectAsStateWithLifecycle()
    val withdrawalsState by mainViewModel.withdrawalsState.collectAsStateWithLifecycle()
    val appConfig by mainViewModel.appConfig.collectAsStateWithLifecycle()

    val challenges = (challengesState as? UiState.Success)?.data.orEmpty()
    val submissions = (submissionsState as? UiState.Success)?.data.orEmpty()
    val completions = (completionsState as? UiState.Success)?.data.orEmpty()
    val sponsors = (sponsorsState as? UiState.Success)?.data.orEmpty()
    val sessions = (sessionsState as? UiState.Success)?.data.orEmpty()
    val referrals = (referralsState as? UiState.Success)?.data.orEmpty()
    val leaderboard = (leaderboardState as? UiState.Success)?.data.orEmpty()
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()
    val transactions = (transactionsState as? UiState.Success)?.data.orEmpty()
    val withdrawals = (withdrawalsState as? UiState.Success)?.data.orEmpty()

    val visibleTabs = remember(isAdmin) {
        if (isAdmin) BottomTab.entries else BottomTab.entries.filter { it != BottomTab.ADMIN }
    }
    var currentTab by remember { mutableStateOf(BottomTab.HOME) }
    if (!isAdmin && currentTab == BottomTab.ADMIN) {
        currentTab = BottomTab.HOME
    }
    var earnSubTab by remember { mutableIntStateOf(0) }
    var currentRoute by remember { mutableStateOf<AppRoute>(AppRoute.MainTabs) }

    when (val route = currentRoute) {
        is AppRoute.ChallengeDetail -> {
            val selectedChallenge = challenges.firstOrNull { it.id == route.challengeId }
            Scaffold(
                containerColor = NavyAbyss,
                contentWindowInsets = WindowInsets.safeDrawing
            ) { padding ->
                Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                    if (selectedChallenge == null) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("Challenge unavailable", color = TextSecondary)
                            Spacer(Modifier.height(8.dp))
                            androidx.compose.material3.TextButton(onClick = { currentRoute = AppRoute.MainTabs }) {
                                Text("Go Back")
                            }
                        }
                    } else {
                        ChallengeDetailScreen(
                            challenge = selectedChallenge,
                            draftFlow = mainViewModel.observeChallengeDraft(selectedChallenge.id),
                            submissions = submissions,
                            isCompleted = completions.any { it.challengeId == selectedChallenge.id },
                            onSaveDraft = { frags, p1, p2 -> mainViewModel.saveDraft(selectedChallenge.id, frags, p1, p2) },
                            onClearDraft = { mainViewModel.clearDraft(selectedChallenge.id) },
                            onSubmitCode = { frags, attempt -> mainViewModel.submitChallengeCode(selectedChallenge, frags, attempt) },
                            onBack = { currentRoute = AppRoute.MainTabs }
                        )
                    }
                }
            }
            return
        }

        AppRoute.Notifications -> {
            Scaffold(
                containerColor = NavyAbyss,
                contentWindowInsets = WindowInsets.safeDrawing
            ) { padding ->
                Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                    NotificationsScreen(
                        notifications = notifications,
                        onMarkRead = { mainViewModel.markNotificationRead(it) },
                        onBack = { currentRoute = AppRoute.MainTabs }
                    )
                }
            }
            return
        }

        AppRoute.MainTabs -> Unit
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(NavyAbyss)
    ) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            containerColor = NavyAbyss,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = NavySurface) {
                        visibleTabs.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1, softWrap = false) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ElectricBlueBright,
                                    selectedTextColor = ElectricBlueBright,
                                    indicatorColor = ElectricBlueContainer,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = NavySurface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        visibleTabs.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(modifier = Modifier.widthIn(max = 840.dp).fillMaxSize()) {
                        when (currentTab) {
                            BottomTab.HOME -> HomeScreen(
                                profile = profile,
                                challenges = challenges,
                                recentTransactions = transactions,
                                notifications = notifications,
                                onNavigateChallenges = { currentTab = BottomTab.CHALLENGES },
                                onOpenChallenge = { id -> currentRoute = AppRoute.ChallengeDetail(id) },
                                onNavigateWaitAndWin = {
                                    earnSubTab = 0
                                    currentTab = BottomTab.EARN
                                },
                                onNavigateRefer = {
                                    earnSubTab = 1
                                    currentTab = BottomTab.EARN
                                },
                                onNavigateLeaderboard = {
                                    earnSubTab = 2
                                    currentTab = BottomTab.EARN
                                },
                                onNavigateWallet = { currentTab = BottomTab.WALLET },
                                onNavigateNotifications = { currentRoute = AppRoute.Notifications },
                                onNavigateProfile = { currentTab = BottomTab.PROFILE }
                            )

                            BottomTab.CHALLENGES -> ChallengesListScreen(
                                challenges = challenges,
                                completions = completions,
                                submissions = submissions,
                                onSelectChallenge = { ch -> currentRoute = AppRoute.ChallengeDetail(ch.id) }
                            )

                            BottomTab.EARN -> EarnHubScreen(
                                selectedSubTab = earnSubTab,
                                onSelectSubTab = { earnSubTab = it },
                                profile = profile,
                                appConfig = appConfig,
                                sponsors = sponsors,
                                sessions = sessions,
                                referrals = referrals,
                                leaderboard = leaderboard,
                                onStartSession = { sp, running -> mainViewModel.startSponsorSession(sp, running) },
                                onCompleteSession = { sid -> mainViewModel.completeSponsorSession(sid) }
                            )

                            BottomTab.WALLET -> WalletScreen(
                                profile = profile,
                                appConfig = appConfig,
                                transactions = transactions,
                                withdrawals = withdrawals,
                                onRequestWithdrawal = { name, upi, amt, bal ->
                                    mainViewModel.requestWithdrawal(name, upi, amt, bal)
                                }
                            )

                            BottomTab.PROFILE -> ProfileScreen(
                                profile = profile,
                                unreadNotifications = notifications.count { !it.read },
                                onUpdateProfile = { name, phone -> mainViewModel.updateProfile(name, phone) },
                                onOpenNotifications = { currentRoute = AppRoute.Notifications },
                                onSignOut = onSignOut
                            )

                            BottomTab.ADMIN -> {
                                if (isAdmin) {
                                    val adminViewModel: AdminViewModel = viewModel(
                                        key = "admin_${profile.uid}",
                                        factory = viewModelFactory {
                                            initializer {
                                                val app = checkNotNull(this[APPLICATION_KEY])
                                                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                                                AdminViewModel(AdminRepository(db))
                                            }
                                        }
                                    )
                                    AdminDashboardScreen(
                                        adminViewModel = adminViewModel,
                                        appConfig = appConfig,
                                        onBack = { currentTab = BottomTab.HOME },
                                        showBackButton = false
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
