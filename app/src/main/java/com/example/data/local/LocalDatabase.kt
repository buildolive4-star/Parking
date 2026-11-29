package com.example.data.local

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
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "local_zones")
data class LocalZoneEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String
)

@Entity(tableName = "local_slots")
data class LocalSlotEntity(
    @PrimaryKey val id: String,
    val zoneId: String,
    val code: String,
    val status: String,
    val currentEntryId: String
)

@Entity(tableName = "local_pricing_plans")
data class LocalPricingPlanEntity(
    @PrimaryKey val id: String,
    val name: String,
    val vehicleType: String,
    val firstHourRate: Long,
    val additionalHourRate: Long,
    val dailyRate: Long,
    val monthlyRate: Long,
    val graceMinutes: Long,
    val overnightCharge: Long,
    val maxDailyCharge: Long,
    val roundUpHour: Boolean,
    val active: Boolean
)

@Entity(tableName = "local_drivers")
data class LocalDriverEntity(
    @PrimaryKey val id: String,
    val fullName: String,
    val mobile: String,
    val address: String,
    val aadhaarMasked: String,
    val aadhaarEnc: String,
    val licenseNo: String,
    val notes: String,
    val totalVisits: Long,
    val totalSpent: Long,
    val lastVisitMillis: Long
)

@Entity(tableName = "local_parking_entries")
data class LocalParkingEntryEntity(
    @PrimaryKey val id: String,
    val ticketNo: String,
    val driverId: String,
    val driverName: String,
    val driverMobile: String,
    val vehicleNumber: String,
    val vehicleType: String,
    val vehicleModel: String,
    val vehicleColor: String,
    val vehicleCategory: String,
    val parkingType: String,
    val slotId: String,
    val slotCode: String,
    val zoneName: String,
    val entryTimestampMillis: Long,
    val exitTimestampMillis: Long?,
    val status: String,
    val staffId: String,
    val staffName: String,
    val notes: String,
    val billAmount: Long,
    val paidAmount: Long,
    val paymentMethod: String,
    val paymentStatus: String,
    val paymentRef: String,
    val receiptNo: String,
    val discountAmount: Long,
    val discountReason: String,
    val billableHours: Long,
    val totalMinutes: Long,
    val syncedFromCloud: Boolean,
    val savedAtMillis: Long
)

@Entity(tableName = "local_staff")
data class LocalStaffEntity(
    @PrimaryKey val id: String,
    val fullName: String,
    val employeeId: String,
    val mobile: String,
    val email: String,
    val credentialKey: String,
    val active: Boolean
)

@Entity(tableName = "local_settings")
data class LocalSettingsEntity(
    @PrimaryKey val id: String = "default",
    val businessName: String,
    val address: String,
    val contact: String,
    val email: String,
    val openingTime: String,
    val closingTime: String,
    val capacity: Long,
    val currencySymbol: String,
    val taxPercent: Long,
    val ticketPrefix: String,
    val receiptPrefix: String,
    val allowStaffTimeEdit: Boolean,
    val rulesText: String,
    val ticketCounter: Long,
    val receiptCounter: Long,
    val lastSyncedAtMillis: Long
)

@Dao
interface ParkProDao {
    @Query("SELECT * FROM local_zones ORDER BY name ASC")
    fun observeZones(): Flow<List<LocalZoneEntity>>

    @Query("SELECT * FROM local_slots ORDER BY code ASC")
    fun observeSlots(): Flow<List<LocalSlotEntity>>

    @Query("SELECT * FROM local_pricing_plans ORDER BY name ASC")
    fun observePricingPlans(): Flow<List<LocalPricingPlanEntity>>

    @Query("SELECT * FROM local_drivers ORDER BY lastVisitMillis DESC")
    fun observeDrivers(): Flow<List<LocalDriverEntity>>

    @Query("SELECT * FROM local_parking_entries ORDER BY entryTimestampMillis DESC")
    fun observeEntries(): Flow<List<LocalParkingEntryEntity>>

    @Query("SELECT * FROM local_staff ORDER BY fullName ASC")
    fun observeStaff(): Flow<List<LocalStaffEntity>>

    @Query("SELECT * FROM local_settings WHERE id = 'default' LIMIT 1")
    fun observeSettings(): Flow<LocalSettingsEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertZones(items: List<LocalZoneEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSlots(items: List<LocalSlotEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlans(items: List<LocalPricingPlanEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDrivers(items: List<LocalDriverEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntries(items: List<LocalParkingEntryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStaff(items: List<LocalStaffEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(item: LocalSettingsEntity)

    @Query("DELETE FROM local_zones WHERE id = :id")
    suspend fun deleteZone(id: String)

    @Query("DELETE FROM local_slots WHERE id = :id")
    suspend fun deleteSlot(id: String)

    @Query("DELETE FROM local_pricing_plans WHERE id = :id")
    suspend fun deletePlan(id: String)

    @Query("DELETE FROM local_drivers WHERE id = :id")
    suspend fun deleteDriver(id: String)

    @Query("DELETE FROM local_parking_entries WHERE id = :id")
    suspend fun deleteEntry(id: String)

    @Query("DELETE FROM local_staff WHERE id = :id")
    suspend fun deleteStaff(id: String)

    @Query("DELETE FROM local_zones")
    suspend fun clearZones()

    @Query("DELETE FROM local_slots")
    suspend fun clearSlots()

    @Query("DELETE FROM local_pricing_plans")
    suspend fun clearPlans()

    @Query("DELETE FROM local_drivers")
    suspend fun clearDrivers()

    @Query("DELETE FROM local_parking_entries")
    suspend fun clearEntries()

    @Query("DELETE FROM local_staff")
    suspend fun clearStaff()

    @Transaction
    suspend fun replaceCloudSnapshot(
        zones: List<LocalZoneEntity>,
        slots: List<LocalSlotEntity>,
        plans: List<LocalPricingPlanEntity>,
        drivers: List<LocalDriverEntity>,
        entries: List<LocalParkingEntryEntity>,
        staff: List<LocalStaffEntity>,
        settings: LocalSettingsEntity
    ) {
        clearZones()
        clearSlots()
        clearPlans()
        clearDrivers()
        clearEntries()
        clearStaff()
        if (zones.isNotEmpty()) upsertZones(zones)
        if (slots.isNotEmpty()) upsertSlots(slots)
        if (plans.isNotEmpty()) upsertPlans(plans)
        if (drivers.isNotEmpty()) upsertDrivers(drivers)
        if (entries.isNotEmpty()) upsertEntries(entries)
        if (staff.isNotEmpty()) upsertStaff(staff)
        upsertSettings(settings)
    }
}

@Database(
    entities = [
        LocalZoneEntity::class,
        LocalSlotEntity::class,
        LocalPricingPlanEntity::class,
        LocalDriverEntity::class,
        LocalParkingEntryEntity::class,
        LocalStaffEntity::class,
        LocalSettingsEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun parkProDao(): ParkProDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "parkpro_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
