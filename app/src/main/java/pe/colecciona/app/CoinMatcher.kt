package pe.colecciona.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import kotlin.math.sqrt

/** Experimental visual comparison. It neither validates a coin nor guarantees a classification. */
internal object CoinMatcher {
    private const val side = 16
    data class Suggestion(val coinId: String, val similarity: Double)

    // Pearson correlation compensates for uniform changes of exposure and contrast.
    fun correlation(left: IntArray, right: IntArray): Double {
        require(left.size == right.size && left.isNotEmpty())
        val lm = left.average(); val rm = right.average()
        var numerator = 0.0; var ld = 0.0; var rd = 0.0
        for (i in left.indices) {
            val x = left[i] - lm; val y = right[i] - rm
            numerator += x * y; ld += x * x; rd += y * y
        }
        return if (ld == 0.0 || rd == 0.0) 0.0 else numerator / sqrt(ld * rd)
    }

    fun rotate90(input: IntArray): IntArray {
        require(input.size == side * side)
        return IntArray(input.size) { i -> input[(side - 1 - i % side) * side + i / side] }
    }

    private fun sample(bitmap: Bitmap, bounds: Rect): IntArray? {
        val rect = Rect(bounds)
        if (!rect.intersect(0, 0, bitmap.width, bitmap.height) || rect.width() < 16 || rect.height() < 16) return null
        val pixels = IntArray(side * side)
        // Sample the centre of each cell without allocating intermediate bitmaps.
        for (y in 0 until side) for (x in 0 until side) {
            val px = rect.left + ((x + .5f) * rect.width() / side).toInt().coerceAtMost(rect.width() - 1)
            val py = rect.top + ((y + .5f) * rect.height() / side).toInt().coerceAtMost(rect.height() - 1)
            val color = bitmap.getPixel(px, py)
            pixels[y * side + x] = (android.graphics.Color.red(color) * 30 + android.graphics.Color.green(color) * 59 + android.graphics.Color.blue(color) * 11) / 100
        }
        return pixels
    }

    fun suggest(context: Context, photo: Bitmap, boxes: List<Rect>, learnedOnly: Boolean = false): Map<Int, Suggestion> {
        val heritage = BitmapFactory.decodeResource(context.resources, R.drawable.bcrp_lamina_original) ?: return emptyMap()
        val women = BitmapFactory.decodeResource(context.resources, R.drawable.bcrp_mujeres)
        val toribio = BitmapFactory.decodeResource(context.resources, R.drawable.coin_con_03)
        try {
            val templates = mutableListOf<Pair<String, IntArray>>()
            if (!learnedOnly) Catalog.coins.forEach { coin ->
                val img: Bitmap
                val rect: Rect
                when {
                    coin.id.startsWith("rop-") -> { img = heritage; val n = coin.number - 1; rect = Rect((n % 5) * 100, (n / 5) * 100, (n % 5 + 1) * 100, (n / 5 + 1) * 100) }
                    coin.id.startsWith("muj-") && women != null -> { img = women; val x = (coin.number - 1) * 220; rect = Rect(x, 0, x + 220, 220) }
                    coin.id == "con-03" && toribio != null -> { img = toribio; rect = Rect(0, 0, img.width, img.height) }
                    else -> return@forEach
                }
                sample(img, rect)?.let { templates += coin.id to it }
            }
            CoinReferences.files(context).forEach { file ->
                val img = BitmapFactory.decodeFile(file.absolutePath) ?: return@forEach
                try { sample(img, Rect(0, 0, img.width, img.height))?.let { templates += CoinReferences.coinId(file) to it } }
                finally { img.recycle() }
            }
            return boxes.mapIndexedNotNull { index, rect ->
                val crop = sample(photo, rect) ?: return@mapIndexedNotNull null
                val scores = templates.map { (id, template) ->
                    var rotated = crop; var best = -1.0
                    repeat(4) { best = maxOf(best, correlation(template, rotated)); rotated = rotate90(rotated) }
                    Suggestion(id, best)
                }.groupBy { it.coinId }.map { (_, matches) -> matches.maxBy { it.similarity } }.sortedByDescending { it.similarity }
                val best = scores.firstOrNull() ?: return@mapIndexedNotNull null
                val next = scores.getOrNull(1)?.similarity ?: 0.0
                // Conservative heuristic, not a calibrated probability. Always require user confirmation.
                if (best.similarity >= .86 && best.similarity - next >= .04) index to best else null
            }.toMap()
        } finally { heritage.recycle(); women?.recycle(); toribio?.recycle() }
    }
}
