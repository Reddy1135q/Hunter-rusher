package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Challenge
import com.example.data.model.ChallengeCompletion
import com.example.data.model.ChallengeDraft
import com.example.data.model.ChallengeSubmission
import com.example.data.remote.CloudVerifyResult
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GoldRewardBadge
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.HunterCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusChip
import com.example.ui.components.formatInr
import com.example.ui.components.formatTimestamp
import com.example.ui.components.openExternalUrl
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CyberPurple
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldSoft
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

@Composable
fun ChallengesListScreen(
    challenges: List<Challenge>,
    completions: List<ChallengeCompletion>,
    submissions: List<ChallengeSubmission>,
    onSelectChallenge: (Challenge) -> Unit
) {
    val completedIds = remember(completions) { completions.map { it.challengeId }.toSet() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Hidden Code Challenges",
                subtitle = "Collect 12 fragments across two Blogger posts in exact order"
            )
        }

        if (challenges.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Default.Key,
                    title = "No Published Challenges Yet",
                    subtitle = "When the administrator publishes a Blogger code hunt challenge, it will appear here automatically."
                )
            }
        } else {
            items(challenges, key = { it.id }) { challenge ->
                val isCompleted = challenge.id in completedIds
                val attemptsUsed = submissions.count { it.challengeId == challenge.id }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectChallenge(challenge) }
                        .testTag("challenge_card_${challenge.id}"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = NavySurface),
                    border = BorderStroke(
                        1.dp,
                        if (isCompleted) EmeraldSuccess.copy(alpha = 0.5f) else NavyBorder
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "ID: ${challenge.id}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (isCompleted) {
                                    StatusChip("VERIFIED")
                                }
                                GoldRewardBadge(amountText = formatInr(challenge.rewardAmount))
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = challenge.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = challenge.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Attempts: $attemptsUsed / ${challenge.maxAttempts}",
                                style = MaterialTheme.typography.labelMedium,
                                color = ElectricBlueBright
                            )
                            Text(
                                text = "Expires: ${formatTimestamp(challenge.endDate)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        GradientPrimaryButton(
                            text = if (isCompleted) "VIEW COMPLETED HUNT" else "START HUNTING",
                            onClick = { onSelectChallenge(challenge) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ChallengeDetailScreen(
    challenge: Challenge,
    draftFlow: Flow<ChallengeDraft?>,
    submissions: List<ChallengeSubmission>,
    isCompleted: Boolean,
    onSaveDraft: suspend (fragments: List<String>, openedPost1: Boolean, openedPost2: Boolean) -> Result<Unit>,
    onClearDraft: suspend () -> Result<Unit>,
    onSubmitCode: suspend (fragments: List<String>, attemptNumber: Int) -> Result<CloudVerifyResult>,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val draft by draftFlow.collectAsStateWithLifecycle(initialValue = null)

    val fragments = remember(challenge.id) { mutableStateListOf(*Array(12) { "" }) }
    var openedPost1 by remember(challenge.id) { mutableStateOf(false) }
    var openedPost2 by remember(challenge.id) { mutableStateOf(false) }
    var hasLoadedDraft by remember(challenge.id) { mutableStateOf(false) }

    LaunchedEffect(draft) {
        val d = draft
        if (d != null && !hasLoadedDraft) {
            d.fragments.forEachIndexed { idx, value ->
                if (idx < 12) fragments[idx] = value
            }
            openedPost1 = d.openedPost1
            openedPost2 = d.openedPost2
            hasLoadedDraft = true
        }
    }

    var isSubmitting by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var showPreviewDialog by remember { mutableStateOf(false) }
    var resultModal by remember { mutableStateOf<Pair<String, String>?>(null) }

    val challengeSubmissions = remember(submissions, challenge.id) {
        submissions.filter { it.challengeId == challenge.id }
    }
    val usedAttempts = challengeSubmissions.size
    val collectedCount = fragments.count { it.isNotBlank() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Back Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("challenge_back_button")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = TextPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = challenge.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = "Challenge ID: ${challenge.id} • ${challenge.status}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                GoldRewardBadge(amountText = formatInr(challenge.rewardAmount))
            }
        }

        // Progress & Attempt Summary
        item {
            HunterCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Collected: $collectedCount / 12 Fragments",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Attempts: $usedAttempts / ${challenge.maxAttempts}",
                        style = MaterialTheme.typography.labelMedium,
                        color = GoldBright
                    )
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { collectedCount / 12f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp),
                    color = ElectricBlue,
                    trackColor = NavySurfaceElevated
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Expires ${formatTimestamp(challenge.endDate)} • Fragments are verified strictly on the server.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                if (isCompleted) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = EmeraldContainer
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Verified, contentDescription = null, tint = EmeraldSuccess)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Challenge Completed! ${formatInr(challenge.rewardAmount)} credited.",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldSuccess
                            )
                        }
                    }
                }
            }
        }

        // Blogger Post 1 & Post 2 Cards
        item {
            BloggerArticleCard(
                label = "POST 1 • FRAGMENTS 1 – 6",
                title = challenge.post1Title.ifBlank { "Blogger Article #1" },
                description = challenge.post1Description.ifBlank { "Search carefully for the first 6 hidden code fragments." },
                opened = openedPost1,
                onOpen = {
                    openedPost1 = true
                    scope.launch { onSaveDraft(fragments.toList(), true, openedPost2) }
                    openExternalUrl(context, challenge.post1Url)
                },
                testTag = "open_post1_button"
            )
        }

        item {
            BloggerArticleCard(
                label = "POST 2 • FRAGMENTS 7 – 12",
                title = challenge.post2Title.ifBlank { "Blogger Article #2" },
                description = challenge.post2Description.ifBlank { "Find the remaining 6 fragments hidden in the second post." },
                opened = openedPost2,
                onOpen = {
                    openedPost2 = true
                    scope.launch { onSaveDraft(fragments.toList(), openedPost1, true) }
                    openExternalUrl(context, challenge.post2Url)
                },
                testTag = "open_post2_button"
            )
        }

        // 12 Fragment Slots with Individual Clues
        item {
            SectionHeader(
                title = "Fragment Collection (1–12)",
                subtitle = "Follow each clue and enter fragments in exact order"
            )
        }

        items(12) { index ->
            val hint = challenge.hints.getOrElse(index) { "Search the article carefully." }
            val value = fragments[index]
            val postBadge = if (index < 6) "Post 1" else "Post 2"
            HunterCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Fragment #${index + 1}",
                            style = MaterialTheme.typography.titleSmall,
                            color = ElectricBlueBright
                        )
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = NavySurfaceElevated
                        ) {
                            Text(
                                text = postBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (value.isNotBlank()) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Entered",
                            tint = EmeraldSuccess,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Text(
                            text = "[Not found]",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Clue: $hint",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = value,
                    onValueChange = { input ->
                        if (input.length <= 24) fragments[index] = input
                    },
                    placeholder = { Text("Enter fragment ${index + 1}") },
                    singleLine = true,
                    enabled = !isCompleted,
                    textStyle = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        color = GoldSoft
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fragment_input_${index + 1}")
                )
            }
        }

        // Actions: Save, Clear, Preview, Submit
        item {
            HunterCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val res = onSaveDraft(fragments.toList(), openedPost1, openedPost2)
                                statusMessage = res.fold(
                                    onSuccess = { "Progress saved to your account." },
                                    onFailure = { it.localizedMessage ?: "Could not save draft." }
                                )
                            }
                        },
                        enabled = !isCompleted,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save")
                    }
                    OutlinedButton(
                        onClick = {
                            for (i in 0 until 12) fragments[i] = ""
                            scope.launch {
                                onClearDraft()
                                statusMessage = "All 12 fragment slots cleared."
                            }
                        },
                        enabled = !isCompleted,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Clear")
                    }
                    OutlinedButton(
                        onClick = { showPreviewDialog = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Preview, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Preview")
                    }
                }

                if (statusMessage != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = statusMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = ElectricBlueBright
                    )
                }

                Spacer(Modifier.height(12.dp))
                val canSubmit = !isCompleted && !isSubmitting &&
                    collectedCount == 12 && usedAttempts < challenge.maxAttempts

                GradientPrimaryButton(
                    text = if (isSubmitting) "VERIFYING ON SERVER..." else "SUBMIT COMPLETE CODE",
                    enabled = canSubmit,
                    onClick = {
                        isSubmitting = true
                        statusMessage = null
                        scope.launch {
                            val res = onSubmitCode(fragments.toList(), usedAttempts + 1)
                            isSubmitting = false
                            res.fold(
                                onSuccess = { verifyResult ->
                                    resultModal = when (verifyResult) {
                                        is CloudVerifyResult.Verified ->
                                            "Code Verified!" to "${verifyResult.message} (${formatInr(verifyResult.rewardCredited)} credited)"
                                        is CloudVerifyResult.Rejected ->
                                            "Incorrect Sequence" to verifyResult.message
                                        is CloudVerifyResult.QueuedForServer ->
                                            "Submitted for Verification" to verifyResult.message
                                    }
                                },
                                onFailure = { err ->
                                    statusMessage = err.localizedMessage ?: "Submission failed"
                                }
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("submit_complete_code_button")
                )
            }
        }

        // Recent Submissions History for this Challenge
        if (challengeSubmissions.isNotEmpty()) {
            item {
                SectionHeader(title = "Your Submissions")
            }
            items(challengeSubmissions, key = { it.id }) { sub ->
                HunterCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Attempt #${sub.attemptNumber}",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                            Text(
                                text = formatTimestamp(sub.submittedAt),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                        }
                        StatusChip(sub.status)
                    }
                    if (sub.reviewNote.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = sub.reviewNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (sub.status == "REJECTED") CrimsonError else EmeraldSuccess
                        )
                    }
                }
            }
        }
    }

    if (showPreviewDialog) {
        AlertDialog(
            onDismissRequest = { showPreviewDialog = false },
            title = { Text("Collected Sequence Preview") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = fragments.mapIndexed { idx, s ->
                            "${idx + 1}: ${s.ifBlank { "[Not found]" }}"
                        }.joinToString("\n"),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Joined: ${fragments.joinToString("-") { it.ifBlank { "?" } }}",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            color = GoldBright
                        )
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showPreviewDialog = false }) { Text("Close") }
            }
        )
    }

    resultModal?.let { (title, message) ->
        AlertDialog(
            onDismissRequest = { resultModal = null },
            title = { Text(title) },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = { resultModal = null }) { Text("OK") }
            }
        )
    }
}

@Composable
private fun BloggerArticleCard(
    label: String,
    title: String,
    description: String,
    opened: Boolean,
    onOpen: () -> Unit,
    testTag: String
) {
    HunterCard(borderColor = if (opened) ElectricBlue.copy(alpha = 0.55f) else CyberPurple.copy(alpha = 0.4f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Filled.Article, contentDescription = null, tint = ElectricBlueBright, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = ElectricBlueBright)
            }
            if (opened) {
                Text("Visited", style = MaterialTheme.typography.labelSmall, color = EmeraldSuccess)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Spacer(Modifier.height(4.dp))
        Text(description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = onOpen,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag),
            colors = ButtonDefaults.buttonColors(containerColor = CyberPurple)
        ) {
            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("OPEN ARTICLE", fontWeight = FontWeight.Bold)
        }
    }
}
