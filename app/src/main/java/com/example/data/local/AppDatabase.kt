package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.local.dao.LoadoutDao
import com.example.data.local.dao.ShotSessionDao
import com.example.data.local.entity.LoadoutProfileEntity
import com.example.data.local.entity.ShotSessionEntity

@Database(
  entities = [LoadoutProfileEntity::class, ShotSessionEntity::class],
  version = 1,
  exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
  abstract fun loadoutDao(): LoadoutDao
  abstract fun shotSessionDao(): ShotSessionDao

  companion object {
    @Volatile private var INSTANCE: AppDatabase? = null

    fun getInstance(context: Context): AppDatabase {
      return INSTANCE
        ?: synchronized(this) {
          INSTANCE
            ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "airsoft_scope_trainer.db",
              )
              .build()
              .also { INSTANCE = it }
        }
    }
  }
}
