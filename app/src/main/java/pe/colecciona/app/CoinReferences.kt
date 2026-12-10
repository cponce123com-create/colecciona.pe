package pe.colecciona.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import java.io.File
import java.util.UUID

/** Confirmed user photographs stay private to the app and are never uploaded. */
internal object CoinReferences {
    private fun directory(context: Context) = File(context.filesDir, "coin-references").apply { mkdirs() }
    fun files(context: Context): List<File> = directory(context).listFiles()?.filter { it.isFile && it.name.matches(Regex("[a-z]+-[0-9]+_[a-f0-9-]+\\.(jpg|png)")) } ?: emptyList()
    fun coinId(file: File) = file.name.substringBefore('_')
    fun first(context: Context, coinId: String): File? = files(context).firstOrNull { this.coinId(it) == coinId }
    fun save(context: Context, coinId: String, bitmap: Bitmap, bounds: Rect): Boolean {
        if (Catalog.coins.none { it.id == coinId }) return false
        val rect = Rect(bounds)
        if (!rect.intersect(0, 0, bitmap.width, bitmap.height) || rect.width() < 32 || rect.height() < 32) return false
        val target = File(directory(context), "${coinId}_${UUID.randomUUID()}.png")
        val tmp = File(directory(context), "${UUID.randomUUID()}.tmp")
        val side = minOf(rect.width(), rect.height())
        val left = rect.left + (rect.width() - side) / 2
        val top = rect.top + (rect.height() - side) / 2
        val crop = Bitmap.createBitmap(bitmap, left, top, side, side)
        val scaled = if (maxOf(crop.width, crop.height) > 512) {
            val factor = 512f / maxOf(crop.width, crop.height)
            Bitmap.createScaledBitmap(crop, (crop.width * factor).toInt().coerceAtLeast(1), (crop.height * factor).toInt().coerceAtLeast(1), true)
        } else crop
        val circular = Bitmap.createBitmap(scaled.width, scaled.height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(circular)
        val path = android.graphics.Path().apply { addCircle(scaled.width / 2f, scaled.height / 2f, scaled.width / 2f, android.graphics.Path.Direction.CW) }
        canvas.clipPath(path)
        canvas.drawBitmap(scaled, 0f, 0f, android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG))
        return try {
            val ok = tmp.outputStream().use { circular.compress(Bitmap.CompressFormat.PNG, 100, it) }
            ok && tmp.renameTo(target)
        } finally {
            tmp.delete()
            circular.recycle()
            if (scaled !== crop) scaled.recycle()
            if (crop !== bitmap) crop.recycle()
        }
    }
}
