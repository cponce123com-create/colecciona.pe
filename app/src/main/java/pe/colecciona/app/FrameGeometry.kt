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
}
