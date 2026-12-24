package pe.colecciona.app

import android.graphics.Bitmap
import android.graphics.Rect
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pe.colecciona.app.ui.theme.Tone

/** Foto en revisión. Sobrevive a los giros del teléfono y a cambiar de pantalla. */
internal class ScanState : ViewModel() {
    var many by mutableStateOf(false)
    var bitmap by mutableStateOf<Bitmap?>(null)
    var found by mutableStateOf<List<CoinScanner.Found>>(emptyList())
    var assigned by mutableStateOf<Map<Int, String>>(emptyMap())
    /** Monedas que el usuario agregó a mano, además de las encontradas. */
    var extra by mutableStateOf(listOf<String>())
    var fillsPhoto by mutableStateOf(false)
    /** Foto y opción ya analizadas: volver a la pantalla no debe borrar las correcciones. */
    var analyzed: Pair<Bitmap, Boolean>? = null

    fun open(photo: Bitmap) { found = emptyList(); assigned = emptyMap(); extra = emptyList(); fillsPhoto = false; bitmap = photo }
    fun close() { bitmap = null; found = emptyList(); assigned = emptyMap(); extra = emptyList(); analyzed = null }
}

@Composable
internal fun ScanScreen(dao: CollectionDao, counts: Map<String, Int>, onClose: () -> Unit, onMessage: (String) -> Unit) {
    val state: ScanState = viewModel(); val context = LocalContext.current; val scope = rememberCoroutineScope()
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            try { state.open(withContext(Dispatchers.IO) { readPhoto(context, uri) } ?: error("imagen")) }
            catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { onMessage("No se pudo abrir esa imagen.") }
        }
    }
    AnimatedContent(state.bitmap, label = "escáner") { photo ->
        if (photo != null) ReviewScreen(photo, state, dao, counts, onMessage)
        // Cada modo usa la cámara de forma distinta: al cambiar se vuelve a crear la pantalla.
        else key(state.many) { LiveCoinScanner(dao, state.many, onClose, onMode = { state.many = it }, onGallery = { gallery.launch("image/*") }, onCapture = state::open) }
    }
}

/** Qué se está eligiendo a mano: una moneda de la foto o una adicional. */
private sealed interface Picking { data class For(val index: Int) : Picking; data object Extra : Picking }

@Composable
internal fun ReviewScreen(photo: Bitmap, state: ScanState, dao: CollectionDao, counts: Map<String, Int>, onMessage: (String) -> Unit) {
    val context = LocalContext.current; val view = LocalView.current; val scope = rememberCoroutineScope()
    val silver = AppSettings.silver
    var analyzing by remember { mutableStateOf(state.analyzed?.first !== photo) }
    var saving by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf<Picking?>(null) }
    val drawn = remember { Animatable(0f) }
    LaunchedEffect(photo, silver) {
        if (state.analyzed?.first !== photo || state.analyzed?.second != silver) {
            analyzing = true
            try {
                val result = withContext(Dispatchers.Default) { CoinScanner.scanMany(context, photo, silver) }
                state.found = result; state.assigned = result.withIndex().mapNotNull { (i, item) -> item.sureId?.let { i to it } }.toMap(); state.analyzed = photo to silver
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { onMessage("No se pudo analizar la foto. Puedes agregar las monedas a mano.") }
            finally { analyzing = false }
        }
        drawn.animateTo(1f, tween(300 + 130 * state.found.size.coerceAtMost(14)))
    }
    BackHandler { if (picking != null) picking = null else state.close() }

    val chosen = state.assigned.toSortedMap().values + state.extra
    val fresh = chosen.toSet().count { (counts[it] ?: 0) == 0 }

    /** Guarda como ejemplo lo que se eligió a mano y la primera foto de cada diseño. */
    suspend fun learn(everything: Boolean): Int = withContext(Dispatchers.IO) {
        val known = CoinReferences.files(context).map(CoinReferences::coinId).toMutableSet(); var number = 0
        state.assigned.forEach { (index, id) ->
            val item = state.found.getOrNull(index) ?: return@forEach
            if (!everything && item.sureId == id && id in known) return@forEach
            if (runCatching { CoinReferences.save(context, id, photo, item.bounds) }.getOrDefault(false)) { number++; known += id }
        }
        val single = state.extra.singleOrNull()?.takeIf { state.assigned.isEmpty() && state.fillsPhoto }
        if (single != null && runCatching { CoinReferences.save(context, single, photo, Rect(0, 0, photo.width, photo.height)) }.getOrDefault(false)) number++
        number
    }
    fun finish(add: Boolean) {
        if (saving) return
        saving = true
        val copy = chosen.toList(); val news = fresh
        scope.launch {
            try {
                if (add) dao.addBatch(copy)
                val learned = learn(everything = !add)
                if (AppSettings.vibrate) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                onMessage(if (add) (if (copy.size == 1) "1 moneda guardada" else "${copy.size} monedas guardadas") + (if (news == 0) "." else if (news == 1) ", 1 nueva." else ", $news nuevas.") else if (learned > 0) "Aprendí de $learned ${if (learned == 1) "foto" else "fotos"}. Tu colección no cambió." else "No se pudo guardar la foto.")
                // Se cierra la foto para que un segundo toque no cuente dos veces las mismas monedas.
                state.close()
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { onMessage("No se pudo guardar. Tus selecciones siguen aquí.") }
            finally { saving = false }
        }
    }

    Cloth(Modifier.fillMaxSize()) {
        picking?.let { target ->
            Picker(if (target is Picking.For) state.found.getOrNull(target.index)?.options.orEmpty() else emptyList(), silver, onBack = { picking = null }) { coin ->
                if (target is Picking.For) state.assigned = state.assigned + (target.index to coin.id) else state.extra = state.extra + coin.id
                picking = null
            }
            return@Cloth
        }
        Column(Modifier.fillMaxSize()) {
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
                item { Box { PhotoWithRings(photo, state, drawn.value); RoundIcon(Icons.Default.Close, "Descartar la foto", Modifier.statusBarsPadding().padding(12.dp), color = Color.Black.copy(alpha = .5f)) { state.close() } } }
                item {
                    val sure = state.found.count { it.verdict == CoinVerdict.SURE }
                    Text(when {
                        analyzing -> "Reconociendo…"
                        state.found.isEmpty() -> "No encontré monedas. Prueba sobre una tela oscura y sepáralas un poco, o agrégalas a mano."
                        sure == state.found.size -> if (sure == 1) "La reconocí. Revisa y guarda." else "Reconocí las $sure. Revisa y guarda."
                        else -> "Reconocí $sure de ${state.found.size}. Dime cuáles son las demás."
                    }, Modifier.padding(horizontal = 24.dp).padding(top = 18.dp, bottom = 8.dp), style = MaterialTheme.typography.titleMedium)
                }
                items(state.found.size, key = { "moneda-$it" }) { index ->
                    val item = state.found[index]; val id = state.assigned[index]
                    CoinRow(id, index + 1, when {
                        id != null -> Catalog.find(id)?.name.orEmpty()
                        item.verdict == CoinVerdict.SHIELD -> "Es la cara del escudo: voltéala"
                        item.verdict == CoinVerdict.DOUBTFUL -> "No estoy seguro"
                        else -> "No la reconozco"
                    }, note = if (id != null && (counts[id] ?: 0) == 0) "Nueva" else null) {
                        if (id != null) { RoundIcon(Icons.Default.Edit, "Cambiar", glyph = 21.dp, tint = Tone.Soft) { picking = Picking.For(index) }; RoundIcon(Icons.Default.Close, "No contar", glyph = 21.dp, tint = Tone.Soft) { state.assigned = state.assigned - index } }
                        else if (item.verdict != CoinVerdict.SHIELD) Choice("Elegir", true) { picking = Picking.For(index) }
                    }
                }
                items(state.extra.size, key = { "extra-$it" }) { index -> CoinRow(state.extra[index], null, Catalog.find(state.extra[index])?.name.orEmpty(), note = "Agregada a mano") { RoundIcon(Icons.Default.Close, "Quitar", glyph = 21.dp, tint = Tone.Soft) { state.extra = state.extra.filterIndexed { i, _ -> i != index } } } }
                if (!analyzing) item {
                    Column(Modifier.padding(horizontal = 12.dp)) {
                        if (state.found.isEmpty() && state.extra.size == 1) Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(state.fillsPhoto, { state.fillsPhoto = it }, colors = CheckboxDefaults.colors(checkmarkColor = Tone.Ink)); Text("La foto muestra solo esta moneda: apréndela", style = MaterialTheme.typography.bodyMedium)
                        }
                        TextButton({ picking = Picking.Extra }) { Text("Agregar otra a mano") }
                        if (state.assigned.isNotEmpty() || (state.fillsPhoto && state.extra.size == 1)) TextButton({ finish(add = false) }, enabled = !saving) { Text("Solo aprender, sin sumar") }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().background(Tone.Hollow).navigationBarsPadding().padding(horizontal = 24.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${chosen.size}", Modifier.padding(end = 20.dp), style = MaterialTheme.typography.displayMedium)
                MainButton(if (saving) "Guardando…" else if (analyzing) "Reconociendo…" else "Guardar ${if (chosen.size == 1) "moneda" else "monedas"}", Modifier.weight(1f), enabled = chosen.isNotEmpty() && !saving && !analyzing) { finish(add = true) }
            }
        }
    }
}

@Composable
private fun CoinRow(coinId: String?, number: Int?, title: String, note: String?, actions: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 76.dp).padding(start = 24.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Hollow(Modifier.size(58.dp)) { if (coinId != null) CoinImage(coinId, Modifier.size(52.dp), small = true, described = false) else Text("${number ?: ""}", style = MaterialTheme.typography.titleMedium, color = Tone.Soft) }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = if (note == "Nueva") Tone.Corn else Tone.Soft)
        }
        actions()
    }
}

/** La foto con un aro por moneda; los aros se van cerrando en orden al reconocerlas. */
@Composable
private fun PhotoWithRings(photo: Bitmap, state: ScanState, progress: Float) {
    val picture = remember(photo) { photo.asImageBitmap() }
    val ratio = (photo.width.toFloat() / photo.height).coerceIn(.72f, 1.8f)
    Canvas(Modifier.fillMaxWidth().aspectRatio(ratio).clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)).background(Color.Black)) {
        val scale = minOf(size.width / photo.width, size.height / photo.height); val x = (size.width - photo.width * scale) / 2f; val y = (size.height - photo.height * scale) / 2f
        drawImage(picture, dstOffset = IntOffset(x.toInt(), y.toInt()), dstSize = IntSize((photo.width * scale).toInt(), (photo.height * scale).toInt()))
        val paint = android.graphics.Paint().apply { color = android.graphics.Color.rgb(51, 6, 15); textSize = 13.dp.toPx(); isFakeBoldText = true; isAntiAlias = true; textAlign = android.graphics.Paint.Align.CENTER }
        state.found.forEachIndexed { index, item ->
            val turn = (progress * (state.found.size + 1) - index).coerceIn(0f, 1f); if (turn <= 0f) return@forEachIndexed
            val color = if (state.assigned[index] != null) Tone.Corn else Tone.Alpaca
            val center = Offset(x + item.bounds.exactCenterX() * scale, y + item.bounds.exactCenterY() * scale); val r = item.bounds.width() / 2f * scale + 3.dp.toPx()
            drawArc(color, -90f, 360f * turn, false, center - Offset(r, r), Size(2 * r, 2 * r), style = Stroke(4.dp.toPx(), cap = StrokeCap.Round))
            val tag = Offset(center.x - r * .7f, center.y - r * .7f)
            drawCircle(color, 11.dp.toPx() * turn, tag)
            if (turn > .8f) drawContext.canvas.nativeCanvas.drawText("${index + 1}", tag.x, tag.y + 5.dp.toPx(), paint)
        }
    }
}

/** Lista para elegir una moneda; primero las que más se parecen. */
@Composable
private fun Picker(likely: List<Coin>, silver: Boolean, onBack: () -> Unit, onPick: (Coin) -> Unit) {
    var query by remember { mutableStateOf("") }
    val coins = remember(query, silver, likely) {
        val text = SearchIndex.normalizar(query.trim())
        val all = Catalog.shown(silver).filter { text.isEmpty() || SearchIndex.coincide(it, text) }
        if (text.isEmpty()) likely + (all - likely.toSet()) else all
    }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundIcon(Icons.AutoMirrored.Filled.ArrowBack, "Volver", onClick = onBack)
            Text("¿Cuál es?", Modifier.padding(start = 4.dp), style = MaterialTheme.typography.headlineSmall)
        }
        if (likely.isNotEmpty() && query.isEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            likely.forEach { coin -> Column(Modifier.size(width = 112.dp, height = 164.dp).press(RoundedCornerShape(24.dp)) { onPick(coin) }, horizontalAlignment = Alignment.CenterHorizontally) { CoinImage(coin.id, Modifier.size(108.dp), own = false, described = false); Text(coin.name, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelSmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 3) } }
        }
        SearchBox(query) { query = it }
        LazyColumn(contentPadding = PaddingValues(top = 8.dp, bottom = 48.dp)) {
            items(coins, key = { it.id }) { coin ->
                Row(Modifier.fillMaxWidth().press(RoundedCornerShape(20.dp)) { onPick(coin) }.padding(horizontal = 24.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    CoinImage(coin.id, Modifier.size(54.dp), small = true, own = false, described = false)
                    Column(Modifier.padding(start = 14.dp)) { Text(coin.name, style = MaterialTheme.typography.titleSmall); Text(placeAndYear(coin), style = MaterialTheme.typography.bodySmall, color = Tone.Soft) }
                }
            }
        }
    }
}

@Composable
private fun SearchBox(value: String, onChange: (String) -> Unit) = Box(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) { SearchField(value, "Moneda, región o año", Modifier.fillMaxWidth(), focused = false, onChange = onChange) }
