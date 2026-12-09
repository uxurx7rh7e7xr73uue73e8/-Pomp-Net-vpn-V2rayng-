package com.example.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.model.ServerConfig
import kotlinx.coroutines.flow.Flow

@Dao
interface ServerDao {
    @Query("SELECT * FROM servers ORDER BY id DESC")
    fun getAllServers(): Flow<List<ServerConfig>>

    @Query("SELECT * FROM servers ORDER BY id DESC")
    suspend fun getAllServersSnapshot(): List<ServerConfig>

    @Query("SELECT * FROM servers WHERE id = :id LIMIT 1")
    suspend fun getServerById(id: Long): ServerConfig?

    @Query("SELECT * FROM servers WHERE isSelected = 1 LIMIT 1")
    suspend fun getSelectedServer(): ServerConfig?

    @Query("SELECT * FROM servers WHERE isSelected = 1 LIMIT 1")
    fun getSelectedServerFlow(): Flow<ServerConfig?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertServer(server: ServerConfig): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertServers(servers: List<ServerConfig>): List<Long>

    @Update
    suspend fun updateServer(server: ServerConfig)

    @Delete
    suspend fun deleteServer(server: ServerConfig)

    @Delete
    suspend fun deleteServers(servers: List<ServerConfig>)

    @Query("DELETE FROM servers WHERE id = :id")
    suspend fun deleteServerById(id: Long)

    @Query("DELETE FROM servers WHERE subscriptionId = :subId")
    suspend fun deleteServersBySubscription(subId: Long)

    @Query("UPDATE servers SET isSelected = 0")
    suspend fun clearSelected()

    @Query("UPDATE servers SET isSelected = 1 WHERE id = :id")
    suspend fun setSelected(id: Long)

    @Query("SELECT COUNT(*) FROM servers")
    suspend fun getServerCount(): Int

    @Query("UPDATE servers SET lastLatency = :latency WHERE id = :id")
    suspend fun updateLatency(id: Long, latency: Long)

    @Transaction
    suspend fun updateLatencies(updates: List<Pair<Long, Long>>) {
        for ((id, latency) in updates) {
            updateLatency(id, latency)
        }
    }

    @Query("UPDATE servers SET lastLatency = -1")
    suspend fun clearAllLatencies()
}
