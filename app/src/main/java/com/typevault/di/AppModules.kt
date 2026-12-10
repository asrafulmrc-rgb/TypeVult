package com.typevault.di

import android.content.Context
import androidx.room.Room
import com.typevault.data.local.db.TypeVaultDatabase
import com.typevault.data.local.db.dao.AppExclusionDao
import com.typevault.data.local.db.dao.ClipboardClipDao
import com.typevault.data.local.db.dao.SmartFolderDao
import com.typevault.data.local.db.dao.TypingSessionDao
import com.typevault.data.repository.ClipboardRepositoryImpl
import com.typevault.data.repository.FolderAndFilterRepositoryImpl
import com.typevault.data.repository.SettingsRepositoryImpl
import com.typevault.data.repository.TypingRepositoryImpl
import com.typevault.data.security.CryptoManager
import com.typevault.domain.repository.ClipboardRepository
import com.typevault.domain.repository.FolderAndFilterRepository
import com.typevault.domain.repository.SettingsRepository
import com.typevault.domain.repository.TypingRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideEncryptedDatabase(
        @ApplicationContext context: Context,
        cryptoManager: CryptoManager
    ): TypeVaultDatabase {
        System.loadLibrary("sqlcipher")
        val passphrase = cryptoManager.getOrCreateDatabasePassphrase()
        val factory = SupportOpenHelperFactory(passphrase)
        return Room.databaseBuilder(
            context,
            TypeVaultDatabase::class.java,
            "typevault_encrypted.db"
        )
            .openHelperFactory(factory)
            .fallbackToDestructiveMigration()
            .build()
    }

    @Provides fun provideTypingDao(db: TypeVaultDatabase): TypingSessionDao = db.typingSessionDao()
    @Provides fun provideClipboardDao(db: TypeVaultDatabase): ClipboardClipDao = db.clipboardClipDao()
    @Provides fun provideSmartFolderDao(db: TypeVaultDatabase): SmartFolderDao = db.smartFolderDao()
    @Provides fun provideExclusionDao(db: TypeVaultDatabase): AppExclusionDao = db.appExclusionDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds @Singleton
    abstract fun bindTypingRepo(impl: TypingRepositoryImpl): TypingRepository

    @Binds @Singleton
    abstract fun bindClipboardRepo(impl: ClipboardRepositoryImpl): ClipboardRepository

    @Binds @Singleton
    abstract fun bindFolderFilterRepo(impl: FolderAndFilterRepositoryImpl): FolderAndFilterRepository

    @Binds @Singleton
    abstract fun bindSettingsRepo(impl: SettingsRepositoryImpl): SettingsRepository
}
