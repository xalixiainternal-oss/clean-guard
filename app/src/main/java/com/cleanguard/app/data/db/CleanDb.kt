package com.cleanguard.app.data.db

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "clean_log")
data class CleanLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val bytes: Long,
    val itemCount: Int,
    /** "manual" atau "terjadwal" */
    val source: String,
)

@Entity(tableName = "quarantine")
data class QuarantineEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Path asal (FILE) atau URI dokumen (DOCUMENT). */
    val originalPath: String,
    val storedPath: String,
    val name: String,
    val sizeBytes: Long,
    /** AMAN | HATI_HATI | BERISIKO */
    val risk: String,
    val deletedAt: Long,
    val expiresAt: Long,
    /** FILE | DOCUMENT */
    val kind: String,
    val meta: String,
)

@Dao
interface CleanLogDao {
    @Insert suspend fun insert(log: CleanLog)
    @Query("SELECT * FROM clean_log ORDER BY timestamp DESC LIMIT 1") fun observeLast(): Flow<CleanLog?>
    @Query("SELECT COALESCE(SUM(bytes), 0) FROM clean_log") fun observeTotalBytes(): Flow<Long>
    @Query("SELECT COALESCE(SUM(itemCount), 0) FROM clean_log") fun observeTotalItems(): Flow<Int>
    @Query("SELECT timestamp FROM clean_log") fun observeTimestamps(): Flow<List<Long>>
}

@Dao
interface QuarantineDao {
    @Insert suspend fun insert(e: QuarantineEntry): Long
    @Query("SELECT * FROM quarantine ORDER BY expiresAt ASC") fun observeAll(): Flow<List<QuarantineEntry>>
    @Query("SELECT * FROM quarantine WHERE expiresAt <= :now") suspend fun expired(now: Long): List<QuarantineEntry>
    @Query("SELECT * FROM quarantine WHERE id IN (:ids)") suspend fun byIds(ids: List<Long>): List<QuarantineEntry>
    @Query("DELETE FROM quarantine WHERE id IN (:ids)") suspend fun deleteByIds(ids: List<Long>)
}

@Entity(tableName = "dns_stat", primaryKeys = ["day", "hour", "pkg", "category"])
data class DnsStat(
    /** epochDay waktu lokal */
    val day: Long,
    val hour: Int,
    val pkg: String,
    val category: String,
    val blocked: Int,
)

@Dao
interface DnsStatDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertIgnore(s: DnsStat): Long
    @Query("UPDATE dns_stat SET blocked = blocked + :n WHERE day = :day AND hour = :hour AND pkg = :pkg AND category = :category")
    suspend fun increment(day: Long, hour: Int, pkg: String, category: String, n: Int)

    @Transaction
    suspend fun addAll(rows: List<DnsStat>) {
        rows.forEach { if (insertIgnore(it) == -1L) increment(it.day, it.hour, it.pkg, it.category, it.blocked) }
    }

    @Query("SELECT * FROM dns_stat WHERE day = :day") fun observeDay(day: Long): Flow<List<DnsStat>>
    @Query("SELECT COALESCE(SUM(blocked), 0) FROM dns_stat") fun observeTotal(): Flow<Int>
    @Query("DELETE FROM dns_stat") suspend fun clear()
}

@Entity(tableName = "vault")
data class VaultEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val storedName: String,
    val size: Long,
    val addedAt: Long,
)

@Dao
interface VaultDao {
    @Query("SELECT * FROM vault ORDER BY addedAt DESC") fun observe(): Flow<List<VaultEntry>>
    @Insert suspend fun insert(e: VaultEntry)
    @Query("DELETE FROM vault WHERE id = :id") suspend fun delete(id: Long)
}

@Entity(tableName = "file_index")
data class IndexedFile(
    @PrimaryKey val path: String,
    val name: String,
    val ext: String,
    val size: Long,
    val modified: Long,
)

@Dao
interface FileIndexDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insert(files: List<IndexedFile>)
    @Query("DELETE FROM file_index") suspend fun clear()
    @Query("SELECT COUNT(*) FROM file_index") suspend fun count(): Int

    @Transaction
    suspend fun replaceAll(files: List<IndexedFile>) { clear(); files.chunked(500).forEach { insert(it) } }

    @Query(
        "SELECT * FROM file_index WHERE name LIKE :pattern ESCAPE '!' AND (:anyType OR ext IN (:exts)) " +
            "AND size >= :minSize AND modified >= :since ORDER BY modified DESC LIMIT 200",
    )
    suspend fun search(pattern: String, anyType: Boolean, exts: List<String>, minSize: Long, since: Long): List<IndexedFile>
}

@Entity(tableName = "notif_count", primaryKeys = ["day", "pkg"])
data class NotifCount(val day: Long, val pkg: String, val count: Int)

@Dao
interface NotifDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertIgnore(n: NotifCount): Long
    @Query("UPDATE notif_count SET count = count + 1 WHERE day = :day AND pkg = :pkg") suspend fun bump(day: Long, pkg: String)

    @Transaction
    suspend fun increment(day: Long, pkg: String) { insertIgnore(NotifCount(day, pkg, 0)); bump(day, pkg) }

    @Query("SELECT * FROM notif_count WHERE day >= :since ORDER BY count DESC") fun observeSince(since: Long): Flow<List<NotifCount>>
    @Query("DELETE FROM notif_count") suspend fun clear()
}

@Entity(tableName = "battery_sample")
data class BatterySample(@PrimaryKey val time: Long, val level: Int, val tempC: Float, val charging: Boolean)

@Dao
interface BatteryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insert(s: BatterySample)
    @Query("SELECT * FROM battery_sample WHERE time >= :since ORDER BY time") fun observeSince(since: Long): Flow<List<BatterySample>>
    @Query("DELETE FROM battery_sample WHERE time < :before") suspend fun deleteBefore(before: Long)
    @Query("DELETE FROM battery_sample") suspend fun clear()
}

@Database(
    entities = [
        CleanLog::class, QuarantineEntry::class, DnsStat::class, VaultEntry::class, IndexedFile::class,
        NotifCount::class, BatterySample::class,
    ],
    version = 5,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun cleanLogDao(): CleanLogDao
    abstract fun quarantineDao(): QuarantineDao
    abstract fun dnsStatDao(): DnsStatDao
    abstract fun vaultDao(): VaultDao
    abstract fun fileIndexDao(): FileIndexDao
    abstract fun notifDao(): NotifDao
    abstract fun batteryDao(): BatteryDao
}
