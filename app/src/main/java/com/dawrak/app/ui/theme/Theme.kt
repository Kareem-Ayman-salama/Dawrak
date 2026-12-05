package com.dawrak.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class DawrakExtendedColors(
    val gold: Color,
    val goldContainer: Color,
    val onGold: Color,
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val error: Color,
    val errorContainer: Color,
    val cardBorder: Color
)

val LocalDawrakColors = staticCompositionLocalOf {
    DawrakExtendedColors(
        gold = WarmGold,
        goldContainer = WarmGoldContainerDark,
        onGold = CharcoalDeep,
        success = StatusSuccess,
        successContainer = StatusSuccessContainerDark,
        warning = StatusWarning,
        warningContainer = StatusWarningContainerDark,
        error = StatusError,
        errorContainer = StatusErrorContainerDark,
        cardBorder = CharcoalOutline
    )
}

private val DawrakDarkColorScheme = darkColorScheme(
    primary = WarmGold,
    onPrimary = CharcoalDeep,
    primaryContainer = WarmGoldContainerDark,
    onPrimaryContainer = WarmGold,
    secondary = WarmGoldMuted,
    onSecondary = CharcoalDeep,
    secondaryContainer = CharcoalElevated,
    onSecondaryContainer = IvoryText,
    tertiary = StatusSuccess,
    onTertiary = CharcoalDeep,
    background = CharcoalDeep,
    onBackground = IvoryText,
    surface = CharcoalSurface,
    onSurface = IvoryText,
    surfaceVariant = CharcoalElevated,
    onSurfaceVariant = MutedStoneText,
    outline = CharcoalOutline,
    outlineVariant = CharcoalElevated,
    error = StatusError,
    onError = PureWhiteSurface,
    errorContainer = StatusErrorContainerDark,
    onErrorContainer = StatusError
)

private val DawrakLightColorScheme = lightColorScheme(
    primary = CharcoalDeep,
    onPrimary = PureWhiteSurface,
    primaryContainer = WarmGoldContainerLight,
    onPrimaryContainer = CharcoalDeep,
    secondary = WarmGoldDark,
    onSecondary = PureWhiteSurface,
    secondaryContainer = SoftStoneSurface,
    onSecondaryContainer = CharcoalInk,
    tertiary = StatusSuccess,
    onTertiary = PureWhiteSurface,
    background = OffWhiteBackground,
    onBackground = CharcoalInk,
    surface = PureWhiteSurface,
    onSurface = CharcoalInk,
    surfaceVariant = SoftStoneSurface,
    onSurfaceVariant = CharcoalSubtleInk,
    outline = LightOutline,
    outlineVariant = SoftStoneSurface,
    error = StatusError,
    onError = PureWhiteSurface,
    errorContainer = StatusErrorContainerLight,
    onErrorContainer = StatusError
)

val DawrakShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun DawrakTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DawrakDarkColorScheme else DawrakLightColorScheme
    val extendedColors = if (darkTheme) {
        DawrakExtendedColors(
            gold = WarmGold,
            goldContainer = WarmGoldContainerDark,
            onGold = CharcoalDeep,
            success = StatusSuccess,
            successContainer = StatusSuccessContainerDark,
            warning = StatusWarning,
            warningContainer = StatusWarningContainerDark,
            error = StatusError,
            errorContainer = StatusErrorContainerDark,
            cardBorder = CharcoalOutline
        )
    } else {
        DawrakExtendedColors(
            gold = WarmGoldDark,
            goldContainer = WarmGoldContainerLight,
            onGold = PureWhiteSurface,
            success = StatusSuccess,
            successContainer = StatusSuccessContainerLight,
            warning = StatusWarning,
            warningContainer = StatusWarningContainerLight,
            error = StatusError,
            errorContainer = StatusErrorContainerLight,
            cardBorder = LightOutline
        )
    }

    CompositionLocalProvider(LocalDawrakColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = DawrakTypography,
            shapes = DawrakShapes,
            content = content
        )
    }
}

object DawrakThemeTokens {
    val colors: DawrakExtendedColors
        @Composable
        get() = LocalDawrakColors.current
}
