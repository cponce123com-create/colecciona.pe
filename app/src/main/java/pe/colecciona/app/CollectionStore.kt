package pe.colecciona.app

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "collection_counts")
data class CollectionCount(@PrimaryKey val coinId: String, val quantity: Int, val condition: String? = null, val notes: String? = null, val updatedAt: Long? = null) {
    init { require(quantity in 0..1_000_000) { "Cantidad fuera de rango" } }
}

@Entity(tableName = "restore_commit")
data class RestoreCommit(@PrimaryKey val slot: Int = 1, val operationId: String)

@Dao
interface CollectionDao {
    @Query("SELECT * FROM collection_counts") fun observeCounts(): Flow<List<CollectionCount>>
    @Query("SELECT * FROM collection_counts") suspend fun snapshot(): List<CollectionCount>
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun ensureExists(count: CollectionCount): Long
    @Query("UPDATE collection_counts SET quantity = quantity + 1 WHERE coinId = :id AND quantity < 1000000")
    suspend fun increment(id: String)
    @Transaction
    suspend fun add(id: String) {
        ensureExists(CollectionCount(id, 0))
        increment(id)
    }
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putAll(counts: List<CollectionCount>)
    @Query("DELETE FROM collection_counts")
    suspend fun clear()
    @Transaction
    suspend fun restore(counts: List<CollectionCount>) {
        val known = Catalog.coins.map { it.id }.toSet()
        require(counts.map { it.coinId }.toSet().size == counts.size && counts.all { it.coinId in known && it.quantity in 0..1_000_000 })
        clear(); putAll(counts)
    }
    @Query("SELECT operationId FROM restore_commit WHERE slot = 1")
    suspend fun lastRestoreId(): String?
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putRestoreCommit(commit: RestoreCommit)
    @Transaction
    suspend fun restoreWithCommit(counts: List<CollectionCount>, operationId: String) {
        restore(counts)
        putRestoreCommit(RestoreCommit(operationId = operationId))
    }
    @Transaction
    suspend fun addBatch(ids: List<String>) { ids.forEach { add(it) } }
    @Query("UPDATE collection_counts SET quantity = MAX(0, quantity - 1) WHERE coinId = :id")
    suspend fun remove(id: String)
}

@Database(entities = [CollectionCount::class, RestoreCommit::class], version = 3, exportSchema = true)
abstract class CollectionDatabase : RoomDatabase() {
    abstract fun counts(): CollectionDao
    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE collection_counts ADD COLUMN `condition` TEXT")
                db.execSQL("ALTER TABLE collection_counts ADD COLUMN `notes` TEXT")
                db.execSQL("ALTER TABLE collection_counts ADD COLUMN `updatedAt` INTEGER")
            }
        }
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `restore_commit` (`slot` INTEGER NOT NULL, `operationId` TEXT NOT NULL, PRIMARY KEY(`slot`))")
            }
        }
        @Volatile private var instance: CollectionDatabase? = null
        fun get(context: Context): CollectionDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, CollectionDatabase::class.java, "colecciona.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build().also { instance = it }
        }
    }
}
