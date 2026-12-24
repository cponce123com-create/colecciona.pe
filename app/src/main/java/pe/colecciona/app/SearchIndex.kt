package pe.colecciona.app

import java.text.Normalizer
import java.util.Locale

/** Textos ya normalizados de cada moneda, para que buscar sea inmediato. */
internal object SearchIndex {
    private val diacriticos = Regex("\\p{M}+")
    fun normalizar(value: String): String = diacriticos.replace(Normalizer.normalize(value, Normalizer.Form.NFD), "").lowercase(Locale.ROOT)
    private val texto = java.util.concurrent.ConcurrentHashMap<Coin, List<String>>()
    fun coincide(coin: Coin, consultaNormalizada: String): Boolean = texto.getOrPut(coin) { listOf(coin.name, coin.region, coin.year.toString(), coin.number.toString(), Catalog.seriesOf(coin).title).map(::normalizar) }.any { it.contains(consultaNormalizada) }
}
