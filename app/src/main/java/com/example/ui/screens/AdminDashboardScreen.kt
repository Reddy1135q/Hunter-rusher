package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.BloggerAppConfig
import com.example.data.model.Challenge
import com.example.data.model.SponsorWebsite
import com.example.data.model.UiState
import com.example.data.model.WithdrawalRequest
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.HunterCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusChip
import com.example.ui.components.formatInr
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldSoft
import com.example.ui.theme.NavyAbyss
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavySurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.AdminViewModel
import kotlinx.coroutines.launch

@Composable
fun AdminDashboardScreen(
    adminViewModel: AdminViewModel,
    appConfig: BloggerAppConfig,
    onBack: () -> Unit,
    showBackButton: Boolean = false
) {
    BackHandler(onBack = onBack)

    val scope = rememberCoroutineScope()
    val usersState by adminViewModel.usersState.collectAsStateWithLifecycle()
    val challengesState by adminViewModel.challengesState.collectAsStateWithLifecycle()
    val submissionsState by adminViewModel.submissionsState.collectAsStateWithLifecycle()
    val sponsorsState by adminViewModel.sponsorsState.collectAsStateWithLifecycle()
    val sessionsState by adminViewModel.sessionsState.collectAsStateWithLifecycle()
    val withdrawalsState by adminViewModel.withdrawalsState.collectAsStateWithLifecycle()
    val referralsState by adminViewModel.referralsState.collectAsStateWithLifecycle()
    val auditLogsState by adminViewModel.auditLogsState.collectAsStateWithLifecycle()

    val users = (usersState as? UiState.Success)?.data.orEmpty()
    val challenges = (challengesState as? UiState.Success)?.data.orEmpty()
    val submissions = (submissionsState as? UiState.Success)?.data.orEmpty()
    val sponsors = (sponsorsState as? UiState.Success)?.data.orEmpty()
    val sessions = (sessionsState as? UiState.Success)?.data.orEmpty()
    val withdrawals = (withdrawalsState as? UiState.Success)?.data.orEmpty()
    val referrals = (referralsState as? UiState.Success)?.data.orEmpty()
    val auditLogs = (auditLogsState as? UiState.Success)?.data.orEmpty()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showChallengeDialog by remember { mutableStateOf(false) }
    var editingChallenge by remember { mutableStateOf<Challenge?>(null) }
    var showSponsorDialog by remember { mutableStateOf(false) }
    var editingSponsor by remember { mutableStateOf<SponsorWebsite?>(null) }
    var processingWithdrawal by remember { mutableStateOf<WithdrawalRequest?>(null) }
    var adminFeedback by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(color = NavyDeep, tonalElevation = 2.dp) {
            Column {
                if (showBackButton) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                        }
                        Text("Admin", style = MaterialTheme.typography.titleMedium, color = GoldBright)
                    }
                }
                ScrollableTabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = NavyDeep,
                    contentColor = GoldBright,
                    edgePadding = 8.dp
                ) {
                    listOf("Overview", "Challenges", "Wait & Win", "Withdrawals", "Config").forEachIndexed { idx, label ->
                        Tab(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            text = { Text(label, maxLines = 1) }
                        )
                    }
                }
            }
        }

        if (adminFeedback != null) {
            Surface(color = NavySurface, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(adminFeedback.orEmpty(), style = MaterialTheme.typography.bodySmall, color = ElectricBlueBright, modifier = Modifier.weight(1f))
                    IconButton(onClick = { adminFeedback = null }) {
                        Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = TextMuted)
                    }
                }
            }
        }

            when (selectedTab) {
                0 -> {
                    val totalWalletLiability = users.sumOf { it.walletBalance + it.pendingBalance }
                    val totalPaidOut = withdrawals.filter { it.status == "PAID" }.sumOf { it.amount }
                    val pendingSubs = submissions.count { it.status == "PENDING" }
                    val pendingSess = sessions.count { it.status == "PENDING_VERIFICATION" }
                    val pendingWd = withdrawals.count { it.status in listOf("PENDING", "UNDER_REVIEW", "APPROVED", "PROCESSING") }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            SectionHeader("Platform Financial & Activity Overview")
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                AdminKpiCard("Users", "${users.size} (${users.count { it.accountStatus == "ACTIVE" }} active)", Modifier.weight(1f))
                                AdminKpiCard("Wallet Liability", formatInr(totalWalletLiability), Modifier.weight(1f))
                            }
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                AdminKpiCard("Paid Withdrawals", formatInr(totalPaidOut), Modifier.weight(1f))
                                AdminKpiCard("Pending Queues", "Sub:$pendingSubs Sess:$pendingSess WD:$pendingWd", Modifier.weight(1f))
                            }
                        }
                        item {
                            SectionHeader("Recent Audit Logs (${auditLogs.size})")
                        }
                        items(auditLogs.take(20), key = { it.id }) { log ->
                            HunterCard {
                                Text(log.action, style = MaterialTheme.typography.labelMedium, color = GoldBright)
                                Text(log.details, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                Text("${formatTimestamp(log.timestamp)} • Target: ${log.targetId}", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                            }
                        }
                    }
                }

                1 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            GradientPrimaryButton(
                                text = "CREATE NEW CHALLENGE + 12 SECRETS",
                                icon = Icons.Default.Add,
                                onClick = {
                                    editingChallenge = null
                                    showChallengeDialog = true
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        item {
                            SectionHeader("Pending Submissions (${submissions.count { it.status == "PENDING" }})")
                        }
                        items(submissions.take(25), key = { it.id }) { sub ->
                            HunterCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Challenge: ${sub.challengeId}", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                        Text("User: ${sub.uid.take(12)} • Attempt #${sub.attemptNumber}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                        Text("Fragments: ${sub.submittedFragments.joinToString("-")}", style = MaterialTheme.typography.bodySmall, color = GoldSoft)
                                    }
                                    StatusChip(sub.status)
                                }
                                if (sub.status == "PENDING") {
                                    Spacer(Modifier.height(10.dp))
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                val res = adminViewModel.verifyChallengeSubmission(sub)
                                                adminFeedback = res.fold(
                                                    onSuccess = { matched ->
                                                        if (matched) "Verified! Reward credited atomically."
                                                        else "Rejected: sequence did not match secret key."
                                                    },
                                                    onFailure = { it.localizedMessage ?: "Verification error" }
                                                )
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Verify Against Secret Key", color = NavyDeep, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                        item {
                            SectionHeader("All Challenges (${challenges.size})")
                        }
                        items(challenges, key = { it.id }) { ch ->
                            HunterCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(ch.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                        Text("${formatInr(ch.rewardAmount)} • Max ${ch.maxAttempts} attempts", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        StatusChip(ch.status)
                                        IconButton(onClick = {
                                            editingChallenge = ch
                                            showChallengeDialog = true
                                        }) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit challenge", tint = ElectricBlueBright)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            GradientPrimaryButton(
                                text = "ADD SPONSOR WEBSITE",
                                icon = Icons.Default.Add,
                                onClick = {
                                    editingSponsor = null
                                    showSponsorDialog = true
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        item {
                            SectionHeader("Wait & Win Sessions Queue")
                        }
                        items(sessions.take(25), key = { it.id }) { sess ->
                            HunterCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(sess.websiteTitle, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                        Text("User: ${sess.uid.take(12)} • ${formatInr(sess.rewardAmount)}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                    }
                                    StatusChip(sess.status)
                                }
                                if (sess.status in listOf("STARTED", "PENDING_VERIFICATION")) {
                                    Spacer(Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = {
                                                scope.launch {
                                                    val res = adminViewModel.verifyOrRejectSession(sess, true)
                                                    adminFeedback = res.fold(
                                                        onSuccess = { "Session verified and credited." },
                                                        onFailure = { it.localizedMessage }
                                                    )
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Default.Check, contentDescription = null, tint = NavyDeep)
                                            Spacer(Modifier.width(4.dp))
                                            Text("Verify", color = NavyDeep, fontWeight = FontWeight.Bold)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                scope.launch {
                                                    val res = adminViewModel.verifyOrRejectSession(sess, false)
                                                    adminFeedback = res.fold(
                                                        onSuccess = { "Session rejected." },
                                                        onFailure = { it.localizedMessage }
                                                    )
                                                }
                                            },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("Reject", color = CrimsonError)
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            SectionHeader("Sponsor Websites (${sponsors.size})")
                        }
                        items(sponsors, key = { it.id }) { sp ->
                            HunterCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(sp.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                        Text("${sp.durationSeconds}s • ${formatInr(sp.rewardAmount)} • ${sp.websiteUrl}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        StatusChip(sp.status)
                                        IconButton(onClick = {
                                            editingSponsor = sp
                                            showSponsorDialog = true
                                        }) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit sponsor", tint = ElectricBlueBright)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                3 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            SectionHeader("Withdrawal Requests (${withdrawals.size})")
                        }
                        items(withdrawals, key = { it.id }) { wd ->
                            HunterCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(formatInr(wd.amount), style = MaterialTheme.typography.titleLarge, color = GoldSoft)
                                        Text("${wd.accountHolderName} • ${wd.upiId}", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                        Text("User: ${wd.uid.take(12)} • ${formatTimestamp(wd.requestedAt)}", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                                    }
                                    StatusChip(wd.status)
                                }
                                if (wd.status !in listOf("PAID", "REJECTED")) {
                                    Spacer(Modifier.height(10.dp))
                                    GradientPrimaryButton(
                                        text = "REVIEW / PAYOUT",
                                        onClick = { processingWithdrawal = wd },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }

                4 -> {
                    var search by remember { mutableStateOf("") }
                    var blogUrl by remember(appConfig.blogUrl) { mutableStateOf(appConfig.blogUrl) }
                    var blogId by remember(appConfig.blogId) { mutableStateOf(appConfig.blogId) }
                    var fnUrl by remember(appConfig.functionsBaseUrl) { mutableStateOf(appConfig.functionsBaseUrl) }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            HunterCard {
                                Text("Blogger & Backend Configuration", style = MaterialTheme.typography.titleMedium, color = GoldBright)
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(value = blogUrl, onValueChange = { blogUrl = it }, label = { Text("Blogger Website URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(value = blogId, onValueChange = { blogId = it }, label = { Text("Blogger Blog ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(value = fnUrl, onValueChange = { fnUrl = it }, label = { Text("Cloud Functions Base URL (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                Spacer(Modifier.height(10.dp))
                                GradientPrimaryButton(
                                    text = "SAVE PLATFORM CONFIG",
                                    onClick = {
                                        scope.launch {
                                            val res = adminViewModel.savePlatformConfig(
                                                appConfig.copy(blogUrl = blogUrl, blogId = blogId, functionsBaseUrl = fnUrl)
                                            )
                                            adminFeedback = res.fold(
                                                onSuccess = { "Platform config saved." },
                                                onFailure = { it.localizedMessage }
                                            )
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        item {
                            SectionHeader("Pending Referrals (${referrals.count { it.status == "PENDING" }})")
                        }
                        items(referrals.filter { it.status == "PENDING" }, key = { it.id }) { ref ->
                            HunterCard {
                                Text("Referred: ${ref.referredName} -> Referrer: ${ref.referrerCode}", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                adminViewModel.approveReferral(ref, true)
                                                adminFeedback = "Referral approved and credited."
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Approve ₹${ref.rewardAmount.toInt()}", color = NavyDeep) }
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                adminViewModel.approveReferral(ref, false)
                                                adminFeedback = "Referral rejected."
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Reject", color = CrimsonError) }
                                }
                            }
                        }
                        item {
                            OutlinedTextField(
                                value = search,
                                onValueChange = { search = it },
                                label = { Text("Search Registered Users") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        val filteredUsers = users.filter {
                            search.isBlank() ||
                                it.fullName.contains(search, ignoreCase = true) ||
                                it.email.contains(search, ignoreCase = true)
                        }
                        items(filteredUsers, key = { it.uid }) { u ->
                            HunterCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(u.fullName, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                        Text(u.email, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                        Text("Bal: ${formatInr(u.walletBalance)} • Hunts: ${u.completedChallenges}", style = MaterialTheme.typography.bodySmall, color = GoldSoft)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        StatusChip(u.accountStatus)
                                        Spacer(Modifier.height(6.dp))
                                        OutlinedButton(
                                            onClick = {
                                                scope.launch {
                                                    adminViewModel.toggleUserStatus(u)
                                                    adminFeedback = "Updated ${u.fullName} status."
                                                }
                                            }
                                        ) {
                                            Text(if (u.accountStatus == "ACTIVE") "Suspend" else "Activate")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
    }

    if (showChallengeDialog) {
        ChallengeEditorDialog(
            existingChallenge = editingChallenge,
            initialBlogId = appConfig.blogId,
            onLoadSecret = { id -> adminViewModel.getChallengeSecret(id) },
            onFetchBloggerPosts = { bId, key -> adminViewModel.fetchBloggerPosts(bId, key) },
            onSave = { id, t, d, p1t, p1u, p1d, p2t, p2u, p2d, r, ma, st, h, s ->
                adminViewModel.saveChallengeWithSecret(id, t, d, p1t, p1u, p1d, p2t, p2u, p2d, r, ma, st, h, s)
            },
            onDismiss = { showChallengeDialog = false }
        )
    }

    if (showSponsorDialog) {
        SponsorEditorDialog(
            existing = editingSponsor,
            onSave = { id, t, d, url, dur, r, lim, st ->
                adminViewModel.saveSponsorWebsite(id, t, d, url, dur, r, lim, st)
            },
            onDismiss = { showSponsorDialog = false }
        )
    }

    processingWithdrawal?.let { wd ->
        WithdrawalProcessDialog(
            withdrawal = wd,
            onProcess = { st, ref, note -> adminViewModel.processWithdrawal(wd, st, ref, note) },
            onDismiss = { processingWithdrawal = null }
        )
    }
}

@Composable
private fun AdminKpiCard(title: String, value: String, modifier: Modifier = Modifier) {
    HunterCard(modifier = modifier) {
        Text(title, style = MaterialTheme.typography.labelSmall, color = TextMuted)
        Spacer(Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, color = GoldSoft, fontWeight = FontWeight.Bold)
    }
}
