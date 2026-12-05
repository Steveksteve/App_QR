package com.qrsafepro.app

import android.content.Intent
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.qrsafepro.app.ui.navigation.AppNavHost
import com.qrsafepro.app.ui.theme.QrSafeTheme

class MainActivity : ComponentActivity(), NfcAdapter.ReaderCallback {

    private val container: AppContainer
        get() = (application as QrSafeApp).container

    private var openHistoryRequested by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Seulement au premier lancement : après une rotation, l'intent est le même
        // et ne doit pas renvoyer vers l'historique.
        if (savedInstanceState == null) {
            openHistoryRequested = intent.getBooleanExtra(EXTRA_OPEN_HISTORY, false)
        }
        setContent {
            QrSafeTheme {
                AppNavHost(
                    container = container,
                    openHistoryRequested = openHistoryRequested,
                    onHistoryOpened = { openHistoryRequested = false },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_HISTORY, false)) openHistoryRequested = true
    }

    // Le lecteur NFC n'est actif que quand l'app est au premier plan.
    override fun onResume() {
        super.onResume()
        NfcAdapter.getDefaultAdapter(this)
            ?.takeIf { it.isEnabled }
            ?.enableReaderMode(this, this, NFC_FLAGS, null)
    }

    override fun onPause() {
        super.onPause()
        NfcAdapter.getDefaultAdapter(this)?.disableReaderMode(this)
    }

    /** Appelé sur un thread système quand une puce est approchée. */
    override fun onTagDiscovered(tag: Tag?) {
        if (tag == null) return
        if (!container.nfcEvents.onTagDiscovered(tag)) {
            runOnUiThread {
                Toast.makeText(this, R.string.nfc_unreadable, Toast.LENGTH_SHORT).show()
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_HISTORY = "open_history"
        private const val NFC_FLAGS = NfcAdapter.FLAG_READER_NFC_A or
            NfcAdapter.FLAG_READER_NFC_B or
            NfcAdapter.FLAG_READER_NFC_F or
            NfcAdapter.FLAG_READER_NFC_V
    }
}
