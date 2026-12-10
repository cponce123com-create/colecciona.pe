package pe.colecciona.app

import org.junit.Assert.*
import org.junit.Test

class FrameGeometryTest {
    @Test fun centreCropAccountsForPreviewFill() {
        val rect = FrameGeometry.guide(1080, 1920, 1000, 1000)
        assertEquals(162, rect.left)
        assertEquals(582, rect.top)
        assertEquals(918, rect.right)
        assertEquals(1338, rect.bottom)
    }
    @Test fun boundsStayInsideWideFrame() {
        val rect = FrameGeometry.guide(1920, 1080, 1000, 1800)
        assertTrue(rect.left >= 0 && rect.top >= 0 && rect.right <= 1920 && rect.bottom <= 1080)
        assertEquals(rect.right - rect.left, rect.bottom - rect.top)
    }
    @Test fun transformsUprightBoundsToOriginalForEveryRotation() {
        val b = FrameGeometry.Bounds(10, 20, 30, 40)
        assertEquals(FrameGeometry.Bounds(10, 20, 30, 40), FrameGeometry.toRaw(b, 100, 80, 0))
        assertEquals(FrameGeometry.Bounds(20, 50, 40, 70), FrameGeometry.toRaw(b, 100, 80, 90))
        assertEquals(FrameGeometry.Bounds(70, 40, 90, 60), FrameGeometry.toRaw(b, 100, 80, 180))
        assertEquals(FrameGeometry.Bounds(60, 10, 80, 30), FrameGeometry.toRaw(b, 100, 80, 270))
    }

}
