package pe.colecciona.app

import org.json.JSONObject

object BackupFormat {
    fun encode(counts: List<CollectionCount>): String {
        val values = JSONObject()
        require(counts.map { it.coinId }.toSet().size == counts.size) { "IDs duplicados" }
        val known = Catalog.coins.map { it.id }.toSet()
        require(counts.all { it.coinId in known && it.quantity in 0..1_000_000 }) { "Datos de colección inválidos" }
        counts.filter { it.quantity > 0 }.forEach { values.put(it.coinId, it.quantity) }
        return JSONObject().put("format", "colecciona-collection").put("version", 2).put("counts", values).toString(2)
    }
    fun decode(text: String): List<CollectionCount> {
        require(text.length <= 1_000_000) { "Archivo demasiado grande" }
        val obj = JSONObject(text)
        require(obj.getString("format") == "colecciona-collection" && obj.getInt("version") in 1..2) { "Formato incompatible" }
        require(!obj.has("photos")) { "Las copias con fotos aún no son compatibles" }
        val values = obj.getJSONObject("counts")
        val known = Catalog.coins.map { it.id }.toSet()
        val ids = values.keys().asSequence().toList()
        require(ids.size <= known.size && ids.all { it in known }) { "El archivo contiene monedas desconocidas" }
        return ids.map { id ->
            val value = values.get(id)
            require(value is Int && value in 0..1_000_000) { "Cantidad inválida" }
            CollectionCount(id, value)
        }
    }
}
