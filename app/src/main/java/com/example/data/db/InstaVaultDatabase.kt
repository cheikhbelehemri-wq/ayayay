package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        AccountEntity::class,
        FollowerEntity::class,
        ThreadEntity::class,
        MessageEntity::class,
        MediaEntity::class,
        ReactionEntity::class,
        ActivityEntity::class,
        ParseLogEntity::class,
        GenericRowEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class InstaVaultDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun followerDao(): FollowerDao
    abstract fun threadDao(): ThreadDao
    abstract fun messageDao(): MessageDao
    abstract fun mediaDao(): MediaDao
    abstract fun reactionDao(): ReactionDao
    abstract fun activityDao(): ActivityDao
    abstract fun parseLogDao(): ParseLogDao
    abstract fun genericRowDao(): GenericRowDao

    companion object {
        @Volatile
        private var INSTANCE: InstaVaultDatabase? = null

        fun getInstance(context: Context): InstaVaultDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    InstaVaultDatabase::class.java,
                    "instavault.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
