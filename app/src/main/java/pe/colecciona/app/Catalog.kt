package pe.colecciona.app

/** IDs are stable: they are also the foreign keys of the local collection. */
data class Coin(val id: String, val name: String, val region: String, val year: Int, val number: Int)

object Catalog {
    const val series = "Riqueza y Orgullo del Perú"
    const val source = "https://www.bcrp.gob.pe/docs/sobre-el-bcrp/folleto/folleto-institucional-5.pdf"
    // Dates of circulation; distinct from the year engraved on an individual specimen.
    val dates = listOf(
        "24 de marzo de 2010", "22 de julio de 2010", "30 de noviembre de 2010",
        "23 de febrero de 2011", "20 de mayo de 2011", "15 de julio de 2011", "23 de noviembre de 2011",
        "21 de marzo de 2012", "3 de julio de 2012", "3 de octubre de 2012", "5 de diciembre de 2012",
        "20 de marzo de 2013", "22 de mayo de 2013", "12 de septiembre de 2013", "26 de noviembre de 2013",
        "2 de abril de 2014", "6 de agosto de 2014", "16 de diciembre de 2014",
        "22 de enero de 2015", "25 de marzo de 2015", "17 de junio de 2015", "4 de noviembre de 2015", "21 de diciembre de 2015",
        "6 de abril de 2016", "14 de julio de 2016", "29 de septiembre de 2016"
    )
    val descriptions = listOf(
        "El Tumi de Oro es un cuchillo ceremonial asociado a la cultura Lambayeque. La moneda difunde una pieza representativa del arte prehispánico de la costa norte.",
        "Los sarcófagos de Karajía son monumentos funerarios de la cultura Chachapoyas, ubicados en farallones de la región Amazonas.",
        "La Estela de Raimondi es una pieza lítica de la cultura Chavín, reconocida por la figura tallada en su superficie.",
        "Las chullpas de Sillustani son torres funerarias de piedra situadas cerca de la laguna Umayo, en Puno.",
        "El monasterio de Santa Catalina es un conjunto religioso histórico de Arequipa, conocido por sus patios y construcciones de sillar.",
        "Machu Picchu es una ciudadela inca situada en Cusco, reconocida por su arquitectura y su relación con el paisaje andino.",
        "El Gran Pajatén es un complejo arqueológico prehispánico situado en la zona del Parque Nacional del Río Abiseo.",
        "La piedra de Saywite es un monolito tallado con figuras y relieves que forma parte de un sitio arqueológico de Apurímac.",
        "La fortaleza del Real Felipe es una construcción militar histórica del Callao, levantada para la defensa del puerto.",
        "El Templo del Sol forma parte del complejo inca de Vilcashuamán, en la región Ayacucho.",
        "Kuntur Wasi es un centro ceremonial arqueológico ubicado en Cajamarca, conocido por sus construcciones y hallazgos de orfebrería.",
        "El templo inca de Huaytará, en Huancavelica, destaca por sus muros de piedra de tradición arquitectónica inca.",
        "Kotosh es un sitio arqueológico de Huánuco conocido, entre otras estructuras, por el Templo de las Manos Cruzadas.",
        "Los textiles Paracas son expresiones del arte textil prehispánico de la costa sur, reconocidas por sus colores y diseños.",
        "Tunanmarca es un complejo arqueológico de Junín relacionado con la historia de los antiguos habitantes del valle del Mantaro.",
        "Caral es un centro arqueológico de la región Lima, destacado por su antigüedad y sus construcciones monumentales.",
        "La Huaca de la Luna integra un conjunto arqueológico de tradición mochica situado en La Libertad.",
        "El antiguo Hotel Palace es un edificio histórico de Iquitos que recuerda una etapa de la arquitectura de Loreto.",
        "La Catedral de Lima es un edificio religioso e histórico situado en el centro de la capital peruana.",
        "Los petroglifos de Pusharo son grabados rupestres de Madre de Dios que representan parte del patrimonio cultural amazónico.",
        "La moneda destaca una expresión de la arquitectura tradicional moqueguana y el patrimonio construido de esa región.",
        "Huarautambo es un sitio arqueológico de Pasco con estructuras vinculadas al camino y la arquitectura inca.",
        "La cerámica Vicús representa una tradición artística prehispánica de Piura, conocida por sus formas y decoración.",
        "Cabeza de Vaca es un sitio arqueológico de Tumbes que conserva evidencias de ocupación prehispánica y arquitectura inca.",
        "La cerámica Shipibo-Konibo recoge una tradición artística de la Amazonía peruana, reconocida por sus diseños geométricos.",
        "El Arco Parabólico de Tacna es un monumento dedicado a los héroes de la Guerra del Pacífico. Cierra la serie de 26 monedas."
    )
    private val heritageCoins = listOf(
        Coin("rop-01", "Tumi de Oro", "Lambayeque", 2010, 1),
        Coin("rop-02", "Sarcófagos de Karajía", "Amazonas", 2010, 2),
        Coin("rop-03", "Estela de Raimondi", "Áncash", 2010, 3),
        Coin("rop-04", "Chullpas de Sillustani", "Puno", 2011, 4),
        Coin("rop-05", "Monasterio de Santa Catalina", "Arequipa", 2011, 5),
        Coin("rop-06", "Machu Picchu", "Cusco", 2011, 6),
        Coin("rop-07", "Gran Pajatén", "San Martín", 2011, 7),
        Coin("rop-08", "Piedra de Saywite", "Apurímac", 2012, 8),
        Coin("rop-09", "Fortaleza del Real Felipe", "Callao", 2012, 9),
        Coin("rop-10", "Templo del Sol de Vilcashuamán", "Ayacucho", 2012, 10),
        Coin("rop-11", "Kuntur Wasi", "Cajamarca", 2012, 11),
        Coin("rop-12", "Templo Inca Huaytará", "Huancavelica", 2013, 12),
        Coin("rop-13", "Templo de Kotosh", "Huánuco", 2013, 13),
        Coin("rop-14", "Arte Textil Paracas", "Ica", 2013, 14),
        Coin("rop-15", "Tunanmarca", "Junín", 2013, 15),
        Coin("rop-16", "Ciudad Sagrada de Caral", "Lima", 2014, 16),
        Coin("rop-17", "Huaca de la Luna", "La Libertad", 2014, 17),
        Coin("rop-18", "Antiguo Hotel Palace", "Loreto", 2014, 18),
        Coin("rop-19", "Catedral de Lima", "Lima Metropolitana", 2015, 19),
        Coin("rop-20", "Petroglifos de Pusharo", "Madre de Dios", 2015, 20),
        Coin("rop-21", "Arquitectura Moqueguana", "Moquegua", 2015, 21),
        Coin("rop-22", "Huarautambo", "Pasco", 2015, 22),
        Coin("rop-23", "Cerámica Vicús", "Piura", 2015, 23),
        Coin("rop-24", "Cabeza de Vaca", "Tumbes", 2016, 24),
        Coin("rop-25", "Cerámica Shipibo-Konibo", "Ucayali", 2016, 25),
        Coin("rop-26", "Arco Parabólico", "Tacna", 2016, 26)
    )
    data class Series(val id: String, val title: String, val expected: Int? = null)
    val seriesList = listOf(
        Series("rop", "Riqueza y Orgullo del Perú", 26),
        Series("rec", "Recursos Naturales del Perú", 3),
        Series("fau", "Fauna Silvestre Amenazada del Perú", 10),
        Series("con", "Constructores de la República", 9),
        Series("muj", "La Mujer en el Proceso de Independencia", 3),
        Series("cer", "Cerámica Precolombina Peruana", 11)
    )
    private fun entries(prefix: String, names: List<Pair<String, Int>>) = names.mapIndexed { i, (name, year) -> Coin("$prefix-${(i + 1).toString().padStart(2, '0')}", name, "Perú", year, i + 1) }
    val coins = heritageCoins + entries("rec", listOf("La Quinua" to 2013, "La Anchoveta" to 2013, "El Cacao" to 2013)) +
        entries("fau", listOf("Oso Andino de Anteojos" to 0, "Cocodrilo de Tumbes" to 0, "Cóndor Andino" to 0, "Tapir Andino" to 0, "Pava Aliblanca" to 0, "Jaguar" to 0, "Suri" to 0, "Mono Choro Cola Amarilla" to 0, "Gato Andino" to 0, "Rana Gigante del Titicaca" to 0)) +
        entries("con", listOf("Juan Pablo Viscardo y Guzmán" to 2020, "Hipólito Unanue y Pavón" to 2021, "Toribio Rodríguez de Mendoza" to 2021, "Manuel Lorenzo de Vidaurre" to 2022, "José Baquíjano y Carrillo" to 2022, "José Faustino Sánchez Carrión" to 2022, "Francisco Xavier de Luna Pizarro" to 2023, "José de la Mar y Cortázar" to 2023, "José Manuel Valdés" to 2023)) +
        entries("muj", listOf("Heroínas Toledo" to 2020, "Brígida Silva de Ochoa" to 2020, "María Parado de Bellido" to 2020)) +
        entries("cer", listOf("Período Formativo" to 2024, "Cultura Mochica" to 2024, "Cultura Vicús" to 2025, "Cultura Nasca" to 2025, "Cultura Recuay" to 2026))
    fun seriesOf(coin: Coin): Series = seriesList.first { it.id == coin.id.substringBefore('-') }
    fun issueDate(coin: Coin): String = if (coin.id.startsWith("rop-")) dates[coin.number - 1] else when (coin.id) {
        "cer-01" -> "17 de octubre de 2024"; "cer-02" -> "19 de diciembre de 2024"
        "cer-03" -> "16 de julio de 2025"; "cer-04" -> "4 de diciembre de 2025"; "cer-05" -> "18 de junio de 2026"
        "con-02" -> "19 de mayo de 2021"; else -> if (coin.year > 0) "${coin.year} · fecha exacta por verificar" else "Fecha por verificar"
    }
    fun description(coin: Coin): String = if (coin.id.startsWith("rop-")) descriptions[coin.number - 1] else when (coin.id.substringBefore('-')) {
        "rec" -> "Esta moneda de curso legal destaca ${coin.name.lowercase()}, uno de los recursos naturales del Perú."
        "fau" -> "Esta moneda de la serie Fauna Silvestre Amenazada promueve la conservación de ${coin.name.lowercase()} y de su entorno natural."
        "con" -> "La moneda recuerda a ${coin.name}, personaje vinculado al proceso de la independencia del Perú."
        "muj" -> "La moneda reconoce la participación de ${coin.name} en el proceso de la independencia del Perú."
        else -> "La moneda presenta un ceramio alusivo a ${coin.name}, como parte de la difusión del patrimonio precolombino peruano."
    }
}
