package pe.colecciona.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import kotlin.math.sqrt
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.roundToInt

/** Comparación visual experimental: no valida una moneda ni garantiza su clasificación. */
internal object CoinMatcher {
    private const val side = 16
    data class Suggestion(val coinId: String, val similarity: Double)

    // La correlación de Pearson compensa cambios uniformes de exposición y contraste.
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

    private data class Alignment(val referenceIndices: IntArray, val photoIndices: IntArray)
    // The geometry is independent of the image. Build it once for all frames and references.
    private val alignments: List<Alignment> by lazy {
        val result = mutableListOf<Alignment>()
        val centre = (side - 1) / 2.0
        for (step in 0 until 12) {
            val angle = step * Math.PI / 6.0
            val c = cos(angle); val s = sin(angle)
            for (scale in doubleArrayOf(.85, 1.0, 1.15)) for (dy in -1..1) for (dx in -1..1) {
                val refs = mutableListOf<Int>()
                val photos = mutableListOf<Int>()
                for (y in 1 until side - 1) for (x in 1 until side - 1) {
                    val xx = x - centre; val yy = y - centre
                    if (xx * xx + yy * yy > 36.0) continue
                    val px = (centre + (xx * c - yy * s) * scale + dx).roundToInt()
                    val py = (centre + (xx * s + yy * c) * scale + dy).roundToInt()
                    if (px !in 0 until side || py !in 0 until side) continue
                    refs.add(y * side + x); photos.add(py * side + px)
                }
                result.add(Alignment(refs.toIntArray(), photos.toIntArray()))
            }
        }
        result
    }

    // Experimental correlation; this is not a calibrated identity probability.
    fun alignedCorrelation(reference: IntArray, photo: IntArray): Double {
        require(reference.size == side * side && photo.size == side * side)
        var best = -1.0
        for (alignment in alignments) {
            val n = alignment.referenceIndices.size
            if (n <= 2) continue
            var sx = 0.0; var sy = 0.0; var sxx = 0.0; var syy = 0.0; var sxy = 0.0
            for (i in 0 until n) {
                val a = reference[alignment.referenceIndices[i]].toDouble()
                val b = photo[alignment.photoIndices[i]].toDouble()
                sx += a; sy += b; sxx += a * a; syy += b * b; sxy += a * b
            }
            val denom = sqrt((sxx - sx * sx / n).coerceAtLeast(0.0) * (syy - sy * sy / n).coerceAtLeast(0.0))
            if (denom > 0.0) best = maxOf(best, (sxy - sx * sy / n) / denom)
        }
        return best
    }

    // Comparar en ambos sentidos reduce el efecto del ajuste entre recortes.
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
        // Muestrea el centro de cada celda sin crear bitmaps intermedios.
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

    private data class PersonalSnapshot(val root: String, val revision: Long, val byCoin: Map<String, List<IntArray>>)
    @Volatile private var personalCache: PersonalSnapshot? = null

    /** Las fotos confirmadas se vuelven a leer solo cuando cambia su índice. */
    fun loadLearned(context: Context, limitPerCoin: Int = 5): List<Pair<String, IntArray>> {
        val root = context.filesDir.absolutePath
        val revision = CoinReferences.revision.value
        val snapshot = personalCache?.takeIf { it.root == root && it.revision == revision } ?: synchronized(this) {
            personalCache?.takeIf { it.root == root && it.revision == revision } ?: run {
                val grouped = CoinReferences.files(context).sortedByDescending { it.lastModified() }
                    .groupBy(CoinReferences::coinId).mapValues { (_, files) ->
                        files.mapNotNull { file ->
                            val image = BitmapFactory.decodeFile(file.absolutePath) ?: return@mapNotNull null
                            try { sample(image, Rect(0, 0, image.width, image.height)) }
                            finally { image.recycle() }
                        }
                    }
                PersonalSnapshot(root, revision, grouped).also { personalCache = it }
            }
        }
        return snapshot.byCoin.flatMap { (id, templates) -> templates.take(limitPerCoin).map { id to it } }
    }

    @Volatile private var catalogCache: List<Pair<String, IntArray>>? = null

    /** Los recursos del catálogo son inmutables durante la vida del proceso. */
    fun loadCatalog(context: Context): List<Pair<String, IntArray>> = catalogCache ?: synchronized(this) {
        catalogCache ?: loadCatalogUncached(context.applicationContext).also { catalogCache = it }
    }

    private fun loadCatalogUncached(context: Context): List<Pair<String, IntArray>> {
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
        val templates = (if (learnedOnly) emptyList() else loadCatalog(context)) + loadLearned(context, Int.MAX_VALUE)
        return boxes.mapIndexedNotNull { index, rect ->
                val crop = sample(photo, rect) ?: return@mapIndexedNotNull null
                val scores = templates.map { (id, template) ->
                    Suggestion(id, bidirectionalScore(template, crop))
                }.groupBy { it.coinId }.map { (_, matches) -> matches.maxBy { it.similarity } }.sortedByDescending { it.similarity }
                val best = scores.firstOrNull() ?: return@mapIndexedNotNull null
                val next = scores.getOrNull(1)?.similarity ?: 0.0
                // Heurística sin calibrar: siempre requiere confirmación del usuario.
                if (best.similarity >= (if (learnedOnly) .62 else .86) && best.similarity - next >= (if (learnedOnly) .02 else .04)) index to best else null
        }.toMap()
    }
}
