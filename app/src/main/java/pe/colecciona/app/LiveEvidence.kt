package pe.colecciona.app

/** An uncalibrated consistency gate; it does not detect coins or prove identity. */
internal class LiveEvidence(private val minimum: Double = .72, private val margin: Double = .05, private val frames: Int = 3) {
    private var previous: String? = null
    private var count = 0
    fun observe(candidates: List<CoinMatcher.Suggestion>): Boolean {
        val best = candidates.firstOrNull()
        val second = candidates.getOrNull(1)
        val eligible = best != null && best.similarity.isFinite() && best.similarity >= minimum &&
            (second == null || best.similarity - second.similarity >= margin)
        if (!eligible) { previous = null; count = 0; return false }
        if (best!!.coinId == previous) count++ else { previous = best.coinId; count = 1 }
        return count >= frames
    }
}
