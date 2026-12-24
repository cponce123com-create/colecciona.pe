package pe.colecciona.app

import java.io.DataInputStream
import java.io.InputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Imagen en grises (0..255), sin dependencias de Android para poder probarla en la JVM. */
internal class GrayImage(val width: Int, val height: Int, val pixels: ByteArray) {
    init { require(width > 0 && height > 0 && pixels.size == width * height) }
    fun at(index: Int): Int = pixels[index].toInt() and 255

    /** Reduce promediando el área; si ya es pequeña devuelve la misma imagen. */
    fun shrink(maxSide: Int): GrayImage {
        val longest = max(width, height)
        if (longest <= maxSide) return this
        val w = max(1, width * maxSide / longest); val h = max(1, height * maxSide / longest)
        val out = ByteArray(w * h)
        for (y in 0 until h) {
            val y0 = (y.toLong() * height / h).toInt(); val y1 = max(y0 + 1, ((y + 1L) * height / h).toInt())
            for (x in 0 until w) {
                val x0 = (x.toLong() * width / w).toInt(); val x1 = max(x0 + 1, ((x + 1L) * width / w).toInt())
                var sum = 0
                for (j in y0 until y1) for (i in x0 until x1) sum += at(j * width + i)
                out[y * w + x] = (sum / ((y1 - y0) * (x1 - x0))).toByte()
            }
        }
        return GrayImage(w, h, out)
    }
}

internal data class CoinCircle(val x: Float, val y: Float, val radius: Float, val score: Float)

/**
 * Busca bordes circulares: cada punto del borde vota por su centro y luego se afina la posición.
 * Un círculo no prueba que el objeto sea una moneda; eso lo decide [CoinClassifier].
 */
internal object CircleFinder {
    private const val RING = 72
    private val ringCos = FloatArray(RING) { cos(2 * PI * it / RING).toFloat() }
    private val ringSin = FloatArray(RING) { sin(2 * PI * it / RING).toFloat() }
    private const val PER_RADIUS = 48

    fun find(image: GrayImage, minRadius: Float = .045f, maxRadius: Float = .5f, threshold: Float = .26f, limit: Int = 60, side: Int = 480): List<CoinCircle> {
        val small = image.shrink(side)
        val scale = image.width.toFloat() / small.width
        val shortest = min(small.width, small.height)
        val low = max(12f, minRadius * shortest)
        val high = maxRadius * shortest * 1.02f
        if (high <= low) return emptyList()
        return search(small, low, high, threshold, limit).map { CoinCircle(it.x * scale, it.y * scale, it.radius * scale, it.score) }
    }

    private class Edges(val w: Int, val h: Int, val gx: FloatArray, val gy: FloatArray) {
        fun sample(a: FloatArray, x: Float, y: Float): Float {
            if (x < 0 || y < 0 || x > w - 1.001f || y > h - 1.001f) return 0f
            val i = x.toInt(); val j = y.toInt(); val u = x - i; val v = y - j; val p = j * w + i
            return (a[p] * (1 - u) + a[p + 1] * u) * (1 - v) + (a[p + w] * (1 - u) + a[p + w + 1] * u) * v
        }
        /** Qué tan bien coincide el borde de la imagen con esta circunferencia. */
        fun ring(cx: Float, cy: Float, r: Float): Float {
            var total = 0f; var signed = 0f
            for (i in 0 until RING) {
                val c = ringCos[i]; val s = ringSin[i]
                val gxv = sample(gx, cx + r * c, cy + r * s); val gyv = sample(gy, cx + r * c, cy + r * s)
                val m = sqrt(gxv * gxv + gyv * gyv); val radial = gxv * c + gyv * s; val p = abs(radial)
                val v = p * p / (m + 6f) / (p + 14f)
                total += v; signed += if (radial > 0) v else -v
            }
            return (.7f * total + .3f * abs(signed)) / RING
        }
    }

    private fun search(g: GrayImage, rmin: Float, rmax: Float, threshold: Float, limit: Int): List<CoinCircle> {
        val w = g.width; val h = g.height; val n = w * h
        val kernel = floatArrayOf(.0625f, .25f, .375f, .25f, .0625f)
        val tmp = FloatArray(n); val b = FloatArray(n)
        for (y in 0 until h) for (x in 0 until w) { var v = 0f; for (i in -2..2) v += kernel[i + 2] * g.at(y * w + (x + i).coerceIn(0, w - 1)); tmp[y * w + x] = v }
        for (y in 0 until h) for (x in 0 until w) { var v = 0f; for (i in -2..2) v += kernel[i + 2] * tmp[(y + i).coerceIn(0, h - 1) * w + x]; b[y * w + x] = v }
        val gx = FloatArray(n); val gy = FloatArray(n); val edge = IntArray(n); var edges = 0
        for (y in 1 until h - 1) for (x in 1 until w - 1) {
            val i = y * w + x
            gx[i] = b[i + 1] - b[i - 1]; gy[i] = b[i + w] - b[i - w]
            if (gx[i] * gx[i] + gy[i] * gy[i] >= 64f) edge[edges++] = i
        }
        val field = Edges(w, h, gx, gy)
        val ux = FloatArray(edges); val uy = FloatArray(edges); val weight = FloatArray(edges)
        for (e in 0 until edges) { val i = edge[e]; val m = sqrt(gx[i] * gx[i] + gy[i] * gy[i]); ux[e] = gx[i] / m; uy[e] = gy[i] / m; weight[e] = m / (m + 14f) }
        val aw = w / 2 + 1; val ah = h / 2 + 1; val votes = FloatArray(aw * ah)
        val candidates = ArrayList<FloatArray>()
        var r = rmin
        while (r <= rmax) {
            votes.fill(0f)
            for (e in 0 until edges) {
                val x = edge[e] % w; val y = edge[e] / w
                for (s in -1..1 step 2) {
                    val cx = ((x + s * r * ux[e]) * .5f + .5f).toInt(); val cy = ((y + s * r * uy[e]) * .5f + .5f).toInt()
                    if (cx < 0 || cy < 0 || cx >= aw || cy >= ah) continue
                    votes[cy * aw + cx] += weight[e]
                }
            }
            val here = ArrayList<FloatArray>()
            for (y in 1 until ah - 1) for (x in 1 until aw - 1) {
                val center = votes[y * aw + x]
                if (center <= 0f) continue
                var sum = 0f; var peak = true
                for (j in -1..1) for (i in -1..1) { val v = votes[(y + j) * aw + x + i]; sum += v; if (v > center) peak = false }
                sum /= (2 * PI).toFloat() * r
                if (peak && sum >= .28f) here.add(floatArrayOf(2f * x, 2f * y, r, sum))
            }
            here.sortByDescending { it[3] }
            candidates.addAll(here.take(PER_RADIUS))
            r *= 1.045f
        }
        for (z in candidates) refine(field, z)
        return select(candidates, w, h, rmax, threshold, limit)
    }

    private fun refine(field: Edges, z: FloatArray) {
        var best = field.ring(z[0], z[1], z[2])
        var step = max(1.5f, z[2] * .03f)
        while (step > .3f) {
            var moved = true; var turns = 0
            while (moved && turns++ < 8) {
                moved = false
                for (d in 0 until 6) {
                    val delta = if (d % 2 == 0) step else -step
                    val x = z[0] + if (d / 2 == 0) delta else 0f; val y = z[1] + if (d / 2 == 1) delta else 0f; val r = z[2] + if (d / 2 == 2) delta else 0f
                    val s = field.ring(x, y, r)
                    if (s > best) { best = s; z[0] = x; z[1] = y; z[2] = r; moved = true }
                }
            }
            step *= .5f
        }
        z[3] = best
    }

    private fun select(candidates: List<FloatArray>, w: Int, h: Int, rmax: Float, threshold: Float, limit: Int): List<CoinCircle> {
        fun pick(minScore: Float, low: Float, high: Float): List<FloatArray> {
            val chosen = ArrayList<FloatArray>()
            // Leve preferencia por el círculo mayor: el borde de la moneda antes que sus detalles.
            for (z in candidates.filter { it[3] >= minScore && it[2] in low..high }.sortedByDescending { it[3] * (it[2] / rmax).pow(.5f) }) {
                if (chosen.size == limit) break
                val slack = .06f * z[2]
                if (z[0] - z[2] < -slack || z[1] - z[2] < -slack || z[0] + z[2] > w + slack || z[1] + z[2] > h + slack) continue
                if (chosen.any { o -> sqrt((o[0] - z[0]).pow(2) + (o[1] - z[1]).pow(2)) < .85f * (o[2] + z[2]) }) continue
                chosen.add(z)
            }
            return chosen
        }
        var result = pick(threshold, 0f, Float.MAX_VALUE)
        if (result.size >= 3) {
            // Las monedas de un mismo valor miden igual: se repite la búsqueda alrededor del radio dominante.
            var bestWeight = 0f; var radius = 0f
            for (a in result) {
                val similar = result.filter { abs(it[2] / a[2] - 1) < .08f }
                val total = similar.sumOf { it[3].toDouble() }.toFloat()
                if (total > bestWeight) { bestWeight = total; radius = similar.sumOf { (it[3] * it[2]).toDouble() }.toFloat() / total }
            }
            val same = result.count { abs(it[2] / radius - 1) < .1f }
            if (same >= 3 && same * 2 >= result.size) result = pick(threshold * .8f, radius * .9f, radius * 1.1f)
        }
        return result.map { CoinCircle(it[0], it[1], it[2], it[3]) }
    }
}

/**
 * Describe el relieve por la dirección de sus contornos, no por su brillo: así una moneda
 * gastada y opaca se parece a la foto de catálogo de la misma moneda nueva y espejada.
 */
internal object ReliefDescriptor {
    const val SIDE = 96
    const val CELLS = 12
    const val BINS = 8
    const val SIZE = CELLS * CELLS * BINS

    /** Puntos de contorno: x, y (−1..1), fuerza y ángulo sin signo (0..1) por cada punto. */
    class Field(val points: FloatArray, val count: Int)

    private fun gaussKernel(sigma: Float): FloatArray {
        val r = ceil(3 * sigma).toInt()
        val k = FloatArray(2 * r + 1) { exp(-(it - r) * (it - r) / (2 * sigma * sigma)) }
        val z = k.sum(); for (i in k.indices) k[i] /= z
        return k
    }
    private val fine = gaussKernel(1f)
    private val wide = gaussKernel(8f)
    private fun blur(a: FloatArray, k: FloatArray, t: FloatArray) {
        val n = SIDE; val r = k.size / 2
        for (y in 0 until n) for (x in 0 until n) { var v = 0f; for (i in -r..r) { val q = x + i; v += k[i + r] * a[y * n + if (q < 0) 0 else if (q >= n) n - 1 else q] }; t[y * n + x] = v }
        for (y in 0 until n) for (x in 0 until n) { var v = 0f; for (i in -r..r) { val q = y + i; v += k[i + r] * t[(if (q < 0) 0 else if (q >= n) n - 1 else q) * n + x] }; a[y * n + x] = v }
    }

    fun field(g: GrayImage, cx: Float, cy: Float, radius: Float): Field {
        val n = SIDE; val w = g.width; val h = g.height
        val a = FloatArray(n * n); val t = FloatArray(n * n)
        val step = 2 * radius / n; val k = ceil(step).toInt().coerceIn(1, 5)
        for (y in 0 until n) for (x in 0 until n) {
            var v = 0f
            for (j in 0 until k) for (i in 0 until k) {
                val fx = (cx - radius + (x + (i + .5f) / k) * step - .5f).coerceIn(0f, w - 1f)
                val fy = (cy - radius + (y + (j + .5f) / k) * step - .5f).coerceIn(0f, h - 1f)
                val x0 = fx.toInt(); val y0 = fy.toInt(); val x1 = min(x0 + 1, w - 1); val y1 = min(y0 + 1, h - 1); val u = fx - x0; val q = fy - y0
                v += (g.at(y0 * w + x0) * (1 - u) + g.at(y0 * w + x1) * u) * (1 - q) + (g.at(y1 * w + x0) * (1 - u) + g.at(y1 * w + x1) * u) * q
            }
            a[y * n + x] = v / (k * k)
        }
        blur(a, fine, t)
        val m = FloatArray(n * n); val e = FloatArray(n * n); val angle = FloatArray(n * n)
        for (y in 0 until n) for (x in 0 until n) {
            val i = y * n + x
            val gx = a[y * n + min(x + 1, n - 1)] - a[y * n + max(x - 1, 0)]; val gy = a[min(y + 1, n - 1) * n + x] - a[max(y - 1, 0) * n + x]
            val px = (x + .5f) / n * 2 - 1; val py = (y + .5f) / n * 2 - 1
            m[i] = if (px * px + py * py < .92f * .92f) sqrt(gx * gx + gy * gy) else 0f
            val f = atan2(gy, gx) / PI.toFloat(); val wrapped = f - floor(f)
            angle[i] = if (wrapped >= 1f) 0f else wrapped
            e[i] = m[i] * m[i]
        }
        blur(e, wide, t)
        val points = FloatArray(4 * n * n); var count = 0
        for (y in 0 until n) for (x in 0 until n) {
            val px = (x + .5f) / n * 2 - 1; val py = (y + .5f) / n * 2 - 1
            if (px * px + py * py >= .88f * .88f) continue
            val i = y * n + x; val v = min(2.5f, m[i] / (sqrt(e[i]) + 1f))
            if (v < .15f) continue
            points[4 * count] = px; points[4 * count + 1] = py; points[4 * count + 2] = v; points[4 * count + 3] = angle[i]; count++
        }
        return Field(points, count)
    }

    /** Histograma de contornos con la moneda girada, escalada y desplazada según [pose]. */
    fun describe(field: Field, pose: Pose, out: FloatArray) {
        out.fill(0f)
        val c = cos(pose.rotation) * pose.scale; val s = sin(pose.rotation) * pose.scale; val turn = pose.rotation / PI.toFloat(); val f = field.points
        for (i in 0 until field.count) {
            val x = f[4 * i]; val y = f[4 * i + 1]; val m = f[4 * i + 2]
            val gx = (x * c - y * s + pose.dx + 1) * .5f * CELLS - .5f; val gy = (x * s + y * c + pose.dy + 1) * .5f * CELLS - .5f
            var a = f[4 * i + 3] + turn; a -= floor(a); a *= BINS
            val bin = a.toInt(); val u = a - bin; val b0 = bin % BINS; val b1 = (b0 + 1) % BINS
            val x0 = floor(gx).toInt(); val y0 = floor(gy).toInt(); val p = gx - x0; val q = gy - y0
            for (j in 0..1) for (k in 0..1) {
                val xx = x0 + k; val yy = y0 + j
                if (xx < 0 || yy < 0 || xx >= CELLS || yy >= CELLS) continue
                val w = m * (if (k == 1) p else 1 - p) * (if (j == 1) q else 1 - q); val z = (yy * CELLS + xx) * BINS
                out[z + b0] += w * (1 - u); out[z + b1] += w * u
            }
        }
        var norm = 0f
        for (i in out.indices) { norm += out[i]; out[i] = sqrt(out[i]) }
        norm = 1 / (sqrt(norm) + 1e-6f)
        for (i in out.indices) out[i] *= norm
    }

    data class Pose(val rotation: Float, val scale: Float = 1f, val dx: Float = 0f, val dy: Float = 0f)
}

/** Resultado del reconocimiento. `similarity` es un puntaje de parecido, no una probabilidad. */
internal data class CoinCandidate(val coinId: String, val similarity: Float)

internal enum class CoinVerdict { SURE, DOUBTFUL, SHIELD, UNKNOWN }

internal class CoinClassifier private constructor(private val ids: List<String>, private val dims: Int, private val mean: FloatArray, private val projection: FloatArray, private val centers: Array<FloatArray>) {
    private fun project(descriptor: FloatArray, out: FloatArray) {
        out.fill(0f)
        for (i in 0 until ReliefDescriptor.SIZE) { val v = descriptor[i] - mean[i]; val row = i * dims; for (d in 0 until dims) out[d] += v * projection[row + d] }
        normalize(out)
    }

    /** Busca giro y ajuste fino; [visit] recibe cada vector probado y devuelve su mejor puntaje. */
    private fun explore(field: ReliefDescriptor.Field, visit: (FloatArray) -> Float) {
        val descriptor = FloatArray(ReliefDescriptor.SIZE); val vector = FloatArray(dims)
        fun rate(pose: ReliefDescriptor.Pose): FloatArray { ReliefDescriptor.describe(field, pose, descriptor); project(descriptor, vector); return vector }
        val coarse = FloatArray(TURNS) { visit(rate(ReliefDescriptor.Pose((2 * PI * it / TURNS).toFloat()))) }
        val starts = ArrayList<Int>()
        for (i in coarse.indices.sortedByDescending { coarse[it] }) {
            if (starts.any { val d = abs(it - i); min(d, TURNS - d) < 3 }) continue
            starts.add(i); if (starts.size == 3) break
        }
        for (i in starts) {
            var pose = ReliefDescriptor.Pose((2 * PI * i / TURNS).toFloat()); var current = coarse[i]
            for (turn in 0 until 3) {
                var next: ReliefDescriptor.Pose? = null
                val origin = pose
                for (s in STEPS) {
                    val p = ReliefDescriptor.Pose(origin.rotation + s[0], origin.scale + s[1], origin.dx + s[2], origin.dy + s[3])
                    val score = visit(rate(p)); if (score > current) { current = score; next = p }
                }
                pose = next ?: break
            }
        }
    }

    /** Candidatas ordenadas. Incluye [SHIELD] cuando se ve el lado del escudo, común a todas. */
    fun rank(field: ReliefDescriptor.Field, includeSilver: Boolean): List<CoinCandidate> {
        val active = ids.indices.filter { includeSilver || !isSilver(ids[it]) }.toIntArray()
        val best = FloatArray(ids.size) { -1f }
        explore(field) { vector ->
            var top = -1f
            for (c in active) { val s = dot(vector, centers[c]); if (s > best[c]) best[c] = s; if (s > top) top = s }
            top
        }
        return active.map { CoinCandidate(ids[it], best[it]) }.sortedByDescending { it.similarity }
    }

    class Lesson(val coinId: String, val vector: FloatArray, val similarity: Float)

    /** Convierte una foto confirmada por el usuario en una lección para ese diseño. */
    fun study(field: ReliefDescriptor.Field, coinId: String): Lesson? {
        val index = ids.indexOf(coinId); if (index < 0) return null
        var best = -1f; val kept = FloatArray(dims)
        explore(field) { vector -> val s = dot(vector, centers[index]); if (s > best) { best = s; vector.copyInto(kept) }; s }
        return Lesson(coinId, kept, best)
    }

    /** Acerca cada diseño a las fotos reales del usuario. Las lecciones poco parecidas se descartan. */
    fun withLessons(lessons: List<Lesson>): CoinClassifier {
        val updated = Array(centers.size) { centers[it].copyOf() }
        lessons.filter { it.similarity >= MIN_LESSON }.groupBy { it.coinId }.forEach { (id, group) ->
            val index = ids.indexOf(id); if (index < 0) return@forEach
            val center = updated[index]
            group.sortedByDescending { it.similarity }.take(5).forEach { lesson -> for (d in 0 until dims) center[d] += LESSON_WEIGHT * lesson.vector[d] }
            normalize(center)
        }
        return CoinClassifier(ids, dims, mean, projection, updated)
    }

    val coinIds: List<String> get() = ids.filter { it != SHIELD }

    companion object {
        const val SHIELD = "anverso"
        private const val TURNS = 60
        private const val LESSON_WEIGHT = .35f
        const val MIN_LESSON = .45f
        // Umbrales medidos con fotos simuladas; ver experiments/reconocedor/README.md.
        const val SURE = .68f
        const val MARGIN = .08f
        const val POSSIBLE = .5f
        private val TILT = Math.toRadians(3.0).toFloat()
        private val STEPS = arrayOf(
            floatArrayOf(TILT, 0f, 0f, 0f), floatArrayOf(-TILT, 0f, 0f, 0f), floatArrayOf(0f, .05f, 0f, 0f), floatArrayOf(0f, -.05f, 0f, 0f),
            floatArrayOf(0f, 0f, .05f, 0f), floatArrayOf(0f, 0f, -.05f, 0f), floatArrayOf(0f, 0f, 0f, .05f), floatArrayOf(0f, 0f, 0f, -.05f)
        )
        fun isSilver(coinId: String) = coinId.startsWith("bic-") || coinId.startsWith("pla-")
        private fun dot(a: FloatArray, b: FloatArray): Float { var s = 0f; for (i in a.indices) s += a[i] * b[i]; return s }
        private fun normalize(a: FloatArray) { val n = 1 / (sqrt(dot(a, a)) + 1e-9f); for (i in a.indices) a[i] *= n }

        fun verdict(ranking: List<CoinCandidate>): CoinVerdict {
            val first = ranking.firstOrNull() ?: return CoinVerdict.UNKNOWN
            val margin = first.similarity - (ranking.getOrNull(1)?.similarity ?: 0f)
            return when {
                first.similarity < POSSIBLE -> CoinVerdict.UNKNOWN
                first.coinId == SHIELD -> CoinVerdict.SHIELD
                first.similarity >= SURE && margin >= MARGIN -> CoinVerdict.SURE
                else -> CoinVerdict.DOUBTFUL
            }
        }

        /** Formato: versión, clases, dimensiones, ids y matrices en float32 big-endian. */
        fun read(input: InputStream): CoinClassifier = DataInputStream(input.buffered(1 shl 16)).use { data ->
            require(data.readInt() == 1) { "Modelo incompatible" }
            val classes = data.readInt(); val dims = data.readInt()
            require(classes in 2..2000 && dims in 1..1000 && data.readInt() == ReliefDescriptor.SIZE)
            val ids = List(classes) { data.readUTF() }
            fun floats(n: Int): FloatArray {
                val bytes = ByteArray(n * 4); data.readFully(bytes)
                return FloatArray(n).also { java.nio.ByteBuffer.wrap(bytes).asFloatBuffer().get(it) }
            }
            CoinClassifier(ids, dims, floats(ReliefDescriptor.SIZE), floats(ReliefDescriptor.SIZE * dims), Array(classes) { floats(dims) })
        }
    }
}

/**
 * Decide cuándo una moneda en vivo ya se puede contar. Para no contar dos veces la misma pieza,
 * tras contarla espera a que se retire o a que aparezca otro diseño de forma estable.
 */
internal class LiveCounter(private val frames: Int = 3, private val gap: Int = 3) {
    private var candidate: String? = null
    private var streak = 0
    private var empty = 0
    private var counted: String? = null

    /** Devuelve el id cuando corresponde contar; [visible] indica si hay una moneda en la guía. */
    fun observe(coinId: String?, visible: Boolean): String? {
        if (!visible) { if (++empty >= gap) { counted = null; candidate = null; streak = 0 }; return null }
        empty = 0
        if (coinId == null) { candidate = null; streak = 0; return null }
        if (coinId == candidate) streak++ else { candidate = coinId; streak = 1 }
        if (streak < frames || coinId == counted) return null
        counted = coinId
        return coinId
    }
    /** Evita volver a contar una pieza que se sumó con un botón mientras sigue a la vista. */
    fun markCounted(coinId: String) { counted = coinId; empty = 0 }
    fun reset() { candidate = null; streak = 0; empty = 0; counted = null }
}
