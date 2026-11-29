package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.data.model.BusinessSettings
import com.example.data.model.DriverProfile
import com.example.data.model.ParkingEntry
import com.example.data.model.ParkingSlot
import com.example.data.model.ParkingZone
import com.example.data.model.PricingPlan
import com.example.data.model.StaffAccount
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

object ExportHelper {

    fun buildJsonBackup(
        settings: BusinessSettings,
        zones: List<ParkingZone>,
        slots: List<ParkingSlot>,
        plans: List<PricingPlan>,
        drivers: List<DriverProfile>,
        entries: List<ParkingEntry>,
        staff: List<StaffAccount>
    ): String {
        val root = JSONObject()
        root.put("exportedAt", BillingEngine.formatDateTime(System.currentTimeMillis()))
        root.put("app", "ParkPro Enterprise")

        root.put("settings", JSONObject().apply {
            put("businessName", settings.businessName)
            put("address", settings.address)
            put("contact", settings.contact)
            put("email", settings.email)
            put("currencySymbol", settings.currencySymbol)
            put("taxPercent", settings.taxPercent)
            put("ticketPrefix", settings.ticketPrefix)
            put("receiptPrefix", settings.receiptPrefix)
        })

        root.put("zones", JSONArray().apply {
            zones.forEach { z ->
                put(JSONObject().apply {
                    put("id", z.id)
                    put("name", z.name)
                    put("description", z.description)
                })
            }
        })

        root.put("slots", JSONArray().apply {
            slots.forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id)
                    put("zoneId", s.zoneId)
                    put("code", s.code)
                    put("status", s.status)
                })
            }
        })

        root.put("pricingPlans", JSONArray().apply {
            plans.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("vehicleType", p.vehicleType)
                    put("firstHourRate", p.firstHourRate)
                    put("additionalHourRate", p.additionalHourRate)
                    put("dailyRate", p.dailyRate)
                    put("monthlyRate", p.monthlyRate)
                    put("active", p.active)
                })
            }
        })

        root.put("drivers", JSONArray().apply {
            drivers.forEach { d ->
                put(JSONObject().apply {
                    put("id", d.id)
                    put("fullName", d.fullName)
                    put("mobile", d.mobile)
                    put("address", d.address)
                    put("aadhaarMasked", d.aadhaarMasked)
                    put("totalVisits", d.totalVisits)
                    put("totalSpent", d.totalSpent)
                })
            }
        })

        root.put("parkingEntries", JSONArray().apply {
            entries.forEach { e ->
                put(JSONObject().apply {
                    put("id", e.id)
                    put("ticketNo", e.ticketNo)
                    put("driverName", e.driverName)
                    put("driverMobile", e.driverMobile)
                    put("vehicleNumber", e.vehicleNumber)
                    put("vehicleType", e.vehicleType)
                    put("parkingType", e.parkingType)
                    put("slotCode", e.slotCode)
                    put("entryTime", BillingEngine.formatDateTime(e.entryTimestampMillis))
                    put("exitTime", BillingEngine.formatDateTime(e.exitTimestampMillis))
                    put("status", e.status)
                    put("billAmount", e.billAmount)
                    put("paidAmount", e.paidAmount)
                    put("paymentMethod", e.paymentMethod)
                    put("paymentStatus", e.paymentStatus)
                    put("receiptNo", e.receiptNo)
                    put("staffName", e.staffName)
                })
            }
        })

        root.put("staffAccounts", JSONArray().apply {
            staff.forEach { st ->
                put(JSONObject().apply {
                    put("id", st.id)
                    put("fullName", st.fullName)
                    put("employeeId", st.employeeId)
                    put("mobile", st.mobile)
                    put("active", st.active)
                })
            }
        })

        return root.toString(2)
    }

    fun buildCsvRecords(entries: List<ParkingEntry>): String {
        val sb = StringBuilder()
        sb.appendLine("TicketNo,DriverName,Mobile,VehicleNo,VehicleType,ParkingType,Slot,EntryTime,ExitTime,Status,BillAmount,PaidAmount,PaymentMethod,PaymentStatus,ReceiptNo,StaffName")
        fun q(v: String?): String = "\"${(v ?: "").replace("\"", "\"\"")}\""
        entries.forEach { e ->
            sb.appendLine(
                listOf(
                    q(e.ticketNo),
                    q(e.driverName),
                    q(e.driverMobile),
                    q(e.vehicleNumber),
                    q(e.vehicleType),
                    q(e.parkingType),
                    q(e.slotCode),
                    q(BillingEngine.formatDateTime(e.entryTimestampMillis)),
                    q(BillingEngine.formatDateTime(e.exitTimestampMillis)),
                    q(e.status),
                    e.billAmount.toString(),
                    e.paidAmount.toString(),
                    q(e.paymentMethod),
                    q(e.paymentStatus),
                    q(e.receiptNo),
                    q(e.staffName)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    fun writeTextToUri(context: Context, uri: Uri, content: String): Result<Unit> {
        return try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: return Result.failure(IllegalStateException("Unable to open output stream"))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun shareFileToDriveOrApps(
        context: Context,
        fileName: String,
        mimeType: String,
        content: String,
        chooserTitle: String
    ): Result<Unit> {
        return try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(exportDir, fileName)
            outFile.writeText(content, Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, fileName)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            // Prefer Google Drive directly if installed, otherwise system chooser (which includes Drive)
            val driveIntent = Intent(sendIntent).apply { setPackage("com.google.android.apps.docs") }
            val pm = context.packageManager
            val target = if (driveIntent.resolveActivity(pm) != null) {
                Intent.createChooser(sendIntent, chooserTitle)
            } else {
                Intent.createChooser(sendIntent, chooserTitle)
            }
            target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(target)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun shareText(context: Context, text: String, title: String = "Share") {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun printTicketOrReceiptPdf(
        context: Context,
        entry: ParkingEntry,
        settings: BusinessSettings,
        isReceipt: Boolean
    ) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val docName = if (isReceipt) "Receipt_${entry.receiptNo}" else "Ticket_${entry.ticketNo}"
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder("$docName.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(1)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                val pdf = PdfDocument()
                val pageInfo = PdfDocument.PageInfo.Builder(400, 620, 1).create()
                val page = pdf.startPage(pageInfo)
                val canvas = page.canvas
                val titlePaint = Paint().apply {
                    color = Color.parseColor("#0F172A")
                    textSize = 16f
                    isFakeBoldText = true
                }
                val bodyPaint = Paint().apply {
                    color = Color.parseColor("#334155")
                    textSize = 12f
                }
                val boldPaint = Paint().apply {
                    color = Color.parseColor("#0F172A")
                    textSize = 12f
                    isFakeBoldText = true
                }
                var y = 38f
                canvas.drawText(settings.businessName, 24f, y, titlePaint)
                y += 18f
                canvas.drawText(settings.address.take(45), 24f, y, bodyPaint)
                y += 24f
                canvas.drawText(if (isReceipt) "PAYMENT RECEIPT" else "PARKING ENTRY TICKET", 24f, y, boldPaint)
                y += 22f

                val lines = if (isReceipt) {
                    listOf(
                        "Receipt No: ${entry.receiptNo}",
                        "Ticket No: ${entry.ticketNo}",
                        "Driver: ${entry.driverName} (${entry.driverMobile})",
                        "Vehicle: ${entry.vehicleNumber.ifBlank { "Unregistered" }} (${entry.vehicleType})",
                        "Slot: ${entry.slotCode}",
                        "Entry: ${BillingEngine.formatDateTime(entry.entryTimestampMillis)}",
                        "Exit: ${BillingEngine.formatDateTime(entry.exitTimestampMillis)}",
                        "Duration: ${BillingEngine.formatDuration(entry.totalMinutes)} (${entry.billableHours}h)",
                        "Total Bill: ${settings.currencySymbol}${entry.billAmount}",
                        "Paid Amount: ${settings.currencySymbol}${entry.paidAmount} (${entry.paymentMethod})",
                        "Status: ${entry.paymentStatus}",
                        "Staff: ${entry.staffName}"
                    )
                } else {
                    listOf(
                        "Ticket No: ${entry.ticketNo}",
                        "Driver: ${entry.driverName}",
                        "Mobile: ${entry.driverMobile}",
                        "Vehicle: ${entry.vehicleNumber.ifBlank { "Unregistered" }}",
                        "Type: ${entry.vehicleType} • ${entry.parkingType}",
                        "Slot: ${entry.slotCode} (${entry.zoneName})",
                        "Entry: ${BillingEngine.formatDateTime(entry.entryTimestampMillis)}",
                        "Issued By: ${entry.staffName}"
                    )
                }
                lines.forEach { line ->
                    canvas.drawText(line, 24f, y, bodyPaint)
                    y += 20f
                }
                if (!isReceipt) {
                    y += 10f
                    val qrBmp = QrCodeGenerator.toBitmap("PKT:${entry.ticketNo}", 140)
                    canvas.drawBitmap(qrBmp, 130f, y, null)
                }
                pdf.finishPage(page)
                try {
                    FileOutputStream(destination?.fileDescriptor).use { out ->
                        pdf.writeTo(out)
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                } finally {
                    pdf.close()
                }
            }
        }
        printManager.print(docName, adapter, null)
    }
}
