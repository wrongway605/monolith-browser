package com.monolith.browser.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.monolith.browser.security.DatabaseKeyManager
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM browser_profiles ORDER BY createdAt DESC")
    fun observeProfiles(): Flow<List<BrowserProfile>>

    @Query("SELECT * FROM browser_profiles WHERE id = :id LIMIT 1")
    suspend fun getProfile(id: String): BrowserProfile?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: BrowserProfile)

    @Delete
    suspend fun delete(profile: BrowserProfile)

    @Query("SELECT COUNT(*) FROM browser_profiles")
    suspend fun count(): Int
}

@Dao
interface CookieVaultDao {
    @Query("SELECT * FROM profile_cookies WHERE profileId = :profileId")
    suspend fun getCookiesForProfile(profileId: String): List<ProfileCookieEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(cookies: List<ProfileCookieEntity>)

    @Query("DELETE FROM profile_cookies WHERE profileId = :profileId")
    suspend fun clearCookiesForProfile(profileId: String)
}

@Database(
    entities = [BrowserProfile::class, ProfileCookieEntity::class],
    version = 2,
    exportSchema = false
)
abstract class MonolithDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun cookieVaultDao(): CookieVaultDao

    companion object {
        const val DB_NAME = "monolith_vault.db"

        @Volatile
        private var INSTANCE: MonolithDatabase? = null

        fun getInstance(context: Context): MonolithDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MonolithDatabase::class.java,
                    DB_NAME
                )
                    .openHelperFactory(DatabaseKeyManager.createSqlCipherFactory(context.applicationContext))
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }

        fun closeInstance() {
            synchronized(this) {
                INSTANCE?.close()
                INSTANCE = null
            }
        }
    }
}
