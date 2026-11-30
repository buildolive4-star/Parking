package com.example.data

import com.example.data.local.LocalDriverEntity
import com.example.data.local.LocalParkingEntryEntity
import com.example.data.local.LocalPricingPlanEntity
import com.example.data.local.LocalSettingsEntity
import com.example.data.local.LocalSlotEntity
import com.example.data.local.LocalStaffEntity
import com.example.data.local.LocalZoneEntity
import com.example.data.local.ParkProDao
import com.example.data.model.BusinessSettings
import com.example.data.model.DriverProfile
import com.example.data.model.LocalBackupSummary
import com.example.data.model.ParkingEntry
import com.example.data.model.ParkingSlot
import com.example.data.model.ParkingZone
import com.example.data.model.PricingPlan
import com.example.data.model.StaffAccount
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.UUID

class ParkProLocalRepository(private val dao: ParkProDao) {

    fun observeZones(): Flow<List<ParkingZone>> = dao.observeZones().map { list ->
        list.map { ParkingZone(id = it.id, name = it.name, description = it.description) }
    }

    fun observeSlots(): Flow<List<ParkingSlot>> = dao.observeSlots().map { list ->
        list.map { ParkingSlot(id = it.id, zoneId = it.zoneId, code = it.code, status = it.status, currentEntryId = it.currentEntryId) }
    }

    fun observePricingPlans(): Flow<List<PricingPlan>> = dao.observePricingPlans().map { list ->
        list.map {
            PricingPlan(
                id = it.id, name = it.name, vehicleType = it.vehicleType,
                firstHourRate = it.firstHourRate, additionalHourRate = it.additionalHourRate,
                dailyRate = it.dailyRate, monthlyRate = it.monthlyRate, graceMinutes = it.graceMinutes,
                overnightCharge = it.overnightCharge, maxDailyCharge = it.maxDailyCharge,
                roundUpHour = it.roundUpHour, active = it.active
            )
        }
    }

    fun observeDrivers(): Flow<List<DriverProfile>> = dao.observeDrivers().map { list ->
        list.map {
            DriverProfile(
                id = it.id, fullName = it.fullName, mobile = it.mobile, address = it.address,
                aadhaarMasked = it.aadhaarMasked, aadhaarEnc = it.aadhaarEnc, licenseNo = it.licenseNo,
                notes = it.notes, totalVisits = it.totalVisits, totalSpent = it.totalSpent,
                lastVisitMillis = it.lastVisitMillis
            )
        }
    }

    fun observeEntries(): Flow<List<ParkingEntry>> = dao.observeEntries().map { list ->
        list.map {
            ParkingEntry(
                id = it.id, ticketNo = it.ticketNo, driverId = it.driverId,
                driverName = it.driverName, driverMobile = it.driverMobile,
                vehicleNumber = it.vehicleNumber, vehicleType = it.vehicleType,
                vehicleModel = it.vehicleModel, vehicleColor = it.vehicleColor,
                vehicleCategory = it.vehicleCategory, parkingType = it.parkingType,
                slotId = it.slotId, slotCode = it.slotCode, zoneName = it.zoneName,
                entryTimestampMillis = it.entryTimestampMillis, exitTimestampMillis = it.exitTimestampMillis,
                status = it.status, staffId = it.staffId, staffName = it.staffName, notes = it.notes,
                billAmount = it.billAmount, paidAmount = it.paidAmount,
                paymentMethod = it.paymentMethod, paymentStatus = it.paymentStatus,
                paymentRef = it.paymentRef, receiptNo = it.receiptNo,
                discountAmount = it.discountAmount, discountReason = it.discountReason,
                billableHours = it.billableHours, totalMinutes = it.totalMinutes
            )
        }
    }

    fun observeStaff(): Flow<List<StaffAccount>> = dao.observeStaff().map { list ->
        list.map {
            StaffAccount(
                id = it.id, fullName = it.fullName, employeeId = it.employeeId,
                mobile = it.mobile, email = it.email, credentialKey = it.credentialKey, active = it.active
            )
        }
    }

    fun observeSettings(): Flow<BusinessSettings> = dao.observeSettings().map { s ->
        if (s == null) BusinessSettings() else BusinessSettings(
            id = s.id, businessName = s.businessName, address = s.address,
            contact = s.contact, email = s.email, openingTime = s.openingTime,
            closingTime = s.closingTime, capacity = s.capacity, currencySymbol = s.currencySymbol,
            taxPercent = s.taxPercent, ticketPrefix = s.ticketPrefix, receiptPrefix = s.receiptPrefix,
            allowStaffTimeEdit = s.allowStaffTimeEdit, rulesText = s.rulesText,
            ticketCounter = s.ticketCounter, receiptCounter = s.receiptCounter
        )
    }

    fun observeBackupSummary(): Flow<LocalBackupSummary> = combine(
        dao.observeEntries(),
        dao.observeDrivers(),
        dao.observeZones(),
        dao.observeSlots(),
        dao.observePricingPlans(),
        dao.observeStaff(),
        dao.observeSettings()
    ) { arr ->
        val entries = arr[0] as List<*>
        val drivers = arr[1] as List<*>
        val zones = arr[2] as List<*>
        val slots = arr[3] as List<*>
        val plans = arr[4] as List<*>
        val staff = arr[5] as List<*>
        val settings = arr[6] as LocalSettingsEntity?
        LocalBackupSummary(
            entriesCount = entries.size,
            driversCount = drivers.size,
            zonesCount = zones.size,
            slotsCount = slots.size,
            plansCount = plans.size,
            staffCount = staff.size,
            lastSyncedAtMillis = settings?.lastSyncedAtMillis ?: 0L
        )
    }

    suspend fun saveCloudSnapshotToLocalDb(
        zones: List<ParkingZone>,
        slots: List<ParkingSlot>,
        plans: List<PricingPlan>,
        drivers: List<DriverProfile>,
        entries: List<ParkingEntry>,
        staff: List<StaffAccount>,
        settings: BusinessSettings
    ) {
        val now = System.currentTimeMillis()
        dao.replaceCloudSnapshot(
            zones = zones.map { LocalZoneEntity(it.id, it.name, it.description) },
            slots = slots.map { LocalSlotEntity(it.id, it.zoneId, it.code, it.status, it.currentEntryId) },
            plans = plans.map {
                LocalPricingPlanEntity(
                    it.id, it.name, it.vehicleType, it.firstHourRate, it.additionalHourRate,
                    it.dailyRate, it.monthlyRate, it.graceMinutes, it.overnightCharge,
                    it.maxDailyCharge, it.roundUpHour, it.active
                )
            },
            drivers = drivers.map {
                LocalDriverEntity(
                    it.id, it.fullName, it.mobile, it.address, it.aadhaarMasked,
                    it.aadhaarEnc, it.licenseNo, it.notes, it.totalVisits, it.totalSpent, it.lastVisitMillis
                )
            },
            entries = entries.map {
                LocalParkingEntryEntity(
                    it.id, it.ticketNo, it.driverId, it.driverName, it.driverMobile,
                    it.vehicleNumber, it.vehicleType, it.vehicleModel, it.vehicleColor,
                    it.vehicleCategory, it.parkingType, it.slotId, it.slotCode, it.zoneName,
                    it.entryTimestampMillis, it.exitTimestampMillis, it.status,
                    it.staffId, it.staffName, it.notes, it.billAmount, it.paidAmount,
                    it.paymentMethod, it.paymentStatus, it.paymentRef, it.receiptNo,
                    it.discountAmount, it.discountReason, it.billableHours, it.totalMinutes,
                    syncedFromCloud = true, savedAtMillis = now
                )
            },
            staff = staff.map {
                LocalStaffEntity(it.id, it.fullName, it.employeeId, it.mobile, it.email, it.credentialKey, it.active)
            },
            settings = LocalSettingsEntity(
                id = "default", businessName = settings.businessName, address = settings.address,
                contact = settings.contact, email = settings.email, openingTime = settings.openingTime,
                closingTime = settings.closingTime, capacity = settings.capacity,
                currencySymbol = settings.currencySymbol, taxPercent = settings.taxPercent,
                ticketPrefix = settings.ticketPrefix, receiptPrefix = settings.receiptPrefix,
                allowStaffTimeEdit = settings.allowStaffTimeEdit, rulesText = settings.rulesText,
                ticketCounter = settings.ticketCounter, receiptCounter = settings.receiptCounter,
                lastSyncedAtMillis = now
            )
        )
    }

    suspend fun ensureLocalSeedData(
        currentZones: List<ParkingZone>,
        currentPlans: List<PricingPlan>
    ) {
        if (currentZones.isNotEmpty() || currentPlans.isNotEmpty()) return
        val now = System.currentTimeMillis()
        dao.upsertZones(
            listOf(
                LocalZoneEntity("z_a", "Zone A (Four Wheelers / SUV)", "Ground Floor Covered"),
                LocalZoneEntity("z_b", "Zone B (Two Wheelers)", "East Wing Bay"),
                LocalZoneEntity("z_c", "Zone C (Commercial / EV)", "Open Deck")
            )
        )
        dao.upsertSlots(
            listOf(
                LocalSlotEntity("sl_a1", "z_a", "A-001", "Available", ""),
                LocalSlotEntity("sl_a2", "z_a", "A-002", "Available", ""),
                LocalSlotEntity("sl_a3", "z_a", "A-003", "Available", ""),
                LocalSlotEntity("sl_b1", "z_b", "B-001", "Available", ""),
                LocalSlotEntity("sl_b2", "z_b", "B-002", "Available", ""),
                LocalSlotEntity("sl_c1", "z_c", "C-001", "Available", "")
            )
        )
        dao.upsertPlans(
            listOf(
                LocalPricingPlanEntity("p_2w", "Two Wheeler Standard", "Two Wheeler", 20L, 10L, 100L, 1200L, 10L, 40L, 100L, true, true),
                LocalPricingPlanEntity("p_3w", "Three Wheeler Standard", "Three Wheeler", 30L, 15L, 150L, 1800L, 10L, 60L, 150L, true, true),
                LocalPricingPlanEntity("p_4w", "Four Wheeler Standard", "Four Wheeler", 40L, 20L, 250L, 3500L, 15L, 100L, 250L, true, true),
                LocalPricingPlanEntity("p_suv", "SUV Premium", "SUV", 50L, 30L, 320L, 4500L, 15L, 120L, 320L, true, true),
                LocalPricingPlanEntity("p_10_12w", "10-12 Wheeler Daily", "10-12 Wheeler", 0L, 0L, 100L, 3000L, 0L, 0L, 100L, false, true),
                LocalPricingPlanEntity("p_com", "Commercial / Bus / Truck", "Commercial Vehicle", 80L, 50L, 600L, 8000L, 10L, 200L, 600L, true, true)
            )
        )
        val def = BusinessSettings()
        dao.upsertSettings(
            LocalSettingsEntity(
                id = "default", businessName = def.businessName, address = def.address,
                contact = def.contact, email = def.email, openingTime = def.openingTime,
                closingTime = def.closingTime, capacity = def.capacity, currencySymbol = def.currencySymbol,
                taxPercent = def.taxPercent, ticketPrefix = def.ticketPrefix, receiptPrefix = def.receiptPrefix,
                allowStaffTimeEdit = def.allowStaffTimeEdit, rulesText = def.rulesText,
                ticketCounter = 0L, receiptCounter = 0L, lastSyncedAtMillis = now
            )
        )
    }

    suspend fun saveLocalEntry(
        entry: ParkingEntry,
        driver: DriverProfile,
        existingDriver: DriverProfile?,
        settings: BusinessSettings
    ): ParkingEntry {
        val nextNum = settings.ticketCounter + 1L
        val ticketNo = "${settings.ticketPrefix}${nextNum.toString().padStart(6, '0')}"
        val entryId = "ent_${UUID.randomUUID().toString().replace("-", "").take(10)}"
        val driverId = existingDriver?.id?.takeIf { it.isNotBlank() }
            ?: "drv_${UUID.randomUUID().toString().replace("-", "").take(10)}"
        val now = System.currentTimeMillis()

        val drvEntity = if (existingDriver == null) {
            LocalDriverEntity(
                driverId, driver.fullName, driver.mobile, driver.address, driver.aadhaarMasked,
                driver.aadhaarEnc, driver.licenseNo, driver.notes, 1L, 0L, entry.entryTimestampMillis
            )
        } else {
            LocalDriverEntity(
                driverId, driver.fullName, existingDriver.mobile,
                driver.address.ifBlank { existingDriver.address },
                driver.aadhaarMasked.ifBlank { existingDriver.aadhaarMasked },
                driver.aadhaarEnc.ifBlank { existingDriver.aadhaarEnc },
                driver.licenseNo.ifBlank { existingDriver.licenseNo },
                driver.notes.ifBlank { existingDriver.notes },
                existingDriver.totalVisits + 1L, existingDriver.totalSpent, entry.entryTimestampMillis
            )
        }
        dao.upsertDrivers(listOf(drvEntity))

        val finalEntry = entry.copy(id = entryId, ticketNo = ticketNo, driverId = driverId)
        dao.upsertEntries(
            listOf(
                LocalParkingEntryEntity(
                    entryId, ticketNo, driverId, finalEntry.driverName, finalEntry.driverMobile,
                    finalEntry.vehicleNumber.uppercase(), finalEntry.vehicleType, finalEntry.vehicleModel,
                    finalEntry.vehicleColor, finalEntry.vehicleCategory, finalEntry.parkingType,
                    finalEntry.slotId, finalEntry.slotCode, finalEntry.zoneName,
                    finalEntry.entryTimestampMillis, null, "Parked",
                    finalEntry.staffId, finalEntry.staffName, finalEntry.notes,
                    0L, 0L, "", "", "", "", 0L, "", 0L, 0L,
                    syncedFromCloud = false, savedAtMillis = now
                )
            )
        )
        if (finalEntry.slotId.isNotBlank()) {
            dao.upsertSlots(
                listOf(LocalSlotEntity(finalEntry.slotId, "", finalEntry.slotCode, "Occupied", entryId))
            )
        }
        dao.upsertSettings(
            LocalSettingsEntity(
                id = "default", businessName = settings.businessName, address = settings.address,
                contact = settings.contact, email = settings.email, openingTime = settings.openingTime,
                closingTime = settings.closingTime, capacity = settings.capacity,
                currencySymbol = settings.currencySymbol, taxPercent = settings.taxPercent,
                ticketPrefix = settings.ticketPrefix, receiptPrefix = settings.receiptPrefix,
                allowStaffTimeEdit = settings.allowStaffTimeEdit, rulesText = settings.rulesText,
                ticketCounter = nextNum, receiptCounter = settings.receiptCounter, lastSyncedAtMillis = now
            )
        )
        return finalEntry
    }

    suspend fun completeLocalCheckout(
        entry: ParkingEntry,
        exitMillis: Long,
        totalMinutes: Long,
        billableHours: Long,
        billAmount: Long,
        paidAmount: Long,
        paymentMethod: String,
        paymentStatus: String,
        paymentRef: String,
        discountAmount: Long,
        discountReason: String,
        settings: BusinessSettings,
        slot: ParkingSlot?,
        driver: DriverProfile?
    ): ParkingEntry {
        val nextRcp = settings.receiptCounter + 1L
        val receiptNo = "${settings.receiptPrefix}${nextRcp.toString().padStart(6, '0')}"
        val now = System.currentTimeMillis()
        val updated = entry.copy(
            exitTimestampMillis = exitMillis, status = "CheckedOut",
            billAmount = billAmount, paidAmount = paidAmount, paymentMethod = paymentMethod,
            paymentStatus = paymentStatus, paymentRef = paymentRef, receiptNo = receiptNo,
            discountAmount = discountAmount, discountReason = discountReason,
            billableHours = billableHours, totalMinutes = totalMinutes
        )
        dao.upsertEntries(
            listOf(
                LocalParkingEntryEntity(
                    updated.id, updated.ticketNo, updated.driverId, updated.driverName, updated.driverMobile,
                    updated.vehicleNumber, updated.vehicleType, updated.vehicleModel, updated.vehicleColor,
                    updated.vehicleCategory, updated.parkingType, updated.slotId, updated.slotCode, updated.zoneName,
                    updated.entryTimestampMillis, updated.exitTimestampMillis, updated.status,
                    updated.staffId, updated.staffName, updated.notes, updated.billAmount, updated.paidAmount,
                    updated.paymentMethod, updated.paymentStatus, updated.paymentRef, updated.receiptNo,
                    updated.discountAmount, updated.discountReason, updated.billableHours, updated.totalMinutes,
                    syncedFromCloud = false, savedAtMillis = now
                )
            )
        )
        if (slot != null) {
            dao.upsertSlots(listOf(LocalSlotEntity(slot.id, slot.zoneId, slot.code, "Available", "")))
        }
        if (driver != null) {
            dao.upsertDrivers(
                listOf(
                    LocalDriverEntity(
                        driver.id, driver.fullName, driver.mobile, driver.address,
                        driver.aadhaarMasked, driver.aadhaarEnc, driver.licenseNo, driver.notes,
                        driver.totalVisits, driver.totalSpent + paidAmount, driver.lastVisitMillis
                    )
                )
            )
        }
        dao.upsertSettings(
            LocalSettingsEntity(
                id = "default", businessName = settings.businessName, address = settings.address,
                contact = settings.contact, email = settings.email, openingTime = settings.openingTime,
                closingTime = settings.closingTime, capacity = settings.capacity,
                currencySymbol = settings.currencySymbol, taxPercent = settings.taxPercent,
                ticketPrefix = settings.ticketPrefix, receiptPrefix = settings.receiptPrefix,
                allowStaffTimeEdit = settings.allowStaffTimeEdit, rulesText = settings.rulesText,
                ticketCounter = settings.ticketCounter, receiptCounter = nextRcp, lastSyncedAtMillis = now
            )
        )
        return updated
    }

    suspend fun saveLocalZone(z: ParkingZone) {
        val id = z.id.ifBlank { "z_${UUID.randomUUID().toString().replace("-", "").take(8)}" }
        dao.upsertZones(listOf(LocalZoneEntity(id, z.name, z.description)))
    }

    suspend fun deleteLocalZone(id: String) = dao.deleteZone(id)

    suspend fun saveLocalSlot(s: ParkingSlot) {
        val id = s.id.ifBlank { "sl_${UUID.randomUUID().toString().replace("-", "").take(8)}" }
        dao.upsertSlots(listOf(LocalSlotEntity(id, s.zoneId, s.code.uppercase(), s.status, s.currentEntryId)))
    }

    suspend fun deleteLocalSlot(id: String) = dao.deleteSlot(id)

    suspend fun saveLocalPlan(p: PricingPlan) {
        val id = p.id.ifBlank { "pl_${UUID.randomUUID().toString().replace("-", "").take(8)}" }
        dao.upsertPlans(
            listOf(
                LocalPricingPlanEntity(
                    id, p.name, p.vehicleType, p.firstHourRate, p.additionalHourRate,
                    p.dailyRate, p.monthlyRate, p.graceMinutes, p.overnightCharge,
                    p.maxDailyCharge, p.roundUpHour, p.active
                )
            )
        )
    }

    suspend fun deleteLocalPlan(id: String) = dao.deletePlan(id)
    suspend fun deleteLocalEntry(id: String) = dao.deleteEntry(id)
    suspend fun deleteLocalDriver(id: String) = dao.deleteDriver(id)

    suspend fun updateLocalEntry(entry: ParkingEntry) {
        dao.upsertEntries(
            listOf(
                LocalParkingEntryEntity(
                    entry.id, entry.ticketNo, entry.driverId, entry.driverName, entry.driverMobile,
                    entry.vehicleNumber.uppercase(), entry.vehicleType, entry.vehicleModel, entry.vehicleColor,
                    entry.vehicleCategory, entry.parkingType, entry.slotId, entry.slotCode, entry.zoneName,
                    entry.entryTimestampMillis, entry.exitTimestampMillis, entry.status,
                    entry.staffId, entry.staffName, entry.notes, entry.billAmount, entry.paidAmount,
                    entry.paymentMethod, entry.paymentStatus, entry.paymentRef, entry.receiptNo,
                    entry.discountAmount, entry.discountReason, entry.billableHours, entry.totalMinutes,
                    syncedFromCloud = false, savedAtMillis = System.currentTimeMillis()
                )
            )
        )
    }

    suspend fun saveLocalSettings(s: BusinessSettings) {
        dao.upsertSettings(
            LocalSettingsEntity(
                id = "default", businessName = s.businessName, address = s.address,
                contact = s.contact, email = s.email, openingTime = s.openingTime,
                closingTime = s.closingTime, capacity = s.capacity, currencySymbol = s.currencySymbol,
                taxPercent = s.taxPercent, ticketPrefix = s.ticketPrefix, receiptPrefix = s.receiptPrefix,
                allowStaffTimeEdit = s.allowStaffTimeEdit, rulesText = s.rulesText,
                ticketCounter = s.ticketCounter, receiptCounter = s.receiptCounter,
                lastSyncedAtMillis = System.currentTimeMillis()
            )
        )
    }
}
