package pe.colecciona.app

import org.junit.Assert.*
import org.junit.Test

class CircleDetectorTest {
    @Test fun findsContrastingCircle() {
        val width = 96
        val pixels = IntArray(width * width) { i ->
            val x = i % width - 48; val y = i / width - 48
            if (x * x + y * y <= 29 * 29) 220 else 20
        }
        val circle = CircleDetector.detect(pixels, width, width)
        assertNotNull(circle)
        assertTrue(kotlin.math.abs(circle!!.x - 48) <= 5)
        assertTrue(kotlin.math.abs(circle.y - 48) <= 5)
        assertTrue(kotlin.math.abs(circle.radius - 29) <= 5)
    }
    @Test fun rejectsFlatImage() {
        assertNull(CircleDetector.detect(IntArray(96 * 96) { 128 }, 96, 96))
    }
    @Test fun rejectsStraightEdge() {
        assertNull(CircleDetector.detect(IntArray(96 * 96) { if (it % 96 < 48) 0 else 255 }, 96, 96))
    }
    @Test fun findsOffCenterCircle() {
        val width = 96
        val pixels = IntArray(width * width) { i ->
            val x = i % width - 39; val y = i / width - 54
            if (x * x + y * y <= 22 * 22) 210 else 20
        }
        val circle = CircleDetector.detect(pixels, width, width)
        assertNotNull(circle)
        assertTrue(kotlin.math.abs(circle!!.x - 39) <= 5)
        assertTrue(kotlin.math.abs(circle.y - 54) <= 5)
    }

}
