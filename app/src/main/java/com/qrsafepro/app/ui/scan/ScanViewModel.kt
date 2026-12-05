package com.qrsafepro.app.ui.scan

import androidx.lifecycle.ViewModel
import com.qrsafepro.app.domain.analysis.UrlAnalyzer
import com.qrsafepro.app.domain.model.ScanSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Ce que l'écran de scan doit ouvrir ensuite. */
data class PendingScan(val content: String, val source: ScanSource)

enum class ManualInputError { EMPTY, INVALID }

data class ScanUiState(
    val pendingScan: PendingScan? = null,
    val manualDialogVisible: Boolean = false,
    val manualText: String = "",
    val manualError: ManualInputError? = null,
)

/**
 * État de l'écran de scan. Il vit dans un ViewModel pour que la saisie manuelle en cours
 * survive à une rotation, et pour éviter d'ouvrir deux fois le même code (la caméra
 * détecte le même QR plusieurs fois par seconde).
 */
class ScanViewModel(private val now: () -> Long = System::currentTimeMillis) : ViewModel() {

    private val _uiState = MutableStateFlow(ScanUiState())
    val uiState: StateFlow<ScanUiState> = _uiState.asStateFlow()

    private var lastOpenedContent: String? = null
    private var lastOpenedAt = 0L

    fun onCodeDetected(raw: String) {
        val content = raw.trim()
        if (content.isEmpty() || _uiState.value.pendingScan != null || _uiState.value.manualDialogVisible) return
        // Même code encore devant la caméra juste après être revenu du résultat : on l'ignore.
        if (content == lastOpenedContent && now() - lastOpenedAt < SAME_CODE_COOLDOWN_MS) return
        _uiState.update { it.copy(pendingScan = PendingScan(content, ScanSource.QR)) }
    }

    /** L'écran a navigué vers le résultat : on libère le scanner. */
    fun onPendingScanHandled() {
        lastOpenedContent = _uiState.value.pendingScan?.content
        lastOpenedAt = now()
        _uiState.update { it.copy(pendingScan = null) }
    }

    fun openManualDialog() = _uiState.update { it.copy(manualDialogVisible = true, manualError = null) }

    fun closeManualDialog() = _uiState.update { it.copy(manualDialogVisible = false, manualText = "", manualError = null) }

    fun onManualTextChange(text: String) = _uiState.update {
        it.copy(manualText = text.take(UrlAnalyzer.MAX_INPUT_LENGTH), manualError = null)
    }

    fun submitManual() {
        val text = _uiState.value.manualText
        if (text.isBlank()) {
            _uiState.update { it.copy(manualError = ManualInputError.EMPTY) }
            return
        }
        val url = UrlAnalyzer.normalizeManualInput(text)
        if (url == null) {
            _uiState.update { it.copy(manualError = ManualInputError.INVALID) }
            return
        }
        _uiState.update {
            ScanUiState(pendingScan = PendingScan(url, ScanSource.MANUAL))
        }
    }

    private companion object {
        const val SAME_CODE_COOLDOWN_MS = 8_000L
    }
}
