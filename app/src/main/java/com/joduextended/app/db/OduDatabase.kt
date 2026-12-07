package com.joduextended.app.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "odu_devices")
data class OduDeviceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val host: String,
    val webUser: String,
    val sealedWebPassword: ByteArray?,
    val telnetEnabled: Boolean,
    val telnetPort: Int,
    val telnetUser: String,
    val sealedTelnetPassword: ByteArray?,
    val pollIntervalSec: Int = 3,
    val createdAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "signal_samples")
data class SignalSampleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val deviceId: Long,
    val timestampMs: Long,
    val rsrp: Int?,
    val rsrq: Int?,
    val sinr: Int?,
    val band: String?,
    val pci: String?,
    val arfcn: String?,
    val maxTempC: Double?,
    val cpuPct: Double? = null,
    val memUsedMb: Long? = null,
)

@Entity(tableName = "data_usage_logs")
data class DataUsageLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val deviceId: Long,
    val timestampMs: Long,
    val sentBytes: Long,
    val receivedBytes: Long,
    val deltaSentBytes: Long,
    val deltaReceivedBytes: Long,
    val sentLabel: String,
    val receivedLabel: String,
    val dlRateLabel: String? = null,
    val ulRateLabel: String? = null,
    val packetLoss: String? = null,
)

@Dao
interface OduDao {
    @Query("SELECT * FROM odu_devices ORDER BY createdAtMs DESC")
    fun observeDevices(): Flow<List<OduDeviceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDevice(device: OduDeviceEntity): Long

    @Query("DELETE FROM odu_devices WHERE id = :id")
    suspend fun deleteDevice(id: Long)

    @Insert
    suspend fun insertSample(sample: SignalSampleEntity)

    @Query("SELECT * FROM signal_samples WHERE deviceId = :deviceId ORDER BY timestampMs DESC LIMIT :limit")
    fun observeSamples(deviceId: Long, limit: Int = 240): Flow<List<SignalSampleEntity>>

    @Query("DELETE FROM signal_samples WHERE deviceId = :deviceId")
    suspend fun clearSamplesForDevice(deviceId: Long)

    @Insert
    suspend fun insertDataLog(log: DataUsageLogEntity)

    @Query("SELECT * FROM data_usage_logs WHERE deviceId = :deviceId ORDER BY timestampMs DESC LIMIT :limit")
    fun observeDataLogs(deviceId: Long, limit: Int = 300): Flow<List<DataUsageLogEntity>>

    @Query("SELECT * FROM data_usage_logs WHERE deviceId = :deviceId ORDER BY timestampMs DESC LIMIT 1")
    suspend fun latestDataLog(deviceId: Long): DataUsageLogEntity?

    @Query("DELETE FROM data_usage_logs WHERE deviceId = :deviceId")
    suspend fun clearDataLogsForDevice(deviceId: Long)
}

@Database(
    entities = [OduDeviceEntity::class, SignalSampleEntity::class, DataUsageLogEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class OduDatabase : RoomDatabase() {
    abstract fun dao(): OduDao

    companion object {
        @Volatile
        private var instance: OduDatabase? = null

        fun get(context: Context): OduDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    OduDatabase::class.java,
                    "joduextended.db",
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
    }
}
