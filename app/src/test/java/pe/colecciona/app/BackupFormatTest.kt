package pe.colecciona.app

import org.junit.Assert.*
import org.junit.Test

class BackupFormatTest {
    @Test fun readsLegacyVersionOne() {
        val json = """{"format":"colecciona-collection","version":1,"counts":{"rop-01":2}}"""
        assertEquals(listOf(CollectionCount("rop-01", 2)), BackupFormat.decode(json))
    }
    @Test fun versionTwoRoundTrip() {
        val coins = listOf(CollectionCount("rop-01", 2), CollectionCount("fau-05", 1))
        val data = BackupFormat.encode(coins)
        assertTrue(data.contains("\"version\": 2"))
        assertEquals(coins.toSet(), BackupFormat.decode(data).toSet())
    }
    @Test fun refusesUnknownOrNegativeCounts() {
        assertThrows(IllegalArgumentException::class.java) { BackupFormat.decode("""{"format":"colecciona-collection","version":2,"counts":{"rop-01":-1}}""") }
        assertThrows(IllegalArgumentException::class.java) { BackupFormat.decode("""{"format":"colecciona-collection","version":2,"counts":{"other-01":1}}""") }
    }
    @Test fun refusesUnsupportedPhotoPayload() {
        assertThrows(IllegalArgumentException::class.java) { BackupFormat.decode("""{"format":"colecciona-collection","version":2,"counts":{},"photos":[]}""") }
    }
}
