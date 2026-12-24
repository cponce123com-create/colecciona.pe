package pe.colecciona.app

/** Los números de una colección. [grams] suma el peso oficial de cada pieza. */
internal data class Totals(val owned: Int, val designs: Int, val coins: Int, val spare: Int, val grams: Double) {
    val missing: Int get() = designs - owned
    companion object {
        /** Peso que las monedas de plata llevan grabado en la cara del escudo: 33,625 g. */
        private const val SILVER = 33.625
        private const val NICKEL_SILVER = 7.32
        fun weight(coin: Coin, facts: Map<String, CoinSpecs>): Double = facts[coin.id]?.weightG ?: if (Catalog.isSilver(coin)) SILVER else NICKEL_SILVER
        fun of(counts: Map<String, Int>, silver: Boolean, facts: Map<String, CoinSpecs>): Totals {
            val coins = Catalog.shown(silver); fun quantity(coin: Coin) = counts[coin.id] ?: 0
            return Totals(coins.count { quantity(it) > 0 }, coins.size, coins.sumOf { quantity(it) }, coins.sumOf { (quantity(it) - 1).coerceAtLeast(0) }, coins.sumOf { quantity(it) * weight(it, facts) })
        }
        /** «864 g» o «1,24 kg». */
        fun weightText(grams: Double): String = if (grams < 999.5) "%.0f g".format(java.util.Locale.ROOT, grams) else "%.2f kg".format(java.util.Locale.ROOT, grams / 1000).replace('.', ',')
    }
}

/** Decide cuándo recordar que hay que guardar una copia: sin insistir si ya hay una reciente o una automática. */
internal object CopyReminder {
    const val LATER = 3L * 24 * 60 * 60 * 1000
    fun due(coins: Int, savedCoins: Int, automatic: Boolean, now: Long, quietUntil: Long): Boolean = !automatic && now >= quietUntil && if (savedCoins < 0) coins >= 10 else coins - savedCoins >= 20
}

/** Series que acaban de completarse al pasar de [before] a [after]. */
internal object Completed {
    fun series(before: Map<String, Int>, after: Map<String, Int>, silver: Boolean): List<Catalog.Series> = Catalog.shownSeries(silver).filter { series ->
        val coins = Catalog.shown(silver).filter { Catalog.seriesOf(it).id == series.id }
        coins.size >= 3 && coins.all { (after[it.id] ?: 0) > 0 } && coins.any { (before[it.id] ?: 0) == 0 }
    }
    /** Aún faltan monedas por emitir: se está al día, pero la serie no terminó. */
    fun upToDateOnly(series: Catalog.Series, included: Int) = (series.expected ?: 0) > included
}

/** Dónde va cada moneda en un arreglo circular: centro y diámetro, en una caja de lado 1. */
internal object Bouquet {
    class Spot(val x: Float, val y: Float, val size: Float)
    private fun ring(n: Int, r: Float, size: Float, turn: Float = 0f) = List(n) { i -> val a = 2 * Math.PI * i / n - Math.PI / 2 + turn; Spot(.5f + r * Math.cos(a).toFloat(), .5f + r * Math.sin(a).toFloat(), size) }
    /** La primera moneda va al centro, salvo cuando son pocas. */
    fun of(n: Int): List<Spot> = when {
        n <= 0 -> emptyList()
        n == 1 -> listOf(Spot(.5f, .5f, .72f))
        n <= 4 -> ring(n, if (n == 2) .25f else .27f, if (n == 4) .38f else .43f)
        n <= 7 -> listOf(Spot(.5f, .5f, .34f)) + ring(n - 1, .345f, .29f)
        n <= 11 -> listOf(Spot(.5f, .5f, .40f)) + ring(n - 1, .375f, if (n <= 9) .25f else .225f)
        else -> { val inner = ((n - 1) * .36f).toInt().coerceIn(6, 9); listOf(Spot(.5f, .5f, .22f)) + ring(inner, .225f, minOf(.185f, .436f * Math.sin(Math.PI / inner).toFloat())) + ring(n - 1 - inner, .412f, minOf(.17f, 2.45f / (n - 1 - inner)), .1f) }
    }
}
