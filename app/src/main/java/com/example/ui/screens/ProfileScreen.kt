package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AppNotification
import com.example.data.model.UserProfile
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.HunterCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusChip
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    profile: UserProfile,
    unreadNotifications: Int,
    onUpdateProfile: suspend (fullName: String, phone: String) -> Result<Unit>,
    onOpenNotifications: () -> Unit,
    onSignOut: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var fullName by remember(profile.fullName) { mutableStateOf(profile.fullName) }
    var phone by remember(profile.phone) { mutableStateOf(profile.phone) }
    var saving by remember { mutableStateOf(false) }
    var saveFeedback by remember { mutableStateOf<String?>(null) }
    var infoDialog by remember { mutableStateOf<Pair<String, String>?>(null) }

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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(profile.fullName, style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                        Text(profile.email, style = MaterialTheme.typography.bodySmall, color = ElectricBlueBright)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "ID: ${profile.uid.take(12)} • Code: ${profile.referralCode}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = TextMuted
                        )
                    }
                    StatusChip(profile.accountStatus)
                }
            }
        }

        item {
            HunterCard {
                Text("Edit Account Details", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Full Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Mobile Number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (saveFeedback != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(saveFeedback.orEmpty(), style = MaterialTheme.typography.bodySmall, color = EmeraldSuccess)
                }
                Spacer(Modifier.height(12.dp))
                GradientPrimaryButton(
                    text = if (saving) "SAVING..." else "SAVE PROFILE",
                    enabled = !saving && fullName.isNotBlank(),
                    onClick = {
                        saving = true
                        saveFeedback = null
                        scope.launch {
                            val res = onUpdateProfile(fullName, phone)
                            saving = false
                            saveFeedback = res.fold(
                                onSuccess = { "Profile updated." },
                                onFailure = { it.localizedMessage ?: "Failed to update." }
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            HunterCard {
                ProfileMenuRow(
                    icon = Icons.Default.Notifications,
                    title = "Notifications ($unreadNotifications unread)",
                    onClick = onOpenNotifications
                )
                Spacer(Modifier.height(8.dp))
                ProfileMenuRow(
                    icon = Icons.AutoMirrored.Filled.HelpOutline,
                    title = "Help & Support",
                    onClick = {
                        infoDialog = "Help & Support" to
                            "1. Open active challenges and read each fragment hint.\n" +
                            "2. Tap OPEN ARTICLE to visit both Blogger posts and collect all 12 fragments.\n" +
                            "3. Submit all 12 fragments in exact order.\n" +
                            "4. Complete 30s Wait & Win sessions on approved sponsor sites.\n" +
                            "5. Request UPI payouts once your available balance reaches ₹50."
                    }
                )
                Spacer(Modifier.height(8.dp))
                ProfileMenuRow(
                    icon = Icons.Default.Policy,
                    title = "Privacy Policy",
                    onClick = {
                        infoDialog = "Privacy Policy" to
                            "Hidden Code Hunter authenticates via Google Sign-In and stores only your profile, referral attribution, challenge progress, and payout requests in Cloud Firestore protected by per-user security rules. Your UPI details are only accessible to you and authorized administrators for payout settlement."
                    }
                )
                Spacer(Modifier.height(8.dp))
                ProfileMenuRow(
                    icon = Icons.Default.Description,
                    title = "Terms & Conditions",
                    onClick = {
                        infoDialog = "Terms & Conditions" to
                            "• One account per person. Self-referrals, automated scripts, or duplicate accounts result in suspension.\n" +
                            "• Challenge rewards and Wait & Win credits require server verification.\n" +
                            "• Withdrawals require a minimum available balance of ₹50 and valid UPI details."
                    }
                )
            }
        }

        item {
            Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonError),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Sign Out", fontWeight = FontWeight.Bold)
            }
        }
    }

    infoDialog?.let { (title, body) ->
        AlertDialog(
            onDismissRequest = { infoDialog = null },
            title = { Text(title) },
            text = { Text(body) },
            confirmButton = {
                TextButton(onClick = { infoDialog = null }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun ProfileMenuRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = ElectricBlueBright, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Text(title, color = TextPrimary)
        }
    }
}

@Composable
fun NotificationsScreen(
    notifications: List<AppNotification>,
    onMarkRead: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
                SectionHeader(title = "Notifications", subtitle = "${notifications.count { !it.read }} unread")
            }
        }

        if (notifications.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Default.Notifications,
                    title = "All Caught Up",
                    subtitle = "Challenge launches, reward credits, and withdrawal updates will appear here."
                )
            }
        } else {
            items(notifications, key = { it.id }) { notif ->
                HunterCard(
                    borderColor = if (!notif.read) ElectricBlueBright.copy(alpha = 0.6f) else TextMuted.copy(alpha = 0.25f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { if (!notif.read) onMarkRead(notif.id) },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(notif.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Spacer(Modifier.height(4.dp))
                            Text(notif.message, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            Spacer(Modifier.height(4.dp))
                            Text(formatTimestamp(notif.createdAt), style = MaterialTheme.typography.bodySmall, color = TextMuted)
                        }
                        StatusChip(if (notif.read) "READ" else "NEW")
                    }
                }
            }
        }
    }
}
