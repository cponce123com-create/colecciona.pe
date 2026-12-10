package pe.colecciona.app

import android.content.Context
import java.io.OutputStream
import java.io.InputStream
import java.io.File
import java.util.UUID
import java.util.zip.ZipInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Local export only. Never stores files outside the selected document. */
internal object PhotoBackup {
    private const val MAX_PHOTOS = 1000
    private const val MAX_TOTAL_BYTES = 100L * 1024 * 1024
    private const val MAX_PHOTO_BYTES = 5L * 1024 * 1024

    data class Prepared(val counts: List<CollectionCount>, val directory: File, val files: List<File>)
    private val photoName = Regex("[a-z]+-[0-9]+_[a-f0-9-]+\\.(jpg|png)")

    /** Extracts into private cache, with strict paths and decompressed-size limits. */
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
                        require(files.size < MAX_PHOTOS && Catalog.coins.any { it.id == filename.substringBefore('_') }) { "Foto desconocida" }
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

    /** Adds photos without overwriting originals; rolls back added files when a normal failure occurs. */
    suspend fun restore(context: Context, dao: CollectionDao, prepared: Prepared) = withContext(Dispatchers.IO) {
        val destination = File(context.filesDir, "coin-references").apply { mkdirs() }
        val added = mutableListOf<File>()
        try {
            prepared.files.forEach { source ->
                val id = source.name.substringBefore('_')
                val ext = source.extension
                val target = File(destination, "${id}_${UUID.randomUUID()}.$ext")
                added.add(target)
                source.copyTo(target, overwrite = false)
            }
            dao.restore(prepared.counts)
            CoinReferences.invalidate()
        } catch (error: Exception) {
            added.forEach { it.delete() }
            CoinReferences.invalidate()
            throw error
        } finally { prepared.directory.deleteRecursively() }
    }

    fun export(context: Context, counts: List<CollectionCount>, out: OutputStream): Int {
        val files = CoinReferences.files(context).sortedBy { it.name }
        require(files.size <= MAX_PHOTOS) { "Demasiadas fotos" }
        require(files.all { it.length() in 1..MAX_PHOTO_BYTES }) { "Una foto supera el tamaño permitido" }
        require(files.sumOf { it.length() } <= MAX_TOTAL_BYTES) { "Las fotos superan el tamaño permitido" }
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("collection.json"))
            zip.write(BackupFormat.encode(counts).toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            for (file in files) {
                // CoinReferences.files only returns private files with validated names.
                zip.putNextEntry(ZipEntry("photos/${file.name}"))
                file.inputStream().use { input -> input.copyTo(zip) }
                zip.closeEntry()
            }
        }
        return files.size
    }
}
