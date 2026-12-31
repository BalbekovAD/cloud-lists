package app.lists.probe

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.flow.Flow

@Entity
data class Item(@PrimaryKey val id: Long, val label: String)

@Entity
data class Outbox(@PrimaryKey val operation: Long, val item: Long)

@Dao
abstract class Store {
    @Insert abstract suspend fun insertItem(value: Item)
    @Insert abstract suspend fun enqueue(value: Outbox)
    @Query("SELECT * FROM Item ORDER BY id") abstract suspend fun items(): List<Item>
    @Query("SELECT * FROM Outbox ORDER BY operation") abstract suspend fun pending(): List<Outbox>
    @Query("SELECT * FROM Item ORDER BY id") abstract fun watch(): Flow<List<Item>>

    @Transaction
    open suspend fun save(value: Item, operation: Long) {
        insertItem(value)
        enqueue(Outbox(operation, value.id))
    }
}

@Database(entities = [Item::class, Outbox::class], version = 2)
abstract class ProbeDatabase : RoomDatabase() {
    abstract fun store(): Store
}

private val addOutbox = object : Migration(1, 2) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE Outbox (operation INTEGER NOT NULL PRIMARY KEY, item INTEGER NOT NULL)"
        )
    }
}

fun RoomDatabase.Builder<ProbeDatabase>.openProbe(): ProbeDatabase =
    setDriver(BundledSQLiteDriver()).addMigrations(addOutbox).build()
