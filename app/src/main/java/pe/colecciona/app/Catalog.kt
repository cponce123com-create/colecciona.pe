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
    private val firstSeries = listOf(
        Series("rop", "Riqueza y Orgullo del Perú", 26),
        Series("rec", "Recursos Naturales del Perú", 3),
        Series("fau", "Fauna Silvestre Amenazada del Perú", 10),
        Series("con", "Constructores de la República", 9),
        Series("muj", "La Mujer en el Proceso de Independencia", 3),
        Series("cer", "Cerámica Precolombina Peruana", 11),
        Series("esp", "Conmemorativas de un sol"),
        Series("bic", "Bicentenario: monedas de plata", 9),
        Series("pla", "Otras conmemorativas de plata")
    )
    private fun entries(prefix: String, names: List<Pair<String, Int>>) = names.mapIndexed { i, (name, year) -> Coin("$prefix-${(i + 1).toString().padStart(2, '0')}", name, "Perú", year, i + 1) }
    private val firstCoins = heritageCoins + entries("rec", listOf("La Quinua" to 2013, "La Anchoveta" to 2013, "El Cacao" to 2013)) +
        entries("fau", listOf("Oso Andino de Anteojos" to 2017, "Cocodrilo de Tumbes" to 2017, "Cóndor Andino" to 2017, "Tapir Andino" to 2018, "Pava Aliblanca" to 2018, "Jaguar" to 2018, "Suri" to 2018, "Mono Choro Cola Amarilla" to 2019, "Gato Andino" to 2019, "Rana Gigante del Titicaca" to 2019)) +
        entries("con", listOf("Juan Pablo Viscardo y Guzmán" to 2020, "Hipólito Unanue y Pavón" to 2021, "Toribio Rodríguez de Mendoza" to 2021, "Manuel Lorenzo de Vidaurre" to 2022, "José Baquíjano y Carrillo" to 2022, "José Faustino Sánchez Carrión" to 2022, "Francisco Xavier de Luna Pizarro" to 2023, "José de la Mar y Cortázar" to 2023, "José Manuel Valdés" to 2023)) +
        entries("muj", listOf("Heroínas Toledo" to 2020, "Brígida Silva de Ochoa" to 2020, "María Parado de Bellido" to 2020)) +
        entries("cer", listOf("Período Formativo" to 2024, "Cultura Mochica" to 2024, "Cultura Vicús" to 2025, "Cultura Nasca" to 2025, "Cultura Recuay" to 2026)) +
        entries("esp", listOf("Casa Nacional de Moneda" to 2015)) +
        entries("bic", listOf("Proclamación de la Independencia del Perú" to 2021, "Ejército del Perú" to 2021, "Ministerio de Relaciones Exteriores" to 2021, "Biblioteca Nacional del Perú" to 2021, "Marina de Guerra del Perú" to 2021, "Congreso de la República" to 2022, "Batalla de Junín" to 2024, "Corte Suprema de Justicia" to 2024, "Batalla de Ayacucho" to 2024)) +
        entries("pla", listOf("Centenario del Banco Central de Reserva del Perú" to 2022, "Bicentenario del nacimiento de Antonio Raimondi" to 2024, "Centenario de la reincorporación de Tarata" to 2025, "Bicentenario del Diario Oficial El Peruano" to 2025, "Bicentenario del Colegio Nacional de Ciencias del Cusco" to 2025, "Bicentenario de relaciones diplomáticas Perú y Estados Unidos" to 2026, "450 años de la primera moneda acuñada en Lima" to 2018, "Centenario de la Fuerza Aérea del Perú" to 2019, "Centenario del fallecimiento de Ricardo Palma" to 2019, "Centenario de la Escuela Nacional de Bellas Artes" to 2018))
    fun seriesOf(coin: Coin): Series = seriesList.first { it.id == coin.id.substringBefore('-') }
    fun issueDate(coin: Coin): String = edition.late[coin.id]?.date ?: if (coin.id.startsWith("rop-")) dates[coin.number - 1] else when (coin.id) {
        "rec-01", "rec-02", "rec-03" -> "24 de julio de 2013"
        "fau-01" -> "19 de julio de 2017"; "fau-08" -> "27 de marzo de 2019"; "fau-09" -> "3 de julio de 2019"
        "pla-07" -> "20 de noviembre de 2018"; "pla-08" -> "29 de enero de 2019"; "pla-09" -> "9 de octubre de 2019"; "pla-10" -> "4 de julio de 2018"
        "cer-01" -> "17 de octubre de 2024"; "cer-02" -> "19 de diciembre de 2024"
        "cer-03" -> "16 de julio de 2025"; "cer-04" -> "4 de diciembre de 2025"; "cer-05" -> "18 de junio de 2026"
        "bic-01" -> "27 de julio de 2021"; "bic-02" -> "18 de agosto de 2021"; "bic-03" -> "11 de agosto de 2021"; "bic-04" -> "14 de octubre de 2021"; "bic-05" -> "2 de junio de 2021"; "bic-06" -> "21 de septiembre de 2022"; "bic-07" -> "31 de julio de 2024"; "bic-08" -> "31 de octubre de 2024"; "bic-09" -> "5 de diciembre de 2024";
        "esp-01" -> "20 de agosto de 2015"
        "muj-01", "muj-02", "muj-03" -> "30 de diciembre de 2020";
        "con-01" -> "9 de octubre de 2020"; "con-02" -> "19 de mayo de 2021"; "con-03" -> "10 de noviembre de 2021"; "con-04" -> "4 de mayo de 2022"; "con-05", "con-06" -> "21 de diciembre de 2022"; "con-07" -> "10 de mayo de 2023"; "con-08" -> "19 de septiembre de 2023"; "con-09" -> "13 de diciembre de 2023"; "pla-01" -> "9 de marzo de 2022"; "pla-02" -> "18 de septiembre de 2024"; "pla-03" -> "14 de agosto de 2025"; "pla-04" -> "16 de octubre de 2025"; "pla-05" -> "16 de diciembre de 2025"; "pla-06" -> "30 de abril de 2026"; else -> if (coin.year > 0) "${coin.year} · fecha exacta por verificar" else "Fecha por verificar"
    }
    fun isSilver(coinId: String): Boolean = coinId.startsWith("bic-") || coinId.startsWith("pla-")
    fun isSilver(coin: Coin): Boolean = isSilver(coin.id)

    /** Moneda que llegó por internet, después de publicada la app. */
    data class Late(val coin: Coin, val date: String, val description: String, val source: String)
    private class Edition(val coins: List<Coin>, val series: List<Series>, val late: Map<String, Late>) {
        val common = coins.filterNot { isSilver(it.id) }
        val byId = coins.associateBy { it.id }
    }
    @Volatile private var edition = Edition(firstCoins, firstSeries, emptyMap())
    val coins: List<Coin> get() = edition.coins
    val seriesList: List<Series> get() = edition.series
    /** Suma novedades al catálogo que trae la app; las que ya existen no se cambian. */
    fun install(series: List<Series>, late: List<Late>) {
        val allSeries = firstSeries + series.filter { new -> firstSeries.none { it.id == new.id } }
        val known = firstCoins.map { it.id }.toSet()
        val fresh = late.filter { it.coin.id !in known && allSeries.any { s -> s.id == it.coin.id.substringBefore('-') } }.distinctBy { it.coin.id }
        val order = allSeries.withIndex().associate { it.value.id to it.index }
        edition = Edition((firstCoins + fresh.map { it.coin }).sortedBy { order.getValue(it.id.substringBefore('-')) }, allSeries, fresh.associateBy { it.coin.id })
    }
    /** Lo que ve el usuario: las de plata solo aparecen si las activó. */
    fun shown(silver: Boolean): List<Coin> = if (silver) edition.coins else edition.common
    fun shownSeries(silver: Boolean): List<Series> = seriesList.filter { series -> shown(silver).any { seriesOf(it).id == series.id } }
    fun find(coinId: String?): Coin? = edition.byId[coinId]
    fun sourceOf(coin: Coin): String = edition.late[coin.id]?.source ?: when (coin.id) {
        "esp-01" -> "https://busquedas.elperuano.pe/dispositivo/NL/1276388-1"
        "fau-01" -> "https://www.bcrp.gob.pe/docs/Transparencia/Notas-Informativas/2017/nota-informativa-2017-07-19.pdf"
        "fau-08" -> "https://www.bcrp.gob.pe/docs/Transparencia/Normas-Legales/Circulares/2019/circular-008-2019-bcrp.pdf"
        "fau-09" -> "https://www.bcrp.gob.pe/docs/Transparencia/Normas-Legales/Circulares/2019/circular-015-2019-bcrp.pdf"
        "bic-04" -> "https://www.bcrp.gob.pe/docs/Transparencia/Normas-Legales/Circulares/2021/circular-0030-2021-bcrp.pdf"
        "bic-05" -> "https://www.bcrp.gob.pe/docs/Transparencia/Normas-Legales/Circulares/2021/circular-0013-2021-bcrp.pdf"
        "cer-02" -> "https://www.bcrp.gob.pe/docs/Transparencia/Normas-Legales/Circulares/2024/circular-0032-2024-bcrp.pdf"
        "pla-07" -> "https://www.bcrp.gob.pe/docs/Transparencia/Normas-Legales/Circulares/2018/circular-036-2018-bcrp.pdf"
        "pla-08" -> "https://www.bcrp.gob.pe/docs/Transparencia/Normas-Legales/Circulares/2019/circular-002-2019-bcrp.pdf"
        "pla-09" -> "https://www.bcrp.gob.pe/docs/Transparencia/Normas-Legales/Circulares/2019/circular-025-2019-bcrp.pdf"
        "pla-10" -> "https://www.bcrp.gob.pe/docs/Transparencia/Normas-Legales/Circulares/2018/circular-026-2018-bcrp.pdf"
        "rec-01", "rec-02", "rec-03" -> "https://www.bcrp.gob.pe/docs/Transparencia/Normas-Legales/Circulares/2013/circular-029-2013-bcrp.pdf"
        "cer-01" -> "https://www.bcrp.gob.pe/docs/Billetes-Monedas/Monedas-de-Coleccion/cpp/cpp-01-periodo-formativo-afiche.pdf"
        "cer-03" -> "https://www.bcrp.gob.pe/docs/Transparencia/Normas-Legales/Circulares/2025/circular-0012-2025-bcrp.pdf"
        "cer-04" -> "https://www.bcrp.gob.pe/docs/Billetes-Monedas/Monedas-de-Coleccion/cpp/cpp-04-cultura-nasca-afiche.pdf"
        "bic-01" -> "https://www.bcrp.gob.pe/docs/Transparencia/Normas-Legales/Circulares/2021/circular-0018-2021-bcrp.pdf"
        "muj-01", "muj-02", "muj-03" -> "https://www.bcrp.gob.pe/docs/Transparencia/Normas-Legales/Circulares/2020/circular-0037-2020-bcrp.pdf"
        "con-01" -> "https://www.bcrp.gob.pe/docs/Billetes-Monedas/Monedas-de-Coleccion/bicentenario-2021/bicentenario-1-jpvg-afiche.pdf"
        "con-02" -> "https://www.bcrp.gob.pe/docs/Billetes-Monedas/Monedas-de-Coleccion/bicentenario-2021/bicentenario-2-huyp-afiche.pdf"
        "con-03" -> "https://www.bcrp.gob.pe/docs/Billetes-Monedas/Monedas-de-Coleccion/bicentenario-2021/bicentenario-3-trdm.pdf"
        "con-04" -> "https://www.bcrp.gob.pe/docs/Billetes-Monedas/Monedas-de-Coleccion/bicentenario-2021/bicentenario-4-mldv-afiche.pdf"
        "con-05" -> "https://www.bcrp.gob.pe/docs/Billetes-Monedas/Monedas-de-Coleccion/bicentenario-2021/bicentenario-5-jbyc.pdf"
        "con-06" -> "https://www.bcrp.gob.pe/docs/Billetes-Monedas/Monedas-de-Coleccion/bicentenario-2021/bicentenario-6-jfsc.pdf"
        "con-07" -> "https://www.bcrp.gob.pe/docs/Billetes-Monedas/Monedas-de-Coleccion/bicentenario-2021/bicentenario-7-fxlp.pdf"
        "con-08" -> "https://www.bcrp.gob.pe/docs/Transparencia/Notas-Informativas/2023/nota-informativa-2023-09-19.pdf"
        "con-09" -> "https://www.bcrp.gob.pe/docs/Billetes-Monedas/Monedas-de-Coleccion/bicentenario-2021/bicentenario-9-jmv.pdf"
        "pla-01" -> "https://www.bcrp.gob.pe/docs/Transparencia/Normas-Legales/Circulares/2022/circular-0007-2022-bcrp.pdf"
        "pla-02" -> "https://www.bcrp.gob.pe/docs/Transparencia/Notas-Informativas/2024/nota-informativa-2024-09-18.pdf"
        "pla-03" -> "https://www.bcrp.gob.pe/docs/Transparencia/Notas-Informativas/2025/nota-informativa-2025-08-14-1.pdf"
        "pla-04" -> "https://www.bcrp.gob.pe/docs/Transparencia/Notas-Informativas/2025/nota-informativa-2025-10-16.pdf"
        "pla-05" -> "https://www.bcrp.gob.pe/docs/Transparencia/Normas-Legales/Circulares/2025/circular-0024-2025-bcrp.pdf"
        "pla-06" -> "https://www.bcrp.gob.pe/docs/Transparencia/Notas-Informativas/2026/nota-informativa-2026-04-30.pdf"
        else -> if (coin.id.startsWith("bic-")) "https://www.bcrp.gob.pe/docs/Publicaciones/Revista-Moneda/moneda-200/moneda-200.pdf" else source
    }
    fun description(coin: Coin): String = edition.late[coin.id]?.description ?: if (coin.id.startsWith("rop-")) descriptions[coin.number - 1] else when (coin.id) {
        "esp-01" -> "Conmemora los 450 años de la Casa Nacional de Moneda de Lima, creada en 1565. El reverso muestra su patio interior, con la pileta, y la fachada del edificio principal."
        "pla-07" -> "Conmemora los 450 años de la primera moneda acuñada en la Casa de Moneda de Lima. El reverso reproduce esa pieza histórica y el año 1568."
        "pla-08" -> "Conmemora los 100 años de la Fuerza Aérea del Perú. Su reverso muestra el avión North American NA-50 vinculado al capitán José Abelardo Quiñones."
        "pla-09" -> "Recuerda el centenario del fallecimiento del escritor Ricardo Palma. El reverso muestra su rostro, nombre y años de nacimiento y fallecimiento."
        "pla-10" -> "Conmemora los 100 años de la Escuela Nacional Superior Autónoma de Bellas Artes del Perú. El reverso representa el frontis de la escuela."
        "cer-02" -> "La moneda muestra un huaco retrato, una expresión representativa del arte de la cultura Mochica."
        "bic-04" -> "Conmemora el bicentenario de la Biblioteca Nacional del Perú. En el reverso aparece la portada de su antiguo edificio."
        "fau-08" -> "El reverso muestra al mono choro cola amarilla posado en un tronco; la especie habita principalmente bosques montanos de San Martín y Amazonas."
        "fau-09" -> "El reverso muestra al gato andino, felino amenazado que habita zonas rocosas de los Andes peruanos."
        "cer-01" -> "El reverso representa una vasija de tradición Chavín del período formativo, con rostro felínico y asa decorada. La pieza fue recuperada por Julio C. Tello."
        "cer-03" -> "El reverso presenta un ceramio Vicús en forma de pato crestado, con cuerpo globular, asa puente y decoración de líneas onduladas."
        "cer-04" -> "La moneda representa una pieza de cerámica Nasca, tradición de la costa sur reconocida por su variedad de formas y su policromía."
        "muj-01" -> "Cleofé Ramos de Toledo y sus hijas María e Higinia participaron en la defensa de Concepción, en la sierra central, durante la Independencia. La moneda presenta a las tres heroínas."
        "muj-02" -> "Brígida Silva de Ochoa colaboró con la causa independentista compartiendo información con los patriotas en Lima. Su retrato aparece en el reverso de esta moneda."
        "muj-03" -> "María Parado de Bellido colaboró con las montoneras independentistas en Ayacucho. Fue ejecutada en 1822 tras negarse a revelar información sobre los patriotas."
        "con-01" -> "Juan Pablo Viscardo y Guzmán (1748–1798) fue un jesuita e ideólogo de la emancipación. Desde el exilio escribió la Carta a los españoles americanos, que influyó en el pensamiento independentista. En la moneda aparecen su retrato, una pluma y un papel."
        "con-02" -> "Hipólito Unanue y Pavón (1755–1833) fue médico y promotor de la ciencia. Dirigió el Mercurio Peruano, impulsó la enseñanza médica y, tras la independencia, ocupó responsabilidades de gobierno y presidió la Asamblea Constituyente."
        "con-03" -> "Toribio Rodríguez de Mendoza (1750–1825), sacerdote y educador nacido en Chachapoyas, promovió reformas educativas como rector del Convictorio de San Carlos. Firmó el Acta de Independencia y participó en el primer Congreso Constituyente."
        "con-04" -> "Manuel Lorenzo de Vidaurre (1773–1841) fue jurista y escritor. Participó en la organización del Estado republicano y fue el primer presidente de la Corte Suprema de Justicia del Perú."
        "con-05" -> "José Baquíjano y Carrillo (1751–1817) fue un jurista e intelectual ilustrado. Presidió la Sociedad de Amantes del País, vinculada a la difusión del Mercurio Peruano."
        "con-06" -> "José Faustino Sánchez Carrión (1787–1825), conocido como el Solitario de Sayán, defendió el sistema republicano y participó en la organización política de la naciente república."
        "con-07" -> "Francisco Xavier de Luna Pizarro (1780–1855) fue sacerdote y político. Participó en los primeros congresos y en la construcción de las instituciones republicanas; posteriormente fue arzobispo de Lima."
        "con-08" -> "José de la Mar y Cortázar (1776–1830) fue militar y estadista. Participó en la campaña de independencia y ejerció la presidencia del Perú en los primeros años de la República."
        "con-09" -> "José Manuel Valdés (1767–1843) fue médico afroperuano. Superó las restricciones educativas del sistema de castas, obtuvo grados de medicina en San Marcos y contribuyó a la medicina y a la vida pública de los primeros años republicanos."
        "pla-01" -> "Conmemora el centenario del BCRP. El reverso muestra el segundo local histórico del banco, actual sede del Museo Central."
        "pla-02" -> "Recuerda el bicentenario del nacimiento de Antonio Raimondi. El reverso presenta su retrato, su firma y una frase vinculada a su visita a San Ramón, Chanchamayo."
        "pla-03" -> "Conmemora la reincorporación de Tarata al Perú. El reverso representa la plaza, la iglesia de San Benedicto y la andenería de la zona."
        "pla-04" -> "Celebra los 200 años del Diario Oficial El Peruano. El reverso representa un linotipo y una tableta digital, alusivos a la evolución del diario."
        "pla-05" -> "Conmemora los 200 años de la fundación republicana del Colegio Nacional de Ciencias del Cusco; el reverso muestra la fachada y el escudo del colegio."
        "pla-06" -> "Celebra los 200 años de relaciones diplomáticas entre Perú y Estados Unidos. El reverso muestra Machu Picchu y la Torre de la Libertad de Miami."
        "rec-01" -> "La quinua es un grano andino cultivado desde hace miles de años, sobre todo en el altiplano. Destaca por la calidad de sus proteínas."
        "rec-02" -> "La anchoveta es un pez pequeño que vive en grandes cardúmenes en el mar frío del Perú. Sostiene una de las pesquerías más grandes del mundo."
        "rec-03" -> "El cacao es un árbol originario de la Amazonía. De las semillas de su fruto se hace el chocolate."
        "fau-01" -> "El oso andino es el único oso que vive en Sudamérica. Se le llama de anteojos por las manchas claras que rodean sus ojos."
        "fau-02" -> "El cocodrilo de Tumbes vive en los manglares y ríos del extremo norte del Perú. Es el mismo cocodrilo americano que habita otras costas tropicales del continente."
        "fau-03" -> "El cóndor andino es una de las aves voladoras más grandes del mundo: sus alas abiertas superan los tres metros. Se alimenta de animales muertos y así ayuda a limpiar su entorno."
        "fau-04" -> "El tapir andino vive en los bosques de neblina y páramos del norte del Perú. Su pelaje grueso lo protege del frío de la montaña."
        "fau-05" -> "La pava aliblanca vive únicamente en los bosques secos del noroeste del Perú. Se la creía extinta hasta que fue redescubierta en 1977."
        "fau-06" -> "El jaguar es el felino más grande de América. En el Perú vive en los bosques de la Amazonía."
        "fau-07" -> "El suri es un ave grande que no vuela, pero corre muy rápido. En el Perú habita las zonas altas del sur, en Puno, Moquegua y Tacna."
        "fau-10" -> "La rana gigante del Titicaca pasa toda su vida en el agua. Respira sobre todo por la piel, llena de pliegues que le ayudan a tomar oxígeno."
        "cer-05" -> "La cultura Recuay se desarrolló en la sierra de Áncash. Es conocida por su cerámica de arcilla blanca con figuras modeladas de personas y animales."
        else -> "Moneda conmemorativa de plata alusiva a: ${coin.name}. Fue emitida por el BCRP para coleccionistas."
    }
}
