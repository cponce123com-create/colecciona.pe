package pe.colecciona.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import pe.colecciona.app.ui.theme.Tone

/** Guarda las hojas como imágenes, para compartirlas o dejarlas en la galería. */
internal object AlbumExport {
    private const val SCALE = 1.5f
    private fun name(index: Int) = "colecciona-album-%02d.jpg".format(java.util.Locale.ROOT, index + 1)

    /** Escribe las imágenes en una carpeta temporal y devuelve direcciones que otras apps pueden leer. */
    fun files(context: Context, pages: List<AlbumPage>, progress: (Int) -> Unit = {}): List<File> {
        val folder = File(context.cacheDir, "compartir").apply { deleteRecursively(); check(mkdirs()) }
        val painter = AlbumPainter(context)
        return pages.mapIndexed { i, page ->
            val bitmap = painter.paint(page, SCALE)
            val file = File(folder, name(i))
            try { file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 91, it)) } } finally { bitmap.recycle() }
            progress(i + 1); file
        }
    }
    fun intent(context: Context, files: List<File>, text: String, heading: String = "Compartir mi álbum"): Intent {
        val uris = ArrayList(files.map { FileProvider.getUriForFile(context, "${context.packageName}.compartir", it) })
        val send = Intent(Intent.ACTION_SEND_MULTIPLE).setType("image/jpeg").putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris).putExtra(Intent.EXTRA_TEXT, text).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri("Álbum", uris.first()).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
        return Intent.createChooser(send, heading)
    }
    /** Desde Android 10 no hace falta pedir permiso para guardar en la galería. */
    val canSave = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
    fun save(context: Context, files: List<File>) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val resolver = context.contentResolver; val stamp = System.currentTimeMillis(); val made = ArrayList<Uri>()
        try {
            files.forEachIndexed { i, file ->
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, "colecciona-$stamp-%02d.jpg".format(java.util.Locale.ROOT, i + 1)); put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Colecciona.pe"); put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values) ?: error("galería"); made += uri
                (resolver.openOutputStream(uri) ?: error("galería")).use { out -> file.inputStream().use { it.copyTo(out) } }
                resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
            }
        } catch (error: Exception) { made.forEach { runCatching { resolver.delete(it, null, null) } }; throw error }
    }
}

/** Una hoja a la vez: cada una ocupa varios megas mientras se dibuja. */
internal val drawing = Mutex()

@Composable
internal fun ShareScreen(counts: Map<String, Int>, onBack: () -> Unit, onMessage: (String) -> Unit) {
    val context = LocalContext.current; val scope = rememberCoroutineScope(); val focus = LocalFocusManager.current
    var parts by remember { mutableStateOf(AlbumParts()) }
    val silver = AppSettings.silver; val name = AppSettings.albumName
    val facts by produceState<Map<String, CoinSpecs>>(emptyMap()) { value = withContext(Dispatchers.IO) { CoinFacts.all(context) } }
    val pages = remember(counts, silver, parts, name, facts) { AlbumPages.plan(counts, silver, parts, name, facts) }
    var working by remember { mutableStateOf<String?>(null) }
    val pager = rememberPagerState { pages.size }
    fun make(done: suspend (List<File>) -> Unit) {
        if (working != null) return
        focus.clearFocus(); working = "Preparando…"
        scope.launch {
            try { done(withContext(Dispatchers.IO) { drawing.withLock { AlbumExport.files(context, pages) { working = "Hoja $it de ${pages.size}" } } }) }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { onMessage("No se pudieron crear las imágenes. Revisa que haya espacio libre.") }
            catch (_: OutOfMemoryError) { onMessage("El teléfono se quedó sin memoria. Cierra otras apps e inténtalo otra vez.") }
            finally { working = null }
        }
    }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundIcon(Icons.AutoMirrored.Filled.ArrowBack, "Volver", onClick = onBack)
            Text("Compartir mi álbum", Modifier.weight(1f).padding(start = 4.dp), style = MaterialTheme.typography.headlineSmall)
            RoundIcon(Icons.Default.ContentCopy, "Copiar la lista en texto", glyph = 22.dp) {
                (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Mi colección", AlbumPages.text(counts, silver, facts)))
                onMessage("Lista copiada. Pégala en tu publicación.")
            }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val tall = maxHeight - 34.dp; val wide = minOf(tall * .8f, maxWidth - 72.dp); val side = (maxWidth - wide) / 2
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxSize()) {
                HorizontalPager(pager, contentPadding = PaddingValues(horizontal = side), pageSpacing = 14.dp, beyondViewportPageCount = 1) { index ->
                    val page = pages.getOrNull(index)
                    val picture by produceState<Bitmap?>(null, page) { value = null; if (page != null) value = withContext(Dispatchers.IO) { drawing.withLock { runCatching { AlbumPainter(context).paint(page, .6f) }.getOrNull() } } }
                    Box(Modifier.fillMaxWidth().aspectRatio(.8f).graphicsLayer {
                        val away = abs(pager.currentPage - index + pager.currentPageOffsetFraction).coerceAtMost(1f); val s = 1 - .07f * away; scaleX = s; scaleY = s
                    }.clip(RoundedCornerShape(18.dp)).background(Tone.Hollow)) {
                        picture?.let { Image(it.asImageBitmap(), if (index == 0) "Carátula del álbum" else "Hoja ${index + 1} del álbum", Modifier.fillMaxSize()) }
                    }
                }
                Text("${pager.currentPage + 1} de ${pages.size}", Modifier.padding(top = 10.dp), style = MaterialTheme.typography.bodySmall, color = Tone.Soft)
            }
        }
        Column(Modifier.padding(horizontal = 20.dp).padding(top = 10.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            BasicTextField(name, AppSettings::chooseAlbumName, Modifier.fillMaxWidth().height(50.dp).semantics { contentDescription = "Nombre para la carátula" }, singleLine = true, textStyle = MaterialTheme.typography.bodyLarge.copy(color = Tone.Alpaca), cursorBrush = SolidColor(Tone.Corn), keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done)) { field ->
                Box(Modifier.background(Tone.Hollow, CircleShape).padding(horizontal = 18.dp), contentAlignment = Alignment.CenterStart) { if (name.isEmpty()) Text("Tu nombre en la carátula (opcional)", color = Tone.Soft, maxLines = 1); field() }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Choice("Catálogo", parts.catalog, idle = Tone.Hollow) { parts = parts.copy(catalog = !parts.catalog) }
                Choice("Me faltan", parts.missing, idle = Tone.Hollow) { parts = parts.copy(missing = !parts.missing) }
                Choice("Repetidas", parts.spare, idle = Tone.Hollow) { parts = parts.copy(spare = !parts.spare) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (AlbumExport.canSave) RoundIcon(Icons.Default.FileDownload, "Guardar en la galería", size = 58.dp, color = Tone.Hollow, enabled = working == null) {
                    make { files -> withContext(Dispatchers.IO) { AlbumExport.save(context, files) }; onMessage("${files.size} imágenes guardadas en tu galería.") }
                }
                MainButton(working ?: if (LocalDensity.current.fontScale > 1.15f) "Compartir" else "Compartir ${pages.size} ${if (pages.size == 1) "imagen" else "imágenes"}", Modifier.weight(1f), enabled = working == null, icon = if (working == null) Icons.Default.Share else null) {
                    make { files -> context.startActivity(AlbumExport.intent(context, files, AlbumPages.text(counts, silver, facts))) }
                }
            }
        }
    }
}
