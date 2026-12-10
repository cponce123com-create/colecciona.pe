package pe.colecciona.app

import java.text.Normalizer
import java.util.Locale

/** Índice inmutable construido una sola vez para las búsquedas del catálogo. */
internal object SearchIndex {
    private val diacriticos = Regex("\\p{M}+")
    fun normalizar(value: String): String = diacriticos.replace(Normalizer.normalize(value, Normalizer.Form.NFD), "").lowercase(Locale.ROOT)
    private val texto = Catalog.coins.associate { coin ->
        coin.id to listOf(coin.name, coin.region, coin.year.toString(), coin.number.toString(), Catalog.seriesOf(coin).title).map(::normalizar)
    }
    fun coincide(coin: Coin, consultaNormalizada: String): Boolean = texto[coin.id]?.any { it.contains(consultaNormalizada) } == true
}
