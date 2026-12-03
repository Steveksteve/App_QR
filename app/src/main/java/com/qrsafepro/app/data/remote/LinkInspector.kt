package com.qrsafepro.app.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException

/**
 * Suit les redirections d'un lien une par une, sans afficher la page ni exécuter son code :
 * on lit seulement l'en-tête "Location" de chaque réponse.
 */
class LinkInspector(private val client: OkHttpClient) {

    /** [chain] commence par le lien scanné et finit par la vraie destination. */
    data class Trace(val chain: List<String>, val reachable: Boolean)

    suspend fun trace(url: String): Trace = withContext(Dispatchers.IO) { traceBlocking(url) }

    private fun traceBlocking(url: String): Trace {
        val chain = mutableListOf(url)
        var current: HttpUrl = url.toHttpUrlOrNull() ?: return Trace(chain, reachable = false)
        val deadline = System.currentTimeMillis() + TOTAL_TIMEOUT_MS

        repeat(MAX_REDIRECTS) {
            if (System.currentTimeMillis() > deadline) return Trace(chain, reachable = true)
            val response = try {
                fetchHeaders(current)
            } catch (e: IOException) {
                // Le premier saut échoue : site introuvable ou hors service.
                // Un saut suivant échoue : on garde ce qu'on a déjà trouvé.
                return Trace(chain, reachable = chain.size > 1)
            }
            response.use {
                if (!it.isRedirect) return Trace(chain, reachable = true)
                val location = it.header("Location") ?: return Trace(chain, reachable = true)
                // resolve() renvoie null pour un schéma non web (intent://, market://…)
                val next = current.resolve(location) ?: return Trace(chain, reachable = true)
                chain += next.toString()
                current = next
            }
        }
        return Trace(chain, reachable = true)
    }

    /** HEAD d'abord (pas de contenu téléchargé), GET si le serveur refuse HEAD. */
    private fun fetchHeaders(url: HttpUrl): Response {
        val head = client.newCall(request(url).head().build()).execute()
        if (head.isRedirect || head.code < 400) return head
        head.close()
        return client.newCall(request(url).get().build()).execute()
    }

    private fun request(url: HttpUrl) = Request.Builder()
        .url(url)
        .header("User-Agent", USER_AGENT)

    companion object {
        const val MAX_REDIRECTS = 10
        private const val TOTAL_TIMEOUT_MS = 12_000L
        private const val USER_AGENT = "Mozilla/5.0 (Linux; Android) QRSafePro/1.0"
    }
}
