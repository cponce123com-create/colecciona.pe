package pe.colecciona.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pe.colecciona.app.R

/** Una bandeja de coleccionista forrada en paño grana, monedas de alpaca y un solo acento maíz. */
internal object Tone {
    val Cloth = Color(0xFF5A0F22)
    val Hollow = Color(0xFF380714)
    val Ridge = Color(0xFF7C2239)
    val Soft = Color(0xFFE6C3C5)
    val Corn = Color(0xFFFFC548)
    val Ink = Color(0xFF33060F)
    val Alpaca = Color(0xFFF3EDE2)
    val Alert = Color(0xFFFFB8A6)
}

internal val Gabarito = FontFamily(Font(R.font.gabarito_700, FontWeight.Bold), Font(R.font.gabarito_800, FontWeight.ExtraBold))
private val Instrument = FontFamily(Font(R.font.instrument_400, FontWeight.Normal), Font(R.font.instrument_500, FontWeight.Medium), Font(R.font.instrument_600, FontWeight.SemiBold))

private val Colors = darkColorScheme(
    primary = Tone.Corn, onPrimary = Tone.Ink, primaryContainer = Tone.Corn, onPrimaryContainer = Tone.Ink,
    secondary = Tone.Soft, onSecondary = Tone.Ink, secondaryContainer = Tone.Ridge, onSecondaryContainer = Tone.Alpaca,
    background = Tone.Cloth, onBackground = Tone.Alpaca, surface = Tone.Cloth, onSurface = Tone.Alpaca,
    surfaceVariant = Tone.Hollow, onSurfaceVariant = Tone.Soft, surfaceTint = Tone.Cloth,
    surfaceContainerLowest = Tone.Hollow, surfaceContainerLow = Tone.Hollow, surfaceContainer = Tone.Hollow,
    surfaceContainerHigh = Tone.Hollow, surfaceContainerHighest = Tone.Hollow,
    inverseSurface = Tone.Alpaca, inverseOnSurface = Tone.Ink, inversePrimary = Tone.Cloth,
    outline = Tone.Soft, outlineVariant = Tone.Ridge, error = Tone.Alert, onError = Tone.Ink
)

private fun title(size: Int, line: Int, weight: FontWeight = FontWeight.Bold) = TextStyle(fontFamily = Gabarito, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, lineBreak = LineBreak.Heading)
private fun body(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(fontFamily = Instrument, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp)
private val Letters = Typography(
    displayLarge = title(66, 66, FontWeight.ExtraBold), displayMedium = title(42, 44, FontWeight.ExtraBold), displaySmall = title(33, 35),
    headlineLarge = title(33, 35), headlineMedium = title(27, 29), headlineSmall = title(24, 27),
    titleLarge = title(22, 25), titleMedium = title(20, 24), titleSmall = body(17, 23, FontWeight.SemiBold),
    bodyLarge = body(16, 24), bodyMedium = body(15, 21), bodySmall = body(14, 19),
    labelLarge = body(15, 20, FontWeight.SemiBold), labelMedium = body(14, 18, FontWeight.Medium), labelSmall = body(13, 16, FontWeight.Medium)
)
private val Rounds = Shapes(small = RoundedCornerShape(14.dp), medium = RoundedCornerShape(20.dp), large = RoundedCornerShape(28.dp), extraLarge = RoundedCornerShape(28.dp))

@Composable
fun ColeccionaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, typography = Letters, shapes = Rounds, content = content)
}
