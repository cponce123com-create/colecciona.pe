package pe.colecciona.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** Iconos propios, con el mismo trazo. */
internal object CoinIcons {
    private fun icon(name: String, vararg paths: String, width: Float = 2f): ImageVector = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        paths.forEach { addPath(PathParser().parsePathString(it).toNodes(), stroke = SolidColor(Color.Black), strokeLineWidth = width, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) }
    }.build()
    private fun ring(x: Float, y: Float, r: Float) = "M${x - r} ${y}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0z"

    val Home = icon("Inicio", "M4 11l8-7 8 7v9h-5.5v-6h-5v6H4z", width = 2.1f)
    val Tray = icon("Álbum", "M6.5 3h11A3.5 3.5 0 0 1 21 6.500v11a3.500 3.500 0 0 1-3.500 3.500h-11A3.500 3.500 0 0 1 3 17.500v-11A3.500 3.500 0 0 1 6.500 3z", ring(8.3f, 8.3f, 2.1f), ring(15.7f, 8.3f, 2.1f), ring(8.3f, 15.7f, 2.1f), ring(15.7f, 15.7f, 2.1f))
    val Scan = icon("Escanear", "M3 8V5.500A2.500 2.500 0 0 1 5.500 3H8M16 3h2.500A2.500 2.500 0 0 1 21 5.500V8M21 16v2.500a2.500 2.500 0 0 1-2.500 2.500H16M8 21H5.500A2.500 2.500 0 0 1 3 18.500V16", ring(12f, 12f, 4.6f))
    val Stack = icon("Repetidas", "M4 6.500c0-1.900 3.600-3.400 8-3.400s8 1.500 8 3.400-3.600 3.400-8 3.400-8-1.500-8-3.400z", "M4 6.500v5.400c0 1.900 3.600 3.400 8 3.400s8-1.500 8-3.400V6.500", "M4 12v5.400c0 1.900 3.600 3.400 8 3.400s8-1.500 8-3.400V12")
    /** Un hueco por llenar: círculo a trazos con un más. */
    val Gap = icon("Me faltan", *(0 until 8).map { i ->
        val a = Math.toRadians(i * 45.0 + 6); val b = Math.toRadians(i * 45.0 + 34)
        fun p(t: Double) = "%.2f %.2f".format(java.util.Locale.ROOT, 12 + 9 * Math.cos(t), 12 + 9 * Math.sin(t))
        "M${p(a)}A9 9 0 0 1 ${p(b)}"
    }.toTypedArray(), "M12 8.500v7M8.500 12h7")
    val One = icon("Una", ring(12f, 12f, 7.5f), width = 2.2f)
    val Many = icon("Varias", ring(6.2f, 7.6f, 3.9f), ring(17.8f, 7.6f, 3.9f), ring(12f, 16.4f, 3.9f), width = 2.2f)
    val Weight = icon("Peso", "M6 9h12l2.500 11h-17z", ring(12f, 6f, 3f))
    val Width = icon("Diámetro", ring(12f, 12f, 9f), "M6.500 12h11M9 9.500L6.500 12 9 14.500M15 9.500l2.500 2.500-2.500 2.500")
    val Minus = icon("Quitar", "M5 12h14", width = 2.8f)
    val Plus = icon("Agregar", "M5 12h14M12 5v14", width = 2.8f)
    val Flip = icon("Dar la vuelta", "M4 12a8 8 0 0 1 13.700-5.600L20 8.500M20 4v4.500h-4.500M20 12a8 8 0 0 1-13.700 5.600L4 15.500M4 20v-4.500h4.500")
}
