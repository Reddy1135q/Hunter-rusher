package com.example.data.remote

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

sealed interface CloudVerifyResult {
    data class Verified(val message: String, val rewardCredited: Double) : CloudVerifyResult
    data class Rejected(val message: String, val attemptsLeft: Int?) : CloudVerifyResult
    data class QueuedForServer(val message: String) : CloudVerifyResult
}

object CodeHashUtil {
    fun hashFragments(fragments: List<String>): String {
        val canonical = fragments.joinToString("|") { it.trim() }
        val digest = MessageDigest.getInstance("SHA-256").digest(canonical.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}

class CloudFunctionsClient(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun verifyChallengeViaFunction(
        baseUrl: String,
        challengeId: String,
        fragments: List<String>
    ): CloudVerifyResult {
        val cleanBase = baseUrl.trim().trimEnd('/')
        if (!UrlSafety.isSafeWebUrl(cleanBase)) {
            return CloudVerifyResult.QueuedForServer(
                "Submitted! Pending trusted backend/admin verification."
            )
        }
        return withContext(Dispatchers.IO) {
            try {
                val idToken = auth.currentUser?.getIdToken(false)?.await()?.token
                    ?: return@withContext CloudVerifyResult.QueuedForServer("Auth token unavailable; queued for review.")

                val payload = JSONObject().apply {
                    put("challengeId", challengeId)
                    put("fragments", JSONArray(fragments.map { it.trim() }))
                }.toString()

                val request = Request.Builder()
                    .url("$cleanBase/submitChallengeCode")
                    .addHeader("Authorization", "Bearer $idToken")
                    .post(payload.toRequestBody(jsonMedia))
                    .build()

                client.newCall(request).execute().use { resp ->
                    val bodyStr = resp.body?.string().orEmpty()
                    if (resp.code == 404 || resp.code == 502 || resp.code == 503) {
                        return@withContext CloudVerifyResult.QueuedForServer(
                            "Submission recorded! Awaiting backend verification."
                        )
                    }
                    val json = runCatching { JSONObject(bodyStr) }.getOrNull()
                    if (resp.isSuccessful && json?.optBoolean("verified") == true) {
                        CloudVerifyResult.Verified(
                            message = json.optString("message", "Code verified! Reward credited."),
                            rewardCredited = json.optDouble("rewardAmount", 10.0)
                        )
                    } else if (json != null && json.has("verified") && !json.optBoolean("verified")) {
                        CloudVerifyResult.Rejected(
                            message = json.optString("message", "Incorrect fragment sequence."),
                            attemptsLeft = if (json.has("attemptsLeft")) json.optInt("attemptsLeft") else null
                        )
                    } else {
                        CloudVerifyResult.QueuedForServer(
                            "Submission saved and queued for verification."
                        )
                    }
                }
            } catch (_: Exception) {
                CloudVerifyResult.QueuedForServer(
                    "Submission saved! Pending backend verification."
                )
            }
        }
    }

    suspend fun verifyWaitAndWinViaFunction(
        baseUrl: String,
        sessionId: String
    ): CloudVerifyResult {
        val cleanBase = baseUrl.trim().trimEnd('/')
        if (!UrlSafety.isSafeWebUrl(cleanBase)) {
            return CloudVerifyResult.QueuedForServer(
                "Session completed and submitted for server timestamp verification."
            )
        }
        return withContext(Dispatchers.IO) {
            try {
                val idToken = auth.currentUser?.getIdToken(false)?.await()?.token
                    ?: return@withContext CloudVerifyResult.QueuedForServer("Queued for verification.")

                val payload = JSONObject().apply {
                    put("sessionId", sessionId)
                }.toString()

                val request = Request.Builder()
                    .url("$cleanBase/completeWaitAndWinSession")
                    .addHeader("Authorization", "Bearer $idToken")
                    .post(payload.toRequestBody(jsonMedia))
                    .build()

                client.newCall(request).execute().use { resp ->
                    val bodyStr = resp.body?.string().orEmpty()
                    if (resp.code == 404 || resp.code == 502 || resp.code == 503) {
                        return@withContext CloudVerifyResult.QueuedForServer(
                            "Session recorded! Pending server timestamp verification."
                        )
                    }
                    val json = runCatching { JSONObject(bodyStr) }.getOrNull()
                    if (resp.isSuccessful && json?.optBoolean("verified") == true) {
                        CloudVerifyResult.Verified(
                            message = json.optString("message", "Congratulations! Session verified."),
                            rewardCredited = json.optDouble("rewardAmount", 2.0)
                        )
                    } else if (json != null && json.has("verified") && !json.optBoolean("verified")) {
                        CloudVerifyResult.Rejected(
                            message = json.optString("message", "Session did not meet verification requirements."),
                            attemptsLeft = null
                        )
                    } else {
                        CloudVerifyResult.QueuedForServer("Session submitted for verification.")
                    }
                }
            } catch (_: Exception) {
                CloudVerifyResult.QueuedForServer("Session submitted for verification.")
            }
        }
    }
}
