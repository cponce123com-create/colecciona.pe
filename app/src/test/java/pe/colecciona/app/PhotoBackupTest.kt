package pe.colecciona.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.room.Room
import kotlinx.coroutines.runBlocking
import java.io.File
import org.json.JSONObject
import org.json.JSONArray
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
    @Test fun interruptedUncommittedRestoreDeletesOnlyAddedFiles() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, CollectionDatabase::class.java).allowMainThreadQueries().build()
        val folder = File(context.filesDir, "coin-references").apply { mkdirs() }
        val photo = File(folder, "rop-01_aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa.png")
        val journal = File(context.filesDir, "photo-restore-journal.json")
        try {
            photo.writeText("partial")
            journal.writeText(JSONObject().put("operation", "op1").put("files", JSONArray(listOf(photo.name))).toString())
            PhotoBackup.recover(context, db.counts())
            assertFalse(photo.exists()); assertFalse(journal.exists())
        } finally { photo.delete(); journal.delete(); db.close() }
    }
    @Test fun committedRestoreKeepsAddedFiles() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, CollectionDatabase::class.java).allowMainThreadQueries().build()
        val folder = File(context.filesDir, "coin-references").apply { mkdirs() }
        val photo = File(folder, "rop-01_bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb.png")
        val journal = File(context.filesDir, "photo-restore-journal.json")
        try {
            photo.writeText("done")
            db.counts().restoreWithCommit(listOf(CollectionCount("rop-01", 4)), "op2")
            journal.writeText(JSONObject().put("operation", "op2").put("files", JSONArray(listOf(photo.name))).toString())
            PhotoBackup.recover(context, db.counts())
            assertTrue(photo.exists()); assertFalse(journal.exists())
        } finally { photo.delete(); journal.delete(); db.close() }
    }
    @Test fun restoringTheSameCopyTwiceDoesNotDuplicatePhotos() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, CollectionDatabase::class.java).allowMainThreadQueries().build()
        val folder = File(context.filesDir, "coin-references").apply { deleteRecursively(); mkdirs() }
        fun copy(turn: Int): PhotoBackup.Prepared {
            val directory = File(context.cacheDir, "restore-test-$turn").apply { mkdirs() }
            // La copia ya trae una foto repetida, y otra igual con distinto diseño que sí se conserva.
            val files = listOf("rop-01_a1.png" to "uno", "rop-01_a2.png" to "uno", "rop-02_a3.png" to "uno").map { (name, text) -> File(directory, name).apply { writeText(text) } }
            return PhotoBackup.Prepared(listOf(CollectionCount("rop-01", 1)), directory, files)
        }
        try {
            repeat(2) { PhotoBackup.restore(context, db.counts(), copy(it)) }
            assertEquals(listOf("rop-01", "rop-02"), folder.listFiles()!!.map { it.name.substringBefore('_') }.sorted())
        } finally { folder.deleteRecursively(); CoinReferences.invalidate(); db.close() }
    }
    @Test fun tooManyPhotosNeverBlockTheCopy() {
        val folder = File(context.filesDir, "coin-references").apply { deleteRecursively(); mkdirs() }
        val picture = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888)
        listOf("rop-01", "rop-01", "rop-01", "fau-02").forEachIndexed { i, id -> File(folder, "${id}_0000000$i.png").apply { outputStream().use { picture.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }; setLastModified(1_000_000L * (i + 1)) } }
        CoinReferences.invalidate(); val one = folder.listFiles()!!.first().length()
        try {
            val out = ByteArrayOutputStream(); val done = PhotoBackup.export(context, listOf(CollectionCount("rop-01", 3)), out, limit = one * 2)
            assertEquals(PhotoBackup.Exported(photos = 2, left = 2), done)
            // Entra una de cada diseño antes que las repetidas de uno solo.
            val copy = PhotoBackup.prepare(context, ByteArrayInputStream(out.toByteArray()))
            try { assertEquals(3, copy.counts.single().quantity); assertEquals(setOf("rop-01_00000002.png", "fau-02_00000003.png"), copy.files.map { it.name }.toSet()) } finally { copy.directory.deleteRecursively() }
        } finally { folder.deleteRecursively(); CoinReferences.invalidate() }
    }
}
