package com.qrsafepro.app.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

/**
 * API Google Safe Browsing v4 (Lookup API, gratuite) : liste des sites connus pour
 * l'hameçonnage ou les logiciels malveillants. Doc : developers.google.com/safe-browsing/v4
 */
class SafeBrowsingClient(
    private val client: OkHttpClient,
    private val apiKey: String,
    private val clientVersion: String,
) {
    sealed interface Result {
        data object Disabled : Result
        data object Clean : Result
        data class Match(val threatType: String) : Result
        data object Failed : Result
    }

    val isConfigured: Boolean get() = apiKey.isNotBlank()

    suspend fun check(urls: List<String>): Result {
        if (!isConfigured) return Result.Disabled
        return withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder()
                    .url("$ENDPOINT?key=$apiKey")
                    .post(buildBody(urls).toString().toRequestBody(JSON))
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use Result.Failed
                    val body = response.body?.string().orEmpty().ifBlank { "{}" }
                    val matches = JSONObject(body).optJSONArray("matches")
                    if (matches == null || matches.length() == 0) {
                        Result.Clean
                    } else {
                        Result.Match(matches.getJSONObject(0).optString("threatType", "UNKNOWN"))
                    }
                }
            }.getOrDefault(Result.Failed)
        }
    }

    private fun buildBody(urls: List<String>): JSONObject {
        val entries = JSONArray()
        urls.distinct().forEach { entries.put(JSONObject().put("url", it)) }
        return JSONObject()
            .put("client", JSONObject().put("clientId", "qrsafepro").put("clientVersion", clientVersion))
            .put(
                "threatInfo", JSONObject()
                    .put("threatTypes", JSONArray(THREAT_TYPES))
                    .put("platformTypes", JSONArray(listOf("ANY_PLATFORM")))
                    .put("threatEntryTypes", JSONArray(listOf("URL")))
                    .put("threatEntries", entries)
            )
    }

    private companion object {
        const val ENDPOINT = "https://safebrowsing.googleapis.com/v4/threatMatches:find"
        val JSON = "application/json; charset=utf-8".toMediaType()
        val THREAT_TYPES = listOf(
            "MALWARE", "SOCIAL_ENGINEERING", "UNWANTED_SOFTWARE", "POTENTIALLY_HARMFUL_APPLICATION",
        )
    }
}
