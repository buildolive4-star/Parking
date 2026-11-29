package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AuditLogEntry
import com.example.data.model.BusinessSettings
import com.example.data.model.CoAdminAccount
import com.example.data.model.DataMode
import com.example.data.model.DriverProfile
import com.example.data.model.LocalBackupSummary
import com.example.data.model.ParkingEntry
import com.example.data.model.ParkingSlot
import com.example.data.model.ParkingZone
import com.example.data.model.PricingPlan
import com.example.data.model.StaffAccount
import com.example.data.model.UserRole
import com.example.ui.theme.Amber
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.Crimson
import com.example.ui.theme.Emerald
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.RoyalBlueDark
import com.example.ui.theme.RoyalBlueSoft
import com.example.ui.viewmodel.ParkProViewModel
import com.example.ui.viewmodel.SessionState
import com.example.util.BillingEngine
import com.example.util.ExportHelper
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class AdminSection(val title: String, val icon: ImageVector) {
    DASHBOARD("Dashboard", Icons.Default.Dashboard),
    ZONES_SLOTS("Zones & Slots", Icons.Default.GridView),
    RECORDS("Records", Icons.Default.ReceiptLong),
    DRIVERS("Drivers", Icons.Default.People),
    PRICING("Pricing", Icons.Default.AttachMoney),
    STAFF("Staff", Icons.Default.Badge),
    CO_ADMINS("Co-Admins", Icons.Default.SupervisorAccount),
    BACKUP_DRIVE("Backup & Drive", Icons.Default.CloudUpload),
    SETTINGS_AUDITS("Settings & Logs", Icons.Default.Settings)
}

@Composable
fun AdminPanelScreen(
    viewModel: ParkProViewModel,
    session: SessionState,
    settings: BusinessSettings,
    zones: List<ParkingZone>,
    slots: List<ParkingSlot>,
    plans: List<PricingPlan>,
    drivers: List<DriverProfile>,
    entries: List<ParkingEntry>,
    staffAccounts: List<StaffAccount>,
    coAdmins: List<CoAdminAccount>,
    auditLogs: List<AuditLogEntry>,
    localBackupSummary: LocalBackupSummary,
    onShowMessage: (String) -> Unit
) {
    val canManageCoAdmins = session.role == UserRole.MAIN_ADMIN && session.dataMode == DataMode.CLOUD
    val visibleSections = remember(canManageCoAdmins) {
        AdminSection.entries.filter { it != AdminSection.CO_ADMINS || canManageCoAdmins }
    }

    var currentSection by remember { mutableStateOf(AdminSection.DASHBOARD) }
    var ticketDialogEntry by remember { mutableStateOf<ParkingEntry?>(null) }
    var receiptDialogEntry by remember { mutableStateOf<ParkingEntry?>(null) }

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    BackHandler(enabled = currentSection != AdminSection.DASHBOARD) {
        currentSection = AdminSection.DASHBOARD
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(modifier = Modifier.widthIn(max = 300.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = settings.businessName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = when {
                            session.dataMode == DataMode.LOCAL_PRACTICE -> "LOCAL ROOM DB ADMIN"
                            session.role == UserRole.MAIN_ADMIN -> "MAIN ADMIN"
                            else -> "ADMIN (${session.actorName})"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = RoyalBlue,
                        fontWeight = FontWeight.Bold
                    )
                }
                HorizontalDivider()
                Spacer(modifier = Modifier.height(8.dp))
                visibleSections.forEach { sec ->
                    NavigationDrawerItem(
                        label = { Text(sec.title) },
                        selected = currentSection == sec,
                        onClick = {
                            currentSection = sec
                            scope.launch { drawerState.close() }
                        },
                        icon = { Icon(sec.icon, contentDescription = null) },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                    )
                }
            }
        }
    ) {
        Scaffold(
            contentWindowInsets = WindowInsets.navigationBars,
            topBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    shadowElevation = 2.dp
                ) {
                    Column(modifier = Modifier.statusBarsPadding()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.testTag("admin_drawer_button")
                                ) {
                                    Icon(Icons.Default.Menu, contentDescription = "Open Menu")
                                }
                                Column {
                                    Text(
                                        text = currentSection.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        val pillText = when {
                                            session.dataMode == DataMode.LOCAL_PRACTICE -> "LOCAL ADMIN"
                                            session.role == UserRole.MAIN_ADMIN -> "MAIN ADMIN"
                                            else -> "ADMIN"
                                        }
                                        StatusPill(
                                            text = pillText,
                                            containerColor = RoyalBlueSoft,
                                            contentColor = RoyalBlue
                                        )
                                    }
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedButton(
                                    onClick = { viewModel.toggleAdminToStaffPreview(true) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.height(40.dp).testTag("switch_to_staff_button")
                                ) {
                                    Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Staff Ops", style = MaterialTheme.typography.labelMedium)
                                }
                                IconButton(onClick = { viewModel.toggleTheme() }) {
                                    Icon(
                                        if (session.isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                                        contentDescription = "Toggle Theme"
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.exitRolePanel() },
                                    modifier = Modifier.testTag("admin_exit_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Exit Admin", tint = Crimson)
                                }
                            }
                        }
                        // Quick horizontal tab strip for rapid switching on phone or tablet
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            visibleSections.forEach { sec ->
                                FilterChip(
                                    selected = currentSection == sec,
                                    onClick = { currentSection = sec },
                                    label = { Text(sec.title) },
                                    leadingIcon = {
                                        Icon(sec.icon, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    modifier = Modifier.testTag("admin_tab_${sec.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 1000.dp)
                ) {
                    when (currentSection) {
                        AdminSection.DASHBOARD -> AdminDashboardTab(
                            settings = settings,
                            entries = entries,
                            slots = slots,
                            drivers = drivers,
                            staffAccounts = staffAccounts,
                            onOpenTicket = { ticketDialogEntry = it },
                            onOpenReceipt = { receiptDialogEntry = it }
                        )
                        AdminSection.ZONES_SLOTS -> AdminZonesSlotsTab(
                            zones = zones,
                            slots = slots,
                            entries = entries,
                            onSaveZone = { viewModel.saveZone(it) },
                            onDeleteZone = { viewModel.deleteZone(it) },
                            onSaveSlot = { viewModel.saveSlot(it) },
                            onDeleteSlot = { viewModel.deleteSlot(it) },
                            onOpenTicket = { ticketDialogEntry = it }
                        )
                        AdminSection.RECORDS -> AdminRecordsTab(
                            settings = settings,
                            entries = entries,
                            onUpdateEntry = { e, dName, mob, plate, notes, st ->
                                viewModel.updateParkingEntry(e, dName, mob, plate, notes, st)
                            },
                            onDeleteEntry = { viewModel.deleteParkingEntry(it) },
                            onOpenTicket = { ticketDialogEntry = it },
                            onOpenReceipt = { receiptDialogEntry = it }
                        )
                        AdminSection.DRIVERS -> AdminDriversTab(
                            settings = settings,
                            drivers = drivers,
                            onRevealAadhaar = { viewModel.logAadhaarReveal(it) },
                            onDeleteDriver = { viewModel.deleteDriver(it) }
                        )
                        AdminSection.PRICING -> AdminPricingTab(
                            settings = settings,
                            plans = plans,
                            onSavePlan = { viewModel.savePricingPlan(it) },
                            onDeletePlan = { viewModel.deletePricingPlan(it) }
                        )
                        AdminSection.STAFF -> AdminStaffTab(
                            settings = settings,
                            staffAccounts = staffAccounts,
                            entries = entries,
                            onCreateStaff = { name, empId, mob, email, pass ->
                                viewModel.createStaffAccount(name, empId, mob, email, pass)
                            },
                            onToggleStaff = { viewModel.toggleStaffStatus(it) },
                            onDeleteStaff = { viewModel.deleteStaffAccount(it) }
                        )
                        AdminSection.CO_ADMINS -> {
                            if (canManageCoAdmins) {
                                AdminCoAdminsTab(viewModel = viewModel, coAdmins = coAdmins)
                            }
                        }
                        AdminSection.BACKUP_DRIVE -> AdminBackupDriveTab(
                            viewModel = viewModel,
                            session = session,
                            settings = settings,
                            zones = zones,
                            slots = slots,
                            plans = plans,
                            drivers = drivers,
                            entries = entries,
                            staffAccounts = staffAccounts,
                            localBackupSummary = localBackupSummary,
                            onShowMessage = onShowMessage
                        )
                        AdminSection.SETTINGS_AUDITS -> {
                            val filteredLogs = if (session.role == UserRole.MAIN_ADMIN) {
                                auditLogs
                            } else {
                                auditLogs
                                    .filter { it.action != "CREATE_CO_ADMIN" && it.action != "REMOVE_CO_ADMIN" }
                                    .map { log ->
                                        log.copy(
                                            actorName = if (log.actorName.equals("Main Admin", ignoreCase = true)) "Admin" else log.actorName,
                                            actorRole = if (log.actorRole == "MAIN_ADMIN" || log.actorRole == "CO_ADMIN") "ADMIN" else log.actorRole,
                                            details = log.details
                                                .replace("Main Admin", "Admin", ignoreCase = true)
                                                .replace("Co-Admin", "Admin", ignoreCase = true)
                                        )
                                    }
                            }
                            AdminSettingsAuditsTab(
                                settings = settings,
                                auditLogs = filteredLogs,
                                onSaveSettings = { viewModel.saveSettings(it) }
                            )
                        }
                    }
                }
            }
        }
    }

    ticketDialogEntry?.let { entry ->
        TicketDialog(entry = entry, settings = settings, onDismiss = { ticketDialogEntry = null })
    }
    receiptDialogEntry?.let { entry ->
        ReceiptDialog(entry = entry, settings = settings, onDismiss = { receiptDialogEntry = null })
    }
}

@Composable
private fun AdminDashboardTab(
    settings: BusinessSettings,
    entries: List<ParkingEntry>,
    slots: List<ParkingSlot>,
    drivers: List<DriverProfile>,
    staffAccounts: List<StaffAccount>,
    onOpenTicket: (ParkingEntry) -> Unit,
    onOpenReceipt: (ParkingEntry) -> Unit
) {
    val cur = settings.currencySymbol
    val fmt = remember { SimpleDateFormat("yyyyMMdd", Locale.US) }
    val todayKey = remember { fmt.format(Date()) }

    val activeCount = remember(entries) { entries.count { it.status == "Parked" } }
    val checkedOut = remember(entries) { entries.filter { it.status == "CheckedOut" } }
    val totalRevenue = remember(checkedOut) { checkedOut.sumOf { it.paidAmount } }
    val todayCollection = remember(checkedOut) {
        checkedOut.filter { it.exitTimestampMillis != null && fmt.format(Date(it.exitTimestampMillis)) == todayKey }
            .sumOf { it.paidAmount }
    }
    val todayEntries = remember(entries) { entries.count { fmt.format(Date(it.entryTimestampMillis)) == todayKey } }
    val availableSlots = remember(slots) { slots.count { it.status == "Available" } }
    val activeStaff = remember(staffAccounts) { staffAccounts.count { it.active } }

    // 7-day revenue points
    val sevenDayBars = remember(checkedOut) {
        val dayFmt = SimpleDateFormat("EEE", Locale.US)
        val cal = Calendar.getInstance()
        (6 downTo 0).map { offset ->
            val c = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -offset) }
            val key = fmt.format(c.time)
            val label = dayFmt.format(c.time)
            val sum = checkedOut.filter {
                it.exitTimestampMillis != null && fmt.format(Date(it.exitTimestampMillis)) == key
            }.sumOf { it.paidAmount }
            label to sum
        }
    }

    val vehicleBreakdown = remember(entries) {
        entries.groupingBy { it.vehicleType }.eachCount().entries.sortedByDescending { it.value }.take(5)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatKpiCard("Currently Parked", activeCount.toString(), RoyalBlue, Modifier.weight(1f))
                StatKpiCard("Today Collection", "$cur$todayCollection", EmeraldDark, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatKpiCard("Total Revenue", "$cur$totalRevenue", Emerald, Modifier.weight(1f))
                StatKpiCard("Available Slots", "$availableSlots/${slots.size}", Amber, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatKpiCard("Today Entries", todayEntries.toString(), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                StatKpiCard("Total Vehicles", entries.size.toString(), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatKpiCard("Drivers", drivers.size.toString(), RoyalBlueDark, Modifier.weight(1f))
                StatKpiCard("Active Staff", activeStaff.toString(), EmeraldDark, Modifier.weight(1f))
            }
        }

        // 7-Day Revenue Chart
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("7-Day Revenue Trend", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(12.dp))
                    val maxVal = (sevenDayBars.maxOfOrNull { it.second } ?: 0L).coerceAtLeast(1L)
                    Canvas(modifier = Modifier.fillMaxWidth().height(120.dp)) {
                        val barCount = sevenDayBars.size
                        val slotW = size.width / barCount
                        val barW = slotW * 0.54f
                        sevenDayBars.forEachIndexed { index, (_, amount) ->
                            val ratio = amount.toFloat() / maxVal.toFloat()
                            val h = (size.height * 0.85f * ratio).coerceAtLeast(if (amount > 0) 10f else 4f)
                            val x = index * slotW + (slotW - barW) / 2f
                            drawRoundRect(
                                color = if (amount > 0) RoyalBlue else Color(0xFFCBD5E1),
                                topLeft = Offset(x, size.height - h),
                                size = Size(barW, h),
                                cornerRadius = CornerRadius(8f, 8f)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                        sevenDayBars.forEach { (label, _) ->
                            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        if (vehicleBreakdown.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Vehicle Type Distribution", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        val total = entries.size.coerceAtLeast(1)
                        vehicleBreakdown.forEach { (type, count) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(type, style = MaterialTheme.typography.bodySmall)
                                Text("$count", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            }
                            LinearProgressIndicator(
                                progress = { count.toFloat() / total.toFloat() },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp))
                            )
                        }
                    }
                }
            }
        }

        item {
            Text("Recent Staff Submissions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        items(entries.take(6), key = { it.id }) { entry ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${entry.ticketNo} • ${entry.vehicleNumber.ifBlank { entry.vehicleType }}", fontWeight = FontWeight.Bold)
                        Text("${entry.driverName} • Staff: ${entry.staffName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    OutlinedButton(onClick = {
                        if (entry.status == "CheckedOut") onOpenReceipt(entry) else onOpenTicket(entry)
                    }) {
                        Text(if (entry.status == "CheckedOut") "Receipt" else "Ticket")
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminBackupDriveTab(
    viewModel: ParkProViewModel,
    session: SessionState,
    settings: BusinessSettings,
    zones: List<ParkingZone>,
    slots: List<ParkingSlot>,
    plans: List<PricingPlan>,
    drivers: List<DriverProfile>,
    entries: List<ParkingEntry>,
    staffAccounts: List<StaffAccount>,
    localBackupSummary: LocalBackupSummary,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val dateStamp = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    val cur = settings.currencySymbol

    val jsonDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val payload = ExportHelper.buildJsonBackup(settings, zones, slots, plans, drivers, entries, staffAccounts)
            ExportHelper.writeTextToUri(context, uri, payload)
                .onSuccess { onShowMessage("Full JSON backup saved (select Google Drive in picker)!") }
                .onFailure { onShowMessage("Failed to write JSON: ${it.message}") }
        }
    }

    val csvDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            val csv = ExportHelper.buildCsvRecords(entries)
            ExportHelper.writeTextToUri(context, uri, csv)
                .onSuccess { onShowMessage("CSV records saved (Google Drive / Files)!") }
                .onFailure { onShowMessage("Failed to write CSV: ${it.message}") }
        }
    }

    val checkedOut = remember(entries) { entries.filter { it.status == "CheckedOut" } }
    val byMethod = remember(checkedOut) {
        checkedOut.groupBy { it.paymentMethod.ifBlank { "Other" } }
            .mapValues { (_, list) -> list.sumOf { it.paidAmount } }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Save Staff Data to Admin Local Room Database
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.5.dp, RoyalBlue)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Storage, contentDescription = null, tint = RoyalBlue)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Admin Local Room Database", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "Save a complete offline copy of all Staff entries, drivers, slots, pricing, and settings into this Admin device's encrypted Room SQLite database.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        color = RoyalBlueSoft,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                "Stored Locally: ${localBackupSummary.entriesCount} Entries • ${localBackupSummary.driversCount} Drivers • ${localBackupSummary.slotsCount} Slots",
                                style = MaterialTheme.typography.labelMedium,
                                color = RoyalBlueDark,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Last Saved: ${if (localBackupSummary.lastSyncedAtMillis > 0) BillingEngine.formatDateTime(localBackupSummary.lastSyncedAtMillis) else "Not synced yet"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = RoyalBlueDark
                            )
                        }
                    }
                    Button(
                        onClick = { viewModel.syncAllToLocalDatabase() },
                        enabled = !session.isBusy,
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_local_db_button")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Save All Staff Data to Local DB", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 2. Save to Google Drive (SAF Picker + Direct Drive Share)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.5.dp, Emerald)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null, tint = EmeraldDark)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Save to Google Drive", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "Save all parking entries, drivers, staff & billing reports directly to Google Drive (via Android Save Picker or Google Drive Share).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { jsonDocumentLauncher.launch("parkpro-backup-$dateStamp.json") },
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_drive_json_button")
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Save Full JSON Backup to Google Drive", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { csvDocumentLauncher.launch("parkpro-records-$dateStamp.csv") },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_drive_csv_button")
                    ) {
                        Text("Save Records Spreadsheet (CSV) to Drive")
                    }
                    OutlinedButton(
                        onClick = {
                            val payload = ExportHelper.buildJsonBackup(settings, zones, slots, plans, drivers, entries, staffAccounts)
                            ExportHelper.shareFileToDriveOrApps(
                                context = context,
                                fileName = "parkpro-backup-$dateStamp.json",
                                mimeType = "application/json",
                                content = payload,
                                chooserTitle = "Upload ParkPro Backup to Google Drive"
                            ).onFailure { onShowMessage("Share failed: ${it.message}") }
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("share_drive_app_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Send Directly to Google Drive App")
                    }
                }
            }
        }

        // 3. Payment Method Financial Report
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Collection Breakdown by Payment Method", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (byMethod.isEmpty()) {
                        Text("No completed payments yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        byMethod.forEach { (method, total) ->
                            PaperRow(method, "$cur$total", true)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminSettingsAuditsTab(
    settings: BusinessSettings,
    auditLogs: List<AuditLogEntry>,
    onSaveSettings: (BusinessSettings) -> Unit
) {
    var businessName by remember(settings) { mutableStateOf(settings.businessName) }
    var address by remember(settings) { mutableStateOf(settings.address) }
    var contact by remember(settings) { mutableStateOf(settings.contact) }
    var email by remember(settings) { mutableStateOf(settings.email) }
    var currency by remember(settings) { mutableStateOf(settings.currencySymbol) }
    var taxPercent by remember(settings) { mutableStateOf(settings.taxPercent.toString()) }
    var ticketPrefix by remember(settings) { mutableStateOf(settings.ticketPrefix) }
    var receiptPrefix by remember(settings) { mutableStateOf(settings.receiptPrefix) }
    var rulesText by remember(settings) { mutableStateOf(settings.rulesText) }
    var allowStaffEdit by remember(settings) { mutableStateOf(settings.allowStaffTimeEdit) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Facility & Billing Settings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = businessName, onValueChange = { businessName = it }, label = { Text("Business Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Facility Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = contact, onValueChange = { contact = it }, label = { Text("Contact Phone") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = currency, onValueChange = { currency = it }, label = { Text("Currency") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = taxPercent, onValueChange = { taxPercent = it.filter(Char::isDigit) }, label = { Text("Tax %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = ticketPrefix, onValueChange = { ticketPrefix = it }, label = { Text("Ticket Prefix") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = receiptPrefix, onValueChange = { receiptPrefix = it }, label = { Text("Receipt Prefix") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = rulesText, onValueChange = { rulesText = it }, label = { Text("Ticket Footer Rules") }, modifier = Modifier.fillMaxWidth())
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Allow Staff Time Override", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = allowStaffEdit, onCheckedChange = { allowStaffEdit = it })
                    }
                    Button(
                        onClick = {
                            onSaveSettings(
                                settings.copy(
                                    businessName = businessName.trim().ifBlank { settings.businessName },
                                    address = address.trim(),
                                    contact = contact.trim(),
                                    email = email.trim(),
                                    currencySymbol = currency.trim().ifBlank { "₹" },
                                    taxPercent = (taxPercent.toLongOrNull() ?: 0L).coerceIn(0L, 50L),
                                    ticketPrefix = ticketPrefix.trim().ifBlank { "PKG-2026-" },
                                    receiptPrefix = receiptPrefix.trim().ifBlank { "RCP-2026-" },
                                    rulesText = rulesText.trim(),
                                    allowStaffTimeEdit = allowStaffEdit
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Save Settings", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            Text("Security & Activity Audit Logs (${auditLogs.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        items(auditLogs.take(40), key = { it.id }) { log ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${log.actorName} (${log.actorRole})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = RoyalBlue)
                        Text(log.action, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(log.details, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
