package com.example.core.database

import android.content.Context
import androidx.room.Room
import com.example.core.security.KeystoreSqlCipherManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideVanijyaDatabase(
        @ApplicationContext context: Context
    ): VanijyaDatabase {
        val builder = Room.databaseBuilder(
            context,
            VanijyaDatabase::class.java,
            VanijyaDatabase.DATABASE_NAME
        )
        try {
            val factory = KeystoreSqlCipherManager.createEncryptedOpenHelperFactory(context)
            builder.openHelperFactory(factory)
        } catch (_: UnsatisfiedLinkError) {
            // In local JVM unit tests where native libsqlcipher.so is not loaded, fall back to standard SQLite
        }
        return builder
            .addMigrations(*VanijyaDatabase.allMigrations())
            .fallbackToDestructiveMigrationOnDowngrade(false)
            .build()
    }

    /**
     * Opens a temporary Room [VanijyaDatabase] at [dbName] with all migrations applied so
     * older-schema `.vbk` backups migrate cleanly to v15 before validation and atomic swap.
     */
    fun openTemporaryDatabase(
        context: Context,
        dbName: String,
        useSqlCipher: Boolean = false
    ): VanijyaDatabase {
        val builder = Room.databaseBuilder(
            context,
            VanijyaDatabase::class.java,
            dbName
        )
        if (useSqlCipher) {
            try {
                val factory = KeystoreSqlCipherManager.createEncryptedOpenHelperFactory(context)
                builder.openHelperFactory(factory)
            } catch (_: UnsatisfiedLinkError) {
                // Local JVM unit tests fall back to standard SQLite
            }
        }
        return builder
            .addMigrations(*VanijyaDatabase.allMigrations())
            .fallbackToDestructiveMigrationOnDowngrade(false)
            .build()
    }

    @Provides
    @Singleton
    fun provideCoreDao(database: VanijyaDatabase): CoreDao = database.coreDao()

    @Provides
    @Singleton
    fun provideStep2Dao(database: VanijyaDatabase): Step2Dao = database.step2Dao()

    @Provides
    @Singleton
    fun provideStep3ADao(database: VanijyaDatabase): Step3ADao = database.step3ADao()

    @Provides
    @Singleton
    fun provideStep5ADao(database: VanijyaDatabase): Step5ADao = database.step5ADao()

    @Provides
    @Singleton
    fun provideStep5BDao(database: VanijyaDatabase): Step5BDao = database.step5BDao()

    @Provides
    @Singleton
    fun provideStep6ADao(database: VanijyaDatabase): Step6ADao = database.step6ADao()

    @Provides
    @Singleton
    fun provideStep6BDao(database: VanijyaDatabase): Step6BDao = database.step6BDao()

    @Provides
    @Singleton
    fun provideStep7A1Dao(database: VanijyaDatabase): Step7A1Dao = database.step7A1Dao()

    @Provides
    @Singleton
    fun provideStep7A2Dao(database: VanijyaDatabase): Step7A2Dao = database.step7A2Dao()

    @Provides
    @Singleton
    fun provideStep7B1Dao(database: VanijyaDatabase): Step7B1Dao = database.step7B1Dao()

    @Provides
    @Singleton
    fun provideStep7B2Dao(database: VanijyaDatabase): Step7B2Dao = database.step7B2Dao()

    @Provides
    @Singleton
    fun provideStep7B3Dao(database: VanijyaDatabase): Step7B3Dao = database.step7B3Dao()

    @Provides
    @Singleton
    fun provideStep8ADao(database: VanijyaDatabase): Step8ADao = database.step8ADao()

    @Provides
    @Singleton
    fun provideStep9BDao(database: VanijyaDatabase): Step9BDao = database.step9BDao()
}
