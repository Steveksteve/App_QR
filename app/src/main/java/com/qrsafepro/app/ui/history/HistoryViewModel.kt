package com.qrsafepro.app.ui.history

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
import com.qrsafepro.app.domain.model.Verdict
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class HistoryFilter { ALL, SAFE, SUSPICIOUS, DANGEROUS }

data class HistoryUiState(
    val loading: Boolean = true,
    val filter: HistoryFilter = HistoryFilter.ALL,
    val scans: List<ScanRecord> = emptyList(),
    val totalCount: Int = 0,
    /** Liens devenus dangereux lors d'une revérification, pas encore vus. */
    val newAlertsCount: Int = 0,
)

class HistoryViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val repository: ScanRepository,
) : ViewModel() {

    // Le filtre choisi survit à la rotation et à la mort du process.
    private val filter = savedStateHandle.getStateFlow(KEY_FILTER, HistoryFilter.ALL)

    val uiState: StateFlow<HistoryUiState> =
        combine(repository.observeHistory(), filter) { scans, currentFilter ->
            HistoryUiState(
                loading = false,
                filter = currentFilter,
                scans = scans.filter { it.matches(currentFilter) },
                totalCount = scans.size,
                newAlertsCount = scans.count { it.becameDangerousAt != null },
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())

    fun setFilter(newFilter: HistoryFilter) {
        savedStateHandle[KEY_FILTER] = newFilter
    }

    fun dismissAlerts() {
        viewModelScope.launch { repository.dismissAlerts() }
    }

    fun clearHistory() {
        viewModelScope.launch { repository.deleteAll() }
    }

    private fun ScanRecord.matches(filter: HistoryFilter) = when (filter) {
        HistoryFilter.ALL -> true
        HistoryFilter.SAFE -> verdict == Verdict.SAFE
        HistoryFilter.SUSPICIOUS -> verdict == Verdict.SUSPICIOUS
        HistoryFilter.DANGEROUS -> verdict == Verdict.DANGEROUS
    }

    companion object {
        private const val KEY_FILTER = "filter"

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as QrSafeApp
                HistoryViewModel(createSavedStateHandle(), app.container.scanRepository)
            }
        }
    }
}
