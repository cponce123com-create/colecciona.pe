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
import kotlin.math.ln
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

    private val fine = Smoothing.kernel(1f)
    private val wide = Smoothing.kernel(8f)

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
        Smoothing.blur(a, n, fine, t)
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
        Smoothing.blur(e, n, wide, t)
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

    data class Pose(val rotation: Float, val scale: Float = 1f, val dx: Float = 0f, val dy: Float = 0f) {
        fun near(o: Pose) = abs(rotation - o.rotation) < 1e-3f && abs(scale - o.scale) < 1e-3f && abs(dx - o.dx) < 1e-3f && abs(dy - o.dy) < 1e-3f
    }
}

/**
 * Un diseño posible. `similarity` es el parecido general; `certainty` va de 0 a 1 y junta ese parecido
 * con los puntos distintivos que coinciden y la opinión de la red. `evidence` es lo mismo sin normalizar, para sumar varias tomas.
 */
internal data class CoinCandidate(val coinId: String, val similarity: Float, val evidence: Float = 0f, val certainty: Float = 0f, val points: PointCheck? = null)

/** Puntos comprobados: x, y en píxeles de la imagen original; [matched] dice cuáles coinciden y encajan entre sí. */
internal class PointCheck(val x: FloatArray, val y: FloatArray, val matched: BooleanArray, val response: Float) {
    val hits: Int = matched.count { it }
    val total: Int get() = matched.size
}

internal enum class CoinVerdict { SURE, DOUBTFUL, SHIELD, UNKNOWN }

/**
 * Descriptores locales de la moneda puesta derecha. Cada posición de una rejilla de 33×33 resume los
 * contornos que la rodean; [PointMap] compara ahí los puntos distintivos de cada diseño.
 */
internal class LocalRelief(private val g: GrayImage, private val circle: CoinCircle, private val pose: ReliefDescriptor.Pose) {
    private val integral = Array(BINS) { FloatArray((N + 1) * (N + 1)) }
    private val cache = arrayOfNulls<FloatArray>(GRID * GRID)
    private val c = cos(pose.rotation); private val s = sin(pose.rotation)

    init {
        val a = FloatArray(N * N); val t = FloatArray(N * N)
        val k = ceil(2 * circle.radius / N / pose.scale).toInt().coerceIn(1, 4); val w = g.width; val h = g.height
        for (y in 0 until N) for (x in 0 until N) {
            var v = 0f
            for (j in 0 until k) for (i in 0 until k) {
                val u0 = (x + (i + .5f) / k) / N * 2 - 1; val v0 = (y + (j + .5f) / k) / N * 2 - 1
                val fx = (imageX(u0, v0) - .5f).coerceIn(0f, w - 1f); val fy = (imageY(u0, v0) - .5f).coerceIn(0f, h - 1f)
                val x0 = fx.toInt(); val y0 = fy.toInt(); val x1 = min(x0 + 1, w - 1); val y1 = min(y0 + 1, h - 1); val u = fx - x0; val q = fy - y0
                v += (g.at(y0 * w + x0) * (1 - u) + g.at(y0 * w + x1) * u) * (1 - q) + (g.at(y1 * w + x0) * (1 - u) + g.at(y1 * w + x1) * u) * q
            }
            a[y * N + x] = v / (k * k)
        }
        Smoothing.blur(a, N, fine, t)
        val m = FloatArray(N * N); val e = FloatArray(N * N); val angle = FloatArray(N * N)
        for (y in 0 until N) for (x in 0 until N) {
            val i = y * N + x
            val gx = a[y * N + min(x + 1, N - 1)] - a[y * N + max(x - 1, 0)]; val gy = a[min(y + 1, N - 1) * N + x] - a[max(y - 1, 0) * N + x]
            val px = (x + .5f) / N * 2 - 1; val py = (y + .5f) / N * 2 - 1
            m[i] = if (px * px + py * py < .92f * .92f) sqrt(gx * gx + gy * gy) else 0f
            val f = atan2(gy, gx) / PI.toFloat(); val wrapped = f - floor(f); angle[i] = if (wrapped >= 1f) 0f else wrapped
            e[i] = m[i] * m[i]
        }
        Smoothing.blur(e, N, wide, t)
        val row = FloatArray(BINS)
        for (y in 0 until N) {
            row.fill(0f)
            for (x in 0 until N) {
                val i = y * N + x; val v = min(2.5f, m[i] / (sqrt(e[i]) + .7f)); val f = angle[i] * BINS; val bin = f.toInt(); val u = f - bin; val b = bin % BINS
                row[b] += v * (1 - u); row[(b + 1) % BINS] += v * u
                val at = (y + 1) * (N + 1) + x + 1
                for (q in 0 until BINS) integral[q][at] = integral[q][at - N - 1] + row[q]
            }
        }
    }

    /** De coordenadas de la moneda derecha (−1..1) a píxeles de la imagen. */
    fun imageX(u: Float, v: Float): Float { val x = (u - pose.dx) / pose.scale; val y = (v - pose.dy) / pose.scale; return circle.x + circle.radius * (x * c + y * s) }
    fun imageY(u: Float, v: Float): Float { val x = (u - pose.dx) / pose.scale; val y = (v - pose.dy) / pose.scale; return circle.y + circle.radius * (-x * s + y * c) }

    /** Descriptor de una celda, centrado con el promedio de todos los diseños y con norma 1. */
    fun at(cell: Int, mean: FloatArray): FloatArray = cache[cell] ?: FloatArray(SIZE).also { out ->
        val cx = START + (cell % GRID) * STEP; val cy = START + (cell / GRID) * STEP; var total = 0f; var n = 0
        for (v in -1..1) for (u in -1..1) {
            val x0 = max(0, cx + u * CELL - 3); val y0 = max(0, cy + v * CELL - 3); val x1 = min(N, cx + u * CELL - 3 + CELL); val y1 = min(N, cy + v * CELL - 3 + CELL)
            for (q in 0 until BINS) {
                val i = integral[q]; val sum = max(0f, i[y1 * (N + 1) + x1] - i[y0 * (N + 1) + x1] - i[y1 * (N + 1) + x0] + i[y0 * (N + 1) + x0])
                total += sum; out[n++] = sqrt(sum)
            }
        }
        val scale = 1 / sqrt(total + 40f); var norm = 0f
        for (i in out.indices) { out[i] = out[i] * scale - mean[cell * SIZE + i]; norm += out[i] * out[i] }
        norm = 1 / (sqrt(norm) + 1e-6f); for (i in out.indices) out[i] *= norm
        cache[cell] = out
    }

    companion object {
        const val N = 160; const val BINS = 8; const val GRID = 33; const val SIZE = 9 * BINS
        private const val START = 16; private const val STEP = 4; private const val CELL = 7
        private val fine = Smoothing.kernel(1.2f); private val wide = Smoothing.kernel(10f)
        fun unit(index: Int): Float = (START + index * STEP + .5f) / (N / 2) - 1
    }
}

internal object Smoothing {
    fun kernel(sigma: Float): FloatArray {
        val r = ceil(3 * sigma).toInt()
        val k = FloatArray(2 * r + 1) { exp(-(it - r) * (it - r) / (2 * sigma * sigma)) }
        val z = k.sum(); for (i in k.indices) k[i] /= z
        return k
    }
    /** Desenfoque separable de una imagen de n×n; repite el borde. */
    fun blur(a: FloatArray, n: Int, k: FloatArray, t: FloatArray) {
        val r = k.size / 2
        for (y in 0 until n) for (x in 0 until n) { var v = 0f; for (i in -r..r) { val q = x + i; v += k[i + r] * a[y * n + if (q < 0) 0 else if (q >= n) n - 1 else q] }; t[y * n + x] = v }
        for (y in 0 until n) for (x in 0 until n) { var v = 0f; for (i in -r..r) { val q = y + i; v += k[i + r] * t[(if (q < 0) 0 else if (q >= n) n - 1 else q) * n + x] }; a[y * n + x] = v }
    }
}

/**
 * Lo que mira la red: la moneda derecha en 72×72 con el contraste igualado por zonas, para que una
 * moneda opaca y gastada se vea parecida a una nueva. El borde queda fuera del cálculo.
 */
internal object CoinView {
    const val SIDE = 72
    private val kernel = Smoothing.kernel(6f)
    private val inside = BooleanArray(SIDE * SIDE) { val x = (it % SIDE + .5f) / SIDE * 2 - 1; val y = (it / SIDE + .5f) / SIDE * 2 - 1; x * x + y * y < .9f * .9f }
    private val coverage = FloatArray(SIDE * SIDE) { if (inside[it]) 1f else 0f }.also { blur(it, FloatArray(it.size)) }

    private fun blur(a: FloatArray, t: FloatArray) {
        val n = SIDE; val r = kernel.size / 2
        for (y in 0 until n) for (x in 0 until n) { var v = 0f; for (i in max(-r, -x)..min(r, n - 1 - x)) v += kernel[i + r] * a[y * n + x + i]; t[y * n + x] = v }
        for (y in 0 until n) for (x in 0 until n) { var v = 0f; for (i in max(-r, -y)..min(r, n - 1 - y)) v += kernel[i + r] * t[(y + i) * n + x]; a[y * n + x] = v }
    }

    fun of(g: GrayImage, circle: CoinCircle, pose: ReliefDescriptor.Pose): FloatArray {
        val n = SIDE; val w = g.width; val h = g.height; val c = cos(pose.rotation); val s = sin(pose.rotation); val r = circle.radius
        val k = ceil(2 * r / n / pose.scale).toInt().coerceIn(1, 5); val a = FloatArray(n * n); val t = FloatArray(n * n)
        for (i in a.indices) if (inside[i]) {
            var v = 0f
            for (j in 0 until k) for (q in 0 until k) {
                val x = ((i % n + (q + .5f) / k) / n * 2 - 1 - pose.dx) / pose.scale; val y = ((i / n + (j + .5f) / k) / n * 2 - 1 - pose.dy) / pose.scale
                val fx = (circle.x + r * (x * c + y * s) - .5f).coerceIn(0f, w - 1f); val fy = (circle.y + r * (-x * s + y * c) - .5f).coerceIn(0f, h - 1f)
                val x0 = fx.toInt(); val y0 = fy.toInt(); val x1 = min(x0 + 1, w - 1); val y1 = min(y0 + 1, h - 1); val u = fx - x0; val z = fy - y0
                v += (g.at(y0 * w + x0) * (1 - u) + g.at(y0 * w + x1) * u) * (1 - z) + (g.at(y1 * w + x0) * (1 - u) + g.at(y1 * w + x1) * u) * z
            }
            a[i] = v / (k * k)
        }
        val out = a.copyOf(); blur(a, t)
        var energy = 0.0; var count = 0
        for (i in a.indices) if (inside[i]) { out[i] -= a[i] / coverage[i]; a[i] = out[i] * out[i]; energy += a[i]; count++ } else a[i] = 0f
        val overall = (energy / count).toFloat(); blur(a, t)
        for (i in a.indices) if (inside[i]) out[i] = (out[i] / sqrt(a[i] / coverage[i] + .15f * overall + 1f)).coerceIn(-3f, 3f)
        return out
    }
}

/** Red neuronal entrenada con miles de versiones gastadas de cada moneda. Solo hace cuentas: no usa bibliotecas. */
internal class CoinNet(private val convolutions: List<Convolution>, private val hidden: Dense, private val output: Dense) {
    class Convolution(val kernel: Int, val stride: Int, val input: Int, val output: Int, val weights: FloatArray, val bias: FloatArray)
    class Dense(val input: Int, val output: Int, val weights: FloatArray, val bias: FloatArray)
    val classes: Int get() = output.output

    /** [scores]: un valor por diseño, más el escudo y «ninguna». [memory]: huella de esta pieza, con norma 1. */
    class Opinion(val scores: FloatArray, val memory: FloatArray)

    fun run(view: FloatArray): Opinion {
        var x = view; var side = CoinView.SIDE
        for (layer in convolutions) { val next = (side + layer.stride - 1) / layer.stride; x = convolve(x, side, next, layer); side = next }
        val h = dense(x, hidden); for (i in h.indices) if (h[i] < 0f) h[i] = 0f
        val scores = dense(h, output)
        var norm = 0f; for (v in h) norm += v * v
        norm = 1 / (sqrt(norm) + 1e-6f); for (i in h.indices) h[i] *= norm
        return Opinion(scores, h)
    }

    private fun convolve(x: FloatArray, side: Int, next: Int, l: Convolution): FloatArray {
        val out = FloatArray(next * next * l.output); val half = l.kernel / 2; val size = l.kernel * l.kernel * l.input; val patch = FloatArray(size); val row = l.kernel * l.input
        for (y in 0 until next) for (z in 0 until next) {
            patch.fill(0f)
            val left = z * l.stride - half; val first = max(0, -left); val last = min(l.kernel, side - left)
            for (j in 0 until l.kernel) {
                val yy = y * l.stride - half + j; if (yy < 0 || yy >= side) continue
                System.arraycopy(x, (yy * side + left + first) * l.input, patch, j * row + first * l.input, (last - first) * l.input)
            }
            val at = (y * next + z) * l.output
            for (o in 0 until l.output) { var v = l.bias[o]; val w = o * size; for (i in 0 until size) v += patch[i] * l.weights[w + i]; out[at + o] = if (v > 0f) v else 0f }
        }
        return out
    }
    private fun dense(x: FloatArray, l: Dense): FloatArray = FloatArray(l.output) { o -> var v = l.bias[o]; val w = o * l.input; for (i in 0 until l.input) v += x[i] * l.weights[w + i]; v }

    companion object {
        /** Pesos en 8 bits con una escala por salida. */
        private fun weights(data: DataInputStream, outputs: Int, size: Int): FloatArray {
            val scale = FloatArray(outputs) { data.readFloat() / 127f }; val raw = ByteArray(outputs * size); data.readFully(raw)
            return FloatArray(raw.size) { raw[it] * scale[it / size] }
        }
        fun read(data: DataInputStream): CoinNet {
            val layers = data.readInt(); require(layers in 1..20)
            val convolutions = List(layers) {
                val k = data.readInt(); val stride = data.readInt(); val input = data.readInt(); val out = data.readInt()
                require(k in 1..9 && stride in 1..4 && input in 1..512 && out in 1..512)
                Convolution(k, stride, input, out, weights(data, out, k * k * input), FloatArray(out) { data.readFloat() })
            }
            fun dense(): Dense { val input = data.readInt(); val out = data.readInt(); require(input in 1..20000 && out in 1..2000); return Dense(input, out, weights(data, out, input), FloatArray(out) { data.readFloat() }) }
            return CoinNet(convolutions, dense(), dense())
        }
    }
}

/**
 * Los puntos distintivos de cada diseño: lugares cuyo relieve se ve siempre en esa moneda y casi nunca
 * en las demás. Un punto cuenta si aparece cerca de donde debe y si su corrimiento es coherente con el resto.
 */
internal class PointMap(private val mean: FloatArray, private val cells: Array<IntArray>, private val limits: Array<FloatArray>, private val templates: Array<FloatArray>, private val weights: FloatArray) {
    fun check(relief: LocalRelief, design: Int): PointCheck {
        val cell = cells[design]; val limit = limits[design]; val template = templates[design]; val n = cell.size
        val dx = FloatArray(n); val dy = FloatArray(n); val u = FloatArray(n); val v = FloatArray(n); val hit = BooleanArray(n); var total = 0f
        for (p in 0 until n) {
            val row = cell[p] / GRID; val col = cell[p] % GRID; var best = -2f
            for (a in -REACH..REACH) for (b in -REACH..REACH) {
                val d = relief.at((row + a).coerceIn(0, GRID - 1) * GRID + (col + b).coerceIn(0, GRID - 1), mean)
                var s = 0f; val base = p * LocalRelief.SIZE; for (i in 0 until LocalRelief.SIZE) s += d[i] * template[base + i]
                if (s > best) { best = s; dx[p] = b.toFloat(); dy[p] = a.toFloat() }
            }
            total += best; hit[p] = best > limit[p]; u[p] = LocalRelief.unit(col); v[p] = LocalRelief.unit(row)
        }
        val kept = if (hit.count { it } >= 4) coherent(u, v, dx, dy, hit) else hit
        val step = 2f * 4 / LocalRelief.N
        return PointCheck(FloatArray(n) { relief.imageX(u[it] + dx[it] * step, v[it] + dy[it] * step) }, FloatArray(n) { relief.imageY(u[it] + dx[it] * step, v[it] + dy[it] * step) }, kept, total / n)
    }

    /** Ajusta un solo giro, escala y desplazamiento a los aciertos y descarta los que no encajan. */
    private fun coherent(u: FloatArray, v: FloatArray, dx: FloatArray, dy: FloatArray, hit: BooleanArray): BooleanArray {
        var kept = hit.copyOf()
        repeat(3) {
            if (kept.count { it } < 4) return kept
            val m = Array(4) { DoubleArray(5) }
            fun add(row: DoubleArray, value: Float) { for (i in 0..3) { for (j in 0..3) m[i][j] += row[i] * row[j]; m[i][4] += row[i] * value } }
            for (i in u.indices) if (kept[i]) { add(doubleArrayOf(u[i].toDouble(), -v[i].toDouble(), 1.0, 0.0), dx[i]); add(doubleArrayOf(v[i].toDouble(), u[i].toDouble(), 0.0, 1.0), dy[i]) }
            for (i in 0..3) m[i][i] += 1e-6
            for (i in 0..3) {
                val pivot = (i..3).maxByOrNull { abs(m[it][i]) }!!; val swap = m[i]; m[i] = m[pivot]; m[pivot] = swap
                for (r in 0..3) if (r != i) { val f = m[r][i] / m[i][i]; for (j in i..4) m[r][j] -= f * m[i][j] }
            }
            val t = DoubleArray(4) { m[it][4] / m[it][it] }
            kept = BooleanArray(u.size) { i ->
                val ex = t[0] * u[i] - t[1] * v[i] + t[2] - dx[i]; val ey = t[0] * v[i] + t[1] * u[i] + t[3] - dy[i]
                hit[i] && sqrt(ex * ex + ey * ey) < 1.5
            }
        }
        return kept
    }

    /** Evidencia a favor del diseño; 0 es el punto de equilibrio con «no es ninguna del catálogo». */
    fun evidence(similarity: Float, check: PointCheck, network: Float): Float {
        val share = check.hits.toFloat() / check.total
        return weights[0] * similarity + weights[1] * share + weights[2] * check.response + weights[3] * share * share + weights[4] * ln(network.coerceAtLeast(1e-6f)) - weights[5]
    }

    companion object {
        private const val GRID = LocalRelief.GRID
        private const val REACH = 2
        fun read(data: DataInputStream, designs: Int): PointMap {
            val positions = data.readInt(); val size = data.readInt(); val points = data.readInt()
            require(positions == GRID * GRID && size == LocalRelief.SIZE && points in 4..500)
            fun shorts(n: Int): ShortArray { val b = ByteArray(n * 2); data.readFully(b); return ShortArray(n).also { java.nio.ByteBuffer.wrap(b).asShortBuffer().get(it) } }
            val mean = shorts(positions * size).let { raw -> FloatArray(raw.size) { raw[it] / 32767f } }
            val cells = ArrayList<IntArray>(); val limits = ArrayList<FloatArray>(); val templates = ArrayList<FloatArray>()
            repeat(designs) {
                cells.add(shorts(points).let { raw -> IntArray(points) { raw[it].toInt().also { c -> require(c in 0 until positions) } } })
                limits.add(FloatArray(points) { data.readFloat() })
                val scale = FloatArray(points) { data.readFloat() / 127f }
                val raw = ByteArray(points * size); data.readFully(raw)
                templates.add(FloatArray(raw.size) { raw[it] * scale[it / size] })
            }
            return PointMap(mean, cells.toTypedArray(), limits.toTypedArray(), templates.toTypedArray(), FloatArray(6) { data.readFloat() })
        }
    }
}

internal class CoinClassifier private constructor(private val ids: List<String>, private val dims: Int, private val mean: FloatArray, private val projection: FloatArray, private val centers: Array<FloatArray>, private val points: PointMap, private val net: CoinNet, private val memories: List<Memory> = emptyList()) {
    /** Huella de una moneda que el usuario ya identificó. */
    private class Memory(val design: Int, val vector: FloatArray)

    private fun project(descriptor: FloatArray, out: FloatArray) {
        out.fill(0f)
        for (i in 0 until ReliefDescriptor.SIZE) { val v = descriptor[i] - mean[i]; val row = i * dims; for (d in 0 until dims) out[d] += v * projection[row + d] }
        normalize(out)
    }

    /** Busca giro y ajuste fino; [visit] recibe cada vector probado y devuelve su mejor puntaje. */
    private fun explore(field: ReliefDescriptor.Field, visit: (FloatArray, ReliefDescriptor.Pose) -> Float) {
        val descriptor = FloatArray(ReliefDescriptor.SIZE); val vector = FloatArray(dims)
        fun rate(pose: ReliefDescriptor.Pose): FloatArray { ReliefDescriptor.describe(field, pose, descriptor); project(descriptor, vector); return vector }
        val turns = List(TURNS) { ReliefDescriptor.Pose((2 * PI * it / TURNS).toFloat()) }
        val vectors = inParallel(turns.chunked(TURNS / 4)) { part ->
            val d = FloatArray(ReliefDescriptor.SIZE)
            part.map { pose -> FloatArray(dims).also { out -> ReliefDescriptor.describe(field, pose, d); project(d, out) } }
        }.flatten()
        val coarse = FloatArray(TURNS) { visit(vectors[it], turns[it]) }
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
                    val score = visit(rate(p), p); if (score > current) { current = score; next = p }
                }
                pose = next ?: break
            }
        }
    }

    /**
     * Candidatas ordenadas. El parecido general propone cómo está girada la moneda, la red neuronal da su
     * opinión y los puntos distintivos la comprueban. Si aun así queda en duda, [secondLook] prueba todos los
     * giros. Incluye [SHIELD] cuando se ve el lado del escudo.
     */
    fun rank(image: GrayImage, circle: CoinCircle, includeSilver: Boolean): List<CoinCandidate> {
        val field = ReliefDescriptor.field(image, circle.x, circle.y, circle.radius)
        val active = ids.indices.filter { includeSilver || !isSilver(ids[it]) }.toIntArray()
        val best = FloatArray(ids.size) { -1f }; val poses = arrayOfNulls<ReliefDescriptor.Pose>(ids.size)
        explore(field) { vector, pose ->
            var top = -1f
            for (c in active) { val s = dot(vector, centers[c]); if (s > best[c]) { best[c] = s; poses[c] = pose }; if (s > top) top = s }
            top
        }
        val byLikeness = active.sortedByDescending { best[it] }
        val views = ArrayList<ReliefDescriptor.Pose>()
        for (c in byLikeness.take(8)) { val pose = poses[c]!!; if (views.size < VIEWS && views.none { it.near(pose) }) views.add(pose) }
        val opinions = inParallel(views) { net.run(CoinView.of(image, circle, it)) }
        val opinion = FloatArray(ids.size); val seenIn = IntArray(ids.size); val known = FloatArray(ids.size)
        opinions.forEachIndexed { v, seen ->
            for (m in memories) known[m.design] = max(known[m.design], dot(m.vector, seen.memory))
            val share = shares(seen.scores, active)
            for (c in active) if (share[c] > opinion[c]) { opinion[c] = share[c]; seenIn[c] = v }
        }
        val chosen = (byLikeness.take(CHECKED) + active.sortedByDescending { opinion[it] }.take(3) + active.filter { recall(known[it]) > 0f }).distinct()
        val turned = chosen.map { c -> if (opinion[c] > .05f) views[seenIn[c]] else poses[c]!!.let { own -> views.firstOrNull { it.near(own) } ?: own } }
        val reliefs = turned.distinct().let { list -> list.zip(inParallel(list) { LocalRelief(image, circle, it) }).toMap() }
        val checked = chosen.mapIndexed { i, c ->
            val check = points.check(reliefs.getValue(turned[i]), c)
            CoinCandidate(ids[c], best[c], points.evidence(best[c], check, opinion[c]) + recall(known[c]), points = check)
        }
        val ranking = withCertainty(checked)
        val doubtful = verdict(ranking) != CoinVerdict.SURE
        return if (doubtful) secondLook(image, circle, field, active, ranking) else ranking
    }

    /** Probabilidad de cada diseño activo según la red; el resto queda en «ninguna», que es la última salida. */
    private fun shares(raw: FloatArray, active: IntArray): FloatArray {
        val top = max(raw[ids.size], active.maxOf { raw[it] })
        val total = exp(raw[ids.size] - top) + active.sumOf { exp(raw[it] - top).toDouble() }.toFloat()
        val out = FloatArray(ids.size); for (c in active) out[c] = exp(raw[c] - top) / total
        return out
    }

    private class Look(val pose: ReliefDescriptor.Pose, val share: FloatArray, val memory: FloatArray, val score: Float)

    /** Prueba la moneda en todos los giros con la red y afina los mejores según [score]. */
    private fun sweep(image: GrayImage, circle: CoinCircle, active: IntArray, keep: Int, score: (FloatArray) -> Float): List<Look> {
        fun look(poses: List<ReliefDescriptor.Pose>) = inParallel(poses) { pose -> net.run(CoinView.of(image, circle, pose)).let { seen -> val share = shares(seen.scores, active); Look(pose, share, seen.memory, score(share)) } }
        val all = look(List(SWEEP) { ReliefDescriptor.Pose((2 * PI * it / SWEEP).toFloat()) })
        val starts = ArrayList<Int>()
        for (i in all.indices.sortedByDescending { all[it].score }) {
            if (starts.any { val d = abs(it - i); min(d, SWEEP - d) <= 2 }) continue
            starts.add(i); if (starts.size == keep) break
        }
        return starts.map { start ->
            var best = all[start]
            for (turn in 0 until 2) {
                val o = best.pose
                val next = look(NUDGES.map { ReliefDescriptor.Pose(o.rotation + it[0], o.scale + it[1], o.dx + it[2], o.dy + it[3]) }).maxByOrNull { it.score }!!
                if (next.score <= best.score) break
                best = next
            }
            best
        }
    }

    /** Para las dudosas: quizá la moneda es conocida y solo se adivinó mal su giro. */
    private fun secondLook(image: GrayImage, circle: CoinCircle, field: ReliefDescriptor.Field, active: IntArray, first: List<CoinCandidate>): List<CoinCandidate> {
        val looks = sweep(image, circle, active, keep = 2) { share -> share.max() }
        val merged = LinkedHashMap<String, CoinCandidate>(); first.forEach { merged[it.coinId] = it }
        val descriptor = FloatArray(ReliefDescriptor.SIZE); val vector = FloatArray(dims)
        val reliefs = looks.map { lazy { LocalRelief(image, circle, it.pose) } }
        val leaders = active.sortedByDescending { c -> looks.maxOf { it.share[c] } }.take(3)
        for (c in (leaders + memories.map { it.design }.filter { it in active }).distinct()) {
            val v = looks.indices.maxByOrNull { looks[it].share[c] }!!; val share = looks[v].share[c]
            val likeness = memories.filter { it.design == c }.maxOfOrNull { m -> looks.maxOf { dot(m.vector, it.memory) } } ?: 0f
            if (share <= .03f && recall(likeness) <= 0f) continue
            ReliefDescriptor.describe(field, looks[v].pose, descriptor); project(descriptor, vector)
            val previous = merged[ids[c]]; val similarity = max(dot(vector, centers[c]), previous?.similarity ?: -1f)
            val check = points.check(reliefs[v].value, c)
            val candidate = CoinCandidate(ids[c], similarity, points.evidence(similarity, check, share) + recall(likeness), points = check)
            if (previous == null || candidate.evidence > previous.evidence) merged[ids[c]] = candidate
        }
        return withCertainty(merged.values.toList())
    }

    class Lesson(val coinId: String, val vector: FloatArray, val similarity: Float, val memory: FloatArray)

    /** Convierte una foto confirmada por el usuario en una lección para ese diseño. */
    fun study(image: GrayImage, circle: CoinCircle, coinId: String): Lesson? {
        val index = ids.indexOf(coinId); if (index < 0) return null
        val look = sweep(image, circle, ids.indices.toList().toIntArray(), keep = 1) { it[index] }.single()
        val descriptor = FloatArray(ReliefDescriptor.SIZE); val vector = FloatArray(dims)
        ReliefDescriptor.describe(ReliefDescriptor.field(image, circle.x, circle.y, circle.radius), look.pose, descriptor); project(descriptor, vector)
        return Lesson(coinId, vector, dot(vector, centers[index]), look.memory)
    }

    /** Acerca cada diseño a las fotos reales del usuario y recuerda la huella de cada pieza que confirmó. */
    fun withLessons(lessons: List<Lesson>): CoinClassifier {
        val updated = Array(centers.size) { centers[it].copyOf() }
        lessons.filter { it.similarity >= MIN_LESSON }.groupBy { it.coinId }.forEach { (id, group) ->
            val index = ids.indexOf(id); if (index < 0) return@forEach
            val center = updated[index]
            group.sortedByDescending { it.similarity }.take(5).forEach { lesson -> for (d in 0 until dims) center[d] += LESSON_WEIGHT * lesson.vector[d] }
            normalize(center)
        }
        val remembered = lessons.filter { it.similarity >= MIN_MEMORY && it.coinId in ids }.map { Memory(ids.indexOf(it.coinId), it.memory) }
        return CoinClassifier(ids, dims, mean, projection, updated, points, net, remembered)
    }

    /** Cómo está puesta una moneda ya identificada; [share] es cuánto la reconoce la red en esa postura. */
    class Placement(val circle: CoinCircle, val pose: ReliefDescriptor.Pose, val share: Float)

    /** Busca el giro con el que el dibujo de [coinId] queda derecho. */
    fun place(image: GrayImage, circle: CoinCircle, coinId: String): Placement? {
        val index = ids.indexOf(coinId); if (index < 0) return null
        val look = sweep(image, circle, ids.indices.toList().toIntArray(), keep = 1) { it[index] }.single()
        return Placement(circle, look.pose, look.share[index])
    }

    val coinIds: List<String> get() = ids.filter { it != SHIELD }

    companion object {
        const val SHIELD = "anverso"
        private const val TURNS = 60
        /** Giros que prueba el segundo vistazo, uno cada 10°. */
        private const val SWEEP = 36
        private const val LESSON_WEIGHT = .35f
        const val MIN_LESSON = .45f
        private const val MIN_MEMORY = .2f
        /** Otro diseño casi nunca supera 0,67 de parecido con una huella; la misma pieza ronda 0,9. */
        private fun recall(likeness: Float): Float = 6f * ((likeness - .7f) / .2f).coerceIn(0f, 1f)
        /** Diseños parecidos que pasan a la comprobación por puntos; la red puede añadir hasta tres más. */
        private const val CHECKED = 5
        /** Giros distintos que revisa la red. */
        private const val VIEWS = 6
        /** Reparte el trabajo entre núcleos; el resultado conserva el orden. */
        private val workers = java.util.concurrent.Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors().coerceIn(1, 4)) { task -> Thread(task, "monedas").apply { isDaemon = true } }
        private fun <A, B> inParallel(items: List<A>, work: (A) -> B): List<B> {
            if (items.size < 2) return items.map(work)
            val rest = items.drop(1).map { item -> workers.submit(java.util.concurrent.Callable { work(item) }) }
            return listOf(work(items[0])) + rest.map { it.get() }
        }
        // Certezas calibradas con fotos simuladas; ver experiments/reconocedor/README.md.
        const val SURE = .9f
        const val SURE_LIVE = .95f
        const val NOTHING = .12f
        private val TILT = Math.toRadians(3.0).toFloat()
        private val STEPS = arrayOf(
            floatArrayOf(TILT, 0f, 0f, 0f), floatArrayOf(-TILT, 0f, 0f, 0f), floatArrayOf(0f, .05f, 0f, 0f), floatArrayOf(0f, -.05f, 0f, 0f),
            floatArrayOf(0f, 0f, .05f, 0f), floatArrayOf(0f, 0f, -.05f, 0f), floatArrayOf(0f, 0f, 0f, .05f), floatArrayOf(0f, 0f, 0f, -.05f)
        )
        private val NUDGES = Math.toRadians(5.0).toFloat().let { a -> listOf(
            floatArrayOf(a, 0f, 0f, 0f), floatArrayOf(-a, 0f, 0f, 0f), floatArrayOf(0f, .04f, 0f, 0f), floatArrayOf(0f, -.04f, 0f, 0f),
            floatArrayOf(0f, 0f, .04f, 0f), floatArrayOf(0f, 0f, -.04f, 0f), floatArrayOf(0f, 0f, 0f, .04f), floatArrayOf(0f, 0f, 0f, -.04f)
        ) }
        fun isSilver(coinId: String) = coinId.startsWith("bic-") || coinId.startsWith("pla-")
        private fun dot(a: FloatArray, b: FloatArray): Float { var s = 0f; for (i in a.indices) s += a[i] * b[i]; return s }
        private fun normalize(a: FloatArray) { val n = 1 / (sqrt(dot(a, a)) + 1e-9f); for (i in a.indices) a[i] *= n }

        /** Reparte la certeza entre las candidatas y «no es ninguna del catálogo», que vale 0. */
        fun withCertainty(candidates: List<CoinCandidate>): List<CoinCandidate> {
            val top = max(0f, candidates.maxOfOrNull { it.evidence } ?: 0f)
            val total = exp(-top) + candidates.sumOf { exp(it.evidence - top).toDouble() }.toFloat()
            return candidates.map { it.copy(certainty = exp(it.evidence - top) / total) }.sortedByDescending { it.certainty }
        }

        fun verdict(ranking: List<CoinCandidate>, sure: Float = SURE): CoinVerdict {
            val first = ranking.firstOrNull() ?: return CoinVerdict.UNKNOWN
            return when {
                first.certainty < NOTHING -> CoinVerdict.UNKNOWN
                first.coinId == SHIELD && first.certainty >= .5f -> CoinVerdict.SHIELD
                first.coinId != SHIELD && first.certainty >= sure -> CoinVerdict.SURE
                else -> CoinVerdict.DOUBTFUL
            }
        }

        /** Formato 3: versión, clases, dimensiones, ids, matrices en float32 big-endian, puntos distintivos y red. */
        fun read(input: InputStream): CoinClassifier = DataInputStream(input.buffered(1 shl 16)).use { data ->
            require(data.readInt() == 3) { "Modelo incompatible" }
            val classes = data.readInt(); val dims = data.readInt()
            require(classes in 2..2000 && dims in 1..1000 && data.readInt() == ReliefDescriptor.SIZE)
            val ids = List(classes) { data.readUTF() }
            fun floats(n: Int): FloatArray {
                val bytes = ByteArray(n * 4); data.readFully(bytes)
                return FloatArray(n).also { java.nio.ByteBuffer.wrap(bytes).asFloatBuffer().get(it) }
            }
            CoinClassifier(ids, dims, floats(ReliefDescriptor.SIZE), floats(ReliefDescriptor.SIZE * dims), Array(classes) { floats(dims) }, PointMap.read(data, classes), CoinNet.read(data).also { require(it.classes == classes + 1) })
        }
    }
}

/**
 * Junta lo visto en varias tomas seguidas: una sola puede tener reflejo o desenfoque, pero la moneda
 * correcta suma evidencia en todas y las parecidas no.
 */
internal class EvidenceAccumulator {
    private val total = HashMap<String, Float>()
    private var frames = 0
    private var missing = 0

    /** Devuelve la certeza acumulada, o una lista vacía si no hay moneda. */
    fun add(ranking: List<CoinCandidate>?): List<CoinCandidate> {
        if (ranking.isNullOrEmpty()) { if (++missing >= 2) reset(); return emptyList() }
        missing = 0
        // Si esta toma muestra con claridad otro diseño, es que cambiaron la moneda.
        val now = ranking.first(); val leader = total.maxByOrNull { it.value }?.key
        if (leader != null && now.coinId != leader && now.certainty >= CoinClassifier.SURE) reset()
        val seen = ranking.associateBy { it.coinId }
        val floor = FLOOR * WEIGHT * geometric(frames)
        for (id in total.keys + seen.keys) total[id] = DECAY * (total[id] ?: floor) + WEIGHT * max(FLOOR, seen[id]?.evidence ?: FLOOR)
        frames++
        return CoinClassifier.withCertainty(total.map { (id, evidence) -> seen[id]?.copy(evidence = evidence) ?: CoinCandidate(id, 0f, evidence) })
    }
    /** Tomas seguidas que se han juntado de esta moneda. */
    val count: Int get() = frames
    fun reset() { total.clear(); frames = 0; missing = 0 }
    private fun geometric(n: Int): Float { var sum = 0f; repeat(n) { sum = DECAY * sum + 1 }; return sum }

    private companion object { const val WEIGHT = .7f; const val DECAY = .9f; const val FLOOR = -6f }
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

/**
 * Convierte la foto de una moneda en una imagen pareja: derecha, con la misma luz y el mismo tono de metal
 * que las demás. Solo hace cuentas, sin Android, para poder probarla.
 */
internal object CoinTone {
    /** [pixels] en ARGB, con el fondo transparente. [detail] baja cuando la foto salió movida o desenfocada. */
    class Result(val side: Int, val pixels: IntArray, val detail: Float)

    fun render(g: GrayImage, at: CoinClassifier.Placement, silver: Boolean, side: Int = 480): Result {
        val w = g.width; val h = g.height; val c = cos(at.pose.rotation); val s = sin(at.pose.rotation); val r = at.circle.radius
        val n = side * side; val light = FloatArray(n); val inside = FloatArray(n); val radius = FloatArray(n)
        for (i in 0 until n) {
            val u = (i % side + .5f) / side * 2 - 1; val v = (i / side + .5f) / side * 2 - 1
            radius[i] = sqrt(u * u + v * v); if (radius[i] < .955f) inside[i] = 1f
            // Se recorta un poco el borde: ahí suele colarse el fondo de la foto.
            val x = (u * .965f - at.pose.dx) / at.pose.scale; val y = (v * .965f - at.pose.dy) / at.pose.scale
            val fx = (at.circle.x + r * (x * c + y * s) - .5f).coerceIn(0f, w - 1f); val fy = (at.circle.y + r * (-x * s + y * c) - .5f).coerceIn(0f, h - 1f)
            val x0 = fx.toInt(); val y0 = fy.toInt(); val x1 = min(x0 + 1, w - 1); val y1 = min(y0 + 1, h - 1); val a = fx - x0; val b = fy - y0
            light[i] = (g.at(y0 * w + x0) * (1 - a) + g.at(y0 * w + x1) * a) * (1 - b) + (g.at(y1 * w + x0) * (1 - a) + g.at(y1 * w + x1) * a) * b
        }
        // La luz general de la escena es lo que queda al desenfocar mucho; el relieve es la diferencia.
        val glow = FloatArray(n) { light[it] * inside[it] }; soften(glow, side, side / 11); val cover = inside.copyOf(); soften(cover, side, side / 11)
        for (i in 0 until n) glow[i] /= max(cover[i], 1e-3f)
        val relief = FloatArray(n) { light[it] - glow[it] }
        var count = 0; var sum = 0f; var square = 0f; var scene = 0f
        for (i in 0 until n) if (inside[i] > 0f) { count++; sum += relief[i]; square += relief[i] * relief[i]; scene += glow[i] }
        val spread = sqrt(max(square / count - (sum / count) * (sum / count), 0f)); scene /= count
        val fine = relief.copyOf(); soften(fine, side, side / 160)
        var sharp = 0f; for (i in 0 until n) if (radius[i] < .8f) { val d = relief[i] - fine[i]; sharp += d * d }
        val gain = min(3.4f, 33f / max(spread, 1f)); val green = if (silver) .99f else .955f; val blue = if (silver) .985f else .86f
        val pixels = IntArray(n) { i ->
            val alpha = (((.972f - radius[i]) * side / 2 + .5f).coerceIn(0f, 1f) * 255).toInt()
            val v = (168 + relief[i] * gain + (glow[i] - scene) * .3f + (i / side + i % side - side) * -.033f).coerceIn(8f, 253f)
            (alpha shl 24) or (v.toInt() shl 16) or ((v * green).toInt() shl 8) or (v * blue).toInt()
        }
        return Result(side, pixels, sqrt(sharp / count) / max(spread, 1f))
    }

    /** Desenfoque rápido: tres promedios seguidos de ancho 2·[reach]+1. */
    private fun soften(a: FloatArray, n: Int, reach: Int) {
        val r = max(1, reach); val line = FloatArray(n); val size = 2 * r + 1f
        fun pass(start: Int, step: Int) {
            for (i in 0 until n) line[i] = a[start + i * step]
            var v = 0f; for (i in -r..r) v += line[i.coerceIn(0, n - 1)]
            for (i in 0 until n) { a[start + i * step] = v / size; v += line[min(i + r + 1, n - 1)] - line[max(i - r, 0)] }
        }
        repeat(3) { for (y in 0 until n) pass(y * n, 1); for (x in 0 until n) pass(x, n) }
    }
}
