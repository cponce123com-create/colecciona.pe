package pe.colecciona.app

/** Rectangles in the 1200 × 1175 source sheet; ordered by the catalogue. */
internal object FaunaImages {
    data class Box(val x: Int, val y: Int, val side: Int)
    val boxes = listOf(
        Box(54, 124, 252), Box(337, 126, 252), Box(615, 126, 252), Box(890, 126, 252),
        Box(68, 449, 252), Box(350, 449, 252), Box(622, 449, 252), Box(894, 449, 252),
        Box(336, 758, 252), Box(622, 758, 252)
    )
    const val source = "https://coleccionescheveres.blogspot.com/2019/12/numismatica-2010-2019-pe.html"
    fun box(coin: Coin): Box? = if (coin.id.startsWith("fau-")) boxes.getOrNull(coin.number - 1) else null
}
