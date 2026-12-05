package com.qrsafepro.app.nfc

import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.Tag
import android.nfc.tech.Ndef
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.nio.charset.Charset

/**
 * Pont entre le lecteur NFC (géré par l'Activity, sur un thread système) et l'UI Compose.
 * Chaque puce lue émet son contenu ; la navigation ouvre alors l'écran de résultat.
 */
class NfcEvents {
    private val _contents = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val contents: SharedFlow<String> = _contents.asSharedFlow()

    /** Renvoie false si la puce est vide ou illisible (l'Activity affiche alors un message). */
    fun onTagDiscovered(tag: Tag): Boolean {
        val message = Ndef.get(tag)?.cachedNdefMessage ?: return false
        val content = readFirstUsableRecord(message) ?: return false
        return _contents.tryEmit(content)
    }

    private fun readFirstUsableRecord(message: NdefMessage): String? {
        for (record in message.records) {
            // toUri() gère les enregistrements URI, les "smart posters" et les URL absolues.
            record.toUri()?.toString()?.takeIf { it.isNotBlank() }?.let { return it }
            if (record.tnf == NdefRecord.TNF_WELL_KNOWN && record.type.contentEquals(NdefRecord.RTD_TEXT)) {
                decodeText(record.payload)?.let { return it }
            }
        }
        return null
    }

    /** Format NDEF Text : 1 octet d'état (encodage + longueur du code langue), puis le texte. */
    private fun decodeText(payload: ByteArray): String? {
        if (payload.isEmpty()) return null
        val status = payload[0].toInt()
        val charset = if ((status and 0x80) == 0) Charsets.UTF_8 else Charset.forName("UTF-16")
        val languageLength = status and 0x3F
        val start = 1 + languageLength
        if (start > payload.size) return null
        return String(payload, start, payload.size - start, charset).takeIf { it.isNotBlank() }
    }
}
