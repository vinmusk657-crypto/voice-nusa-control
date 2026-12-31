package id.voicenusa

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "history")
data class HistoryEntry(@PrimaryKey(autoGenerate = true) val id: Long = 0, val time: Long, val heard: String, val reply: String)

@Dao
interface HistoryDao {
    @Insert suspend fun add(entry: HistoryEntry)
    @Query("SELECT * FROM history ORDER BY id DESC LIMIT 100") fun recent(): Flow<List<HistoryEntry>>
    @Query("DELETE FROM history") suspend fun clear()
}

@Database(entities = [HistoryEntry::class], version = 1, exportSchema = false)
abstract class NusaDatabase : RoomDatabase() {
    abstract fun history(): HistoryDao
    companion object {
        fun open(context: Context) = Room.databaseBuilder(context, NusaDatabase::class.java, "nusa.db").build()
    }
}
