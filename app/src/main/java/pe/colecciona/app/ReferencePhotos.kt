package pe.colecciona.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache

/** Las imágenes se decodifican en segundo plano y se comparten entre composiciones. */
internal object ReferencePhotos {
    private val cache = object : LruCache<String, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    fun load(context: Context, coinId: String, maxPixels: Int): Bitmap? {
        val file = CoinReferences.first(context, coinId) ?: return null
        val key = "${file.absolutePath}:${file.lastModified()}:${file.length()}:$maxPixels"
        synchronized(cache) { cache.get(key)?.let { return it } }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxPixels) sample *= 2
        val bitmap = BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        synchronized(cache) { cache.put(key, bitmap) }
        return bitmap
    }
}
