package com.qrsafepro.app.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset

/**
 * RDAP (successeur de WHOIS, gratuit et sans clé) : donne la date de création d'un domaine.
 * rdap.org redirige vers le bon registre selon l'extension (.fr -> AFNIC, .com -> Verisign…).
 */
class RdapClient(client: OkHttpClient) {

    // Ce client-là doit suivre les redirections de rdap.org.
    private val client = client.newBuilder().followRedirects(true).followSslRedirects(true).build()

    sealed interface Result {
        data class Registered(val at: Instant) : Result
        /** Le registre ne publie pas la date (certaines extensions) : on ne conclut rien. */
        data object Unknown : Result
        data object Failed : Result
    }

    suspend fun registrationDate(domain: String): Result = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url("https://rdap.org/domain/$domain")
                .header("Accept", "application/rdap+json")
                .build()
            client.newCall(request).execute().use { response ->
                when {
                    response.code == 404 -> Result.Unknown
                    !response.isSuccessful -> Result.Failed
                    else -> parse(response.body?.string().orEmpty())
                }
            }
        }.getOrDefault(Result.Failed)
    }

    private fun parse(body: String): Result {
        val events = JSONObject(body).optJSONArray("events") ?: return Result.Unknown
        for (i in 0 until events.length()) {
            val event = events.optJSONObject(i) ?: continue
            if (event.optString("eventAction") == "registration") {
                return parseDate(event.optString("eventDate"))?.let { Result.Registered(it) }
                    ?: Result.Unknown
            }
        }
        return Result.Unknown
    }

    private fun parseDate(text: String): Instant? =
        runCatching { OffsetDateTime.parse(text).toInstant() }.getOrNull()
            ?: runCatching { Instant.parse(text) }.getOrNull()
            ?: runCatching { LocalDate.parse(text.take(10)).atStartOfDay(ZoneOffset.UTC).toInstant() }.getOrNull()
}
