package pe.colecciona.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import java.util.zip.ZipInputStream

/** Recurso interno de miniaturas; cargar únicamente en Dispatchers.IO. */
internal object ThumbnailPhotos {
    private val nombreValido = Regex("[a-z]+-[0-9]+\\.webp")
    private var bytes: Map<String, ByteArray>? = null
    private val images = object : LruCache<String, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    private fun entries(context: Context): Map<String, ByteArray> = synchronized(this) {
        bytes ?: buildMap {
            ZipInputStream(context.assets.open("coin_thumbnails.zip")).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (!entry.isDirectory && nombreValido.matches(entry.name)) put(entry.name.removeSuffix(".webp"), zip.readBytes())
                    zip.closeEntry()
                }
            }
        }.also { bytes = it }
    }
    fun load(context: Context, coinId: String): Bitmap? {
        synchronized(images) { images.get(coinId)?.let { return it } }
        val data = entries(context)[coinId] ?: return null
        val bitmap = BitmapFactory.decodeByteArray(data, 0, data.size) ?: return null
        synchronized(images) { images.put(coinId, bitmap) }
        return bitmap
    }
}
