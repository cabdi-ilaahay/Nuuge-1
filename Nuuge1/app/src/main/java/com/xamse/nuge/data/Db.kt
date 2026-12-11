package com.xamse.nuge.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.xamse.nuge.core.NumberStatus
import com.xamse.nuge.core.Service
import com.xamse.nuge.core.TxStatus
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "numbers", indices = [Index(value = ["service", "phone"], unique = true)])
data class NumberRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val service: Service,
    val phone: String,
    val name: String? = null,
    val status: NumberStatus = NumberStatus.NEW,
    val lastAttempt: Long = 0,
    /** Lacagta xigta ee number-kan (0 = lacagta aasaasiga ah). */
    val amount: Long = 0
)

/** PIN column ma jiro: app-ku PIN-ka marnaba ma qaato. */
@Entity(tableName = "transactions", indices = [Index("service", "phone"), Index("status")])
data class TxRow(
    @PrimaryKey val id: String,
    val service: Service,
    val phone: String,
    val name: String? = null,
    val status: TxStatus,
    val slsh: Long,
    val usdCents: Long? = null,
    val rate: String? = null,
    val balance: String? = null,
    val reference: String? = null,
    val raw: String? = null,
    val error: String? = null,
    val createdAt: Long
)

@Dao
interface NugeDao {
    @Query("SELECT * FROM numbers WHERE service = :service ORDER BY id")
    fun numbersFlow(service: Service): Flow<List<NumberRow>>

    @Query("SELECT * FROM numbers WHERE service = :service ORDER BY id")
    suspend fun numbers(service: Service): List<NumberRow>

    @Query("SELECT * FROM numbers WHERE service = :service AND phone = :phone")
    suspend fun number(service: Service, phone: String): NumberRow?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertNumbers(rows: List<NumberRow>)

    @Update
    suspend fun update(row: NumberRow)

    @Query("DELETE FROM numbers WHERE id = :id")
    suspend fun deleteNumber(id: Long)

    @Query("DELETE FROM numbers WHERE service = :service")
    suspend fun clearNumbers(service: Service)

    @Query("SELECT * FROM transactions WHERE service = :service ORDER BY createdAt DESC")
    fun txFlow(service: Service): Flow<List<TxRow>>

    @Query("SELECT * FROM transactions WHERE status = 'PENDING' LIMIT 1")
    suspend fun pending(): TxRow?

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun tx(id: String): TxRow?

    @Query("SELECT phone FROM transactions WHERE service = :service AND status IN ('PENDING','REVIEW')")
    suspend fun unresolvedPhones(service: Service): List<String>

    @Query("SELECT COUNT(*) FROM transactions WHERE service = :service AND status != 'CANCELLED'")
    suspend fun attemptCount(service: Service): Long

    @Query("SELECT COUNT(*) FROM transactions WHERE service = :service AND reference = :reference AND status = 'SUCCESS' AND id != :excludeId")
    suspend fun referenceCount(service: Service, reference: String, excludeId: String): Int

    @Insert
    suspend fun insert(tx: TxRow)

    @Update
    suspend fun update(tx: TxRow)
}

@Database(entities = [NumberRow::class, TxRow::class], version = 2, exportSchema = false)
abstract class NugeDb : RoomDatabase() {
    abstract fun dao(): NugeDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE numbers ADD COLUMN amount INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun create(context: Context) =
            Room.databaseBuilder(context, NugeDb::class.java, "nuuge1.db").addMigrations(MIGRATION_1_2).build()
    }
}
