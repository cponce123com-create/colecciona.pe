package pe.colecciona.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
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
/** Un grupo con título. Los grupos de una sola fila pueden compartirla: [column] dice dónde empieza y [span] cuánto ocupa. */
internal data class PageGroup(val title: String, val note: String, val coins: List<PageCoin>, val column: Int = 0, val span: Int = AlbumPages.COLUMNS)
internal sealed interface AlbumPage {
    data class Cover(val name: String, val coins: List<Coin>, val owned: Set<String>, val spare: Int, val hero: String) : AlbumPage
    /** Cada elemento de [bands] ocupa el ancho de la hoja. */
    data class Sheet(val bands: List<List<PageGroup>>, val number: Int, val total: Int) : AlbumPage {
        /** Con pocas monedas se dibujan más grandes para aprovechar la hoja. */
        val columns: Int get() = if (bands.size == 1 && bands.single().size == 1 && bands.single().single().coins.size <= 9) 3 else AlbumPages.COLUMNS
    }
}

/** Reparte la colección en hojas verticales de 4:5, el formato que mejor se ve en el muro de Facebook. */
internal object AlbumPages {
    const val COLUMNS = 4
    const val WIDTH = 1080
    const val HEIGHT = 1350
    const val TITLE = 92f
    const val ROW = 250f
    /** Alto que queda entre el margen de arriba y el pie. */
    const val ROOM = 1194f
    private const val ROWS = 4

    private fun height(band: List<PageGroup>) = TITLE + ROW * band.maxOf { rows(it.coins.size) }
    fun rows(coins: Int) = (coins + COLUMNS - 1) / COLUMNS

    fun plan(counts: Map<String, Int>, silver: Boolean, parts: AlbumParts, name: String): List<AlbumPage> {
        val coins = Catalog.shown(silver); fun quantity(coin: Coin) = counts[coin.id] ?: 0
        val owned = coins.filter { quantity(it) > 0 }; val missing = coins.filter { quantity(it) == 0 }; val spare = coins.filter { quantity(it) > 1 }
        val sheets = ArrayList<List<List<PageGroup>>>()
        if (parts.catalog) {
            val groups = Catalog.shownSeries(silver).map { series ->
                val members = coins.filter { Catalog.seriesOf(it).id == series.id }
                PageGroup(shortTitle(series), "${members.count { quantity(it) > 0 }} de ${members.size}", members.map { PageCoin(it, quantity(it) > 0, quantity(it).takeIf { q -> q > 1 } ?: 0) })
            }
            sheets += pack(join(groups.flatMap(::split)))
        }
        if (parts.missing && missing.isNotEmpty()) sheets += pack(split(PageGroup("Busco estas", "${missing.size}", missing.map { PageCoin(it, false, 0, faded = false) })).map { listOf(it) })
        if (parts.spare && spare.isNotEmpty()) sheets += pack(split(PageGroup("Tengo para canjear", "${spare.sumOf { quantity(it) - 1 }}", spare.map { PageCoin(it, true, quantity(it) - 1) })).map { listOf(it) })
        val hero = (owned.firstOrNull { it.id == "esp-01" } ?: owned.firstOrNull() ?: coins.first()).id
        return listOf(AlbumPage.Cover(name.trim(), coins, owned.map { it.id }.toSet(), spare.sumOf { quantity(it) - 1 }, hero)) + sheets.mapIndexed { i, bands -> AlbumPage.Sheet(bands, i + 2, sheets.size + 1) }
    }

    /** Una serie larga sigue en la hoja siguiente. */
    private fun split(group: PageGroup): List<PageGroup> = group.coins.chunked(COLUMNS * ROWS).mapIndexed { i, part -> group.copy(title = if (i == 0) group.title else "${group.title}, sigue", coins = part) }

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

    /** La misma información en texto, para pegarla en la publicación. */
    fun text(counts: Map<String, Int>, silver: Boolean): String {
        val coins = Catalog.shown(silver); fun quantity(coin: Coin) = counts[coin.id] ?: 0
        val missing = coins.filter { quantity(it) == 0 }; val spare = coins.filter { quantity(it) > 1 }
        return buildString {
            append("Mi colección de monedas: tengo ${coins.size - missing.size} de ${coins.size} diseños.")
            if (missing.isNotEmpty()) append("\n\nBusco: ").append(missing.joinToString(", ") { it.name }).append('.')
            if (spare.isNotEmpty()) append("\n\nTengo para canjear: ").append(spare.joinToString(", ") { it.name + if (quantity(it) > 2) " (${quantity(it) - 1})" else "" }).append('.')
            append("\n\nHecho con Colecciona.pe")
        }
    }
}

/** Dibuja las hojas del álbum. Usar fuera del hilo principal. */
internal class AlbumPainter(private val context: Context) {
    private companion object {
        const val CLOTH = 0xFF5A0F22.toInt(); const val HOLLOW = 0xFF380714.toInt(); const val RIDGE = 0xFF7C2239.toInt()
        const val SOFT = 0xFFE6C3C5.toInt(); const val CORN = 0xFFFFC548.toInt(); const val INK = 0xFF33060F.toInt(); const val ALPACA = 0xFFF3EDE2.toInt()
        const val MARGIN = 56f
    }
    private val title: Typeface = context.resources.getFont(R.font.gabarito_800)
    private val bold: Typeface = context.resources.getFont(R.font.gabarito_700)
    private val plain: Typeface = context.resources.getFont(R.font.instrument_600)
    private val cloth: Bitmap = BitmapFactory.decodeResource(context.resources, R.drawable.pano)
    private val logo: Bitmap = BitmapFactory.decodeResource(context.resources, R.drawable.colecciona_logo)
    private val ghost = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    private fun letters(face: Typeface, size: Float, color: Int, align: Paint.Align = Paint.Align.LEFT) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = face; textSize = size; this.color = color; textAlign = align }

    fun paint(page: AlbumPage, scale: Float): Bitmap {
        val bitmap = Bitmap.createBitmap((AlbumPages.WIDTH * scale).toInt(), (AlbumPages.HEIGHT * scale).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap); canvas.drawColor(CLOTH); canvas.scale(scale, scale)
        canvas.drawRect(0f, 0f, AlbumPages.WIDTH.toFloat(), AlbumPages.HEIGHT.toFloat(), Paint().apply { shader = BitmapShader(cloth, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT) })
        when (page) { is AlbumPage.Cover -> cover(canvas, page); is AlbumPage.Sheet -> sheet(canvas, page) }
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

    private fun cover(canvas: Canvas, page: AlbumPage.Cover) {
        val w = AlbumPages.WIDTH.toFloat(); val cx = w / 2; val cy = 640f
        // Sello de agua: el escudo de la moneda, enorme y casi del color del paño.
        canvas.save(); canvas.rotate(-12f, cx, 900f); picture(canvas, CoinArt.reference(context, "escudo", CoinArt.Face.SHIELD), cx + 60, 900f, 1380f, alpha = 34, gray = true); canvas.restore()
        val heading = if (page.name.isEmpty()) "Mi álbum de monedas" else "Álbum de ${page.name}"
        canvas.drawText(heading, cx, 150f, fit(heading, letters(title, 92f, ALPACA, Paint.Align.CENTER), w - 2 * MARGIN))
        canvas.drawText("Monedas de un sol del Perú", cx, 208f, letters(plain, 34f, SOFT, Paint.Align.CENTER))
        // Una raya por diseño, encendida si ya está en la colección.
        page.coins.forEachIndexed { i, coin ->
            canvas.save(); canvas.rotate(360f * i / page.coins.size, cx, cy)
            canvas.drawLine(cx, cy - 372, cx, cy - 400, fill(if (coin.id in page.owned) CORN else RIDGE).apply { strokeWidth = min(13f, 1250f / page.coins.size); strokeCap = Paint.Cap.ROUND }); canvas.restore()
        }
        // Escarapela peruana plisada: rojo, blanco, rojo.
        shadow(canvas, cx, cy, 340f)
        pleats(canvas, cx, cy, 346f, 0xFFD91023.toInt(), 0xFFB50C1C.toInt()); pleats(canvas, cx, cy, 300f, 0xFFFBF8F1.toInt(), 0xFFDCD5C8.toInt()); pleats(canvas, cx, cy, 254f, 0xFFD91023.toInt(), 0xFFB50C1C.toInt())
        shadow(canvas, cx, cy, 208f); picture(canvas, CoinArt.load(context, page.hero), cx, cy, 428f)
        val count = letters(title, 170f, ALPACA); val number = "${page.owned.size}"
        canvas.drawText(number, MARGIN, 1206f, count)
        val right = MARGIN + count.measureText(number) + 20
        canvas.drawText("de ${page.coins.size}", right, 1146f, letters(plain, 38f, SOFT)); canvas.drawText("diseños", right, 1192f, letters(plain, 38f, SOFT))
        if (page.spare > 0) {
            canvas.drawText("${page.spare}", w - MARGIN, 1146f, letters(title, 92f, CORN, Paint.Align.RIGHT))
            canvas.drawText("para canjear", w - MARGIN, 1192f, letters(plain, 38f, SOFT, Paint.Align.RIGHT))
        }
        signature(canvas, "")
    }

    private fun pleats(canvas: Canvas, x: Float, y: Float, r: Float, light: Int, dark: Int) {
        val folds = 72; val box = RectF(x - r, y - r, x + r, y + r)
        canvas.drawCircle(x, y, r - 1, fill(dark))
        for (i in 0 until folds step 2) canvas.drawArc(box, 360f * i / folds, 360f / folds, true, fill(light))
        for (i in 0 until folds) { val a = 2 * PI.toFloat() * (i + .5f) / folds; canvas.drawCircle(x + cos(a) * (r - 4), y + sin(a) * (r - 4), PI.toFloat() * r / folds, fill(if (i % 2 == 0) light else dark)) }
    }

    private fun signature(canvas: Canvas, page: String) {
        val y = AlbumPages.HEIGHT - 52f; val r = 23f
        canvas.save(); canvas.clipPath(android.graphics.Path().apply { addCircle(MARGIN + r, y, r, android.graphics.Path.Direction.CW) }); picture(canvas, logo, MARGIN + r, y, r * 2); canvas.restore()
        canvas.drawText("Colecciona.pe", MARGIN + 2 * r + 14, y + 11, letters(bold, 32f, ALPACA))
        if (page.isNotEmpty()) canvas.drawText(page, AlbumPages.WIDTH - MARGIN, y + 10, letters(plain, 27f, SOFT, Paint.Align.RIGHT))
    }

    private fun sheet(canvas: Canvas, page: AlbumPage.Sheet) {
        val columns = page.columns; val grow = AlbumPages.COLUMNS / columns.toFloat(); val high = AlbumPages.ROW * grow
        fun lines(band: List<PageGroup>) = band.maxOf { (it.coins.size + columns - 1) / columns }
        val rows = page.bands.sumOf { lines(it) }; val used = page.bands.size * AlbumPages.TITLE + rows * high
        // El espacio que sobra se reparte entre las filas para que la hoja no quede vacía abajo.
        val air = min(34f, (AlbumPages.ROOM - used).coerceAtLeast(0f) / rows)
        var y = 60f; val cell = (AlbumPages.WIDTH - 2 * MARGIN) / columns
        for (band in page.bands) {
            for (group in band) {
                val span = if (columns == AlbumPages.COLUMNS) group.span else columns
                val left = MARGIN + group.column * cell; val right = left + span * cell - (if (group.column + span < columns) 26 else 0)
                val note = letters(bold, 34f, SOFT, Paint.Align.RIGHT); val noteWidth = note.measureText(group.note)
                val compact = span == 1
                if (!compact) canvas.drawText(group.note, right, y + 42, note)
                val head = fit(group.title, letters(bold, 46f, ALPACA), right - left - (if (compact) 0f else noteWidth + 24)); canvas.drawText(group.title, left, y + 42, head)
                val gap = 5f; val step = (right - left + gap) / group.coins.size.coerceAtLeast(1)
                group.coins.forEachIndexed { i, one -> canvas.drawRoundRect(RectF(left + i * step, y + 58, left + (i + 1) * step - gap, y + 70), 3f, 3f, fill(if (one.owned) CORN else RIDGE)) }
                group.coins.forEachIndexed { i, one -> coin(canvas, one, left + (i % columns + .5f) * cell, y + AlbumPages.TITLE + (i / columns) * (high + air) + 87 * grow, cell, grow) }
            }
            y += AlbumPages.TITLE + lines(band) * (high + air)
        }
        signature(canvas, "${page.number} de ${page.total}")
    }

    private fun coin(canvas: Canvas, one: PageCoin, x: Float, y: Float, cell: Float, grow: Float) {
        val r = 85f * grow
        canvas.drawCircle(x, y + 2, r, fill(RIDGE)); canvas.drawCircle(x, y, r, fill(HOLLOW))
        canvas.drawCircle(x, y, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(0f, y - r, 0f, y, 0x80000000.toInt(), 0, Shader.TileMode.CLAMP) })
        picture(canvas, CoinArt.load(context, one.coin.id), x, y, 2 * r - 10, alpha = if (one.faded) 84 else 255, gray = one.faded)
        if (one.badge > 0) {
            val text = letters(bold, 27f, INK, Paint.Align.CENTER); val label = "${one.badge}"; val half = maxOf(20f, text.measureText(label) / 2 + 12)
            val bx = x + r * .74f; val by = y + r * .74f
            canvas.drawRoundRect(RectF(bx - half, by - 20, bx + half, by + 20), 20f, 20f, fill(CORN)); canvas.drawText(label, bx, by + 9.5f, text)
        }
        val name = one.coin.name; val paint = letters(plain, 25f * (1 + (grow - 1) * .7f), if (one.faded) SOFT else ALPACA)
        val layout = StaticLayout.Builder.obtain(name, 0, name.length, paint, (cell - 14).toInt()).setAlignment(Layout.Alignment.ALIGN_CENTER).setMaxLines(2).setEllipsize(TextUtils.TruncateAt.END).setIncludePad(false).build()
        canvas.save(); canvas.translate(x - (cell - 14) / 2, y + r + 10); layout.draw(canvas); canvas.restore()
    }
}
