package pe.colecciona.app

import org.junit.Assert.*
import org.junit.Test

class DetectionGeometryTest {
    private fun box(l: Int, t: Int, r: Int, b: Int) = DetectionGeometry.Box(l, t, r, b)
    @Test fun clipsAndSuppressesDuplicates() {
        val result = DetectionGeometry.filter(listOf(box(-10, -10, 100, 100), box(0, 0, 100, 100), box(100, 0, 150, 50)), 200, 200)
        assertEquals(listOf(box(0, 0, 100, 100), box(100, 0, 150, 50)), result)
    }
    @Test fun limitsResultsAndRejectsTinyBoxes() {
        val boxes = (0..9).map { box(it * 40, 0, it * 40 + 30, 30) } + box(0, 0, 2, 2)
        assertEquals(5, DetectionGeometry.filter(boxes, 500, 100).size)
        assertTrue(DetectionGeometry.filter(listOf(box(0, 0, 2, 2)), 100, 100).isEmpty())
    }
    @Test fun overlapDoesNotAutomaticallySuppressDistinctCoins() {
        val a = box(0, 0, 100, 100); val b = box(35, 0, 135, 100)
        assertEquals(2, DetectionGeometry.filter(listOf(a, b), 200, 200).size)
        assertEquals(1.0, DetectionGeometry.intersectionOverUnion(a, a), .0001)
    }
    @Test fun fitsLandscapeImageIntoPortraitView() {
        val result = DetectionGeometry.fit(box(100, 50, 300, 150), 400, 200, 200f, 300f)
        assertEquals(50f, result.left, .001f)
        assertEquals(125f, result.top, .001f)
        assertEquals(100f, result.width, .001f)
        assertEquals(50f, result.height, .001f)
    }
}
