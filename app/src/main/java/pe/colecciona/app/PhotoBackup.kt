package pe.colecciona.app

import android.content.Context
import java.io.OutputStream
import java.io.InputStream
import java.io.File
import java.util.UUID
import java.util.zip.ZipInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import android.util.AtomicFile
import org.json.JSONObject
import org.json.JSONArray
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Copia de cantidades y fotos en un ZIP. Todo se hace en el teléfono y solo se escribe donde el usuario elige. */
internal object PhotoBackup {
    private const val MAX_PHOTOS = 2000
    private const val MAX_TOTAL_BYTES = 300L * 1024 * 1024
    private const val MAX_PHOTO_BYTES = 5L * 1024 * 1024

    data class Prepared(val counts: List<CollectionCount>, val directory: File, val files: List<File>)
    private val photoName = Regex("[a-z]+-[0-9]+_[a-f0-9-]+\\.(jpg|png)")

    /** Abre la copia en la caché privada; revisa nombres, tamaños e imágenes antes de aceptarla. */
    fun prepare(context: Context, input: InputStream): Prepared {
        val directory = File(context.cacheDir, "restore-" + UUID.randomUUID()).apply { check(mkdirs()) }
        try {
            val files = mutableListOf<File>()
            val names = mutableSetOf<String>()
            var manifest: String? = null
            var bytes = 0L
            ZipInputStream(input).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    val name = entry.name
                    require(!entry.isDirectory && names.add(name)) { "Entrada ZIP inválida o duplicada" }
                    val isManifest = name == "collection.json"
                    val filename = name.removePrefix("photos/")
                    require(isManifest || (name == "photos/$filename" && photoName.matches(filename))) { "Ruta ZIP inválida" }
                    if (!isManifest) {
                        require(files.size < MAX_PHOTOS && BackupFormat.validId.matches(filename.substringBefore('_'))) { "Foto desconocida" }
                    }
                    val target = File(directory, if (isManifest) "collection.json" else filename)
                    var size = 0L
                    target.outputStream().use { output ->
                        val buffer = ByteArray(8192)
                        while (true) {
                            val read = zip.read(buffer)
                            if (read == -1) break
                            size += read; bytes += read
                            require(size <= (if (isManifest) 1_000_000L else MAX_PHOTO_BYTES) && bytes <= MAX_TOTAL_BYTES + 1_000_000L) { "Archivo demasiado grande" }
                            output.write(buffer, 0, read)
                        }
                    }
                    require(size > 0) { "Archivo vacío" }
                    if (isManifest) manifest = target.readText(Charsets.UTF_8) else {
                        val options = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        android.graphics.BitmapFactory.decodeFile(target.absolutePath, options)
                        require(options.outWidth in 1..8192 && options.outHeight in 1..8192 && options.outMimeType in listOf("image/jpeg", "image/png")) { "Imagen inválida" }
                        files.add(target)
                    }
                    zip.closeEntry()
                }
            }
            return Prepared(BackupFormat.decode(requireNotNull(manifest)), directory, files)
        } catch (error: Exception) { directory.deleteRecursively(); throw error }
    }

    private val restoreMutex = Mutex()
    private fun journal(context: Context) = AtomicFile(File(context.filesDir, "photo-restore-journal.json"))

    private fun writeJournal(context: Context, operation: String, names: List<String>) {
        val atomic = journal(context)
        val stream = atomic.startWrite()
        try {
            val data = JSONObject().put("operation", operation).put("files", JSONArray(names)).toString()
            stream.write(data.toByteArray(Charsets.UTF_8))
            stream.fd.sync()
            atomic.finishWrite(stream)
        } catch (error: Exception) { atomic.failWrite(stream); throw error }
    }

    /** Si la restauración se cortó a medias, borra solo lo que había agregado. Se puede repetir sin riesgo. */
    private suspend fun recoverLocked(context: Context, dao: CollectionDao) {
        val atomic = journal(context)
        if (!atomic.baseFile.exists()) return
        val data = JSONObject(atomic.openRead().bufferedReader().use { it.readText() })
        val id = data.getString("operation")
        val names = data.getJSONArray("files")
        val committed = dao.lastRestoreId() == id
        if (!committed) {
            val folder = File(context.filesDir, "coin-references")
            for (index in 0 until names.length()) {
                val name = names.getString(index)
                require(photoName.matches(name)) { "Registro de restauración inválido" }
                val file = File(folder, name)
                check(!file.exists() || file.delete()) { "No se pudo recuperar el respaldo" }
            }
        }
        atomic.delete()
        CoinReferences.invalidate()
    }

    suspend fun recover(context: Context, dao: CollectionDao) = withContext(Dispatchers.IO) {
        restoreMutex.withLock { recoverLocked(context, dao) }
    }

    /** Diseño y contenido de la foto, sin importar su nombre de archivo. */
    private fun fingerprint(file: File): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input -> val buffer = ByteArray(8192); while (true) { val n = input.read(buffer); if (n == -1) break; digest.update(buffer, 0, n) } }
        return file.name.substringBefore('_') + ":" + digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
    }

    suspend fun restore(context: Context, dao: CollectionDao, prepared: Prepared) = withContext(Dispatchers.IO) {
        restoreMutex.withLock {
            recoverLocked(context, dao)
            val destination = File(context.filesDir, "coin-references").apply { check(exists() || mkdirs()) }
            val operation = UUID.randomUUID().toString()
            // Restaurar la misma copia dos veces no debe duplicar fotos.
            val known = destination.listFiles().orEmpty().filter { it.isFile && photoName.matches(it.name) }.mapTo(HashSet(), ::fingerprint)
            val fresh = prepared.files.filter { known.add(fingerprint(it)) }
            val targets = fresh.map { source -> "${source.name.substringBefore('_')}_${UUID.randomUUID()}.${source.extension}" }
            writeJournal(context, operation, targets)
            try {
                fresh.zip(targets).forEach { (source, name) ->
                    source.inputStream().use { input ->
                        File(destination, name).outputStream().use { output -> input.copyTo(output); output.fd.sync() }
                    }
                }
                dao.restoreWithCommit(prepared.counts, operation)
                recoverLocked(context, dao)
            } catch (error: Exception) {
                withContext(NonCancellable) { recoverLocked(context, dao) }
                throw error
            } finally { prepared.directory.deleteRecursively() }
        }
    }

    /** Fotos guardadas y las que no entraron por el límite de tamaño. */
    data class Exported(val photos: Int, val left: Int)

    /** Las cantidades siempre se guardan. Si hay demasiadas fotos, van primero las mejores de cada diseño. */
    fun export(context: Context, counts: List<CollectionCount>, out: OutputStream, limit: Long = MAX_TOTAL_BYTES): Exported {
        val all = CoinReferences.files(context)
        val ranked = all.groupBy(CoinReferences::coinId).keys.sorted().flatMap { id -> CoinReferences.ordered(context, id).withIndex() }.sortedBy { it.index }.map { it.value }
        var total = 0L
        val files = ranked.filter { it.length() in 1..MAX_PHOTO_BYTES }.take(MAX_PHOTOS).filter { file -> (total + file.length() <= limit).also { fits -> if (fits) total += file.length() } }.sortedBy { it.name }
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("collection.json"))
            zip.write(BackupFormat.encode(counts).toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            for (file in files) {
                zip.putNextEntry(ZipEntry("photos/${file.name}"))
                file.inputStream().use { input -> input.copyTo(zip) }
                zip.closeEntry()
            }
        }
        return Exported(files.size, all.size - files.size)
    }
}
