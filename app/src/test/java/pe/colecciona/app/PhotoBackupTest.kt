package pe.colecciona.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class PhotoBackupTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private fun zip(vararg entries: Pair<String, String>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip -> entries.forEach { (name, value) ->
            zip.putNextEntry(ZipEntry(name)); zip.write(value.toByteArray()); zip.closeEntry()
        } }
        return out.toByteArray()
    }
    private val manifest = """{"format":"colecciona-collection","version":2,"counts":{"rop-01":2}}"""
    @Test fun acceptsCountsOnlyZip() {
        val prepared = PhotoBackup.prepare(context, ByteArrayInputStream(zip("collection.json" to manifest)))
        try { assertEquals(2, prepared.counts.single().quantity); assertTrue(prepared.files.isEmpty()) }
        finally { prepared.directory.deleteRecursively() }
    }
    @Test fun rejectsTraversal() {
        assertThrows(IllegalArgumentException::class.java) {
            PhotoBackup.prepare(context, ByteArrayInputStream(zip("collection.json" to manifest, "photos/../evil.png" to "bad")))
        }
    }
    @Test fun rejectsInvalidImage() {
        assertThrows(IllegalArgumentException::class.java) {
            PhotoBackup.prepare(context, ByteArrayInputStream(zip("collection.json" to manifest, "photos/rop-01_a123.png" to "bad")))
        }
    }
}
