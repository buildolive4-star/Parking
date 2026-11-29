package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val MAIN_ADMIN_EMAIL = "buildolive4@gmail.com"
const val WORKSPACE_ID = "parkpro_main"

enum class UserRole {
    NONE,
    MAIN_ADMIN,
    CO_ADMIN,
    STAFF
}

enum class DataMode {
    CLOUD,
    LOCAL_PRACTICE
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class CoAdminAccount(
    @DocumentId val id: String = "",
    val name: String = "",
    val credentialKey: String = "",
    val active: Boolean = true,
    val createdByEmail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StaffAccount(
    @DocumentId val id: String = "",
    val fullName: String = "",
    val employeeId: String = "",
    val mobile: String = "",
    val email: String = "",
    val credentialKey: String = "",
    val active: Boolean = true,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ParkingZone(
    @DocumentId val id: String = "",
    val workspaceId: String = WORKSPACE_ID,
    val name: String = "",
    val description: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ParkingSlot(
    @DocumentId val id: String = "",
    val workspaceId: String = WORKSPACE_ID,
    val zoneId: String = "",
    val code: String = "",
    val status: String = "Available", // Available, Occupied, Reserved, Maintenance
    val currentEntryId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PricingPlan(
    @DocumentId val id: String = "",
    val workspaceId: String = WORKSPACE_ID,
    val name: String = "",
    val vehicleType: String = "Four Wheeler",
    val firstHourRate: Long = 40L,
    val additionalHourRate: Long = 20L,
    val dailyRate: Long = 250L,
    val monthlyRate: Long = 3500L,
    val graceMinutes: Long = 10L,
    val overnightCharge: Long = 100L,
    val maxDailyCharge: Long = 250L,
    val roundUpHour: Boolean = true,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DriverProfile(
    @DocumentId val id: String = "",
    val workspaceId: String = WORKSPACE_ID,
    val fullName: String = "",
    val mobile: String = "",
    val address: String = "",
    val aadhaarMasked: String = "",
    val aadhaarEnc: String = "",
    val licenseNo: String = "",
    val notes: String = "",
    val totalVisits: Long = 0L,
    val totalSpent: Long = 0L,
    val lastVisitMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ParkingEntry(
    @DocumentId val id: String = "",
    val workspaceId: String = WORKSPACE_ID,
    val ticketNo: String = "",
    val driverId: String = "",
    val driverName: String = "",
    val driverMobile: String = "",
    val vehicleNumber: String = "",
    val vehicleType: String = "Four Wheeler",
    val vehicleModel: String = "",
    val vehicleColor: String = "",
    val vehicleCategory: String = "Private",
    val parkingType: String = "Hourly Parking",
    val slotId: String = "",
    val slotCode: String = "Open",
    val zoneName: String = "General",
    val entryTimestampMillis: Long = 0L,
    val exitTimestampMillis: Long? = null,
    val status: String = "Parked", // Parked, CheckedOut, Cancelled
    val staffId: String = "",
    val staffName: String = "",
    val createdByUid: String = "",
    val notes: String = "",
    val billAmount: Long = 0L,
    val paidAmount: Long = 0L,
    val paymentMethod: String = "",
    val paymentStatus: String = "",
    val paymentRef: String = "",
    val receiptNo: String = "",
    val discountAmount: Long = 0L,
    val discountReason: String = "",
    val billableHours: Long = 0L,
    val totalMinutes: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLogEntry(
    @DocumentId val id: String = "",
    val workspaceId: String = WORKSPACE_ID,
    val actorUid: String = "",
    val actorName: String = "",
    val actorRole: String = "",
    val action: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BusinessSettings(
    @DocumentId val id: String = "default",
    val workspaceId: String = WORKSPACE_ID,
    val businessName: String = "Grand Metro Smart Parking",
    val address: String = "Plot 42, Commercial Business District",
    val contact: String = "+91 20 4829 1000",
    val email: String = "support@parkpro.in",
    val openingTime: String = "06:00",
    val closingTime: String = "23:30",
    val capacity: Long = 150L,
    val currencySymbol: String = "₹",
    val taxPercent: Long = 0L,
    val ticketPrefix: String = "PKG-2026-",
    val receiptPrefix: String = "RCP-2026-",
    val allowStaffTimeEdit: Boolean = false,
    val rulesText: String = "1. Park at owner risk. 2. Keep ticket safe for checkout. 3. Lost ticket requires ID verification.",
    val ticketCounter: Long = 0L,
    val receiptCounter: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class BillingBreakdown(
    val plan: PricingPlan,
    val entryMillis: Long,
    val exitMillis: Long,
    val totalMinutes: Long,
    val billableHours: Long,
    val baseCharge: Long,
    val additionalCharges: Long,
    val overnightCharge: Long,
    val discount: Long,
    val taxAmount: Long,
    val finalAmount: Long
)

data class LocalBackupSummary(
    val entriesCount: Int = 0,
    val driversCount: Int = 0,
    val zonesCount: Int = 0,
    val slotsCount: Int = 0,
    val plansCount: Int = 0,
    val staffCount: Int = 0,
    val lastSyncedAtMillis: Long = 0L
)
