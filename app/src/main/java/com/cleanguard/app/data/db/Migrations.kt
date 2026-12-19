package com.cleanguard.app.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** v1 -> v2: tabel karantina. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `quarantine` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`originalPath` TEXT NOT NULL, `storedPath` TEXT NOT NULL, `name` TEXT NOT NULL, " +
                "`sizeBytes` INTEGER NOT NULL, `risk` TEXT NOT NULL, `deletedAt` INTEGER NOT NULL, " +
                "`expiresAt` INTEGER NOT NULL, `kind` TEXT NOT NULL, `meta` TEXT NOT NULL)",
        )
    }
}

/** v2 -> v3: statistik pemblokiran DNS. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `dns_stat` (`day` INTEGER NOT NULL, `hour` INTEGER NOT NULL, " +
                "`pkg` TEXT NOT NULL, `category` TEXT NOT NULL, `blocked` INTEGER NOT NULL, " +
                "PRIMARY KEY(`day`, `hour`, `pkg`, `category`))",
        )
    }
}

/** v3 -> v4: brankas dan indeks pencarian. */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `vault` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                "`storedName` TEXT NOT NULL, `size` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `file_index` (`path` TEXT NOT NULL, `name` TEXT NOT NULL, `ext` TEXT NOT NULL, " +
                "`size` INTEGER NOT NULL, `modified` INTEGER NOT NULL, PRIMARY KEY(`path`))",
        )
    }
}

/** v4 -> v5: hitungan notifikasi dan riwayat baterai. */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `notif_count` (`day` INTEGER NOT NULL, `pkg` TEXT NOT NULL, `count` INTEGER NOT NULL, " +
                "PRIMARY KEY(`day`, `pkg`))",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `battery_sample` (`time` INTEGER NOT NULL, `level` INTEGER NOT NULL, " +
                "`tempC` REAL NOT NULL, `charging` INTEGER NOT NULL, PRIMARY KEY(`time`))",
        )
    }
}
