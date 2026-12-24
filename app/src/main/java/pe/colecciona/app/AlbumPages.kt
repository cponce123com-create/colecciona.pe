package pe.colecciona.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Qué hojas lleva el álbum que se comparte, además de la carátula. */
internal data class AlbumParts(val catalog: Boolean = true, val missing: Boolean = true, val spare: Boolean = true)

/** Una moneda en una hoja. [badge] es el número de la esquina; 0 no muestra ninguno. [faded] la deja como un hueco por llenar. */
internal data class PageCoin(val coin: Coin, val owned: Boolean, val badge: Int, val faded: Boolean = !owned)
/**
 * Un grupo con título. Los grupos de una sola fila pueden compartirla: [column] dice dónde empieza y [span] cuánto ocupa.
 * [dress] elige los colores: el código de la serie, o los de canje. Con [invite] el título va enorme y con una frase debajo.
 */
internal data class PageGroup(val title: String, val note: String, val coins: List<PageCoin>, val column: Int = 0, val span: Int = AlbumPages.COLUMNS, val dress: String = "", val complete: Boolean = false, val invite: String = "")
internal sealed interface AlbumPage {
    data class Cover(val name: String, val coins: List<Coin>, val owned: Set<String>, val totals: Totals, val hero: String) : AlbumPage
    /** Afiche para presumir una serie terminada. */
    data class Poster(val series: Catalog.Series, val coins: List<Coin>, val name: String) : AlbumPage
    /** Cada elemento de [bands] ocupa el ancho de la hoja. */
    data class Sheet(val bands: List<List<PageGroup>>, val number: Int, val total: Int) : AlbumPage
}

/** Reparte la colección en hojas verticales de 4:5, el formato que mejor se ve en el muro de Facebook. */
internal object AlbumPages {
    const val COLUMNS = 4
    const val WIDTH = 1080
    const val HEIGHT = 1350
    const val TITLE = 128f
    /** Alto del título en las hojas de canje, que llevan una invitación. */
    const val BIG_TITLE = 340f
    const val ROW = 262f
    /** Alto que queda entre la franja de arriba y el pie. */
    const val ROOM = 1194f
    private const val ROWS = 4
    const val WANTED = "busco"; const val TRADE = "canje"

    fun title(band: List<PageGroup>) = if (band.any { it.invite.isNotEmpty() }) BIG_TITLE else TITLE
    private fun height(band: List<PageGroup>) = title(band) + ROW * band.maxOf { rows(it.coins.size) }
    fun rows(coins: Int) = (coins + COLUMNS - 1) / COLUMNS

    fun plan(counts: Map<String, Int>, silver: Boolean, parts: AlbumParts, name: String, facts: Map<String, CoinSpecs> = emptyMap()): List<AlbumPage> {
        val coins = Catalog.shown(silver); fun quantity(coin: Coin) = counts[coin.id] ?: 0
        val owned = coins.filter { quantity(it) > 0 }; val missing = coins.filter { quantity(it) == 0 }; val spare = coins.filter { quantity(it) > 1 }
        val sheets = ArrayList<List<List<PageGroup>>>()
        if (parts.catalog) {
            val groups = Catalog.shownSeries(silver).map { series ->
                val members = coins.filter { Catalog.seriesOf(it).id == series.id }
                PageGroup(shortTitle(series), "${members.count { quantity(it) > 0 }} de ${members.size}", members.map { PageCoin(it, quantity(it) > 0, quantity(it).takeIf { q -> q > 1 } ?: 0) }, dress = series.id, complete = members.size >= 3 && members.all { quantity(it) > 0 } && !Completed.upToDateOnly(series, members.size))
            }
            sheets += pack(join(groups.flatMap(::split)))
        }
        if (parts.missing && missing.isNotEmpty()) sheets += exchange(PageGroup("Busco estas", "${missing.size}", missing.map { PageCoin(it, false, 0, faded = false) }, dress = WANTED, invite = "¿Tienes alguna repetida? Escríbeme y canjeamos."))
        if (parts.spare && spare.isNotEmpty()) sheets += exchange(PageGroup("Para canjear", "${spare.sumOf { quantity(it) - 1 }}", spare.map { PageCoin(it, true, quantity(it) - 1) }, dress = TRADE, invite = "Estas las tengo repetidas. ¿Te falta alguna?"))
        val hero = (owned.firstOrNull { it.id == "esp-01" } ?: owned.firstOrNull() ?: coins.first()).id
        return listOf(AlbumPage.Cover(name.trim(), coins, owned.map { it.id }.toSet(), Totals.of(counts, silver, facts), hero)) + sheets.mapIndexed { i, bands -> AlbumPage.Sheet(bands, i + 2, sheets.size + 1) }
    }

    /** Una serie larga sigue en la hoja siguiente. */
    private fun split(group: PageGroup): List<PageGroup> = group.coins.chunked(COLUMNS * ROWS).mapIndexed { i, part -> group.copy(title = if (i == 0) group.title else "${group.title}, sigue", coins = part) }

    /** La primera hoja lleva el título grande y menos monedas; las demás se llenan. */
    private fun exchange(group: PageGroup): List<List<List<PageGroup>>> {
        val first = group.copy(coins = group.coins.take(COLUMNS * (ROWS - 1)))
        return listOf(listOf(listOf(first))) + group.coins.drop(first.coins.size).chunked(COLUMNS * ROWS).map { listOf(listOf(group.copy(title = "${group.title}, sigue", coins = it, invite = ""))) }
    }

    /** Junta en una misma fila los grupos chicos que caben lado a lado. */
    private fun join(groups: List<PageGroup>): List<List<PageGroup>> {
        val bands = ArrayList<MutableList<PageGroup>>()
        for (group in groups) {
            val used = { band: List<PageGroup> -> band.sumOf { it.coins.size } }
            val home = if (group.coins.size < COLUMNS) bands.firstOrNull { band -> band.all { it.coins.size < COLUMNS } && used(band) + group.coins.size <= COLUMNS } else null
            if (home == null) bands += mutableListOf(group)
            else {
                val at = used(home); val last = home.lastIndex
                home[last] = home[last].copy(span = home[last].coins.size); home += group.copy(column = at, span = COLUMNS - at)
            }
        }
        return bands
    }

    /** Pone cada banda en la primera hoja donde quepa. */
    private fun pack(bands: List<List<PageGroup>>): List<List<List<PageGroup>>> {
        val sheets = ArrayList<MutableList<List<PageGroup>>>()
        for (band in bands) (sheets.firstOrNull { sheet -> sheet.sumOf { height(it).toDouble() } + height(band) <= ROOM } ?: mutableListOf<List<PageGroup>>().also { sheets += it }) += band
        return sheets
    }

    /** Cómo se dibuja una franja: [grow] agranda las monedas y [height] incluye el título. */
    class Lay(val columns: Int, val grow: Float, val height: Float) { fun rows(coins: Int) = (coins + columns - 1) / columns }
    /** Reparte el alto de la hoja: donde hay pocas monedas y sobra sitio, se dibujan más grandes. */
    fun layout(bands: List<List<PageGroup>>): List<Lay> {
        var free = ROOM - bands.sumOf { height(it).toDouble() }.toFloat()
        val lays = bands.map { band ->
            val n = band.maxOf { it.coins.size }; val title = title(band); val own = height(band) - title; val invited = band.any { it.invite.isNotEmpty() }
            val options = when { band.size > 1 || n > 9 -> emptyList(); invited && n == 1 -> listOf(1); n <= 2 -> listOf(2, 3); n <= 4 && bands.size == 1 -> listOf(2, 3); else -> listOf(3) }
            val best = options.mapNotNull { columns ->
                val rows = (n + columns - 1) / columns; val grow = minOf(COLUMNS / columns.toFloat(), (own + free) / (rows * ROW)); if (grow > 1.05f) Lay(columns, grow, title + rows * ROW * grow) else null
            }.maxByOrNull { it.grow } ?: Lay(COLUMNS, 1f, title + own)
            free -= best.height - title - own; best
        }
        return lays.map { Lay(it.columns, it.grow, it.height + free.coerceAtLeast(0f) / lays.size) }
    }

    /** La misma información en texto, para pegarla en la publicación. */
    fun text(counts: Map<String, Int>, silver: Boolean, facts: Map<String, CoinSpecs> = emptyMap()): String {
        val coins = Catalog.shown(silver); fun quantity(coin: Coin) = counts[coin.id] ?: 0
        val missing = coins.filter { quantity(it) == 0 }; val spare = coins.filter { quantity(it) > 1 }
        return buildString {
            append("Mi colección de monedas: tengo ${coins.size - missing.size} de ${coins.size} diseños.")
            val all = Totals.of(counts, silver, facts); if (all.coins > 0) append(" En total son ${all.coins} ${if (all.coins == 1) "moneda" else "monedas"} y pesan ${Totals.weightText(all.grams)}.")
            if (missing.isNotEmpty()) append("\n\nBusco: ").append(missing.joinToString(", ") { it.name }).append('.')
            if (spare.isNotEmpty()) append("\n\nTengo para canjear: ").append(spare.joinToString(", ") { it.name + if (quantity(it) > 2) " (${quantity(it) - 1})" else "" }).append('.')
            append("\n\nHecho con Colecciona.pe")
        }
    }
}

/** Los colores de una franja del álbum. */
internal class Dress(val base: Int, val hollow: Int, val rim: Int, val text: Int = 0xFFF3EDE2.toInt(), val soft: Int = 0xFFF0D9CF.toInt(), val accent: Int = 0xFFFFC548.toInt(), val onAccent: Int = 0xFF33060F.toInt()) {
    companion object {
        private val GRANA = Dress(0xFF6B1228.toInt(), 0xFF3F0816.toInt(), 0xFF9C3A54.toInt())
        private val all = mapOf(
            "rop" to GRANA,
            "rec" to Dress(0xFF54520F.toInt(), 0xFF312F05.toInt(), 0xFF8B8834.toInt()),
            "fau" to Dress(0xFF14493A.toInt(), 0xFF092B21.toInt(), 0xFF3F8370.toInt()),
            "con" to Dress(0xFF1D3263.toInt(), 0xFF0E1B3B.toInt(), 0xFF4B659F.toInt()),
            "muj" to Dress(0xFF55235F.toInt(), 0xFF321038.toInt(), 0xFF8D5599.toInt()),
            "cer" to Dress(0xFF86391A.toInt(), 0xFF521F0B.toInt(), 0xFFC27148.toInt()),
            "bic" to Dress(0xFF3B434F.toInt(), 0xFF21262E.toInt(), 0xFF75808F.toInt()),
            "pla" to Dress(0xFF3B434F.toInt(), 0xFF21262E.toInt(), 0xFF75808F.toInt()),
            AlbumPages.WANTED to Dress(0xFFB50E20.toInt(), 0xFF6E0612.toInt(), 0xFFE2606C.toInt(), soft = 0xFFFFE3DF.toInt()),
            AlbumPages.TRADE to Dress(0xFFFFC548.toInt(), 0xFFCB8F16.toInt(), 0xFFA8700A.toInt(), text = 0xFF33060F.toInt(), soft = 0xFF5F2A0C.toInt(), accent = 0xFFB50E20.toInt(), onAccent = 0xFFF3EDE2.toInt()),
        )
        fun of(key: String): Dress = all[key] ?: GRANA
    }
}

/** Dibuja las hojas del álbum. Usar fuera del hilo principal. */
internal class AlbumPainter(private val context: Context) {
    private companion object {
        const val HOLLOW = 0xFF2B0510.toInt(); const val CORN = 0xFFFFC548.toInt(); const val ALPACA = 0xFFF3EDE2.toInt(); const val SOFT = 0xFFE6C3C5.toInt()
        const val MARGIN = 56f; const val W = AlbumPages.WIDTH.toFloat(); const val H = AlbumPages.HEIGHT.toFloat()
        const val TOP = 42f; const val FOOT = TOP + AlbumPages.ROOM
    }
    private val title: Typeface = context.resources.getFont(R.font.gabarito_800)
    private val bold: Typeface = context.resources.getFont(R.font.gabarito_700)
    private val plain: Typeface = context.resources.getFont(R.font.instrument_600)
    private val cloth: Bitmap = BitmapFactory.decodeResource(context.resources, R.drawable.pano)
    private val logo: Bitmap = BitmapFactory.decodeResource(context.resources, R.drawable.colecciona_logo)
    private val ghost = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
    /** La trama del paño, en grises y aclarada, para tejer cualquier color. */
    private val weave = Paint().apply {
        shader = BitmapShader(cloth, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT); alpha = 190
        colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f); postConcat(ColorMatrix(floatArrayOf(3.2f, 0f, 0f, 0f, 0f, 0f, 3.2f, 0f, 0f, 0f, 0f, 0f, 3.2f, 0f, 0f, 0f, 0f, 0f, 1f, 0f))) })
        xfermode = PorterDuffXfermode(PorterDuff.Mode.OVERLAY)
    }
    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    private fun letters(face: Typeface, size: Float, color: Int, align: Paint.Align = Paint.Align.LEFT) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = face; textSize = size; this.color = color; textAlign = align }
    private fun faint(color: Int, alpha: Int) = (color and 0xFFFFFF) or (alpha shl 24)

    fun paint(page: AlbumPage, scale: Float): Bitmap {
        val bitmap = Bitmap.createBitmap((AlbumPages.WIDTH * scale).toInt(), (AlbumPages.HEIGHT * scale).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap); canvas.scale(scale, scale)
        when (page) { is AlbumPage.Cover -> cover(canvas, page); is AlbumPage.Sheet -> sheet(canvas, page); is AlbumPage.Poster -> poster(canvas, page) }
        return bitmap
    }

    private fun picture(canvas: Canvas, bitmap: Bitmap?, x: Float, y: Float, side: Float, alpha: Int = 255, gray: Boolean = false) {
        if (bitmap == null) return
        canvas.drawBitmap(bitmap, null, RectF(x - side / 2, y - side / 2, x + side / 2, y + side / 2), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { this.alpha = alpha; if (gray) colorFilter = ghost })
    }
    private fun shadow(canvas: Canvas, x: Float, y: Float, r: Float) {
        val reach = r * 1.12f; val cy = y + r * .07f
        canvas.drawCircle(x, cy, reach, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = RadialGradient(x, cy, reach, intArrayOf(0x73000000, 0x73000000, 0), floatArrayOf(0f, .84f, 1f), Shader.TileMode.CLAMP) })
    }
    /** Achica el texto si no entra en [width]. */
    private fun fit(text: String, paint: TextPaint, width: Float): TextPaint { val w = paint.measureText(text); if (w > width) paint.textSize *= width / w; return paint }
    private fun woven(canvas: Canvas, color: Int, box: RectF) { canvas.drawRect(box, Paint().apply { this.color = color }); canvas.drawRect(box, weave) }

    /** Franja tejida con rombos escalonados, como las de las mantas andinas. */
    private fun strip(canvas: Canvas, y: Float, height: Float, dress: Dress) {
        val rows = 7; val period = 14; val cells = Math.round(W / (height / rows) / period).coerceAtLeast(1) * period; val wide = W / cells; val tall = height / rows
        val threads = intArrayOf(CORN, CORN, HOLLOW, ALPACA, HOLLOW, 0xFFD8263A.toInt(), HOLLOW, CORN, HOLLOW, dress.rim, dress.rim)
        val paint = Paint()
        for (row in 0 until rows) for (column in 0 until cells) {
            val away = Math.abs((column % period) + .5f - period / 2f).toInt() + Math.abs(row - rows / 2)
            paint.color = threads[away.coerceAtMost(threads.lastIndex)]
            canvas.drawRect(column * wide, y + row * tall, (column + 1) * wide + .4f, y + (row + 1) * tall + .4f, paint)
        }
        canvas.drawRect(0f, y - 4, W, y, fill(HOLLOW)); canvas.drawRect(0f, y + height, W, y + height + 4, fill(HOLLOW))
    }
    private fun rays(canvas: Canvas, x: Float, y: Float, color: Int, strength: Float = 1f) {
        val far = 1500f; val n = 40; val box = RectF(x - far, y - far, x + far, y + far)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = RadialGradient(x, y, 1000f, intArrayOf(faint(color, (210 * strength).toInt()), faint(color, (70 * strength).toInt())), null, Shader.TileMode.CLAMP) }
        for (i in 0 until n) canvas.drawArc(box, 360f * i / n - 90 - 90f / n, 180f / n, true, paint)
    }

    private fun cover(canvas: Canvas, page: AlbumPage.Cover) {
        val cx = W / 2; val cy = 632f; val dress = Dress.of("rop"); val all = RectF(0f, 0f, W, H)
        woven(canvas, dress.base, all); rays(canvas, cx, cy, 0xFF8F1D38.toInt())
        // Sello de agua: el escudo de la moneda, enorme y casi del color del paño.
        canvas.save(); canvas.rotate(-12f, cx, cy); picture(canvas, CoinArt.reference(context, "escudo", CoinArt.Face.SHIELD), cx, cy, 1240f, alpha = 40, gray = true); canvas.restore()
        strip(canvas, 0f, 56f, dress)
        val heading = if (page.name.isEmpty()) "Mi álbum de monedas" else "Álbum de ${page.name}"
        canvas.drawText(heading, cx, 172f, fit(heading, letters(title, 104f, ALPACA, Paint.Align.CENTER), W - 2 * MARGIN))
        canvas.drawText("Monedas de un sol del Perú", cx, 230f, letters(plain, 38f, CORN, Paint.Align.CENTER))
        // Una corona con monedas de todas las series que ya tiene.
        val mine = page.coins.filter { it.id in page.owned && it.id != page.hero }; val n = 14
        val crown = if (mine.size <= n) mine else List(n) { mine[it * mine.size / n] }
        for (i in 0 until n) {
            val a = 2 * PI.toFloat() * i / n - PI.toFloat() / 2; val x = cx + cos(a) * 302; val y = cy + sin(a) * 302
            if (i < crown.size) { shadow(canvas, x, y, 65f); picture(canvas, CoinArt.load(context, crown[i].id), x, y, 134f) } else hole(canvas, x, y, 62f, dress)
        }
        // Escarapela peruana plisada: rojo, blanco, rojo.
        shadow(canvas, cx, cy, 246f)
        pleats(canvas, cx, cy, 250f, 0xFFD91023.toInt(), 0xFFB50C1C.toInt()); pleats(canvas, cx, cy, 218f, 0xFFFBF8F1.toInt(), 0xFFDCD5C8.toInt()); pleats(canvas, cx, cy, 186f, 0xFFD91023.toInt(), 0xFFB50C1C.toInt())
        shadow(canvas, cx, cy, 152f); picture(canvas, CoinArt.load(context, page.hero), cx, cy, 314f)
        // Una raya por diseño, encendida si ya está en la colección.
        bar(canvas, page.coins.map { it.id in page.owned }, MARGIN, W - MARGIN, 1022f, 24f, dress)
        val t = page.totals; val heavy = t.grams >= 999.5
        val facts = listOf("${t.owned}" to "de ${t.designs} diseños", "${t.coins}" to if (t.coins == 1) "moneda" else "monedas", (if (heavy) Totals.weightText(t.grams).removeSuffix(" kg") else Totals.weightText(t.grams).removeSuffix(" g")) to if (heavy) "kilos de peso" else "gramos de peso") + if (t.spare > 0) listOf("${t.spare}" to "para canjear") else emptyList()
        val cell = (W - 2 * MARGIN) / facts.size; val number = letters(title, 100f, ALPACA, Paint.Align.CENTER); val label = letters(plain, 31f, SOFT, Paint.Align.CENTER)
        val widest = facts.maxOf { number.measureText(it.first) }; if (widest > cell - 24) number.textSize *= (cell - 24) / widest
        facts.forEachIndexed { i, (value, name) -> val x = MARGIN + (i + .5f) * cell; number.color = if (i == 0) CORN else ALPACA; canvas.drawText(value, x, 1150f, number); canvas.drawText(name, x, 1196f, label) }
        foot(canvas, "", dress)
    }

    private fun poster(canvas: Canvas, page: AlbumPage.Poster) {
        val cx = W / 2; val dress = Dress.of(page.series.id); val side = 830f; val cy = 706f
        woven(canvas, dress.base, RectF(0f, 0f, W, H)); rays(canvas, cx, cy, dress.rim); strip(canvas, 0f, 56f, dress)
        val heading = if (Completed.upToDateOnly(page.series, page.coins.size)) "¡Al día con la serie!" else "¡Serie completa!"
        canvas.drawText(heading, cx, 178f, fit(heading, letters(title, 122f, CORN, Paint.Align.CENTER), W - 2 * MARGIN))
        val name = shortTitle(page.series); canvas.drawText(name, cx, 246f, fit(name, letters(bold, 54f, ALPACA, Paint.Align.CENTER), W - 2 * MARGIN))
        Bouquet.of(page.coins.size).forEachIndexed { i, spot ->
            val x = cx + (spot.x - .5f) * side; val y = cy + (spot.y - .5f) * side; val size = spot.size * side
            shadow(canvas, x, y, size / 2); picture(canvas, CoinArt.load(context, page.coins[i].id), x, y, size * 1.02f)
        }
        val line = "${page.coins.size} de ${page.coins.size} monedas" + if (page.name.isBlank()) "" else " en el álbum de ${page.name.trim()}"
        canvas.drawText(line, cx, 1192f, fit(line, letters(plain, 42f, ALPACA, Paint.Align.CENTER), W - 2 * MARGIN))
        foot(canvas, "", dress)
    }

    private fun pleats(canvas: Canvas, x: Float, y: Float, r: Float, light: Int, dark: Int) {
        val folds = 72; val box = RectF(x - r, y - r, x + r, y + r)
        canvas.drawCircle(x, y, r - 1, fill(dark))
        for (i in 0 until folds step 2) canvas.drawArc(box, 360f * i / folds, 360f / folds, true, fill(light))
        for (i in 0 until folds) { val a = 2 * PI.toFloat() * (i + .5f) / folds; canvas.drawCircle(x + cos(a) * (r - 4), y + sin(a) * (r - 4), PI.toFloat() * r / folds, fill(if (i % 2 == 0) light else dark)) }
    }

    private fun foot(canvas: Canvas, page: String, dress: Dress) {
        canvas.drawRect(0f, FOOT, W, H, fill(HOLLOW)); strip(canvas, FOOT, 28f, dress)
        val y = H - 42f; val r = 25f
        canvas.save(); canvas.clipPath(Path().apply { addCircle(MARGIN + r, y, r, Path.Direction.CW) }); picture(canvas, logo, MARGIN + r, y, r * 2); canvas.restore()
        canvas.drawText("Colecciona.pe", MARGIN + 2 * r + 14, y + 12, letters(bold, 36f, ALPACA))
        if (page.isNotEmpty()) canvas.drawText(page, W - MARGIN, y + 10, letters(plain, 29f, SOFT, Paint.Align.RIGHT))
    }

    private fun bar(canvas: Canvas, on: List<Boolean>, left: Float, right: Float, y: Float, height: Float, dress: Dress) {
        val gap = if (on.size > 30) 4f else 6f; val step = (right - left + gap) / on.size.coerceAtLeast(1)
        on.forEachIndexed { i, lit -> canvas.drawRoundRect(RectF(left + i * step, y, left + (i + 1) * step - gap, y + height), 3f, 3f, fill(if (lit) dress.accent else dress.hollow)) }
    }

    private fun sheet(canvas: Canvas, page: AlbumPage.Sheet) {
        val lays = AlbumPages.layout(page.bands); var y = TOP
        page.bands.forEachIndexed { index, band ->
            val lay = lays[index]; val columns = lay.columns; val grow = lay.grow; val high = AlbumPages.ROW * grow; val cell = (W - 2 * MARGIN) / columns
            val head = AlbumPages.title(band); val rows = lay.rows(band.maxOf { it.coins.size }); val bottom = if (index == page.bands.lastIndex) FOOT else y + lay.height
            // El espacio que sobra se reparte entre las filas y lo demás centra las monedas en su franja.
            val left0 = bottom - y - head - rows * high; val air = (left0 / rows).coerceIn(0f, 64f); val spare = ((left0 - air * (rows - 1)) / 2).coerceAtLeast(0f)
            for (group in band) {
                val dress = Dress.of(group.dress); val span = if (columns == AlbumPages.COLUMNS) group.span else columns
                val left = MARGIN + group.column * cell; val end = group.column + span; val right = left + span * cell - (if (end < columns) 24 else 0)
                val panel = RectF(if (group.column == 0) 0f else left - 12, y, if (end >= columns) W else left + span * cell - 12, bottom)
                woven(canvas, dress.base, panel); if (group.invite.isNotEmpty()) rays(canvas, W / 2, y + 760, dress.rim, .5f)
                if (group.invite.isNotEmpty()) {
                    val count = letters(title, 150f, dress.accent, Paint.Align.RIGHT); val wide = count.measureText(group.note)
                    canvas.drawText(group.title, MARGIN, y + 170, fit(group.title, letters(title, 122f, dress.text), W - 2 * MARGIN - wide - 40)); canvas.drawText(group.note, W - MARGIN, y + 176, count)
                    canvas.drawText(group.invite, MARGIN, y + 244, fit(group.invite, letters(plain, 42f, dress.text), W - 2 * MARGIN))
                } else {
                    val compact = span == 1; val base = y + 82; var room = right - left
                    if (!compact) {
                        val note = letters(title, 46f, if (group.complete) dress.onAccent else dress.accent, Paint.Align.RIGHT); val label = if (group.complete) "¡Completa!" else group.note; val wide = note.measureText(label)
                        if (group.complete) canvas.drawRoundRect(RectF(right - wide - 40, base - 44, right, base + 14), 29f, 29f, fill(dress.accent))
                        canvas.drawText(label, right - (if (group.complete) 20 else 0), base, note); room -= wide + if (group.complete) 64 else 24
                    }
                    canvas.drawText(group.title, left, base, fit(group.title, letters(title, 52f, dress.text), room))
                    bar(canvas, group.coins.map { it.owned || group.dress == AlbumPages.WANTED }, left, right, y + 98, 12f, dress)
                }
                group.coins.forEachIndexed { i, one ->
                    // La última fila va centrada cuando la franja es de un solo grupo.
                    val inRow = if (band.size == 1) min(columns, group.coins.size - i / columns * columns) else columns
                    coin(canvas, one, left + (i % columns + .5f + (columns - inRow) / 2f) * cell, y + head + spare + (i / columns) * (high + air) + 80 * grow, cell, grow, dress)
                }
            }
            strip(canvas, if (index == 0) 0f else y - 11, if (index == 0) TOP else 22f, Dress.of(band.first().dress))
            y = bottom
        }
        foot(canvas, "${page.number} de ${page.total}", Dress.of(page.bands.last().first().dress))
    }

    /** El sitio vacío de una moneda que aún falta. */
    private fun hole(canvas: Canvas, x: Float, y: Float, r: Float, dress: Dress) {
        canvas.drawCircle(x, y, r, fill(dress.hollow))
        canvas.drawCircle(x, y, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(0f, y - r, 0f, y, 0x80000000.toInt(), 0, Shader.TileMode.CLAMP) })
        canvas.drawCircle(x, y, r - 2, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 4f; color = dress.rim; pathEffect = DashPathEffect(floatArrayOf(r * .16f, r * .12f), 0f) })
    }

    private fun coin(canvas: Canvas, one: PageCoin, x: Float, y: Float, cell: Float, grow: Float, dress: Dress) {
        val r = 79f * grow
        if (one.faded) { hole(canvas, x, y, r, dress); picture(canvas, CoinArt.load(context, one.coin.id), x, y, 2 * r - 14 * grow, alpha = 92, gray = true) }
        else { shadow(canvas, x, y, r); picture(canvas, CoinArt.load(context, one.coin.id), x, y, 2 * r + 4) }
        if (one.badge > 0) {
            val size = min(grow, 1.5f); val text = letters(title, 31f * size, dress.onAccent, Paint.Align.CENTER); val label = "×${one.badge}"; val half = maxOf(25f * size, text.measureText(label) / 2 + 13 * size); val h = 23f * size
            val bx = x + r * .72f; val by = y + r * .72f
            canvas.drawRoundRect(RectF(bx - half - 4, by - h - 4, bx + half + 4, by + h + 4), h + 4, h + 4, fill(dress.base)); canvas.drawRoundRect(RectF(bx - half, by - h, bx + half, by + h), h, h, fill(dress.accent)); canvas.drawText(label, bx, by + 11f * size, text)
        }
        val letter = min(1 + (grow - 1) * .7f, 1.8f); val wide = cell - 14
        fun words(text: String, paint: TextPaint, lines: Int, top: Float): Float {
            if (lines == 1) fit(text, paint, wide - 2)
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, wide.toInt()).setAlignment(Layout.Alignment.ALIGN_CENTER).setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END).setIncludePad(false).build()
            canvas.save(); canvas.translate(x - wide / 2, top); layout.draw(canvas); canvas.restore(); return top + layout.height
        }
        val next = words(one.coin.name, letters(plain, 25f * letter, if (one.faded) dress.soft else dress.text), 2, y + r + 9)
        words(placeAndYear(one.coin), letters(plain, 20f * letter, dress.soft), 1, next + 1)
    }
}
