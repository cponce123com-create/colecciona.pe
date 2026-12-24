package pe.colecciona.app

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pe.colecciona.app.ui.theme.Tone

private val glide = CubicBezierEasing(.2f, .9f, .2f, 1f)

/** Giro de la moneda en grados; 0 es el dibujo y 180 el escudo. */
internal class CoinSpin { val turn = Animatable(0f); val tilt = Animatable(0f) }

/**
 * Moneda con volumen: dos caras y un canto estriado hecho con discos muy juntos. Se gira con el dedo y,
 * al soltarla, se acomoda en la cara más cercana.
 */
@Composable
internal fun SpinningCoin(front: ImageBitmap?, back: ImageBitmap?, spin: CoinSpin, dimmed: Boolean, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val dim = remember { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f); timesAssign(ColorMatrix().apply { setToScale(.55f, .55f, .55f, 1f) }) }) }
    Box(modifier.pointerInput(spin) {
        var speed = 0f
        detectDragGestures(onDragStart = { speed = 0f }, onDragEnd = {
            val target = (((spin.turn.value + speed * 9) / 180f).roundToInt() * 180f)
            scope.launch { spin.turn.animateTo(target, spring(.78f, Spring.StiffnessLow)) }
            scope.launch { spin.tilt.animateTo(0f, spring(.7f, Spring.StiffnessLow)) }
        }) { change, drag ->
            change.consume(); val k = 200f / size.width; speed = drag.x * k
            scope.launch { spin.turn.snapTo(spin.turn.value + drag.x * k); spin.tilt.snapTo((spin.tilt.value - drag.y * k * .5f).coerceIn(-26f, 26f)) }
        }
    }.pointerInput(spin) { detectTapGestures { scope.launch { spin.turn.animateTo((spin.turn.value / 180f).roundToInt() * 180f + 180f, tween(700, easing = glide)) } } }
        .semantics { contentDescription = "Moneda: gírala con el dedo" }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) { val squeeze = abs(cos(spin.turn.value * PI.toFloat() / 180f)).coerceAtLeast(.12f); drawContext.transform.scale(squeeze, 1f, center); coinShadow(center, size.minDimension / 2 * .98f, .45f) }
        val layers = 8
        for (i in 0..layers + 1) {
            // El orden de dibujo depende de qué cara mira hacia nosotros: primero lo más lejano.
            Canvas(Modifier.fillMaxSize().graphicsLayer {
                val angle = spin.turn.value; val rad = angle * PI.toFloat() / 180f; val facing = cos(rad) >= 0
                val depth = 9.dp.toPx() * (if (i > layers) 1f else i / layers.toFloat() * 2 - 1)
                rotationY = angle; rotationX = spin.tilt.value; cameraDistance = 14f
                translationX = sin(rad) * depth * (if (facing) 1 else -1)
                translationY = -sin(spin.tilt.value * PI.toFloat() / 180f) * depth * (if (facing) 1 else -1)
                if (i > layers) compositingStrategy = CompositingStrategy.Offscreen
            }) {
                val r = size.minDimension / 2 * .972f
                if (i <= layers) {
                    drawCircle(Color(0xFF7A705C), r)
                    val ridges = 110
                    for (k in 0 until ridges) { val a = 2 * PI.toFloat() * k / ridges; val d = Offset(cos(a), sin(a)); drawLine(Color(0xFFE6DECB), center + d * (r * .93f), center + d * r, 2 * PI.toFloat() * r / ridges * .5f) }
                } else {
                    val angle = spin.turn.value; val shield = cos(angle * PI.toFloat() / 180f) < 0
                    val picture = (if (shield) back else front) ?: return@Canvas
                    val side = size.minDimension.roundToInt()
                    // La cara de atrás se dibuja en espejo porque la capa ya está girada media vuelta.
                    if (shield) drawContext.transform.scale(-1f, 1f, center)
                    drawImage(picture, dstSize = androidx.compose.ui.unit.IntSize(side, side), filterQuality = FilterQuality.High, colorFilter = if (dimmed) dim else null)
                    val shine = center.x + sin(angle * PI.toFloat() / 180f * 1f) * size.width * 1.4f - size.width * .75f * cos(angle * PI.toFloat() / 180f)
                    if (!dimmed) drawRect(Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = .45f), Color.Transparent), Offset(shine - size.width * .28f, 0f), Offset(shine + size.width * .28f, size.height * .3f)), blendMode = BlendMode.SrcAtop)
                }
            }
        }
    }
}

@Composable
internal fun CoinScreen(coin: Coin, quantity: Int, from: Rect?, onBack: () -> Unit, onStep: (Int) -> Unit, onAdd: () -> Unit, onRemove: () -> Unit) {
    val context = LocalContext.current; val view = LocalView.current; val scope = rememberCoroutineScope()
    val spin = remember { CoinSpin() }
    val arrival = remember { Animatable(if (from == null || stillness(context)) 1f else 0f) }
    val burst = remember { Animatable(1f) }
    var landing by remember { mutableStateOf<Rect?>(null) }
    var direction by remember { mutableIntStateOf(1) }
    val revision by CoinArt.revision.collectAsState()
    val hasOwn by produceState(false, coin.id, revision) { value = withContext(Dispatchers.IO) { runCatching { CoinArt.own(context, coin.id) != null }.getOrDefault(false) } }
    var own by rememberSaveable { mutableStateOf(AppSettings.ownPhotos) }
    val front = rememberCoin(coin.id, own = own)
    val back by produceState<Bitmap?>(null, coin.id) { value = withContext(Dispatchers.IO) { runCatching { CoinArt.reference(context, coin.id, CoinArt.Face.SHIELD) }.getOrNull() } }
    val specs by produceState<Map<String, CoinSpecs>>(emptyMap()) { value = withContext(Dispatchers.IO) { CoinFacts.all(context) } }
    val info = specs[coin.id]
    val blank by produceState(false, coin.id) { value = withContext(Dispatchers.IO) { runCatching { CoinArt.isBlank(context, coin.id) }.getOrDefault(false) } }
    LaunchedEffect(Unit) { if (arrival.value < 1f) { launch { spin.turn.snapTo(-360f); spin.turn.animateTo(0f, tween(900, easing = glide)) }; arrival.animateTo(1f, tween(560, easing = glide)) } }
    fun step(by: Int) { direction = by; onStep(by); scope.launch { spin.turn.snapTo(-180f * by); spin.turn.animateTo(0f, tween(650, easing = glide)) } }

    Cloth(Modifier.fillMaxSize(), relief = coin.id) {
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).statusBarsPadding()) {
                Row(Modifier.padding(horizontal = 10.dp).padding(top = 6.dp).fillMaxWidth()) {
                    RoundIcon(Icons.AutoMirrored.Filled.ArrowBack, "Volver", onClick = onBack)
                    Spacer(Modifier.weight(1f))
                    if (hasOwn) RoundIcon(Icons.Outlined.PhotoLibrary, if (own) "Ver la imagen del catálogo" else "Ver mi foto", tint = if (own) Tone.Corn else Tone.Alpaca) { own = !own }
                    RoundIcon(CoinIcons.Flip, "Dar la vuelta") { scope.launch { spin.turn.animateTo((spin.turn.value / 180f).roundToInt() * 180f + 180f, tween(700, easing = glide)) } }
                }
                Box(Modifier.fillMaxWidth().height(300.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.size(300.dp)) {
                        val p = burst.value; if (p >= 1f) return@Canvas
                        val r = size.minDimension / 2 * (.86f + .3f * p)
                        for (k in 0 until 40) { val a = 2 * PI.toFloat() * k / 40; val d = Offset(cos(a), sin(a)); drawLine(Tone.Corn.copy(alpha = 1 - p), center + d * r, center + d * (r + 22.dp.toPx() * (1 - p * .5f)), 6.dp.toPx(), StrokeCap.Round) }
                    }
                    SpinningCoin(front?.asImageBitmap(), back?.asImageBitmap(), spin, dimmed = quantity == 0, Modifier.size(272.dp).onGloballyPositioned { if (landing == null) landing = it.boundsInRoot() }.graphicsLayer {
                        val start = from; val end = landing; val left = 1 - arrival.value
                        if (start != null && end != null && left > 0f) {
                            translationX = (start.center.x - end.center.x) * left; translationY = (start.center.y - end.center.y) * left
                            val s = start.width / end.width; scaleX = s + (1 - s) * arrival.value; scaleY = scaleX
                        }
                    })
                    RoundIcon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Moneda anterior", Modifier.align(Alignment.CenterStart), tint = Tone.Soft) { step(-1) }
                    RoundIcon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Moneda siguiente", Modifier.align(Alignment.CenterEnd), tint = Tone.Soft) { step(1) }
                }
                Column(Modifier.padding(horizontal = 24.dp).padding(top = 18.dp, bottom = 24.dp)) {
                    Text(coin.name, style = MaterialTheme.typography.displaySmall)
                    val issued = Catalog.issueDate(coin)
                    Text((if (coin.region == "Perú") "" else coin.region + ", ") + (if (issued.contains("verificar")) "${coin.year}" else issued), Modifier.padding(top = 6.dp), color = Tone.Soft)
                    FlowRow(Modifier.padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        info?.weightG?.let { Fact(CoinIcons.Weight, "Peso", "${comma(it)} g") }
                        info?.diameterMm?.let { Fact(CoinIcons.Width, "Diámetro", "${comma(it)} mm") }
                        info?.mintage?.let { Fact(CoinIcons.Stack, "Monedas emitidas", if (it >= 1_000_000) "${comma(it / 1e6)} millones" else "%,d".format(java.util.Locale.ROOT, it).replace(',', ' ')) }
                    }
                    Text(Catalog.description(coin), Modifier.padding(top = 18.dp), style = MaterialTheme.typography.bodyLarge)
                    if (blank && !hasOwn) Text("Aún no tenemos una foto de esta moneda. Escanéala, elige su nombre y se verá la tuya.", Modifier.padding(top = 10.dp), color = Tone.Corn)
                    MoreFacts(coin, info)
                }
            }
            Row(Modifier.fillMaxWidth().background(Tone.Hollow).windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 24.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundIcon(CoinIcons.Minus, "Quitar una ${coin.name}", size = 62.dp, color = Tone.Ridge, shape = Octagon, enabled = quantity > 0, onClick = onRemove)
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    AnimatedContent(quantity, transitionSpec = { val up = if (targetState > initialState) 1 else -1; slideInVertically { it * up } togetherWith slideOutVertically { -it * up } }, label = "cantidad") { Text("$it", style = MaterialTheme.typography.displayMedium) }
                    Text(when (quantity) { 0 -> "te falta"; 1 -> "en tu colección"; else -> "${quantity - 1} para canjear" }, style = MaterialTheme.typography.bodySmall, color = Tone.Soft, textAlign = TextAlign.Center)
                }
                RoundIcon(CoinIcons.Plus, "Agregar una ${coin.name}", size = 62.dp, color = Tone.Corn, tint = Tone.Ink, shape = Octagon) {
                    onAdd(); if (AppSettings.vibrate) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    if (!stillness(context)) { scope.launch { burst.snapTo(0f); burst.animateTo(1f, tween(700, easing = glide)) }; scope.launch { spin.turn.animateTo((spin.turn.value / 360f).roundToInt() * 360f + 360f, tween(800, easing = glide)) } }
                }
            }
        }
    }
}

internal fun comma(value: Double): String = (if (value % 1.0 == 0.0) "%.0f" else "%.3f").format(java.util.Locale.ROOT, value).let { if ('.' in it) it.trimEnd('0') else it }.replace('.', ',')

@Composable
private fun Fact(icon: ImageVector, label: String, value: String) {
    Row(Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, label, tint = Tone.Corn, modifier = Modifier.size(21.dp))
        Text(value, Modifier.padding(start = 7.dp), style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

/** Datos técnicos, detalles del dibujo y fuentes: cerrados para no cargar la pantalla. */
@Composable
private fun MoreFacts(coin: Coin, info: CoinSpecs?) {
    val context = LocalContext.current
    var open by rememberSaveable(coin.id) { mutableStateOf(false) }
    val details by produceState<List<String>>(emptyList(), coin.id, open) {
        if (open) value = withContext(Dispatchers.IO) { runCatching {
            val array = org.json.JSONObject(context.assets.open("visual_details.json").bufferedReader().use { it.readText() }).optJSONObject(coin.id)?.optJSONArray("details")
            if (array == null) emptyList() else (0 until array.length()).map { array.getString(it) }
        }.getOrDefault(emptyList()) }
    }
    Row(Modifier.padding(top = 14.dp).height(48.dp).press(RoundedCornerShape(24.dp)) { open = !open }, verticalAlignment = Alignment.CenterVertically) {
        Text("Más datos", style = MaterialTheme.typography.labelLarge, color = Tone.Corn)
        val angle by androidx.compose.animation.core.animateFloatAsState(if (open) 180f else 0f, label = "flecha")
        Icon(Icons.Default.KeyboardArrowDown, null, tint = Tone.Corn, modifier = Modifier.padding(horizontal = 4.dp).rotate(angle))
    }
    AnimatedVisibility(open) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Serie" to Catalog.seriesOf(coin).title, "Material" to info?.material, "Canto" to info?.edge, "Valor" to info?.faceValue, "Año grabado" to info?.mintYear?.toString())
                .forEach { (label, value) -> if (value != null) Row { Text(label, Modifier.weight(.4f), color = Tone.Soft); Text(value, Modifier.weight(.6f)) } }
            fun link(address: String) { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(address))) } }
            TextButton({ link(Catalog.sourceOf(coin)) }) { Text("Norma o ficha del BCRP") }
            info?.source?.takeIf { it != Catalog.sourceOf(coin) }?.let { source -> TextButton({ link(source) }) { Text("Fuente de los datos técnicos") } }
            val credit = PairImages.get(coin)?.let { it.credit to it.source } ?: ("Colecciones chéveres" to FaunaImages.source).takeIf { coin.id.startsWith("fau-") }
            credit?.let { (name, source) -> TextButton({ link(source) }) { Text("Imagen del catálogo: $name") } }
            if (details.isNotEmpty()) Text("En el dibujo", style = MaterialTheme.typography.titleSmall)
            details.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = Tone.Soft) }
        }
    }
}
