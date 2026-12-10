package pe.colecciona.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoinMatcherTest {
    @Test fun correlationIsExposureInvariant() {
        val sample = IntArray(256) { (it * 17) % 100 }
        val brighter = IntArray(256) { sample[it] * 2 + 20 }
        assertEquals(1.0, CoinMatcher.correlation(sample, brighter), .00001)
        assertEquals(0.0, CoinMatcher.correlation(sample, IntArray(256) { 10 }), .0)
    }
    @Test fun fourRotationsRestoreImage() {
        val sample = IntArray(256) { it }
        var rotated = sample
        repeat(4) { rotated = CoinMatcher.rotate90(rotated) }
        assertTrue(sample.contentEquals(rotated))
    }
}
