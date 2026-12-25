package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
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
data class SyndicSemanticColors(
    val paid: Color,
    val paidContainer: Color,
    val partial: Color,
    val partialContainer: Color,
    val overdue: Color,
    val overdueContainer: Color,
    val sync: Color,
    val syncContainer: Color,
    val cardBorder: Color,
    val income: Color,
    val expense: Color
)

private val LightSemanticColors = SyndicSemanticColors(
    paid = StatusPaidLight,
    paidContainer = StatusPaidBgLight,
    partial = StatusPartialLight,
    partialContainer = StatusPartialBgLight,
    overdue = StatusOverdueLight,
    overdueContainer = StatusOverdueBgLight,
    sync = StatusSyncLight,
    syncContainer = StatusSyncBgLight,
    cardBorder = OutlineVariantLight,
    income = StatusPaidLight,
    expense = StatusOverdueLight
)

private val DarkSemanticColors = SyndicSemanticColors(
    paid = StatusPaidDark,
    paidContainer = StatusPaidBgDark,
    partial = StatusPartialDark,
    partialContainer = StatusPartialBgDark,
    overdue = StatusOverdueDark,
    overdueContainer = StatusOverdueBgDark,
    sync = StatusSyncDark,
    syncContainer = StatusSyncBgDark,
    cardBorder = OutlineVariantDark,
    income = StatusPaidDark,
    expense = StatusOverdueDark
)

val LocalSyndicColors = staticCompositionLocalOf { LightSemanticColors }

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = OnEmeraldContainer,
    secondary = TerracottaSecondary,
    onSecondary = Color.White,
    secondaryContainer = TerracottaContainer,
    onSecondaryContainer = OnTerracottaContainer,
    tertiary = SlateTealTertiary,
    onTertiary = Color.White,
    tertiaryContainer = SlateTealContainer,
    onTertiaryContainer = OnSlateTealContainer,
    background = AlabasterBackground,
    onBackground = TextPrimaryLight,
    surface = PureCardSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = SoftSageSurface,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAFBF9),
    surfaceContainer = SoftSageSurface,
    surfaceContainerHigh = SurfaceContainerHighLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    error = StatusOverdueLight,
    onError = Color.White,
    errorContainer = StatusOverdueBgLight,
    onErrorContainer = Color(0xFF5D130E)
)

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldPrimaryForDark,
    onPrimary = OnEmeraldForDark,
    primaryContainer = EmeraldContainerForDark,
    onPrimaryContainer = EmeraldContainer,
    secondary = TerracottaForDark,
    onSecondary = Color(0xFF421C06),
    secondaryContainer = TerracottaContainerForDark,
    onSecondaryContainer = TerracottaContainer,
    tertiary = StatusSyncDark,
    onTertiary = Color(0xFF003544),
    tertiaryContainer = StatusSyncBgDark,
    onTertiaryContainer = SlateTealContainer,
    background = CharcoalSlateDark,
    onBackground = TextPrimaryDark,
    surface = ElevatedPineDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = SurfaceContainerDark,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = Color(0xFF0A100E),
    surfaceContainerLow = ElevatedPineDark,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    error = StatusOverdueDark,
    onError = Color(0xFF5C100B),
    errorContainer = StatusOverdueBgDark,
    onErrorContainer = Color(0xFFFFDAD6)
)

val SyndicShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SyndicProTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalSyndicColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SyndicTypography,
            shapes = SyndicShapes,
            content = content
        )
    }
}
