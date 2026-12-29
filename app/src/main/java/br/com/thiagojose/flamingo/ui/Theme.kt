package br.com.thiagojose.flamingo.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.thiagojose.flamingo.R

private val day = lightColorScheme(
    primary = Color(0xFFB52354),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE4EB),
    onPrimaryContainer = Color(0xFF8C153C),
    secondary = Color(0xFF226E65),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCF1EA),
    onSecondaryContainer = Color(0xFF164F4A),
    tertiary = Color(0xFF6E53AC),
    tertiaryContainer = Color(0xFFF1E9FF),
    onTertiaryContainer = Color(0xFF49317E),
    background = Color(0xFFFCF8F7),
    onBackground = Color(0xFF2D202D),
    surface = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFCF8F7),
    surfaceContainer = Color(0xFFF8F2F3),
    surfaceContainerHigh = Color(0xFFF7F0F0),
    surfaceContainerHighest = Color(0xFFF2EAED),
    surfaceVariant = Color(0xFFF5EEF0),
    onSurface = Color(0xFF2D202D),
    onSurfaceVariant = Color(0xFF756571),
    outline = Color(0xFF988692),
    outlineVariant = Color(0xFFECE2E5),
    inverseSurface = Color(0xFF352435),
    inverseOnSurface = Color.White,
    error = Color(0xFFAB2032),
)

private val night = darkColorScheme(
    primary = Color(0xFFFF98B6),
    onPrimary = Color(0xFF490E23),
    primaryContainer = Color(0xFF562235),
    onPrimaryContainer = Color(0xFFFFCDDB),
    secondary = Color(0xFF81D3C5),
    onSecondary = Color(0xFF12332F),
    secondaryContainer = Color(0xFF183D39),
    onSecondaryContainer = Color(0xFFC7F3EB),
    tertiary = Color(0xFFC8AFFF),
    tertiaryContainer = Color(0xFF382D50),
    onTertiaryContainer = Color(0xFFE2D6FF),
    background = Color(0xFF19151C),
    onBackground = Color(0xFFFBEFF5),
    surface = Color(0xFF251F29),
    surfaceContainerLowest = Color(0xFF18131A),
    surfaceContainerLow = Color(0xFF241B26),
    surfaceContainer = Color(0xFF302733),
    surfaceContainerHigh = Color(0xFF342B37),
    surfaceContainerHighest = Color(0xFF3C303D),
    surfaceVariant = Color(0xFF392F3B),
    onSurface = Color(0xFFFBEFF5),
    onSurfaceVariant = Color(0xFFCBBCC9),
    outline = Color(0xFFA692A3),
    outlineVariant = Color(0xFF423545),
    inverseSurface = Color(0xFFFFE3EB),
    inverseOnSurface = Color(0xFF2C1222),
    error = Color(0xFFFFADAD),
)

private val jakarta = FontFamily(
    *listOf(400, 500, 600, 700, 800).map { weight ->
        Font(
            R.font.plus_jakarta_sans,
            weight = FontWeight(weight),
            variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
        )
    }.toTypedArray(),
)

private fun style(size: Int, height: Int, weight: Int, spacing: Double = 0.0) = TextStyle(
    fontFamily = jakarta, fontSize = size.sp, lineHeight = height.sp,
    fontWeight = FontWeight(weight), letterSpacing = spacing.sp,
)

private val type = Typography(
    displayLarge = style(54, 64, 800, -2.8),
    displayMedium = style(42, 52, 800, -1.9),
    displaySmall = style(34, 43, 800, -1.4),
    headlineLarge = style(30, 39, 800, -1.2),
    headlineMedium = style(26, 34, 800, -0.8),
    headlineSmall = style(23, 30, 700, -0.7),
    titleLarge = style(19, 26, 800, -0.45),
    titleMedium = style(16, 23, 700, -0.18),
    titleSmall = style(14, 20, 700),
    bodyLarge = style(16, 24, 500),
    bodyMedium = style(14, 21, 500),
    bodySmall = style(12, 18, 500),
    labelLarge = style(15, 21, 700),
    labelMedium = style(13, 19, 600),
    labelSmall = style(11, 16, 700, 0.2),
)

@Composable
fun FlamingoTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (dark) night else day,
        typography = type,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(10.dp),
            small = RoundedCornerShape(14.dp),
            medium = RoundedCornerShape(18.dp),
            large = RoundedCornerShape(24.dp),
            extraLarge = RoundedCornerShape(30.dp),
        ),
        content = content,
    )
}

val palette @Composable get() = MaterialTheme.colorScheme
val fonts @Composable get() = MaterialTheme.typography
val isNight @Composable get() = palette.background.luminance() < 0.4f
