package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.BusinessSettings
import com.example.data.model.CoAdminAccount
import com.example.data.model.DriverProfile
import com.example.data.model.MAIN_ADMIN_EMAIL
import com.example.data.model.ParkingEntry
import com.example.data.model.ParkingSlot
import com.example.data.model.ParkingZone
import com.example.data.model.PricingPlan
import com.example.data.model.StaffAccount
import com.example.data.remote.CryptoUtils
import com.example.ui.theme.Amber
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.Crimson
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.Emerald
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.RoyalBlueDark
import com.example.ui.theme.RoyalBlueSoft
import com.example.ui.viewmodel.ParkProViewModel
import com.example.util.BillingEngine

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminZonesSlotsTab(
    zones: List<ParkingZone>,
    slots: List<ParkingSlot>,
    entries: List<ParkingEntry>,
    onSaveZone: (ParkingZone) -> Unit,
    onDeleteZone: (String) -> Unit,
    onSaveSlot: (ParkingSlot) -> Unit,
    onDeleteSlot: (String) -> Unit,
    onOpenTicket: (ParkingEntry) -> Unit
) {
    var zoneName by remember { mutableStateOf("") }
    var zoneDesc by remember { mutableStateOf("") }
    var slotCode by remember { mutableStateOf("") }
    var selectedZoneId by remember { mutableStateOf(zones.firstOrNull()?.id ?: "") }
    var editingSlot by remember { mutableStateOf<ParkingSlot?>(null) }

    val effectiveZoneId = selectedZoneId.ifBlank { zones.firstOrNull()?.id ?: "" }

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
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Add Parking Zone", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = zoneName,
                        onValueChange = { zoneName = it },
                        label = { Text("Zone Name (e.g. Zone D - VIP)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = zoneDesc,
                        onValueChange = { zoneDesc = it },
                        label = { Text("Floor / Location Description") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (zoneName.isNotBlank()) {
                                onSaveZone(ParkingZone(name = zoneName, description = zoneDesc))
                                zoneName = ""
                                zoneDesc = ""
                            }
                        },
                        enabled = zoneName.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Create Zone")
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Add Parking Slot", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        zones.forEach { z ->
                            FilterChip(
                                selected = effectiveZoneId == z.id,
                                onClick = { selectedZoneId = z.id },
                                label = { Text(z.name) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = slotCode,
                            onValueChange = { slotCode = it.uppercase() },
                            label = { Text("Slot Code (e.g. A-004)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                if (slotCode.isNotBlank() && effectiveZoneId.isNotBlank()) {
                                    onSaveSlot(ParkingSlot(zoneId = effectiveZoneId, code = slotCode, status = "Available"))
                                    slotCode = ""
                                }
                            },
                            enabled = slotCode.isNotBlank() && effectiveZoneId.isNotBlank(),
                            modifier = Modifier.height(54.dp)
                        ) {
                            Text("Add")
                        }
                    }
                }
            }
        }

        items(zones, key = { it.id }) { zone ->
            val zoneSlots = slots.filter { it.zoneId == zone.id }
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
                            Text(zone.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(zone.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onDeleteZone(zone.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Zone", tint = Crimson)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    if (zoneSlots.isEmpty()) {
                        Text("No slots in this zone yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            zoneSlots.forEach { slot ->
                                val (bg, fg) = when (slot.status) {
                                    "Available" -> EmeraldSoft to EmeraldDark
                                    "Occupied" -> CrimsonSoft to Crimson
                                    "Reserved" -> AmberSoft to Amber
                                    else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(bg)
                                        .clickable { editingSlot = slot }
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(slot.code, fontWeight = FontWeight.Bold, color = fg)
                                        Text(slot.status, style = MaterialTheme.typography.labelSmall, color = fg)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingSlot?.let { slot ->
        val activeEntry = entries.firstOrNull { it.id == slot.currentEntryId && it.status == "Parked" }
        AlertDialog(
            onDismissRequest = { editingSlot = null },
            title = { Text("Manage Slot ${slot.code}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Current Status: ${slot.status}")
                    if (activeEntry != null) {
                        OutlinedButton(onClick = {
                            editingSlot = null
                            onOpenTicket(activeEntry)
                        }) {
                            Text("View Active Ticket (${activeEntry.ticketNo})")
                        }
                    }
                    Text("Change Slot Status:", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Available", "Occupied", "Reserved", "Maintenance").forEach { st ->
                            FilterChip(
                                selected = slot.status == st,
                                onClick = {
                                    onSaveSlot(slot.copy(status = st, currentEntryId = if (st == "Available") "" else slot.currentEntryId))
                                    editingSlot = null
                                },
                                label = { Text(st) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteSlot(slot.id)
                    editingSlot = null
                }) {
                    Text("Delete Slot", color = Crimson)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingSlot = null }) { Text("Close") }
            }
        )
    }
}

@Composable
fun AdminRecordsTab(
    settings: BusinessSettings,
    entries: List<ParkingEntry>,
    onUpdateEntry: (ParkingEntry, String, String, String, String, String) -> Unit,
    onDeleteEntry: (ParkingEntry) -> Unit,
    onOpenTicket: (ParkingEntry) -> Unit,
    onOpenReceipt: (ParkingEntry) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var filterStatus by remember { mutableStateOf("All") }
    var editTarget by remember { mutableStateOf<ParkingEntry?>(null) }
    var deleteTarget by remember { mutableStateOf<ParkingEntry?>(null) }

    val filtered = remember(entries, search, filterStatus) {
        entries.filter { e ->
            val stOk = filterStatus == "All" || e.status == filterStatus
            val qOk = search.isBlank() ||
                e.ticketNo.contains(search, true) ||
                e.driverName.contains(search, true) ||
                e.driverMobile.contains(search, true) ||
                e.vehicleNumber.contains(search, true)
            stOk && qOk
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Search records (ticket, plate, driver, mobile)") },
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
                    FilterChip(selected = filterStatus == st, onClick = { filterStatus = st }, label = { Text(st) })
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
                                Text("${entry.ticketNo} • ${entry.vehicleNumber.ifBlank { entry.vehicleType }}", fontWeight = FontWeight.Bold)
                                Text(
                                    "${entry.driverName} (${entry.driverMobile}) • Staff: ${entry.staffName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                text = entry.status,
                                containerColor = when (entry.status) {
                                    "Parked" -> RoyalBlueSoft
                                    "CheckedOut" -> EmeraldSoft
                                    else -> CrimsonSoft
                                },
                                contentColor = when (entry.status) {
                                    "Parked" -> RoyalBlue
                                    "CheckedOut" -> EmeraldDark
                                    else -> Crimson
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "In: ${BillingEngine.formatDateTime(entry.entryTimestampMillis)}" +
                                if (entry.status == "CheckedOut") " • Bill: ${settings.currencySymbol}${entry.billAmount} • Paid: ${settings.currencySymbol}${entry.paidAmount} (${entry.paymentMethod})" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { onOpenTicket(entry) }, modifier = Modifier.height(48.dp)) {
                                Text("Ticket")
                            }
                            if (entry.status == "CheckedOut") {
                                OutlinedButton(onClick = { onOpenReceipt(entry) }, modifier = Modifier.height(48.dp)) {
                                    Text("Receipt")
                                }
                            }
                            IconButton(onClick = { editTarget = entry }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit Record", tint = RoyalBlue)
                            }
                            IconButton(onClick = { deleteTarget = entry }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete Record", tint = Crimson)
                            }
                        }
                    }
                }
            }
        }
    }

    editTarget?.let { entry ->
        var dName by remember(entry) { mutableStateOf(entry.driverName) }
        var dMob by remember(entry) { mutableStateOf(entry.driverMobile) }
        var vNum by remember(entry) { mutableStateOf(entry.vehicleNumber) }
        var notes by remember(entry) { mutableStateOf(entry.notes) }
        var status by remember(entry) { mutableStateOf(entry.status) }
        AlertDialog(
            onDismissRequest = { editTarget = null },
            title = { Text("Edit Record ${entry.ticketNo}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = dName, onValueChange = { dName = it }, label = { Text("Driver Name") }, singleLine = true)
                    OutlinedTextField(value = dMob, onValueChange = { dMob = it }, label = { Text("Mobile") }, singleLine = true)
                    OutlinedTextField(value = vNum, onValueChange = { vNum = it.uppercase() }, label = { Text("Vehicle Plate") }, singleLine = true)
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Parked", "CheckedOut", "Cancelled").forEach { st ->
                            FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateEntry(entry, dName, dMob, vNum, notes, status)
                    editTarget = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editTarget = null }) { Text("Cancel") }
            }
        )
    }

    deleteTarget?.let { entry ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete Record?") },
            text = { Text("Permanently delete ${entry.ticketNo} (${entry.vehicleNumber.ifBlank { entry.driverName }})?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteEntry(entry)
                        deleteTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Crimson)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun AdminDriversTab(
    settings: BusinessSettings,
    drivers: List<DriverProfile>,
    onRevealAadhaar: (DriverProfile) -> Unit,
    onDeleteDriver: (DriverProfile) -> Unit
) {
    var search by remember { mutableStateOf("") }
    val revealedMap = remember { mutableStateMapOf<String, Boolean>() }

    val filtered = remember(drivers, search) {
        if (search.isBlank()) drivers
        else drivers.filter {
            it.fullName.contains(search, true) || it.mobile.contains(search, true) || it.licenseNo.contains(search, true)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            label = { Text("Search drivers by name, mobile, license") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filtered, key = { it.id }) { drv ->
                val isRevealed = revealedMap[drv.id] == true
                val aadhaarText = if (drv.aadhaarMasked.isBlank()) {
                    "Not provided"
                } else if (isRevealed) {
                    CryptoUtils.decodeAadhaar(drv.aadhaarEnc).ifBlank { drv.aadhaarMasked }
                } else {
                    drv.aadhaarMasked
                }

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
                                Text(drv.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(drv.mobile, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StatusPill("${drv.totalVisits} visits • ${settings.currencySymbol}${drv.totalSpent}", RoyalBlueSoft, RoyalBlue)
                                IconButton(onClick = { onDeleteDriver(drv) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete Driver", tint = Crimson)
                                }
                            }
                        }
                        if (drv.address.isNotBlank()) {
                            Text("Address: ${drv.address}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (drv.licenseNo.isNotBlank()) {
                            Text("License: ${drv.licenseNo}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (drv.aadhaarMasked.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                            ) {
                                Text("Aadhaar: $aadhaarText", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                TextButton(onClick = {
                                    val next = !isRevealed
                                    revealedMap[drv.id] = next
                                    if (next) onRevealAadhaar(drv)
                                }) {
                                    Icon(
                                        if (isRevealed) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "Reveal Aadhaar",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(if (isRevealed) "Hide" else "Reveal")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminPricingTab(
    settings: BusinessSettings,
    plans: List<PricingPlan>,
    onSavePlan: (PricingPlan) -> Unit,
    onDeletePlan: (String) -> Unit
) {
    var editingPlan by remember { mutableStateOf<PricingPlan?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Button(
                onClick = { editingPlan = PricingPlan() },
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Add Pricing Plan")
            }
        }
        items(plans, key = { it.id }) { plan ->
            val cur = settings.currencySymbol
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
                            Text(plan.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(plan.vehicleType, style = MaterialTheme.typography.bodySmall, color = RoyalBlue)
                        }
                        Switch(
                            checked = plan.active,
                            onCheckedChange = { onSavePlan(plan.copy(active = it)) }
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "1st Hr: $cur${plan.firstHourRate} • Extra Hr: $cur${plan.additionalHourRate} • Daily: $cur${plan.dailyRate} • Monthly: $cur${plan.monthlyRate}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "Grace: ${plan.graceMinutes}m • Overnight: $cur${plan.overnightCharge} • Max Daily: $cur${plan.maxDailyCharge}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = { editingPlan = plan }) { Text("Edit") }
                        TextButton(onClick = { onDeletePlan(plan.id) }) { Text("Delete", color = Crimson) }
                    }
                }
            }
        }
    }

    editingPlan?.let { initial ->
        var name by remember(initial) { mutableStateOf(initial.name) }
        var vType by remember(initial) { mutableStateOf(initial.vehicleType) }
        var firstHr by remember(initial) { mutableStateOf(initial.firstHourRate.toString()) }
        var addHr by remember(initial) { mutableStateOf(initial.additionalHourRate.toString()) }
        var daily by remember(initial) { mutableStateOf(initial.dailyRate.toString()) }
        var monthly by remember(initial) { mutableStateOf(initial.monthlyRate.toString()) }
        var grace by remember(initial) { mutableStateOf(initial.graceMinutes.toString()) }
        var overnight by remember(initial) { mutableStateOf(initial.overnightCharge.toString()) }
        var maxDaily by remember(initial) { mutableStateOf(initial.maxDailyCharge.toString()) }

        AlertDialog(
            onDismissRequest = { editingPlan = null },
            title = { Text(if (initial.id.isBlank()) "New Pricing Plan" else "Edit Pricing Plan") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Plan Name") }, singleLine = true)
                    OutlinedTextField(value = vType, onValueChange = { vType = it }, label = { Text("Vehicle Type (e.g. Four Wheeler)") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = firstHr, onValueChange = { firstHr = it.filter(Char::isDigit) }, label = { Text("1st Hr") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = addHr, onValueChange = { addHr = it.filter(Char::isDigit) }, label = { Text("Add Hr") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = daily, onValueChange = { daily = it.filter(Char::isDigit) }, label = { Text("Daily") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = monthly, onValueChange = { monthly = it.filter(Char::isDigit) }, label = { Text("Monthly") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = grace, onValueChange = { grace = it.filter(Char::isDigit) }, label = { Text("Grace Min") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = overnight, onValueChange = { overnight = it.filter(Char::isDigit) }, label = { Text("Overnight") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(value = maxDaily, onValueChange = { maxDaily = it.filter(Char::isDigit) }, label = { Text("Max Day") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        onSavePlan(
                            initial.copy(
                                name = name.trim(),
                                vehicleType = vType.trim().ifBlank { "Four Wheeler" },
                                firstHourRate = firstHr.toLongOrNull() ?: 40L,
                                additionalHourRate = addHr.toLongOrNull() ?: 20L,
                                dailyRate = daily.toLongOrNull() ?: 250L,
                                monthlyRate = monthly.toLongOrNull() ?: 3500L,
                                graceMinutes = grace.toLongOrNull() ?: 10L,
                                overnightCharge = overnight.toLongOrNull() ?: 100L,
                                maxDailyCharge = maxDaily.toLongOrNull() ?: 250L
                            )
                        )
                        editingPlan = null
                    }
                }) { Text("Save Plan") }
            },
            dismissButton = {
                TextButton(onClick = { editingPlan = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun AdminStaffTab(
    settings: BusinessSettings,
    staffAccounts: List<StaffAccount>,
    entries: List<ParkingEntry>,
    onCreateStaff: (String, String, String, String, String) -> Unit,
    onToggleStaff: (StaffAccount) -> Unit,
    onDeleteStaff: (StaffAccount) -> Unit
) {
    var fullName by remember { mutableStateOf("") }
    var employeeId by remember { mutableStateOf("") }
    var mobile by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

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
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Create Staff Login Account", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Staff sign in using Employee ID and Password to operate the gate and sync entries live to Admin.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Staff Full Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = employeeId, onValueChange = { employeeId = it.uppercase() }, label = { Text("Employee ID (e.g. EMP-001) *") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = mobile, onValueChange = { mobile = it.filter(Char::isDigit) }, label = { Text("Mobile *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email (Optional)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Password *") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Button(
                        onClick = {
                            onCreateStaff(fullName, employeeId, mobile, email, password)
                            fullName = ""; employeeId = ""; mobile = ""; email = ""; password = ""
                        },
                        enabled = fullName.isNotBlank() && employeeId.isNotBlank() && mobile.length >= 6 && password.length >= 4,
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("create_staff_button")
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Create Staff Account", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        items(staffAccounts, key = { it.id }) { staff ->
            val staffEntries = entries.filter { it.staffId.equals(staff.employeeId, true) || it.staffName.equals(staff.fullName, true) }
            val revenue = staffEntries.filter { it.status == "CheckedOut" }.sumOf { it.paidAmount }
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(staff.fullName, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.width(8.dp))
                            StatusPill(
                                text = if (staff.active) "ACTIVE" else "DISABLED",
                                containerColor = if (staff.active) EmeraldSoft else CrimsonSoft,
                                contentColor = if (staff.active) EmeraldDark else Crimson
                            )
                        }
                        Text("${staff.employeeId} • ${staff.mobile}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${staffEntries.size} entries • Collected ${settings.currencySymbol}$revenue", style = MaterialTheme.typography.labelSmall, color = RoyalBlue)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(checked = staff.active, onCheckedChange = { onToggleStaff(staff) })
                        IconButton(onClick = { onDeleteStaff(staff) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Staff", tint = Crimson)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminCoAdminsTab(
    viewModel: ParkProViewModel,
    coAdmins: List<CoAdminAccount>
) {
    var name by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmRemoveTarget by remember { mutableStateOf<CoAdminAccount?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = RoyalBlueDark),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Shield, contentDescription = null, tint = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Main Admin Co-Admin Control", style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Exclusive to $MAIN_ADMIN_EMAIL. Create a Co-Admin using only Name and Password. Co-Admins can edit/delete data & export to Google Drive, but CANNOT create Co-Admins. Removing a Co-Admin immediately kicks them out of the Admin Panel.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Create New Co-Admin (Name & Password Only)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Co-Admin Name *") },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_create_coadmin_name")
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password (min 4 chars) *") },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_create_coadmin_password")
                    )
                    Button(
                        onClick = {
                            viewModel.createCoAdmin(name, password)
                            name = ""
                            password = ""
                        },
                        enabled = name.trim().length >= 2 && password.length >= 4,
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("admin_create_coadmin_button")
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Create Co-Admin", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            Text(
                text = "Active Co-Admins (${coAdmins.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (coAdmins.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Text(
                        "No Co-Admins created yet.",
                        modifier = Modifier.padding(20.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(coAdmins, key = { it.id }) { ca ->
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
                            Text(ca.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Can manage records & Drive backups • Cannot manage Co-Admins", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Button(
                            onClick = { confirmRemoveTarget = ca },
                            colors = ButtonDefaults.buttonColors(containerColor = Crimson),
                            modifier = Modifier.height(48.dp).testTag("remove_coadmin_${ca.id}")
                        ) {
                            Icon(Icons.Default.PersonRemove, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Remove")
                        }
                    }
                }
            }
        }
    }

    confirmRemoveTarget?.let { ca ->
        AlertDialog(
            onDismissRequest = { confirmRemoveTarget = null },
            title = { Text("Remove Co-Admin '${ca.name}'?") },
            text = { Text("This will immediately revoke '${ca.name}' access and forcefully kick them out of the Admin Panel back to the login screen.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.removeCoAdmin(ca)
                        confirmRemoveTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Crimson)
                ) { Text("Remove & Kick Out") }
            },
            dismissButton = {
                TextButton(onClick = { confirmRemoveTarget = null }) { Text("Cancel") }
            }
        )
    }
}
