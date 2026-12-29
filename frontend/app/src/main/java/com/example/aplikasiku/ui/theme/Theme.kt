package com.example.aplikasiku.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Theme.kt
 *
 * Mengatur skema tema Material 3 untuk Light Mode dan Dark Mode.
 * Pilihan tema dikontrol langsung dari halaman Pengaturan -> tersimpan di DataStore ->
 * otomatis merubah warna seluruh halaman aplikasi secara real-time.
 */
private val LightColorScheme = lightColorScheme(
    primary = BluePrimary,
    onPrimary = Color.White,
    primaryContainer = BlueContainer,
    onPrimaryContainer = BlueDeep,
    secondary = BlueLight,
    onSecondary = Color.White,
    secondaryContainer = BlueSoft,
    onSecondaryContainer = BluePrimaryDark,
    tertiary = EmeraldGreen,
    onTertiary = Color.White,
    background = BgLight,
    onBackground = TextPrimaryLight,
    surface = SurfaceLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = TextSecondaryLight,
    outline = BorderLight,
    outlineVariant = BorderLight,
    error = RoseRed,
    onError = Color.White,
    errorContainer = RoseSoft,
    onErrorContainer = RoseDark
)

private val DarkColorScheme = darkColorScheme(
    primary = BlueLight,
    onPrimary = Color.White,
    primaryContainer = BlueContainerDark,
    onPrimaryContainer = Color(0xFFBFDBFE),
    secondary = Color(0xFF60A5FA),
    onSecondary = BgDark,
    secondaryContainer = SurfaceVariantDark,
    onSecondaryContainer = Color(0xFFDBEAFE),
    tertiary = EmeraldGreen,
    onTertiary = BgDark,
    background = BgDark,
    onBackground = TextPrimaryDark,
    surface = SurfaceDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = TextSecondaryDark,
    outline = BorderDark,
    outlineVariant = BorderDark,
    error = Color(0xFFF87171),
    onError = BgDark,
    errorContainer = Color(0xFF450A0A),
    onErrorContainer = Color(0xFFFECACA)
)

@Composable
fun AplikasikuTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
