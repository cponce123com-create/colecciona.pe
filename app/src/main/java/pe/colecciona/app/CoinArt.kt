package pe.colecciona.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import java.io.File
import java.util.zip.ZipInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

/**
 * Imágenes de moneda listas para mostrar: derechas, con la misma luz y sin fondo. Usa la foto del usuario
 * si salió nítida; si no, la del catálogo. Cargar siempre fuera del hilo principal.
 */
internal object CoinArt {
    enum class Face { DRAWING, SHIELD }

    /** Por debajo de esto la foto se ve borrosa; calibrado con 103 fotos reales. */
    private const val MIN_DETAIL = .305f
    private const val MIN_SHARE = .5f
    private const val PHOTOS = "coin-art-v1"

    private val images = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 5).coerceIn(16L * 1024 * 1024, 72L * 1024 * 1024).toInt()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    private var drawings: Map<String, ByteArray>? = null
    private var shields: Map<String, ByteArray>? = null
    private val changes = MutableStateFlow(0L)
    /** Cambia cuando una foto del usuario queda lista. */
    val revision = changes.asStateFlow()
    /** El escáner necesita todo el procesador: mientras está abierto no se preparan fotos. */
    @Volatile var paused = false

    private fun unzip(context: Context, asset: String): Map<String, ByteArray> = buildMap {
        ZipInputStream(context.assets.open(asset).buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (!entry.isDirectory && entry.name.endsWith(".webp")) put(entry.name.removeSuffix(".webp"), zip.readBytes())
                zip.closeEntry()
            }
        }
    }
    private fun packed(context: Context, face: Face): Map<String, ByteArray> = synchronized(this) {
        if (face == Face.DRAWING) drawings ?: unzip(context, "coin_thumbnails.zip").also { drawings = it }
        else shields ?: unzip(context, "coin_obverses.zip").also { shields = it }
    }

    private fun decode(key: String, small: Boolean, read: (BitmapFactory.Options) -> Bitmap?): Bitmap? {
        images.get(key)?.let { return it }
        val bitmap = read(BitmapFactory.Options().apply { inSampleSize = if (small) 2 else 1 }) ?: return null
        images.put(key, bitmap)
        return bitmap
    }

    /** Imagen del catálogo. [small] basta para tamaños pequeños o en movimiento. */
    fun reference(context: Context, coinId: String, face: Face = Face.DRAWING, small: Boolean = false): Bitmap? {
        val pack = packed(context, face)
        val name = if (face == Face.SHIELD && coinId !in pack) "escudo" else coinId
        val data = pack[name] ?: CatalogUpdates.image(context, coinId) ?: return decode("$face:$name:$small", small) { CoinBlank.draw(Catalog.find(coinId)?.name.orEmpty(), if (small) 240 else 480) }
        return decode("$face:$name:$small", small) { BitmapFactory.decodeByteArray(data, 0, data.size, it) }
    }

    private fun folder(context: Context) = File(context.cacheDir, PHOTOS).apply { mkdirs() }
    private fun ready(context: Context, photo: File) = File(folder(context), photo.name + ".webp")
    private fun rejected(context: Context, photo: File) = File(folder(context), photo.name + ".no")

    /** Foto preparada del usuario, si ya está lista y salió bien. */
    fun own(context: Context, coinId: String, small: Boolean = false): Bitmap? {
        val art = CoinReferences.ordered(context, coinId).firstNotNullOfOrNull { photo -> ready(context, photo).takeIf { it.isFile } } ?: return null
        return decode("own:${art.name}:$small", small) { BitmapFactory.decodeFile(art.path, it) }
    }

    fun load(context: Context, coinId: String, small: Boolean = false, preferOwn: Boolean = AppSettings.ownPhotos): Bitmap? =
        (if (preferOwn) runCatching { own(context, coinId, small) }.getOrNull() else null) ?: reference(context, coinId, small = small)

    /** Falta la imagen oficial: se muestra una moneda dibujada con su nombre. */
    fun isBlank(context: Context, coinId: String): Boolean = coinId !in packed(context, Face.DRAWING) && CatalogUpdates.image(context, coinId) == null
    fun forget() { images.evictAll(); changes.value += 1 }

    /** Lo que ya está en memoria, para no parpadear al volver a una pantalla. */
    fun remembered(coinId: String, small: Boolean): Bitmap? = images.get("${Face.DRAWING}:$coinId:$small")

    /** Endereza y empareja las fotos nuevas, una por una, sin estorbar. */
    suspend fun prepare(context: Context) = withContext(Dispatchers.Default) {
        for (coin in Catalog.coins) for (photo in CoinReferences.ordered(context, coin.id).take(4)) {
            while (paused && isActive) delay(400)
            if (!isActive) return@withContext
            if (ready(context, photo).isFile) break
            if (rejected(context, photo).isFile) continue
            // Con una foto nítida por diseño basta; si salió borrosa se prueba la siguiente.
            if (runCatching { draw(context, photo) }.getOrDefault(false)) { changes.value += 1; break }
            runCatching { rejected(context, photo).createNewFile() }
        }
        // Lo que sobra es de fotos que el usuario ya borró o cambió.
        val keep = CoinReferences.files(context).flatMap { listOf(it.name + ".webp", it.name + ".no") }.toSet()
        folder(context).listFiles()?.filter { it.name !in keep }?.forEach { it.delete() }
    }

    private fun draw(context: Context, photo: File): Boolean {
        val id = CoinReferences.coinId(photo)
        val bitmap = BitmapFactory.decodeFile(photo.path) ?: return false
        val gray = try { CoinScanner.gray(bitmap) } finally { bitmap.recycle() }
        val half = minOf(gray.width, gray.height) / 2f
        val circles = listOf(CoinCircle(gray.width / 2f, gray.height / 2f, half, 0f)) + CircleFinder.find(gray, minRadius = .25f, maxRadius = .46f, limit = 1, side = 240)
        val model = CoinScanner.catalogModel(context)
        // Una moneda recién salida quizá no esté en el modelo: su foto se muestra como se tomó.
        val place = if (id !in model.coinIds) CoinClassifier.Placement(circles.last(), ReliefDescriptor.Pose(0f), 1f) else circles.mapNotNull { model.place(gray, it, id) }.maxByOrNull { it.share } ?: return false
        if (place.share < MIN_SHARE) return false
        val art = CoinTone.render(gray, place, Catalog.isSilver(id))
        if (art.detail < MIN_DETAIL) return false
        val picture = Bitmap.createBitmap(art.pixels, art.side, art.side, Bitmap.Config.ARGB_8888)
        val temporary = File(folder(context), photo.name + ".tmp")
        @Suppress("DEPRECATION") val saved = temporary.outputStream().use { picture.compress(Bitmap.CompressFormat.WEBP, 88, it) }
        picture.recycle()
        return saved && temporary.renameTo(ready(context, photo))
    }
}
