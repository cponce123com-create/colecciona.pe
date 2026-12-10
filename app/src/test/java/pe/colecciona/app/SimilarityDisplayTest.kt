package pe.colecciona.app

import org.junit.Assert.assertEquals
import org.junit.Test

class SimilarityDisplayTest {
    @Test fun similarityClampsAndHandlesInvalidValues() {
        assertEquals(42, SimilarityDisplay.percent(.42))
        assertEquals(0, SimilarityDisplay.percent(-.3))
        assertEquals(100, SimilarityDisplay.percent(1.3))
        assertEquals(0, SimilarityDisplay.percent(Double.NaN))
    }
}
