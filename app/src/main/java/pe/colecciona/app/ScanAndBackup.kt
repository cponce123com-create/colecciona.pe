package pe.colecciona.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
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

@Composable
fun ScanScreen(dao: CollectionDao) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var selected by remember { mutableStateOf<Coin?>(null) }
    var query by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf(listOf<String>()) }
    var saved by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { photo ->
        if (photo != null) { bitmap = photo; pending = emptyList(); selected = null; saved = false }
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            try {
                val image = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        val options = BitmapFactory.Options().apply { inSampleSize = 4 }
                        BitmapFactory.decodeStream(input, null, options)
                    }
                }
                if (image == null) error = "No se pudo abrir la imagen." else { bitmap = image; pending = emptyList(); selected = null; saved = false }
            } catch (_: Exception) { error = "No se pudo abrir la imagen." }
        }
    }
    LazyColumn(contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("Fotografía y registro", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
        item { Text("Toma una foto o elige una imagen. Por ahora identifica cada moneda manualmente; el reconocimiento automático aún está en desarrollo.") }
        item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Button(onClick = { camera.launch(null) }) { Icon(Icons.Default.CameraAlt, null); Spacer(Modifier.width(6.dp)); Text("Tomar foto") }; OutlinedButton(onClick = { gallery.launch("image/*") }) { Text("Elegir imagen") } } }
        error?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
        bitmap?.let { image ->
            item { Image(image.asImageBitmap(), contentDescription = "Fotografía seleccionada", modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp)) }
            item { Text("Selecciona un diseño por cada moneda visible", fontWeight = FontWeight.SemiBold) }
            item { OutlinedTextField(value = query, onValueChange = { query = it }, label = { Text("Buscar diseño") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
            val choices = Catalog.coins.filter { it.name.contains(query, true) || it.region.contains(query, true) }.take(8)
            items(choices, key = { it.id }) { coin ->
                OutlinedButton(onClick = { selected = coin; pending = pending + coin.id; saved = false }, modifier = Modifier.fillMaxWidth()) { Text("+ ${coin.name} · ${coin.region}") }
            }
            item { Text("Por agregar: ${pending.size}", fontWeight = FontWeight.Bold) }
            items(pending.groupingBy { it }.eachCount().entries.toList(), key = { it.key }) { entry ->
                val coin = Catalog.coins.first { it.id == entry.key }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("${coin.name} × ${entry.value}", Modifier.weight(1f))
                    TextButton(onClick = { val index = pending.indexOf(entry.key); if (index >= 0) pending = pending.toMutableList().also { it.removeAt(index) } }) { Text("Quitar uno") }
                }
            }
            item { Button(onClick = { val copy = pending; scope.launch { dao.addBatch(copy); pending = emptyList(); saved = true } }, enabled = pending.isNotEmpty(), modifier = Modifier.fillMaxWidth()) { Text("Confirmar y agregar") } }
            if (saved) item { Text("Monedas agregadas a tu colección.", color = MaterialTheme.colorScheme.primary) }
        }
    }
}

object BackupFormat {
    fun encode(counts: List<CollectionCount>): String {
        val values = JSONObject()
        counts.filter { it.quantity > 0 }.forEach { values.put(it.coinId, it.quantity) }
        return JSONObject().put("format", "colecciona-collection").put("version", 1).put("counts", values).toString(2)
    }
    fun decode(text: String): List<CollectionCount> {
        require(text.length <= 1_000_000) { "Archivo demasiado grande" }
        val obj = JSONObject(text)
        require(obj.getString("format") == "colecciona-collection" && obj.getInt("version") == 1) { "Formato incompatible" }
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
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            try {
                val text = withContext(Dispatchers.IO) { (context.contentResolver.openInputStream(uri) ?: error("archivo")).bufferedReader().use { reader -> val buf = CharArray(1_000_001); val out = StringBuilder(); while (out.length <= 1_000_000) { val n = reader.read(buf, 0, minOf(buf.size, 1_000_001 - out.length)); if (n < 0) break; out.append(buf, 0, n) }; out.toString() } }
                pendingRestore = BackupFormat.decode(text)
            } catch (_: Exception) { message = "La copia no es válida o contiene datos incompatibles. No se cambió tu colección." }
        }
    }
    Text("Copia de seguridad", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    Text("Guarda o recupera un archivo de colección. Puedes elegir almacenamiento del teléfono o un proveedor de nube disponible. La sincronización automática todavía no está activa.")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { save.launch("colecciona-respaldo.json") }) { Text("Guardar copia") }
        OutlinedButton(onClick = { restore.launch(arrayOf("application/json", "text/*")) }) { Text("Restaurar") }
    }
    message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    pendingRestore?.let { copy ->
        AlertDialog(onDismissRequest = { pendingRestore = null }, title = { Text("¿Restaurar colección?") }, text = { Text("La copia contiene ${copy.sumOf { it.quantity }} monedas en ${copy.count { it.quantity > 0 }} diseños. Reemplazará toda la colección guardada en este dispositivo.") }, confirmButton = { TextButton(onClick = { scope.launch { try { dao.restore(copy); message = "Colección restaurada." } catch (_: Exception) { message = "No se pudo restaurar la colección." }; pendingRestore = null } }) { Text("Restaurar") } }, dismissButton = { TextButton(onClick = { pendingRestore = null }) { Text("Cancelar") } })
    }
}
