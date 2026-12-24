package pe.colecciona.app

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import android.util.Size
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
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

/** Una moneda sumada en esta tanda; [taughtAt] indica que además se guardó su foto para aprender. */
private class Counted(val coinId: String, val taughtAt: Long?)

/** Lo que se vio en un fotograma: [found] es nulo si no había una moneda en la guía. */
private class LiveFrame(val found: CoinScanner.Found?, val crop: Bitmap?, val side: Int, val takes: Int)

/** Tomas que se esperan antes de pedir ayuda al usuario. */
private const val PATIENCE = 6
private val HELP = setOf(CoinVerdict.DOUBTFUL, CoinVerdict.UNKNOWN)
private val GOOD = Color(0xFF6FE3A1)
private val MAYBE = Color(0xFFFFD66F)

private fun upright(source: Bitmap, degrees: Int): Bitmap =
    if (degrees == 0) source else Bitmap.createBitmap(source, 0, 0, source.width, source.height, Matrix().apply { postRotate(degrees.toFloat()) }, true)

/**
 * Cámara del escáner. Con [captureMode] toma una foto completa de varias monedas; si no, reconoce
 * una moneda a la vez dentro de la guía y la cuenta con un toque o automáticamente.
 */
@Composable
internal fun LiveCoinScanner(dao: CollectionDao, captureMode: Boolean, onClose: () -> Unit, onSwitchMode: () -> Unit, onCapture: (Bitmap) -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val options = remember { ScanOptions(context) }
    var auto by remember { mutableStateOf(options.auto) }
    var voiceOn by remember { mutableStateOf(options.voice) }
    var silver by remember { mutableStateOf(options.silver) }
    val silverNow = remember { AtomicBoolean(options.silver) }
    val records by dao.observeCounts().collectAsState(initial = emptyList())
    val owned = remember(records) { records.associate { it.coinId to it.quantity } }

    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var ready by remember { mutableStateOf(captureMode) }
    var shown by remember { mutableStateOf<LiveFrame?>(null) }
    var shownAt by remember { mutableLongStateOf(0L) }
    var misses by remember { mutableIntStateOf(0) }
    val session = remember { mutableStateListOf<Counted>() }
    val counter = remember { LiveCounter(frames = 2) }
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
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                message = "Sumada: ${name(id)}. Pon la siguiente."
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
            var camera: Camera? = null
            val disposed = AtomicBoolean(false)
            future.addListener({
                if (!disposed.get()) try {
                    val cameraProvider = future.get(); provider = cameraProvider
                    val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                    val worker: UseCase = if (captureMode) {
                        val size = ResolutionStrategy(Size(2048, 1536), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER)
                        ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                            .setResolutionSelector(ResolutionSelector.Builder().setResolutionStrategy(size).build()).build().also { imageCapture = it }
                    } else {
                        var lastTime = 0L; var failures = 0; var samples = 0; var spent = 0L
                        val evidence = EvidenceAccumulator(); var lastSilver = silverNow.get()
                        val detail = ResolutionStrategy(Size(960, 720), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)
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
                                    val withSilver = silverNow.get()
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
                    bound.cameraInfo.zoomState.observe(owner, observer)
                } catch (_: Exception) { error = "No se pudo iniciar la cámara. Prueba con una imagen de la galería." }
            }, main)
            onDispose {
                disposed.set(true)
                analysis?.clearAnalyzer()
                zoomObserver?.let { camera?.cameraInfo?.zoomState?.removeObserver(it) }
                boundCamera = null; imageCapture = null
                useCases.forEach { provider?.unbind(it) }
            }
        }
    }

    BackHandler(onBack = onClose)
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onClose) { Text("‹ Volver") }
            Spacer(Modifier.weight(1f))
            OutlinedButton(onClick = onSwitchMode) { Text(if (captureMode) "Conteo rápido" else "Foto de varias") }
        }
        if (captureMode) Text("Pon varias monedas, sepáralas un poco, con el dibujo hacia arriba y sobre una tela oscura.", style = MaterialTheme.typography.bodySmall)
        if (!granted) Button(onClick = { permission.launch(Manifest.permission.CAMERA) }) { Text("Permitir cámara") }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        val found = shown?.found
        if (granted) Box(Modifier.fillMaxWidth().weight(1f).clipToBounds(), contentAlignment = Alignment.Center) {
            AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
            if (!captureMode) androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val color = when (found?.verdict) { CoinVerdict.SURE -> GOOD; CoinVerdict.DOUBTFUL, CoinVerdict.SHIELD -> MAYBE; else -> Color.White.copy(alpha = .9f) }
                drawCircle(color, radius = minOf(size.width, size.height) * .35f, center = Offset(size.width / 2f, size.height / 2f), style = Stroke(width = (if (found?.verdict == CoinVerdict.SURE) 6 else 3).dp.toPx()))
                // Puntos distintivos que coinciden con el diseño más probable.
                val check = found?.ranking?.firstOrNull()?.points; val photoSide = shown?.side ?: 0
                if (check != null && photoSide > 0 && found?.verdict != CoinVerdict.UNKNOWN) {
                    val guide = minOf(size.width, size.height) * .70f; val left = (size.width - guide) / 2f; val top = (size.height - guide) / 2f
                    for (i in check.matched.indices) if (check.matched[i]) drawCircle(color, radius = 3.dp.toPx(), center = Offset(left + check.x[i] / photoSide * guide, top + check.y[i] / photoSide * guide))
                }
            }
        }
        if (granted) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            fun setZoom(requested: Float) { boundCamera?.cameraControl?.setZoomRatio(requested.coerceIn(minZoom, maxZoom)) }
            if (!captureMode) {
                FilterChip(selected = auto, onClick = { auto = !auto; options.auto = auto; counter.reset() }, label = { Text("Sumar sola") })
                FilterChip(selected = voiceOn, onClick = { voiceOn = !voiceOn; options.voice = voiceOn }, label = { Text("Voz") })
                FilterChip(selected = silver, onClick = { silver = !silver; options.silver = silver; silverNow.set(silver); counter.reset() }, label = { Text("Incluir plata") })
            }
            FilterChip(selected = zoomRatio >= 1.5f, onClick = { setZoom(if (zoomRatio >= 1.5f) 1f else 2f) }, enabled = boundCamera != null && maxZoom >= 2f, label = { Text("Zoom 2×") })
            AssistChip(onClick = {
                runCatching {
                    val point = previewView.meteringPointFactory.createPoint(previewView.width / 2f, previewView.height / 2f)
                    boundCamera?.cameraControl?.startFocusAndMetering(FocusMeteringAction.Builder(point).setAutoCancelDuration(5, java.util.concurrent.TimeUnit.SECONDS).build())
                }
            }, enabled = boundCamera != null, label = { Text("Enfocar") })
        }
        if (captureMode && granted) {
            Button(onClick = {
                val capture = imageCapture ?: return@Button
                capturing = true; error = null
                val main = ContextCompat.getMainExecutor(context)
                capture.takePicture(executor, object : ImageCapture.OnImageCapturedCallback() {
                    override fun onCaptureSuccess(image: ImageProxy) {
                        val photo = try { upright(image.toBitmap(), image.imageInfo.rotationDegrees) } catch (_: Exception) { null } catch (_: OutOfMemoryError) { null } finally { image.close() }
                        main.execute { capturing = false; if (photo != null) onCapture(photo) else error = "No se pudo procesar la foto. Inténtalo otra vez." }
                    }
                    override fun onError(exception: ImageCaptureException) { main.execute { capturing = false; error = "No se pudo tomar la foto. Inténtalo otra vez." } }
                })
            }, enabled = imageCapture != null && !capturing, modifier = Modifier.fillMaxWidth()) { Text(if (capturing) "Tomando foto…" else "Tomar foto") }
        }
        // Alto fijo: la cámara no cambia de tamaño mientras aparecen y desaparecen resultados.
        if (!captureMode && granted) Column(Modifier.fillMaxWidth().height(148.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            when {
                !ready -> Text("Preparando el reconocedor…")
                found == null -> Text(message ?: "Pon una moneda dentro del círculo, con el dibujo hacia arriba.")
                found.verdict == CoinVerdict.SURE -> {
                    val id = found.sureId!!; val quantity = owned[id] ?: 0
                    Text(name(id), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 2)
                    val hits = found.ranking.first().points?.hits
                    Text((if (quantity == 0) "Te falta en la colección" else "Tienes $quantity") + if (hits != null) " · $hits puntos coinciden" else "", style = MaterialTheme.typography.bodyMedium)
                    if (auto) Text(message ?: "Mantenla quieta…", style = MaterialTheme.typography.bodySmall)
                    else Button(onClick = { add(id) }, modifier = Modifier.fillMaxWidth()) { Text("Sumar 1") }
                }
                found.verdict == CoinVerdict.SHIELD -> Text("Esta es la cara del escudo, igual en todas. Voltea la moneda.", style = MaterialTheme.typography.titleMedium)
                found.verdict in HELP && (shown?.takes ?: 0) < PATIENCE -> Text("Comprobando… mantenla quieta.", style = MaterialTheme.typography.titleMedium)
                else -> {
                    Text(if (found.verdict == CoinVerdict.UNKNOWN) "No la reconozco. Si es una de estas, tócala y la recordaré:" else "No estoy seguro. Toca la que sea y la recordaré:", style = MaterialTheme.typography.titleSmall)
                    val crop = shown?.crop
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        found.options.forEach { coin -> OutlinedButton(onClick = { shown = null; add(coin.id, crop) }) { Text(coin.name) } }
                    }
                }
            }
        }
        if (!captureMode && session.isNotEmpty()) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Esta tanda: ${session.size} · última: ${name(session.last().coinId)}", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = {
                val last = session.removeAt(session.lastIndex)
                scope.launch { try {
                    dao.remove(last.coinId); message = "Se quitó ${name(last.coinId)}."
                    // Si se eligió mal, tampoco debe quedar como ejemplo de ese diseño.
                    if (last.taughtAt != null) withContext(Dispatchers.IO) { CoinReferences.files(context).filter { CoinReferences.coinId(it) == last.coinId && it.lastModified() >= last.taughtAt - 1000 }.forEach { CoinReferences.delete(context, it) } }
                } catch (_: Exception) { session.add(last); message = "No se pudo deshacer." } }
            }) { Text("Deshacer") }
        }
    }
}
