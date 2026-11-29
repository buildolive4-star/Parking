package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ParkProLocalRepository
import com.example.data.model.AuditLogEntry
import com.example.data.model.BusinessSettings
import com.example.data.model.CoAdminAccount
import com.example.data.model.DataMode
import com.example.data.model.DriverProfile
import com.example.data.model.LocalBackupSummary
import com.example.data.model.MAIN_ADMIN_EMAIL
import com.example.data.model.ParkingEntry
import com.example.data.model.ParkingSlot
import com.example.data.model.ParkingZone
import com.example.data.model.PricingPlan
import com.example.data.model.StaffAccount
import com.example.data.model.UiState
import com.example.data.model.UserRole
import com.example.data.remote.CryptoUtils
import com.example.data.remote.ParkProCloudRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SessionState(
    val role: UserRole = UserRole.NONE,
    val dataMode: DataMode = DataMode.CLOUD,
    val actorId: String = "",
    val actorName: String = "",
    val credentialKey: String = "",
    val isDarkTheme: Boolean = false,
    val isAdminSwitchingToStaff: Boolean = false,
    val isBusy: Boolean = false,
    val authError: String? = null,
    val forcedEvictionNotice: String? = null
)

class ParkProViewModel(
    private val cloudRepo: ParkProCloudRepository,
    private val localRepo: ParkProLocalRepository,
    private val currentUserId: String,
    private val currentUserEmail: String,
    private val isEmailVerified: Boolean
) : ViewModel() {

    private val _session = MutableStateFlow(SessionState())
    val session: StateFlow<SessionState> = _session.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _lastCreatedEntry = MutableStateFlow<ParkingEntry?>(null)
    val lastCreatedEntry: StateFlow<ParkingEntry?> = _lastCreatedEntry.asStateFlow()

    private var revocationWatchJob: Job? = null
    private var cloudCollectionJob: Job? = null

    private val _zones = MutableStateFlow<List<ParkingZone>>(emptyList())
    val zones: StateFlow<List<ParkingZone>> = _zones.asStateFlow()

    private val _slots = MutableStateFlow<List<ParkingSlot>>(emptyList())
    val slots: StateFlow<List<ParkingSlot>> = _slots.asStateFlow()

    private val _pricingPlans = MutableStateFlow<List<PricingPlan>>(emptyList())
    val pricingPlans: StateFlow<List<PricingPlan>> = _pricingPlans.asStateFlow()

    private val _drivers = MutableStateFlow<List<DriverProfile>>(emptyList())
    val drivers: StateFlow<List<DriverProfile>> = _drivers.asStateFlow()

    private val _entries = MutableStateFlow<List<ParkingEntry>>(emptyList())
    val entries: StateFlow<List<ParkingEntry>> = _entries.asStateFlow()

    private val _staffAccounts = MutableStateFlow<List<StaffAccount>>(emptyList())
    val staffAccounts: StateFlow<List<StaffAccount>> = _staffAccounts.asStateFlow()

    private val _coAdmins = MutableStateFlow<List<CoAdminAccount>>(emptyList())
    val coAdmins: StateFlow<List<CoAdminAccount>> = _coAdmins.asStateFlow()

    private val _auditLogs = MutableStateFlow<List<AuditLogEntry>>(emptyList())
    val auditLogs: StateFlow<List<AuditLogEntry>> = _auditLogs.asStateFlow()

    private val _settings = MutableStateFlow(BusinessSettings())
    val settings: StateFlow<BusinessSettings> = _settings.asStateFlow()

    private val _dataUiState = MutableStateFlow<UiState<Unit>>(UiState.Success(Unit))
    val dataUiState: StateFlow<UiState<Unit>> = _dataUiState.asStateFlow()

    val localBackupSummary: StateFlow<LocalBackupSummary> = localRepo.observeBackupSummary()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), LocalBackupSummary())

    val isMainAdminEmailUser: Boolean
        get() = currentUserEmail.equals(MAIN_ADMIN_EMAIL, ignoreCase = true) && isEmailVerified

    fun clearToast() {
        _toastMessage.value = null
    }

    fun clearAuthError() {
        _session.value = _session.value.copy(authError = null)
    }

    fun dismissEvictionNotice() {
        _session.value = _session.value.copy(forcedEvictionNotice = null)
    }

    fun clearLastCreatedEntry() {
        _lastCreatedEntry.value = null
    }

    fun toggleTheme() {
        _session.value = _session.value.copy(isDarkTheme = !_session.value.isDarkTheme)
    }

    fun toggleAdminToStaffPreview(enable: Boolean) {
        if (_session.value.role == UserRole.MAIN_ADMIN || _session.value.role == UserRole.CO_ADMIN) {
            _session.value = _session.value.copy(isAdminSwitchingToStaff = enable)
        }
    }

    fun enterMainAdminPanel() {
        if (!isMainAdminEmailUser) {
            _session.value = _session.value.copy(
                authError = "Main Admin access is restricted exclusively to $MAIN_ADMIN_EMAIL"
            )
            return
        }
        viewModelScope.launch {
            _session.value = _session.value.copy(isBusy = true, authError = null, forcedEvictionNotice = null)
            cloudRepo.seedDefaultWorkspaceIfEmpty()
            _session.value = _session.value.copy(
                role = UserRole.MAIN_ADMIN,
                dataMode = DataMode.CLOUD,
                actorId = currentUserId,
                actorName = "Main Admin",
                credentialKey = "",
                isAdminSwitchingToStaff = false,
                isBusy = false
            )
            startCloudWorkspaceStreams(UserRole.MAIN_ADMIN)
        }
    }

    fun loginAsCoAdmin(name: String, password: String) {
        if (name.isBlank() || password.isBlank()) {
            _session.value = _session.value.copy(authError = "Enter Co-Admin name and password.")
            return
        }
        viewModelScope.launch {
            _session.value = _session.value.copy(isBusy = true, authError = null, forcedEvictionNotice = null)
            val result = cloudRepo.verifyAndActivateCoAdmin(name, password)
            result.onSuccess { ca ->
                _session.value = _session.value.copy(
                    role = UserRole.CO_ADMIN,
                    dataMode = DataMode.CLOUD,
                    actorId = ca.id,
                    actorName = ca.name,
                    credentialKey = ca.credentialKey,
                    isAdminSwitchingToStaff = false,
                    isBusy = false
                )
                startCloudWorkspaceStreams(UserRole.CO_ADMIN)
                startCoAdminRevocationWatcher(ca.credentialKey)
            }.onFailure { err ->
                _session.value = _session.value.copy(
                    isBusy = false,
                    authError = err.message ?: "Co-Admin authentication failed."
                )
            }
        }
    }

    fun loginAsStaff(identifier: String, password: String) {
        if (identifier.isBlank() || password.isBlank()) {
            _session.value = _session.value.copy(authError = "Enter Staff ID and password.")
            return
        }
        viewModelScope.launch {
            _session.value = _session.value.copy(isBusy = true, authError = null, forcedEvictionNotice = null)
            val result = cloudRepo.verifyAndActivateStaff(identifier, password)
            result.onSuccess { st ->
                _session.value = _session.value.copy(
                    role = UserRole.STAFF,
                    dataMode = DataMode.CLOUD,
                    actorId = st.employeeId.ifBlank { st.id },
                    actorName = st.fullName,
                    credentialKey = st.credentialKey,
                    isAdminSwitchingToStaff = false,
                    isBusy = false
                )
                startCloudWorkspaceStreams(UserRole.STAFF)
                startStaffRevocationWatcher(st.credentialKey)
            }.onFailure { err ->
                _session.value = _session.value.copy(
                    isBusy = false,
                    authError = err.message ?: "Staff authentication failed."
                )
            }
        }
    }

    fun enterLocalPracticeMode(asAdmin: Boolean) {
        stopWorkspaceStreams()
        viewModelScope.launch {
            _session.value = _session.value.copy(isBusy = true, authError = null, forcedEvictionNotice = null)
            localRepo.ensureLocalSeedData(_zones.value, _pricingPlans.value)
            _session.value = _session.value.copy(
                role = if (asAdmin) UserRole.MAIN_ADMIN else UserRole.STAFF,
                dataMode = DataMode.LOCAL_PRACTICE,
                actorId = currentUserId,
                actorName = if (asAdmin) "Local Admin" else "Local Staff",
                credentialKey = "",
                isAdminSwitchingToStaff = false,
                isBusy = false
            )
            startLocalRoomStreams()
        }
    }

    fun exitRolePanel() {
        val wasCloud = _session.value.dataMode == DataMode.CLOUD
        stopWorkspaceStreams()
        _session.value = _session.value.copy(
            role = UserRole.NONE,
            actorId = "",
            actorName = "",
            credentialKey = "",
            isAdminSwitchingToStaff = false
        )
        if (wasCloud) {
            viewModelScope.launch { cloudRepo.clearActiveRoleSession() }
        }
    }

    private fun startCoAdminRevocationWatcher(credKey: String) {
        revocationWatchJob?.cancel()
        revocationWatchJob = viewModelScope.launch {
            cloudRepo.observeCoAdminKeyValidity(credKey).collectLatest { isValid ->
                if (!isValid && _session.value.role == UserRole.CO_ADMIN && _session.value.dataMode == DataMode.CLOUD) {
                    stopWorkspaceStreams()
                    cloudRepo.clearActiveRoleSession()
                    _session.value = _session.value.copy(
                        role = UserRole.NONE,
                        actorId = "",
                        actorName = "",
                        credentialKey = "",
                        isAdminSwitchingToStaff = false,
                        forcedEvictionNotice = "Your Co-Admin access was removed by Main Admin ($MAIN_ADMIN_EMAIL). You have been returned to login."
                    )
                }
            }
        }
    }

    private fun startStaffRevocationWatcher(credKey: String) {
        revocationWatchJob?.cancel()
        revocationWatchJob = viewModelScope.launch {
            cloudRepo.observeStaffKeyValidity(credKey).collectLatest { isValid ->
                if (!isValid && _session.value.role == UserRole.STAFF && _session.value.dataMode == DataMode.CLOUD) {
                    stopWorkspaceStreams()
                    cloudRepo.clearActiveRoleSession()
                    _session.value = _session.value.copy(
                        role = UserRole.NONE,
                        actorId = "",
                        actorName = "",
                        credentialKey = "",
                        isAdminSwitchingToStaff = false,
                        forcedEvictionNotice = "Your Staff account was deactivated or removed by Admin."
                    )
                }
            }
        }
    }

    private fun stopWorkspaceStreams() {
        revocationWatchJob?.cancel()
        revocationWatchJob = null
        cloudCollectionJob?.cancel()
        cloudCollectionJob = null
    }

    private fun <T> Flow<T>.unwrapFirestoreErrors(label: String): Flow<T> = this.catch { error ->
        val fsErr = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsErr == null && error is CancellationException) throw error
        val rootError = fsErr ?: error
        Log.w("ParkProVM", "Error observing $label", rootError)
        _dataUiState.value = UiState.Error(rootError.message ?: "Failed to sync $label")
    }

    private fun startCloudWorkspaceStreams(role: UserRole) {
        cloudCollectionJob?.cancel()
        _dataUiState.value = UiState.Loading
        cloudCollectionJob = viewModelScope.launch {
            launch {
                cloudRepo.observeZones().unwrapFirestoreErrors("zones").collectLatest {
                    _zones.value = it.sortedBy { z -> z.name }
                    _dataUiState.value = UiState.Success(Unit)
                }
            }
            launch {
                cloudRepo.observeSlots().unwrapFirestoreErrors("slots").collectLatest {
                    _slots.value = it.sortedBy { s -> s.code }
                }
            }
            launch {
                cloudRepo.observePricingPlans().unwrapFirestoreErrors("pricing_plans").collectLatest {
                    _pricingPlans.value = it.sortedBy { p -> p.name }
                }
            }
            launch {
                cloudRepo.observeDrivers().unwrapFirestoreErrors("drivers").collectLatest {
                    _drivers.value = it.sortedByDescending { d -> d.lastVisitMillis }
                }
            }
            launch {
                cloudRepo.observeParkingEntries().unwrapFirestoreErrors("parking_entries").collectLatest { list ->
                    _entries.value = list.sortedByDescending { e -> e.entryTimestampMillis }
                    _dataUiState.value = UiState.Success(Unit)
                }
            }
            launch {
                cloudRepo.observeSettings().unwrapFirestoreErrors("app_settings").collectLatest { list ->
                    list.firstOrNull()?.let { _settings.value = it }
                }
            }
            if (role == UserRole.MAIN_ADMIN || role == UserRole.CO_ADMIN) {
                launch {
                    cloudRepo.observeStaffAccounts().unwrapFirestoreErrors("staff_accounts").collectLatest {
                        _staffAccounts.value = it.sortedBy { s -> s.fullName }
                    }
                }
                launch {
                    cloudRepo.observeAuditLogs().unwrapFirestoreErrors("audit_logs").collectLatest { list ->
                        _auditLogs.value = list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                    }
                }
            }
            if (role == UserRole.MAIN_ADMIN) {
                launch {
                    cloudRepo.observeCoAdmins().unwrapFirestoreErrors("co_admins").collectLatest {
                        _coAdmins.value = it.sortedBy { c -> c.name }
                    }
                }
            }
        }
    }

    private fun startLocalRoomStreams() {
        cloudCollectionJob?.cancel()
        _dataUiState.value = UiState.Success(Unit)
        cloudCollectionJob = viewModelScope.launch {
            launch { localRepo.observeZones().collectLatest { _zones.value = it } }
            launch { localRepo.observeSlots().collectLatest { _slots.value = it } }
            launch { localRepo.observePricingPlans().collectLatest { _pricingPlans.value = it } }
            launch { localRepo.observeDrivers().collectLatest { _drivers.value = it } }
            launch { localRepo.observeEntries().collectLatest { _entries.value = it } }
            launch { localRepo.observeStaff().collectLatest { _staffAccounts.value = it } }
            launch { localRepo.observeSettings().collectLatest { _settings.value = it } }
        }
    }

    // --- SYNC CLOUD STAFF DATA TO ADMIN'S LOCAL ROOM DATABASE ---
    fun syncAllToLocalDatabase() {
        viewModelScope.launch {
            _session.value = _session.value.copy(isBusy = true)
            try {
                localRepo.saveCloudSnapshotToLocalDb(
                    zones = _zones.value,
                    slots = _slots.value,
                    plans = _pricingPlans.value,
                    drivers = _drivers.value,
                    entries = _entries.value,
                    staff = _staffAccounts.value,
                    settings = _settings.value
                )
                _toastMessage.value = "Saved ${_entries.value.size} entries & ${_drivers.value.size} drivers to Local Room DB!"
            } catch (e: Exception) {
                _toastMessage.value = "Local DB save failed: ${e.message}"
            } finally {
                _session.value = _session.value.copy(isBusy = false)
            }
        }
    }

    // --- STAFF & ADMIN: NEW ENTRY & CHECKOUT ---
    fun submitNewEntry(
        driverName: String,
        driverMobile: String,
        address: String,
        aadhaarRaw: String,
        licenseNo: String,
        driverNotes: String,
        vehicleType: String,
        vehicleNumber: String,
        vehicleModel: String,
        vehicleColor: String,
        vehicleCategory: String,
        parkingType: String,
        selectedSlot: ParkingSlot?,
        entryTimestampMillis: Long,
        parkingNotes: String
    ) {
        val cleanName = driverName.trim()
        val cleanMob = driverMobile.trim()
        val cleanAadhaar = aadhaarRaw.filter { it.isDigit() }
        if (cleanName.isBlank()) {
            _toastMessage.value = "Driver name is required."
            return
        }
        if (cleanMob.length != 10) {
            _toastMessage.value = "Valid 10-digit mobile number is required."
            return
        }
        if (cleanAadhaar.isNotEmpty() && cleanAadhaar.length != 12) {
            _toastMessage.value = "Aadhaar must be 12 digits if provided."
            return
        }

        val s = _session.value
        val curSettings = _settings.value
        val existingDriver = _drivers.value.firstOrNull { it.mobile == cleanMob }
        val zoneName = selectedSlot?.let { sl -> _zones.value.firstOrNull { it.id == sl.zoneId }?.name } ?: "General"

        val driver = DriverProfile(
            fullName = cleanName,
            mobile = cleanMob,
            address = address.trim(),
            aadhaarMasked = CryptoUtils.maskAadhaar(cleanAadhaar),
            aadhaarEnc = CryptoUtils.encodeAadhaar(cleanAadhaar),
            licenseNo = licenseNo.trim(),
            notes = driverNotes.trim()
        )
        val entry = ParkingEntry(
            driverName = cleanName,
            driverMobile = cleanMob,
            vehicleNumber = vehicleNumber.trim().uppercase(),
            vehicleType = vehicleType,
            vehicleModel = vehicleModel.trim(),
            vehicleColor = vehicleColor.trim(),
            vehicleCategory = vehicleCategory,
            parkingType = parkingType,
            slotId = selectedSlot?.id ?: "",
            slotCode = selectedSlot?.code ?: "Open",
            zoneName = zoneName,
            entryTimestampMillis = entryTimestampMillis,
            status = "Parked",
            staffId = s.actorId.ifBlank { currentUserId },
            staffName = s.actorName.ifBlank { "Staff" },
            notes = parkingNotes.trim()
        )

        viewModelScope.launch {
            _session.value = _session.value.copy(isBusy = true)
            if (s.dataMode == DataMode.LOCAL_PRACTICE) {
                val created = localRepo.saveLocalEntry(entry, driver, existingDriver, curSettings)
                _lastCreatedEntry.value = created
                _toastMessage.value = "Parked locally: ${created.ticketNo}"
            } else {
                val res = cloudRepo.submitNewEntry(
                    entry = entry,
                    driver = driver,
                    existingDriver = existingDriver,
                    currentCounter = curSettings.ticketCounter,
                    ticketPrefix = curSettings.ticketPrefix
                )
                res.onSuccess { created ->
                    _lastCreatedEntry.value = created
                    _toastMessage.value = "Ticket ${created.ticketNo} synced to Admin!"
                }.onFailure { err ->
                    _toastMessage.value = "Entry failed: ${err.message}"
                }
            }
            _session.value = _session.value.copy(isBusy = false)
        }
    }

    fun completeCheckout(
        entry: ParkingEntry,
        exitMillis: Long,
        totalMinutes: Long,
        billableHours: Long,
        billAmount: Long,
        paidAmount: Long,
        paymentMethod: String,
        paymentRef: String,
        discountAmount: Long,
        discountReason: String,
        onReceiptReady: (ParkingEntry) -> Unit
    ) {
        val s = _session.value
        val curSettings = _settings.value
        val payStatus = when {
            paidAmount >= billAmount -> "Paid"
            paidAmount > 0L -> "Partially Paid"
            else -> "Unpaid"
        }
        val driver = _drivers.value.firstOrNull { it.id == entry.driverId }
        val slot = _slots.value.firstOrNull { it.id == entry.slotId }

        viewModelScope.launch {
            _session.value = _session.value.copy(isBusy = true)
            if (s.dataMode == DataMode.LOCAL_PRACTICE) {
                val updated = localRepo.completeLocalCheckout(
                    entry, exitMillis, totalMinutes, billableHours, billAmount, paidAmount,
                    paymentMethod, payStatus, paymentRef, discountAmount, discountReason,
                    curSettings, slot, driver
                )
                _toastMessage.value = "Checkout complete: ${updated.receiptNo}"
                onReceiptReady(updated)
            } else {
                val res = cloudRepo.completeCheckout(
                    entry = entry,
                    exitMillis = exitMillis,
                    totalMinutes = totalMinutes,
                    billableHours = billableHours,
                    billAmount = billAmount,
                    paidAmount = paidAmount,
                    paymentMethod = paymentMethod,
                    paymentStatus = payStatus,
                    paymentRef = paymentRef,
                    discountAmount = discountAmount,
                    discountReason = discountReason,
                    currentReceiptCounter = curSettings.receiptCounter,
                    receiptPrefix = curSettings.receiptPrefix,
                    driverCurrentSpent = driver?.totalSpent ?: 0L,
                    actorName = s.actorName.ifBlank { "Staff" },
                    actorRole = s.role.name
                )
                res.onSuccess { updated ->
                    _toastMessage.value = "Checkout & receipt ${updated.receiptNo} synced to Admin!"
                    onReceiptReady(updated)
                }.onFailure { err ->
                    _toastMessage.value = "Checkout failed: ${err.message}"
                }
            }
            _session.value = _session.value.copy(isBusy = false)
        }
    }

    // --- MAIN ADMIN ONLY: CO-ADMIN MANAGEMENT ---
    fun createCoAdmin(name: String, password: String) {
        if (_session.value.role != UserRole.MAIN_ADMIN || _session.value.dataMode != DataMode.CLOUD) {
            _toastMessage.value = "Only Main Admin ($MAIN_ADMIN_EMAIL) in Cloud mode can create Co-Admins."
            return
        }
        viewModelScope.launch {
            _session.value = _session.value.copy(isBusy = true)
            cloudRepo.createCoAdmin(name, password)
                .onSuccess { _toastMessage.value = "Co-Admin '$name' created!" }
                .onFailure { _toastMessage.value = "Error: ${it.message}" }
            _session.value = _session.value.copy(isBusy = false)
        }
    }

    fun removeCoAdmin(coAdmin: CoAdminAccount) {
        if (_session.value.role != UserRole.MAIN_ADMIN || _session.value.dataMode != DataMode.CLOUD) {
            _toastMessage.value = "Only Main Admin ($MAIN_ADMIN_EMAIL) can remove Co-Admins."
            return
        }
        viewModelScope.launch {
            _session.value = _session.value.copy(isBusy = true)
            cloudRepo.removeCoAdmin(coAdmin)
                .onSuccess { _toastMessage.value = "Co-Admin '${coAdmin.name}' removed & access revoked!" }
                .onFailure { _toastMessage.value = "Error: ${it.message}" }
            _session.value = _session.value.copy(isBusy = false)
        }
    }

    // --- ADMIN & CO-ADMIN CRUD ---
    fun saveZone(zone: ParkingZone) {
        val s = _session.value
        viewModelScope.launch {
            if (s.dataMode == DataMode.LOCAL_PRACTICE) {
                localRepo.saveLocalZone(zone)
                _toastMessage.value = "Zone saved locally"
            } else {
                cloudRepo.saveZone(zone, s.actorName, s.role.name)
                    .onSuccess { _toastMessage.value = "Zone saved" }
                    .onFailure { _toastMessage.value = "Failed: ${it.message}" }
            }
        }
    }

    fun deleteZone(zoneId: String) {
        val s = _session.value
        viewModelScope.launch {
            if (s.dataMode == DataMode.LOCAL_PRACTICE) {
                localRepo.deleteLocalZone(zoneId)
                _toastMessage.value = "Zone deleted"
            } else {
                cloudRepo.deleteZone(zoneId, s.actorName, s.role.name)
                    .onSuccess { _toastMessage.value = "Zone deleted" }
                    .onFailure { _toastMessage.value = "Failed: ${it.message}" }
            }
        }
    }

    fun saveSlot(slot: ParkingSlot) {
        val s = _session.value
        viewModelScope.launch {
            if (s.dataMode == DataMode.LOCAL_PRACTICE) {
                localRepo.saveLocalSlot(slot)
                _toastMessage.value = "Slot saved locally"
            } else {
                cloudRepo.saveSlot(slot, s.actorName, s.role.name)
                    .onSuccess { _toastMessage.value = "Slot saved" }
                    .onFailure { _toastMessage.value = "Failed: ${it.message}" }
            }
        }
    }

    fun deleteSlot(slotId: String) {
        val s = _session.value
        viewModelScope.launch {
            if (s.dataMode == DataMode.LOCAL_PRACTICE) {
                localRepo.deleteLocalSlot(slotId)
                _toastMessage.value = "Slot deleted"
            } else {
                cloudRepo.deleteSlot(slotId, s.actorName, s.role.name)
                    .onSuccess { _toastMessage.value = "Slot deleted" }
                    .onFailure { _toastMessage.value = "Failed: ${it.message}" }
            }
        }
    }

    fun savePricingPlan(plan: PricingPlan) {
        val s = _session.value
        viewModelScope.launch {
            if (s.dataMode == DataMode.LOCAL_PRACTICE) {
                localRepo.saveLocalPlan(plan)
                _toastMessage.value = "Pricing plan saved"
            } else {
                cloudRepo.savePricingPlan(plan, s.actorName, s.role.name)
                    .onSuccess { _toastMessage.value = "Pricing plan saved" }
                    .onFailure { _toastMessage.value = "Failed: ${it.message}" }
            }
        }
    }

    fun deletePricingPlan(planId: String) {
        val s = _session.value
        viewModelScope.launch {
            if (s.dataMode == DataMode.LOCAL_PRACTICE) {
                localRepo.deleteLocalPlan(planId)
                _toastMessage.value = "Pricing plan deleted"
            } else {
                cloudRepo.deletePricingPlan(planId, s.actorName, s.role.name)
                    .onSuccess { _toastMessage.value = "Pricing plan deleted" }
                    .onFailure { _toastMessage.value = "Failed: ${it.message}" }
            }
        }
    }

    fun createStaffAccount(fullName: String, employeeId: String, mobile: String, email: String, password: String) {
        val s = _session.value
        if (s.dataMode == DataMode.LOCAL_PRACTICE) {
            _toastMessage.value = "Staff credential accounts require Cloud mode."
            return
        }
        viewModelScope.launch {
            cloudRepo.createStaffAccount(fullName, employeeId, mobile, email, password, s.actorName, s.role.name)
                .onSuccess { _toastMessage.value = "Staff $fullName ($employeeId) created!" }
                .onFailure { _toastMessage.value = "Failed: ${it.message}" }
        }
    }

    fun toggleStaffStatus(staff: StaffAccount) {
        val s = _session.value
        viewModelScope.launch {
            cloudRepo.toggleStaffStatus(staff, s.actorName, s.role.name)
                .onSuccess { _toastMessage.value = "Staff status updated" }
                .onFailure { _toastMessage.value = "Failed: ${it.message}" }
        }
    }

    fun deleteStaffAccount(staff: StaffAccount) {
        val s = _session.value
        viewModelScope.launch {
            cloudRepo.deleteStaffAccount(staff, s.actorName, s.role.name)
                .onSuccess { _toastMessage.value = "Staff account deleted" }
                .onFailure { _toastMessage.value = "Failed: ${it.message}" }
        }
    }

    fun updateParkingEntry(entry: ParkingEntry, driverName: String, mobile: String, vehicleNumber: String, notes: String, status: String) {
        val s = _session.value
        viewModelScope.launch {
            if (s.dataMode == DataMode.LOCAL_PRACTICE) {
                localRepo.updateLocalEntry(
                    entry.copy(
                        driverName = driverName.trim(),
                        driverMobile = mobile.trim(),
                        vehicleNumber = vehicleNumber.trim().uppercase(),
                        notes = notes.trim(),
                        status = status
                    )
                )
                _toastMessage.value = "Entry updated"
            } else {
                cloudRepo.updateParkingEntryAdmin(entry.id, driverName, mobile, vehicleNumber, notes, status, s.actorName, s.role.name)
                    .onSuccess { _toastMessage.value = "Record updated" }
                    .onFailure { _toastMessage.value = "Update failed: ${it.message}" }
            }
        }
    }

    fun deleteParkingEntry(entry: ParkingEntry) {
        val s = _session.value
        viewModelScope.launch {
            if (s.dataMode == DataMode.LOCAL_PRACTICE) {
                localRepo.deleteLocalEntry(entry.id)
                _toastMessage.value = "Record deleted"
            } else {
                cloudRepo.deleteParkingEntryAdmin(entry, s.actorName, s.role.name)
                    .onSuccess { _toastMessage.value = "Record deleted" }
                    .onFailure { _toastMessage.value = "Delete failed: ${it.message}" }
            }
        }
    }

    fun deleteDriver(driver: DriverProfile) {
        val s = _session.value
        viewModelScope.launch {
            if (s.dataMode == DataMode.LOCAL_PRACTICE) {
                localRepo.deleteLocalDriver(driver.id)
                _toastMessage.value = "Driver deleted"
            } else {
                cloudRepo.deleteDriverAdmin(driver, s.actorName, s.role.name)
                    .onSuccess { _toastMessage.value = "Driver deleted" }
                    .onFailure { _toastMessage.value = "Delete failed: ${it.message}" }
            }
        }
    }

    fun saveSettings(settings: BusinessSettings) {
        val s = _session.value
        viewModelScope.launch {
            if (s.dataMode == DataMode.LOCAL_PRACTICE) {
                localRepo.saveLocalSettings(settings)
                _toastMessage.value = "Settings saved locally"
            } else {
                cloudRepo.saveSettings(settings, s.actorName, s.role.name)
                    .onSuccess { _toastMessage.value = "Settings saved" }
                    .onFailure { _toastMessage.value = "Failed: ${it.message}" }
            }
        }
    }

    fun logAadhaarReveal(driver: DriverProfile) {
        val s = _session.value
        if (s.dataMode == DataMode.CLOUD) {
            viewModelScope.launch {
                cloudRepo.logAudit(s.actorName, s.role.name, "REVEAL_AADHAAR", "Viewed Aadhaar for ${driver.fullName} (${driver.mobile})")
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopWorkspaceStreams()
    }
}
