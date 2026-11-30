package com.example.tripplethreat

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "check_ins")
data class CheckInRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val thought: String,
    val reflection: String,
    val keywords: String, // Comma-separated or JSON
    val quoteText: String?,
    val quoteAuthor: String?,
    val timestamp: String
)

@Entity(tableName = "journal_entries")
data class JournalEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val content: String,
    val reflection: String?,
    val timestamp: String
)

@Entity(tableName = "quote_goals")
data class QuoteGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val quoteText: String,
    val quoteAuthor: String,
    val goalSuggestion: String,
    val timestamp: String
)

@Dao
interface AppDao {
    @Query("SELECT * FROM check_ins ORDER BY id DESC")
    fun getAllCheckIns(): Flow<List<CheckInRecordEntity>>

    @Insert
    suspend fun insertCheckIn(checkIn: CheckInRecordEntity)

    @Query("SELECT * FROM journal_entries ORDER BY id DESC")
    fun getAllJournalEntries(): Flow<List<JournalEntryEntity>>

    @Insert
    suspend fun insertJournalEntry(entry: JournalEntryEntity)

    @Query("SELECT * FROM quote_goals ORDER BY id DESC")
    fun getAllQuoteGoals(): Flow<List<QuoteGoalEntity>>

    @Insert
    suspend fun insertQuoteGoal(quoteGoal: QuoteGoalEntity)
}

@Database(entities = [CheckInRecordEntity::class, JournalEntryEntity::class, QuoteGoalEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun appDao(): AppDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "app_database"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}