package pe.colecciona.app

/** Geometry only: scores from ML Kit generic object detection are not coin probabilities. */
internal object DetectionGeometry {
    data class Box(val left: Int, val top: Int, val right: Int, val bottom: Int) {
        val width get() = (right - left).coerceAtLeast(0)
        val height get() = (bottom - top).coerceAtLeast(0)
        val area get() = width.toLong() * height
    }
    data class ViewBox(val left: Float, val top: Float, val width: Float, val height: Float)

    fun intersectionOverUnion(a: Box, b: Box): Double {
        val intersection = (minOf(a.right, b.right) - maxOf(a.left, b.left)).coerceAtLeast(0).toLong() *
            (minOf(a.bottom, b.bottom) - maxOf(a.top, b.top)).coerceAtLeast(0)
        val union = a.area + b.area - intersection
        return if (union <= 0) 0.0 else intersection.toDouble() / union
    }

    /** Clips bounds and suppresses near-duplicates; order is detector order, not confidence. */
    fun filter(boxes: List<Box>, imageWidth: Int, imageHeight: Int, limit: Int = 5, overlap: Double = .85): List<Box> {
        require(imageWidth > 0 && imageHeight > 0 && limit > 0 && overlap in 0.0..1.0)
        val minSide = (minOf(imageWidth, imageHeight) / 50).coerceAtLeast(16)
        val accepted = mutableListOf<Box>()
        for (box in boxes) {
            val c = Box(box.left.coerceIn(0, imageWidth), box.top.coerceIn(0, imageHeight), box.right.coerceIn(0, imageWidth), box.bottom.coerceIn(0, imageHeight))
            if (c.width < minSide || c.height < minSide) continue
            if (accepted.any { intersectionOverUnion(it, c) >= overlap }) continue
            accepted.add(c)
            if (accepted.size == limit) break
        }
        return accepted
    }

    /** Maps an upright bitmap to a centered ContentScale.Fit canvas. */
    fun fit(box: Box, imageWidth: Int, imageHeight: Int, viewWidth: Float, viewHeight: Float): ViewBox {
        require(imageWidth > 0 && imageHeight > 0 && viewWidth > 0 && viewHeight > 0)
        val scale = minOf(viewWidth / imageWidth, viewHeight / imageHeight)
        val x = (viewWidth - imageWidth * scale) / 2f
        val y = (viewHeight - imageHeight * scale) / 2f
        return ViewBox(x + box.left * scale, y + box.top * scale, box.width * scale, box.height * scale)
    }
}
