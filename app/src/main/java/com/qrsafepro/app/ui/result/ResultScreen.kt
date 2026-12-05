package com.qrsafepro.app.ui.result

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.qrsafepro.app.R
import com.qrsafepro.app.domain.model.ScanRecord
import com.qrsafepro.app.domain.model.ScanSource
import com.qrsafepro.app.domain.model.Verdict
import com.qrsafepro.app.ui.components.FindingRow
import com.qrsafepro.app.ui.components.contentKindLabel
import com.qrsafepro.app.ui.components.formatDateTime
import com.qrsafepro.app.ui.components.verdictColors
import com.qrsafepro.app.ui.components.verdictIcon
import com.qrsafepro.app.ui.components.verdictLabel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultScreen(
    onBack: () -> Unit,
    viewModel: ResultViewModel = viewModel(factory = ResultViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                ResultEvent.Deleted -> onBack()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.result_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    if (state is ResultUiState.Loaded) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.result_delete))
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (val current = state) {
                ResultUiState.Analyzing -> AnalyzingContent()
                ResultUiState.NotFound -> NotFoundContent(onBack)
                is ResultUiState.Loaded -> LoadedContent(
                    scan = current.scan,
                    rechecking = current.rechecking,
                    snackbarHostState = snackbarHostState,
                    onRecheck = viewModel::recheck,
                    onBack = onBack,
                )
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.result_delete_title)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.delete()
                }) { Text(stringResource(R.string.result_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun AnalyzingContent() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator()
        Spacer(Modifier.size(24.dp))
        Text(stringResource(R.string.result_analyzing), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.size(8.dp))
        Text(
            stringResource(R.string.result_analyzing_detail),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun NotFoundContent(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.result_not_found), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.size(16.dp))
        Button(onClick = onBack) { Text(stringResource(R.string.back)) }
    }
}

@Composable
private fun LoadedContent(
    scan: ScanRecord,
    rechecking: Boolean,
    snackbarHostState: SnackbarHostState,
    onRecheck: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var confirmOpen by rememberSaveable { mutableStateOf(false) }
    val copiedMessage = stringResource(R.string.result_copied)
    val noBrowserMessage = stringResource(R.string.result_no_browser)

    fun openLink() {
        if (!context.openInBrowser(scan.urlToOpen)) {
            scope.launch { snackbarHostState.showSnackbar(noBrowserMessage) }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            VerdictCard(scan)

            if (scan.isLink) {
                LabeledBox(stringResource(R.string.result_scanned_link), scan.content)
                if (scan.redirectChain.size > 1) {
                    LabeledBox(stringResource(R.string.result_destination), scan.urlToOpen)
                    RedirectChain(scan.redirectChain)
                }
            } else {
                LabeledBox(contentKindLabel(scan.kind), scan.content)
            }

            if (scan.findings.isNotEmpty()) {
                Column {
                    SectionTitle(stringResource(R.string.result_why))
                    scan.findings.forEach { FindingRow(it) }
                }
            }

            Text(
                text = stringResource(
                    R.string.result_meta,
                    sourceLabel(scan.source),
                    formatDateTime(context, scan.lastCheckedAt),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (scan.isLink && scan.verdict == Verdict.DANGEROUS) {
                TextButton(onClick = { confirmOpen = true }) {
                    Text(stringResource(R.string.result_open_anyway), color = verdictColors(Verdict.DANGEROUS).first)
                }
            }
        }

        HorizontalDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = {
                clipboard.setText(AnnotatedString(scan.urlToOpen))
                scope.launch { snackbarHostState.showSnackbar(copiedMessage) }
            }) {
                Icon(Icons.Filled.ContentCopy, contentDescription = stringResource(R.string.result_copy))
            }
            IconButton(onClick = { context.shareText(scan.urlToOpen) }) {
                Icon(Icons.Filled.Share, contentDescription = stringResource(R.string.result_share))
            }
            if (scan.isLink) {
                if (rechecking) {
                    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                    }
                } else {
                    IconButton(onClick = onRecheck) {
                        Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.result_recheck))
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            when {
                !scan.isLink -> Unit
                scan.verdict == Verdict.DANGEROUS -> Button(
                    onClick = onBack,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = verdictColors(Verdict.DANGEROUS).first,
                        contentColor = MaterialTheme.colorScheme.surface,
                    ),
                ) { Text(stringResource(R.string.result_dont_open)) }
                else -> Button(onClick = ::openLink) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text(stringResource(R.string.result_open))
                }
            }
        }
    }

    if (confirmOpen) {
        AlertDialog(
            onDismissRequest = { confirmOpen = false },
            title = { Text(stringResource(R.string.result_open_anyway_title)) },
            text = { Text(stringResource(R.string.result_open_anyway_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmOpen = false
                    openLink()
                }) { Text(stringResource(R.string.result_open_anyway)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmOpen = false }) { Text(stringResource(R.string.result_dont_open)) }
            },
        )
    }
}

/** Grand encadré coloré : icône, score, verdict et phrase de synthèse. */
@Composable
private fun VerdictCard(scan: ScanRecord) {
    val (color, container) = verdictColors(scan.verdict)
    val summary = stringResource(
        when (scan.verdict) {
            Verdict.SAFE -> R.string.verdict_safe_summary
            Verdict.SUSPICIOUS -> R.string.verdict_suspicious_summary
            Verdict.DANGEROUS -> R.string.verdict_dangerous_summary
            Verdict.NOT_A_LINK -> R.string.verdict_not_a_link_summary
        }
    )
    Surface(color = container, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(verdictIcon(scan.verdict), contentDescription = null, tint = color, modifier = Modifier.size(40.dp))
            if (scan.isLink) {
                Text(
                    text = scan.score.toString(),
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = color,
                )
                Text(
                    text = stringResource(R.string.result_score_caption),
                    style = MaterialTheme.typography.labelMedium,
                    color = color,
                )
            }
            Text(
                text = verdictLabel(scan.verdict),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = color,
                modifier = Modifier.semantics { heading() },
            )
            Text(summary, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .padding(bottom = 4.dp)
            .semantics { heading() },
    )
}

@Composable
private fun LabeledBox(label: String, value: String) {
    Column {
        SectionTitle(label)
        SelectionContainer {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                    .padding(12.dp),
            )
        }
    }
}

@Composable
private fun RedirectChain(chain: List<String>) {
    Column {
        SectionTitle(stringResource(R.string.result_chain))
        chain.forEachIndexed { index, url ->
            Text(
                text = if (index == 0) url else "↳ $url",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = (index.coerceAtMost(4) * 8).dp, top = 2.dp),
            )
        }
    }
}

@Composable
private fun sourceLabel(source: ScanSource): String = stringResource(
    when (source) {
        ScanSource.QR -> R.string.source_qr
        ScanSource.NFC -> R.string.source_nfc
        ScanSource.MANUAL -> R.string.source_manual
    }
)

private fun Context.openInBrowser(url: String): Boolean {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE)
    return try {
        startActivity(intent)
        true
    } catch (e: ActivityNotFoundException) {
        false
    }
}

private fun Context.shareText(text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    startActivity(Intent.createChooser(send, null))
}
