package com.qrsafepro.app

import android.content.Context
import com.qrsafepro.app.data.local.AppDatabase
import com.qrsafepro.app.data.prefs.SettingsStore
import com.qrsafepro.app.data.remote.LinkInspector
import com.qrsafepro.app.data.remote.NetworkMonitor
import com.qrsafepro.app.data.remote.RdapClient
import com.qrsafepro.app.data.remote.SafeBrowsingClient
import com.qrsafepro.app.data.repository.AnalysisEngine
import com.qrsafepro.app.data.repository.ScanRepository
import com.qrsafepro.app.nfc.NfcEvents
import com.qrsafepro.app.work.RecheckScheduler
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Injection de dépendances manuelle : un seul objet, créé par l'Application, qui fabrique
 * les dépendances une fois. Plus simple que Hilt pour une app de cette taille.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .followRedirects(false) // LinkInspector suit les redirections lui-même, une par une
        .followSslRedirects(false)
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .callTimeout(8, TimeUnit.SECONDS)
        .build()

    private val database = AppDatabase.create(appContext)

    val settings = SettingsStore(appContext)
    val nfcEvents = NfcEvents()
    val recheckScheduler = RecheckScheduler(appContext)

    val scanRepository = ScanRepository(
        dao = database.scanDao(),
        engine = AnalysisEngine(
            inspector = LinkInspector(httpClient),
            safeBrowsing = SafeBrowsingClient(
                client = httpClient,
                apiKey = BuildConfig.SAFE_BROWSING_API_KEY,
                clientVersion = BuildConfig.VERSION_NAME,
            ),
            rdap = RdapClient(httpClient),
            network = NetworkMonitor(appContext),
        ),
    )
}
