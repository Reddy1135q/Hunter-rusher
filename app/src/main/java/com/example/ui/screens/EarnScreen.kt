package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.AchievementCatalog
import com.example.data.model.BloggerAppConfig
import com.example.data.model.LeaderboardEntry
import com.example.data.model.ReferralRecord
import com.example.data.model.SponsorWebsite
import com.example.data.model.UserProfile
import com.example.data.model.WebsiteSession
import com.example.data.remote.CloudVerifyResult
import com.example.data.remote.UrlSafety
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GoldRewardBadge
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.HunterCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusChip
import com.example.ui.components.copyToClipboard
import com.example.ui.components.formatInr
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.CyberPurple
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldSoft
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavySurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun EarnHubScreen(
    selectedSubTab: Int,
    onSelectSubTab: (Int) -> Unit,
    profile: UserProfile,
    appConfig: BloggerAppConfig,
    sponsors: List<SponsorWebsite>,
    sessions: List<WebsiteSession>,
    referrals: List<ReferralRecord>,
    leaderboard: List<LeaderboardEntry>,
    onStartSession: suspend (SponsorWebsite, WebsiteSession?) -> Result<String>,
    onCompleteSession: suspend (String) -> Result<CloudVerifyResult>
) {
    var activeSponsorAndSession by remember { mutableStateOf<Pair<SponsorWebsite, String>?>(null) }
    var sessionResultModal by remember { mutableStateOf<Pair<String, String>?>(null) }
    val scope = rememberCoroutineScope()

    activeSponsorAndSession?.let { (sponsor, sessionId) ->
        WaitAndWinActiveSessionView(
            sponsor = sponsor,
            onFinishTimer = {
                scope.launch {
                    val res = onCompleteSession(sessionId)
                    activeSponsorAndSession = null
                    res.fold(
                        onSuccess = { verify ->
                            sessionResultModal = when (verify) {
                                is CloudVerifyResult.Verified ->
                                    "Congratulations!" to "You earned ${formatInr(verify.rewardCredited)}! ${verify.message}"
                                is CloudVerifyResult.Rejected ->
                                    "Session Not Eligible" to verify.message
                                is CloudVerifyResult.QueuedForServer ->
                                    "Session Recorded" to verify.message
                            }
                        },
                        onFailure = { err ->
                            sessionResultModal = "Session Error" to (err.localizedMessage ?: "Verification failed")
                        }
                    )
                }
            },
            onCancel = { activeSponsorAndSession = null }
        )
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(
            selectedTabIndex = selectedSubTab,
            containerColor = NavyDeep,
            contentColor = ElectricBlueBright
        ) {
            Tab(
                selected = selectedSubTab == 0,
                onClick = { onSelectSubTab(0) },
                text = { Text("Wait & Win") }
            )
            Tab(
                selected = selectedSubTab == 1,
                onClick = { onSelectSubTab(1) },
                text = { Text("Refer & Earn") }
            )
            Tab(
                selected = selectedSubTab == 2,
                onClick = { onSelectSubTab(2) },
                text = { Text("Ranks") }
            )
        }

        when (selectedSubTab) {
            0 -> WaitAndWinListContent(
                sponsors = sponsors,
                sessions = sessions,
                onStartSponsor = { sponsor ->
                    val running = sessions.firstOrNull { it.status == "STARTED" }
                    scope.launch {
                        val res = onStartSession(sponsor, running)
                        res.fold(
                            onSuccess = { sid -> activeSponsorAndSession = sponsor to sid },
                            onFailure = { err ->
                                sessionResultModal = "Cannot Start Session" to (err.localizedMessage ?: "Try again later.")
                            }
                        )
                    }
                }
            )
            1 -> ReferAndEarnContent(
                profile = profile,
                appConfig = appConfig,
                referrals = referrals
            )
            2 -> LeaderboardAndAchievementsContent(
                profile = profile,
                leaderboard = leaderboard
            )
        }
    }

    sessionResultModal?.let { (title, msg) ->
        AlertDialog(
            onDismissRequest = { sessionResultModal = null },
            title = { Text(title) },
            text = { Text(msg) },
            confirmButton = {
                TextButton(onClick = { sessionResultModal = null }) { Text("OK") }
            }
        )
    }
}

@Composable
private fun WaitAndWinListContent(
    sponsors: List<SponsorWebsite>,
    sessions: List<WebsiteSession>,
    onStartSponsor: (SponsorWebsite) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Wait & Win Sessions",
                subtitle = "Keep an approved sponsor page open for 30 server-verified seconds"
            )
        }

        if (sponsors.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Default.Language,
                    title = "No Active Sponsor Websites",
                    subtitle = "Approved Wait & Win sponsor sites added by the administrator will appear here."
                )
            }
        } else {
            items(sponsors, key = { it.id }) { sponsor ->
                HunterCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Timer, contentDescription = null, tint = ElectricBlueBright)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${sponsor.durationSeconds}s Session",
                                style = MaterialTheme.typography.labelMedium,
                                color = ElectricBlueBright
                            )
                        }
                        GoldRewardBadge(amountText = formatInr(sponsor.rewardAmount))
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(sponsor.title, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(sponsor.description, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Daily limit: ${sponsor.dailyLimit} eligible sessions",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                    Spacer(Modifier.height(12.dp))
                    GradientPrimaryButton(
                        text = "START SESSION",
                        onClick = { onStartSponsor(sponsor) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("start_sponsor_${sponsor.id}")
                    )
                }
            }
        }

        if (sessions.isNotEmpty()) {
            item {
                SectionHeader(title = "Recent Sessions")
            }
            items(sessions.take(10), key = { it.id }) { sess ->
                HunterCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(sess.websiteTitle, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text(
                                text = "${formatTimestamp(sess.startedAt)} • ${formatInr(sess.rewardAmount)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                        }
                        StatusChip(sess.status)
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun WaitAndWinActiveSessionView(
    sponsor: SponsorWebsite,
    onFinishTimer: () -> Unit,
    onCancel: () -> Unit
) {
    BackHandler(onBack = onCancel)
    val totalSeconds = sponsor.durationSeconds.toInt().coerceAtLeast(10)
    var remaining by remember(sponsor.id) { mutableIntStateOf(totalSeconds) }
    var isCompleting by remember { mutableStateOf(false) }

    LaunchedEffect(sponsor.id) {
        while (remaining > 0) {
            delay(1000L)
            remaining--
        }
        isCompleting = true
        onFinishTimer()
    }

    Scaffold(
        containerColor = NavyDeep,
        topBar = {
            Surface(color = NavySurface, tonalElevation = 4.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onCancel) {
                            Icon(Icons.Default.Close, contentDescription = "Cancel session", tint = TextPrimary)
                        }
                        Column {
                            Text(
                                text = "${totalSeconds} SECONDS CHALLENGE",
                                style = MaterialTheme.typography.titleSmall,
                                color = GoldSoft
                            )
                            Text(
                                text = "Keep this sponsor page open",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (remaining == 0) EmeraldContainer else NavyDeep,
                        border = BorderStroke(1.dp, ElectricBlue)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isCompleting) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Text(
                                    text = "00:${remaining.toString().padStart(2, '0')}",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = GoldBright
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (UrlSafety.isSafeWebUrl(sponsor.websiteUrl)) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val url = request?.url?.toString().orEmpty()
                                    return !UrlSafety.isSafeWebUrl(url)
                                }
                            }
                            loadUrl(sponsor.websiteUrl.trim())
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Invalid sponsor URL", color = TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun ReferAndEarnContent(
    profile: UserProfile,
    appConfig: BloggerAppConfig,
    referrals: List<ReferralRecord>
) {
    val context = LocalContext.current
    val inviteText = "Join Hidden Code Hunter! Solve Blogger code hunts & Wait & Win to earn rewards. Use my referral code: ${profile.referralCode}"

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            HunterCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.GroupAdd, contentDescription = null, tint = CyberPurple)
                        Spacer(Modifier.width(8.dp))
                        Text("Refer & Earn", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    }
                    GoldRewardBadge(amountText = "${formatInr(appConfig.referralReward)} / Friend")
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Earn ${formatInr(appConfig.referralReward)} after your referred friend registers, verifies their account, and completes their first eligible challenge.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = NavyDeep,
                    border = BorderStroke(1.dp, GoldBright.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("YOUR REFERRAL CODE", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = profile.referralCode,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = GoldBright
                                )
                            )
                        }
                        IconButton(
                            onClick = { copyToClipboard(context, "Referral Code", profile.referralCode) },
                            modifier = Modifier.testTag("copy_referral_button")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy referral code", tint = ElectricBlueBright)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                action = Intent.ACTION_SEND
                                putExtra(Intent.EXTRA_TEXT, inviteText)
                                type = "text/plain"
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share Invitation"))
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share")
                    }
                    Button(
                        onClick = {
                            try {
                                val waIntent = Intent(Intent.ACTION_VIEW).apply {
                                    data = Uri.parse("https://wa.me/?text=${Uri.encode(inviteText)}")
                                }
                                context.startActivity(waIntent)
                            } catch (_: Exception) {
                                Toast.makeText(context, "WhatsApp unavailable", Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("WhatsApp", color = NavyDeep, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Your Referrals (${referrals.size})",
                subtitle = "Verified: ${referrals.count { it.status == "VERIFIED" }} • Pending: ${referrals.count { it.status == "PENDING" }}"
            )
        }

        if (referrals.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Default.GroupAdd,
                    title = "No Referrals Yet",
                    subtitle = "Share your referral code with friends to start earning referral rewards."
                )
            }
        } else {
            items(referrals, key = { it.id }) { ref ->
                HunterCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(ref.referredName.ifBlank { "Invited Hunter" }, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text(
                                text = "${formatTimestamp(ref.createdAt)} • ${formatInr(ref.rewardAmount)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                        }
                        StatusChip(ref.status)
                    }
                }
            }
        }
    }
}

@Composable
private fun LeaderboardAndAchievementsContent(
    profile: UserProfile,
    leaderboard: List<LeaderboardEntry>
) {
    val myEntry = leaderboard.firstOrNull { it.uid == profile.uid }
    val earnedIds = myEntry?.achievements?.toSet() ?: emptySet()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Achievements",
                subtitle = "${earnedIds.size} / ${AchievementCatalog.all.size} unlocked"
            )
        }

        items(AchievementCatalog.all, key = { it.id }) { badge ->
            val unlocked = badge.id in earnedIds
            HunterCard(
                borderColor = if (unlocked) GoldBright.copy(alpha = 0.55f) else NavySurface
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Surface(
                            shape = CircleShape,
                            color = if (unlocked) GoldBright.copy(alpha = 0.18f) else NavyDeep,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (unlocked) Icons.Default.Verified else Icons.Default.EmojiEvents,
                                    contentDescription = null,
                                    tint = if (unlocked) GoldBright else TextMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(badge.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text(badge.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                    StatusChip(if (unlocked) "UNLOCKED" else badge.requirementText)
                }
            }
        }

        item {
            SectionHeader(
                title = "Top Code Hunters",
                subtitle = "Server-verified rankings"
            )
        }

        if (leaderboard.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Default.EmojiEvents,
                    title = "Leaderboard Updating",
                    subtitle = "Complete challenges to climb to the top of the hunter board."
                )
            }
        } else {
            itemsIndexed(leaderboard.take(25), key = { _, item -> item.uid }) { idx, entry ->
                HunterCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "#${idx + 1}",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (idx < 3) GoldBright else ElectricBlueBright,
                                modifier = Modifier.width(36.dp)
                            )
                            Column {
                                Text(entry.displayName, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text(
                                    text = "${entry.completedChallenges} hunts • ${entry.achievements.size} badges",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted
                                )
                            }
                        }
                        GoldRewardBadge(amountText = "${entry.totalPoints} pts")
                    }
                }
            }
        }
    }
}
