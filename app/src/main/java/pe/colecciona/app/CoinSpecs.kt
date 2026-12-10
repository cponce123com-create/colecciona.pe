package pe.colecciona.app

import org.json.JSONObject

/** Optional, per-coin specifications. An absent value is not an inferred value. */
internal data class CoinSpecs(
    val category: String,
    val faceValue: String?, val material: String?, val diameterMm: Double?,
    val weightG: Double?, val edge: String?, val mintage: Long?,
    val circulationDate: String?, val mintYear: Int?, val source: String?
) {
    companion object {
        private fun JSONObject.textOrNull(key: String): String? = optString(key, "").trim().takeIf { it.isNotEmpty() }
        fun parse(json: String): Map<String, CoinSpecs> {
            val root = JSONObject(json)
            require(root.getInt("version") == 1)
            val coins = root.getJSONObject("coins")
            return coins.keys().asSequence().mapNotNull { id ->
                // A malformed record must not hide the rest of the offline catalog.
                runCatching {
                val item = coins.getJSONObject(id)
                fun number(key: String): Double? = if (item.has(key) && !item.isNull(key)) item.getDouble(key) else null
                CoinSpecs(
                    category = item.getString("category"), faceValue = item.textOrNull("face_value"),
                    material = item.textOrNull("material"), diameterMm = number("diameter_mm"), weightG = number("weight_g"),
                    edge = item.textOrNull("edge"), mintage = if (item.has("mintage") && !item.isNull("mintage")) item.getLong("mintage") else null,
                    circulationDate = item.textOrNull("circulation_date"), mintYear = if (item.has("mint_year") && !item.isNull("mint_year")) item.getInt("mint_year") else null,
                    source = item.textOrNull("source")
                ).also { spec ->
                    require(spec.category in setOf("conmemorativa", "circulacion", "historica"))
                    require(spec.diameterMm == null || spec.diameterMm > 0)
                    require(spec.weightG == null || spec.weightG > 0)
                    require(spec.mintage == null || spec.mintage > 0)
                    require(spec.mintYear == null || spec.mintYear in 1500..2100)
                    val hasFacts = listOf(spec.faceValue, spec.material, spec.diameterMm, spec.weightG, spec.edge, spec.mintage, spec.circulationDate, spec.mintYear).any { it != null }
                    require(!hasFacts || spec.source?.startsWith("https://") == true)
                }.let { id to it }
                }.getOrNull()
            }.toMap()
        }
    }
}
