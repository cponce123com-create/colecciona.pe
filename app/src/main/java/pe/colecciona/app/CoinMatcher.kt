package pe.colecciona.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import kotlin.math.sqrt
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.roundToInt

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

    // Compare the centre of the coin at several angles and small translations.
    // This is an uncalibrated heuristic, not a measure of identity or authenticity.
    fun alignedCorrelation(reference: IntArray, photo: IntArray): Double {
        require(reference.size == side * side && photo.size == side * side)
        var best = -1.0
        val centre = (side - 1) / 2.0
        for (step in 0 until 12) {
            val angle = step * Math.PI / 6.0
            val c = cos(angle); val s = sin(angle)
            for (scale in doubleArrayOf(.85, 1.0, 1.15)) for (dy in -1..1) for (dx in -1..1) {
                var n = 0; var sx = 0.0; var sy = 0.0; var sxx = 0.0; var syy = 0.0; var sxy = 0.0
                for (y in 1 until side - 1) for (x in 1 until side - 1) {
                    val xx = x - centre; val yy = y - centre
                    if (xx * xx + yy * yy > 36.0) continue
                    val px = (centre + (xx * c - yy * s) * scale + dx).roundToInt()
                    val py = (centre + (xx * s + yy * c) * scale + dy).roundToInt()
                    if (px !in 0 until side || py !in 0 until side) continue
                    val a = reference[y * side + x].toDouble(); val b = photo[py * side + px].toDouble()
                    n++; sx += a; sy += b; sxx += a * a; syy += b * b; sxy += a * b
                }
                if (n > 2) {
                    val denom = sqrt((sxx - sx * sx / n).coerceAtLeast(0.0) * (syy - sy * sy / n).coerceAtLeast(0.0))
                    if (denom > 0.0) best = maxOf(best, (sxy - sx * sy / n) / denom)
                }
            }
        }
        return best
    }

    // Both directions reduce the effect of fitting one crop to another.
    fun bidirectionalScore(reference: IntArray, photo: IntArray): Double =
        (alignedCorrelation(reference, photo) + alignedCorrelation(photo, reference)) / 2.0

    fun rank(referenceImages: List<Pair<String, IntArray>>, photo: IntArray): List<Suggestion> =
        referenceImages.map { (id, reference) -> Suggestion(id, bidirectionalScore(reference, photo)) }
            .filter { it.similarity > 0.0 }
            .groupBy { it.coinId }.map { (_, values) -> values.maxBy { it.similarity } }
            .sortedByDescending { it.similarity }

    private fun sample(bitmap: Bitmap, bounds: Rect): IntArray? {
        val rect = Rect(bounds)
        if (!rect.intersect(0, 0, bitmap.width, bitmap.height) || rect.width() < 16 || rect.height() < 16) return null
        val pixels = IntArray(side * side)
        // Sample the centre of each cell without allocating intermediate bitmaps.
        for (y in 0 until side) for (x in 0 until side) {
            val px = rect.left + ((x + .5f) * rect.width() / side).toInt().coerceAtMost(rect.width() - 1)
            val py = rect.top + ((y + .5f) * rect.height() / side).toInt().coerceAtMost(rect.height() - 1)
            val stepX = (rect.width() / (side * 6)).coerceAtLeast(1)
            val stepY = (rect.height() / (side * 6)).coerceAtLeast(1)
            var sum = 0
            for (dy in -1..1) for (dx in -1..1) {
                val color = bitmap.getPixel((px + dx * stepX).coerceIn(rect.left, rect.right - 1), (py + dy * stepY).coerceIn(rect.top, rect.bottom - 1))
                sum += (android.graphics.Color.red(color) * 30 + android.graphics.Color.green(color) * 59 + android.graphics.Color.blue(color) * 11) / 100
            }
            pixels[y * side + x] = sum / 9
        }
        return pixels
    }

    fun loadLearned(context: Context): List<Pair<String, IntArray>> = CoinReferences.files(context)
        .sortedByDescending { it.lastModified() }.groupBy { CoinReferences.coinId(it) }.values.flatMap { it.take(5) }.mapNotNull { file ->
        val image = BitmapFactory.decodeFile(file.absolutePath) ?: return@mapNotNull null
        try { sample(image, Rect(0, 0, image.width, image.height))?.let { CoinReferences.coinId(file) to it } }
        finally { image.recycle() }
    }

    /** Catalog and personal examples are sampled once, off the camera UI thread. */
    fun loadCatalog(context: Context): List<Pair<String, IntArray>> {
        val templates = mutableListOf<Pair<String, IntArray>>()
        val fauna = BitmapFactory.decodeResource(context.resources, R.drawable.fauna_referencias)
        val women = BitmapFactory.decodeResource(context.resources, R.drawable.bcrp_mujeres)
        val heritage = BitmapFactory.decodeResource(context.resources, R.drawable.bcrp_lamina_original)
        try {
            Catalog.coins.forEach { coin ->
                val pair = PairImages.get(coin)
                if (pair != null) {
                    val image = BitmapFactory.decodeResource(context.resources, pair.resource) ?: return@forEach
                    try {
                        val width = minOf(image.width / 2, image.height)
                        sample(image, Rect(0, 0, width, width))?.let { templates += coin.id to it }
                    } finally { image.recycle() }
                } else if (coin.id.startsWith("fau-") && fauna != null) {
                    val box = FaunaImages.box(coin) ?: return@forEach
                    sample(fauna, Rect(box.x, box.y, box.x + box.side, box.y + box.side))?.let { templates += coin.id to it }
                } else if (coin.id.startsWith("muj-") && women != null) {
                    val x = (coin.number - 1) * 220
                    sample(women, Rect(x, 0, x + 220, 220))?.let { templates += coin.id to it }
                } else if (coin.id.startsWith("rop-") && heritage != null) {
                    val n = coin.number - 1; val x = (n % 5) * 100; val y = (n / 5) * 100
                    sample(heritage, Rect(x, y, x + 100, y + 100))?.let { templates += coin.id to it }
                }
            }
            return templates
        } finally { fauna?.recycle(); women?.recycle(); heritage?.recycle() }
    }

    fun rankLearned(photo: Bitmap, rect: Rect, templates: List<Pair<String, IntArray>>): List<Suggestion> {
        val crop = sample(photo, rect) ?: return emptyList()
        return rank(templates, crop).take(3)
    }

    fun suggest(context: Context, photo: Bitmap, boxes: List<Rect>, learnedOnly: Boolean = false): Map<Int, Suggestion> {
        val heritage = BitmapFactory.decodeResource(context.resources, R.drawable.bcrp_lamina_original) ?: return emptyMap()
        val women = BitmapFactory.decodeResource(context.resources, R.drawable.bcrp_mujeres)
        val toribio = BitmapFactory.decodeResource(context.resources, R.drawable.coin_con_03)
        val fauna = BitmapFactory.decodeResource(context.resources, R.drawable.fauna_referencias)
        try {
            val templates = mutableListOf<Pair<String, IntArray>>()
            if (!learnedOnly) Catalog.coins.forEach { coin ->
                val img: Bitmap
                val rect: Rect
                when {
                    coin.id.startsWith("rop-") -> { img = heritage; val n = coin.number - 1; rect = Rect((n % 5) * 100, (n / 5) * 100, (n % 5 + 1) * 100, (n / 5 + 1) * 100) }
                    coin.id.startsWith("muj-") && women != null -> { img = women; val x = (coin.number - 1) * 220; rect = Rect(x, 0, x + 220, 220) }
                    coin.id.startsWith("fau-") && fauna != null -> { img = fauna; val box = FaunaImages.box(coin) ?: return@forEach; rect = Rect(box.x, box.y, box.x + box.side, box.y + box.side) }
                    coin.id == "con-03" && toribio != null -> { img = toribio; rect = Rect(0, 0, img.width, img.height) }
                    else -> return@forEach
                }
                sample(img, rect)?.let { templates += coin.id to it }
            }
            if (!learnedOnly) Catalog.coins.forEach { coin ->
                val pair = PairImages.get(coin) ?: return@forEach
                val img = BitmapFactory.decodeResource(context.resources, pair.resource) ?: return@forEach
                try {
                    val side = minOf(img.width / 2, img.height)
                    sample(img, Rect(0, 0, side, side))?.let { templates += coin.id to it }
                } finally { img.recycle() }
            }
            CoinReferences.files(context).forEach { file ->
                val img = BitmapFactory.decodeFile(file.absolutePath) ?: return@forEach
                try { sample(img, Rect(0, 0, img.width, img.height))?.let { templates += CoinReferences.coinId(file) to it } }
                finally { img.recycle() }
            }
            return boxes.mapIndexedNotNull { index, rect ->
                val crop = sample(photo, rect) ?: return@mapIndexedNotNull null
                val scores = templates.map { (id, template) ->
                    Suggestion(id, bidirectionalScore(template, crop))
                }.groupBy { it.coinId }.map { (_, matches) -> matches.maxBy { it.similarity } }.sortedByDescending { it.similarity }
                val best = scores.firstOrNull() ?: return@mapIndexedNotNull null
                val next = scores.getOrNull(1)?.similarity ?: 0.0
                // Conservative heuristic, not a calibrated probability. Always require user confirmation.
                if (best.similarity >= (if (learnedOnly) .62 else .86) && best.similarity - next >= (if (learnedOnly) .02 else .04)) index to best else null
            }.toMap()
        } finally { heritage.recycle(); women?.recycle(); toribio?.recycle(); fauna?.recycle() }
    }
}
