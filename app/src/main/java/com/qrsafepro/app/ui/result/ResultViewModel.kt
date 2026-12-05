package com.qrsafepro.app.ui.result

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.qrsafepro.app.QrSafeApp
import com.qrsafepro.app.data.repository.ScanRepository
import com.qrsafepro.app.domain.model.ScanRecord
import com.qrsafepro.app.domain.model.ScanSource
import com.qrsafepro.app.ui.navigation.Routes
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

sealed interface ResultUiState {
    data object Analyzing : ResultUiState
    data object NotFound : ResultUiState
    data class Loaded(val scan: ScanRecord, val rechecking: Boolean = false) : ResultUiState
}

sealed interface ResultEvent {
    data object Deleted : ResultEvent
}

/**
 * Deux façons d'arriver ici : un nouveau contenu à analyser (depuis le scan) ou un scan
 * déjà enregistré (depuis l'historique). Une fois l'analyse enregistrée, son id est gardé
 * dans le SavedStateHandle : une rotation ou la mort du process ne relance pas l'analyse.
 */
class ResultViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val repository: ScanRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow<ResultUiState>(ResultUiState.Analyzing)
    val uiState: StateFlow<ResultUiState> = _uiState.asStateFlow()

    private val _events = Channel<ResultEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var scanId: Long? = null
    private var observeJob: Job? = null
    private var deleting = false

    init {
        val savedId = savedStateHandle.get<Long>(KEY_SAVED_ID)
        val argId = savedStateHandle.get<Long>(Routes.ARG_SCAN_ID)?.takeIf { it > 0 }
        val existingId = savedId ?: argId
        if (existingId != null) observe(existingId) else analyzeNewContent()
    }

    private fun analyzeNewContent() {
        val content = savedStateHandle.get<String>(Routes.ARG_CONTENT)
        if (content.isNullOrBlank()) {
            _uiState.value = ResultUiState.NotFound
            return
        }
        val source = savedStateHandle.get<String>(Routes.ARG_SOURCE)
            ?.let { name -> ScanSource.entries.firstOrNull { it.name == name } }
            ?: ScanSource.QR
        viewModelScope.launch {
            val id = repository.analyzeAndSave(content, source)
            savedStateHandle[KEY_SAVED_ID] = id
            observe(id)
        }
    }

    private fun observe(id: Long) {
        scanId = id
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            repository.observeScan(id).collect { scan ->
                if (scan != null) {
                    val rechecking = (_uiState.value as? ResultUiState.Loaded)?.rechecking ?: false
                    _uiState.value = ResultUiState.Loaded(scan, rechecking)
                } else if (!deleting) {
                    _uiState.value = ResultUiState.NotFound
                }
            }
        }
    }

    fun recheck() {
        val id = scanId ?: return
        val current = _uiState.value as? ResultUiState.Loaded ?: return
        if (current.rechecking) return
        _uiState.value = current.copy(rechecking = true)
        viewModelScope.launch {
            runCatching { repository.recheck(id) }
            (_uiState.value as? ResultUiState.Loaded)?.let { _uiState.value = it.copy(rechecking = false) }
        }
    }

    fun delete() {
        val id = scanId ?: return
        deleting = true
        viewModelScope.launch {
            repository.delete(id)
            _events.send(ResultEvent.Deleted)
        }
    }

    companion object {
        private const val KEY_SAVED_ID = "saved_scan_id"

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as QrSafeApp
                ResultViewModel(createSavedStateHandle(), app.container.scanRepository)
            }
        }
    }
}
