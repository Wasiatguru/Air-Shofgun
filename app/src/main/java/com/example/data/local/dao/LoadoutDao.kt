package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.LoadoutProfileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LoadoutDao {
  @Query("SELECT * FROM loadout_profiles ORDER BY id ASC")
  fun observeAllLoadouts(): Flow<List<LoadoutProfileEntity>>

  @Query("SELECT COUNT(*) FROM loadout_profiles")
  suspend fun count(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(profile: LoadoutProfileEntity): Long

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAll(profiles: List<LoadoutProfileEntity>)

  @Update
  suspend fun update(profile: LoadoutProfileEntity)

  @Query("DELETE FROM loadout_profiles WHERE id = :id")
  suspend fun deleteById(id: Long)
}
