package pe.colecciona.app

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class CollectionMigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val name = "migration-test.db"
    @After fun clean() { context.deleteDatabase(name) }

    @Test fun upgradesExistingV1DatabaseAndKeepsCounts() = runBlocking {
        context.deleteDatabase(name)
        val file = context.getDatabasePath(name)
        file.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE IF NOT EXISTS collection_counts (coinId TEXT NOT NULL PRIMARY KEY, quantity INTEGER NOT NULL)")
            db.execSQL("INSERT INTO collection_counts (coinId, quantity) VALUES ('rop-01', 3), ('fau-05', 1)")
            db.version = 1
        }
        val db = Room.databaseBuilder(context, CollectionDatabase::class.java, name)
            .allowMainThreadQueries().addMigrations(CollectionDatabase.MIGRATION_1_2, CollectionDatabase.MIGRATION_2_3).build()
        try {
            val rows = db.counts().observeCounts().first().associateBy { it.coinId }
            assertEquals(3, rows.getValue("rop-01").quantity)
            assertEquals(1, rows.getValue("fau-05").quantity)
            assertNull(rows.getValue("rop-01").notes)
            db.counts().remove("fau-05")
            db.counts().remove("fau-05")
            assertEquals(0, db.counts().observeCounts().first().first { it.coinId == "fau-05" }.quantity)
        } finally { db.close() }
    }
}
