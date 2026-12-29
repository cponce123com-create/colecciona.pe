package pe.colecciona.app

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pe.colecciona.app.ui.theme.Tone

/** Fila con interruptor; la perilla es una moneda que rueda. */
@Composable
internal fun SwitchRow(title: String, on: Boolean, note: String? = null, alert: Boolean = false, onChange: (Boolean) -> Unit) {
    val track by animateColorAsState(if (on) Tone.Corn else Tone.Hollow, label = "carril")
    val slide by animateDpAsState(if (on) 25.dp else 3.dp, spring(.7f, 380f), label = "perilla")
    Column {
        Row(Modifier.fillMaxWidth().heightIn(min = 66.dp).toggleable(on, role = Role.Switch, onValueChange = onChange).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 16.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                if (note != null) Text(note, Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodySmall, color = if (alert) Tone.Alert else Tone.Soft)
            }
            Box(Modifier.size(56.dp, 34.dp).background(track, CircleShape)) {
                CoinImage("rop-01", Modifier.offset(x = slide, y = 3.dp).size(28.dp).graphicsLayer { rotationZ = slide.value * 16.4f - 49f }, small = true, own = false, described = false)
            }
        }
        HorizontalDivider(color = Tone.Ridge)
    }
}

@Composable
private fun Tile(icon: ImageVector, text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier.height(104.dp).press(RoundedCornerShape(20.dp), onClick = onClick).background(Tone.Hollow), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(icon, null, tint = Tone.Corn, modifier = Modifier.size(28.dp))
        Text(text, Modifier.padding(top = 10.dp), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

@Composable
internal fun Heading(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        RoundIcon(Icons.AutoMirrored.Filled.ArrowBack, "Volver", onClick = onBack)
        Text(title, Modifier.padding(start = 4.dp), style = MaterialTheme.typography.headlineSmall)
    }
}

/** Lo que se va a recuperar, leído de una copia con fotos (ZIP) o de una copia automática (JSON). */
internal sealed interface Restore {
    val counts: List<CollectionCount>
    data class WithPhotos(val copy: PhotoBackup.Prepared) : Restore { override val counts get() = copy.counts }
    data class CountsOnly(override val counts: List<CollectionCount>) : Restore
    companion object {
        fun read(context: android.content.Context, uri: Uri): Restore {
            fun open() = context.contentResolver.openInputStream(uri) ?: error("archivo")
            val head = ByteArray(2); val size = open().use { it.read(head) }
            if (size == 2 && head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte()) return WithPhotos(PhotoBackup.prepare(context, open()))
            val text = open().bufferedReader().use { reader ->
                val buffer = CharArray(8192); val out = StringBuilder()
                while (out.length <= 1_000_000) { val n = reader.read(buffer); if (n < 0) break; out.append(buffer, 0, n) }
                out.toString()
            }
            return CountsOnly(BackupFormat.decode(text))
        }
    }
}

@Composable
internal fun SettingsScreen(dao: CollectionDao, records: List<CollectionCount>, onBack: () -> Unit, onShare: () -> Unit, onPhotos: () -> Unit, onAbout: () -> Unit, onMessage: (String) -> Unit) {
    val context = LocalContext.current; val scope = rememberCoroutineScope()
    var restore by remember { mutableStateOf<Restore?>(null) }
    var restoring by remember { mutableStateOf(false) }
    fun discard() { (restore as? Restore.WithPhotos)?.copy?.directory?.deleteRecursively(); restore = null }
    DisposableEffect(Unit) { onDispose { if (!restoring) (restore as? Restore.WithPhotos)?.copy?.directory?.deleteRecursively() } }
    fun attempt(problem: String, work: suspend () -> Unit) { scope.launch { try { work() } catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { onMessage(problem) } } }
    val save = rememberSaveCopy(records, onMessage)
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) attempt("Ese archivo no es una copia de Colecciona.pe. Tu colección no cambió.") { discard(); restore = withContext(Dispatchers.IO) { Restore.read(context, uri) } }
    }
    val sheet = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) attempt("No se pudo guardar la lista. Inténtalo otra vez.") {
            withContext(Dispatchers.IO) { (context.contentResolver.openOutputStream(uri) ?: error("archivo")).bufferedWriter(Charsets.UTF_8).use { it.write(collectionCsv(records)) } }
            onMessage("Lista guardada. Ábrela con Excel o Google Sheets.")
        }
    }
    val hidden = records.filter { Catalog.isSilver(it.coinId) }.sumOf { it.quantity }
    val revision by CoinReferences.revision.collectAsState()
    val photos by produceState(0, revision) { value = withContext(Dispatchers.IO) { CoinReferences.files(context).size } }

    Column(Modifier.page().statusBarsPadding()) {
        Heading("Ajustes", onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).navigationBarsPadding().padding(bottom = 32.dp)) {
            SwitchRow("Monedas de plata", AppSettings.silver, when {
                AppSettings.silver -> "Se ven en el álbum y el escáner también las busca."
                hidden > 0 -> "Tienes $hidden guardadas. Siguen ahí, solo están ocultas."
                else -> "No circulan: se compran. Enciéndelo si las coleccionas."
            }) { AppSettings.chooseSilver(it) }
            SwitchRow("Mostrar mis fotos", AppSettings.ownPhotos, "Si una foto salió borrosa se usa la del catálogo.") { AppSettings.chooseOwnPhotos(it) }
            SwitchRow("Película al abrir", AppSettings.film) { AppSettings.chooseFilm(it) }
            SwitchRow("Vibrar al contar", AppSettings.vibrate) { AppSettings.chooseVibrate(it) }
            AutoBackupRow(onMessage)
            SwitchRow("Avisar de monedas nuevas", AppSettings.updates, "Revisa el catálogo por internet una vez al día. No envía tus datos.") { AppSettings.chooseUpdates(it) }
            var asking by remember { mutableStateOf(false) }
            TextButton({ asking = true; scope.launch { val found = CatalogUpdates.refresh(context, force = true); asking = false; if (found !is CatalogUpdates.Result.Arrived) onMessage(newsText(found) ?: "Tu catálogo está al día.") } }, enabled = !asking) { Text(if (asking) "Buscando…" else "Buscar monedas nuevas ahora") }
            Text("Tu colección", Modifier.padding(top = 26.dp, bottom = 12.dp), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Tile(Icons.Outlined.FileDownload, "Guardar", Modifier.weight(1f)) { save() }
                Tile(Icons.Outlined.Restore, "Recuperar", Modifier.weight(1f)) { open.launch(arrayOf("application/zip", "application/json", "application/octet-stream", "text/*")) }
                Tile(Icons.Outlined.TableChart, "Lista", Modifier.weight(1f)) { sheet.launch("colecciona-mi-coleccion.csv") }
            }
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Tile(Icons.Default.Share, "Compartir álbum", Modifier.weight(1f), onShare)
                Tile(Icons.Outlined.PhotoLibrary, "Mis fotos ($photos)", Modifier.weight(1f), onPhotos)
            }
            Text("Tu colección vive en este teléfono. Si tienes activada la copia de Google de Android, tus cantidades también van ahí, sin las fotos. Antes de cambiar de teléfono o reinstalar, toca Guardar.", Modifier.padding(top = 18.dp), style = MaterialTheme.typography.bodySmall, color = Tone.Soft)
            TextButton(onAbout, Modifier.padding(top = 6.dp)) { Text("Acerca de la app y privacidad") }
        }
    }
    restore?.let { copy ->
        val extra = (copy as? Restore.WithPhotos)?.copy?.files?.size
        AlertDialog(onDismissRequest = { if (!restoring) discard() }, title = { Text("¿Recuperar esta copia?") },
            text = { Text("Trae ${copy.counts.sumOf { it.quantity }} monedas de ${copy.counts.count { it.quantity > 0 }} diseños" + (if (extra != null) " y $extra fotos" else "") + ". Reemplazará las cantidades que tienes ahora: ${records.sumOf { it.quantity }} monedas." + if (extra != null) " Tus fotos actuales se conservan." else "") },
            confirmButton = { TextButton({
                restoring = true
                attempt("No se pudo recuperar la copia. Tu colección no cambió.") {
                    try {
                        when (copy) { is Restore.WithPhotos -> PhotoBackup.restore(context, dao, copy.copy); is Restore.CountsOnly -> dao.restore(copy.counts) }
                        AppSettings.copied(copy.counts.sumOf { it.quantity }); onMessage("Copia recuperada.")
                    } finally { restoring = false; restore = null }
                }
            }, enabled = !restoring) { Text(if (restoring) "Recuperando…" else "Reemplazar") } },
            dismissButton = { TextButton({ discard() }, enabled = !restoring) { Text("Cancelar") } })
    }
}

/** Guarda la copia completa donde el usuario elija; la usan Ajustes y el recordatorio de Inicio. */
@Composable
internal fun rememberSaveCopy(records: List<CollectionCount>, onMessage: (String) -> Unit): () -> Unit {
    val context = LocalContext.current; val scope = rememberCoroutineScope(); val latest by rememberUpdatedState(records)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) scope.launch {
            try {
                val snapshot = latest; val total = snapshot.sumOf { it.quantity }
                val saved = withContext(Dispatchers.IO) { PhotoBackup.export(context, snapshot, context.contentResolver.openOutputStream(uri) ?: error("archivo")) }
                AppSettings.copied(total); onMessage("Copia guardada: $total monedas y ${saved.photos} fotos." + if (saved.left > 0) " Quedaron fuera ${saved.left} de las más antiguas." else "")
            } catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { onMessage("No se pudo guardar la copia. Revisa el espacio libre.") }
        }
    }
    return { launcher.launch("colecciona-con-fotos.zip") }
}

/** Qué decir después de buscar monedas nuevas; nulo si no hay nada que contar. */
internal fun newsText(result: CatalogUpdates.Result?): String? = when (result) {
    is CatalogUpdates.Result.Arrived -> if (result.names.isEmpty()) "Catálogo actualizado." else if (result.names.size == 1) "Moneda nueva en el catálogo: ${result.names.single()}." else "${result.names.size} monedas nuevas en el catálogo."
    CatalogUpdates.Result.NoConnection -> "No se pudo revisar. Comprueba tu conexión."
    else -> null
}

internal fun collectionCsv(records: List<CollectionCount>): String {
    val counts = records.associate { it.coinId to it.quantity }
    fun cell(value: String) = "\"" + value.replace("\"", "\"\"") + "\""
    return "\uFEFFSerie,Moneda,Región,Año,Cantidad\n" + Catalog.coins.filter { (counts[it.id] ?: 0) > 0 }.joinToString("") { coin ->
        listOf(Catalog.seriesOf(coin).title, coin.name, coin.region, if (coin.year > 0) "${coin.year}" else "", "${counts[coin.id]}").joinToString(",") { cell(it) } + "\n"
    }
}

/** Las fotos con que la app aprendió: tocar una permite usarla como principal o borrarla. */
@Composable
internal fun PhotosScreen(onBack: () -> Unit) {
    val context = LocalContext.current; val scope = rememberCoroutineScope()
    val revision by CoinReferences.revision.collectAsState()
    val files by produceState<List<File>?>(null, revision) { value = withContext(Dispatchers.IO) { CoinReferences.files(context).sortedBy { it.name } } }
    var chosen by remember { mutableStateOf<File?>(null) }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Heading("Mis fotos", onBack)
        if (files?.isEmpty() == true) Text("Aún no hay fotos. Se guardan cuando el escáner reconoce una moneda nueva o cuando le dices cuál es.", Modifier.padding(24.dp), color = Tone.Soft)
        LazyVerticalGrid(GridCells.Adaptive(100.dp), contentPadding = PaddingValues(18.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            items(files.orEmpty(), key = { it.name }) { file ->
                val name = Catalog.find(CoinReferences.coinId(file))?.name.orEmpty()
                val image by produceState<android.graphics.Bitmap?>(null, file.path) { value = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = 2 }) } }
                Column(Modifier.press(RoundedCornerShape(24.dp), label = "Opciones") { chosen = file }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Hollow(Modifier.fillMaxWidth().aspectRatio(1f)) { image?.let { Image(it.asImageBitmap(), null, Modifier.padding(5.dp).fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop) } }
                    Text(name, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
                }
            }
        }
    }
    chosen?.let { file ->
        AlertDialog(onDismissRequest = { chosen = null }, title = { Text(Catalog.find(CoinReferences.coinId(file))?.name.orEmpty()) }, text = { Text("Puedes usarla como foto principal de esta moneda o borrarla del teléfono.") },
            confirmButton = { TextButton({ chosen = null; scope.launch(Dispatchers.IO) { CoinReferences.setPrimary(context, file); CoinArt.prepare(context) } }) { Text("Usar como principal") } },
            dismissButton = { TextButton({ chosen = null; scope.launch(Dispatchers.IO) { CoinReferences.delete(context, file) } }) { Text("Borrar", color = Tone.Alert) } })
    }
}
