package pe.colecciona.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pe.colecciona.app.ui.theme.ColeccionaTheme
import pe.colecciona.app.ui.theme.Tone

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        super.onCreate(savedInstanceState)
        AppSettings.load(applicationContext)
        val dao = CollectionDatabase.get(applicationContext).counts()
        setContent {
            ColeccionaTheme {
                Cloth(Modifier.fillMaxSize()) {
                    var ready by remember { mutableStateOf(false) }
                    var failed by remember { mutableStateOf(false) }
                    LaunchedEffect(Unit) { try { withContext(Dispatchers.IO) { CatalogUpdates.load(applicationContext) }; PhotoBackup.recover(applicationContext, dao); ready = true } catch (_: Exception) { failed = true } }
                    // Al llegar monedas nuevas se vuelve a componer todo con el catálogo actualizado.
                    if (ready) key(CatalogUpdates.edition) { Colecciona(dao, film = AppSettings.film && CatalogUpdates.edition == 0) }
                    else if (failed) Text("No se pudo terminar de recuperar tu copia. Tus datos se conservan: cierra la app y vuelve a abrirla.", Modifier.align(Alignment.Center).padding(32.dp), textAlign = TextAlign.Center)
                }
            }
        }
    }
}

internal enum class Screen { HOME, ALBUM, SCAN, SETTINGS, SHARE, PHOTOS, ABOUT }

private const val COIN = "moneda"

@Composable
internal fun Colecciona(dao: CollectionDao, start: Screen = Screen.HOME, startCoin: String? = null, film: Boolean = AppSettings.film) {
    val context = LocalContext.current; val scope = rememberCoroutineScope()
    val records by dao.observeCounts().collectAsStateWithLifecycle(initialValue = null)
    val known = records ?: return
    val counts = remember(known) { known.associate { it.coinId to it.quantity } }
    var screen by rememberSaveable { mutableStateOf(start) }
    var previous by rememberSaveable { mutableStateOf(Screen.HOME) }
    var coinId by rememberSaveable { mutableStateOf(startCoin) }
    var coinFrom by remember { mutableStateOf<Rect?>(null) }
    // La película se ve una sola vez por apertura, no al girar el teléfono.
    var playing by rememberSaveable { mutableStateOf(film && start == Screen.HOME && startCoin == null) }
    var album by remember { mutableStateOf(AlbumView()) }
    val messages = remember { SnackbarHostState() }
    fun say(text: String) { scope.launch { messages.currentSnackbarData?.dismiss(); messages.showSnackbar(text) } }
    fun go(to: Screen) { if (to != screen) previous = screen; coinId = null; screen = to }
    fun open(coin: Coin, from: Rect?) { coinFrom = from; coinId = coin.id }
    fun series(id: String?, filter: AlbumFilter) { album = AlbumView(id, filter, batch = album.batch + 1); go(Screen.ALBUM) }

    // Las fotos nuevas se enderezan solas, después de la película y nunca mientras se escanea.
    val saved by CoinReferences.revision.collectAsState()
    LaunchedEffect(saved, playing) { if (!playing) { delay(1200); CoinArt.prepare(context.applicationContext) } }
    LaunchedEffect(screen) { CoinArt.paused = screen == Screen.SCAN }
    // Se espera a estar en Inicio para no cambiar el catálogo a mitad de un conteo.
    LaunchedEffect(screen, playing, coinId) { if (AppSettings.updates && !playing && screen == Screen.HOME && coinId == null) { delay(2500); CatalogUpdates.refresh(context.applicationContext, force = false) } }
    val arrived = CatalogUpdates.notice
    LaunchedEffect(arrived) { if (arrived != null) { messages.showSnackbar(arrived); CatalogUpdates.notice = null } }

    // Una serie recién completada se celebra al salir del escáner. Recuperar una copia no cuenta como logro.
    var last by remember { mutableStateOf(counts) }
    var party by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(counts) { if (counts != last) { if (screen != Screen.SETTINGS) Completed.series(last, counts, AppSettings.silver).firstOrNull()?.let { party = it.id }; last = counts } }
    val saveCopy = rememberSaveCopy(known, ::say)
    val automatic = remember(screen) { hasAutoBackup(context) }
    BackHandler(playing || coinId != null || screen != Screen.HOME) {
        when {
            playing -> playing = false
            coinId != null -> coinId = null
            screen == Screen.PHOTOS || screen == Screen.ABOUT -> go(Screen.SETTINGS)
            screen == Screen.SHARE && previous in setOf(Screen.ALBUM, Screen.SETTINGS) -> go(previous)
            else -> go(Screen.HOME)
        }
    }

    Box(Modifier.fillMaxSize()) {
        AnimatedContent(if (coinId != null) COIN else screen.name, transitionSpec = {
            when {
                targetState == COIN -> fadeIn(tween(260)) togetherWith fadeOut(tween(260))
                initialState == COIN -> fadeIn(tween(220)) togetherWith (fadeOut(tween(220)) + slideOutVertically(tween(260)) { it / 8 })
                targetState == Screen.SCAN.name -> (slideInVertically(tween(380)) { it } + fadeIn(tween(200))) togetherWith fadeOut(tween(300))
                initialState == Screen.SCAN.name -> fadeIn(tween(300)) togetherWith (slideOutVertically(tween(380)) { it } + fadeOut(tween(380)))
                else -> {
                    val forward = Screen.valueOf(targetState).ordinal > Screen.valueOf(initialState).ordinal; val side = if (forward) 1 else -1
                    (slideInHorizontally(tween(340)) { it / 5 * side } + fadeIn(tween(260))) togetherWith (slideOutHorizontally(tween(340)) { -it / 5 * side } + fadeOut(tween(180)))
                }
            }
        }, label = "pantalla") { target ->
            if (target == COIN) {
                val coin = remember { mutableStateOf(Catalog.find(coinId)!!) }
                Catalog.find(coinId)?.let { coin.value = it }
                val siblings = Catalog.shown(AppSettings.silver || Catalog.isSilver(coin.value))
                CoinScreen(coin.value, counts[coin.value.id] ?: 0, coinFrom, onBack = { coinId = null }, onStep = { by -> coinId = siblings[(siblings.indexOf(coin.value) + by + siblings.size) % siblings.size].id },
                    onAdd = { val id = coin.value.id; scope.launch { dao.add(id) } }, onRemove = { val id = coin.value.id; scope.launch { dao.remove(id) } })
            } else when (Screen.valueOf(target)) {
                Screen.HOME -> Cloth(Modifier.fillMaxSize(), relief = "rop-01") { Box(Modifier.statusBarsPadding()) {
                    HomeScreen(counts, playing, remindCopy = CopyReminder.due(known.sumOf { it.quantity }, AppSettings.savedCoins, automatic, System.currentTimeMillis(), AppSettings.quietUntil), onSaveCopy = saveCopy, onFilmEnd = { playing = false }, onReplay = { playing = true }, onSettings = { go(Screen.SETTINGS) }, onShare = { go(Screen.SHARE) }, onOpen = { open(it, null) }, onSeries = { series(it, AlbumFilter.ALL) }, onFilter = { series(null, it) })
                } }
                Screen.ALBUM -> Cloth(Modifier.fillMaxSize()) { Box(Modifier.statusBarsPadding()) { AlbumScreen(album, { album = it }, counts, onShare = { go(Screen.SHARE) }, onCelebrate = { party = it }, onOpen = ::open) } }
                Screen.SCAN -> ScanScreen(dao, counts, onClose = { go(Screen.HOME) }, onMessage = ::say)
                Screen.SETTINGS -> Cloth(Modifier.fillMaxSize()) { SettingsScreen(dao, known, onBack = { go(Screen.HOME) }, onShare = { go(Screen.SHARE) }, onPhotos = { go(Screen.PHOTOS) }, onAbout = { go(Screen.ABOUT) }, onMessage = ::say) }
                Screen.SHARE -> Cloth(Modifier.fillMaxSize()) { ShareScreen(counts, onBack = { go(if (previous == Screen.SHARE || previous == Screen.PHOTOS) Screen.HOME else previous) }, onMessage = ::say) }
                Screen.PHOTOS -> Cloth(Modifier.fillMaxSize()) { PhotosScreen { go(Screen.SETTINGS) } }
                Screen.ABOUT -> Cloth(Modifier.fillMaxSize()) { AboutScreen { go(Screen.SETTINGS) } }
            }
        }
        AnimatedVisibility(coinId == null && !playing && (screen == Screen.HOME || screen == Screen.ALBUM), Modifier.align(Alignment.BottomCenter), enter = fadeIn(tween(300)) + slideInVertically { it / 2 }, exit = fadeOut(tween(160)) + slideOutVertically { it / 2 }) {
            BottomBar(screen, onHome = { go(Screen.HOME) }, onScan = { go(Screen.SCAN) }, onAlbum = { if (screen != Screen.ALBUM) album = album.copy(batch = album.batch + 1); go(Screen.ALBUM) })
        }
        val completed = Catalog.seriesList.firstOrNull { it.id == party }
        if (completed != null && screen != Screen.SCAN && !playing) CelebrationScreen(completed, counts, onClose = { party = null }, onMessage = ::say)
        // La primera vez, después de la película. Quien ya tiene monedas no la necesita.
        if (!AppSettings.welcomed && !playing && screen == Screen.HOME && coinId == null) {
            if (known.any { it.quantity > 0 }) LaunchedEffect(Unit) { AppSettings.welcome() }
            else WelcomeScreen(onScan = { AppSettings.welcome(); go(Screen.SCAN) }, onAlbum = { AppSettings.welcome(); go(Screen.ALBUM) }, onRestore = { AppSettings.welcome(); go(Screen.SETTINGS) }, onClose = { AppSettings.welcome() })
        }
        SnackbarHost(messages, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 58.dp)) { Snackbar(Modifier.padding(horizontal = 16.dp), shape = CircleShape, containerColor = Tone.Alpaca, contentColor = Tone.Ink) { Text(it.visuals.message) } }
    }
}

@Composable
private fun BottomBar(screen: Screen, onHome: () -> Unit, onScan: () -> Unit, onAlbum: () -> Unit) {
    Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(0f to Color.Transparent, .62f to Tone.Cloth)).navigationBarsPadding().padding(top = 42.dp, bottom = 16.dp), contentAlignment = Alignment.BottomCenter) {
        Row(Modifier.width(268.dp).height(62.dp).background(Tone.Hollow, CircleShape).padding(horizontal = 14.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            RoundIcon(CoinIcons.Home, "Inicio", size = 60.dp, glyph = 28.dp, tint = if (screen == Screen.HOME) Tone.Corn else Tone.Alpaca, onClick = onHome)
            RoundIcon(CoinIcons.Tray, "Álbum", size = 60.dp, glyph = 28.dp, tint = if (screen == Screen.ALBUM) Tone.Corn else Tone.Alpaca, onClick = onAlbum)
        }
        RoundIcon(CoinIcons.Scan, "Escanear monedas", Modifier.offset(y = (-10).dp), size = 84.dp, glyph = 38.dp, color = Tone.Corn, tint = Tone.Ink, shape = Octagon, onClick = onScan)
    }
}
