package pe.colecciona.app

import org.junit.Assert.*
import org.junit.Test

class LiveEvidenceTest {
    @Test fun requiresStableSeparatedCandidatesAndResets() {
        val evidence = LiveEvidence()
        fun candidates(a: Double, b: Double) = listOf(CoinMatcher.Suggestion("a", a), CoinMatcher.Suggestion("b", b))
        assertFalse(evidence.observe(candidates(.8, .6)))
        assertFalse(evidence.observe(candidates(.8, .6)))
        assertTrue(evidence.observe(candidates(.8, .6)))
        assertFalse(evidence.observe(candidates(.8, .79)))
        assertFalse(evidence.observe(candidates(.8, .6)))
        assertFalse(evidence.observe(emptyList()))
        assertFalse(evidence.observe(candidates(.5, .2)))
    }
}
