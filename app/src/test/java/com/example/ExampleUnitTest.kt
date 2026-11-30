package com.example

import com.example.data.model.BusinessSettings
import com.example.data.model.ParkingEntry
import com.example.util.BillingEngine
import com.example.util.QrCodeGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun billingEngine_tenToTwelveWheeler_matchesHandwrittenCalendarSchedule() {
        val settings = BusinessSettings(taxPercent = 0)
        val entryTime = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 30, 11, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val entry = ParkingEntry(
            id = "e1",
            ticketNo = "PKG-2026-000001",
            vehicleType = "10-12 Wheeler",
            parkingType = "Daily Parking",
            entryTimestampMillis = entryTime
        )

        // Entry day (30/11/26): 00
        val sameDayExit = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 30, 23, 50, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val b0 = BillingEngine.calculate(entry, emptyList(), settings, customExitMillis = sameDayExit)
        assertEquals(0L, b0.finalAmount)

        // Day +1 (1/12/26): 100
        val day1Exit = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 1, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val b1 = BillingEngine.calculate(entry, emptyList(), settings, customExitMillis = day1Exit)
        assertEquals(100L, b1.finalAmount)
        assertEquals(0L, b1.overnightCharge)

        // Day +2 (2/12/26): 200
        val day2Exit = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 2, 14, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val b2 = BillingEngine.calculate(entry, emptyList(), settings, customExitMillis = day2Exit)
        assertEquals(200L, b2.finalAmount)

        // Day +3 (3/12/26): 300
        val day3Exit = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 3, 8, 15, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val b3 = BillingEngine.calculate(entry, emptyList(), settings, customExitMillis = day3Exit)
        assertEquals(300L, b3.finalAmount)
    }

    @Test
    fun qrCodeGenerator_preservesDarkModuleAndValidDimensions() {
        val matrix = QrCodeGenerator.buildMatrix("PKT:PKG-2026-000001")
        val n = matrix.size
        assertTrue(n == 25 || n == 29)
        // Dark module at (n - 8, 8) per ISO 18004 must always be true
        assertTrue(matrix[n - 8][8])
        // Top-left finder corners must be dark
        assertTrue(matrix[0][0])
        assertTrue(matrix[0][6])
        assertTrue(matrix[6][0])
        assertTrue(matrix[6][6])
    }
}
