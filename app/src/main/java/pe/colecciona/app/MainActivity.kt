package pe.colecciona.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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

private val Green = Color(0xFF1E4030)
private val Gold = Color(0xFFDBC083)
private val Cream = Color(0xFFF8F2E5)
private val Sand = Color(0xFFF0E4CE)
private val Paper = Color(0xFFFFFBF3)
private val Ink = Color(0xFF29372E)
private val Muted = Color(0xFF6C756B)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dao = CollectionDatabase.get(applicationContext).counts()
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Green, secondary = Color(0xFF8B642A), background = Cream, surface = Cream, surfaceVariant = Sand, primaryContainer = Gold, secondaryContainer = Color(0xFFE9D5A6), onSecondaryContainer = Green, tertiary = Green)) {
                Colecciona(dao)
            }
        }
    }
}

private enum class Screen(val label: String, val icon: ImageVector) {
    HOME("Inicio", Icons.Default.Home), CATALOG("Catálogo", Icons.Default.Search),
    SCAN("Escanear", Icons.Default.CameraAlt), COLLECTION("Colección", Icons.AutoMirrored.Filled.List),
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
    val screen = Screen.valueOf(screenName)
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
    fun navigate(to: Screen) { if (screen != to) { query = ""; filter = "Todas"; seriesId = "all" }; selectedId = null; screenName = to.name }
    BackHandler(enabled = selected != null || screen != Screen.HOME) {
        if (selected != null) selectedId = null else navigate(Screen.HOME)
    }
    Scaffold(
        containerColor = Cream,
        topBar = {
            TopAppBar(
                title = { Row(verticalAlignment = Alignment.CenterVertically) {
                    if (screen == Screen.HOME && selected == null) {
                        Image(painterResource(R.drawable.colecciona_logo), contentDescription = "Logo de Colecciona.pe", modifier = Modifier.size(42.dp).clip(CircleShape), contentScale = ContentScale.Fit)
                        Spacer(Modifier.width(11.dp))
                    }
                    Column {
                        Text(if (selected != null) "Ficha de moneda" else if (screen == Screen.HOME) "Colecciona.pe" else screen.label, style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
                        if (screen == Screen.HOME && selected == null) Text("MONEDAS CON HISTORIA", style = MaterialTheme.typography.labelSmall, color = Gold)
                    }
                } },
                navigationIcon = { if (selected != null) IconButton(onClick = { selectedId = null }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Green, titleContentColor = Color.White, navigationIconContentColor = Color.White)
            )
        },
        bottomBar = {
            NavigationBar(containerColor = Green, contentColor = Color.White, windowInsets = NavigationBarDefaults.windowInsets) {
                Screen.entries.forEach { tab ->
                    NavigationBarItem(selected = screen == tab && selected == null, onClick = { navigate(tab) }, icon = { Icon(tab.icon, null) }, label = { Text(tab.label, maxLines = 1, style = MaterialTheme.typography.labelSmall) }, colors = NavigationBarItemDefaults.colors(selectedIconColor = Green, selectedTextColor = Color.White, indicatorColor = Gold, unselectedIconColor = Color.White, unselectedTextColor = Color.White))
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (selected != null) {
                CoinDetail(selected, counts[selected.id] ?: 0, add = { scope.launch { dao.add(selected.id) } }, remove = { scope.launch { dao.remove(selected.id) } })
            } else when (screen) {
                Screen.HOME -> Home(owned, total, duplicates, onCatalog = { navigate(Screen.CATALOG) }, onCollection = { navigate(Screen.COLLECTION) }, onScan = { navigate(Screen.SCAN) }, counts = counts, openSeries = { id -> navigate(Screen.CATALOG); seriesId = id })
                Screen.CATALOG, Screen.COLLECTION -> {
                    val visible = remember(query, filter, seriesId, counts) {
                        val text = SearchIndex.normalizar(query.trim())
                        Catalog.coins.filter { coin ->
                            val qty = counts[coin.id] ?: 0
                            (seriesId == "all" || Catalog.seriesOf(coin).id == seriesId) && SearchIndex.coincide(coin, text) && when (filter) { "Tengo" -> qty > 0; "Me faltan" -> qty == 0; "Repetidas" -> qty > 1; else -> true }
                        }
                    }
                    Album(visible, counts, owned, total, query, { query = it }, filter, { filter = it }, screen == Screen.COLLECTION, seriesId, { seriesId = it }, { selectedId = it.id })
                }
                Screen.SCAN -> ScanScreen(dao)
                Screen.PROFILE -> Profile(owned, total, { exporter.launch("colecciona-mi-coleccion.csv") }, dao, records)
            }
            notice?.let { message ->
                Snackbar(modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp), action = { TextButton(onClick = { notice = null }) { Text("Cerrar", color = Gold) } }) { Text(message) }
            }
        }
    }
}


@Composable
private fun Home(owned: Int, total: Int, duplicates: Int, onCatalog: () -> Unit, onCollection: () -> Unit, onScan: () -> Unit, counts: Map<String, Int>, openSeries: (String) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Text("TU COLECCIÓN, TU HISTORIA", style = MaterialTheme.typography.labelSmall, color = Color(0xFF94763F), fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text("¡Bienvenido!", style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, color = Ink)
            Text("Descubre y guarda un pedacito del Perú.", style = MaterialTheme.typography.bodyMedium, color = Muted)
        }
        item { ProgressCard(owned, total) }
        item {
            Button(onClick = onScan, modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp), shape = RoundedCornerShape(18.dp), contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp)) {
                Icon(Icons.Default.CameraAlt, null, tint = Gold); Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) { Text("Escanear monedas", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold); Text("Fotografía y registra tu colección", style = MaterialTheme.typography.labelSmall, color = Color(0xFFD5E1D5)) }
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
                Column(Modifier.weight(1f)) { Text("Tus series", style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, color = Ink); Text("Cada moneda tiene una historia", style = MaterialTheme.typography.bodySmall, color = Muted) }
                TextButton(onClick = onCollection) { Text("Ver todas") }
            }
        }
        items(Catalog.seriesList, key = { it.id }) { series ->
            val members = Catalog.coins.filter { Catalog.seriesOf(it).id == series.id }
            val got = members.count { (counts[it.id] ?: 0) > 0 }
            Card(onClick = { openSeries(series.id) }, colors = CardDefaults.cardColors(containerColor = Paper), border = BorderStroke(1.dp, Color(0xFFE9DFCD)), shape = RoundedCornerShape(18.dp)) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(64.dp).background(Sand, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                        val cover = members.firstOrNull { it.id.startsWith("rop-") || it.id.startsWith("muj-") || it.id.startsWith("fau-") || PairImages.get(it) != null }
                        if (cover != null) CoinPhoto(cover, 54) else Icon(Icons.Default.CollectionsBookmark, null, tint = Color(0xFF987C47), modifier = Modifier.size(27.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(series.title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall, color = Ink)
                        Spacer(Modifier.height(3.dp))
                        Text("$got de ${Catalog.progressDenominator(series, members.size)} diseños", style = MaterialTheme.typography.labelSmall, color = Muted)
                        if (series.expected != null && series.expected > members.size) Text("${members.size} incluidos · serie prevista: ${series.expected}", style = MaterialTheme.typography.labelSmall, color = Muted)
                        LinearProgressIndicator(progress = { if (Catalog.progressDenominator(series, members.size) == 0) 0f else got.toFloat() / Catalog.progressDenominator(series, members.size) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(5.dp).clip(CircleShape), color = Green, trackColor = Sand)
                    }
                    Icon(Icons.Default.ChevronRight, null, tint = Muted)
                }
            }
        }
        item { Text("Tu colección se guarda en este dispositivo.", style = MaterialTheme.typography.bodySmall, color = Muted, modifier = Modifier.padding(top = 4.dp)) }
    }
}

@Composable
private fun ProgressCard(owned: Int, total: Int) {
    val count = Catalog.coins.size
    val progress = if (count == 0) 0f else owned.toFloat() / count
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Brush.linearGradient(listOf(Color(0xFF315A43), Color(0xFF173A2B)))).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("TU PROGRESO", color = Gold, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(5.dp))
                Text("$owned / $count", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
                Text("diseños de los incluidos en la app", color = Color(0xFFD4E0D4), style = MaterialTheme.typography.bodySmall)
            }
            Box(Modifier.size(72.dp).background(Color(0xFF486D51), CircleShape).border(1.dp, Gold.copy(alpha = .6f), CircleShape), contentAlignment = Alignment.Center) { CoinPhoto(Catalog.coins.first(), 62) }
        }
        Spacer(Modifier.height(16.dp))
        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape), color = Gold, trackColor = Color.White.copy(alpha = .2f))
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("$total monedas registradas", color = Color(0xFFD4E0D4), style = MaterialTheme.typography.labelSmall); Text("${(progress * 100).toInt()} %", color = Gold, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun CoinMark(text: String, size: Int) {
    Box(Modifier.size(size.dp).background(Gold, CircleShape).border(2.dp, Color(0xFF9F7A37), CircleShape).padding(5.dp).border(1.dp, Color(0xFF9F7A37), CircleShape), contentAlignment = Alignment.Center) {
        Text(text, color = Green, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun QuickCard(title: String, subtitle: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = modifier, colors = CardDefaults.cardColors(containerColor = Paper), border = BorderStroke(1.dp, Color(0xFFE9DFCD)), shape = RoundedCornerShape(18.dp)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).background(Sand, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) { Icon(icon, null, tint = Green, modifier = Modifier.size(22.dp)) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) { Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Ink); Text(subtitle, style = MaterialTheme.typography.labelSmall, color = Muted) }
        }
    }
}

@Composable
private fun Album(coins: List<Coin>, counts: Map<String, Int>, owned: Int, total: Int, query: String, setQuery: (String) -> Unit, filter: String, setFilter: (String) -> Unit, collection: Boolean, seriesId: String, selectSeries: (String) -> Unit, open: (Coin) -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        Text(if (collection) "Tu álbum y tus avances" else "Explora las monedas del Perú", color = Green, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = query, onValueChange = setQuery, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Buscar moneda, región o año") }, leadingIcon = { Icon(Icons.Default.Search, null) }, shape = RoundedCornerShape(16.dp))
        Spacer(Modifier.height(8.dp))
        val current = Catalog.coins.filter { seriesId == "all" || Catalog.seriesOf(it).id == seriesId }
        val seriesOwned = current.count { (counts[it.id] ?: 0) > 0 }
        val chosenSeries = Catalog.seriesList.firstOrNull { it.id == seriesId }
        val denominator = if (chosenSeries == null) current.size else Catalog.progressDenominator(chosenSeries, current.size)
        Text("$seriesOwned/$denominator diseños · $total monedas en total", style = MaterialTheme.typography.labelMedium, color = Green)
        if (denominator > current.size) Text("${current.size} fichas disponibles · ${denominator - current.size} aún no incluidas", style = MaterialTheme.typography.labelSmall, color = Muted)
        LinearProgressIndicator(progress = { if (denominator == 0) 0f else seriesOwned.toFloat() / denominator }, modifier = Modifier.fillMaxWidth().padding(top = 7.dp), color = Green, trackColor = Color(0xFFDECDAE))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { FilterChip(selected = seriesId == "all", onClick = { selectSeries("all") }, label = { Text("Todas las series") }) }
            items(Catalog.seriesList, key = { it.id }) { series -> FilterChip(selected = seriesId == series.id, onClick = { selectSeries(series.id) }, label = { Text(series.title) }) }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(listOf("Todas", "Tengo", "Me faltan", "Repetidas")) { label -> FilterChip(selected = filter == label, onClick = { setFilter(label) }, label = { Text(label) }) } }
        Text("${coins.size} diseños", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(bottom = 8.dp))
        if (coins.isEmpty()) {
            Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.Search, null, tint = Green, modifier = Modifier.size(40.dp))
                Spacer(Modifier.height(8.dp))
                Text(if (filter == "Repetidas") "Todavía no tienes monedas repetidas" else if (filter == "Tengo") "Aún no has agregado monedas" else "No encontramos monedas con esos filtros", textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = { setQuery(""); setFilter("Todas"); selectSeries("all") }) { Text("Ver todas las monedas") }
            }
        }
        LazyVerticalGrid(columns = GridCells.Adaptive(115.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
            gridItems(coins, key = { it.id }) { coin ->
                val qty = counts[coin.id] ?: 0
                Card(onClick = { open(coin) }, colors = CardDefaults.cardColors(containerColor = Paper), border = BorderStroke(1.dp, Color(0xFFE9DFCD)), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.fillMaxWidth().background(Cream, RoundedCornerShape(14.dp)).padding(vertical = 10.dp), contentAlignment = Alignment.Center) { CoinPhoto(coin, 88) }; Spacer(Modifier.height(8.dp))
                        Text(coin.name, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, minLines = 2, style = MaterialTheme.typography.bodyMedium)
                        Text(if (coin.year > 0) "${coin.region} · ${coin.year}" else "Año por verificar", style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
                        Text(if (qty > 0) "✓  Tienes $qty" else "Por conseguir", color = if (qty > 0) Green else Muted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
                        if (!coin.id.startsWith("rop-") && !coin.id.startsWith("muj-") && !coin.id.startsWith("fau-") && PairImages.get(coin) == null) {
                            val context = LocalContext.current
                            val revision by CoinReferences.revision.collectAsState()
                            val hasPhoto by produceState(false, coin.id, revision) { value = withContext(Dispatchers.IO) { CoinReferences.first(context, coin.id) != null } }
                            Text(if (hasPhoto) "Tu foto" else "Imagen pendiente", style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
    }
}


// Los 26 recortes conservan el orden de emisión en una cuadrícula de cinco columnas.
@Composable
private fun CoinPhoto(coin: Coin, size: Int, preferPersonal: Boolean = true) {
    val context = LocalContext.current
    val revision by CoinReferences.revision.collectAsState()
    val personal by produceState<android.graphics.Bitmap?>(null, coin.id, revision, preferPersonal to size) {
        value = if (preferPersonal) withContext(Dispatchers.IO) { ReferencePhotos.load(context, coin.id, if (size <= 88) 256 else 512) } else null
    }
    val personalImage = personal
    if (personalImage != null && preferPersonal) {
        Image(bitmap = personalImage.asImageBitmap(), contentDescription = "Tu foto de ${coin.name}", contentScale = ContentScale.Crop, modifier = Modifier.size(size.dp).clip(CircleShape))
        return
    }
    if (size <= 88) {
        val miniature by produceState<Pair<Boolean, android.graphics.Bitmap?>>(false to null, coin.id) {
            value = true to withContext(Dispatchers.IO) { runCatching { ThumbnailPhotos.load(context, coin.id) }.getOrNull() }
        }
        val (loaded, bitmap) = miniature
        if (bitmap != null) {
            Image(bitmap = bitmap.asImageBitmap(), contentDescription = "Moneda ${coin.name}, imagen de referencia", contentScale = ContentScale.Fit, modifier = Modifier.size(size.dp).clip(CircleShape))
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
            drawImage(source, srcOffset = IntOffset(0, 0), srcSize = IntSize(side, side), dstSize = IntSize(this.size.width.toInt(), this.size.height.toInt()))
        }
        return
    }
    val fauna = FaunaImages.box(coin)
    if (fauna != null) {
        val source = ImageBitmap.imageResource(R.drawable.fauna_referencias)
        val description = "Moneda ${coin.name}, imagen de referencia"
        Canvas(Modifier.size(size.dp).clip(CircleShape).semantics { contentDescription = description }) {
            drawImage(source, srcOffset = IntOffset(fauna.x, fauna.y), srcSize = IntSize(fauna.side, fauna.side), dstSize = IntSize(this.size.width.toInt(), this.size.height.toInt()))
        }
        return
    }
    if (coin.id.startsWith("muj-")) {
        val source = ImageBitmap.imageResource(R.drawable.bcrp_mujeres)
        val x = (coin.number - 1) * 220
        val description = "Moneda ${coin.name}, imagen del BCRP"
        Canvas(Modifier.size(size.dp).clip(CircleShape).semantics { contentDescription = description }) {
            drawImage(source, srcOffset = IntOffset(x, 0), srcSize = IntSize(220, 220), dstSize = IntSize(this.size.width.toInt(), this.size.height.toInt()))
        }
        return
    }
    if (coin.id == "con-03") {
        Image(painterResource(R.drawable.coin_con_03), contentDescription = "Moneda Toribio Rodríguez de Mendoza, BCRP", contentScale = ContentScale.Fit, modifier = Modifier.size(size.dp).clip(CircleShape))
        return
    }
    if (!coin.id.startsWith("rop-")) { CoinMark("S/ 1", size); return }
    val source = ImageBitmap.imageResource(R.drawable.bcrp_lamina_original)
    val index = coin.number - 1
    val x = (index % 5) * 100
    val y = (index / 5) * 100
    val description = "Moneda ${coin.name}, imagen del BCRP"
    Canvas(Modifier.size(size.dp).clip(CircleShape).semantics { contentDescription = description }) {
        drawImage(source, srcOffset = IntOffset(x, y), srcSize = IntSize(100, 100), dstSize = IntSize(this.size.width.toInt(), this.size.height.toInt()))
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
        Box(Modifier.fillMaxWidth().height(220.dp).background(Brush.verticalGradient(listOf(Sand, Paper)), RoundedCornerShape(22.dp)).clickable { enlarged = true }, contentAlignment = Alignment.Center) { CoinPhoto(coin, 176, showPersonal) }
        Text(if (hasPersonal && showPersonal) "Tu foto · toca para ampliar" else if (coin.id.startsWith("fau-") || PairImages.get(coin) != null) "Imagen de referencia · toca para ampliar" else if ((coin.id.startsWith("rop-") || coin.id.startsWith("muj-") || coin.id == "con-03")) "Imagen de referencia BCRP · toca para ampliar" else "Imagen de esta moneda pendiente", style = MaterialTheme.typography.labelSmall, color = Color.DarkGray)
        if (hasPersonal && hasReference) TextButton(onClick = { showPersonal = !showPersonal }) { Text(if (showPersonal) "Ver imagen de referencia" else "Ver mi foto") }
        Text(coin.name, style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
        Text("${Catalog.seriesOf(coin).title} · N.º ${coin.number}", color = Green)
        Card(colors = CardDefaults.cardColors(containerColor = Sand), shape = RoundedCornerShape(16.dp)) { Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text("En mi colección", fontWeight = FontWeight.Bold); Text(if (quantity == 0) "Aún no la tienes" else "$quantity ejemplares", style = MaterialTheme.typography.bodySmall) }; OutlinedButton(onClick = remove, enabled = quantity > 0, contentPadding = PaddingValues(horizontal = 14.dp)) { Text("−") }; Text("$quantity", modifier = Modifier.padding(horizontal = 12.dp)); Button(onClick = add, contentPadding = PaddingValues(horizontal = 14.dp)) { Text("+") } } }
        Text("Su historia", style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
        Text(Catalog.description(coin), style = MaterialTheme.typography.bodyLarge)
        val visualDetails = remember(coin.id) {
            runCatching {
                val text = context.assets.open("visual_details.json").bufferedReader().use { it.readText() }
                val array = org.json.JSONObject(text).optJSONObject(coin.id)?.optJSONArray("details")
                if (array == null) emptyList() else (0 until array.length()).map { array.getString(it) }
            }.getOrDefault(emptyList())
        }
        Text("Detalles visuales", style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
        if (visualDetails.isEmpty()) {
            Text("Ficha visual detallada pendiente de revisión.", style = MaterialTheme.typography.bodyMedium)
        } else {
            Text(if (visualDetails.size < 50) "Ficha parcial: ${visualDetails.size} observaciones disponibles. Faltan datos por verificar." else "Observaciones de la imagen de referencia; no son detecciones del escáner.", style = MaterialTheme.typography.bodySmall)
            visualDetails.forEachIndexed { index, detail -> Text("${index + 1}. $detail", style = MaterialTheme.typography.bodyMedium) }
        }
        Text("Características", style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
        val metalDetails = if (Catalog.isSilver(coin)) "Material: plata 0,925\nPeso fino: 1 onza troy\nDiámetro: 37,00 mm\nCalidad: proof\nEmisión máxima: ${if (coin.id == "pla-01") "10 000" else "5 000"} unidades" else "Material: alpaca\nDiámetro: 25,50 mm\nPeso: 7,32 g" + if (coin.id.startsWith("con-") || coin.id.startsWith("muj-")) "\nEmisión máxima: 10 000 000 unidades" else ""
        Text("Ámbito: ${coin.region}\nPuesta en circulación: ${Catalog.issueDate(coin)}\nValor facial: S/ 1,00\nAnverso: escudo de armas del Perú\nReverso: diseño alusivo a ${coin.name}\n$metalDetails\nCanto: estriado", style = MaterialTheme.typography.bodyLarge)
        PairImages.get(coin)?.let { pair -> TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(pair.source))) } }) { Text("Fuente de la imagen: ${pair.credit} ↗") } }
        if (coin.id.startsWith("fau-")) TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(FaunaImages.source))) } }) { Text("Fuente de la imagen: Colecciones chéveres ↗") }
        TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Catalog.sourceOf(coin)))) } }) { Text(if (coin.id.startsWith("con-")) "Ver afiche o folleto del BCRP ↗" else "Consultar fuente BCRP ↗") }
    }
}



@Composable
private fun Profile(owned: Int, total: Int, export: () -> Unit, dao: CollectionDao, records: List<CollectionCount>) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Tu espacio", style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
        Text("Disfruta tu colección sin crear una cuenta.")
        Card(colors = CardDefaults.cardColors(containerColor = Sand)) { Column(Modifier.fillMaxWidth().padding(18.dp)) { Text("Colección local", fontWeight = FontWeight.Bold); Text("$owned diseños · $total monedas"); Spacer(Modifier.height(8.dp)); Text("Se guarda en este dispositivo. La sincronización y el respaldo en línea aún no están disponibles.", style = MaterialTheme.typography.bodyMedium) } }
        Text("Exportar colección", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text("Guarda un archivo CSV con los diseños registrados y sus cantidades. Este archivo sirve para consultar tus datos; la restauración aún no está disponible.", style = MaterialTheme.typography.bodyMedium)
        OutlinedButton(onClick = export) { Icon(Icons.Default.FileDownload, null); Spacer(Modifier.width(8.dp)); Text("Guardar CSV") }
        BackupControls(dao, records)
        PeriodicBackupControls()
        Text("Catálogo inicial basado en información del BCRP.", style = MaterialTheme.typography.bodySmall)
    }
}
