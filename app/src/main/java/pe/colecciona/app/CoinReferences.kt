package pe.colecciona.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import java.io.File
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Las fotos confirmadas son privadas y permanecen en el dispositivo. */
internal object CoinReferences {
    private val patronArchivo = Regex("[a-z]+-[0-9]+_[a-f0-9-]+\\.(jpg|png)")
    private var raizIndice: String? = null
    private var indice: Map<String, List<File>>? = null
    private val cambios = MutableStateFlow(0L)
    val revision = cambios.asStateFlow()
    private fun directory(context: Context) = File(context.filesDir, "coin-references").apply { mkdirs() }
    // Ejecutar fuera del hilo principal: la primera consulta accede al almacenamiento.
    @Synchronized private fun index(context: Context): Map<String, List<File>> {
        val dir = directory(context)
        if (raizIndice != dir.absolutePath || indice == null) {
            raizIndice = dir.absolutePath
            indice = (dir.listFiles()?.filter { it.isFile && patronArchivo.matches(it.name) } ?: emptyList()).groupBy(::coinId)
        }
        return indice.orEmpty()
    }
    fun files(context: Context): List<File> = index(context).values.flatten()
    fun coinId(file: File) = file.name.substringBefore('_')
    /** Fotos de un diseño: primero la elegida como principal y luego de la más nueva a la más antigua. */
    fun ordered(context: Context, coinId: String): List<File> {
        val name = context.getSharedPreferences("reference-photos", Context.MODE_PRIVATE).getString(coinId, null)
        return index(context)[coinId].orEmpty().sortedWith(compareByDescending<File> { it.name == name }.thenByDescending { it.lastModified() })
    }
    fun first(context: Context, coinId: String): File? = ordered(context, coinId).firstOrNull()
    fun setPrimary(context: Context, file: File): Boolean {
        if (files(context).none { it == file }) return false
        context.getSharedPreferences("reference-photos", Context.MODE_PRIVATE).edit().putString(coinId(file), file.name).apply()
        invalidate()
        return true
    }
    fun delete(context: Context, file: File): Boolean {
        if (files(context).none { it == file }) return false
        val deleted = file.delete()
        if (deleted) invalidate()
        return deleted
    }
    @Synchronized fun invalidate() { indice = null; cambios.value += 1 }
    fun save(context: Context, coinId: String, bitmap: Bitmap, bounds: Rect): Boolean {
        if (Catalog.coins.none { it.id == coinId }) return false
        val rect = Rect(bounds)
        if (!rect.intersect(0, 0, bitmap.width, bitmap.height) || rect.width() < 32 || rect.height() < 32) return false
        val target = File(directory(context), "${coinId}_${UUID.randomUUID()}.png")
        val tmp = File(directory(context), "${UUID.randomUUID()}.tmp")
        val side = minOf(rect.width(), rect.height())
        val left = rect.left + (rect.width() - side) / 2
        val top = rect.top + (rect.height() - side) / 2
        val crop = Bitmap.createBitmap(bitmap, left, top, side, side)
        val scaled = if (maxOf(crop.width, crop.height) > 512) {
            val factor = 512f / maxOf(crop.width, crop.height)
            Bitmap.createScaledBitmap(crop, (crop.width * factor).toInt().coerceAtLeast(1), (crop.height * factor).toInt().coerceAtLeast(1), true)
        } else crop
        val circular = Bitmap.createBitmap(scaled.width, scaled.height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(circular)
        val path = android.graphics.Path().apply { addCircle(scaled.width / 2f, scaled.height / 2f, scaled.width / 2f, android.graphics.Path.Direction.CW) }
        canvas.clipPath(path)
        canvas.drawBitmap(scaled, 0f, 0f, android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG))
        return try {
            val ok = tmp.outputStream().use { circular.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val guardado = ok && tmp.renameTo(target)
            if (guardado) invalidate()
            guardado
        } finally {
            tmp.delete()
            circular.recycle()
            if (scaled !== crop) scaled.recycle()
            if (crop !== bitmap) crop.recycle()
        }
    }
}
