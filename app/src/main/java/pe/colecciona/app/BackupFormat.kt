package pe.colecciona.app

import org.json.JSONObject

object BackupFormat {
    /** Se aceptan monedas que este catálogo aún no conoce: aparecerán cuando se actualice. */
    val validId = Regex("[a-z]{3}-[0-9]{2,3}")
    fun encode(counts: List<CollectionCount>): String {
        val values = JSONObject()
        require(counts.map { it.coinId }.toSet().size == counts.size) { "IDs duplicados" }
        require(counts.all { validId.matches(it.coinId) && it.quantity in 0..1_000_000 }) { "Datos de colección inválidos" }
        counts.filter { it.quantity > 0 }.forEach { values.put(it.coinId, it.quantity) }
        return JSONObject().put("format", "colecciona-collection").put("version", 2).put("counts", values).toString(2)
    }
    fun decode(text: String): List<CollectionCount> {
        require(text.length <= 1_000_000) { "Archivo demasiado grande" }
        val obj = JSONObject(text)
        require(obj.getString("format") == "colecciona-collection" && obj.getInt("version") in 1..2) { "Formato incompatible" }
        require(!obj.has("photos")) { "Las copias con fotos aún no son compatibles" }
        val values = obj.getJSONObject("counts")
        val ids = values.keys().asSequence().toList()
        require(ids.size <= 2000 && ids.all { validId.matches(it) }) { "El archivo contiene monedas desconocidas" }
        return ids.map { id ->
            val value = values.get(id)
            require(value is Int && value in 0..1_000_000) { "Cantidad inválida" }
            CollectionCount(id, value)
        }
    }
}
