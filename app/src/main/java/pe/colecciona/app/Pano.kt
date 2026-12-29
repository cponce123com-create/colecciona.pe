package pe.colecciona.app

import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pe.colecciona.app.ui.theme.Tone

/** El octágono que llevan por dentro las monedas de un sol. */
internal val Octagon: Shape = GenericShape { size, _ ->
    val a = .293f; val w = size.width; val h = size.height
    moveTo(w * a, 0f); lineTo(w * (1 - a), 0f); lineTo(w, h * a); lineTo(w, h * (1 - a))
    lineTo(w * (1 - a), h); lineTo(w * a, h); lineTo(0f, h * (1 - a)); lineTo(0f, h * a); close()
}

@Composable
internal fun rememberCloth(): Brush {
    val tile = ImageBitmap.imageResource(R.drawable.pano)
    return remember(tile) { ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated)) }
}

/** Fondo de paño. Con [relief] deja ver, muy tenue, una moneda enorme como marca de agua. */
@Composable
internal fun Cloth(modifier: Modifier = Modifier, color: Color = Tone.Cloth, relief: String? = null, content: @Composable BoxScope.() -> Unit) {
    val cloth = rememberCloth()
    Box(modifier.background(color).drawBehind { drawRect(cloth) }) {
        if (relief != null) CoinImage(relief, Modifier.align(Alignment.Center).requiredSize(760.dp).offset(x = (-40).dp, y = 170.dp).graphicsLayer { rotationZ = -14f }.alpha(.09f), described = false)
        CompositionLocalProvider(LocalContentColor provides Tone.Alpaca) { content() }
    }
}

/** Se hunde un poco al tocarlo. */
internal fun Modifier.press(shape: Shape = CircleShape, enabled: Boolean = true, label: String? = null, role: Role = Role.Button, onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .92f else 1f, tween(140), label = "toque")
    graphicsLayer { scaleX = scale; scaleY = scale }.clip(shape)
        .clickable(source, ripple(), enabled = enabled, onClickLabel = label, role = role, onClick = onClick)
}

@Composable
internal fun RoundIcon(icon: ImageVector, description: String, modifier: Modifier = Modifier, size: Dp = 48.dp, glyph: Dp = 26.dp, color: Color = Color.Transparent, tint: Color = Tone.Alpaca, shape: Shape = CircleShape, enabled: Boolean = true, onClick: () -> Unit) {
    Box(modifier.size(size).press(shape, enabled, onClick = onClick).background(color).alpha(if (enabled) 1f else .4f), contentAlignment = Alignment.Center) {
        Icon(icon, description, tint = tint, modifier = Modifier.size(glyph))
    }
}

/** Botón principal: maíz con texto oscuro. */
@Composable
internal fun MainButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, icon: ImageVector? = null, onClick: () -> Unit) {
    Box(modifier.height(58.dp).press(CircleShape, enabled, onClick = onClick).background(Tone.Corn.copy(alpha = if (enabled) 1f else .4f)).padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) Icon(icon, null, tint = Tone.Ink, modifier = Modifier.padding(end = 10.dp).size(22.dp))
            Text(text, style = MaterialTheme.typography.titleMedium, color = Tone.Ink, textAlign = TextAlign.Center, maxLines = 1)
        }
    }
}

/** Una de varias opciones; la elegida se pinta de maíz. */
@Composable
internal fun Choice(text: String, selected: Boolean, modifier: Modifier = Modifier, idle: Color = Color.Transparent, onClick: () -> Unit) {
    val fill by androidx.compose.animation.animateColorAsState(if (selected) Tone.Corn else idle, tween(200), label = "opción")
    Box(modifier.height(46.dp).press(CircleShape, onClick = onClick).background(fill).semantics { this.selected = selected }.padding(horizontal = 15.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = if (selected) Tone.Ink else Tone.Alpaca, maxLines = 1)
    }
}

/** Imagen de una moneda; se carga en segundo plano y cambia sola cuando la foto del usuario queda lista. */
@Composable
internal fun rememberCoin(coinId: String, small: Boolean = false, own: Boolean = AppSettings.ownPhotos): Bitmap? {
    val context = LocalContext.current
    val revision by CoinArt.revision.collectAsState()
    val saved by CoinReferences.revision.collectAsState()
    val bitmap by produceState<Pair<String, Bitmap?>>(coinId to CoinArt.remembered(coinId, small), coinId, small, own, revision, saved) {
        value = coinId to withContext(Dispatchers.IO) { runCatching { CoinArt.load(context, coinId, small, own) }.getOrNull() }
    }
    return if (bitmap.first == coinId) bitmap.second else CoinArt.remembered(coinId, small)
}

private val gray = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

@Composable
internal fun CoinImage(coinId: String, modifier: Modifier = Modifier, missing: Boolean = false, small: Boolean = false, own: Boolean = AppSettings.ownPhotos, described: Boolean = true) {
    val bitmap = rememberCoin(coinId, small, own) ?: return Box(modifier)
    Image(bitmap.asImageBitmap(), if (described) Catalog.find(coinId)?.name else null, modifier, contentScale = ContentScale.Fit, alpha = if (missing) .3f else 1f, colorFilter = if (missing) gray else null, filterQuality = FilterQuality.Medium)
}

/** Sombra suave bajo una moneda, dibujada con un degradado para que funcione en todos los Android. */
internal fun DrawScope.coinShadow(center: Offset, radius: Float, strength: Float = .5f) {
    val c = center + Offset(radius * .02f, radius * .06f); val reach = radius * 1.16f
    drawCircle(Brush.radialGradient(0f to Color.Black.copy(alpha = strength), .8f to Color.Black.copy(alpha = strength), .9f to Color.Black.copy(alpha = strength * .4f), 1f to Color.Transparent, center = c, radius = reach), reach, c)
}

/** El hueco de la bandeja donde va cada moneda. */
@Composable
internal fun Hollow(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.drawBehind {
        val r = size.minDimension / 2
        drawCircle(Tone.Ridge, r, center + Offset(0f, 1.5.dp.toPx()))
        drawCircle(Tone.Hollow, r)
        drawCircle(Brush.verticalGradient(listOf(Color.Black.copy(alpha = .5f), Color.Transparent), 0f, size.height * .45f), r)
    }, contentAlignment = Alignment.Center, content = content)
}

/** Progreso como el canto estriado de la moneda: una raya por diseño, encendida si ya se tiene. */
@Composable
internal fun RidgeBar(owned: List<Boolean>, modifier: Modifier = Modifier) {
    val text = "${owned.count { it }} de ${owned.size}"
    Canvas(modifier.fillMaxWidth().height(14.dp).semantics { contentDescription = text }) {
        if (owned.isEmpty()) return@Canvas
        val gap = if (owned.size > 40) 1.dp.toPx() else 2.dp.toPx(); val w = (size.width - gap * (owned.size - 1)) / owned.size
        owned.forEachIndexed { i, has -> drawRoundRect(if (has) Tone.Corn else Tone.Ridge, Offset(i * (w + gap), 0f), Size(w, size.height), CornerRadius(2.dp.toPx())) }
    }
}

/** Número de piezas sobre la esquina de una moneda. */
@Composable
internal fun BoxScope.Badge(count: Int) {
    Box(Modifier.align(Alignment.BottomEnd).background(Tone.Corn, CircleShape).padding(horizontal = 8.dp).height(27.dp).wrapContentSize(), contentAlignment = Alignment.Center) {
        Text("$count", style = MaterialTheme.typography.titleMedium.copy(fontSize = MaterialTheme.typography.bodyLarge.fontSize), color = Tone.Ink)
    }
}

/** Contenido de una pantalla: en tabletas se queda al centro en vez de estirarse. */
internal fun Modifier.page(): Modifier = fillMaxSize().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = 640.dp).fillMaxWidth()

/** Tamaño de letra que crece con la del teléfono, pero solo hasta [most] veces: para sitios donde no cabe más. */
@Composable
internal fun letter(base: Int, most: Float = 1.15f): TextUnit { val scale = LocalDensity.current.fontScale; return (base * scale.coerceAtMost(most) / scale).sp }
