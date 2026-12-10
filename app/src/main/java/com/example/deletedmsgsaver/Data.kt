package com.example.deletedmsgsaver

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
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "msgs",
    indices = [Index(value = ["chat", "sender", "time"], unique = true)]
)
data class Msg(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val chat: String,
    val sender: String,
    val text: String,
    val time: Long,
    val deleted: Boolean = false
)

@Dao
interface MsgDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(m: Msg): Long

    @Query("UPDATE msgs SET deleted = 1 WHERE chat = :chat AND sender = :sender AND time = :time")
    suspend fun markDeleted(chat: String, sender: String, time: Long): Int

    // Fallback when the exact timestamp doesn't match: flag the newest saved message from that sender.
    @Query(
        "UPDATE msgs SET deleted = 1 WHERE id = " +
            "(SELECT id FROM msgs WHERE sender = :sender AND deleted = 0 ORDER BY time DESC LIMIT 1)"
    )
    suspend fun markLatestDeleted(sender: String): Int

    @Query("SELECT * FROM msgs WHERE deleted = 1 ORDER BY time DESC")
    fun deleted(): Flow<List<Msg>>

    @Query("SELECT * FROM msgs ORDER BY time DESC")
    fun all(): Flow<List<Msg>>

    @Query("DELETE FROM msgs")
    suspend fun clear()
}

@Database(entities = [Msg::class], version = 1, exportSchema = false)
abstract class Db : RoomDatabase() {
    abstract fun dao(): MsgDao

    companion object {
        @Volatile private var inst: Db? = null
        fun get(ctx: Context): Db = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(ctx.applicationContext, Db::class.java, "msgs.db")
                .build().also { inst = it }
        }
    }
}
