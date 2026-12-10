package pe.colecciona.app

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Experimental radial-edge detector. A circle is not proof that an object is a coin. */
internal object CircleDetector {
    data class Circle(val x: Int, val y: Int, val radius: Int, val coverage: Double)
    private const val SAMPLES = 32
    private val cosine = DoubleArray(SAMPLES) { cos(2 * PI * it / SAMPLES) }
    private val sine = DoubleArray(SAMPLES) { sin(2 * PI * it / SAMPLES) }

    /** Input is a small grayscale image. Requires a majority of the circumference to have contrast. */
    fun detect(pixels: IntArray, width: Int, height: Int): Circle? {
        require(width > 0 && height > 0 && pixels.size == width * height)
        val shortest = minOf(width, height)
        if (shortest < 32) return null
        val samples = SAMPLES
        val cs = cosine
        val sn = sine
        var best: Circle? = null
        var bestScore = 0.0
        val step = (shortest / 40).coerceAtLeast(2)
        val minRadius = shortest / 5
        val maxRadius = shortest * 46 / 100
        for (radius in minRadius..maxRadius step step) {
            val border = radius + 2
            // Centers are integers: the rounded radial offsets are identical at every center.
            val innerX = IntArray(samples) { ((radius - 2) * cs[it]).roundToInt() }
            val innerY = IntArray(samples) { ((radius - 2) * sn[it]).roundToInt() }
            val outerX = IntArray(samples) { ((radius + 2) * cs[it]).roundToInt() }
            val outerY = IntArray(samples) { ((radius + 2) * sn[it]).roundToInt() }
            for (cy in border until height - border step step) for (cx in border until width - border step step) {
                var hits = 0
                var strength = 0
                for (i in 0 until samples) {
                    val x1 = cx + innerX[i]
                    val y1 = cy + innerY[i]
                    val x2 = cx + outerX[i]
                    val y2 = cy + outerY[i]
                    val delta = kotlin.math.abs(pixels[y1 * width + x1] - pixels[y2 * width + x2])
                    if (delta >= 24) hits++
                    strength += delta.coerceAtMost(64)
                }
                val coverage = hits.toDouble() / samples
                val score = coverage * (strength.toDouble() / samples / 64.0)
                if (coverage >= .66 && score > bestScore) {
                    bestScore = score
                    best = Circle(cx, cy, radius, coverage)
                }
            }
        }
        return best
    }
}
