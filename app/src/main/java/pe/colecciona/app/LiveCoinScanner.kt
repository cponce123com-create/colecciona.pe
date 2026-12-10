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

private data class LiveMatch(val coinId: String, val image: Bitmap)

@Composable
internal fun LiveCoinScanner(dao: CollectionDao, onClose: () -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    var match by remember { mutableStateOf<LiveMatch?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val paused = remember { AtomicBoolean(false) }
    val previewView = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FIT_CENTER } }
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
                    analysis!!.setAnalyzer(executor) { frame ->
                        try {
                            val now = android.os.SystemClock.elapsedRealtime()
                            if (!disposed.get() && !paused.get() && now - lastTime >= 400) {
                                lastTime = now
                                val raw = frame.toBitmap()
                                val angle = frame.imageInfo.rotationDegrees
                                val upright = if (angle == 0) raw else Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, Matrix().apply { postRotate(angle.toFloat()) }, true)
                                try {
                                    val side = (minOf(upright.width, upright.height) * .70f).toInt().coerceAtLeast(1)
                                    val x = (upright.width - side) / 2; val y = (upright.height - side) / 2
                                    val rect = Rect(x, y, x + side, y + side)
                                    val found = CoinMatcher.suggest(context, upright, listOf(rect), learnedOnly = true)[0]
                                    if (found == null) { previous = null; stable = 0 }
                                    else {
                                        if (found.coinId == previous) stable++ else { previous = found.coinId; stable = 1 }
                                        if (stable >= 3 && paused.compareAndSet(false, true)) {
                                            val crop = Bitmap.createBitmap(upright, rect.left, rect.top, rect.width(), rect.height())
                                            ContextCompat.getMainExecutor(context).execute {
                                                if (!disposed.get()) match = LiveMatch(found.coinId, crop) else crop.recycle()
                                            }
                                            previous = null; stable = 0
                                        }
                                    }
                                } finally { if (upright !== raw) upright.recycle(); raw.recycle() }
                            }
                        } catch (_: Exception) { /* A single invalid frame must not stop the camera. */ }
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
            Text("Cámara en vivo", style = MaterialTheme.typography.titleLarge)
        }
        Text("Centra una moneda, con la cara del diseño hacia la cámara, y mantén el teléfono quieto. El reconocimiento usa tus fotos confirmadas y puede equivocarse.")
        if (refs == 0) Text("Aún no hay fotos de referencia. Registra primero una moneda con una fotografía para enseñarle a la app.", color = MaterialTheme.colorScheme.error)
        if (!granted) Button(onClick = { permission.launch(Manifest.permission.CAMERA) }) { Text("Permitir cámara") }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (granted) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                val current = match
                if (current == null) {
                    AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
                    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                        val side = minOf(size.width, size.height) * .70f
                        drawRect(androidx.compose.ui.graphics.Color.White.copy(alpha = .85f), topLeft = androidx.compose.ui.geometry.Offset((size.width - side) / 2f, (size.height - side) / 2f), size = androidx.compose.ui.geometry.Size(side, side), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()))
                    }
                } else Image(current.image.asImageBitmap(), contentDescription = "Imagen capturada para revisión", modifier = Modifier.fillMaxSize())
            }
        }
        val current = match
        if (current != null) {
            val coin = Catalog.coins.firstOrNull { it.id == current.coinId }
            if (coin != null) {
                Text("¿Es ${coin.name}?", style = MaterialTheme.typography.titleLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { match = null; current.image.recycle(); paused.set(false); message = null }, enabled = !saving) { Text("Reintentar") }
                    Button(onClick = {
                        saving = true
                        scope.launch {
                            try {
                                dao.add(coin.id)
                                val learned = withContext(Dispatchers.IO) { runCatching { CoinReferences.save(context, coin.id, current.image, Rect(0, 0, current.image.width, current.image.height)) }.getOrDefault(false) }
                                match = null; current.image.recycle(); paused.set(false)
                                message = if (learned) "Moneda agregada y nueva referencia guardada." else "Moneda agregada; no se pudo guardar otra referencia."
                            } catch (_: Exception) { message = "No se pudo agregar la moneda." }
                            finally { saving = false }
                        }
                    }, enabled = !saving) { Text(if (saving) "Guardando…" else "Aceptar y agregar") }
                }
            }
        }
        message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    }
}
