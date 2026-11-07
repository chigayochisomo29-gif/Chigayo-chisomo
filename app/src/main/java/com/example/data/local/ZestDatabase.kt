package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        SongEntity::class,
        LikedSongEntity::class,
        OfflineDownloadEntity::class,
        ArtistEntity::class,
        VerificationRequestEntity::class,
        ArtistMessageEntity::class,
        MonetizationApplicationEntity::class,
        ArtistMonetizationEntity::class,
        CreatorFinancialRecordEntity::class,
        AdminWithdrawalLogEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class ZestDatabase : RoomDatabase() {
    abstract fun songDao(): SongDao
    abstract fun likedSongDao(): LikedSongDao
    abstract fun offlineDownloadDao(): OfflineDownloadDao
    abstract fun artistDao(): ArtistDao
    abstract fun verificationDao(): VerificationDao
    abstract fun artistMessageDao(): ArtistMessageDao
    abstract fun monetizationDao(): MonetizationDao
    abstract fun financialDao(): FinancialDao

    companion object {
        @Volatile
        private var INSTANCE: ZestDatabase? = null

        fun getInstance(context: Context): ZestDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    ZestDatabase::class.java,
                    "zest_media_cache.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
