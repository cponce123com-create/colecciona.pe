package pe.colecciona.app

/** De dónde sale la imagen de cada moneda del catálogo; se muestra en su ficha. */
internal object ImageCredits {
    class Credit(val name: String, val source: String)
    private const val BLOG = "https://coleccionescheveres.blogspot.com/"
    private val blog = mapOf(
        "rop-01" to "2024/12/riqueza-y-orgullo-del-peru-moneda-tumi-de-oro.html",
        "rop-02" to "2024/12/riqueza-y-orgullo-del-peru-moneda-sarcofagos-de-karajia.html",
        "rop-03" to "2024/12/riqueza-y-orgullo-del-peru-moneda-estela-de-raimondi.html",
        "rop-04" to "2024/12/riqueza-y-orgullo-del-peru-moneda-chullpas-de-sillustani.html",
        "rop-05" to "2024/12/riqueza-y-orgullo-del-peru-moneda-monasterio-de-santa-catalina.html",
        "rop-06" to "2024/12/riqueza-y-orgullo-del-peru-moneda-machu-picchu.html",
        "rop-07" to "2024/12/riqueza-y-orgullo-del-peru-moneda-gran-pajaten.html",
        "rop-08" to "2024/12/riqueza-y-orgullo-del-peru-moneda-piedra-de-saywite.html",
        "rop-09" to "2024/12/riqueza-y-orgullo-del-peru-moneda-fortaleza-del-real-felipe.html",
        "rop-10" to "2024/12/riqueza-y-orgullo-del-peru-moneda-templo-del-sol-vilcashuaman.html",
        "rop-11" to "2024/12/riqueza-y-orgullo-del-peru-moneda-kuntur-wasi.html",
        "rop-12" to "2025/01/riqueza-y-orgullo-del-peru-moneda-templo-inca-huaytara.html",
        "rop-13" to "2025/01/riqueza-y-orgullo-del-peru-moneda-templo-de-kotosh.html",
        "rop-14" to "2025/01/riqueza-y-orgullo-del-peru-moneda-arte-textil-paracas.html",
        "rop-15" to "2025/01/riqueza-y-orgullo-del-peru-moneda-tunanmarca.html",
        "rop-16" to "2025/01/riqueza-y-orgullo-del-peru-moneda-ciudad-sagrada-de-caral.html",
        "rop-17" to "2025/01/riqueza-y-orgullo-del-peru-moneda-huaca-de-la-luna.html",
        "rop-18" to "2025/01/riqueza-y-orgullo-del-peru-moneda-antiguo-hotel-palace.html",
        "rop-19" to "2025/01/riqueza-y-orgullo-del-peru-moneda-catedral-de-lima.html",
        "rop-20" to "2025/01/riqueza-y-orgullo-del-peru-moneda-petroglifos-de-pusharo.html",
        "rop-21" to "2025/01/riqueza-y-orgullo-del-peru-moneda-arquitectura-moqueguana.html",
        "rop-22" to "2025/01/riqueza-y-orgullo-del-peru-moneda-sitio-arqueologico-de-huarautambo.html",
        "rop-23" to "2025/01/riqueza-y-orgullo-del-peru-moneda-ceramica-vicus.html",
        "rop-24" to "2025/01/riqueza-y-orgullo-del-peru-moneda-cabeza-de-vaca.html",
        "rop-25" to "2025/01/riqueza-y-orgullo-del-peru-moneda-ceramica-shipibo-konibo.html",
        "rop-26" to "2025/01/riqueza-y-orgullo-del-peru-moneda-arco-parabolico-de-tacna.html",
        "con-01" to "2025/02/constructores-de-la-republica-bicentenario-moneda-juan-pablo-viscardo-y-guzman.html",
        "con-02" to "2025/02/constructores-de-la-republica-bicentenario-moneda-hipolito-unanue-y-pavon.html",
        "con-03" to "2025/02/constructores-de-la-republica-bicentenario-moneda-toribio-rodriguez-de-mendoza.html",
        "con-04" to "2025/02/constructores-de-la-republica-bicentenario-moneda-manuel-lorenzo-de-vidaurre.html",
        "con-05" to "2025/02/constructores-de-la-republica-bicentenario-moneda-jose-baquijano-y-carrillo.html",
        "con-06" to "2025/02/constructores-de-la-republica-bicentenario-moneda-jose-faustino-sanchez-carrion.html",
        "con-07" to "2025/02/constructores-de-la-republica-bicentenario-moneda-francisco-xavier-de-luna-pizarro.html",
        "con-08" to "2025/02/constructores-de-la-republica-bicentenario-moneda-jose-de-la-mar-y-cortazar.html",
        "con-09" to "2025/02/constructores-de-la-republica-bicentenario-moneda-jose-manuel-valdes.html",
        "rec-01" to "2025/01/recursos-naturales-del-peru-moneda-de-la-quinua.html",
        "rec-02" to "2025/01/recursos-naturales-del-peru-moneda-de-la-anchoveta.html",
        "rec-03" to "2025/01/recursos-naturales-del-peru-moneda-del-cacao.html",
        "cer-01" to "2025/02/ceramica-precolombina-peruana-moneda-periodo-formativo.html",
        "cer-02" to "2025/02/ceramica-precolombina-peruana-moneda-cultura-mochica.html",
        "cer-03" to "2025/07/ceramica-precolombina-peruana-moneda-cultura-vicus.html",
        "cer-04" to "2025/12/ceramica-precolombina-peruana-moneda-cultura-nasca.html",
        "cer-05" to "2026/06/ceramica-precolombina-peruana-moneda-cultura-recuay.html",
    )
    private val medals = Credit("Medallas del Perú", "https://www.medallasdelperu.com/monedas-conmemorativas.html")
    private val fauna = Credit("Colecciones chéveres", BLOG + "2019/12/numismatica-2010-2019-pe.html")
    private val women = Credit("Banco Central de Reserva del Perú", "https://x.com/bcrpoficial/status/1344146216528056327")
    private val mint = Credit("foto propia de Colecciona.pe", "https://busquedas.elperuano.pe/dispositivo/NL/1276388-1")

    fun of(coin: Coin): Credit? = when {
        Catalog.isSilver(coin) -> medals
        coin.id == "esp-01" -> mint
        else -> when (coin.id.substringBefore('-')) { "fau" -> fauna; "muj" -> women; else -> blog[coin.id]?.let { Credit("Colecciones chéveres", BLOG + it) } }
    }
}
