package com.cleanguard.app.data.db

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DbModule {
    @Provides @Singleton
    fun db(@ApplicationContext ctx: Context): AppDatabase =
        Room.databaseBuilder(ctx, AppDatabase::class.java, "cleanguard.db")
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
            .build()

    @Provides fun cleanLogDao(db: AppDatabase): CleanLogDao = db.cleanLogDao()
    @Provides fun quarantineDao(db: AppDatabase): QuarantineDao = db.quarantineDao()
    @Provides fun dnsStatDao(db: AppDatabase): DnsStatDao = db.dnsStatDao()
    @Provides fun notifDao(db: AppDatabase): NotifDao = db.notifDao()
    @Provides fun batteryDao(db: AppDatabase): BatteryDao = db.batteryDao()
    @Provides fun vaultDao(db: AppDatabase): VaultDao = db.vaultDao()
    @Provides fun fileIndexDao(db: AppDatabase): FileIndexDao = db.fileIndexDao()
}
