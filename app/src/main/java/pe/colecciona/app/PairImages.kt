package pe.colecciona.app

/** Reference plates show the coin reverse on the left and obverse on the right. */
internal object PairImages {
    data class Item(val resource: Int, val source: String)
    private const val constructor = "https://coleccionescheveres.blogspot.com/2025/02/constructores-de-la-republica-bicentenario-moneda-"
    private const val natural = "https://coleccionescheveres.blogspot.com/2025/01/recursos-naturales-del-peru-moneda-"
    private val images = mapOf(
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
