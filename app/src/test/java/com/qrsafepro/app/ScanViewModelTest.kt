package com.qrsafepro.app

import com.qrsafepro.app.domain.model.ScanSource
import com.qrsafepro.app.ui.scan.ManualInputError
import com.qrsafepro.app.ui.scan.ScanViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScanViewModelTest {

    private var time = 0L
    private val viewModel = ScanViewModel(now = { time })

    @Test
    fun sameCodeIsNotOpenedTwiceInARow() {
        viewModel.onCodeDetected("https://exemple.fr")
        assertEquals("https://exemple.fr", viewModel.uiState.value.pendingScan?.content)
        viewModel.onPendingScanHandled()

        time += 1_000 // le même QR est encore devant la caméra
        viewModel.onCodeDetected("https://exemple.fr")
        assertNull(viewModel.uiState.value.pendingScan)

        time += 10_000 // assez longtemps après : on accepte de nouveau
        viewModel.onCodeDetected("https://exemple.fr")
        assertEquals(ScanSource.QR, viewModel.uiState.value.pendingScan?.source)
    }

    @Test
    fun manualEntry_validatesInput() {
        viewModel.openManualDialog()
        viewModel.submitManual()
        assertEquals(ManualInputError.EMPTY, viewModel.uiState.value.manualError)

        viewModel.onManualTextChange("pas une url")
        viewModel.submitManual()
        assertEquals(ManualInputError.INVALID, viewModel.uiState.value.manualError)

        viewModel.onManualTextChange("exemple.fr")
        viewModel.submitManual()
        assertEquals("https://exemple.fr", viewModel.uiState.value.pendingScan?.content)
        assertEquals(ScanSource.MANUAL, viewModel.uiState.value.pendingScan?.source)
    }
}
