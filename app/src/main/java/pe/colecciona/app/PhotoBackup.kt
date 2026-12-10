package pe.colecciona.app

import android.content.Context
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Local export only. Never stores files outside the selected document. */
internal object PhotoBackup {
    private const val MAX_PHOTOS = 1000
    private const val MAX_TOTAL_BYTES = 100L * 1024 * 1024
    private const val MAX_PHOTO_BYTES = 5L * 1024 * 1024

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
