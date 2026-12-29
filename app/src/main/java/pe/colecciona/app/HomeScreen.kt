package pe.colecciona.app

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import pe.colecciona.app.ui.theme.Tone

/** El usuario puede pedirle a Android que quite las animaciones. */
internal fun stillness(context: Context): Boolean = runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)

/** Monedas que caen una sobre otra. Solo guarda las últimas, que son las que se ven. */
internal class CoinPile {
    class Drop(val image: ImageBitmap, val millis: Int, val turn: Float, val dx: Float, val dy: Float) { var start = -1L }
    val drops = ArrayDeque<Drop>()
    /** Hora del cuadro actual: al cambiar, se vuelve a dibujar. */
    var now by mutableLongStateOf(0L)
    var tick by mutableIntStateOf(0)

    fun drop(image: ImageBitmap, millis: Int, straight: Boolean) {
        val r = Random
        drops.addLast(if (straight) Drop(image, millis, 0f, 0f, 0f) else Drop(image, millis, r.nextFloat() * 16 - 8, r.nextFloat() * .04f - .02f, r.nextFloat() * .04f - .02f))
        while (drops.size > 9) drops.removeFirst()
        tick++
    }
    /** Avanza mientras haya alguna cayendo. */
    suspend fun run() {
        while (drops.any { it.start < 0 || now - it.start < it.millis * 1_000_000L }) withFrameNanos { time -> drops.forEach { if (it.start < 0) it.start = time }; now = time }
    }
}

private val fall = CubicBezierEasing(.45f, 0f, .7f, 1f)
private val settle = CubicBezierEasing(.2f, .9f, .2f, 1f)

@Composable
internal fun PileView(pile: CoinPile, modifier: Modifier) {
    LaunchedEffect(pile.tick) { pile.run() }
    Canvas(modifier) {
        val time = pile.now; val side = size.minDimension; val middle = Offset(size.width / 2, size.height / 2)
        pile.drops.forEachIndexed { order, d ->
            val t = if (d.millis == 0) 1f else if (d.start < 0) 0f else ((time - d.start) / (d.millis * 1e6f)).coerceIn(0f, 1f)
            val p = fall.transform(t); val left = 1 - p
            val at = middle + Offset(side * d.dx * (1 + 5 * left), side * d.dy - side * .46f * left)
            val grow = 1 + .55f * left; val alpha = (t / .35f).coerceIn(0f, 1f)
            if (alpha <= 0f) return@forEachIndexed
            // Solo la de abajo y las que caen hacen sombra; si no, se sumarían hasta quedar negras.
            val shade = if (order == 0) .4f else if (p < 1f) .34f * alpha * p else .1f
            if (p > .2f) coinShadow(at + Offset(0f, side * .1f * left), side / 2 * grow, shade)
            withTransform({ translate(at.x, at.y); rotate(d.turn - 50 * left, Offset.Zero); scale(grow, grow, Offset.Zero) }) {
                val half = (side / 2).roundToInt()
                drawImage(d.image, dstOffset = IntOffset(-half, -half), dstSize = IntSize(half * 2, half * 2), alpha = alpha, filterQuality = FilterQuality.Medium)
            }
        }
    }
}

/** El canto de la moneda: una raya por diseño, con un respiro entre series. */
@Composable
internal fun RidgeRing(coins: List<Coin>, owned: (Coin) -> Boolean, lit: () -> Int, modifier: Modifier) {
    val slots = remember(coins) {
        val groups = coins.map { Catalog.seriesOf(it).id }; val gaps = groups.distinct().size
        val unit = 360f / (coins.size + gaps * 1.2f); var at = 0f
        coins.indices.map { i -> if (i > 0 && groups[i] != groups[i - 1]) at += 1.2f * unit; at.also { at += unit } }
    }
    val total = coins.count(owned)
    Canvas(modifier.semantics { contentDescription = "Tienes $total de ${coins.size} diseños" }) {
        val r = size.minDimension / 2; val middle = Offset(size.width / 2, size.height / 2); val shown = lit()
        val thick = (r * (6.28f / coins.size) * .5f).coerceAtMost(6.dp.toPx())
        coins.forEachIndexed { i, coin ->
            if (i >= shown) return@forEachIndexed
            withTransform({ rotate(slots[i], middle) }) { drawLine(if (owned(coin)) Tone.Corn else Tone.Ridge, middle + Offset(0f, -r * .875f), middle + Offset(0f, -r * .975f), thick, StrokeCap.Round) }
        }
    }
}

@Composable
internal fun HomeScreen(counts: Map<String, Int>, playFilm: Boolean, remindCopy: Boolean, onSaveCopy: () -> Unit, onFilmEnd: () -> Unit, onReplay: () -> Unit, onSettings: () -> Unit, onShare: () -> Unit, onOpen: (Coin) -> Unit, onSeries: (String) -> Unit, onFilter: (AlbumFilter) -> Unit) {
    val context = LocalContext.current
    val coins = Catalog.shown(AppSettings.silver)
    val facts by produceState<Map<String, CoinSpecs>>(emptyMap()) { value = withContext(Dispatchers.IO) { CoinFacts.all(context) } }
    val totals = remember(counts, coins, facts) { Totals.of(counts, AppSettings.silver, facts) }
    val pile = remember { CoinPile() }
    var lit by remember { mutableIntStateOf(if (playFilm) 0 else Int.MAX_VALUE) }
    var heroId by rememberSaveable { mutableStateOf<String?>(null) }
    val latest by rememberUpdatedState(counts)
    fun candidates() = coins.filter { (latest[it.id] ?: 0) > 0 }.ifEmpty { coins }
    suspend fun picture(id: String, small: Boolean = false) = withContext(Dispatchers.IO) { runCatching { CoinArt.load(context, id, small)?.asImageBitmap() }.getOrNull() }

    LaunchedEffect(playFilm, coins) {
        if (playFilm && !stillness(context)) {
            lit = 0
            val images = coins.map { picture(it.id, small = true) }
            val last = coins.lastIndex.coerceAtLeast(1)
            delay(150)
            coins.forEachIndexed { i, _ ->
                val u = i / last.toFloat()
                images[i]?.let { pile.drop(it, (320 - 120 * sin(PI.toFloat() * u)).toInt(), straight = false) }
                // Empieza despacio, se acelera y frena en la última.
                delay((48 + 190 * (1 - u).pow(7) + 130 * u.pow(14)).toLong())
                lit = i + 1
            }
            delay(260)
        }
        lit = Int.MAX_VALUE
        // Al terminar, la pantalla se vuelve a componer sin película y este efecto empieza de nuevo.
        if (playFilm) { onFilmEnd(); return@LaunchedEffect }
        val first = Catalog.find(heroId)?.takeIf { it in coins } ?: candidates().random()
        picture(first.id)?.let { pile.drop(it, if (pile.drops.isEmpty()) 0 else 440, straight = true) }
        heroId = first.id
        if (stillness(context)) return@LaunchedEffect
        while (true) {
            delay(4200)
            val next = candidates().filter { it.id != heroId }.randomOrNull() ?: continue
            val image = picture(next.id) ?: continue
            pile.drop(image, 480, straight = true); delay(280); heroId = next.id
        }
    }

    val ui by animateFloatAsState(if (playFilm) 0f else 1f, tween(650, easing = settle), label = "interfaz")
    val hero = Catalog.find(heroId)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // El anillo se achica lo necesario para que los totales no queden debajo del botón de escanear.
        val density = LocalDensity.current; val scale = density.fontScale.coerceAtMost(1.6f)
        val bar = 118.dp + with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
        val tall = maxHeight; val ring: Dp = minOf(maxWidth - 44.dp, tall * .375f, minOf(tall - 64.dp - 146.dp * scale - 62.dp - bar, 400.dp)).coerceAtLeast(176.dp)
        Column(Modifier.page().verticalScroll(rememberScrollState(), enabled = !playFilm).padding(bottom = bar + 10.dp)) {
            Row(Modifier.fillMaxWidth().height(64.dp).padding(start = 20.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).graphicsLayer {
                    val k = 1 - ui; transformOrigin = TransformOrigin(0f, .5f)
                    translationX = 30.dp.toPx() * k; translationY = (tall.toPx() * .62f) * k; scaleX = 1 + .5f * k; scaleY = scaleX
                }, verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(R.drawable.colecciona_logo), null, Modifier.size(40.dp).clip(CircleShape))
                    Text("Colecciona.pe", Modifier.padding(start = 10.dp), style = MaterialTheme.typography.titleLarge, fontSize = letter(22, 1f), maxLines = 1)
                }
                Row(Modifier.alpha(ui)) {
                    RoundIcon(Icons.Default.Share, "Compartir mi álbum", size = 46.dp, glyph = 23.dp, enabled = !playFilm, onClick = onShare)
                    RoundIcon(Icons.Outlined.PlayCircle, "Repetir la película", size = 46.dp, enabled = !playFilm, onClick = onReplay)
                    RoundIcon(Icons.Outlined.Tune, "Ajustes", size = 46.dp, enabled = !playFilm, onClick = onSettings)
                }
            }
            Box(Modifier.align(Alignment.CenterHorizontally).size(ring), contentAlignment = Alignment.Center) {
                RidgeRing(coins, { (counts[it.id] ?: 0) > 0 }, { lit }, Modifier.fillMaxSize())
                PileView(pile, Modifier.size(ring * .77f).clip(NoClip).then(if (hero != null && !playFilm) Modifier.clickable(interactionSource = null, indication = null, onClickLabel = "Ver ${hero.name}") { onOpen(hero) } else Modifier))
            }
            Column(Modifier.graphicsLayer { alpha = ui; translationY = 28.dp.toPx() * (1 - ui) }) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 10.dp).height(54.dp * scale), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(hero?.name.orEmpty(), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                    Text(hero?.let { placeAndYear(it) }.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = Tone.Soft, maxLines = 1)
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 10.dp), Arrangement.SpaceBetween) {
                    BigNumber(totals.owned, "de ${totals.designs}\ndiseños")
                    BigNumber(totals.coins, (if (totals.coins == 1) "moneda" else "monedas") + "\n" + Totals.weightText(totals.grams))
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 12.dp), Arrangement.spacedBy(10.dp)) {
                    Count(CoinIcons.Stack, totals.spare, if (totals.spare == 1) "repetida" else "repetidas", Modifier.weight(1f)) { onFilter(AlbumFilter.SPARE) }
                    Count(CoinIcons.Gap, totals.missing, "me faltan", Modifier.weight(1f)) { onFilter(AlbumFilter.MISSING) }
                }
                if (totals.coins == 0) Text("Aún no registras monedas. Escanea la primera con el botón amarillo, o ábrela en el álbum y toca +.", Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 14.dp), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                if (remindCopy) Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 12.dp).background(Tone.Ridge, RoundedCornerShape(24.dp)).padding(start = 18.dp, end = 6.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (AppSettings.savedCoins < 0) "Tus ${totals.coins} monedas no tienen copia." else "Sumaste ${totals.coins - AppSettings.savedCoins} desde tu última copia.", Modifier.weight(1f).padding(end = 10.dp), style = MaterialTheme.typography.bodyMedium)
                    Choice("Guardar", true, onClick = onSaveCopy)
                    RoundIcon(Icons.Default.Close, "Recordar después", size = 42.dp, glyph = 20.dp, tint = Tone.Soft) { AppSettings.remindLater(System.currentTimeMillis()) }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.Top) {
                    Catalog.shownSeries(AppSettings.silver).forEach { series ->
                        val members = coins.filter { Catalog.seriesOf(it).id == series.id }
                        val front = members.sortedByDescending { (counts[it.id] ?: 0) > 0 }.take(3)
                        Column(Modifier.width(140.dp).press(RectangleShape, label = "Ver la serie") { onSeries(series.id) }) {
                            Box(Modifier.height(74.dp).fillMaxWidth()) {
                                front.indices.reversed().forEach { i -> CoinImage(front[i].id, Modifier.offset(x = (30 * i).dp, y = 2.dp).size(70.dp).alpha(if (i == 2) .6f else 1f), small = true, missing = (counts[front[i].id] ?: 0) == 0, described = false) }
                            }
                            Text(shortTitle(series), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelLarge, maxLines = 2)
                            Text("${members.count { (counts[it.id] ?: 0) > 0 }} de ${members.size}", style = MaterialTheme.typography.bodySmall, color = Tone.Soft)
                        }
                    }
                }
            }
        }
        if (playFilm) Box(Modifier.fillMaxSize().clickable(interactionSource = null, indication = null, onClickLabel = "Entrar") { onFilmEnd() }.padding(bottom = 46.dp), contentAlignment = Alignment.BottomCenter) {
            Text("Toca para entrar", style = MaterialTheme.typography.bodyMedium, color = Tone.Soft)
        }
    }
}

/** Las monedas que caen se salen de su recuadro; no hay que recortarlas. */
private val NoClip = object : androidx.compose.ui.graphics.Shape {
    override fun createOutline(size: androidx.compose.ui.geometry.Size, layoutDirection: androidx.compose.ui.unit.LayoutDirection, density: androidx.compose.ui.unit.Density) =
        androidx.compose.ui.graphics.Outline.Rectangle(androidx.compose.ui.geometry.Rect(-size.width, -size.height, size.width * 2, size.height * 2))
}

@Composable
private fun Count(icon: ImageVector, value: Int, label: String, modifier: Modifier, onClick: () -> Unit) {
    Row(modifier.height(50.dp).press(CircleShape, onClick = onClick).background(Tone.Hollow).padding(horizontal = 10.dp), Arrangement.Center, Alignment.CenterVertically) {
        // Con letra grande no cabe todo: se queda el texto, que es lo que se lee.
        if (LocalDensity.current.fontScale <= 1.15f) Icon(icon, null, tint = Tone.Corn, modifier = Modifier.size(22.dp))
        Text("$value", Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleMedium, fontSize = letter(20, 1.3f))
        Text(label, Modifier.padding(start = 6.dp), style = MaterialTheme.typography.bodyMedium, fontSize = letter(15, 1.3f), color = Tone.Soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun BigNumber(value: Int, label: String) {
    Row(Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        Text("$value", style = MaterialTheme.typography.displayLarge, fontSize = letter(if (value < 1000) 54 else 40, 1.2f), maxLines = 1)
        Text(label, Modifier.padding(start = 8.dp, top = 6.dp), style = MaterialTheme.typography.bodyMedium, fontSize = letter(15, 1.6f), lineHeight = letter(21, 1.6f), color = Tone.Soft)
    }
}

internal fun placeAndYear(coin: Coin): String = if (coin.region == "Perú" || coin.region.isBlank()) "${coin.year}" else "${coin.region}, ${coin.year}"

/** Título de serie sin las palabras que se repiten en todas. */
internal fun shortTitle(series: Catalog.Series): String = when (series.id) {
    "rec" -> "Recursos Naturales"; "fau" -> "Fauna Silvestre Amenazada"; "muj" -> "La Mujer en la Independencia"
    "cer" -> "Cerámica Precolombina"; "esp" -> "Conmemorativas"; "bic" -> "Bicentenario en plata"; "pla" -> "Otras de plata"; else -> series.title
}
