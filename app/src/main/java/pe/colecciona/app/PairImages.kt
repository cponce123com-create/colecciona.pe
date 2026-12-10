package pe.colecciona.app

/** Reference plates show the coin reverse on the left and obverse on the right. */
internal object PairImages {
    data class Item(val resource: Int, val source: String)
    private const val constructor = "https://coleccionescheveres.blogspot.com/2025/02/constructores-de-la-republica-bicentenario-moneda-"
    private const val natural = "https://coleccionescheveres.blogspot.com/2025/01/recursos-naturales-del-peru-moneda-"
    private val images = mapOf(
        "rop-01" to Item(R.drawable.pair_rop_01, "https://coleccionescheveres.blogspot.com/2024/12/riqueza-y-orgullo-del-peru-moneda-tumi-de-oro.html"),
        "rop-02" to Item(R.drawable.pair_rop_02, "https://coleccionescheveres.blogspot.com/2024/12/riqueza-y-orgullo-del-peru-moneda-sarcofagos-de-karajia.html"),
        "rop-03" to Item(R.drawable.pair_rop_03, "https://coleccionescheveres.blogspot.com/2024/12/riqueza-y-orgullo-del-peru-moneda-estela-de-raimondi.html"),
        "rop-04" to Item(R.drawable.pair_rop_04, "https://coleccionescheveres.blogspot.com/2024/12/riqueza-y-orgullo-del-peru-moneda-chullpas-de-sillustani.html"),
        "rop-05" to Item(R.drawable.pair_rop_05, "https://coleccionescheveres.blogspot.com/2024/12/riqueza-y-orgullo-del-peru-moneda-monasterio-de-santa-catalina.html"),
        "rop-06" to Item(R.drawable.pair_rop_06, "https://coleccionescheveres.blogspot.com/2024/12/riqueza-y-orgullo-del-peru-moneda-machu-picchu.html"),
        "rop-07" to Item(R.drawable.pair_rop_07, "https://coleccionescheveres.blogspot.com/2024/12/riqueza-y-orgullo-del-peru-moneda-gran-pajaten.html"),
        "rop-08" to Item(R.drawable.pair_rop_08, "https://coleccionescheveres.blogspot.com/2024/12/riqueza-y-orgullo-del-peru-moneda-piedra-de-saywite.html"),
        "rop-09" to Item(R.drawable.pair_rop_09, "https://coleccionescheveres.blogspot.com/2024/12/riqueza-y-orgullo-del-peru-moneda-fortaleza-del-real-felipe.html"),
        "rop-10" to Item(R.drawable.pair_rop_10, "https://coleccionescheveres.blogspot.com/2024/12/riqueza-y-orgullo-del-peru-moneda-templo-del-sol-vilcashuaman.html"),
        "rop-11" to Item(R.drawable.pair_rop_11, "https://coleccionescheveres.blogspot.com/2024/12/riqueza-y-orgullo-del-peru-moneda-kuntur-wasi.html"),
        "rop-12" to Item(R.drawable.pair_rop_12, "https://coleccionescheveres.blogspot.com/2025/01/riqueza-y-orgullo-del-peru-moneda-templo-inca-huaytara.html"),
        "rop-13" to Item(R.drawable.pair_rop_13, "https://coleccionescheveres.blogspot.com/2025/01/riqueza-y-orgullo-del-peru-moneda-templo-de-kotosh.html"),
        "rop-14" to Item(R.drawable.pair_rop_14, "https://coleccionescheveres.blogspot.com/2025/01/riqueza-y-orgullo-del-peru-moneda-arte-textil-paracas.html"),
        "rop-15" to Item(R.drawable.pair_rop_15, "https://coleccionescheveres.blogspot.com/2025/01/riqueza-y-orgullo-del-peru-moneda-tunanmarca.html"),
        "rop-16" to Item(R.drawable.pair_rop_16, "https://coleccionescheveres.blogspot.com/2025/01/riqueza-y-orgullo-del-peru-moneda-ciudad-sagrada-de-caral.html"),
        "rop-17" to Item(R.drawable.pair_rop_17, "https://coleccionescheveres.blogspot.com/2025/01/riqueza-y-orgullo-del-peru-moneda-huaca-de-la-luna.html"),
        "rop-18" to Item(R.drawable.pair_rop_18, "https://coleccionescheveres.blogspot.com/2025/01/riqueza-y-orgullo-del-peru-moneda-antiguo-hotel-palace.html"),
        "rop-19" to Item(R.drawable.pair_rop_19, "https://coleccionescheveres.blogspot.com/2025/01/riqueza-y-orgullo-del-peru-moneda-catedral-de-lima.html"),
        "rop-20" to Item(R.drawable.pair_rop_20, "https://coleccionescheveres.blogspot.com/2025/01/riqueza-y-orgullo-del-peru-moneda-petroglifos-de-pusharo.html"),
        "rop-21" to Item(R.drawable.pair_rop_21, "https://coleccionescheveres.blogspot.com/2025/01/riqueza-y-orgullo-del-peru-moneda-arquitectura-moqueguana.html"),
        "rop-22" to Item(R.drawable.pair_rop_22, "https://coleccionescheveres.blogspot.com/2025/01/riqueza-y-orgullo-del-peru-moneda-sitio-arqueologico-de-huarautambo.html"),
        "rop-23" to Item(R.drawable.pair_rop_23, "https://coleccionescheveres.blogspot.com/2025/01/riqueza-y-orgullo-del-peru-moneda-ceramica-vicus.html"),
        "rop-24" to Item(R.drawable.pair_rop_24, "https://coleccionescheveres.blogspot.com/2025/01/riqueza-y-orgullo-del-peru-moneda-cabeza-de-vaca.html"),
        "rop-25" to Item(R.drawable.pair_rop_25, "https://coleccionescheveres.blogspot.com/2025/01/riqueza-y-orgullo-del-peru-moneda-ceramica-shipibo-konibo.html"),
        "rop-26" to Item(R.drawable.pair_rop_26, "https://coleccionescheveres.blogspot.com/2025/01/riqueza-y-orgullo-del-peru-moneda-arco-parabolico-de-tacna.html"),
        "con-01" to Item(R.drawable.pair_con_01, constructor + "juan-pablo-viscardo-y-guzman.html"),
        "con-02" to Item(R.drawable.pair_con_02, constructor + "hipolito-unanue-y-pavon.html"),
        "con-03" to Item(R.drawable.pair_con_03, constructor + "toribio-rodriguez-de-mendoza.html"),
        "con-04" to Item(R.drawable.pair_con_04, constructor + "manuel-lorenzo-de-vidaurre.html"),
        "con-05" to Item(R.drawable.pair_con_05, constructor + "jose-baquijano-y-carrillo.html"),
        "con-06" to Item(R.drawable.pair_con_06, constructor + "jose-faustino-sanchez-carrion.html"),
        "con-07" to Item(R.drawable.pair_con_07, constructor + "francisco-xavier-de-luna-pizarro.html"),
        "con-08" to Item(R.drawable.pair_con_08, constructor + "jose-de-la-mar-y-cortazar.html"),
        "con-09" to Item(R.drawable.pair_con_09, constructor + "jose-manuel-valdes.html"),
        "rec-01" to Item(R.drawable.pair_rec_01, natural + "de-la-quinua.html"),
        "rec-02" to Item(R.drawable.pair_rec_02, natural + "de-la-anchoveta.html"),
        "rec-03" to Item(R.drawable.pair_rec_03, natural + "del-cacao.html"),
        "cer-01" to Item(R.drawable.pair_cer_01, "https://coleccionescheveres.blogspot.com/2025/02/ceramica-precolombina-peruana-moneda-periodo-formativo.html"),
        "cer-02" to Item(R.drawable.pair_cer_02, "https://coleccionescheveres.blogspot.com/2025/02/ceramica-precolombina-peruana-moneda-cultura-mochica.html"),
        "cer-03" to Item(R.drawable.pair_cer_03, "https://coleccionescheveres.blogspot.com/2025/07/ceramica-precolombina-peruana-moneda-cultura-vicus.html"),
        "cer-04" to Item(R.drawable.pair_cer_04, "https://coleccionescheveres.blogspot.com/2025/12/ceramica-precolombina-peruana-moneda-cultura-nasca.html"),
        "cer-05" to Item(R.drawable.pair_cer_05, "https://coleccionescheveres.blogspot.com/2026/06/ceramica-precolombina-peruana-moneda-cultura-recuay.html")
    )
    fun get(coin: Coin): Item? = images[coin.id]
}
