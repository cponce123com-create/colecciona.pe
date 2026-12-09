package pe.colecciona.app

/** IDs are stable: they are also the foreign keys of the local collection. */
data class Coin(val id: String, val name: String, val region: String, val year: Int, val number: Int)

object Catalog {
    const val series = "Riqueza y Orgullo del Perú"
    const val source = "https://www.bcrp.gob.pe/docs/sobre-el-bcrp/folleto/folleto-institucional-5.pdf"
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
        Coin("rop-22", "Huarautambo", "Pasco", 2016, 22),
        Coin("rop-23", "Cerámica Vicús", "Piura", 2016, 23),
        Coin("rop-24", "Cabeza de Vaca", "Tumbes", 2016, 24),
        Coin("rop-25", "Cerámica Shipibo-Konibo", "Ucayali", 2016, 25),
        Coin("rop-26", "Arco Parabólico", "Tacna", 2016, 26)
    )
}
