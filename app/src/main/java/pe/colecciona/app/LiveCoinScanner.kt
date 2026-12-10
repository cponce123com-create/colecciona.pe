package pe.colecciona.app

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Rect
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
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

private data class LiveMatch(val candidates: List<CoinMatcher.Suggestion>, val image: Bitmap, val automatic: Boolean)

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
    val paused = remember { AtomicBoolean(false) }
    val captureRequested = remember { AtomicBoolean(false) }
    val reviewRequested = remember { AtomicBoolean(false) }
    val previewView = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }
    val refs = remember { CoinReferences.files(context).size }
    if (granted) {
        DisposableEffect(owner, previewView) {
            val executor = Executors.newSingleThreadExecutor()
            val future = ProcessCameraProvider.getInstance(context)
            var provider: ProcessCameraProvider? = null
            var preview: Preview? = null
            var analysis: ImageAnalysis? = null
            val disposed = AtomicBoolean(false)
            future.addListener({
                if (!disposed.get()) try {
                    provider = future.get()
                    preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                    analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                    var lastTime = 0L
                    var previous: String? = null
                    var stable = 0
                    var learnedTemplates: List<Pair<String, IntArray>>? = null
                    var failures = 0
                    analysis!!.setAnalyzer(executor) { frame ->
                        try {
                            val now = android.os.SystemClock.elapsedRealtime()
                            if (!disposed.get() && !paused.get() && now - lastTime >= 400) {
                                lastTime = now
                                val raw = frame.toBitmap()
                                val angle = frame.imageInfo.rotationDegrees
                                val upright = if (angle == 0) raw else Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, Matrix().apply { postRotate(angle.toFloat()) }, true)
                                try {
                                    val vw = previewView.width
                                    val vh = previewView.height
                                    if (vw <= 0 || vh <= 0) return@setAnalyzer
                                    val bounds = FrameGeometry.guide(upright.width, upright.height, vw, vh)
                                    val rect = Rect(bounds.left, bounds.top, bounds.right, bounds.bottom)
                                    if (captureMode && captureRequested.getAndSet(false)) {
                                        val crop = Bitmap.createBitmap(upright, rect.left, rect.top, rect.width(), rect.height())
                                        paused.set(true)
                                        ContextCompat.getMainExecutor(context).execute { if (!disposed.get()) onCapture(crop) else crop.recycle() }
                                    }
                                    if (!captureMode && learnedTemplates == null) {
                                        learnedTemplates = CoinMatcher.loadLearned(context)
                                        if (learnedTemplates.isNullOrEmpty() && refs > 0) ContextCompat.getMainExecutor(context).execute {
                                            if (!disposed.get()) error = "No se pudieron cargar las fotos de referencia. Vuelve a enseñar una moneda."
                                        }
                                    }
                                    val candidates = if (!captureMode) CoinMatcher.rankLearned(upright, rect, learnedTemplates.orEmpty()) else emptyList()
                                    val found = candidates.firstOrNull()?.takeIf { it.similarity >= .42 }
                                    if (found == null) { previous = null; stable = 0 }
                                    else if (found.coinId == previous) stable++ else { previous = found.coinId; stable = 1 }
                                    val manual = !captureMode && reviewRequested.getAndSet(false)
                                    if ((stable >= 2 || manual) && candidates.isNotEmpty() && paused.compareAndSet(false, true)) {
                                        val crop = Bitmap.createBitmap(upright, rect.left, rect.top, rect.width(), rect.height())
                                        val automatic = !manual && stable >= 2
                                        ContextCompat.getMainExecutor(context).execute {
                                            if (!disposed.get()) { chosenId = if (automatic) candidates.first().coinId else null; match = LiveMatch(candidates, crop, automatic) } else crop.recycle()
                                        }
                                        previous = null; stable = 0
                                    } else if (manual && candidates.isEmpty()) {
                                        ContextCompat.getMainExecutor(context).execute { if (!disposed.get()) message = "No hay detalle suficiente para comparar. Acerca y enfoca la moneda, o enseña otra foto." }
                                    }
                                    failures = 0
                                } finally { if (upright !== raw) upright.recycle(); raw.recycle() }
                            }
                        } catch (_: Exception) {
                            failures++
                            if (failures == 3) ContextCompat.getMainExecutor(context).execute {
                                if (!disposed.get()) error = "No se pudieron analizar los fotogramas. Vuelve a abrir la cámara o prueba con una foto."
                            }
                        }
                        finally { frame.close() }
                    }
                    provider!!.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview!!, analysis!!)
                } catch (_: Exception) { error = "No se pudo iniciar la cámara. Prueba el registro por fotografía." }
            }, ContextCompat.getMainExecutor(context))
            onDispose {
                disposed.set(true)
                analysis?.clearAnalyzer()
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
        Text(if (captureMode) "Encaja una sola moneda dentro del círculo, con el diseño hacia arriba. La zona del círculo se usará como referencia." else "Encaja la moneda en el círculo y mantén el teléfono quieto. Confirma la coincidencia antes de agregarla.")
        if (!captureMode && refs == 0) Text("Aún no hay fotos de referencia. Registra primero una moneda con una fotografía para enseñarle a la app.", color = MaterialTheme.colorScheme.error)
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
        if (captureMode && granted && error == null) Button(onClick = { captureRequested.set(true) }, modifier = Modifier.fillMaxWidth()) { Text("Tomar foto dentro del círculo") }
        if (!captureMode && granted && match == null && refs > 0) {
            Text("Buscando entre tus fotos de referencia…", style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = { reviewRequested.set(true); message = "Comparando la imagen actual…" }, modifier = Modifier.fillMaxWidth()) { Text("Ver posibles monedas") }
        }
        val current = match
        if (current != null) {
            Text(if (current.automatic) "Posible coincidencia: comprueba el diseño" else "Elige una opción solo si coincide", style = MaterialTheme.typography.titleMedium)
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
