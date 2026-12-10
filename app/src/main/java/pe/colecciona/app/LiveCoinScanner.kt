package pe.colecciona.app

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Rect
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.lifecycle.Observer
import androidx.camera.core.ZoomState
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

private data class LiveMatch(val candidates: List<CoinMatcher.Suggestion>, val image: Bitmap)

@Composable
internal fun LiveCoinScanner(dao: CollectionDao, captureMode: Boolean, onClose: () -> Unit, onCapture: (Bitmap) -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    var match by remember { mutableStateOf<LiveMatch?>(null) }
    var chosenId by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var liveCandidates by remember { mutableStateOf<List<CoinMatcher.Suggestion>>(emptyList()) }
    var liveStable by remember { mutableStateOf(false) }
    var circleVisible by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var zoomRatio by remember { mutableFloatStateOf(1f) }
    var minZoom by remember { mutableFloatStateOf(1f) }
    var maxZoom by remember { mutableFloatStateOf(1f) }
    val paused = remember { AtomicBoolean(false) }
    val captureRequested = remember { AtomicBoolean(false) }
    val reviewRequested = remember { AtomicBoolean(false) }
    val previewView = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }
    var referenceCount by remember { mutableIntStateOf(0) }
    var referencesLoaded by remember { mutableStateOf(false) }
    val reloadReferences = remember { AtomicBoolean(true) }
    if (granted) {
        DisposableEffect(owner, previewView) {
            reloadReferences.set(true)
            val executor = Executors.newSingleThreadExecutor()
            val future = ProcessCameraProvider.getInstance(context)
            var provider: ProcessCameraProvider? = null
            var preview: Preview? = null
            var analysis: ImageAnalysis? = null
            var zoomObserver: Observer<ZoomState>? = null
            var camera: Camera? = null
            val disposed = AtomicBoolean(false)
            future.addListener({
                if (!disposed.get()) try {
                    provider = future.get()
                    preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                    analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                    var lastTime = 0L
                    var templates: List<Pair<String, IntArray>> = emptyList()
                    var failures = 0
                    var sampleCount = 0
                    var sampleNanos = 0L
                    var sampleStart = android.os.SystemClock.elapsedRealtimeNanos()
                    val evidence = LiveEvidence()
                    analysis!!.setAnalyzer(executor) { frame ->
                        try {
                            val now = android.os.SystemClock.elapsedRealtime()
                            if (!disposed.get() && !paused.get() && now - lastTime >= 400) {
                                lastTime = now
                                val startedAt = android.os.SystemClock.elapsedRealtimeNanos()
                                val raw = frame.toBitmap()
                                val angle = frame.imageInfo.rotationDegrees
                                var cropped: Bitmap? = null
                                var upright: Bitmap? = null
                                try {
                                    val vw = previewView.width
                                    val vh = previewView.height
                                    if (vw <= 0 || vh <= 0) return@setAnalyzer
                                    val rotatedWidth = if (angle == 90 || angle == 270) raw.height else raw.width
                                    val rotatedHeight = if (angle == 90 || angle == 270) raw.width else raw.height
                                    val bounds = FrameGeometry.guide(rotatedWidth, rotatedHeight, vw, vh)
                                    val src = FrameGeometry.toRaw(bounds, raw.width, raw.height, angle)
                                    val cut = Bitmap.createBitmap(raw, src.left, src.top, src.right - src.left, src.bottom - src.top)
                                    cropped = cut
                                    val photo = if (angle == 0) cut else Bitmap.createBitmap(cut, 0, 0, cut.width, cut.height, Matrix().apply { postRotate(angle.toFloat()) }, true)
                                    upright = photo
                                    val rect = Rect(0, 0, photo.width, photo.height)
                                    if (captureMode && captureRequested.getAndSet(false)) {
                                        val crop = photo.copy(Bitmap.Config.ARGB_8888, false) ?: error("No se pudo copiar el recorte")
                                        paused.set(true)
                                        ContextCompat.getMainExecutor(context).execute { if (!disposed.get()) onCapture(crop) else crop.recycle() }
                                    }
                                    if (!captureMode && reloadReferences.getAndSet(false)) {
                                        templates = runCatching { CoinMatcher.loadCatalog(context) }.getOrDefault(emptyList()) +
                                            runCatching { CoinMatcher.loadLearned(context) }.getOrDefault(emptyList())
                                        val count = templates.map { it.first }.toSet().size
                                        ContextCompat.getMainExecutor(context).execute {
                                            if (!disposed.get()) { referenceCount = count; referencesLoaded = true }
                                        }
                                    }
                                    if (disposed.get()) return@setAnalyzer
                                    val coinBounds = if (!captureMode) CoinCircle.detect(photo) else null
                                    val candidates = if (coinBounds != null) CoinMatcher.rankLearned(photo, coinBounds, templates) else emptyList()
                                    val stable = if (!captureMode) evidence.observe(candidates) else false
                                    if (!captureMode) ContextCompat.getMainExecutor(context).execute {
                                        if (!disposed.get() && !paused.get()) { liveCandidates = candidates; liveStable = stable; circleVisible = coinBounds != null }
                                    }
                                    val manual = !captureMode && reviewRequested.getAndSet(false)
                                    if (manual && candidates.isNotEmpty() && paused.compareAndSet(false, true)) {
                                        val b = coinBounds ?: rect
                                        val selected = Bitmap.createBitmap(photo, b.left, b.top, b.width(), b.height())
                                        // createBitmap may return photo itself for a full-frame crop.
                                        val crop = if (selected === photo) photo.copy(Bitmap.Config.ARGB_8888, false) ?: error("No se pudo copiar el recorte") else selected
                                        ContextCompat.getMainExecutor(context).execute {
                                            if (!disposed.get()) { chosenId = null; match = LiveMatch(candidates, crop); message = null } else crop.recycle()
                                        }
                                    } else if (manual && candidates.isEmpty()) {
                                        ContextCompat.getMainExecutor(context).execute { if (!disposed.get()) message = "No hay candidatos disponibles. Comprueba las referencias o registra la moneda manualmente." }
                                    }
                                    failures = 0
                                    if (context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0) {
                                        val finishedAt = android.os.SystemClock.elapsedRealtimeNanos()
                                        sampleCount++
                                        sampleNanos += finishedAt - startedAt
                                        if (sampleCount >= 30) {
                                            val fps = sampleCount * 1_000_000_000.0 / (finishedAt - sampleStart).coerceAtLeast(1)
                                            val memory = (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / (1024 * 1024)
                                            android.util.Log.d("CoinScanMetrics", "frames=$sampleCount avg_ms=${sampleNanos / sampleCount / 1_000_000} fps=%.2f java_heap_mb=$memory".format(java.util.Locale.US, fps))
                                            sampleCount = 0; sampleNanos = 0; sampleStart = finishedAt
                                        }
                                    }
                                } finally {
                                    if (upright != null && upright !== cropped && upright !== raw) upright.recycle()
                                    if (cropped != null && cropped !== raw) cropped.recycle()
                                    raw.recycle()
                                }
                            }
                        } catch (_: Exception) {
                            failures++
                            if (failures == 3) ContextCompat.getMainExecutor(context).execute {
                                if (!disposed.get()) error = "No se pudieron analizar los fotogramas. Vuelve a abrir la cámara o prueba con una foto."
                            }
                        }
                        finally { frame.close() }
                    }
                    camera = provider!!.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview!!, analysis!!)
                    boundCamera = camera
                    zoomObserver = Observer { state ->
                        zoomRatio = state.zoomRatio; minZoom = state.minZoomRatio; maxZoom = state.maxZoomRatio
                    }
                    camera!!.cameraInfo.zoomState.observe(owner, zoomObserver!!)
                } catch (_: Exception) { error = "No se pudo iniciar la cámara. Prueba el registro por fotografía." }
            }, ContextCompat.getMainExecutor(context))
            onDispose {
                disposed.set(true)
                analysis?.clearAnalyzer()
                zoomObserver?.let { camera?.cameraInfo?.zoomState?.removeObserver(it) }
                boundCamera = null
                provider?.let { p -> preview?.let { p.unbind(it) }; analysis?.let { p.unbind(it) } }
                executor.shutdown()
            }
        }
    }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onClose) { Text("‹ Volver") }
            Text(if (captureMode) "Fotografiar moneda" else "Cámara en vivo", style = MaterialTheme.typography.titleLarge)
        }
        Text(if (captureMode) "Encaja una moneda en el círculo y toca Enfocar si lo necesitas." else "Centra y enfoca la moneda. Revisa las opciones antes de agregarla.", style = MaterialTheme.typography.bodySmall)
        if (!captureMode && granted && match == null && referenceCount > 0) {
            Text(if (!circleVisible) "Busca un borde circular dentro de la guía" else if (liveStable) "Sugerencias visuales" else "Sugerencias visuales inestables", style = MaterialTheme.typography.titleSmall)
            liveCandidates.take(3).forEach { candidate ->
                val name = Catalog.coins.firstOrNull { it.id == candidate.coinId }?.name
                if (name != null) Text("$name · sugerencia sin calibrar", style = MaterialTheme.typography.labelSmall)
            }
            Text("Compara las imágenes: el reconocimiento aún no está calibrado.", style = MaterialTheme.typography.labelSmall)
        }
        if (!captureMode && granted && !referencesLoaded) Text("Cargando imágenes de referencia…", style = MaterialTheme.typography.bodySmall)
        if (!captureMode && granted && referencesLoaded && referenceCount == 0) Text("No se pudieron cargar imágenes de referencia. Prueba cerrar y abrir la cámara.", color = MaterialTheme.colorScheme.error)
        if (!granted) Button(onClick = { permission.launch(Manifest.permission.CAMERA) }) { Text("Permitir cámara") }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (granted) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                val current = match
                if (current == null) {
                    AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
                    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                        val side = minOf(size.width, size.height) * .70f
                        drawCircle(androidx.compose.ui.graphics.Color.White.copy(alpha = .95f), radius = side / 2f, center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.dp.toPx()))
                    }
                } else Image(current.image.asImageBitmap(), contentDescription = "Imagen capturada para revisión", modifier = Modifier.fillMaxSize())
            }
        }
        if (granted && match == null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                fun setZoom(requested: Float) {
                    val camera = boundCamera ?: return
                    val zoom = requested.coerceIn(minZoom, maxZoom)
                    val future = camera.cameraControl.setZoomRatio(zoom)
                    future.addListener({ try { future.get() } catch (_: Exception) { message = "No se pudo cambiar el zoom." } }, ContextCompat.getMainExecutor(context))
                }
                FilterChip(selected = zoomRatio < 1.5f, onClick = { setZoom(1f) }, enabled = boundCamera != null && minZoom <= 1f && maxZoom >= 1f, label = { Text("1×") })
                FilterChip(selected = zoomRatio >= 1.5f, onClick = { setZoom(2f) }, enabled = boundCamera != null && maxZoom >= 2f, label = { Text("2×") })
                OutlinedButton(onClick = {
                    try {
                        val point = previewView.meteringPointFactory.createPoint(previewView.width / 2f, previewView.height / 2f)
                        val action = FocusMeteringAction.Builder(point).setAutoCancelDuration(5, java.util.concurrent.TimeUnit.SECONDS).build()
                        boundCamera?.cameraControl?.startFocusAndMetering(action)
                        message = "Ajustando el enfoque…"
                    } catch (_: Exception) { message = "No se pudo solicitar el enfoque." }
                }, enabled = boundCamera != null) { Text("Enfocar") }
            }
            if (boundCamera != null && maxZoom < 2f) Text("El zoom 2× no está disponible en esta cámara.", style = MaterialTheme.typography.labelSmall)
        }
        if (captureMode && granted && error == null) Button(onClick = { captureRequested.set(true) }, modifier = Modifier.fillMaxWidth()) { Text("Tomar foto dentro del círculo") }
        if (!captureMode && granted && match == null && referenceCount > 0) {
            Text("Mantén la moneda centrada; revisa solo si las opciones coinciden.", style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = { reviewRequested.set(true); message = "Comparando la imagen actual…" }, enabled = liveCandidates.isNotEmpty(), modifier = Modifier.fillMaxWidth()) { Text("Revisar coincidencia") }
        }
        val current = match
        if (current != null) {
            Text("Elige una opción solo si coincide", style = MaterialTheme.typography.titleMedium)
            current.candidates.forEach { suggestion ->
                val candidate = Catalog.coins.firstOrNull { it.id == suggestion.coinId }
                if (candidate != null) {
                    FilterChip(selected = chosenId == candidate.id, onClick = { chosenId = candidate.id }, label = { Text(candidate.name) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { match = null; chosenId = null; current.image.recycle(); paused.set(false); message = null }, enabled = !saving) { Text("Reintentar") }
                Button(onClick = {
                    val coinId = chosenId ?: return@Button
                    saving = true
                    scope.launch {
                        try {
                            dao.add(coinId)
                            val learned = withContext(Dispatchers.IO) { runCatching { CoinReferences.save(context, coinId, current.image, Rect(0, 0, current.image.width, current.image.height)) }.getOrDefault(false) }
                            if (learned) reloadReferences.set(true)
                            match = null; chosenId = null; current.image.recycle(); paused.set(false)
                            message = if (learned) "Moneda agregada y nueva referencia guardada." else "Moneda agregada; no se pudo guardar otra referencia."
                        } catch (_: Exception) { message = "No se pudo agregar la moneda." }
                        finally { saving = false }
                    }
                }, enabled = !saving && chosenId != null) { Text(if (saving) "Guardando…" else "Aceptar y agregar") }
            }
        }
        message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    }
}
