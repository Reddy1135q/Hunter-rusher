package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppNotification
import com.example.data.model.Challenge
import com.example.data.model.UserProfile
import com.example.data.model.WalletTransaction
import com.example.ui.components.GoldRewardBadge
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.HunterCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.formatInr
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.CyberPurple
import com.example.ui.theme.CyberPurpleContainer
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.ElectricBlueContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldSoft
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun HomeScreen(
    profile: UserProfile,
    challenges: List<Challenge>,
    recentTransactions: List<WalletTransaction>,
    notifications: List<AppNotification>,
    onNavigateChallenges: () -> Unit,
    onOpenChallenge: (String) -> Unit,
    onNavigateWaitAndWin: () -> Unit,
    onNavigateRefer: () -> Unit,
    onNavigateLeaderboard: () -> Unit,
    onNavigateWallet: () -> Unit,
    onNavigateNotifications: () -> Unit,
    onNavigateProfile: () -> Unit
) {
    val unreadCount = notifications.count { !it.read }
    val featuredChallenge = challenges.firstOrNull()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Welcome Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_hunter_emblem),
                        contentDescription = "Code Hunter logo",
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Welcome, ${profile.fullName.split(" ").firstOrNull().orEmpty().ifBlank { "Hunter" }}",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = "Ready to crack today's Blogger cipher?",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onNavigateNotifications,
                        modifier = Modifier.testTag("home_notifications_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadCount > 0) {
                                    Badge(containerColor = GoldBright, contentColor = NavyDeep) {
                                        Text("$unreadCount")
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Notifications,
                                contentDescription = "Notifications",
                                tint = TextPrimary
                            )
                        }
                    }
                    IconButton(
                        onClick = onNavigateProfile,
                        modifier = Modifier.testTag("home_profile_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = "Profile",
                            tint = ElectricBlueBright
                        )
                    }
                }
            }
        }

        // Wallet Hero Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.45f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(NavySurfaceElevated, CyberPurpleContainer, NavySurface)
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.AccountBalanceWallet,
                                    contentDescription = null,
                                    tint = GoldBright,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "REWARD WALLET",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextSecondary
                                )
                            }
                            GoldRewardBadge(amountText = "Min Payout ₹50")
                        }

                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = formatInr(profile.walletBalance),
                            style = MaterialTheme.typography.displaySmall,
                            color = GoldSoft
                        )
                        Text(
                            text = "Available & Withdrawable Balance",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )

                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            WalletMiniStat(
                                label = "Total Earned",
                                value = formatInr(profile.totalEarned),
                                modifier = Modifier.weight(1f)
                            )
                            WalletMiniStat(
                                label = "Pending",
                                value = formatInr(profile.pendingBalance),
                                modifier = Modifier.weight(1f)
                            )
                            WalletMiniStat(
                                label = "Withdrawn",
                                value = formatInr(profile.totalWithdrawn),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(Modifier.height(14.dp))
                        OutlinedButton(
                            onClick = onNavigateWallet,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_wallet_button"),
                            border = BorderStroke(1.dp, GoldBright.copy(alpha = 0.55f))
                        ) {
                            Text("Open Wallet & Withdraw", color = GoldSoft)
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = GoldSoft,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // Featured Hidden Code Challenge Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = NavySurface),
                border = BorderStroke(1.dp, NavyBorder)
            ) {
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_hero_hunt),
                            contentDescription = "Hidden Code Challenge banner",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, NavySurface.copy(alpha = 0.92f))
                                    )
                                )
                        )
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GoldRewardBadge(
                                amountText = "Reward ${formatInr(featuredChallenge?.rewardAmount ?: 10.0)}"
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = ElectricBlueContainer
                            ) {
                                Text(
                                    text = "12 Fragments • 2 Posts",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricBlueBright,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = featuredChallenge?.title ?: "HIDDEN CODE CHALLENGE",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = featuredChallenge?.description?.ifBlank {
                                "Find 12 secret code fragments hidden across two Blogger articles and submit them in exact order."
                            } ?: "Find 12 secret code fragments hidden across two Blogger articles and submit them in exact order.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(14.dp))
                        GradientPrimaryButton(
                            text = "START HUNTING",
                            icon = Icons.Default.QrCodeScanner,
                            onClick = {
                                if (featuredChallenge != null) onOpenChallenge(featuredChallenge.id)
                                else onNavigateChallenges()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_start_hunting_button")
                        )
                    }
                }
            }
        }

        // Wait & Win + Refer & Earn Activity Cards
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ActivityActionCard(
                    title = "WAIT & WIN",
                    subtitle = "Complete a verified 30s sponsor website session.",
                    badge = "₹2 / Session",
                    buttonText = "START SESSION",
                    icon = Icons.Default.Timer,
                    accent = ElectricBlue,
                    onClick = onNavigateWaitAndWin,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_wait_win_card")
                )
                ActivityActionCard(
                    title = "REFER & EARN",
                    subtitle = "Invite friends with your code & earn bonus.",
                    badge = "₹5 / Friend",
                    buttonText = "INVITE FRIENDS",
                    icon = Icons.Default.GroupAdd,
                    accent = CyberPurple,
                    onClick = onNavigateRefer,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_refer_card")
                )
            }
        }

        // Daily Activity & Leaderboard Preview
        item {
            SectionHeader(
                title = "Daily Activity",
                subtitle = "${profile.completedChallenges} hunts solved • ${profile.referralCount} referrals",
                trailing = {
                    OutlinedButton(onClick = onNavigateLeaderboard) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = GoldBright,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Ranks", color = TextPrimary)
                    }
                }
            )
        }

        item {
            HunterCard {
                if (recentTransactions.isEmpty()) {
                    Text(
                        text = "No verified rewards yet today. Start a Hidden Code Hunt or 30s Wait & Win session!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                } else {
                    recentTransactions.take(4).forEachIndexed { idx, tx ->
                        if (idx > 0) Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tx.description.ifBlank { tx.transactionType.replace("_", " ") },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary
                                )
                                Text(
                                    text = formatTimestamp(tx.createdAt),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted
                                )
                            }
                            Text(
                                text = (if (tx.amount >= 0) "+" else "") + formatInr(tx.amount),
                                style = MaterialTheme.typography.titleMedium,
                                color = if (tx.amount >= 0) EmeraldSuccess else GoldBright,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WalletMiniStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = NavyAbyssCompatColor.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, NavyBorder)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private val NavyAbyssCompatColor = Color(0xFF060A17)

@Composable
private fun ActivityActionCard(
    title: String,
    subtitle: String,
    badge: String,
    buttonText: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = NavySurface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.16f),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                GoldRewardBadge(amountText = badge)
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                minLines = 2
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = buttonText,
                style = MaterialTheme.typography.labelMedium,
                color = ElectricBlueBright,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
