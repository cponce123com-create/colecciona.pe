package pe.colecciona.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Trae monedas nuevas sin reinstalar la app. Lee la rama `catalogo` del proyecto, que solo cambia cuando se
 * publica a propósito y después de pasar las pruebas; no envía ningún dato del usuario. Una copia de ese archivo viene dentro de la app y se usa la más nueva de las dos.
 */
internal object CatalogUpdates {
    private const val HOME = "https://raw.githubusercontent.com/cponce123com-create/colecciona.pe/catalogo/novedades/"
    private const val LIST = "novedades.json"
    private const val DAY = 24L * 60 * 60 * 1000
    private val coinId = Regex("[a-z]{3}-[0-9]{2,3}")
    private val fileName = Regex("[a-z0-9_-]{1,60}\\.(webp|bin)")
    private val digest = Regex("[a-f0-9]{64}")

    class Download(val name: String, val sha256: String)
    class News(val version: Int, val minApp: Long, val series: List<Catalog.Series>, val coins: List<Catalog.Late>, val specs: Map<String, CoinSpecs>, val images: Map<String, Download>, val model: Download?) {
        val files: List<Download> get() = images.values + listOfNotNull(model)
    }

    /** Cambia cuando entran monedas nuevas, para volver a componer las pantallas. */
    var edition by mutableIntStateOf(0); private set
    /** Aviso pendiente de mostrar; vive aquí porque un catálogo nuevo vuelve a armar las pantallas. */
    var notice by mutableStateOf<String?>(null)
    @Volatile private var current: News? = null
    @Volatile private var downloaded = false
    private val mutex = Mutex()

    private fun <T> JSONArray.map(read: (JSONObject) -> T): List<T> = (0 until length()).map { read(getJSONObject(it)) }
    private fun download(o: JSONObject?): Download? = o?.let { Download(it.getString("file").also { n -> require(fileName.matches(n)) { "Nombre de archivo inválido" } }, it.getString("sha256").also { h -> require(digest.matches(h)) { "Huella inválida" } }) }

    fun parse(text: String): News {
        require(text.length <= 500_000) { "Lista demasiado grande" }
        val root = JSONObject(text); val coins = root.getJSONArray("coins"); val images = LinkedHashMap<String, Download>(); val specs = JSONObject()
        val late = coins.map { o ->
            val id = o.getString("id"); require(coinId.matches(id)) { "Moneda inválida" }
            download(o.optJSONObject("image"))?.let { images[id] = it }
            o.optJSONObject("specs")?.let { specs.put(id, it) }
            val source = o.getString("source"); require(source.startsWith("https://")) { "Fuente inválida" }
            Catalog.Late(Coin(id, o.getString("name").trim().also { require(it.length in 1..90) }, o.optString("region", "Perú"), o.getInt("year").also { require(it in 1990..2100) }, o.getInt("number")), o.getString("date"), o.getString("description"), source)
        }
        val series = root.optJSONArray("series")?.map { o -> Catalog.Series(o.getString("id").also { require(it.length == 3) }, o.getString("title"), if (o.has("expected")) o.getInt("expected") else null) }.orEmpty()
        return News(root.getInt("version"), root.optLong("minApp", 1), series, late, CoinSpecs.parse(JSONObject().put("version", 1).put("coins", specs).toString()), images, download(root.optJSONObject("model")))
    }

    private fun folder(context: Context) = File(context.filesDir, "novedades")
    private fun asset(context: Context, name: String): ByteArray? = runCatching { context.assets.open("novedades/$name").use { it.readBytes() } }.getOrNull()
    private fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it.toInt() and 255) }
    private fun local(context: Context, file: Download): ByteArray? =
        listOfNotNull(File(folder(context), file.name).takeIf { it.isFile }?.readBytes(), asset(context, file.name)).firstOrNull { hash(it) == file.sha256 }

    /** Usa lo último que haya en el teléfono. Llamar una vez al abrir, fuera del hilo principal. */
    fun load(context: Context) {
        val own = runCatching { parse(asset(context, LIST)!!.toString(Charsets.UTF_8)) }.getOrNull()
        val saved = runCatching { parse(File(folder(context), LIST).readText()) }.getOrNull()?.takeIf { news -> news.files.all { local(context, it) != null } }
        downloaded = saved != null && saved.version > (own?.version ?: 0)
        install(if (downloaded) saved else own)
    }
    private fun install(news: News?) {
        current = news
        Catalog.install(news?.series.orEmpty(), news?.coins.orEmpty())
        CoinFacts.forget(); CoinScanner.forget()
    }
    fun specs(): Map<String, CoinSpecs> = current?.specs.orEmpty()
    fun image(context: Context, coinId: String): ByteArray? = current?.images?.get(coinId)?.let { local(context, it) }
    /** Modelo que ya reconoce las monedas nuevas, si se publicó uno. */
    fun model(context: Context): ByteArray? = current?.model?.let { local(context, it) }

    private fun fetch(name: String, limit: Int): ByteArray {
        val connection = URL(HOME + name).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 10_000; connection.readTimeout = 20_000; connection.useCaches = false
            check(connection.responseCode == 200) { "Respuesta ${connection.responseCode}" }
            val out = ByteArrayOutputStream()
            connection.inputStream.use { input -> val buffer = ByteArray(16_384); while (true) { val n = input.read(buffer); if (n < 0) break; out.write(buffer, 0, n); check(out.size() <= limit) { "Archivo demasiado grande" } } }
            return out.toByteArray()
        } finally { connection.disconnect() }
    }

    sealed interface Result { data object UpToDate : Result; data object NoConnection : Result; class Arrived(val names: List<String>) : Result }

    /** Una vez al día, o cuando el usuario lo pide con [force]. Si algo falla, se queda con lo que ya tenía. */
    suspend fun refresh(context: Context, force: Boolean, get: (String, Int) -> ByteArray = ::fetch): Result? = withContext(Dispatchers.IO) {
        mutex.withLock {
            val prefs = context.getSharedPreferences("catalog-updates", Context.MODE_PRIVATE)
            if (!force && System.currentTimeMillis() - prefs.getLong("checked", 0) in 0 until DAY) return@withLock null
            try {
                val bytes = get(LIST, 500_000); val news = parse(bytes.toString(Charsets.UTF_8))
                prefs.edit().putLong("checked", System.currentTimeMillis()).apply()
                // Una lista pensada para una app más nueva espera a que el usuario actualice.
                if (news.version <= (current?.version ?: 0) || news.minApp > AppInfo.code(context)) return@withLock Result.UpToDate
                val before = Catalog.coins.map { it.id }.toSet()
                val fresh = File(context.filesDir, "novedades-nuevo").apply { deleteRecursively(); check(mkdirs()) }
                for (file in news.files) {
                    val data = local(context, file) ?: get(file.name, 6_000_000)
                    check(hash(data) == file.sha256) { "El archivo ${file.name} llegó dañado" }
                    File(fresh, file.name).writeBytes(data)
                }
                // La lista va al final: si algo se corta antes, no se instala nada a medias.
                File(fresh, LIST).writeBytes(bytes)
                folder(context).deleteRecursively(); check(fresh.renameTo(folder(context))) { "No se pudo guardar" }
                downloaded = true; install(news); CoinArt.forget()
                Result.Arrived(Catalog.coins.filter { it.id !in before }.map { it.name }).also { Snapshot.withMutableSnapshot { notice = newsText(it); edition++ } }
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (_: Exception) { Result.NoConnection }
        }
    }
}

/** Datos técnicos de todas las monedas, incluidas las que llegaron por internet. */
internal object CoinFacts {
    @Volatile private var known: Map<String, CoinSpecs>? = null
    fun forget() { known = null }
    fun all(context: Context): Map<String, CoinSpecs> = known ?: (runCatching { context.assets.open("coin_specs.json").bufferedReader().use { CoinSpecs.parse(it.readText()) } }.getOrDefault(emptyMap()) + CatalogUpdates.specs()).also { known = it }
}

/** Moneda dibujada, para cuando aún no hay foto. */
internal object CoinBlank {
    fun draw(name: String, side: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888); val canvas = Canvas(bitmap); val c = side / 2f; val r = c * .972f
        canvas.drawCircle(c, c, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(0f, 0f, side.toFloat(), side.toFloat(), 0xFFFFF6DC.toInt(), 0xFF9C9078.toInt(), Shader.TileMode.CLAMP) })
        val edge = r * .9f; val octagon = Path().apply { for (k in 0 until 8) { val a = Math.PI / 8 + k * Math.PI / 4; val x = c + edge * Math.cos(a).toFloat(); val y = c + edge * Math.sin(a).toFloat(); if (k == 0) moveTo(x, y) else lineTo(x, y) }; close() }
        canvas.drawPath(octagon, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(side.toFloat(), 0f, 0f, side.toFloat(), 0xFFE3D9BF.toInt(), 0xFFB0A488.toInt(), Shader.TileMode.CLAMP) })
        canvas.drawPath(octagon, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = side * .012f; color = 0xFF7D725B.toInt() })
        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF5B523F.toInt(); textAlign = Paint.Align.CENTER; isFakeBoldText = true }
        val lines = ArrayList<String>(); for (word in name.split(' ')) if (lines.isNotEmpty() && lines.last().length + word.length < 12) lines[lines.lastIndex] = lines.last() + " " + word else lines += word
        val shown = lines.take(4); ink.textSize = side * .11f; val widest = shown.maxOfOrNull { ink.measureText(it) } ?: 1f; if (widest > r * 1.45f) ink.textSize *= r * 1.45f / widest
        shown.forEachIndexed { i, line -> canvas.drawText(line, c, c + (i - (shown.size - 1) / 2f) * ink.textSize * 1.15f + ink.textSize * .1f, ink) }
        ink.textSize = side * .085f; canvas.drawText("1 SOL", c, c + r * .7f, ink)
        return bitmap
    }
}
