package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalParking
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.BusinessSettings
import com.example.data.model.DataMode
import com.example.data.model.DriverProfile
import com.example.data.model.ParkingEntry
import com.example.data.model.ParkingSlot
import com.example.data.model.PricingPlan
import com.example.data.model.UserRole
import com.example.ui.theme.Amber
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.Crimson
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.Emerald
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.RoyalBlueDark
import com.example.ui.theme.RoyalBlueSoft
import com.example.ui.viewmodel.ParkProViewModel
import com.example.ui.viewmodel.SessionState
import com.example.util.BillingEngine
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val VEHICLE_TYPES = listOf(
    "Two Wheeler",
    "Three Wheeler",
    "Four Wheeler",
    "SUV",
    "10-12 Wheeler",
    "Commercial Vehicle",
    "EV",
    "Bus",
    "Truck",
    "Other"
)

private val PARKING_TYPES = listOf("Hourly Parking", "Daily Parking", "Monthly Parking")
private val PAYMENT_METHODS = listOf("Cash", "UPI", "Card", "Online Payment", "Other")

@Composable
fun StaffPanelScreen(
    viewModel: ParkProViewModel,
    session: SessionState,
    settings: BusinessSettings,
    slots: List<ParkingSlot>,
    plans: List<PricingPlan>,
    drivers: List<DriverProfile>,
    entries: List<ParkingEntry>,
    lastCreatedEntry: ParkingEntry?
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var checkoutTarget by remember { mutableStateOf<ParkingEntry?>(null) }
    var ticketDialogEntry by remember { mutableStateOf<ParkingEntry?>(null) }
    var receiptDialogEntry by remember { mutableStateOf<ParkingEntry?>(null) }

    LaunchedEffect(lastCreatedEntry) {
        if (lastCreatedEntry != null) {
            ticketDialogEntry = lastCreatedEntry
            viewModel.clearLastCreatedEntry()
            selectedTab = 0
        }
    }

    BackHandler(enabled = selectedTab != 0 || session.isAdminSwitchingToStaff) {
        if (selectedTab != 0) {
            selectedTab = 0
        } else if (session.isAdminSwitchingToStaff) {
            viewModel.toggleAdminToStaffPreview(false)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.navigationBars,
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                shadowElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (session.isAdminSwitchingToStaff) {
                            IconButton(
                                onClick = { viewModel.toggleAdminToStaffPreview(false) },
                                modifier = Modifier.testTag("back_to_admin_button")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back to Admin Panel"
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Brush.linearGradient(listOf(RoyalBlue, NavyDeep))),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.LocalParking,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                        }
                        Column {
                            Text(
                                text = settings.businessName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Staff: ${session.actorName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                StatusPill(
                                    text = if (session.dataMode == DataMode.CLOUD) "LIVE SYNC" else "LOCAL DB",
                                    containerColor = if (session.dataMode == DataMode.CLOUD) EmeraldSoft else AmberSoft,
                                    contentColor = if (session.dataMode == DataMode.CLOUD) EmeraldDark else Amber
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = { viewModel.exitRolePanel() },
                        modifier = Modifier.testTag("staff_exit_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ExitToApp,
                            contentDescription = "Exit Staff Panel",
                            tint = Crimson
                        )
                    }
                }
            }
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Dashboard, contentDescription = "Dashboard") },
                    label = { Text("Home") },
                    modifier = Modifier.testTag("staff_tab_home")
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.AddCircle, contentDescription = "New Entry") },
                    label = { Text("New Entry") },
                    modifier = Modifier.testTag("staff_tab_entry")
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.PointOfSale, contentDescription = "Checkout") },
                    label = { Text("Checkout") },
                    modifier = Modifier.testTag("staff_tab_checkout")
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Default.History, contentDescription = "History") },
                    label = { Text("History") },
                    modifier = Modifier.testTag("staff_tab_history")
                )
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
                    .widthIn(max = 840.dp)
            ) {
                when (selectedTab) {
                    0 -> StaffDashboardTab(
                        settings = settings,
                        entries = entries,
                        slots = slots,
                        onNewEntryClick = { selectedTab = 1 },
                        onOpenTicket = { ticketDialogEntry = it },
                        onCheckoutVehicle = {
                            checkoutTarget = it
                            selectedTab = 2
                        }
                    )
                    1 -> StaffNewEntryTab(
                        session = session,
                        settings = settings,
                        slots = slots,
                        drivers = drivers,
                        onSubmitEntry = { dName, dMob, addr, aadhaar, lic, dNotes, vType, vNum, vModel, vColor, vCat, pType, slot, pNotes ->
                            viewModel.submitNewEntry(
                                driverName = dName,
                                driverMobile = dMob,
                                address = addr,
                                aadhaarRaw = aadhaar,
                                licenseNo = lic,
                                driverNotes = dNotes,
                                vehicleType = vType,
                                vehicleNumber = vNum,
                                vehicleModel = vModel,
                                vehicleColor = vColor,
                                vehicleCategory = vCat,
                                parkingType = pType,
                                selectedSlot = slot,
                                entryTimestampMillis = System.currentTimeMillis(),
                                parkingNotes = pNotes
                            )
                        }
                    )
                    2 -> StaffCheckoutTab(
                        session = session,
                        settings = settings,
                        plans = plans,
                        entries = entries,
                        selectedEntry = checkoutTarget,
                        onSelectEntry = { checkoutTarget = it },
                        onCompleteCheckout = { entry, exitMs, mins, hrs, bill, paid, method, ref, disc, reason ->
                            viewModel.completeCheckout(
                                entry = entry,
                                exitMillis = exitMs,
                                totalMinutes = mins,
                                billableHours = hrs,
                                billAmount = bill,
                                paidAmount = paid,
                                paymentMethod = method,
                                paymentRef = ref,
                                discountAmount = disc,
                                discountReason = reason,
                                onReceiptReady = { completed ->
                                    checkoutTarget = null
                                    receiptDialogEntry = completed
                                }
                            )
                        }
                    )
                    3 -> StaffHistoryTab(
                        settings = settings,
                        entries = entries,
                        onOpenTicket = { ticketDialogEntry = it },
                        onOpenReceipt = { receiptDialogEntry = it }
                    )
                }
            }
        }
    }

    ticketDialogEntry?.let { entry ->
        TicketDialog(
            entry = entry,
            settings = settings,
            onDismiss = { ticketDialogEntry = null }
        )
    }

    receiptDialogEntry?.let { entry ->
        ReceiptDialog(
            entry = entry,
            settings = settings,
            onDismiss = { receiptDialogEntry = null }
        )
    }
}

@Composable
private fun StaffDashboardTab(
    settings: BusinessSettings,
    entries: List<ParkingEntry>,
    slots: List<ParkingSlot>,
    onNewEntryClick: () -> Unit,
    onOpenTicket: (ParkingEntry) -> Unit,
    onCheckoutVehicle: (ParkingEntry) -> Unit
) {
    val todayKey = remember { SimpleDateFormat("yyyyMMdd", Locale.US).format(Date()) }
    val fmt = remember { SimpleDateFormat("yyyyMMdd", Locale.US) }

    val activeEntries = remember(entries) { entries.filter { it.status == "Parked" } }
    val todayEntriesCount = remember(entries) {
        entries.count { fmt.format(Date(it.entryTimestampMillis)) == todayKey }
    }
    val todayExitsCount = remember(entries) {
        entries.count { it.status == "CheckedOut" && it.exitTimestampMillis != null && fmt.format(Date(it.exitTimestampMillis)) == todayKey }
    }
    val todayCollection = remember(entries) {
        entries.filter { it.status == "CheckedOut" && it.exitTimestampMillis != null && fmt.format(Date(it.exitTimestampMillis)) == todayKey }
            .sumOf { it.paidAmount }
    }
    val freeSlots = remember(slots) { slots.count { it.status == "Available" } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = RoyalBlueDark),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Gate Operations",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$freeSlots slots available • Entries sync to Admin automatically",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = onNewEntryClick,
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("hero_new_entry_button")
                    ) {
                        Icon(Icons.Default.AddCircle, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("New Vehicle Entry", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatKpiCard(
                    label = "Currently Parked",
                    value = activeEntries.size.toString(),
                    accentColor = RoyalBlue,
                    modifier = Modifier.weight(1f)
                )
                StatKpiCard(
                    label = "Today Collection",
                    value = "${settings.currencySymbol}$todayCollection",
                    accentColor = EmeraldDark,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatKpiCard(
                    label = "Today Entries",
                    value = todayEntriesCount.toString(),
                    accentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                StatKpiCard(
                    label = "Today Exits",
                    value = todayExitsCount.toString(),
                    accentColor = Amber,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Text(
                text = "Currently Parked Vehicles (${activeEntries.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        if (activeEntries.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Text(
                        text = "No vehicles currently parked. Tap 'New Vehicle Entry' to issue a digital QR ticket.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            items(activeEntries, key = { it.id }) { entry ->
                val elapsedMins = ((System.currentTimeMillis() - entry.entryTimestampMillis) / 60000L).coerceAtLeast(0L)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.vehicleNumber.ifBlank { "Unregistered (${entry.vehicleType})" },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${entry.driverName} • ${entry.driverMobile}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                text = entry.slotCode,
                                containerColor = RoyalBlueSoft,
                                contentColor = RoyalBlue
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${entry.ticketNo} • ${BillingEngine.formatTime(entry.entryTimestampMillis)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = BillingEngine.formatDuration(elapsedMins),
                                style = MaterialTheme.typography.labelSmall,
                                color = Amber,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onOpenTicket(entry) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Default.ConfirmationNumber, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Ticket")
                            }
                            Button(
                                onClick = { onCheckoutVehicle(entry) },
                                colors = ButtonDefaults.buttonColors(containerColor = Emerald),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Default.PointOfSale, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Checkout")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StaffNewEntryTab(
    session: SessionState,
    settings: BusinessSettings,
    slots: List<ParkingSlot>,
    drivers: List<DriverProfile>,
    onSubmitEntry: (
        String, String, String, String, String, String,
        String, String, String, String, String, String,
        ParkingSlot?, String
    ) -> Unit
) {
    var driverSearch by remember { mutableStateOf("") }
    var driverName by remember { mutableStateOf("") }
    var driverMobile by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var aadhaar by remember { mutableStateOf("") }
    var licenseNo by remember { mutableStateOf("") }
    var driverNotes by remember { mutableStateOf("") }

    var vehicleType by remember { mutableStateOf("Four Wheeler") }
    var vehicleNumber by remember { mutableStateOf("") }
    var vehicleModel by remember { mutableStateOf("") }
    var vehicleColor by remember { mutableStateOf("") }
    var vehicleCategory by remember { mutableStateOf("Private") }
    var parkingType by remember { mutableStateOf("Hourly Parking") }
    var selectedSlot by remember { mutableStateOf<ParkingSlot?>(null) }
    var parkingNotes by remember { mutableStateOf("") }
    var selectedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var showReviewModal by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        selectedPhotoUri = uri
    }

    val matchingDrivers = remember(driverSearch, drivers) {
        if (driverSearch.isBlank()) emptyList()
        else drivers.filter {
            it.fullName.contains(driverSearch, ignoreCase = true) ||
                it.mobile.contains(driverSearch, ignoreCase = true)
        }.take(4)
    }
    val availableSlots = remember(slots) { slots.filter { it.status == "Available" } }
    val nextTicketPreview = remember(settings) {
        "${settings.ticketPrefix}${(settings.ticketCounter + 1L).toString().padStart(6, '0')}"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Repeat Driver Auto-fill
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("Quick Repeat Driver Lookup", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = driverSearch,
                    onValueChange = { driverSearch = it },
                    label = { Text("Search existing driver by name or mobile") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                matchingDrivers.forEach { d ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                driverName = d.fullName
                                driverMobile = d.mobile
                                address = d.address
                                licenseNo = d.licenseNo
                                driverSearch = ""
                            }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${d.fullName} (${d.mobile})", fontWeight = FontWeight.Medium)
                        StatusPill("${d.totalVisits} visits", RoyalBlueSoft, RoyalBlue)
                    }
                    HorizontalDivider()
                }
            }
        }

        // Driver Details Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("1. Driver Information", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = driverName,
                    onValueChange = { driverName = it },
                    label = { Text("Driver Full Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("entry_driver_name")
                )
                OutlinedTextField(
                    value = driverMobile,
                    onValueChange = { if (it.length <= 10) driverMobile = it.filter { ch -> ch.isDigit() } },
                    label = { Text("10-Digit Mobile Number *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("entry_driver_mobile")
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Address (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = aadhaar,
                        onValueChange = { if (it.length <= 12) aadhaar = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Aadhaar (12 digits)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = licenseNo,
                        onValueChange = { licenseNo = it },
                        label = { Text("License No") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = driverNotes,
                    onValueChange = { driverNotes = it },
                    label = { Text("Driver Notes") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Vehicle Details Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("2. Vehicle Information", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("Vehicle Type", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VEHICLE_TYPES.forEach { type ->
                        FilterChip(
                            selected = vehicleType == type,
                            onClick = {
                                vehicleType = type
                                if (type == "10-12 Wheeler") {
                                    parkingType = "Daily Parking"
                                }
                            },
                            label = { Text(type) }
                        )
                    }
                }
                OutlinedTextField(
                    value = vehicleNumber,
                    onValueChange = { vehicleNumber = it.uppercase() },
                    label = { Text("Vehicle Plate No (e.g. MH12AB1234)") },
                    leadingIcon = { Icon(Icons.Default.DirectionsCar, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("entry_vehicle_number")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = vehicleModel,
                        onValueChange = { vehicleModel = it },
                        label = { Text("Model / Brand") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = vehicleColor,
                        onValueChange = { vehicleColor = it },
                        label = { Text("Color") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Private", "Commercial", "VIP", "Staff").forEach { cat ->
                        FilterChip(
                            selected = vehicleCategory == cat,
                            onClick = { vehicleCategory = cat },
                            label = { Text(cat) }
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Default.PhotoCamera, contentDescription = "Attach Vehicle Photo")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (selectedPhotoUri == null) "Attach Vehicle Photo (Optional)" else "Change Vehicle Photo")
                }
                selectedPhotoUri?.let { uri ->
                    AsyncImage(
                        model = uri,
                        contentDescription = "Selected vehicle photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }
            }
        }

        // Parking & Slot Assignment Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("3. Slot & Ticket Assignment", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    StatusPill(nextTicketPreview, RoyalBlueSoft, RoyalBlue)
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PARKING_TYPES.forEach { pType ->
                        FilterChip(
                            selected = parkingType == pType,
                            onClick = { parkingType = pType },
                            label = { Text(pType) }
                        )
                    }
                }
                if (parkingType == "Daily Parking" || vehicleType == "10-12 Wheeler") {
                    Text(
                        text = if (vehicleType == "10-12 Wheeler") {
                            "10-12 Wheeler Calendar Billing: Entry day ₹0 • +₹100 per next calendar date"
                        } else {
                            "Calendar-Day Billing: Entry day ₹0 • +Daily Rate per next calendar date"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = RoyalBlue,
                        fontWeight = FontWeight.Medium
                    )
                }
                Text("Available Parking Slot", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedSlot == null,
                        onClick = { selectedSlot = null },
                        label = { Text("Open / Unassigned") }
                    )
                    availableSlots.forEach { slot ->
                        FilterChip(
                            selected = selectedSlot?.id == slot.id,
                            onClick = { selectedSlot = slot },
                            label = { Text(slot.code) }
                        )
                    }
                }
                OutlinedTextField(
                    value = parkingNotes,
                    onValueChange = { parkingNotes = it },
                    label = { Text("Gate Remarks / Valet Notes") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Button(
            onClick = { showReviewModal = true },
            enabled = !session.isBusy && driverName.isNotBlank() && driverMobile.length == 10,
            colors = ButtonDefaults.buttonColors(containerColor = Emerald),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("review_entry_button")
        ) {
            Icon(Icons.Default.CheckCircle, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Review & Generate Ticket", fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(12.dp))
    }

    if (showReviewModal) {
        AlertDialog(
            onDismissRequest = { showReviewModal = false },
            title = { Text("Confirm Parking Entry", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PaperRow("Driver", driverName.trim(), true)
                    PaperRow("Mobile", driverMobile.trim())
                    PaperRow("Vehicle", "${vehicleNumber.ifBlank { "Unregistered" }} ($vehicleType)")
                    PaperRow("Parking Type", parkingType)
                    PaperRow("Slot", selectedSlot?.code ?: "Open")
                    PaperRow("Ticket Preview", nextTicketPreview, true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showReviewModal = false
                        onSubmitEntry(
                            driverName, driverMobile, address, aadhaar, licenseNo, driverNotes,
                            vehicleType, vehicleNumber, vehicleModel, vehicleColor, vehicleCategory,
                            parkingType, selectedSlot, parkingNotes
                        )
                    },
                    modifier = Modifier.testTag("confirm_submit_entry_button")
                ) {
                    Text("Confirm & Sync")
                }
            },
            dismissButton = {
                TextButton(onClick = { showReviewModal = false }) {
                    Text("Edit")
                }
            }
        )
    }
}

@Composable
private fun StaffCheckoutTab(
    session: SessionState,
    settings: BusinessSettings,
    plans: List<PricingPlan>,
    entries: List<ParkingEntry>,
    selectedEntry: ParkingEntry?,
    onSelectEntry: (ParkingEntry?) -> Unit,
    onCompleteCheckout: (ParkingEntry, Long, Long, Long, Long, Long, String, String, Long, String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var showQrLookupDialog by remember { mutableStateOf(false) }
    var showFullQrDialog by remember { mutableStateOf(false) }

    var paymentMethod by remember { mutableStateOf("UPI") }
    var paymentRef by remember { mutableStateOf("") }
    var discountInput by remember { mutableStateOf("") }
    var discountReason by remember { mutableStateOf("") }
    var paidInput by remember { mutableStateOf("") }
    var exitMillisSnapshot by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(selectedEntry?.id) {
        discountInput = ""
        discountReason = ""
        paymentRef = ""
        showFullQrDialog = false
        exitMillisSnapshot = System.currentTimeMillis()
    }

    val activeParked = remember(entries, searchQuery) {
        entries.filter { it.status == "Parked" }.filter { e ->
            if (searchQuery.isBlank()) true
            else e.ticketNo.contains(searchQuery, true) ||
                e.vehicleNumber.contains(searchQuery, true) ||
                e.driverMobile.contains(searchQuery, true) ||
                e.driverName.contains(searchQuery, true)
        }
    }

    val isAdminRole = session.role == UserRole.MAIN_ADMIN || session.role == UserRole.CO_ADMIN
    val discountVal = if (isAdminRole) (discountInput.toLongOrNull() ?: 0L).coerceAtLeast(0L) else 0L

    val breakdown = remember(selectedEntry?.id, plans, settings, discountVal, exitMillisSnapshot) {
        selectedEntry?.let {
            BillingEngine.calculate(
                entry = it,
                plans = plans,
                settings = settings,
                customExitMillis = exitMillisSnapshot,
                discount = discountVal
            )
        }
    }

    LaunchedEffect(selectedEntry?.id, breakdown?.finalAmount) {
        if (breakdown != null) {
            paidInput = breakdown.finalAmount.toString()
        } else {
            paidInput = ""
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (selectedEntry == null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search ticket, plate, mobile") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("checkout_search_input")
                )
                OutlinedButton(
                    onClick = { showQrLookupDialog = true },
                    modifier = Modifier.height(54.dp).testTag("qr_lookup_button")
                ) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = "QR Lookup")
                }
            }

            if (activeParked.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Text(
                        text = "No matching parked vehicles found for checkout.",
                        modifier = Modifier.padding(20.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                activeParked.forEach { entry ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectEntry(entry) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${entry.ticketNo} • ${entry.vehicleNumber.ifBlank { entry.vehicleType }}",
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${entry.driverName} (${entry.driverMobile}) • Slot ${entry.slotCode}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(onClick = { onSelectEntry(entry) }) {
                                Text("Bill")
                            }
                        }
                    }
                }
            }
        } else if (breakdown != null) {
            val cur = settings.currencySymbol
            val paidAmount = (paidInput.toLongOrNull() ?: breakdown.finalAmount).coerceAtLeast(0L)
            val payStatus = when {
                paidAmount >= breakdown.finalAmount -> "Paid"
                paidAmount > 0L -> "Partially Paid"
                else -> "Unpaid"
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Checkout & Billing", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                TextButton(onClick = { onSelectEntry(null) }) {
                    Text("Change Vehicle")
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PaperRow("Ticket", selectedEntry.ticketNo, true)
                    PaperRow("Driver", "${selectedEntry.driverName} (${selectedEntry.driverMobile})")
                    PaperRow("Vehicle", "${selectedEntry.vehicleNumber.ifBlank { "Unregistered" }} • ${selectedEntry.vehicleType}")
                    PaperRow("Slot", selectedEntry.slotCode)
                    PaperRow("Entry Time", BillingEngine.formatDateTime(breakdown.entryMillis))
                    PaperRow("Exit Time", BillingEngine.formatDateTime(breakdown.exitMillis))
                    PaperRow("Duration", "${BillingEngine.formatDuration(breakdown.totalMinutes)} (${breakdown.billableHours}h)", true)
                    if (selectedEntry.parkingType == "Daily Parking" || selectedEntry.vehicleType == "10-12 Wheeler") {
                        val calDays = BillingEngine.calendarDaysBetween(breakdown.entryMillis, breakdown.exitMillis)
                        PaperRow("Calendar Days", "$calDays day(s) (Entry day ₹0)", true)
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    PaperRow("Plan Applied", breakdown.plan.name)
                    PaperRow("Base Charge", "$cur${breakdown.baseCharge}")
                    if (breakdown.additionalCharges > 0) PaperRow("Extra Hours", "$cur${breakdown.additionalCharges}")
                    if (breakdown.overnightCharge > 0) PaperRow("Overnight", "$cur${breakdown.overnightCharge}")
                    if (breakdown.taxAmount > 0) PaperRow("Tax (${settings.taxPercent}%)", "$cur${breakdown.taxAmount}")
                    if (breakdown.discount > 0) PaperRow("Admin Discount", "-$cur${breakdown.discount}")
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("FINAL BILL", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                        Text(
                            "$cur${breakdown.finalAmount}",
                            style = MaterialTheme.typography.headlineSmall,
                            color = EmeraldDark,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            // Payment QR Card shown right after bill calculation
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, Emerald)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Scan & Pay (UPI QR)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        StatusPill(
                            text = "Payable: $cur${breakdown.finalAmount}",
                            containerColor = EmeraldSoft,
                            contentColor = EmeraldDark
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                            .clickable { showFullQrDialog = true }
                            .padding(10.dp)
                            .testTag("payment_qr_box"),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.payment_qr_sk_isme_ajam),
                            contentDescription = "SK ISME AJAM UPI Payment QR Code",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(210.dp)
                        )
                    }
                    Text(
                        text = "SK ISME AJAM • Tap QR to enlarge for customer",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }

            if (isAdminRole) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, Amber)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Admin Discount Override", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Amber)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = discountInput,
                                onValueChange = { discountInput = it.filter { ch -> ch.isDigit() } },
                                label = { Text("Discount ($cur)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = discountReason,
                                onValueChange = { discountReason = it },
                                label = { Text("Reason") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Payment Collection", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        StatusPill(
                            text = payStatus,
                            containerColor = when (payStatus) {
                                "Paid" -> EmeraldSoft
                                "Partially Paid" -> AmberSoft
                                else -> CrimsonSoft
                            },
                            contentColor = when (payStatus) {
                                "Paid" -> EmeraldDark
                                "Partially Paid" -> Amber
                                else -> Crimson
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PAYMENT_METHODS.forEach { method ->
                            FilterChip(
                                selected = paymentMethod == method,
                                onClick = { paymentMethod = method },
                                label = { Text(method) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = paidInput,
                            onValueChange = { paidInput = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Amount Received ($cur)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("checkout_paid_input")
                        )
                        OutlinedTextField(
                            value = paymentRef,
                            onValueChange = { paymentRef = it },
                            label = { Text("Txn Ref / UPI ID") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Button(
                onClick = {
                    onCompleteCheckout(
                        selectedEntry,
                        breakdown.exitMillis,
                        breakdown.totalMinutes,
                        breakdown.billableHours,
                        breakdown.finalAmount,
                        paidAmount,
                        paymentMethod,
                        paymentRef,
                        breakdown.discount,
                        discountReason
                    )
                },
                enabled = !session.isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = Emerald),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("complete_checkout_button")
            ) {
                Icon(Icons.Default.Receipt, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Complete Checkout & Print Receipt", fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showFullQrDialog && breakdown != null) {
        Dialog(onDismissRequest = { showFullQrDialog = false }) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Scan to Pay ${settings.currencySymbol}${breakdown.finalAmount}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                            .padding(12.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.payment_qr_sk_isme_ajam),
                            contentDescription = "Full size SK ISME AJAM UPI Payment QR",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(270.dp)
                        )
                    }
                    Text(
                        text = "SK ISME AJAM",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Button(
                        onClick = { showFullQrDialog = false },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Done")
                    }
                }
            }
        }
    }

    if (showQrLookupDialog) {
        QrScannerDialog(
            entries = entries,
            onTicketMatched = { matched ->
                onSelectEntry(matched)
                showQrLookupDialog = false
            },
            onFallbackSearch = { code ->
                searchQuery = code
                showQrLookupDialog = false
            },
            onDismiss = { showQrLookupDialog = false }
        )
    }
}

@Composable
private fun StaffHistoryTab(
    settings: BusinessSettings,
    entries: List<ParkingEntry>,
    onOpenTicket: (ParkingEntry) -> Unit,
    onOpenReceipt: (ParkingEntry) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var filterStatus by remember { mutableStateOf("All") }

    val filtered = remember(entries, search, filterStatus) {
        entries.filter { e ->
            val statusOk = filterStatus == "All" || e.status == filterStatus
            val queryOk = search.isBlank() ||
                e.ticketNo.contains(search, true) ||
                e.driverName.contains(search, true) ||
                e.vehicleNumber.contains(search, true) ||
                e.driverMobile.contains(search, true)
            statusOk && queryOk
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Search history (ticket, plate, driver)") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("All", "Parked", "CheckedOut", "Cancelled").forEach { st ->
                    FilterChip(
                        selected = filterStatus == st,
                        onClick = { filterStatus = st },
                        label = { Text(st) }
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filtered, key = { it.id }) { entry ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${entry.ticketNo} • ${entry.vehicleNumber.ifBlank { entry.vehicleType }}",
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${entry.driverName} (${entry.driverMobile})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                text = entry.status,
                                containerColor = if (entry.status == "Parked") RoyalBlueSoft else EmeraldSoft,
                                contentColor = if (entry.status == "Parked") RoyalBlue else EmeraldDark
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "In: ${BillingEngine.formatDateTime(entry.entryTimestampMillis)}" +
                                if (entry.status == "CheckedOut") " • Paid: ${settings.currencySymbol}${entry.paidAmount}" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onOpenTicket(entry) },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text("Ticket")
                            }
                            if (entry.status == "CheckedOut") {
                                Button(
                                    onClick = { onOpenReceipt(entry) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Emerald),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Text("Receipt")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
