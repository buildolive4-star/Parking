package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.BusinessSettings
import com.example.data.model.ParkingEntry
import com.example.ui.theme.Emerald
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.RoyalBlueSoft
import com.example.util.BillingEngine
import com.example.util.ExportHelper
import com.example.util.QrCodeGenerator

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(containerColor)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun StatKpiCard(
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = accentColor,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
fun PaperRow(label: String, value: String, boldValue: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (boldValue) FontWeight.Bold else FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun QrCodeCanvas(payload: String, modifier: Modifier = Modifier) {
    val matrix = remember(payload) { QrCodeGenerator.buildMatrix(payload) }
    val n = matrix.size
    val pad = 2
    val dim = n + pad * 2
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White)
            .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(12.dp))
            .padding(8.dp)
    ) {
        Canvas(modifier = Modifier.size(136.dp)) {
            val cell = size.width / dim
            for (r in 0 until n) {
                for (c in 0 until n) {
                    if (matrix[r][c]) {
                        drawRect(
                            color = NavyDeep,
                            topLeft = Offset((c + pad) * cell, (r + pad) * cell),
                            size = Size(cell + 0.5f, cell + 0.5f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TicketDialog(
    entry: ParkingEntry,
    settings: BusinessSettings,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val shareText = remember(entry, settings) {
        "*${settings.businessName}*\n" +
            "Parking Ticket: ${entry.ticketNo}\n" +
            "Driver: ${entry.driverName} (${entry.driverMobile})\n" +
            "Vehicle: ${entry.vehicleNumber.ifBlank { "Unregistered" }} (${entry.vehicleType})\n" +
            "Slot: ${entry.slotCode}\n" +
            "Entry: ${BillingEngine.formatDateTime(entry.entryTimestampMillis)}"
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Digital Parking Ticket",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close Ticket")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = settings.businessName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = settings.address,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        StatusPill("PARKING ENTRY TICKET", RoyalBlueSoft, RoyalBlue)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = entry.ticketNo,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.headlineSmall,
                            color = RoyalBlue
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                        PaperRow("Driver", entry.driverName, true)
                        PaperRow("Mobile", entry.driverMobile)
                        PaperRow("Vehicle No", entry.vehicleNumber.ifBlank { "Unregistered" }, true)
                        PaperRow("Type", "${entry.vehicleType} • ${entry.parkingType}")
                        PaperRow("Slot / Zone", "${entry.slotCode} (${entry.zoneName})", true)
                        PaperRow("Entry Time", BillingEngine.formatDateTime(entry.entryTimestampMillis))
                        PaperRow("Issued By", entry.staffName)
                        Spacer(modifier = Modifier.height(12.dp))
                        QrCodeCanvas(payload = "PKT:${entry.ticketNo}")
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Scan QR at exit gate for instant checkout",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = settings.rulesText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { ExportHelper.printTicketOrReceiptPdf(context, entry, settings, isReceipt = false) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("print_ticket_button")
                    ) {
                        Icon(Icons.Default.Print, contentDescription = "Print Ticket", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Print / PDF")
                    }
                    Button(
                        onClick = { ExportHelper.shareText(context, shareText, "Share Parking Ticket") },
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("share_ticket_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Share Ticket", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share")
                    }
                }
            }
        }
    }
}

@Composable
fun ReceiptDialog(
    entry: ParkingEntry,
    settings: BusinessSettings,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val cur = settings.currencySymbol
    val shareText = remember(entry, settings) {
        "*${settings.businessName} - Receipt*\n" +
            "Receipt: ${entry.receiptNo}\n" +
            "Ticket: ${entry.ticketNo}\n" +
            "Vehicle: ${entry.vehicleNumber.ifBlank { "N/A" }} (${entry.vehicleType})\n" +
            "Duration: ${BillingEngine.formatDuration(entry.totalMinutes)} (${entry.billableHours}h)\n" +
            "Total Bill: $cur${entry.billAmount}\n" +
            "Paid: $cur${entry.paidAmount} (${entry.paymentMethod}) [${entry.paymentStatus}]"
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Payment Receipt",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close Receipt")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(settings.businessName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("${settings.address} • ${settings.contact}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                        Spacer(modifier = Modifier.height(8.dp))
                        StatusPill("PAYMENT RECEIPT", EmeraldSoft, EmeraldDark)
                        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                        PaperRow("Receipt No", entry.receiptNo.ifBlank { "N/A" }, true)
                        PaperRow("Ticket No", entry.ticketNo)
                        PaperRow("Driver", entry.driverName, true)
                        PaperRow("Vehicle", "${entry.vehicleNumber.ifBlank { "Unregistered" }} (${entry.vehicleType})")
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        PaperRow("Entry", BillingEngine.formatDateTime(entry.entryTimestampMillis))
                        PaperRow("Exit", BillingEngine.formatDateTime(entry.exitTimestampMillis))
                        PaperRow("Duration", "${BillingEngine.formatDuration(entry.totalMinutes)} (${entry.billableHours}h billed)", true)
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        if (entry.discountAmount > 0) {
                            PaperRow("Discount", "-$cur${entry.discountAmount}")
                        }
                        PaperRow("Total Bill", "$cur${entry.billAmount}", true)
                        PaperRow("Amount Paid", "$cur${entry.paidAmount}", true)
                        PaperRow("Method", "${entry.paymentMethod} ${entry.paymentRef.takeIf { it.isNotBlank() }?.let { "($it)" } ?: ""}")
                        PaperRow("Status", entry.paymentStatus, true)
                        PaperRow("Staff", entry.staffName)
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { ExportHelper.printTicketOrReceiptPdf(context, entry, settings, isReceipt = true) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("print_receipt_button")
                    ) {
                        Icon(Icons.Default.Print, contentDescription = "Print Receipt", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Print / PDF")
                    }
                    Button(
                        onClick = { ExportHelper.shareText(context, shareText, "Share Payment Receipt") },
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("share_receipt_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Share Receipt", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share")
                    }
                }
            }
        }
    }
}
