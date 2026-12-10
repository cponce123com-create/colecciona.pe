package pe.colecciona.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import android.graphics.Rect
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

private fun readPhoto(context: android.content.Context, uri: Uri): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Imagen inválida" }
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 2048) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    val decoded = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return null
    val orientation = runCatching { context.contentResolver.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) } }.getOrNull()
    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.postRotate(90f); matrix.postScale(-1f, 1f) }
        ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.postRotate(270f); matrix.postScale(-1f, 1f) }
    }
    return if (matrix.isIdentity) decoded else Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also { if (it !== decoded) decoded.recycle() }
}

internal class ScanState : ViewModel() {
    var live by mutableStateOf(false)
    var captureMode by mutableStateOf(false)
    var guidedPhoto by mutableStateOf(false)
    var bitmap by mutableStateOf<Bitmap?>(null)
    var query by mutableStateOf("")
    var pending by mutableStateOf(listOf<String>())
    var assigned by mutableStateOf<Map<Int, String>>(emptyMap())
    var selectedObject by mutableStateOf<Int?>(null)
    var suggestions by mutableStateOf<Map<Int, CoinMatcher.Suggestion>>(emptyMap())
    var saved by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var referenceMessage by mutableStateOf<String?>(null)
    var singleCoinPhoto by mutableStateOf(false)
    var rectangles by mutableStateOf<List<Rect>>(emptyList())
}

@Composable
fun ScanScreen(dao: CollectionDao) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val state: ScanState = viewModel()
    var live by state::live
    var captureMode by state::captureMode
    var guidedPhoto by state::guidedPhoto
    var bitmap by state::bitmap
    var query by state::query
    var pending by state::pending
    var assigned by state::assigned
    var selectedObject by state::selectedObject
    var suggestions by state::suggestions
    var saved by state::saved
    var error by state::error
    var referenceMessage by state::referenceMessage
    var singleCoinPhoto by state::singleCoinPhoto
    var rectangles by state::rectangles
    var matching by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var detecting by remember { mutableStateOf(false) }
    if (live) {
        LiveCoinScanner(dao, captureMode, onClose = { live = false }, onCapture = { photo ->
            bitmap = photo; guidedPhoto = true; pending = emptyList(); assigned = emptyMap(); selectedObject = null
            query = ""; saved = false; error = null; referenceMessage = null; singleCoinPhoto = true; live = false
        })
        return
    }
    val detector = remember { ObjectDetection.getClient(ObjectDetectorOptions.Builder().setDetectorMode(ObjectDetectorOptions.SINGLE_IMAGE_MODE).enableMultipleObjects().build()) }
    val detectorActive = remember(detector) { java.util.concurrent.atomic.AtomicBoolean(true) }
    DisposableEffect(detector) { onDispose { detectorActive.set(false); detector.close() } }
    LaunchedEffect(bitmap) {
        rectangles = emptyList()
        val photo = bitmap
        if (photo != null) {
            detecting = true
            detector.process(InputImage.fromBitmap(photo, 0))
                .addOnSuccessListener { objects -> if (detectorActive.get() && bitmap === photo) {
                    val boxes = objects.map { it.boundingBox }.map { DetectionGeometry.Box(it.left, it.top, it.right, it.bottom) }
                    rectangles = DetectionGeometry.filter(boxes, photo.width, photo.height).map { Rect(it.left, it.top, it.right, it.bottom) }
                    detecting = false
                } }
                .addOnFailureListener { if (detectorActive.get() && bitmap === photo) { error = "No se pudo analizar la foto. Puedes registrar las monedas manualmente."; detecting = false } }
        } else detecting = false
    }
    LaunchedEffect(bitmap, rectangles) {
        suggestions = emptyMap()
        val photo = bitmap
        if (photo != null && rectangles.isNotEmpty()) {
            matching = true
            try { suggestions = withContext(Dispatchers.Default) { CoinMatcher.suggest(context, photo, rectangles.toList()) } }
            catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (_: Exception) { suggestions = emptyMap() }
            finally { matching = false }
        } else matching = false
    }
    fun loadImage(uri: Uri) {
        scope.launch {
            try {
                val image = withContext(Dispatchers.IO) { readPhoto(context, uri) }
                if (image == null) error = "No se pudo abrir la imagen." else {
                    bitmap = image; guidedPhoto = false; pending = emptyList(); assigned = emptyMap(); selectedObject = null; query = ""; saved = false; error = null; referenceMessage = null; singleCoinPhoto = false
                }
            } catch (_: Exception) { error = "No se pudo abrir la imagen." }
        }
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) loadImage(uri)
    }
    val choices = remember(query) {
        val term = SearchIndex.normalizar(query.trim())
        Catalog.coins.filter { SearchIndex.coincide(it, term) }
    }
    LazyColumn(contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Button(onClick = { captureMode = false; live = true }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.CameraAlt, null); Spacer(Modifier.width(8.dp)); Text("Reconocer con cámara en vivo") } }
        item { Text("Fotografía y registro", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
        item { Text("Toma una foto con las monedas separadas. Detectamos objetos en la imagen; verifica cada resultado y selecciona el diseño manualmente.") }
        item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { captureMode = true; live = true }) { Icon(Icons.Default.CameraAlt, null); Spacer(Modifier.width(6.dp)); Text("Tomar foto") }
            OutlinedButton(onClick = { gallery.launch("image/*") }) { Text("Elegir imagen") }
        } }
        error?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
        referenceMessage?.let { item { Text(it, color = MaterialTheme.colorScheme.primary) } }
        bitmap?.let { image ->
            item {
                Box(Modifier.fillMaxWidth().height(240.dp), contentAlignment = Alignment.Center) {
                    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                        val scale = minOf(size.width / image.width, size.height / image.height)
                        val x = (size.width - image.width * scale) / 2f
                        val y = (size.height - image.height * scale) / 2f
                        drawImage(image.asImageBitmap(), dstOffset = androidx.compose.ui.unit.IntOffset(x.toInt(), y.toInt()), dstSize = androidx.compose.ui.unit.IntSize((image.width * scale).toInt(), (image.height * scale).toInt()))
                        rectangles.forEachIndexed { index, rect ->
                            val mapped = DetectionGeometry.fit(DetectionGeometry.Box(rect.left, rect.top, rect.right, rect.bottom), image.width, image.height, size.width, size.height)
                            val left = mapped.left
                            val top = mapped.top
                            drawRect(Color(0xFFFFD66F), topLeft = Offset(left, top), size = Size(mapped.width, mapped.height), style = Stroke(width = 3.dp.toPx()))
                            val paint = android.graphics.Paint().apply { color = android.graphics.Color.BLACK; textSize = 18.dp.toPx(); isFakeBoldText = true; isAntiAlias = true }
                            drawCircle(Color(0xFFFFD66F), radius = 13.dp.toPx(), center = Offset(left + 13.dp.toPx(), top + 13.dp.toPx()))
                            drawContext.canvas.nativeCanvas.drawText("${index + 1}", left + 8.dp.toPx(), top + 19.dp.toPx(), paint)
                        }
                    }
                }
                Text(if (detecting) "Analizando imagen…" else "Objetos detectados: ${rectangles.size} (máximo 5). Comprueba cuáles son monedas; el diseño aún se elige manualmente.", style = MaterialTheme.typography.bodySmall)
            }
            if (rectangles.isNotEmpty()) {
                item { Text("Selecciona un objeto y asígnale una moneda", fontWeight = FontWeight.SemiBold) }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(rectangles.size) { index ->
                            val name = assigned[index]?.let { id -> Catalog.coins.firstOrNull { it.id == id }?.name }
                            FilterChip(selected = selectedObject == index, onClick = { selectedObject = if (selectedObject == index) null else index }, label = { Text(if (name == null) "Objeto ${index + 1}" else "${index + 1}: $name") })
                        }
                    }
                }
                item { Text(if (matching) "Buscando coincidencias visuales…" else "Sugerencias experimentales basadas en imágenes disponibles; pueden fallar. Verifica cada diseño antes de agregarlo.", style = MaterialTheme.typography.bodySmall) }
                items(suggestions.toSortedMap().entries.toList(), key = { "suggestion-${it.key}" }) { entry ->
                    val coin = Catalog.coins.firstOrNull { it.id == entry.value.coinId }
                    if (coin != null && assigned[entry.key] == null) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Objeto ${entry.key + 1}: ¿${coin.name}?", Modifier.weight(1f))
                            TextButton(onClick = { assigned = assigned + (entry.key to coin.id); selectedObject = null; saved = false }) { Text("Elegir") }
                        }
                    }
                }
                item { Text("Los objetos detectados pueden no ser monedas. Puedes asignar manualmente monedas omitidas.", style = MaterialTheme.typography.bodySmall) }
            }
            val combined = pending + assigned.toSortedMap().values
            item { Text("Por agregar: ${combined.size}", fontWeight = FontWeight.Bold) }
            items(assigned.toSortedMap().entries.toList(), key = { "assigned-${it.key}" }) { entry ->
                val coin = Catalog.coins.first { it.id == entry.value }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Objeto ${entry.key + 1}: ${coin.name}", Modifier.weight(1f))
                    TextButton(onClick = { assigned = assigned - entry.key }) { Text("Quitar") }
                }
            }
            items(pending.groupingBy { it }.eachCount().entries.toList(), key = { "manual-${it.key}" }) { entry ->
                val coin = Catalog.coins.first { it.id == entry.key }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("${coin.name} × ${entry.value}", Modifier.weight(1f))
                    TextButton(onClick = { val index = pending.indexOf(entry.key); if (index >= 0) pending = pending.toMutableList().also { it.removeAt(index) } }) { Text("Quitar uno") }
                }
            }
            item { Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = singleCoinPhoto, onCheckedChange = { singleCoinPhoto = it }); Text("La foto contiene una sola moneda centrada") } }
            item { OutlinedButton(onClick = {
                val confirmed = assigned.toMap()
                val manualSingle = pending.singleOrNull()?.takeIf { confirmed.isEmpty() && singleCoinPhoto }
                saving = true
                scope.launch {
                    try {
                        val n = withContext(Dispatchers.IO) {
                            var number = 0
                            confirmed.forEach { (index, id) ->
                                val bounds = if (guidedPhoto && confirmed.size == 1) Rect(0, 0, image.width, image.height) else rectangles.getOrNull(index)
                                if (bounds != null && runCatching { CoinReferences.save(context, id, image, bounds) }.getOrDefault(false)) number++
                            }
                            if (manualSingle != null && runCatching { CoinReferences.save(context, manualSingle, image, Rect(0, 0, image.width, image.height)) }.getOrDefault(false)) number++
                            number
                        }
                        if (n > 0) { referenceMessage = "$n foto(s) guardadas como referencia. No se modificó tu colección."; pending = emptyList(); assigned = emptyMap(); selectedObject = null; error = null }
                        else error = "No se pudo guardar la foto como referencia."
                    } finally { saving = false }
                }
            }, enabled = !saving && (assigned.isNotEmpty() || (singleCoinPhoto && pending.size == 1)), modifier = Modifier.fillMaxWidth()) { Text("Enseñar sin sumar moneda") } }
            item { Button(onClick = {
                val copy = combined
                saving = true
                scope.launch {
                    try {
                        dao.addBatch(copy)
                        val confirmed = assigned.toMap()
                        val manualSingle = pending.singleOrNull()?.takeIf { confirmed.isEmpty() && singleCoinPhoto }
                        val photo = image
                        val savedReferences = withContext(Dispatchers.IO) {
                            var number = 0
                            confirmed.forEach { (index, id) ->
                                val bounds = if (guidedPhoto && confirmed.size == 1) Rect(0, 0, photo.width, photo.height) else rectangles.getOrNull(index)
                                if (bounds != null && runCatching { CoinReferences.save(context, id, photo, bounds) }.getOrDefault(false)) number++
                            }
                            if (manualSingle != null && runCatching { CoinReferences.save(context, manualSingle, photo, Rect(0, 0, photo.width, photo.height)) }.getOrDefault(false)) number++
                            number
                        }
                        pending = emptyList(); assigned = emptyMap(); selectedObject = null; saved = true
                        error = null
                        referenceMessage = if (savedReferences > 0) "$savedReferences foto(s) guardadas como referencia en este dispositivo." else "Monedas guardadas. Para aprender, asigna cada objeto detectado o marca que la foto contiene una sola moneda."
                    }
                    catch (_: Exception) { error = "No se pudo guardar el lote; tus selecciones se conservan." }
                    finally { saving = false }
                }
            }, enabled = combined.isNotEmpty() && !saving, modifier = Modifier.fillMaxWidth()) { Text(if (saving) "Guardando…" else "Confirmar y agregar") } }
            item { Text("Para guardar una foto como referencia, asigna cada objeto detectado. Si no se detectó, marca la opción solo cuando la foto tenga una moneda.", style = MaterialTheme.typography.bodySmall) }
            item { Text(if (selectedObject == null) "Agregar moneda manualmente" else "Elegir diseño para objeto ${selectedObject!! + 1}", fontWeight = FontWeight.SemiBold) }
            item { OutlinedTextField(value = query, onValueChange = { query = it }, label = { Text("Buscar moneda, región o serie") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
            item { Text("${choices.size} diseños disponibles", style = MaterialTheme.typography.labelSmall) }
            items(choices, key = { "choice-${it.id}" }) { coin ->
                OutlinedButton(onClick = {
                    val index = selectedObject
                    if (index == null) pending = pending + coin.id else { assigned = assigned + (index to coin.id); selectedObject = null }
                    saved = false
                }, modifier = Modifier.fillMaxWidth()) { Text("+ ${coin.name} · ${coin.region}") }
            }
            if (saved) item { Text("Monedas agregadas a tu colección.", color = MaterialTheme.colorScheme.primary) }
        }
    }
}

object BackupFormat {
    fun encode(counts: List<CollectionCount>): String {
        val values = JSONObject()
        require(counts.map { it.coinId }.toSet().size == counts.size) { "IDs duplicados" }
        val known = Catalog.coins.map { it.id }.toSet()
        require(counts.all { it.coinId in known && it.quantity in 0..1_000_000 }) { "Datos de colección inválidos" }
        counts.filter { it.quantity > 0 }.forEach { values.put(it.coinId, it.quantity) }
        return JSONObject().put("format", "colecciona-collection").put("version", 2).put("counts", values).toString(2)
    }
    fun decode(text: String): List<CollectionCount> {
        require(text.length <= 1_000_000) { "Archivo demasiado grande" }
        val obj = JSONObject(text)
        require(obj.getString("format") == "colecciona-collection" && obj.getInt("version") in 1..2) { "Formato incompatible" }
        require(!obj.has("photos")) { "Las copias con fotos aún no son compatibles" }
        val values = obj.getJSONObject("counts")
        val known = Catalog.coins.map { it.id }.toSet()
        val ids = values.keys().asSequence().toList()
        require(ids.size <= known.size && ids.all { it in known }) { "El archivo contiene monedas desconocidas" }
        return ids.map { id ->
            val value = values.get(id)
            require(value is Int && value in 0..1_000_000) { "Cantidad inválida" }
            CollectionCount(id, value)
        }
    }
}

@Composable
fun BackupControls(dao: CollectionDao, records: List<CollectionCount>) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingRestore by remember { mutableStateOf<List<CollectionCount>?>(null) }
    var pendingZip by remember { mutableStateOf<PhotoBackup.Prepared?>(null) }
    var restoringZip by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { pendingZip?.directory?.deleteRecursively() } }
    var message by remember { mutableStateOf<String?>(null) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            try {
                val data = BackupFormat.encode(records)
                withContext(Dispatchers.IO) { (context.contentResolver.openOutputStream(uri) ?: error("archivo")).bufferedWriter().use { it.write(data) } }
                message = "Copia guardada. Si elegiste una nube, confirma que se haya terminado de subir."
            } catch (_: Exception) { message = "No se pudo guardar la copia." }
        }
    }
    val savePhotos = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) scope.launch {
            try {
                val count = withContext(Dispatchers.IO) {
                    val stream = context.contentResolver.openOutputStream(uri) ?: error("archivo")
                    PhotoBackup.export(context, records, stream)
                }
                message = "Copia ZIP guardada con $count fotos."
            } catch (_: Exception) { message = "No se pudo guardar el ZIP. Comprueba el tamaño de las fotos y el espacio disponible." }
        }
    }
    val restorePhotos = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            try {
                val prepared = withContext(Dispatchers.IO) {
                    val input = context.contentResolver.openInputStream(uri) ?: error("archivo")
                    PhotoBackup.prepare(context, input)
                }
                pendingZip?.directory?.deleteRecursively()
                pendingZip = prepared
            } catch (_: Exception) { message = "El ZIP no es válido o contiene fotos incompatibles. No se cambió tu colección." }
        }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            try {
                val text = withContext(Dispatchers.IO) { (context.contentResolver.openInputStream(uri) ?: error("archivo")).bufferedReader().use { reader -> val buf = CharArray(1_000_001); val out = StringBuilder(); while (out.length <= 1_000_000) { val n = reader.read(buf, 0, minOf(buf.size, 1_000_001 - out.length)); if (n < 0) break; out.append(buf, 0, n) }; out.toString() } }
                pendingRestore = BackupFormat.decode(text)
            } catch (_: Exception) { message = "La copia no es válida o contiene datos incompatibles. No se cambió tu colección." }
        }
    }
    Text("Copia de seguridad", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    Text("Guarda o recupera un archivo de colección. Puedes elegir almacenamiento del teléfono o un proveedor de nube disponible. La copia incluye cantidades, no fotos. La sincronización automática todavía no está activa.")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { save.launch("colecciona-respaldo.json") }) { Text("Guardar copia") }
        OutlinedButton(onClick = { restore.launch(arrayOf("application/json", "text/*")) }) { Text("Restaurar") }
    }
    OutlinedButton(onClick = { savePhotos.launch("colecciona-con-fotos.zip") }) { Text("Exportar copia con fotos") }
    OutlinedButton(onClick = { restorePhotos.launch(arrayOf("application/zip", "application/octet-stream")) }) { Text("Restaurar copia con fotos") }
    Text("Al restaurar el ZIP, se reemplazan las cantidades y se añaden las fotos sin borrar las existentes.", style = MaterialTheme.typography.bodySmall)
    pendingZip?.let { copy ->
        AlertDialog(onDismissRequest = { if (!restoringZip) { copy.directory.deleteRecursively(); pendingZip = null } },
            title = { Text("¿Restaurar copia con fotos?") },
            text = { Text("Se reemplazarán las cantidades y se añadirán ${copy.files.size} fotos. Las fotos actuales se conservarán.") },
            confirmButton = { TextButton(enabled = !restoringZip, onClick = { restoringZip = true; scope.launch {
                try { PhotoBackup.restore(context, dao, copy); message = "Colección y fotos restauradas." }
                catch (_: Exception) { message = "No se pudo restaurar la copia." }
                finally { pendingZip = null; restoringZip = false }
            } }) { Text("Restaurar") } },
            dismissButton = { TextButton(enabled = !restoringZip, onClick = { copy.directory.deleteRecursively(); pendingZip = null }) { Text("Cancelar") } })
    }
    message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    pendingRestore?.let { copy ->
        AlertDialog(onDismissRequest = { pendingRestore = null }, title = { Text("¿Restaurar colección?") }, text = { Text("La copia contiene ${copy.sumOf { it.quantity }} monedas en ${copy.count { it.quantity > 0 }} diseños. Reemplazará toda la colección guardada en este dispositivo.") }, confirmButton = { TextButton(onClick = { scope.launch { try { dao.restore(copy); message = "Colección restaurada." } catch (_: Exception) { message = "No se pudo restaurar la colección." }; pendingRestore = null } }) { Text("Restaurar") } }, dismissButton = { TextButton(onClick = { pendingRestore = null }) { Text("Cancelar") } })
    }
}
