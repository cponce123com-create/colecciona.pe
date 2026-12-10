package pe.colecciona.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = Color(0xFF1E4030), onPrimary = Color.White,
    primaryContainer = Color(0xFFDBC083), onPrimaryContainer = Color(0xFF172F22),
    secondary = Color(0xFF73551C), onSecondary = Color.White,
    background = Color(0xFFF8F2E5), onBackground = Color(0xFF202E25),
    surface = Color(0xFFFFFBF3), onSurface = Color(0xFF202E25),
    surfaceVariant = Color(0xFFF0E4CE), onSurfaceVariant = Color(0xFF485149),
    outlineVariant = Color(0xFFCEC3B1)
)
private val DarkColors = darkColorScheme(
    primary = Color(0xFFB4D2BC), onPrimary = Color(0xFF102C1C),
    primaryContainer = Color(0xFFDFCA91), onPrimaryContainer = Color(0xFF30270F),
    secondary = Color(0xFFDFCA91), onSecondary = Color(0xFF30270F),
    background = Color(0xFF111B15), onBackground = Color(0xFFE4E9DF),
    surface = Color(0xFF1A271E), onSurface = Color(0xFFE4E9DF),
    surfaceVariant = Color(0xFF303D32), onSurfaceVariant = Color(0xFFD0DACD),
    outlineVariant = Color(0xFF68756A)
)
private val AppShapes = Shapes(small = RoundedCornerShape(10.dp), medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(22.dp))
private val AppTypography = Typography()

@Composable
fun ColeccionaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors, typography = AppTypography, shapes = AppShapes, content = content)
}
