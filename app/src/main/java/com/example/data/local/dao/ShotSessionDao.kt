package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.ShotSessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ShotSessionDao {
  @Query("SELECT * FROM shot_sessions ORDER BY createdAt DESC LIMIT 100")
  fun observeRecentSessions(): Flow<List<ShotSessionEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(session: ShotSessionEntity): Long

  @Query("DELETE FROM shot_sessions WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("DELETE FROM shot_sessions")
  suspend fun clearAll()
}
