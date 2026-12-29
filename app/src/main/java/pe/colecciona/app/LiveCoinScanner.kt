package pe.colecciona.app

import android.Manifest
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.activity.compose.LocalActivity
import android.provider.Settings
import android.net.Uri
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.UseCase
import androidx.camera.core.ZoomState
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CenterFocusWeak
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import pe.colecciona.app.ui.theme.Tone

/** Una moneda sumada en esta tanda; [taughtAt] indica que además se guardó su foto para aprender. */
private class Counted(val coinId: String, val taughtAt: Long?)

/** Lo que se vio en un fotograma: [found] es nulo si no había una moneda en la guía. */
private class LiveFrame(val found: CoinScanner.Found?, val crop: Bitmap?, val side: Int, val takes: Int)

/** Tomas que se esperan antes de pedir ayuda al usuario. */
private const val PATIENCE = 6
private val HELP = setOf(CoinVerdict.DOUBTFUL, CoinVerdict.UNKNOWN)

private fun upright(source: Bitmap, degrees: Int): Bitmap =
    if (degrees == 0) source else Bitmap.createBitmap(source, 0, 0, source.width, source.height, Matrix().apply { postRotate(degrees.toFloat()) }, true)

/**
 * Cámara del escáner. Con [captureMode] toma una foto completa de varias monedas; si no, reconoce
 * una moneda a la vez dentro de la guía y la cuenta con un toque o automáticamente.
 */
@Composable
internal fun LiveCoinScanner(dao: CollectionDao, captureMode: Boolean, onClose: () -> Unit, onMode: (Boolean) -> Unit, onGallery: () -> Unit, onCapture: (Bitmap) -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val options = remember { ScanOptions(context) }
    var auto by remember { mutableStateOf(options.auto) }
    var voiceOn by remember { mutableStateOf(options.voice) }
    // Luz fija en vez de flash: se ve el brillo antes de tomar la foto y se puede acomodar el celular.
    var torch by remember { mutableStateOf(options.torch) }
    val torchNow by rememberUpdatedState(torch)
    var hasTorch by remember { mutableStateOf(false) }
    val silver = AppSettings.silver
    val records by dao.observeCounts().collectAsState(initial = emptyList())
    val owned = remember(records) { records.associate { it.coinId to it.quantity } }

    fun allowed() = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    var granted by remember { mutableStateOf(allowed()) }
    // Tras negarlo dos veces Android ya no muestra la pregunta: solo queda ir a los permisos de la app.
    var blocked by rememberSaveable { mutableStateOf(false) }
    val activity = LocalActivity.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { yes ->
        granted = yes; blocked = !yes && activity?.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA) == false
    }
    // Al volver de los permisos del teléfono, la cámara se enciende sin tener que reabrir la app.
    LifecycleResumeEffect(Unit) { granted = allowed(); onPauseOrDispose {} }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var ready by remember { mutableStateOf(captureMode) }
    var shown by remember { mutableStateOf<LiveFrame?>(null) }
    var shownAt by remember { mutableLongStateOf(0L) }
    var misses by remember { mutableIntStateOf(0) }
    val session = remember { mutableStateListOf<Counted>() }
    val counter = remember { LiveCounter(frames = 2) }
    val burst = remember { Animatable(1f) }
    val voice = remember { if (captureMode) null else CoinVoice(context) }
    DisposableEffect(voice) { onDispose { voice?.close() } }

    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var capturing by remember { mutableStateOf(false) }
    var zoomRatio by remember { mutableFloatStateOf(1f) }
    var minZoom by remember { mutableFloatStateOf(1f) }
    var maxZoom by remember { mutableFloatStateOf(1f) }
    val previewView = remember { PreviewView(context).apply {
        // Con SurfaceView la imagen se sale de su recuadro y tapa los botones; TextureView sí respeta el recorte.
        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        scaleType = if (captureMode) PreviewView.ScaleType.FIT_CENTER else PreviewView.ScaleType.FILL_CENTER
    } }
    val executor = remember { Executors.newSingleThreadExecutor() }
    DisposableEffect(executor) { onDispose { executor.shutdown() } }

    fun name(id: String) = Catalog.coins.firstOrNull { it.id == id }?.name ?: id
    fun add(id: String, teach: Bitmap? = null) {
        counter.markCounted(id)
        scope.launch {
            try {
                dao.add(id)
                session.add(Counted(id, if (teach != null) System.currentTimeMillis() else null))
                if (AppSettings.vibrate) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                launch { burst.snapTo(0f); burst.animateTo(1f, tween(650)) }
                message = "${name(id)}: sumada. Pon la siguiente."
                if (teach != null) withContext(Dispatchers.IO) { runCatching { CoinReferences.save(context, id, teach, android.graphics.Rect(0, 0, teach.width, teach.height)) } }
            } catch (_: Exception) { message = "No se pudo sumar la moneda. Inténtalo otra vez."; counter.reset() }
        }
    }
    val onFrame by rememberUpdatedState { frame: LiveFrame ->
        val now = SystemClock.elapsedRealtime()
        val found = frame.found
        if (found == null) { if (++misses >= 4) shown = null }
        else {
            misses = 0
            // Las opciones dudosas se mantienen quietas un momento para poder tocarlas.
            val holding = found.verdict in HELP && (shown?.takes ?: 0) >= PATIENCE && shown?.found?.verdict in HELP && now - shownAt < 1500
            if (!holding) { shown = frame; shownAt = now }
        }
        val id = counter.observe(found?.sureId, found != null)
        if (id != null) {
            if (voiceOn) voice?.say(name(id) + if ((owned[id] ?: 0) > 0) ", repetida" else ", nueva")
            if (auto) add(id)
        }
    }

    if (granted) {
        DisposableEffect(owner, previewView) {
            val main = ContextCompat.getMainExecutor(context)
            val future = ProcessCameraProvider.getInstance(context)
            var provider: ProcessCameraProvider? = null
            var useCases: List<UseCase> = emptyList()
            var analysis: ImageAnalysis? = null
            var zoomObserver: Observer<ZoomState>? = null
            var stateObserver: Observer<CameraState>? = null
            var camera: Camera? = null
            val disposed = AtomicBoolean(false)
            future.addListener({
                if (!disposed.get()) try {
                    val cameraProvider = future.get(); provider = cameraProvider
                    val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                    val worker: UseCase = if (captureMode) {
                        val size = ResolutionStrategy(android.util.Size(2048, 1536), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER)
                        ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).setFlashMode(ImageCapture.FLASH_MODE_OFF)
                            .setResolutionSelector(ResolutionSelector.Builder().setResolutionStrategy(size).build()).build().also { imageCapture = it }
                    } else {
                        var lastTime = 0L; var failures = 0; var samples = 0; var spent = 0L
                        val evidence = EvidenceAccumulator(); var lastSilver = silver
                        val detail = ResolutionStrategy(android.util.Size(960, 720), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)
                        ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .setResolutionSelector(ResolutionSelector.Builder().setResolutionStrategy(detail).build()).build().also { analyzer ->
                            analysis = analyzer
                            analyzer.setAnalyzer(executor) { frame ->
                                try {
                                    val started = SystemClock.elapsedRealtime()
                                    if (disposed.get() || started - lastTime < 80) return@setAnalyzer
                                    lastTime = started
                                    val vw = previewView.width; val vh = previewView.height
                                    if (vw <= 0 || vh <= 0) return@setAnalyzer
                                    val model = CoinScanner.classifier(context)
                                    val raw = frame.toBitmap(); val angle = frame.imageInfo.rotationDegrees; val sideways = angle == 90 || angle == 270
                                    val guide = FrameGeometry.guide(if (sideways) raw.height else raw.width, if (sideways) raw.width else raw.height, vw, vh)
                                    val src = FrameGeometry.toRaw(guide, raw.width, raw.height, angle)
                                    val photo = upright(Bitmap.createBitmap(raw, src.left, src.top, src.right - src.left, src.bottom - src.top), angle)
                                    val withSilver = AppSettings.silver
                                    if (withSilver != lastSilver) { evidence.reset(); lastSilver = withSilver }
                                    val single = CoinScanner.scanOne(model, photo, withSilver)
                                    val joined = evidence.add(single?.ranking)
                                    val found = single?.let {
                                        val verdict = CoinClassifier.verdict(joined, CoinClassifier.SURE_LIVE)
                                        // Una sola toma no basta para contar.
                                        it.copy(ranking = joined, verdict = if (verdict == CoinVerdict.SURE && evidence.count < 2) CoinVerdict.DOUBTFUL else verdict)
                                    }
                                    val crop = if (found != null && found.verdict in HELP) {
                                        val b = android.graphics.Rect(found.bounds)
                                        if (b.intersect(0, 0, photo.width, photo.height)) Bitmap.createBitmap(photo, b.left, b.top, b.width(), b.height()) else null
                                    } else null
                                    val takes = evidence.count
                                    main.execute { if (!disposed.get()) { ready = true; onFrame(LiveFrame(found, crop, photo.width, takes)) } }
                                    failures = 0
                                    if (context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0) {
                                        spent += SystemClock.elapsedRealtime() - started
                                        if (++samples == 30) { android.util.Log.d("CoinScanMetrics", "frames=30 avg_ms=${spent / 30}"); samples = 0; spent = 0 }
                                    }
                                } catch (_: Exception) {
                                    if (++failures == 3) main.execute { if (!disposed.get()) error = "No se pudieron analizar los fotogramas. Vuelve a abrir la cámara o usa una foto." }
                                } finally { frame.close() }
                            }
                        }
                    }
                    useCases = listOf(preview, worker)
                    val bound = cameraProvider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, worker)
                    camera = bound; boundCamera = bound
                    val observer = Observer<ZoomState> { state -> zoomRatio = state.zoomRatio; minZoom = state.minZoomRatio; maxZoom = state.maxZoomRatio }
                    zoomObserver = observer
                    hasTorch = bound.cameraInfo.hasFlashUnit()
                    // Android apaga la luz al salir de la app: se vuelve a encender cada vez que la cámara abre.
                    val opened = Observer<CameraState> { state -> if (hasTorch && torchNow && state.type == CameraState.Type.OPEN) bound.cameraControl.enableTorch(true) }
                    stateObserver = opened
                    bound.cameraInfo.cameraState.observe(owner, opened)
                    bound.cameraInfo.zoomState.observe(owner, observer)
                } catch (_: Exception) { error = "No se pudo iniciar la cámara. Prueba con una imagen de la galería." }
            }, main)
            onDispose {
                disposed.set(true)
                analysis?.clearAnalyzer()
                zoomObserver?.let { camera?.cameraInfo?.zoomState?.removeObserver(it) }
                stateObserver?.let { camera?.cameraInfo?.cameraState?.removeObserver(it) }
                boundCamera = null; imageCapture = null
                useCases.forEach { provider?.unbind(it) }
            }
        }
    }

    BackHandler(onBack = onClose)
    val found = shown?.found
    val sure = found?.verdict == CoinVerdict.SURE
    val closing by animateFloatAsState(if (sure) 1f else 0f, tween(260), label = "aro")
    fun setZoom(requested: Float) { boundCamera?.cameraControl?.setZoomRatio(requested.coerceIn(minZoom, maxZoom)) }
    fun focus() { runCatching {
        val point = previewView.meteringPointFactory.createPoint(previewView.width / 2f, previewView.height / 2f)
        boundCamera?.cameraControl?.startFocusAndMetering(FocusMeteringAction.Builder(point).setAutoCancelDuration(5, java.util.concurrent.TimeUnit.SECONDS).build())
    } }
    fun shoot() {
        val capture = imageCapture ?: return
        capturing = true; error = null
        val main = ContextCompat.getMainExecutor(context)
        capture.takePicture(executor, object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                val photo = try { upright(image.toBitmap(), image.imageInfo.rotationDegrees) } catch (_: Exception) { null } catch (_: OutOfMemoryError) { null } finally { image.close() }
                main.execute { capturing = false; if (photo != null) onCapture(photo) else error = "No se pudo procesar la foto. Inténtalo otra vez." }
            }
            override fun onError(exception: ImageCaptureException) { main.execute { capturing = false; error = "No se pudo tomar la foto. Inténtalo otra vez." } }
        })
    }
    fun undo() {
        val last = session.removeAt(session.lastIndex)
        scope.launch { try {
            dao.remove(last.coinId); message = "Se quitó ${name(last.coinId)}."
            // Si se eligió mal, tampoco debe quedar como ejemplo de ese diseño.
            if (last.taughtAt != null) withContext(Dispatchers.IO) { CoinReferences.files(context).filter { CoinReferences.coinId(it) == last.coinId && it.lastModified() >= last.taughtAt - 1000 }.forEach { CoinReferences.delete(context, it) } }
        } catch (_: Exception) { session.add(last); message = "No se pudo deshacer." } }
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF1B1716))) {
        Box(Modifier.fillMaxWidth().weight(1f).clipToBounds()) {
            if (granted) AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
            else Column(Modifier.align(Alignment.Center).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (blocked) "Android ya no deja pedir la cámara desde aquí. Actívala en los permisos de la app: Permisos, Cámara, Permitir." else "Para reconocer tus monedas, la app necesita usar la cámara. Las fotos no salen de tu teléfono.", textAlign = TextAlign.Center, color = Tone.Alpaca)
                if (blocked) MainButton("Abrir permisos", Modifier.padding(top = 20.dp)) { runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))) } }
                else MainButton("Permitir cámara", Modifier.padding(top = 20.dp)) { permission.launch(Manifest.permission.CAMERA) }
                Text("También puedes elegir una foto de tu galería, con el botón de arriba.", Modifier.padding(top = 18.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall, color = Tone.Soft)
            }
            if (!captureMode && granted) Canvas(Modifier.fillMaxSize()) {
                val r = minOf(size.width, size.height) * .35f; val middle = Offset(size.width / 2f, size.height / 2f)
                // Oscurece lo de afuera para que se entienda dónde va la moneda.
                val around = Path().apply { addRect(Rect(Offset.Zero, size)); addOval(Rect(middle, r)); fillType = PathFillType.EvenOdd }
                drawPath(around, Color.Black.copy(alpha = .38f))
                drawCircle(if (found == null) Color.White.copy(alpha = .75f) else Tone.Alpaca, r, middle, style = Stroke(3.dp.toPx()))
                if (closing > 0f) drawArc(Tone.Corn, -90f, 360f * closing, false, middle - Offset(r, r), Size(2 * r, 2 * r), style = Stroke(7.dp.toPx(), cap = StrokeCap.Round))
                val b = burst.value
                if (b < 1f) for (k in 0 until 40) { val a = 2 * PI.toFloat() * k / 40; val d = Offset(cos(a), sin(a)); val from = r * (1.05f + .22f * b); drawLine(Tone.Corn.copy(alpha = 1 - b), middle + d * from, middle + d * (from + 20.dp.toPx() * (1 - b * .5f)), 6.dp.toPx(), StrokeCap.Round) }
                // Puntos distintivos que coinciden con el diseño más probable.
                val check = found?.ranking?.firstOrNull()?.points; val photoSide = shown?.side ?: 0
                if (check != null && photoSide > 0 && found.verdict != CoinVerdict.UNKNOWN) {
                    val guide = 2 * r; val left = middle.x - r; val top = middle.y - r
                    for (i in check.matched.indices) if (check.matched[i]) drawCircle(if (sure) Tone.Corn else Tone.Alpaca, 2.5.dp.toPx(), Offset(left + check.x[i] / photoSide * guide, top + check.y[i] / photoSide * guide))
                }
            }
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                RoundIcon(Icons.Default.Close, "Cerrar el escáner", size = 50.dp, color = Color.Black.copy(alpha = .5f), onClick = onClose)
                ModeSwitch(captureMode, onMode)
                RoundIcon(Icons.Outlined.PhotoLibrary, "Elegir una foto de la galería", size = 50.dp, glyph = 24.dp, color = Color.Black.copy(alpha = .5f), onClick = onGallery)
            }
            if (granted && hasTorch) ScanTool(if (torch) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff, "Linterna", torch, Modifier.align(Alignment.BottomStart).padding(12.dp), size = 58.dp) {
                torch = !torch; options.torch = torch; boundCamera?.cameraControl?.enableTorch(torch)
                message = if (torch) "Linterna encendida. Si la moneda brilla mucho, inclina un poco el celular." else "Linterna apagada."
            }
            if (granted) Column(Modifier.align(Alignment.BottomEnd).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (!captureMode) {
                    ScanTool(CoinIcons.Stack, "Suma sola", auto) { auto = !auto; options.auto = auto; counter.reset(); message = if (auto) "Suma sola: encendido. Solo pasa las monedas." else "Suma sola: apagado." }
                    ScanTool(if (voiceOn) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff, "Voz", voiceOn) { voiceOn = !voiceOn; options.voice = voiceOn; message = if (voiceOn) "Voz encendida: dice el nombre de cada moneda." else "Voz apagada." }
                }
                ScanTool(Icons.Default.ZoomIn, "Acercar", zoomRatio >= 1.5f, enabled = boundCamera != null && maxZoom >= 2f) { setZoom(if (zoomRatio >= 1.5f) 1f else 2f) }
                ScanTool(Icons.Default.CenterFocusWeak, "Enfocar", false, enabled = boundCamera != null) { focus() }
            }
        }
        // Alto fijo: la cámara no cambia de tamaño mientras aparecen y desaparecen resultados.
        Column(Modifier.fillMaxWidth().background(Tone.Cloth).navigationBarsPadding().height((if (captureMode) 134.dp else 192.dp) * LocalDensity.current.fontScale.coerceIn(1f, 1.5f)).padding(horizontal = 24.dp, vertical = 14.dp)) {
            if (captureMode) {
                Text(error ?: if (torch && hasTorch) "Dibujo hacia arriba y sobre tela oscura. Si alguna brilla mucho, inclina un poco el celular." else "Sepáralas un poco, con el dibujo hacia arriba, sobre una tela oscura.", style = MaterialTheme.typography.bodyMedium, color = if (error != null) Tone.Alert else Tone.Soft, maxLines = 2)
                Spacer(Modifier.weight(1f))
                MainButton(if (capturing) "Tomando foto…" else "Tomar foto", Modifier.fillMaxWidth(), enabled = imageCapture != null && !capturing, icon = Icons.Default.CameraAlt) { shoot() }
                return@Column
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                val problem = error
                if (problem != null) Text(problem, color = Tone.Alert)
                else if (granted) LiveResult(found, found?.sureId?.let { owned[it] } ?: 0, ready, auto, message, waiting = (shown?.takes ?: 0) < PATIENCE, onAdd = { add(it) }) { coin -> val crop = shown?.crop; shown = null; add(coin.id, crop) }
            }
            Row(Modifier.fillMaxWidth().height(50.dp), verticalAlignment = Alignment.CenterVertically) {
                if (session.isEmpty()) return@Row
                Text("${session.size}", style = MaterialTheme.typography.displayMedium)
                Text((if (session.size == 1) "sumada" else "sumadas") + "\núltima: ${name(session.last().coinId)}", Modifier.weight(1f).padding(horizontal = 12.dp), style = MaterialTheme.typography.bodySmall, color = Tone.Soft, maxLines = 2)
                RoundIcon(Icons.AutoMirrored.Filled.Undo, "Deshacer la última", glyph = 24.dp) { undo() }
            }
        }
    }
}

/** Lo que dice el escáner sobre la moneda que tiene delante. */
@Composable
internal fun LiveResult(found: CoinScanner.Found?, quantity: Int, ready: Boolean, auto: Boolean, message: String?, waiting: Boolean, onAdd: (String) -> Unit, onPick: (Coin) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        when {
            !ready -> Text("Preparando el reconocedor…", style = MaterialTheme.typography.titleMedium)
            found == null -> Text(message ?: "Pon una moneda en el círculo, con el dibujo hacia arriba.", style = MaterialTheme.typography.titleMedium)
            found.verdict == CoinVerdict.SURE -> {
                val id = found.sureId!!; val name = Catalog.find(id)?.name ?: id
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 14.dp)) {
                        Text(name, style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(when { auto && message != null -> message; quantity == 0 -> "Nueva: te faltaba"; else -> "Ya tienes $quantity" }, color = if (quantity == 0) Tone.Corn else Tone.Soft, maxLines = 2)
                    }
                    if (!auto) RoundIcon(CoinIcons.Plus, "Sumar $name", size = 72.dp, glyph = 32.dp, color = Tone.Corn, tint = Tone.Ink, shape = Octagon) { onAdd(id) }
                }
            }
            found.verdict == CoinVerdict.SHIELD -> Text("Este es el escudo, igual en todas. Voltea la moneda.", style = MaterialTheme.typography.titleMedium)
            waiting -> Text("Comprobando, mantenla quieta…", style = MaterialTheme.typography.titleMedium)
            else -> {
                Text(if (found.verdict == CoinVerdict.UNKNOWN) "No la reconozco. ¿Es alguna de estas?" else "No estoy seguro. ¿Cuál es?", style = MaterialTheme.typography.titleSmall)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    found.options.forEach { coin ->
                        Row(Modifier.height(64.dp).press(CircleShape) { onPick(coin) }.background(Tone.Hollow).padding(start = 5.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            CoinImage(coin.id, Modifier.size(54.dp), small = true, own = false, described = false)
                            Text(coin.name, Modifier.padding(start = 9.dp).widthIn(max = 130.dp), style = MaterialTheme.typography.labelMedium, maxLines = 2)
                        }
                    }
                }
            }
        }
    }
}

/** Elige entre contar una moneda o varias, mostrando monedas de verdad y su nombre. */
@Composable
internal fun ModeSwitch(many: Boolean, onMode: (Boolean) -> Unit) {
    Row(Modifier.background(Color.Black.copy(alpha = .55f), CircleShape).padding(4.dp)) {
        listOf(false to listOf("rop-01"), true to listOf("fau-03", "rop-06", "con-07")).forEach { (group, coins) ->
            val on = group == many
            Row(Modifier.height(44.dp).press(CircleShape) { if (!on) onMode(group) }.background(if (on) Tone.Corn else Color.Transparent).semantics { selected = on }.padding(start = 7.dp, end = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(width = (30 + 13 * (coins.size - 1)).dp, height = 30.dp)) {
                    coins.indices.reversed().forEach { i -> CoinImage(coins[i], Modifier.offset(x = (13 * i).dp).size(30.dp).alpha(if (on) 1f else .75f), small = true, own = false, described = false) }
                }
                Text(if (group) "Varias" else "Una", Modifier.padding(start = 6.dp), style = MaterialTheme.typography.labelLarge, fontSize = letter(15), color = if (on) Tone.Ink else Tone.Alpaca, maxLines = 1, softWrap = false)
            }
        }
    }
}

/** Control sobre la cámara con su nombre debajo; encendido se pinta de maíz. */
@Composable
internal fun ScanTool(icon: ImageVector, text: String, on: Boolean, modifier: Modifier = Modifier, size: Dp = 46.dp, enabled: Boolean = true, onClick: () -> Unit) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        RoundIcon(icon, text, Modifier.semantics { selected = on }, size = size, glyph = size / 2, color = if (on) Tone.Corn else Color.Black.copy(alpha = .55f), tint = if (on) Tone.Ink else Tone.Alpaca, enabled = enabled, onClick = onClick)
        // El botón ya dice su nombre: así el lector de pantalla no lo repite.
        Text(text, Modifier.clearAndSetSemantics {}.padding(top = 3.dp).background(Color.Black.copy(alpha = .55f), CircleShape).padding(horizontal = 7.dp, vertical = 1.dp), fontSize = letter(12), style = MaterialTheme.typography.labelSmall, color = Tone.Alpaca, maxLines = 1, softWrap = false)
    }
}
