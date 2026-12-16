package com.example.ui.screens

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.BloggerAppConfig
import com.example.data.model.UserProfile
import com.example.data.model.WalletTransaction
import com.example.data.model.WithdrawalRequest
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.HunterCard
import com.example.ui.components.SecurityNoticeBanner
import com.example.ui.components.StatusChip
import com.example.ui.components.formatInr
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldSoft
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@Composable
fun WalletScreen(
    profile: UserProfile,
    appConfig: BloggerAppConfig,
    transactions: List<WalletTransaction>,
    withdrawals: List<WithdrawalRequest>,
    onRequestWithdrawal: suspend (holderName: String, upiId: String, amount: Double, availableBalance: Double) -> Result<Unit>
) {
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(0) }
    var showWithdrawDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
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
                            Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = GoldBright)
                            Spacer(Modifier.width(8.dp))
                            Text("Wallet Ledger", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        }
                        Text(
                            text = "Min ${formatInr(appConfig.minWithdrawal)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricBlueBright
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = formatInr(profile.walletBalance),
                        style = MaterialTheme.typography.displaySmall,
                        color = GoldSoft
                    )
                    Text(
                        text = "Available Balance (Server-Verified Ledger)",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Pending", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            Text(formatInr(profile.pendingBalance), style = MaterialTheme.typography.titleMedium, color = GoldBright)
                        }
                        Column {
                            Text("Lifetime Earned", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            Text(formatInr(profile.totalEarned), style = MaterialTheme.typography.titleMedium, color = EmeraldSuccess)
                        }
                        Column {
                            Text("Withdrawn", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            Text(formatInr(profile.totalWithdrawn), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    GradientPrimaryButton(
                        text = "REQUEST WITHDRAWAL",
                        icon = Icons.Default.Payments,
                        onClick = { showWithdrawDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_withdrawal_button")
                    )
                }
            }

            item {
                SecurityNoticeBanner(
                    "UPI payouts are reviewed by the administrator or an authorized payout provider before funds are marked PAID. Never trust third-party balance edits."
                )
            }

            item {
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = NavyDeep,
                    contentColor = ElectricBlueBright
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Transactions (${transactions.size})") }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Withdrawals (${withdrawals.size})") }
                    )
                }
            }

            if (selectedTab == 0) {
                if (transactions.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.AutoMirrored.Filled.ReceiptLong,
                            title = "No Transactions Yet",
                            subtitle = "Completed challenge, Wait & Win, and referral rewards appear here."
                        )
                    }
                } else {
                    items(transactions, key = { it.id }) { tx ->
                        HunterCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tx.transactionType.replace("_", " "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ElectricBlueBright
                                    )
                                    Text(tx.description, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                    Text(
                                        text = "${formatTimestamp(tx.createdAt)} • ID: ${tx.id}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = TextMuted
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = (if (tx.amount >= 0) "+" else "") + formatInr(tx.amount),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (tx.amount >= 0) EmeraldSuccess else CrimsonError,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    StatusChip(tx.status)
                                }
                            }
                        }
                    }
                }
            } else {
                if (withdrawals.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Default.Payments,
                            title = "No Withdrawal Requests",
                            subtitle = "Once you reach ${formatInr(appConfig.minWithdrawal)}, tap Request Withdrawal above."
                        )
                    }
                } else {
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
                                    Text(formatTimestamp(wd.requestedAt), style = MaterialTheme.typography.bodySmall, color = TextMuted)
                                    if (wd.paymentReference.isNotBlank()) {
                                        Text(
                                            text = "Payout Ref: ${wd.paymentReference}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = EmeraldSuccess
                                        )
                                    }
                                    if (wd.adminNote.isNotBlank()) {
                                        Text(
                                            text = "Note: ${wd.adminNote}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                    }
                                }
                                StatusChip(wd.status)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showWithdrawDialog) {
        var holderName by remember { mutableStateOf(profile.fullName) }
        var upiId by remember { mutableStateOf("") }
        var amountStr by remember { mutableStateOf("") }
        var isSubmitting by remember { mutableStateOf(false) }
        var errorMsg by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { if (!isSubmitting) showWithdrawDialog = false },
            title = { Text("Request UPI Withdrawal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Available: ${formatInr(profile.walletBalance)} • Min: ${formatInr(appConfig.minWithdrawal)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = GoldBright
                    )
                    OutlinedTextField(
                        value = holderName,
                        onValueChange = { holderName = it },
                        label = { Text("Account Holder Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = upiId,
                        onValueChange = { upiId = it },
                        label = { Text("UPI ID") },
                        placeholder = { Text("yourname@okaxis") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("withdraw_upi_input")
                    )
                    OutlinedTextField(
                        value = amountStr,
                        onValueChange = { amountStr = it },
                        label = { Text("Withdrawal Amount (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("withdraw_amount_input")
                    )
                    if (errorMsg != null) {
                        Text(errorMsg.orEmpty(), style = MaterialTheme.typography.bodySmall, color = CrimsonError)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isSubmitting,
                    onClick = {
                        val amt = amountStr.toDoubleOrNull()
                        if (amt == null) {
                            errorMsg = "Enter a valid numeric amount."
                            return@TextButton
                        }
                        isSubmitting = true
                        errorMsg = null
                        scope.launch {
                            val res = onRequestWithdrawal(holderName, upiId, amt, profile.walletBalance)
                            isSubmitting = false
                            res.fold(
                                onSuccess = { showWithdrawDialog = false },
                                onFailure = { err -> errorMsg = err.localizedMessage ?: "Request failed" }
                            )
                        }
                    }
                ) {
                    Text(if (isSubmitting) "Submitting..." else "Submit Request")
                }
            },
            dismissButton = {
                OutlinedButton(enabled = !isSubmitting, onClick = { showWithdrawDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
