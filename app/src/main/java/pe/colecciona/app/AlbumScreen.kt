package pe.colecciona.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import pe.colecciona.app.ui.theme.Tone

internal enum class AlbumFilter(val label: String) { ALL("Todas"), MISSING("Me faltan"), SPARE("Repetidas") }

/** Lo que se está viendo del álbum; [batch] cambia cuando las monedas deben volver a caer en su sitio. */
internal data class AlbumView(val series: String? = "rop", val filter: AlbumFilter = AlbumFilter.ALL, val query: String = "", val batch: Int = 0) {
    fun coins(counts: Map<String, Int>, silver: Boolean): List<Coin> {
        val text = SearchIndex.normalizar(query.trim())
        return base(silver).filter { coin ->
            val quantity = counts[coin.id] ?: 0
            (text.isEmpty() || SearchIndex.coincide(coin, text)) && when (filter) { AlbumFilter.ALL -> true; AlbumFilter.MISSING -> quantity == 0; AlbumFilter.SPARE -> quantity > 1 }
        }
    }
    /** Al buscar se revisan todas las series. */
    fun base(silver: Boolean): List<Coin> = Catalog.shown(silver).filter { series == null || query.isNotBlank() || Catalog.seriesOf(it).id == series }
}

@Composable
internal fun AlbumScreen(view: AlbumView, setView: (AlbumView) -> Unit, counts: Map<String, Int>, onShare: () -> Unit, onCelebrate: (String) -> Unit, onOpen: (Coin, Rect?) -> Unit) {
    val silver = AppSettings.silver
    val base = remember(view.series, view.query, silver) { view.base(silver) }
    val coins = remember(view, counts, silver) { view.coins(counts, silver) }
    val series = Catalog.seriesList.firstOrNull { it.id == view.series }
    var searching by rememberSaveable { mutableStateOf(view.query.isNotEmpty()) }
    val grid = rememberLazyGridState()
    LaunchedEffect(view.batch) { grid.scrollToItem(0) }
    val born = remember(view.batch) { System.nanoTime() }
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LazyRow(Modifier.weight(1f), contentPadding = PaddingValues(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { SeriesToken("Todas las series", view.series == null, { setView(view.copy(series = null, batch = view.batch + 1)) }) {
                    Box(Modifier.size(52.dp).background(Tone.Hollow, CircleShape), contentAlignment = Alignment.Center) { Icon(Icons.Default.GridView, null, Modifier.size(22.dp)) }
                } }
                items(Catalog.shownSeries(silver), key = { it.id }) { one ->
                    val cover = Catalog.shown(silver).filter { Catalog.seriesOf(it).id == one.id }.let { list -> list.firstOrNull { (counts[it.id] ?: 0) > 0 } ?: list.first() }
                    SeriesToken(one.title, view.series == one.id, { searching = false; setView(view.copy(series = one.id, filter = AlbumFilter.ALL, query = "", batch = view.batch + 1)) }) { CoinImage(cover.id, Modifier.size(52.dp), small = true, described = false) }
                }
            }
            RoundIcon(Icons.Default.Share, "Compartir mi álbum", Modifier.padding(end = 10.dp), glyph = 23.dp, onClick = onShare)
        }
        Column(Modifier.padding(horizontal = 20.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(when { view.query.isNotBlank() -> "Resultados"; series != null -> series.title; else -> "Todas las monedas" }, Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
                val done = series != null && view.query.isBlank() && base.size >= 3 && base.all { (counts[it.id] ?: 0) > 0 }
                if (done) Choice("Celebrar", true) { onCelebrate(series!!.id) }
                Text("${base.count { (counts[it.id] ?: 0) > 0 }} de ${base.size}", Modifier.padding(start = 14.dp), style = MaterialTheme.typography.titleMedium, color = Tone.Soft)
            }
            RidgeBar(base.map { (counts[it.id] ?: 0) > 0 }, Modifier.padding(top = 10.dp))
            AnimatedContent(searching, Modifier.padding(top = 12.dp).height(46.dp), transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) }, label = "buscar") { open ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (open) {
                        SearchField(view.query, "Moneda, región o año", Modifier.weight(1f)) { setView(view.copy(query = it)) }
                        RoundIcon(Icons.Default.Close, "Cerrar búsqueda", size = 46.dp) { searching = false; setView(view.copy(query = "")) }
                    } else {
                        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState())) { AlbumFilter.entries.forEach { one -> Choice(one.label, view.filter == one) { setView(view.copy(filter = one, batch = view.batch + 1)) } } }
                        RoundIcon(Icons.Default.Search, "Buscar", size = 46.dp) { searching = true; setView(view.copy(filter = AlbumFilter.ALL)) }
                    }
                }
            }
        }
        LazyVerticalGrid(GridCells.Adaptive(100.dp), Modifier.fillMaxSize(), grid, PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 132.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (coins.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                Text(when {
                    view.query.isNotBlank() -> "No hay ninguna moneda con ese nombre."
                    view.filter == AlbumFilter.MISSING -> "Completo. No te falta ninguna."
                    else -> "Aquí todavía no tienes repetidas."
                }, Modifier.padding(horizontal = 24.dp, vertical = 48.dp), textAlign = TextAlign.Center, color = Tone.Soft)
            }
            itemsIndexed(coins, key = { _, coin -> coin.id }) { index, coin -> Slot(coin, counts[coin.id] ?: 0, index, view.batch, born) { onOpen(coin, it) } }
            // Piezas anunciadas por el BCRP que aún no se emiten.
            if (series?.expected != null && view.filter == AlbumFilter.ALL && view.query.isBlank()) items((series.expected - base.size).coerceAtLeast(0), key = { "pendiente-$it" }) {
                Column(Modifier.alpha(.75f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Hollow(Modifier.fillMaxWidth().aspectRatio(1f)) { Icon(Icons.Default.Schedule, null, tint = Tone.Ridge, modifier = Modifier.size(34.dp)) }
                    Text("Por salir", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelSmall, color = Tone.Soft)
                }
            }
        }
    }
}

@Composable
internal fun SearchField(value: String, hint: String, modifier: Modifier = Modifier, focused: Boolean = true, onChange: (String) -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (focused) runCatching { focus.requestFocus() } }
    BasicTextField(value, onChange, modifier.height(46.dp).focusRequester(focus).semantics { contentDescription = hint }, singleLine = true, textStyle = MaterialTheme.typography.bodyLarge.copy(color = Tone.Alpaca), cursorBrush = SolidColor(Tone.Corn), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search)) { field ->
        Box(Modifier.background(Tone.Hollow, CircleShape).padding(horizontal = 18.dp), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) Text(hint, color = Tone.Soft, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
            field()
        }
    }
}

@Composable
private fun SeriesToken(title: String, selected: Boolean, onClick: () -> Unit, picture: @Composable () -> Unit) {
    val fade by androidx.compose.animation.core.animateFloatAsState(if (selected) 1f else .6f, tween(250), label = "serie")
    Box(Modifier.press(CircleShape, label = title, onClick = onClick).border(3.dp, if (selected) Tone.Corn else androidx.compose.ui.graphics.Color.Transparent, CircleShape).padding(6.dp).alpha(fade).semantics { contentDescription = title }) { picture() }
}

private val land = CubicBezierEasing(.3f, .7f, .3f, 1f)

@Composable
private fun Slot(coin: Coin, quantity: Int, index: Int, batch: Int, born: Long, onOpen: (Rect?) -> Unit) {
    val still = stillness(LocalContext.current)
    // Solo caen las que están a la vista al llegar; al desplazarse ya aparecen en su sitio.
    val place = remember(batch, coin.id) { Animatable(if (!still && quantity > 0 && index < 15 && System.nanoTime() - born < 700_000_000L) 0f else 1f) }
    LaunchedEffect(place) { if (place.value < 1f) { delay(index * 38L); place.animateTo(1f, tween(460, easing = land)) } }
    var bounds by remember { mutableStateOf<Rect?>(null) }
    val spoken = "${coin.name}, " + if (quantity > 0) "tienes $quantity" else "te falta"
    Column(Modifier.press(RoundedCornerShape(24.dp, 24.dp, 4.dp, 4.dp)) { onOpen(bounds) }.clearAndSetSemantics { contentDescription = spoken; onClick { onOpen(bounds); true } }, horizontalAlignment = Alignment.CenterHorizontally) {
        Hollow(Modifier.fillMaxWidth().aspectRatio(1f).onGloballyPositioned { bounds = it.boundsInRoot() }) {
            CoinImage(coin.id, Modifier.padding(5.dp).fillMaxSize().graphicsLayer {
                val p = place.value; val left = 1 - p
                translationY = -46.dp.toPx() * left; scaleX = 1 + .5f * left; scaleY = scaleX; rotationZ = -24 * left; alpha = (p * 2.5f).coerceAtMost(1f)
            }, missing = quantity == 0)
            if (quantity > 1) Badge(quantity)
        }
        Text(coin.name, Modifier.padding(top = 8.dp).padding(horizontal = 2.dp), style = MaterialTheme.typography.labelSmall, color = if (quantity > 0) Tone.Alpaca else Tone.Soft, textAlign = TextAlign.Center, maxLines = 3)
    }
}
