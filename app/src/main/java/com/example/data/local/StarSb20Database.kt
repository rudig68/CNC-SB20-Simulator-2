package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProgramEntity::class,
        ToolEntity::class,
        MachineConfigEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class StarSb20Database : RoomDatabase() {
    abstract fun programDao(): ProgramDao
    abstract fun toolDao(): ToolDao
    abstract fun machineConfigDao(): MachineConfigDao

    companion object {
        @Volatile
        private var INSTANCE: StarSb20Database? = null

        fun getInstance(context: Context): StarSb20Database {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    StarSb20Database::class.java,
                    "star_sb20_studio.db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
