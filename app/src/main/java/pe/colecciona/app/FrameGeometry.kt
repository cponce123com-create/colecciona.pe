package pe.colecciona.app

/** Maps the centred 70% guide of a FILL_CENTER preview to an upright camera frame. */
internal object FrameGeometry {
    data class Bounds(val left: Int, val top: Int, val right: Int, val bottom: Int)
    fun guide(frameWidth: Int, frameHeight: Int, viewWidth: Int, viewHeight: Int): Bounds {
        require(frameWidth > 0 && frameHeight > 0 && viewWidth > 0 && viewHeight > 0)
        val scale = maxOf(viewWidth.toDouble() / frameWidth, viewHeight.toDouble() / frameHeight)
        val side = ((minOf(viewWidth, viewHeight) * .70) / scale).toInt().coerceIn(1, minOf(frameWidth, frameHeight))
        val left = (frameWidth - side) / 2
        val top = (frameHeight - side) / 2
        return Bounds(left, top, left + side, top + side)
    }
    /** Transforma un rectángulo vertical a coordenadas del fotograma original. */
    fun toRaw(bounds: Bounds, rawWidth: Int, rawHeight: Int, rotation: Int): Bounds {
        require(rawWidth > 0 && rawHeight > 0)
        return when (rotation) {
            0 -> bounds
            90 -> Bounds(bounds.top, rawHeight - bounds.right, bounds.bottom, rawHeight - bounds.left)
            180 -> Bounds(rawWidth - bounds.right, rawHeight - bounds.bottom, rawWidth - bounds.left, rawHeight - bounds.top)
            270 -> Bounds(rawWidth - bounds.bottom, bounds.left, rawWidth - bounds.top, bounds.right)
            else -> throw IllegalArgumentException("Rotación no admitida: $rotation")
        }.also { require(it.left >= 0 && it.top >= 0 && it.right <= rawWidth && it.bottom <= rawHeight && it.right > it.left && it.bottom > it.top) }
    }

}
