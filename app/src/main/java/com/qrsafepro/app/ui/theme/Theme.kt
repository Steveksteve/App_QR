package com.qrsafepro.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

private val Blue = Color(0xFF1D4ED8)
private val BlueLight = Color(0xFF9DB7FF)

private val LightColors = lightColorScheme(
    primary = Blue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE4FF),
    onPrimaryContainer = Color(0xFF001550),
    secondary = Color(0xFF4A5468),
    background = Color(0xFFF8F9FC),
    surface = Color(0xFFF8F9FC),
    surfaceVariant = Color(0xFFE6E9F0),
    onSurfaceVariant = Color(0xFF454B57),
)

private val DarkColors = darkColorScheme(
    primary = BlueLight,
    onPrimary = Color(0xFF00267F),
    primaryContainer = Color(0xFF0F3AB0),
    onPrimaryContainer = Color(0xFFDCE4FF),
    secondary = Color(0xFFBCC5DB),
    background = Color(0xFF111318),
    surface = Color(0xFF111318),
    surfaceVariant = Color(0xFF2B2F38),
    onSurfaceVariant = Color(0xFFC5C9D3),
)

/** Couleurs des verdicts, avec une version claire et une version sombre lisibles. */
@Immutable
data class VerdictColors(
    val safe: Color,
    val safeContainer: Color,
    val suspicious: Color,
    val suspiciousContainer: Color,
    val dangerous: Color,
    val dangerousContainer: Color,
    val neutral: Color,
    val neutralContainer: Color,
)

private val LightVerdictColors = VerdictColors(
    safe = Color(0xFF137333), safeContainer = Color(0xFFDDF4E4),
    suspicious = Color(0xFF8A5300), suspiciousContainer = Color(0xFFFFEFD1),
    dangerous = Color(0xFFB3261E), dangerousContainer = Color(0xFFFCE4E2),
    neutral = Color(0xFF3B4A6B), neutralContainer = Color(0xFFE3E8F2),
)

private val DarkVerdictColors = VerdictColors(
    safe = Color(0xFF81D99C), safeContainer = Color(0xFF0D3A1C),
    suspicious = Color(0xFFFFC56B), suspiciousContainer = Color(0xFF452B00),
    dangerous = Color(0xFFFFB4AB), dangerousContainer = Color(0xFF5C1210),
    neutral = Color(0xFFBFCBE6), neutralContainer = Color(0xFF26304A),
)

val LocalVerdictColors = staticCompositionLocalOf { LightVerdictColors }

@Composable
fun QrSafeTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    // Pas de couleurs dynamiques (Material You) : les couleurs de verdict doivent rester
    // reconnaissables d'un téléphone à l'autre.
    CompositionLocalProvider(
        LocalVerdictColors provides if (darkTheme) DarkVerdictColors else LightVerdictColors,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            content = content,
        )
    }
}
