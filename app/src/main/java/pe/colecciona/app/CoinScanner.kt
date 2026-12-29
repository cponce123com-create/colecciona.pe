package pe.colecciona.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Rect
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import kotlin.math.roundToInt

/** Une el reconocedor con Android. Todo ocurre en el teléfono; llamar fuera del hilo principal. */
internal object CoinScanner {
    data class Found(val bounds: Rect, val ranking: List<CoinCandidate>, val verdict: CoinVerdict) {
        /** Hasta tres diseños para elegir; nunca incluye la cara del escudo. */
        val options: List<Coin> get() = ranking.asSequence().filter { it.coinId != CoinClassifier.SHIELD }.take(3).mapNotNull { c -> Catalog.coins.firstOrNull { it.id == c.coinId } }.toList()
        val sureId: String? get() = if (verdict == CoinVerdict.SURE) ranking.first().coinId else null
    }

    private const val MODEL = "coin_model.bin"
    private const val PHOTOS_PER_COIN = 5
    @Volatile private var base: CoinClassifier? = null
    /** Las lecciones solo valen para el modelo con que se calcularon. */
    @Volatile private var modelTag = ""
    private class Personal(val revision: Long, val classifier: CoinClassifier)
    @Volatile private var personal: Personal? = null

    private fun baseModel(context: Context): CoinClassifier = base ?: synchronized(this) {
        base ?: run {
            // Un modelo descargado que esta versión no sepa leer se ignora y se usa el que trae la app.
            val (bytes, model) = CatalogUpdates.model(context)?.let { late -> runCatching { late to CoinClassifier.read(late.inputStream()) }.getOrNull() }
                ?: context.assets.open(MODEL).use { it.readBytes() }.let { it to CoinClassifier.read(it.inputStream()) }
            modelTag = java.util.zip.CRC32().apply { update(bytes) }.value.toString(16)
            model.also { base = it }
        }
    }

    /** Vuelve a leer el modelo la próxima vez: llegó uno nuevo con el catálogo. */
    fun forget() = synchronized(this) { base = null; personal = null }

    /** Modelo tal como viene en la app; basta para enderezar una foto ya identificada. */
    fun catalogModel(context: Context): CoinClassifier = baseModel(context)

    /** Modelo incluido, ajustado con las fotos que el usuario confirmó. */
    fun classifier(context: Context): CoinClassifier {
        val revision = CoinReferences.revision.value
        personal?.takeIf { it.revision == revision }?.let { return it.classifier }
        return synchronized(this) {
            personal?.takeIf { it.revision == revision }?.classifier ?: run {
                val model = baseModel(context)
                val lessons = CoinReferences.files(context).groupBy(CoinReferences::coinId).values
                    .flatMap { files -> files.sortedByDescending { it.lastModified() }.take(PHOTOS_PER_COIN) }
                    .mapNotNull { file -> runCatching { lesson(context, model, file) }.getOrNull() }
                model.withLessons(lessons).also { personal = Personal(revision, it) }
            }
        }
    }

    /** Estudiar una foto toma tiempo: el resultado se guarda en caché y se rehace si falta. */
    private fun lesson(context: Context, model: CoinClassifier, file: File): CoinClassifier.Lesson? {
        val id = CoinReferences.coinId(file)
        val folder = File(context.cacheDir, "coin-lessons-v3-$modelTag").apply { mkdirs() }
        val cached = File(folder, "${file.name}.vec")
        runCatching {
            if (cached.isFile) return DataInputStream(cached.inputStream().buffered()).use { data ->
                val similarity = data.readFloat()
                fun vector() = FloatArray(data.readInt().also { require(it in 1..1000) }) { data.readFloat() }
                CoinClassifier.Lesson(id, vector(), similarity, vector())
            }
        }
        val bitmap = BitmapFactory.decodeFile(file.absolutePath) ?: return null
        val gray = try { gray(bitmap) } finally { bitmap.recycle() }
        val half = minOf(gray.width, gray.height) / 2f
        // Las fotos antiguas pueden incluir fondo alrededor de la moneda: se prueban ambos encuadres.
        val frames = listOf(CoinCircle(gray.width / 2f, gray.height / 2f, half, 0f)) + CircleFinder.find(gray, minRadius = .25f, maxRadius = .46f, limit = 1, side = 240)
        var best = frames.mapNotNull { model.study(gray, it, id) }.maxByOrNull { it.similarity } ?: return null
        // Si la foto es con toda claridad otro diseño, se guardó con el nombre equivocado: no enseña nada (similitud 0).
        val seen = frames.map { model.rank(gray, it, CoinClassifier.isSilver(id)).first() }.maxByOrNull { it.certainty }!!
        if (seen.coinId != id && seen.coinId != CoinClassifier.SHIELD && seen.certainty >= .97f) best = CoinClassifier.Lesson(id, best.vector, 0f, best.memory)
        runCatching {
            val temporary = File(folder, "${file.name}.tmp")
            DataOutputStream(temporary.outputStream().buffered()).use { data -> data.writeFloat(best.similarity); for (v in listOf(best.vector, best.memory)) { data.writeInt(v.size); v.forEach(data::writeFloat) } }
            temporary.renameTo(cached)
        }
        return best
    }

    fun gray(bitmap: Bitmap): GrayImage {
        val w = bitmap.width; val h = bitmap.height; val out = ByteArray(w * h); val row = IntArray(w)
        for (y in 0 until h) {
            bitmap.getPixels(row, 0, w, 0, y, w, 1)
            for (x in 0 until w) { val c = row[x]; out[y * w + x] = ((Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114) / 1000).toByte() }
        }
        return GrayImage(w, h, out)
    }

    private fun identify(model: CoinClassifier, image: GrayImage, circle: CoinCircle, silver: Boolean): Found {
        val ranking = model.rank(image, circle, silver)
        val r = circle.radius
        val bounds = Rect((circle.x - r).roundToInt(), (circle.y - r).roundToInt(), (circle.x + r).roundToInt(), (circle.y + r).roundToInt())
        return Found(bounds, ranking, CoinClassifier.verdict(ranking))
    }

    /** Una moneda centrada en la guía de la cámara. */
    fun scanOne(model: CoinClassifier, photo: Bitmap, silver: Boolean): Found? {
        val image = gray(photo)
        val circle = CircleFinder.find(image, minRadius = .28f, limit = 1, side = 240).firstOrNull() ?: return null
        return identify(model, image, circle, silver)
    }

    /** Todas las monedas de una foto, ordenadas por filas de izquierda a derecha. */
    fun scanMany(context: Context, photo: Bitmap, silver: Boolean): List<Found> {
        val image = gray(photo)
        val circles = CircleFinder.find(image)
        if (circles.isEmpty()) return emptyList()
        val model = classifier(context)
        return readingOrder(circles).map { identify(model, image, it, silver) }
    }

    internal fun readingOrder(circles: List<CoinCircle>): List<CoinCircle> {
        val rows = ArrayList<MutableList<CoinCircle>>()
        for (c in circles.sortedBy { it.y }) {
            val row = rows.lastOrNull()?.takeIf { c.y - it.first().y < c.radius }
            if (row != null) row.add(c) else rows.add(mutableListOf(c))
        }
        return rows.flatMap { row -> row.sortedBy { it.x } }
    }
}

/** Preferencias del escáner; se recuerdan entre sesiones. */
internal class ScanOptions(context: Context) {
    private val store = context.applicationContext.getSharedPreferences("scan-options", Context.MODE_PRIVATE)
    var auto: Boolean get() = store.getBoolean("auto", false); set(value) = store.edit().putBoolean("auto", value).apply()
    /** Linterna del teléfono mientras el escáner está abierto. */
    var torch: Boolean get() = store.getBoolean("torch", true); set(value) = store.edit().putBoolean("torch", value).apply()
    var voice: Boolean get() = store.getBoolean("voice", true); set(value) = store.edit().putBoolean("voice", value).apply()
}

/** Dice en voz alta el nombre de la moneda con el motor de voz del teléfono, si existe. */
internal class CoinVoice(context: Context) {
    @Volatile private var ready = false
    private var engine: android.speech.tts.TextToSpeech? = null
    init {
        engine = android.speech.tts.TextToSpeech(context.applicationContext) { status ->
            if (status == android.speech.tts.TextToSpeech.SUCCESS) {
                val missing = setOf(android.speech.tts.TextToSpeech.LANG_MISSING_DATA, android.speech.tts.TextToSpeech.LANG_NOT_SUPPORTED)
                ready = listOf("es-PE", "es-US", "es").any { tag -> (engine?.setLanguage(java.util.Locale.forLanguageTag(tag)) ?: android.speech.tts.TextToSpeech.LANG_NOT_SUPPORTED) !in missing }
            }
        }
    }
    fun say(text: String) { if (ready) engine?.speak(text, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "moneda") }
    fun close() { ready = false; engine?.shutdown(); engine = null }
}
