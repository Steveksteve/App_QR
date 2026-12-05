package com.qrsafepro.app.ui.scan

import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

/**
 * Aperçu caméra + lecture des QR codes avec ML Kit (sur le téléphone, sans réseau).
 * La caméra est liée au cycle de vie : elle s'arrête quand l'app passe en arrière-plan.
 */
@Composable
fun QrCameraPreview(
    onCodeDetected: (String) -> Unit,
    onCameraError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnCodeDetected by rememberUpdatedState(onCodeDetected)
    val currentOnCameraError by rememberUpdatedState(onCameraError)
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    DisposableEffect(lifecycleOwner) {
        val analysisExecutor = Executors.newSingleThreadExecutor()
        val scanner = BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
        )
        val providerFuture = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        var disposed = false

        providerFuture.addListener({
            if (disposed) return@addListener
            try {
                val cameraProvider = providerFuture.get()
                provider = cameraProvider
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analysis.setAnalyzer(analysisExecutor) { image ->
                    scanImage(scanner, image) { value -> currentOnCodeDetected(value) }
                }
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
            } catch (e: Exception) {
                // Pas de caméra arrière, caméra utilisée par une autre app…
                currentOnCameraError()
            }
        }, ContextCompat.getMainExecutor(context))

        onDispose {
            disposed = true
            provider?.unbindAll()
            analysisExecutor.shutdown()
            scanner.close()
        }
    }

    Box(modifier) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
        ScanFrameOverlay(Modifier.fillMaxSize())
    }
}

@OptIn(ExperimentalGetImage::class)
private fun scanImage(scanner: BarcodeScanner, image: ImageProxy, onFound: (String) -> Unit) {
    val mediaImage = image.image
    if (mediaImage == null) {
        image.close()
        return
    }
    val input = InputImage.fromMediaImage(mediaImage, image.imageInfo.rotationDegrees)
    scanner.process(input)
        .addOnSuccessListener { barcodes ->
            barcodes.firstNotNullOfOrNull { it.rawValue?.takeIf(String::isNotBlank) }?.let(onFound)
        }
        // Toujours libérer l'image, sinon la caméra arrête d'en envoyer.
        .addOnCompleteListener { image.close() }
}

/** Les quatre coins du cadre de visée, comme sur la maquette. */
@Composable
private fun ScanFrameOverlay(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val side = size.minDimension * 0.62f
        val left = (size.width - side) / 2
        val top = (size.height - side) / 2
        val corner = side * 0.2f
        val stroke = 5.dp.toPx()
        val color = Color(0xFF4ADE80)
        val right = left + side
        val bottom = top + side
        listOf(
            Triple(Offset(left, top), Offset(left + corner, top), Offset(left, top + corner)),
            Triple(Offset(right, top), Offset(right - corner, top), Offset(right, top + corner)),
            Triple(Offset(left, bottom), Offset(left + corner, bottom), Offset(left, bottom - corner)),
            Triple(Offset(right, bottom), Offset(right - corner, bottom), Offset(right, bottom - corner)),
        ).forEach { (origin, horizontal, vertical) ->
            drawLine(color, origin, horizontal, stroke, StrokeCap.Round)
            drawLine(color, origin, vertical, stroke, StrokeCap.Round)
        }
    }
}
