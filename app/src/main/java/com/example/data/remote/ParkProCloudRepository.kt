package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.model.AuditLogEntry
import com.example.data.model.BusinessSettings
import com.example.data.model.CoAdminAccount
import com.example.data.model.DriverProfile
import com.example.data.model.MAIN_ADMIN_EMAIL
import com.example.data.model.ParkingEntry
import com.example.data.model.ParkingSlot
import com.example.data.model.ParkingZone
import com.example.data.model.PricingPlan
import com.example.data.model.StaffAccount
import com.example.data.model.WORKSPACE_ID
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class ParkProCloudRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Google Sign-In required before accessing Firestore.")

    private fun requireMainAdminEmail(): String {
        val user = auth.currentUser ?: throw IllegalStateException("Google Sign-In required.")
        val email = user.email?.lowercase() ?: ""
        if (email != MAIN_ADMIN_EMAIL || !user.isEmailVerified) {
            throw SecurityException("Only Main Admin ($MAIN_ADMIN_EMAIL) can perform this action.")
        }
        return email
    }

    private inline fun <reified T : Any> observeWorkspaceCollection(
        collection: String
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection(collection)
                .whereEqualTo("workspaceId", WORKSPACE_ID)
                .snapshots()
                .map { snap ->
                    snap.toObjects(T::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, collection)
                    }
                    throw error
                }
        )
    }

    fun observeZones(): Flow<List<ParkingZone>> = observeWorkspaceCollection("parking_zones")
    fun observeSlots(): Flow<List<ParkingSlot>> = observeWorkspaceCollection("parking_slots")
    fun observePricingPlans(): Flow<List<PricingPlan>> = observeWorkspaceCollection("pricing_plans")
    fun observeDrivers(): Flow<List<DriverProfile>> = observeWorkspaceCollection("drivers")
    fun observeParkingEntries(): Flow<List<ParkingEntry>> = observeWorkspaceCollection("parking_entries")
    fun observeAuditLogs(): Flow<List<AuditLogEntry>> = observeWorkspaceCollection("audit_logs")
    fun observeSettings(): Flow<List<BusinessSettings>> = observeWorkspaceCollection("app_settings")

    fun observeCoAdmins(): Flow<List<CoAdminAccount>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("co_admins")
                .snapshots()
                .map { snap ->
                    snap.toObjects(CoAdminAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "co_admins")
                    }
                    throw error
                }
        )
    }

    fun observeStaffAccounts(): Flow<List<StaffAccount>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("staff_accounts")
                .snapshots()
                .map { snap ->
                    snap.toObjects(StaffAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "staff_accounts")
                    }
                    throw error
                }
        )
    }

    /**
     * Real-time Co-Admin session watch. Emits false the instant Main Admin deletes or deactivates this Co-Admin.
     */
    fun observeCoAdminKeyValidity(credKey: String): Flow<Boolean> = flow {
        requireUserId()
        emitAll(
            db.collection("co_admin_keys").document(credKey)
                .snapshots()
                .map { snap ->
                    snap.exists() && (snap.getBoolean("active") == true)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    emit(false)
                }
        )
    }

    fun observeStaffKeyValidity(credKey: String): Flow<Boolean> = flow {
        requireUserId()
        emitAll(
            db.collection("staff_keys").document(credKey)
                .snapshots()
                .map { snap ->
                    snap.exists() && (snap.getBoolean("active") == true)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    emit(false)
                }
        )
    }

    suspend fun verifyAndActivateCoAdmin(name: String, password: String): Result<CoAdminAccount> {
        val cleanName = name.trim()
        val key = CryptoUtils.coAdminCredentialKey(cleanName, password)
        return try {
            val uid = requireUserId()
            val keyDoc = db.collection("co_admin_keys").document(key).get().await()
            if (!keyDoc.exists() || keyDoc.getBoolean("active") != true) {
                return Result.failure(IllegalArgumentException("Invalid Admin name or password, or access was disabled."))
            }
            val coAdminId = keyDoc.getString("coAdminId") ?: ""
            val verifiedName = keyDoc.getString("name") ?: cleanName
            val sessionPayload = mapOf(
                "userId" to uid,
                "coAdminId" to coAdminId,
                "credentialKey" to key,
                "name" to verifiedName,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("active_coadmin_uids").document(uid).set(sessionPayload).await()
            logAudit(verifiedName, "ADMIN", "ADMIN_LOGIN", "Admin signed in")
            Result.success(CoAdminAccount(id = coAdminId, name = verifiedName, credentialKey = key, active = true))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "co_admin_keys/$key")
            Result.failure(e)
        }
    }

    suspend fun verifyAndActivateStaff(identifier: String, password: String): Result<StaffAccount> {
        val cleanId = identifier.trim()
        val key = CryptoUtils.staffCredentialKey(cleanId, password)
        return try {
            val uid = requireUserId()
            val keyDoc = db.collection("staff_keys").document(key).get().await()
            if (!keyDoc.exists() || keyDoc.getBoolean("active") != true) {
                return Result.failure(IllegalArgumentException("Invalid Staff ID/Name or password."))
            }
            val staffId = keyDoc.getString("staffId") ?: ""
            val fullName = keyDoc.getString("fullName") ?: cleanId
            val empId = keyDoc.getString("employeeId") ?: cleanId.uppercase()
            val sessionPayload = mapOf(
                "userId" to uid,
                "staffId" to staffId,
                "credentialKey" to key,
                "fullName" to fullName,
                "employeeId" to empId,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("active_staff_uids").document(uid).set(sessionPayload).await()
            logAudit(fullName, "STAFF", "STAFF_LOGIN", "Staff ($empId) signed in")
            Result.success(
                StaffAccount(
                    id = staffId,
                    fullName = fullName,
                    employeeId = empId,
                    credentialKey = key,
                    active = true
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "staff_keys/$key")
            Result.failure(e)
        }
    }

    suspend fun clearActiveRoleSession() {
        val uid = auth.currentUser?.uid ?: return
        try {
            db.collection("active_coadmin_uids").document(uid).delete().await()
        } catch (_: Exception) {}
        try {
            db.collection("active_staff_uids").document(uid).delete().await()
        } catch (_: Exception) {}
    }

    // --- MAIN ADMIN ONLY: CO-ADMIN CRUD ---
    suspend fun createCoAdmin(name: String, password: String): Result<Unit> {
        val cleanName = name.trim()
        if (cleanName.length < 2 || cleanName.length > 80) {
            return Result.failure(IllegalArgumentException("Name must be 2 to 80 characters."))
        }
        if (password.length < 4) {
            return Result.failure(IllegalArgumentException("Password must be at least 4 characters."))
        }
        return try {
            val mainEmail = requireMainAdminEmail()
            val coAdminId = "ca_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val credKey = CryptoUtils.coAdminCredentialKey(cleanName, password)
            val batch = db.batch()
            val caRef = db.collection("co_admins").document(coAdminId)
            val keyRef = db.collection("co_admin_keys").document(credKey)
            batch.set(
                caRef,
                mapOf(
                    "name" to cleanName,
                    "credentialKey" to credKey,
                    "active" to true,
                    "createdByEmail" to mainEmail,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                keyRef,
                mapOf(
                    "coAdminId" to coAdminId,
                    "name" to cleanName,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            logAudit("Main Admin", "MAIN_ADMIN", "CREATE_CO_ADMIN", "Created Co-Admin: $cleanName")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "co_admins")
            Result.failure(e)
        }
    }

    suspend fun removeCoAdmin(coAdmin: CoAdminAccount): Result<Unit> {
        return try {
            requireMainAdminEmail()
            val batch = db.batch()
            batch.delete(db.collection("co_admins").document(coAdmin.id))
            if (coAdmin.credentialKey.isNotBlank()) {
                batch.delete(db.collection("co_admin_keys").document(coAdmin.credentialKey))
            }
            batch.commit().await()
            logAudit("Main Admin", "MAIN_ADMIN", "REMOVE_CO_ADMIN", "Forcefully removed Co-Admin: ${coAdmin.name}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "co_admins/${coAdmin.id}")
            Result.failure(e)
        }
    }

    // --- STAFF MANAGEMENT (MAIN ADMIN & CO-ADMIN) ---
    suspend fun createStaffAccount(
        fullName: String,
        employeeId: String,
        mobile: String,
        email: String,
        password: String,
        actorName: String,
        actorRole: String
    ): Result<Unit> {
        val cleanName = fullName.trim()
        val cleanEmp = employeeId.trim().uppercase()
        val cleanMobile = mobile.trim()
        if (cleanName.length < 2 || cleanEmp.length < 2 || cleanMobile.length < 6 || password.length < 4) {
            return Result.failure(IllegalArgumentException("Provide valid name, Employee ID, mobile (6+ chars), and password (4+ chars)."))
        }
        return try {
            val uid = requireUserId()
            val staffId = "st_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            // Support login via Employee ID OR Full Name using same password by writing primary key (employeeId)
            val credKey = CryptoUtils.staffCredentialKey(cleanEmp, password)
            val batch = db.batch()
            val staffMap = mutableMapOf<String, Any>(
                "fullName" to cleanName,
                "employeeId" to cleanEmp,
                "mobile" to cleanMobile,
                "credentialKey" to credKey,
                "active" to true,
                "createdByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (email.isNotBlank()) staffMap["email"] = email.trim().lowercase()
            batch.set(db.collection("staff_accounts").document(staffId), staffMap)
            batch.set(
                db.collection("staff_keys").document(credKey),
                mapOf(
                    "staffId" to staffId,
                    "fullName" to cleanName,
                    "employeeId" to cleanEmp,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            logAudit(actorName, actorRole, "CREATE_STAFF", "Created staff $cleanName ($cleanEmp)")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "staff_accounts")
            Result.failure(e)
        }
    }

    suspend fun toggleStaffStatus(staff: StaffAccount, actorName: String, actorRole: String): Result<Unit> {
        return try {
            requireUserId()
            val newActive = !staff.active
            val batch = db.batch()
            batch.update(
                db.collection("staff_accounts").document(staff.id),
                mapOf("active" to newActive, "updatedAt" to FieldValue.serverTimestamp())
            )
            if (staff.credentialKey.isNotBlank()) {
                batch.update(
                    db.collection("staff_keys").document(staff.credentialKey),
                    mapOf("active" to newActive)
                )
            }
            batch.commit().await()
            logAudit(actorName, actorRole, "TOGGLE_STAFF", "Set ${staff.employeeId} active=$newActive")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "staff_accounts/${staff.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteStaffAccount(staff: StaffAccount, actorName: String, actorRole: String): Result<Unit> {
        return try {
            requireUserId()
            val batch = db.batch()
            batch.delete(db.collection("staff_accounts").document(staff.id))
            if (staff.credentialKey.isNotBlank()) {
                batch.delete(db.collection("staff_keys").document(staff.credentialKey))
            }
            batch.commit().await()
            logAudit(actorName, actorRole, "DELETE_STAFF", "Deleted staff ${staff.fullName} (${staff.employeeId})")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "staff_accounts/${staff.id}")
            Result.failure(e)
        }
    }

    // --- ZONES & SLOTS ---
    suspend fun saveZone(zone: ParkingZone, actorName: String, actorRole: String): Result<Unit> {
        return try {
            requireUserId()
            val id = zone.id.ifBlank { "z_${UUID.randomUUID().toString().replace("-", "").take(10)}" }
            val ref = db.collection("parking_zones").document(id)
            if (zone.id.isBlank()) {
                ref.set(
                    mapOf(
                        "workspaceId" to WORKSPACE_ID,
                        "name" to zone.name.trim(),
                        "description" to zone.description.trim(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "name" to zone.name.trim(),
                        "description" to zone.description.trim(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            logAudit(actorName, actorRole, "SAVE_ZONE", "Saved zone ${zone.name}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "parking_zones")
            Result.failure(e)
        }
    }

    suspend fun deleteZone(zoneId: String, actorName: String, actorRole: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("parking_zones").document(zoneId).delete().await()
            logAudit(actorName, actorRole, "DELETE_ZONE", "Deleted zone $zoneId")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "parking_zones/$zoneId")
            Result.failure(e)
        }
    }

    suspend fun saveSlot(slot: ParkingSlot, actorName: String, actorRole: String): Result<Unit> {
        return try {
            requireUserId()
            val id = slot.id.ifBlank { "sl_${UUID.randomUUID().toString().replace("-", "").take(10)}" }
            val ref = db.collection("parking_slots").document(id)
            if (slot.id.isBlank()) {
                ref.set(
                    mapOf(
                        "workspaceId" to WORKSPACE_ID,
                        "zoneId" to slot.zoneId,
                        "code" to slot.code.trim().uppercase(),
                        "status" to slot.status,
                        "currentEntryId" to slot.currentEntryId,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "status" to slot.status,
                        "currentEntryId" to slot.currentEntryId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            logAudit(actorName, actorRole, "SAVE_SLOT", "Saved slot ${slot.code} (${slot.status})")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "parking_slots")
            Result.failure(e)
        }
    }

    suspend fun deleteSlot(slotId: String, actorName: String, actorRole: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("parking_slots").document(slotId).delete().await()
            logAudit(actorName, actorRole, "DELETE_SLOT", "Deleted slot $slotId")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "parking_slots/$slotId")
            Result.failure(e)
        }
    }

    // --- PRICING PLANS ---
    suspend fun savePricingPlan(plan: PricingPlan, actorName: String, actorRole: String): Result<Unit> {
        return try {
            requireUserId()
            val id = plan.id.ifBlank { "pl_${UUID.randomUUID().toString().replace("-", "").take(10)}" }
            val ref = db.collection("pricing_plans").document(id)
            if (plan.id.isBlank()) {
                ref.set(
                    mapOf(
                        "workspaceId" to WORKSPACE_ID,
                        "name" to plan.name.trim(),
                        "vehicleType" to plan.vehicleType,
                        "firstHourRate" to plan.firstHourRate,
                        "additionalHourRate" to plan.additionalHourRate,
                        "dailyRate" to plan.dailyRate,
                        "monthlyRate" to plan.monthlyRate,
                        "graceMinutes" to plan.graceMinutes,
                        "overnightCharge" to plan.overnightCharge,
                        "maxDailyCharge" to plan.maxDailyCharge,
                        "roundUpHour" to plan.roundUpHour,
                        "active" to plan.active,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "name" to plan.name.trim(),
                        "vehicleType" to plan.vehicleType,
                        "firstHourRate" to plan.firstHourRate,
                        "additionalHourRate" to plan.additionalHourRate,
                        "dailyRate" to plan.dailyRate,
                        "monthlyRate" to plan.monthlyRate,
                        "graceMinutes" to plan.graceMinutes,
                        "overnightCharge" to plan.overnightCharge,
                        "maxDailyCharge" to plan.maxDailyCharge,
                        "roundUpHour" to plan.roundUpHour,
                        "active" to plan.active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            logAudit(actorName, actorRole, "SAVE_PRICING", "Saved pricing plan ${plan.name}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "pricing_plans")
            Result.failure(e)
        }
    }

    suspend fun deletePricingPlan(planId: String, actorName: String, actorRole: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("pricing_plans").document(planId).delete().await()
            logAudit(actorName, actorRole, "DELETE_PRICING", "Deleted pricing plan $planId")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "pricing_plans/$planId")
            Result.failure(e)
        }
    }

    // --- PARKING ENTRIES & CHECKOUT (STAFF -> ADMIN LIVE SYNC) ---
    suspend fun submitNewEntry(
        entry: ParkingEntry,
        driver: DriverProfile,
        existingDriver: DriverProfile?,
        currentCounter: Long,
        ticketPrefix: String
    ): Result<ParkingEntry> {
        return try {
            val uid = requireUserId()
            val nextNum = currentCounter + 1L
            val ticketNo = "$ticketPrefix${nextNum.toString().padStart(6, '0')}"
            val entryId = "ent_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val driverId = existingDriver?.id?.takeIf { it.isNotBlank() }
                ?: "drv_${UUID.randomUUID().toString().replace("-", "").take(12)}"

            val batch = db.batch()
            val driverRef = db.collection("drivers").document(driverId)
            if (existingDriver == null) {
                val drvMap = mutableMapOf<String, Any>(
                    "workspaceId" to WORKSPACE_ID,
                    "fullName" to driver.fullName.trim(),
                    "mobile" to driver.mobile.trim(),
                    "address" to driver.address.trim(),
                    "aadhaarMasked" to driver.aadhaarMasked,
                    "aadhaarEnc" to driver.aadhaarEnc,
                    "licenseNo" to driver.licenseNo.trim(),
                    "notes" to driver.notes.trim(),
                    "totalVisits" to 1L,
                    "totalSpent" to 0L,
                    "lastVisitMillis" to entry.entryTimestampMillis,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(driverRef, drvMap)
            } else {
                val updateDrv = mutableMapOf<String, Any>(
                    "fullName" to driver.fullName.trim(),
                    "totalVisits" to (existingDriver.totalVisits + 1L),
                    "lastVisitMillis" to entry.entryTimestampMillis,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (driver.address.isNotBlank()) updateDrv["address"] = driver.address.trim()
                if (driver.licenseNo.isNotBlank()) updateDrv["licenseNo"] = driver.licenseNo.trim()
                if (driver.aadhaarMasked.isNotBlank()) {
                    updateDrv["aadhaarMasked"] = driver.aadhaarMasked
                    updateDrv["aadhaarEnc"] = driver.aadhaarEnc
                }
                batch.update(driverRef, updateDrv)
            }

            val finalEntry = entry.copy(
                id = entryId,
                ticketNo = ticketNo,
                driverId = driverId,
                createdByUid = uid
            )
            val entryMap = mutableMapOf<String, Any>(
                "workspaceId" to WORKSPACE_ID,
                "ticketNo" to ticketNo,
                "driverId" to driverId,
                "driverName" to finalEntry.driverName.trim(),
                "driverMobile" to finalEntry.driverMobile.trim(),
                "vehicleNumber" to finalEntry.vehicleNumber.trim().uppercase(),
                "vehicleType" to finalEntry.vehicleType,
                "vehicleModel" to finalEntry.vehicleModel.trim(),
                "vehicleColor" to finalEntry.vehicleColor.trim(),
                "vehicleCategory" to finalEntry.vehicleCategory,
                "parkingType" to finalEntry.parkingType,
                "slotId" to finalEntry.slotId,
                "slotCode" to finalEntry.slotCode,
                "zoneName" to finalEntry.zoneName,
                "entryTimestampMillis" to finalEntry.entryTimestampMillis,
                "status" to "Parked",
                "staffId" to finalEntry.staffId,
                "staffName" to finalEntry.staffName,
                "createdByUid" to uid,
                "notes" to finalEntry.notes.trim(),
                "billAmount" to 0L,
                "paidAmount" to 0L,
                "paymentMethod" to "",
                "paymentStatus" to "",
                "paymentRef" to "",
                "receiptNo" to "",
                "discountAmount" to 0L,
                "discountReason" to "",
                "billableHours" to 0L,
                "totalMinutes" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(db.collection("parking_entries").document(entryId), entryMap)

            if (finalEntry.slotId.isNotBlank()) {
                batch.update(
                    db.collection("parking_slots").document(finalEntry.slotId),
                    mapOf(
                        "status" to "Occupied",
                        "currentEntryId" to entryId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.update(
                db.collection("app_settings").document("default"),
                mapOf(
                    "ticketCounter" to nextNum,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            logAudit(finalEntry.staffName, "STAFF", "NEW_ENTRY", "Ticket $ticketNo created for ${finalEntry.driverName}")
            Result.success(finalEntry)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "parking_entries")
            Result.failure(e)
        }
    }

    suspend fun completeCheckout(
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
        currentReceiptCounter: Long,
        receiptPrefix: String,
        driverCurrentSpent: Long,
        actorName: String,
        actorRole: String
    ): Result<ParkingEntry> {
        return try {
            requireUserId()
            val nextRcp = currentReceiptCounter + 1L
            val receiptNo = "$receiptPrefix${nextRcp.toString().padStart(6, '0')}"

            val batch = db.batch()
            val updateMap = mutableMapOf<String, Any>(
                "exitTimestampMillis" to exitMillis,
                "status" to "CheckedOut",
                "billAmount" to billAmount,
                "paidAmount" to paidAmount,
                "paymentMethod" to paymentMethod,
                "paymentStatus" to paymentStatus,
                "paymentRef" to paymentRef.trim(),
                "receiptNo" to receiptNo,
                "billableHours" to billableHours,
                "totalMinutes" to totalMinutes,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (actorRole != "STAFF" && discountAmount > 0L) {
                updateMap["discountAmount"] = discountAmount
                updateMap["discountReason"] = discountReason.trim()
            }
            batch.update(db.collection("parking_entries").document(entry.id), updateMap)

            if (entry.slotId.isNotBlank()) {
                batch.update(
                    db.collection("parking_slots").document(entry.slotId),
                    mapOf(
                        "status" to "Available",
                        "currentEntryId" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            if (entry.driverId.isNotBlank()) {
                batch.update(
                    db.collection("drivers").document(entry.driverId),
                    mapOf(
                        "totalSpent" to (driverCurrentSpent + paidAmount),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.update(
                db.collection("app_settings").document("default"),
                mapOf(
                    "receiptCounter" to nextRcp,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            logAudit(actorName, actorRole, "CHECKOUT", "Checked out ${entry.ticketNo} • $receiptNo • Paid $paidAmount ($paymentStatus)")
            Result.success(
                entry.copy(
                    exitTimestampMillis = exitMillis,
                    status = "CheckedOut",
                    billAmount = billAmount,
                    paidAmount = paidAmount,
                    paymentMethod = paymentMethod,
                    paymentStatus = paymentStatus,
                    paymentRef = paymentRef,
                    receiptNo = receiptNo,
                    discountAmount = discountAmount,
                    discountReason = discountReason,
                    billableHours = billableHours,
                    totalMinutes = totalMinutes
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "parking_entries/${entry.id}")
            Result.failure(e)
        }
    }

    suspend fun updateParkingEntryAdmin(
        entryId: String,
        driverName: String,
        driverMobile: String,
        vehicleNumber: String,
        notes: String,
        status: String,
        actorName: String,
        actorRole: String
    ): Result<Unit> {
        return try {
            requireUserId()
            db.collection("parking_entries").document(entryId).update(
                mapOf(
                    "driverName" to driverName.trim(),
                    "driverMobile" to driverMobile.trim(),
                    "vehicleNumber" to vehicleNumber.trim().uppercase(),
                    "notes" to notes.trim(),
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAudit(actorName, actorRole, "EDIT_ENTRY", "Admin edited entry $entryId ($status)")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "parking_entries/$entryId")
            Result.failure(e)
        }
    }

    suspend fun deleteParkingEntryAdmin(entry: ParkingEntry, actorName: String, actorRole: String): Result<Unit> {
        return try {
            requireUserId()
            val batch = db.batch()
            batch.delete(db.collection("parking_entries").document(entry.id))
            if (entry.slotId.isNotBlank() && entry.status == "Parked") {
                batch.update(
                    db.collection("parking_slots").document(entry.slotId),
                    mapOf("status" to "Available", "currentEntryId" to "", "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            batch.commit().await()
            logAudit(actorName, actorRole, "DELETE_ENTRY", "Deleted entry ${entry.ticketNo}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "parking_entries/${entry.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteDriverAdmin(driver: DriverProfile, actorName: String, actorRole: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("drivers").document(driver.id).delete().await()
            logAudit(actorName, actorRole, "DELETE_DRIVER", "Deleted driver ${driver.fullName}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "drivers/${driver.id}")
            Result.failure(e)
        }
    }

    suspend fun saveSettings(settings: BusinessSettings, actorName: String, actorRole: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("app_settings").document("default").set(
                mapOf(
                    "workspaceId" to WORKSPACE_ID,
                    "businessName" to settings.businessName.trim(),
                    "address" to settings.address.trim(),
                    "contact" to settings.contact.trim(),
                    "email" to settings.email.trim(),
                    "openingTime" to settings.openingTime,
                    "closingTime" to settings.closingTime,
                    "capacity" to settings.capacity,
                    "currencySymbol" to settings.currencySymbol.trim().ifBlank { "₹" },
                    "taxPercent" to settings.taxPercent,
                    "ticketPrefix" to settings.ticketPrefix.trim().ifBlank { "PKG-2026-" },
                    "receiptPrefix" to settings.receiptPrefix.trim().ifBlank { "RCP-2026-" },
                    "allowStaffTimeEdit" to settings.allowStaffTimeEdit,
                    "rulesText" to settings.rulesText.trim(),
                    "ticketCounter" to settings.ticketCounter,
                    "receiptCounter" to settings.receiptCounter,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAudit(actorName, actorRole, "UPDATE_SETTINGS", "Updated facility and billing settings")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "app_settings/default")
            Result.failure(e)
        }
    }

    suspend fun logAudit(actorName: String, actorRole: String, action: String, details: String) {
        val uid = auth.currentUser?.uid ?: return
        try {
            val id = "al_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            db.collection("audit_logs").document(id).set(
                mapOf(
                    "workspaceId" to WORKSPACE_ID,
                    "actorUid" to uid,
                    "actorName" to actorName.ifBlank { "User" },
                    "actorRole" to actorRole,
                    "action" to action,
                    "details" to details.take(490),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "audit_logs")
        }
    }

    suspend fun seedDefaultWorkspaceIfEmpty(): Result<Unit> {
        return try {
            requireUserId()
            val settingsSnap = db.collection("app_settings").document("default").get().await()
            if (settingsSnap.exists()) return Result.success(Unit)

            val batch = db.batch()
            val defaults = BusinessSettings()
            batch.set(
                db.collection("app_settings").document("default"),
                mapOf(
                    "workspaceId" to WORKSPACE_ID,
                    "businessName" to defaults.businessName,
                    "address" to defaults.address,
                    "contact" to defaults.contact,
                    "email" to defaults.email,
                    "openingTime" to defaults.openingTime,
                    "closingTime" to defaults.closingTime,
                    "capacity" to defaults.capacity,
                    "currencySymbol" to defaults.currencySymbol,
                    "taxPercent" to defaults.taxPercent,
                    "ticketPrefix" to defaults.ticketPrefix,
                    "receiptPrefix" to defaults.receiptPrefix,
                    "allowStaffTimeEdit" to defaults.allowStaffTimeEdit,
                    "rulesText" to defaults.rulesText,
                    "ticketCounter" to 0L,
                    "receiptCounter" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            val zones = listOf(
                Triple("z_a", "Zone A (Four Wheelers / SUV)", "Ground Floor Covered"),
                Triple("z_b", "Zone B (Two Wheelers)", "East Wing Bay"),
                Triple("z_c", "Zone C (Commercial / EV)", "Open Deck")
            )
            zones.forEach { (id, name, desc) ->
                batch.set(
                    db.collection("parking_zones").document(id),
                    mapOf(
                        "workspaceId" to WORKSPACE_ID,
                        "name" to name,
                        "description" to desc,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val slots = listOf(
                Triple("sl_a1", "z_a", "A-001"),
                Triple("sl_a2", "z_a", "A-002"),
                Triple("sl_a3", "z_a", "A-003"),
                Triple("sl_b1", "z_b", "B-001"),
                Triple("sl_b2", "z_b", "B-002"),
                Triple("sl_c1", "z_c", "C-001")
            )
            slots.forEach { (id, zId, code) ->
                batch.set(
                    db.collection("parking_slots").document(id),
                    mapOf(
                        "workspaceId" to WORKSPACE_ID,
                        "zoneId" to zId,
                        "code" to code,
                        "status" to "Available",
                        "currentEntryId" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val plans = listOf(
                PricingPlan(id = "p_2w", name = "Two Wheeler Standard", vehicleType = "Two Wheeler", firstHourRate = 20L, additionalHourRate = 10L, dailyRate = 100L, monthlyRate = 1200L, graceMinutes = 10L, overnightCharge = 40L, maxDailyCharge = 100L),
                PricingPlan(id = "p_3w", name = "Three Wheeler Standard", vehicleType = "Three Wheeler", firstHourRate = 30L, additionalHourRate = 15L, dailyRate = 150L, monthlyRate = 1800L, graceMinutes = 10L, overnightCharge = 60L, maxDailyCharge = 150L),
                PricingPlan(id = "p_4w", name = "Four Wheeler Standard", vehicleType = "Four Wheeler", firstHourRate = 40L, additionalHourRate = 20L, dailyRate = 250L, monthlyRate = 3500L, graceMinutes = 15L, overnightCharge = 100L, maxDailyCharge = 250L),
                PricingPlan(id = "p_suv", name = "SUV Premium", vehicleType = "SUV", firstHourRate = 50L, additionalHourRate = 30L, dailyRate = 320L, monthlyRate = 4500L, graceMinutes = 15L, overnightCharge = 120L, maxDailyCharge = 320L),
                PricingPlan(id = "p_10_12w", name = "10-12 Wheeler Daily", vehicleType = "10-12 Wheeler", firstHourRate = 0L, additionalHourRate = 0L, dailyRate = 100L, monthlyRate = 3000L, graceMinutes = 0L, overnightCharge = 0L, maxDailyCharge = 100L, roundUpHour = false),
                PricingPlan(id = "p_com", name = "Commercial / Bus / Truck", vehicleType = "Commercial Vehicle", firstHourRate = 80L, additionalHourRate = 50L, dailyRate = 600L, monthlyRate = 8000L, graceMinutes = 10L, overnightCharge = 200L, maxDailyCharge = 600L)
            )
            plans.forEach { pl ->
                batch.set(
                    db.collection("pricing_plans").document(pl.id),
                    mapOf(
                        "workspaceId" to WORKSPACE_ID,
                        "name" to pl.name,
                        "vehicleType" to pl.vehicleType,
                        "firstHourRate" to pl.firstHourRate,
                        "additionalHourRate" to pl.additionalHourRate,
                        "dailyRate" to pl.dailyRate,
                        "monthlyRate" to pl.monthlyRate,
                        "graceMinutes" to pl.graceMinutes,
                        "overnightCharge" to pl.overnightCharge,
                        "maxDailyCharge" to pl.maxDailyCharge,
                        "roundUpHour" to pl.roundUpHour,
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "app_settings/default")
            Result.failure(e)
        }
    }
}
