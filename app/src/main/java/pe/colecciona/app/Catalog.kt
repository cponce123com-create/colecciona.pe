package pe.colecciona.app

/** IDs are stable: they are also the foreign keys of the local collection. */
data class Coin(val id: String, val name: String, val region: String, val year: Int, val number: Int)

object Catalog {
    const val series = "Riqueza y Orgullo del Perú"
    const val source = "https://www.bcrp.gob.pe/docs/sobre-el-bcrp/folleto/folleto-institucional-5.pdf"
    // Dates of circulation; distinct from the year engraved on an individual specimen.
    val dates = listOf(
        "24 de marzo de 2010", "22 de julio de 2010", "24 de noviembre de 2010",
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
    val coins = listOf(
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
}
