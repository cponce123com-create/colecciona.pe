package pe.colecciona.app

import android.graphics.Bitmap
import android.graphics.Rect

internal object CoinCircle {
    /** Reduces the search to a bounded image; maps the result back to bitmap pixels. */
    fun detect(bitmap: Bitmap): Rect? {
        val scale = 96f / maxOf(bitmap.width, bitmap.height)
        val width = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val height = (bitmap.height * scale).toInt().coerceAtLeast(1)
        val thumb = Bitmap.createScaledBitmap(bitmap, width, height, true)
        try {
            val rgb = IntArray(width * height)
            thumb.getPixels(rgb, 0, width, 0, 0, width, height)
            val gray = IntArray(rgb.size) { i ->
                val c = rgb[i]
                (android.graphics.Color.red(c) * 30 + android.graphics.Color.green(c) * 59 + android.graphics.Color.blue(c) * 11) / 100
            }
            val circle = CircleDetector.detect(gray, width, height) ?: return null
            val left = ((circle.x - circle.radius) / scale).toInt().coerceAtLeast(0)
            val top = ((circle.y - circle.radius) / scale).toInt().coerceAtLeast(0)
            val right = ((circle.x + circle.radius) / scale).toInt().coerceAtMost(bitmap.width)
            val bottom = ((circle.y + circle.radius) / scale).toInt().coerceAtMost(bitmap.height)
            return if (right > left && bottom > top) Rect(left, top, right, bottom) else null
        } finally { if (thumb !== bitmap) thumb.recycle() }
    }
}
