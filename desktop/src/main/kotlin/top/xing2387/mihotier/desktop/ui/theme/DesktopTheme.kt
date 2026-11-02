package top.xing2387.mihotier.desktop.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class DesktopColors(
    val background: Color,
    val cardBackground: Color,
    val cardBackgroundSecondary: Color,
    val brandPrimary: Color,
    val brandSecondary: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val divider: Color,
    val statusSuccess: Color,
    val statusDanger: Color,
    val statusWarning: Color,
    val statusSuccessBg: Color,
    val statusDangerBg: Color,
    val statusWarningBg: Color
)

val DarkDesktopColors = DesktopColors(
    background = Color(0xFF111318),
    cardBackground = Color(0xFF1E2129),
    cardBackgroundSecondary = Color(0xFF282C37),
    brandPrimary = Color(0xFF3B82F6),
    brandSecondary = Color(0xFF60A5FA),
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFF94A3B8),
    textTertiary = Color(0xFF64748B),
    divider = Color(0xFF2A2E3B),
    statusSuccess = Color(0xFF10B981),
    statusDanger = Color(0xFFEF4444),
    statusWarning = Color(0xFFF59E0B),
    statusSuccessBg = Color(0x2010B981),
    statusDangerBg = Color(0x20EF4444),
    statusWarningBg = Color(0x20F59E0B)
)

val LightDesktopColors = DesktopColors(
    background = Color(0xFFF8FAFC),
    cardBackground = Color(0xFFFFFFFF),
    cardBackgroundSecondary = Color(0xFFF1F5F9),
    brandPrimary = Color(0xFF2563EB),
    brandSecondary = Color(0xFF3B82F6),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    textTertiary = Color(0xFF94A3B8),
    divider = Color(0xFFE2E8F0),
    statusSuccess = Color(0xFF059669),
    statusDanger = Color(0xFFDC2626),
    statusWarning = Color(0xFFD97706),
    statusSuccessBg = Color(0x1510B981),
    statusDangerBg = Color(0x15EF4444),
    statusWarningBg = Color(0x15F59E0B)
)

val LocalDesktopColors = staticCompositionLocalOf { DarkDesktopColors }

object DesktopTheme {
    val colors: DesktopColors
        @Composable
        get() = LocalDesktopColors.current
}

@Composable
fun DesktopAppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) DarkDesktopColors else LightDesktopColors
    val m3Scheme = if (darkTheme) {
        darkColorScheme(
            background = colors.background,
            surface = colors.cardBackground,
            primary = colors.brandPrimary,
            onBackground = colors.textPrimary,
            onSurface = colors.textPrimary
        )
    } else {
        lightColorScheme(
            background = colors.background,
            surface = colors.cardBackground,
            primary = colors.brandPrimary,
            onBackground = colors.textPrimary,
            onSurface = colors.textPrimary
        )
    }

    CompositionLocalProvider(LocalDesktopColors provides colors) {
        MaterialTheme(
            colorScheme = m3Scheme,
            content = content
        )
    }
}
