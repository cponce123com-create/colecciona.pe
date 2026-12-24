package pe.colecciona.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import pe.colecciona.app.ui.theme.ColeccionaTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dao = CollectionDatabase.get(applicationContext).counts()
        setContent {
            ColeccionaTheme {
                var ready by remember { mutableStateOf(false) }
                var recoveryError by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    try { PhotoBackup.recover(applicationContext, dao); ready = true }
                    catch (_: Exception) { recoveryError = true }
                }
                if (ready) Colecciona(dao)
                else if (recoveryError) Text("No se pudo recuperar la restauración interrumpida. Tus datos se conservan; vuelve a abrir la aplicación.")
                else Text("Preparando colección…")
            }
        }
    }
}

private enum class Screen(val label: String, val icon: ImageVector) {
    HOME("Inicio", Icons.Default.Home), ALBUM("Álbum", Icons.Default.CollectionsBookmark),
    SCAN("Escanear", Icons.Default.CameraAlt),
    PROFILE("Perfil", Icons.Default.Person)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Colecciona(dao: CollectionDao) {
    val records by dao.observeCounts().collectAsStateWithLifecycle(initialValue = emptyList())
    val counts = remember(records) { records.associate { it.coinId to it.quantity } }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var screenName by rememberSaveable { mutableStateOf(Screen.HOME.name) }
    val screen = Screen.entries.firstOrNull { it.name == screenName } ?: Screen.ALBUM
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("Todas") }
    var seriesId by rememberSaveable { mutableStateOf("all") }
    var notice by remember { mutableStateOf<String?>(null) }
    val selected = Catalog.coins.find { it.id == selectedId }
    val owned = Catalog.coins.count { (counts[it.id] ?: 0) > 0 }
    val total = Catalog.coins.sumOf { counts[it.id] ?: 0 }
    val duplicates = Catalog.coins.sumOf { ((counts[it.id] ?: 0) - 1).coerceAtLeast(0) }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) scope.launch {
            try {
                val snapshot = counts.toMap()
                withContext(Dispatchers.IO) {
                    val stream = context.contentResolver.openOutputStream(uri) ?: error("No se pudo abrir el archivo")
                    stream.bufferedWriter(Charsets.UTF_8).use { out ->
                        out.write("\uFEFFSerie,Moneda,Región,Año,Cantidad\n")
                        Catalog.coins.filter { (snapshot[it.id] ?: 0) > 0 }.forEach { coin ->
                            fun csv(value: String) = "\"" + value.replace("\"", "\"\"") + "\""
                            out.write(listOf(Catalog.seriesOf(coin).title, coin.name, coin.region, (if (coin.year > 0) coin.year.toString() else ""), (snapshot[coin.id] ?: 0).toString()).joinToString(",") { csv(it) } + "\n")
                        }
                    }
                }
                notice = "Archivo CSV guardado correctamente."
            } catch (_: Exception) { notice = "No se pudo guardar el archivo. Inténtalo otra vez." }
        }
    }
    fun navigate(to: Screen) { selectedId = null; screenName = to.name }
    BackHandler(enabled = selected != null || screen != Screen.HOME) {
        if (selected != null) selectedId = null else navigate(Screen.HOME)
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Row(verticalAlignment = Alignment.CenterVertically) {
                    if (screen == Screen.HOME && selected == null) {
                        Image(painterResource(R.drawable.colecciona_logo), contentDescription = "Logo de Colecciona.pe", modifier = Modifier.size(42.dp).clip(CircleShape), contentScale = ContentScale.Fit)
                        Spacer(Modifier.width(11.dp))
                    }
                    Column {
                        Text(if (selected != null) "Ficha de moneda" else if (screen == Screen.HOME) "Colecciona.pe" else screen.label, style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
                        if (screen == Screen.HOME && selected == null) Text("MONEDAS CON HISTORIA", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } },
                navigationIcon = { if (selected != null) IconButton(onClick = { selectedId = null }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface, titleContentColor = MaterialTheme.colorScheme.onSurface, navigationIconContentColor = MaterialTheme.colorScheme.onSurface)
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface, windowInsets = NavigationBarDefaults.windowInsets) {
                Screen.entries.forEach { tab ->
                    NavigationBarItem(selected = screen == tab && selected == null, onClick = { navigate(tab) }, icon = { Icon(tab.icon, null) }, label = { Text(tab.label, maxLines = 1, style = MaterialTheme.typography.labelSmall) }, colors = NavigationBarItemDefaults.colors(selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer, selectedTextColor = MaterialTheme.colorScheme.onSurface, indicatorColor = MaterialTheme.colorScheme.primaryContainer, unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant, unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant))
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (selected != null) {
                CoinDetail(selected, counts[selected.id] ?: 0, add = { scope.launch { dao.add(selected.id) } }, remove = { scope.launch { dao.remove(selected.id) } })
            } else when (screen) {
                Screen.HOME -> Home(owned, total, duplicates, onCatalog = { navigate(Screen.ALBUM) }, onCollection = { navigate(Screen.ALBUM) }, onScan = { navigate(Screen.SCAN) }, counts = counts, openSeries = { id -> navigate(Screen.ALBUM); seriesId = id })
                Screen.ALBUM -> {
                    val visible = remember(query, filter, seriesId, counts) {
                        val text = SearchIndex.normalizar(query.trim())
                        Catalog.coins.filter { coin ->
                            val qty = counts[coin.id] ?: 0
                            (seriesId == "all" || Catalog.seriesOf(coin).id == seriesId) && SearchIndex.coincide(coin, text) && when (filter) { "Tengo" -> qty > 0; "Me faltan" -> qty == 0; "Repetidas" -> qty > 1; else -> true }
                        }
                    }
                    Album(visible, counts, owned, total, query, { query = it }, filter, { filter = it }, seriesId, { seriesId = it }, { selectedId = it.id })
                }
                Screen.SCAN -> ScanScreen(dao)
                Screen.PROFILE -> Profile(owned, total, { exporter.launch("colecciona-mi-coleccion.csv") }, dao, records)
            }
            notice?.let { message ->
                Snackbar(modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp), action = { TextButton(onClick = { notice = null }) { Text("Cerrar", color = MaterialTheme.colorScheme.primaryContainer) } }) { Text(message) }
            }
        }
    }
}


@Composable
private fun Home(owned: Int, total: Int, duplicates: Int, onCatalog: () -> Unit, onCollection: () -> Unit, onScan: () -> Unit, counts: Map<String, Int>, openSeries: (String) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Text("TU COLECCIÓN, TU HISTORIA", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text("¡Bienvenido!", style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Text("Descubre y guarda un pedacito del Perú.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item { ProgressCard(owned, total) }
        item {
            Button(onClick = onScan, modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp), shape = RoundedCornerShape(18.dp), contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp)) {
                Icon(Icons.Default.CameraAlt, null, tint = MaterialTheme.colorScheme.primaryContainer); Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) { Text("Escanear monedas", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold); Text("Fotografía y registra tu colección", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary) }
                Icon(Icons.Default.ChevronRight, null)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickCard("Catálogo", "Explora las monedas", Icons.Default.Search, Modifier.weight(1f), onCatalog)
                QuickCard("Mi colección", "$duplicates repetidas", Icons.AutoMirrored.Filled.List, Modifier.weight(1f), onCollection)
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("Tus series", style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface); Text("Cada moneda tiene una historia", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                TextButton(onClick = onCollection) { Text("Ver todas") }
            }
        }
        items(Catalog.seriesList, key = { it.id }) { series ->
            val members = Catalog.coins.filter { Catalog.seriesOf(it).id == series.id }
            val got = members.count { (counts[it.id] ?: 0) > 0 }
            Card(onClick = { openSeries(series.id) }, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), shape = RoundedCornerShape(18.dp)) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(64.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                        val cover = members.firstOrNull { it.id.startsWith("rop-") || it.id.startsWith("muj-") || it.id.startsWith("fau-") || PairImages.get(it) != null }
                        if (cover != null) CoinPhoto(cover, 54) else Icon(Icons.Default.CollectionsBookmark, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(27.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(series.title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.height(3.dp))
                        Text("$got de ${Catalog.progressDenominator(series, members.size)} diseños", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (series.expected != null && series.expected > members.size) Text("${members.size} incluidos · serie prevista: ${series.expected}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LinearProgressIndicator(progress = { if (Catalog.progressDenominator(series, members.size) == 0) 0f else got.toFloat() / Catalog.progressDenominator(series, members.size) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(5.dp).clip(CircleShape), color = MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.surfaceVariant)
                    }
                    Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item { Text("Tu colección se guarda en este dispositivo.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp)) }
    }
}

@Composable
private fun ProgressCard(owned: Int, total: Int) {
    val count = Catalog.coins.size
    val progress = if (count == 0) 0f else owned.toFloat() / count
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primary))).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("TU PROGRESO", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(5.dp))
                Text("$owned / $count", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
                Text("diseños de los incluidos en la app", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.bodySmall)
            }
            Box(Modifier.size(72.dp).background(MaterialTheme.colorScheme.primary, CircleShape).border(1.dp, MaterialTheme.colorScheme.primaryContainer.copy(alpha = .6f), CircleShape), contentAlignment = Alignment.Center) { CoinPhoto(Catalog.coins.first(), 62) }
        }
        Spacer(Modifier.height(16.dp))
        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape), color = MaterialTheme.colorScheme.primaryContainer, trackColor = Color.White.copy(alpha = .2f))
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("$total monedas registradas", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelSmall); Text("${(progress * 100).toInt()} %", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun CoinMark(text: String, size: Int) {
    Box(Modifier.size(size.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape).border(2.dp, MaterialTheme.colorScheme.primary, CircleShape).padding(5.dp).border(1.dp, MaterialTheme.colorScheme.primary, CircleShape), contentAlignment = Alignment.Center) {
        Text(text, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun QuickCard(title: String, subtitle: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), shape = RoundedCornerShape(18.dp)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp)) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) { Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface); Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@Composable
private fun Album(coins: List<Coin>, counts: Map<String, Int>, owned: Int, total: Int, query: String, setQuery: (String) -> Unit, filter: String, setFilter: (String) -> Unit, seriesId: String, selectSeries: (String) -> Unit, open: (Coin) -> Unit) {
    LazyVerticalGrid(columns = GridCells.Adaptive(130.dp), modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.album_intro), style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(value = query, onValueChange = setQuery, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text(stringResource(R.string.album_search)) }, leadingIcon = { Icon(Icons.Default.Search, null) }, shape = RoundedCornerShape(16.dp))
                Text("$owned diseños · $total monedas en total", style = MaterialTheme.typography.bodyMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { FilterChip(selected = seriesId == "all", onClick = { selectSeries("all") }, label = { Text(stringResource(R.string.album_all_series)) }) }
                    items(Catalog.seriesList, key = { it.id }) { series -> FilterChip(selected = seriesId == series.id, onClick = { selectSeries(series.id) }, label = { Text(series.title) }) }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(listOf("Todas", "Tengo", "Me faltan", "Repetidas")) { label -> FilterChip(selected = filter == label, onClick = { setFilter(label) }, label = { Text(label) }) } }
                Text("${coins.size} diseños", style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (coins.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.album_empty), textAlign = TextAlign.Center)
                TextButton(onClick = { setQuery(""); setFilter("Todas"); selectSeries("all") }) { Text(stringResource(R.string.album_show_all)) }
            }
        }
        Catalog.seriesList.forEach { series ->
            val shown = coins.filter { Catalog.seriesOf(it).id == series.id }
            if (shown.isNotEmpty()) {
                val members = Catalog.coins.filter { Catalog.seriesOf(it).id == series.id }
                val got = members.count { (counts[it.id] ?: 0) > 0 }
                val denominator = Catalog.progressDenominator(series, members.size)
                item(key = "series-${series.id}", span = { GridItemSpan(maxLineSpan) }) {
                    Column(Modifier.fillMaxWidth().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(series.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("$got de $denominator diseños", style = MaterialTheme.typography.bodyMedium)
                        LinearProgressIndicator(progress = { if (denominator == 0) 0f else got.toFloat() / denominator }, modifier = Modifier.fillMaxWidth())
                    }
                }
                gridItems(shown, key = { it.id }) { coin ->
                    val qty = counts[coin.id] ?: 0
                    val badgeScale by animateFloatAsState(if (qty > 0) 1f else .8f, label = "cantidad")
                    Card(onClick = { open(coin) }, modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(contentAlignment = Alignment.Center) {
                                Box(Modifier.then(if (qty == 0) Modifier.alpha(.45f) else Modifier)) { CoinPhoto(coin, 88, grayscale = qty == 0) }
                                if (qty > 0) Surface(modifier = Modifier.align(Alignment.TopEnd).scale(badgeScale), shape = CircleShape, color = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary) { Text("$qty", Modifier.padding(horizontal = 7.dp, vertical = 3.dp), style = MaterialTheme.typography.labelMedium) }
                                else Text("${coin.number}", Modifier.align(Alignment.BottomCenter).background(MaterialTheme.colorScheme.surface, CircleShape).padding(horizontal = 6.dp), style = MaterialTheme.typography.labelMedium)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(coin.name, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(if (qty > 0) "$qty en tu colección" else "Por conseguir", textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                if (filter == "Todas" && query.isBlank()) {
                    val pending = (denominator - members.size).coerceAtLeast(0)
                    repeat(pending) { index ->
                        item(key = "pending-${series.id}-$index") {
                            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                                Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(48.dp))
                                    Text("Próximamente / por registrar", textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// Los 26 recortes conservan el orden de emisión en una cuadrícula de cinco columnas.
@Composable
private fun CoinPhoto(coin: Coin, size: Int, preferPersonal: Boolean = true, grayscale: Boolean = false) {
    val filter = if (grayscale) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null
    val context = LocalContext.current
    val revision by CoinReferences.revision.collectAsState()
    val personal by produceState<android.graphics.Bitmap?>(null, coin.id, revision, preferPersonal to size) {
        value = if (preferPersonal) withContext(Dispatchers.IO) { ReferencePhotos.load(context, coin.id, if (size <= 88) 256 else 512) } else null
    }
    val personalImage = personal
    if (personalImage != null && preferPersonal) {
        Image(bitmap = personalImage.asImageBitmap(), contentDescription = "Tu foto de ${coin.name}", contentScale = ContentScale.Crop, colorFilter = filter, modifier = Modifier.size(size.dp).clip(CircleShape))
        return
    }
    if (size <= 88) {
        val miniature by produceState<Pair<Boolean, android.graphics.Bitmap?>>(false to null, coin.id) {
            value = true to withContext(Dispatchers.IO) { runCatching { ThumbnailPhotos.load(context, coin.id) }.getOrNull() }
        }
        val (loaded, bitmap) = miniature
        if (bitmap != null) {
            Image(bitmap = bitmap.asImageBitmap(), contentDescription = "Moneda ${coin.name}, imagen de referencia", contentScale = ContentScale.Fit, colorFilter = filter, modifier = Modifier.size(size.dp).clip(CircleShape))
            return
        }
        if (!loaded) { Box(Modifier.size(size.dp)); return }
    }
    val pair = PairImages.get(coin)
    if (pair != null) {
        val source = ImageBitmap.imageResource(pair.resource)
        val side = minOf(source.width / 2, source.height)
        val description = "Moneda ${coin.name}, imagen de referencia"
        Canvas(Modifier.size(size.dp).clip(CircleShape).semantics { contentDescription = description }) {
            drawImage(source, srcOffset = IntOffset(0, 0), srcSize = IntSize(side, side), dstSize = IntSize(this.size.width.toInt(), this.size.height.toInt()), colorFilter = filter)
        }
        return
    }
    val fauna = FaunaImages.box(coin)
    if (fauna != null) {
        val source = ImageBitmap.imageResource(R.drawable.fauna_referencias)
        val description = "Moneda ${coin.name}, imagen de referencia"
        Canvas(Modifier.size(size.dp).clip(CircleShape).semantics { contentDescription = description }) {
            drawImage(source, srcOffset = IntOffset(fauna.x, fauna.y), srcSize = IntSize(fauna.side, fauna.side), dstSize = IntSize(this.size.width.toInt(), this.size.height.toInt()), colorFilter = filter)
        }
        return
    }
    if (coin.id.startsWith("muj-")) {
        val source = ImageBitmap.imageResource(R.drawable.bcrp_mujeres)
        val x = (coin.number - 1) * 220
        val description = "Moneda ${coin.name}, imagen del BCRP"
        Canvas(Modifier.size(size.dp).clip(CircleShape).semantics { contentDescription = description }) {
            drawImage(source, srcOffset = IntOffset(x, 0), srcSize = IntSize(220, 220), dstSize = IntSize(this.size.width.toInt(), this.size.height.toInt()), colorFilter = filter)
        }
        return
    }
    if (coin.id == "con-03") {
        Image(painterResource(R.drawable.coin_con_03), contentDescription = "Moneda Toribio Rodríguez de Mendoza, BCRP", contentScale = ContentScale.Fit, colorFilter = filter, modifier = Modifier.size(size.dp).clip(CircleShape))
        return
    }
    if (!coin.id.startsWith("rop-")) { CoinMark("S/ 1", size); return }
    val source = ImageBitmap.imageResource(R.drawable.bcrp_lamina_original)
    val index = coin.number - 1
    val x = (index % 5) * 100
    val y = (index / 5) * 100
    val description = "Moneda ${coin.name}, imagen del BCRP"
    Canvas(Modifier.size(size.dp).clip(CircleShape).semantics { contentDescription = description }) {
        drawImage(source, srcOffset = IntOffset(x, y), srcSize = IntSize(100, 100), dstSize = IntSize(this.size.width.toInt(), this.size.height.toInt()), colorFilter = filter)
    }
}

@Composable
private fun CoinDetail(coin: Coin, quantity: Int, add: () -> Unit, remove: () -> Unit) {
    val context = LocalContext.current
    var enlarged by remember { mutableStateOf(false) }
    var showPersonal by remember(coin.id) { mutableStateOf(true) }
    val revision by CoinReferences.revision.collectAsState()
    val hasPersonal by produceState(false, coin.id, revision) {
        value = withContext(Dispatchers.IO) { CoinReferences.first(context, coin.id) != null }
    }
    val hasReference = PairImages.get(coin) != null || FaunaImages.box(coin) != null || coin.id.startsWith("rop-") || coin.id.startsWith("muj-")
    if (enlarged) AlertDialog(onDismissRequest = { enlarged = false }, title = { Text(coin.name) }, text = { Column(horizontalAlignment = Alignment.CenterHorizontally) { CoinPhoto(coin, 240, showPersonal); Text(if (hasPersonal && showPersonal) "Tu foto guardada en este dispositivo" else if (coin.id.startsWith("fau-") || PairImages.get(coin) != null) "Imagen de referencia de ${PairImages.get(coin)?.credit ?: "Colecciones chéveres"}" else if ((coin.id.startsWith("rop-") || coin.id.startsWith("muj-") || coin.id == "con-03")) "Imagen de referencia BCRP · resolución de origen limitada" else "Imagen pendiente", style = MaterialTheme.typography.bodySmall) } }, confirmButton = { TextButton(onClick = { enlarged = false }) { Text("Cerrar") } })
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.fillMaxWidth().height(220.dp).background(Brush.verticalGradient(listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.surface)), RoundedCornerShape(22.dp)).clickable { enlarged = true }, contentAlignment = Alignment.Center) { CoinPhoto(coin, 176, showPersonal) }
        Text(if (hasPersonal && showPersonal) "Tu foto · toca para ampliar" else if (coin.id.startsWith("fau-") || PairImages.get(coin) != null) "Imagen de referencia · toca para ampliar" else if ((coin.id.startsWith("rop-") || coin.id.startsWith("muj-") || coin.id == "con-03")) "Imagen de referencia BCRP · toca para ampliar" else "Imagen de esta moneda pendiente", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (hasPersonal && hasReference) TextButton(onClick = { showPersonal = !showPersonal }) { Text(if (showPersonal) "Ver imagen de referencia" else "Ver mi foto") }
        PairImages.get(coin)?.takeIf { it.obverse }?.let { pair ->
            val source = ImageBitmap.imageResource(pair.resource)
            val side = minOf(source.width / 2, source.height)
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.coin_obverse), style = MaterialTheme.typography.titleSmall)
                val description = "Anverso de ${coin.name}"
                Canvas(Modifier.size(112.dp).clip(CircleShape).semantics { contentDescription = description }) {
                    drawImage(source, srcOffset = IntOffset(side, 0), srcSize = IntSize(side, side), dstSize = IntSize(size.width.toInt(), size.height.toInt()))
                }
            }
        }
        Text(coin.name, style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
        Text("${Catalog.seriesOf(coin).title} · N.º ${coin.number}", color = MaterialTheme.colorScheme.primary)
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), shape = RoundedCornerShape(16.dp)) { Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text("En mi colección", fontWeight = FontWeight.Bold); Text(if (quantity == 0) "Aún no la tienes" else "$quantity ejemplares", style = MaterialTheme.typography.bodySmall) }; OutlinedButton(onClick = remove, modifier = Modifier.semantics { contentDescription = "Quitar un ejemplar de ${coin.name}" }, enabled = quantity > 0, contentPadding = PaddingValues(horizontal = 14.dp)) { Text("−") }; Text("$quantity", modifier = Modifier.padding(horizontal = 12.dp)); Button(onClick = add, modifier = Modifier.semantics { contentDescription = "Agregar un ejemplar de ${coin.name}" }, contentPadding = PaddingValues(horizontal = 14.dp)) { Text("+") } } }
        Text("Su historia", style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
        Text(Catalog.description(coin), style = MaterialTheme.typography.bodyLarge)
        val visualDetails = remember(coin.id) {
            runCatching {
                val text = context.assets.open("visual_details.json").bufferedReader().use { it.readText() }
                val array = org.json.JSONObject(text).optJSONObject(coin.id)?.optJSONArray("details")
                if (array == null) emptyList() else (0 until array.length()).map { array.getString(it) }
            }.getOrDefault(emptyList())
        }
        var detailsExpanded by rememberSaveable(coin.id) { mutableStateOf(false) }
        TextButton(onClick = { detailsExpanded = !detailsExpanded }) { Text(if (detailsExpanded) "Ocultar detalles visuales" else "Ver detalles visuales") }
        if (detailsExpanded && visualDetails.isEmpty()) {
            Text("Ficha visual detallada pendiente de revisión.", style = MaterialTheme.typography.bodyMedium)
        } else if (detailsExpanded) {
            Text(if (visualDetails.size < 50) "Ficha parcial: ${visualDetails.size} observaciones disponibles. Faltan datos por verificar." else "Observaciones de la imagen de referencia; no son detecciones del escáner.", style = MaterialTheme.typography.bodySmall)
            visualDetails.forEachIndexed { index, detail -> Text("${index + 1}. $detail", style = MaterialTheme.typography.bodyMedium) }
        }
        Text("Características", style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
        val specs by produceState<Map<String, CoinSpecs>?>(null) {
            value = withContext(Dispatchers.IO) { runCatching { context.assets.open("coin_specs.json").bufferedReader().use { CoinSpecs.parse(it.readText()) } }.getOrDefault(emptyMap()) }
        }
        val info = specs?.get(coin.id)
        if (specs == null) Text("Cargando datos técnicos…") else if (info == null) Text("Datos técnicos por verificar") else {
            val fields = listOf(
                "Valor facial" to info.faceValue, "Material" to info.material,
                "Diámetro" to info.diameterMm?.let { "$it mm" }, "Peso" to info.weightG?.let { "$it g" },
                "Canto" to info.edge, "Emisión máxima" to info.mintage?.toString(),
                "Fecha de circulación" to info.circulationDate, "Año grabado" to info.mintYear?.toString()
            )
            fields.forEach { (label, value) -> Text("$label: ${value ?: "por verificar"}", style = MaterialTheme.typography.bodyMedium) }
            info.source?.let { source -> TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(source))) } }) { Text("Consultar fuente de los datos técnicos ↗") } }
        }
        PairImages.get(coin)?.let { pair -> TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(pair.source))) } }) { Text("Fuente de la imagen: ${pair.credit} ↗") } }
        if (coin.id.startsWith("fau-")) TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(FaunaImages.source))) } }) { Text("Fuente de la imagen: Colecciones chéveres ↗") }
        TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Catalog.sourceOf(coin)))) } }) { Text(if (coin.id.startsWith("con-")) "Ver afiche o folleto del BCRP ↗" else "Consultar fuente BCRP ↗") }
    }
}



@Composable
private fun Profile(owned: Int, total: Int, export: () -> Unit, dao: CollectionDao, records: List<CollectionCount>) {
    var showReferences by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val revision by CoinReferences.revision.collectAsState()
    val photos by produceState<List<java.io.File>>(emptyList(), revision) { value = withContext(Dispatchers.IO) { CoinReferences.files(context).sortedBy { it.name } } }
    var deleteTarget by remember { mutableStateOf<java.io.File?>(null) }
    deleteTarget?.let { file ->
        AlertDialog(onDismissRequest = { deleteTarget = null }, title = { Text("Eliminar foto de referencia") }, text = { Text("Se eliminará esta foto guardada en el dispositivo.") }, confirmButton = { TextButton(onClick = { CoinReferences.delete(context, file); deleteTarget = null }) { Text("Eliminar") } }, dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancelar") } })
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Tu espacio", style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
        Text("Disfruta tu colección sin crear una cuenta.")
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) { Column(Modifier.fillMaxWidth().padding(18.dp)) { Text("Colección local", fontWeight = FontWeight.Bold); Text("$owned diseños · $total monedas"); Spacer(Modifier.height(8.dp)); Text("Se guarda en este dispositivo. La sincronización y el respaldo en línea aún no están disponibles.", style = MaterialTheme.typography.bodyMedium) } }
        Text("Exportar colección", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text("Guarda un archivo CSV con los diseños registrados y sus cantidades. Este archivo sirve para consultar tus datos; la restauración aún no está disponible.", style = MaterialTheme.typography.bodyMedium)
        OutlinedButton(onClick = export) { Icon(Icons.Default.FileDownload, null); Spacer(Modifier.width(8.dp)); Text("Guardar CSV") }
        OutlinedButton(onClick = { showReferences = !showReferences }) { Text(if (showReferences) "Ocultar mis fotos de referencia" else "Mis fotos de referencia (${photos.size})") }
        if (showReferences) {
            if (photos.isEmpty()) Text("Aún no tienes fotos de referencia guardadas.")
            photos.forEach { file ->
                val id = CoinReferences.coinId(file)
                val coin = Catalog.coins.firstOrNull { it.id == id }
                val image by produceState<android.graphics.Bitmap?>(null, file.path) { value = withContext(Dispatchers.IO) { android.graphics.BitmapFactory.decodeFile(file.path) } }
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            image?.let { Image(it.asImageBitmap(), contentDescription = "Foto de referencia de ${coin?.name ?: id}", modifier = Modifier.size(64.dp).clip(CircleShape), contentScale = ContentScale.Crop) }
                            Spacer(Modifier.width(12.dp))
                            Text(coin?.name ?: id, style = MaterialTheme.typography.titleSmall)
                        }
                        Row { TextButton(onClick = { CoinReferences.setPrimary(context, file) }) { Text("Usar como principal") }; TextButton(onClick = { deleteTarget = file }) { Text("Eliminar") } }
                    }
                }
            }
        }
        BackupControls(dao, records)
        PeriodicBackupControls()
        Text("Catálogo inicial basado en información del BCRP.", style = MaterialTheme.typography.bodySmall)
    }
}
