package com.qrsafepro.app.ui.scan

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.nfc.NfcAdapter
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.NoPhotography
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.qrsafepro.app.R
import com.qrsafepro.app.domain.model.ScanSource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanScreen(
    onContentScanned: (content: String, source: ScanSource) -> Unit,
    viewModel: ScanViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.pendingScan) {
        state.pendingScan?.let {
            onContentScanned(it.content, it.source)
            viewModel.onPendingScanHandled()
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CameraArea(
                onCodeDetected = viewModel::onCodeDetected,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
            NfcStatusCard()
            OutlinedButton(
                onClick = viewModel::openManualDialog,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.Keyboard, contentDescription = null)
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.scan_manual_button))
            }
        }
    }

    if (state.manualDialogVisible) {
        ManualEntryDialog(
            text = state.manualText,
            error = state.manualError,
            onTextChange = viewModel::onManualTextChange,
            onSubmit = viewModel::submitManual,
            onDismiss = viewModel::closeManualDialog,
        )
    }
}

/** Zone caméra : aperçu si la permission est accordée, sinon explication + bouton. */
@Composable
private fun CameraArea(onCodeDetected: (String) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var hasPermission by remember { mutableStateOf(context.hasCameraPermission()) }
    var permanentlyDenied by rememberSaveable { mutableStateOf(false) }
    var deniedOnce by rememberSaveable { mutableStateOf(false) }
    var cameraError by rememberSaveable { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
        if (!granted) {
            deniedOnce = true
            // Après deux refus, Android n'affiche plus la demande : il faut passer par les réglages.
            permanentlyDenied = context.findActivity()?.let {
                !ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.CAMERA)
            } ?: false
        }
    }

    // L'utilisateur peut avoir changé la permission dans les réglages pendant qu'on était en pause.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasPermission = context.hasCameraPermission()
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF151A22)),
        contentAlignment = Alignment.Center,
    ) {
        when {
            hasPermission && !cameraError -> {
                QrCameraPreview(
                    onCodeDetected = onCodeDetected,
                    onCameraError = { cameraError = true },
                    modifier = Modifier.fillMaxSize(),
                )
                Text(
                    text = stringResource(R.string.scan_hint),
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp)
                        .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
            cameraError -> CameraMessage(
                title = stringResource(R.string.camera_error),
                body = stringResource(R.string.camera_denied_body),
                action = null,
                onAction = {},
            )
            permanentlyDenied -> CameraMessage(
                title = stringResource(R.string.camera_denied_title),
                body = stringResource(R.string.camera_denied_body),
                action = stringResource(R.string.camera_denied_settings),
                onAction = { context.openAppSettings() },
            )
            else -> CameraMessage(
                title = stringResource(if (deniedOnce) R.string.camera_denied_title else R.string.camera_permission_title),
                body = stringResource(if (deniedOnce) R.string.camera_denied_body else R.string.camera_permission_body),
                action = stringResource(R.string.camera_permission_allow),
                onAction = { launcher.launch(Manifest.permission.CAMERA) },
            )
        }
    }
}

@Composable
private fun CameraMessage(title: String, body: String, action: String?, onAction: () -> Unit) {
    Column(
        modifier = Modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = if (action == null) Icons.Filled.NoPhotography else Icons.Filled.CameraAlt,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(48.dp),
        )
        Text(title, color = Color.White, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(body, color = Color(0xFFD5DBE5), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        if (action != null) {
            Spacer(Modifier.height(4.dp))
            Button(onClick = onAction) { Text(action) }
        }
    }
}

private enum class NfcState { UNAVAILABLE, DISABLED, READY }

@Composable
private fun NfcStatusCard() {
    val context = LocalContext.current
    var nfcState by remember { mutableStateOf(context.nfcState()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { nfcState = context.nfcState() }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Filled.Nfc, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(
                text = stringResource(
                    when (nfcState) {
                        NfcState.READY -> R.string.nfc_ready
                        NfcState.DISABLED -> R.string.nfc_disabled
                        NfcState.UNAVAILABLE -> R.string.nfc_unavailable
                    }
                ),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            if (nfcState == NfcState.DISABLED) {
                TextButton(onClick = {
                    runCatching { context.startActivity(Intent(Settings.ACTION_NFC_SETTINGS)) }
                }) { Text(stringResource(R.string.nfc_enable)) }
            }
        }
    }
}

@Composable
private fun ManualEntryDialog(
    text: String,
    error: ManualInputError?,
    onTextChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.manual_title)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                label = { Text(stringResource(R.string.manual_label)) },
                placeholder = { Text(stringResource(R.string.manual_placeholder)) },
                singleLine = true,
                isError = error != null,
                supportingText = if (error != null) {
                    {
                        Text(
                            stringResource(
                                when (error) {
                                    ManualInputError.EMPTY -> R.string.manual_error_empty
                                    ManualInputError.INVALID -> R.string.manual_error_invalid
                                }
                            )
                        )
                    }
                } else {
                    null
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { onSubmit() }),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = { TextButton(onClick = onSubmit) { Text(stringResource(R.string.manual_analyze)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

private fun Context.hasCameraPermission() =
    ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

private fun Context.nfcState(): NfcState {
    val adapter = NfcAdapter.getDefaultAdapter(this) ?: return NfcState.UNAVAILABLE
    return if (adapter.isEnabled) NfcState.READY else NfcState.DISABLED
}

private fun Context.openAppSettings() {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
    runCatching { startActivity(intent) }
}

/** Le Context de Compose peut être enveloppé : on remonte jusqu'à l'Activity. */
fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
