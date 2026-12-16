package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.model.Challenge
import com.example.data.model.ChallengeSecret
import com.example.data.model.SponsorWebsite
import com.example.data.model.WithdrawalRequest
import com.example.data.remote.BloggerPostSummary
import com.example.ui.components.formatInr
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.GoldBright
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@Composable
fun ChallengeEditorDialog(
    existingChallenge: Challenge?,
    initialBlogId: String,
    onLoadSecret: suspend (String) -> ChallengeSecret?,
    onFetchBloggerPosts: suspend (String, String) -> Result<List<BloggerPostSummary>>,
    onSave: suspend (
        existingId: String?,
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
    ) -> Result<Unit>,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf(existingChallenge?.title ?: "") }
    var description by remember { mutableStateOf(existingChallenge?.description ?: "") }
    var post1Title by remember { mutableStateOf(existingChallenge?.post1Title ?: "") }
    var post1Url by remember { mutableStateOf(existingChallenge?.post1Url ?: "") }
    var post1Desc by remember { mutableStateOf(existingChallenge?.post1Description ?: "Fragments 1–6 hidden inside this article.") }
    var post2Title by remember { mutableStateOf(existingChallenge?.post2Title ?: "") }
    var post2Url by remember { mutableStateOf(existingChallenge?.post2Url ?: "") }
    var post2Desc by remember { mutableStateOf(existingChallenge?.post2Description ?: "Fragments 7–12 hidden inside this article.") }
    var rewardStr by remember { mutableStateOf((existingChallenge?.rewardAmount ?: 10.0).toInt().toString()) }
    var attemptsStr by remember { mutableStateOf((existingChallenge?.maxAttempts ?: 5L).toString()) }
    var status by remember { mutableStateOf(existingChallenge?.status ?: "PUBLISHED") }

    val hints = remember {
        mutableStateListOf(*Array(12) { idx ->
            existingChallenge?.hints?.getOrElse(idx) { "Clue for fragment #${idx + 1}" }
                ?: "Clue for fragment #${idx + 1}"
        })
    }
    val secretFragments = remember { mutableStateListOf(*Array(12) { "" }) }

    LaunchedEffect(existingChallenge?.id) {
        if (existingChallenge != null) {
            val sec = onLoadSecret(existingChallenge.id)
            sec?.orderedFragments?.forEachIndexed { idx, frag ->
                if (idx < 12) secretFragments[idx] = frag
            }
        }
    }

    var bloggerApiKey by remember { mutableStateOf("") }
    var fetchedPosts by remember { mutableStateOf<List<BloggerPostSummary>>(emptyList()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(if (existingChallenge == null) "Create Code Hunt" else "Edit Code Hunt") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Challenge Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())

                if (initialBlogId.isNotBlank()) {
                    Text("Optional: Auto-fill from Blogger API", style = MaterialTheme.typography.labelSmall, color = ElectricBlueBright)
                    OutlinedTextField(value = bloggerApiKey, onValueChange = { bloggerApiKey = it }, label = { Text("Blogger API Key (not saved in public config)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val res = onFetchBloggerPosts(initialBlogId, bloggerApiKey)
                                res.onSuccess { posts ->
                                    fetchedPosts = posts
                                    if (posts.isNotEmpty()) {
                                        post1Title = posts[0].title
                                        post1Url = posts[0].url
                                    }
                                    if (posts.size > 1) {
                                        post2Title = posts[1].title
                                        post2Url = posts[1].url
                                    }
                                }.onFailure { errorMsg = it.localizedMessage }
                            }
                        }
                    ) {
                        Text("Fetch Latest 2 Blogger Posts")
                    }
                    if (fetchedPosts.isNotEmpty()) {
                        Text("Loaded ${fetchedPosts.size} posts from Blog ID $initialBlogId", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }

                OutlinedTextField(value = post1Title, onValueChange = { post1Title = it }, label = { Text("Post 1 Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = post1Url, onValueChange = { post1Url = it }, label = { Text("Post 1 Blogger URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = post1Desc, onValueChange = { post1Desc = it }, label = { Text("Post 1 Description") }, modifier = Modifier.fillMaxWidth())

                OutlinedTextField(value = post2Title, onValueChange = { post2Title = it }, label = { Text("Post 2 Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = post2Url, onValueChange = { post2Url = it }, label = { Text("Post 2 Blogger URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = post2Desc, onValueChange = { post2Desc = it }, label = { Text("Post 2 Description") }, modifier = Modifier.fillMaxWidth())

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = rewardStr, onValueChange = { rewardStr = it }, label = { Text("Reward (₹)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = attemptsStr, onValueChange = { attemptsStr = it }, label = { Text("Max Attempts") }, singleLine = true, modifier = Modifier.weight(1f))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("PUBLISHED", "DRAFT", "ARCHIVED").forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st) }
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))
                Text("12 Secret Fragments & Hints (Stored Securely)", style = MaterialTheme.typography.titleSmall, color = GoldBright)
                for (i in 0 until 12) {
                    val postTag = if (i < 6) "P1" else "P2"
                    OutlinedTextField(
                        value = secretFragments[i],
                        onValueChange = { secretFragments[i] = it },
                        label = { Text("$postTag Secret Fragment #${i + 1}") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = hints[i],
                        onValueChange = { hints[i] = it },
                        label = { Text("Hint #${i + 1}") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (errorMsg != null) {
                    Text(errorMsg.orEmpty(), style = MaterialTheme.typography.bodySmall, color = CrimsonError)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving,
                onClick = {
                    saving = true
                    errorMsg = null
                    scope.launch {
                        val res = onSave(
                            existingChallenge?.id,
                            title,
                            description,
                            post1Title,
                            post1Url,
                            post1Desc,
                            post2Title,
                            post2Url,
                            post2Desc,
                            rewardStr.toDoubleOrNull() ?: 10.0,
                            attemptsStr.toLongOrNull() ?: 5L,
                            status,
                            hints.toList(),
                            secretFragments.toList()
                        )
                        saving = false
                        res.fold(
                            onSuccess = { onDismiss() },
                            onFailure = { err -> errorMsg = err.localizedMessage ?: "Save failed" }
                        )
                    }
                }
            ) {
                Text(if (saving) "Saving..." else "Save Challenge")
            }
        },
        dismissButton = {
            OutlinedButton(enabled = !saving, onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun SponsorEditorDialog(
    existing: SponsorWebsite?,
    onSave: suspend (String?, String, String, String, Long, Double, Long, String) -> Result<Unit>,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var url by remember { mutableStateOf(existing?.websiteUrl ?: "https://") }
    var durationStr by remember { mutableStateOf((existing?.durationSeconds ?: 30L).toString()) }
    var rewardStr by remember { mutableStateOf((existing?.rewardAmount ?: 2.0).toInt().toString()) }
    var limitStr by remember { mutableStateOf((existing?.dailyLimit ?: 5L).toString()) }
    var status by remember { mutableStateOf(existing?.status ?: "ACTIVE") }
    var saving by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(if (existing == null) "Add Sponsor Website" else "Edit Sponsor Website") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Sponsor Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("Website URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = durationStr, onValueChange = { durationStr = it }, label = { Text("Seconds") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = rewardStr, onValueChange = { rewardStr = it }, label = { Text("Reward ₹") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = limitStr, onValueChange = { limitStr = it }, label = { Text("Daily Cap") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ACTIVE", "INACTIVE").forEach { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st) })
                    }
                }
                if (errorMsg != null) Text(errorMsg.orEmpty(), color = CrimsonError, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving,
                onClick = {
                    saving = true
                    errorMsg = null
                    scope.launch {
                        val res = onSave(
                            existing?.id,
                            title,
                            description,
                            url,
                            durationStr.toLongOrNull() ?: 30L,
                            rewardStr.toDoubleOrNull() ?: 2.0,
                            limitStr.toLongOrNull() ?: 5L,
                            status
                        )
                        saving = false
                        res.fold(
                            onSuccess = { onDismiss() },
                            onFailure = { errorMsg = it.localizedMessage ?: "Save failed" }
                        )
                    }
                }
            ) {
                Text(if (saving) "Saving..." else "Save")
            }
        },
        dismissButton = {
            OutlinedButton(enabled = !saving, onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun WithdrawalProcessDialog(
    withdrawal: WithdrawalRequest,
    onProcess: suspend (String, String, String) -> Result<Unit>,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var selectedStatus by remember { mutableStateOf("APPROVED") }
    var paymentRef by remember { mutableStateOf(withdrawal.paymentReference) }
    var adminNote by remember { mutableStateOf(withdrawal.adminNote) }
    var saving by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("Process Withdrawal ${formatInr(withdrawal.amount)}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${withdrawal.accountHolderName} • ${withdrawal.upiId}", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("UNDER_REVIEW", "APPROVED", "PAID", "REJECTED").forEach { st ->
                        FilterChip(
                            selected = selectedStatus == st,
                            onClick = { selectedStatus = st },
                            label = { Text(st.take(8)) }
                        )
                    }
                }
                OutlinedTextField(
                    value = paymentRef,
                    onValueChange = { paymentRef = it },
                    label = { Text("UPI / Payout Reference (required for PAID)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = adminNote,
                    onValueChange = { adminNote = it },
                    label = { Text("Admin Note") },
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) Text(errorMsg.orEmpty(), color = CrimsonError, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving,
                onClick = {
                    saving = true
                    errorMsg = null
                    scope.launch {
                        val res = onProcess(selectedStatus, paymentRef, adminNote)
                        saving = false
                        res.fold(
                            onSuccess = { onDismiss() },
                            onFailure = { errorMsg = it.localizedMessage ?: "Failed" }
                        )
                    }
                }
            ) {
                Text(if (saving) "Updating..." else "Confirm $selectedStatus")
            }
        },
        dismissButton = {
            OutlinedButton(enabled = !saving, onClick = onDismiss) { Text("Cancel") }
        }
    )
}
