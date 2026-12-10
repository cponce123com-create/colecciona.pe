package pe.colecciona.app

import kotlin.math.roundToInt

/** Normalised correlation rendered as a visual similarity, not a probability. */
internal object SimilarityDisplay {
    fun percent(score: Double): Int = if (!score.isFinite()) 0 else (score.coerceIn(0.0, 1.0) * 100).roundToInt()
}
