package com.dawrak.app

import com.dawrak.app.data.model.Barber
import com.dawrak.app.data.model.Booking
import com.dawrak.app.data.model.BookingSource
import com.dawrak.app.data.model.BookingStatus
import com.dawrak.app.data.model.BookingType
import com.dawrak.app.domain.queue.QueueCalculationEngine
import com.dawrak.app.utils.CairoTimeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QueueCalculationEngineTest {

    private val dateKey = "2026-06-15"
    private val oneMin = 60_000L

    private fun testBarber(id: String = "b1", hasBreak: Boolean = false) = Barber(
        id = id,
        salonId = "s1",
        ownerId = "owner1",
        name = "Bo Gasser",
        nameAr = "بوجاسر",
        openHour = 10,
        closeHour = 23,
        hasBreak = hasBreak,
        breakStartHour = 15,
        breakStartMinute = 0,
        breakEndHour = 15,
        breakEndMinute = 30
    )

    @Test
    fun `empty queue returns zero wait and zero waiting customers`() {
        val now = CairoTimeUtils.dateAndTimeToMillis(dateKey, 12, 0)
        val result = QueueCalculationEngine.calculateBarberQueue(
            barber = testBarber(),
            barberBookings = emptyList(),
            nowMillis = now,
            newJoinerDurationMinutes = 20
        )
        assertEquals(0, result.waitingCount)
        assertEquals(0, result.activeRemainingMinutes)
        assertEquals(0, result.estimatedWaitMinutesForNewJoiner)
        assertEquals(now, result.expectedStartMillisForNewJoiner)
        assertFalse(result.delayed)
    }

    @Test
    fun `active service plus waiting queue sums remaining and queued durations accurately`() {
        // Scenario: Active service has 10m remaining; 3 waiting customers (20m, 30m, 20m) => new joiner waits 80m
        val now = CairoTimeUtils.dateAndTimeToMillis(dateKey, 12, 10)
        val bookings = listOf(
            Booking(
                id = "bk1",
                ticketNumber = "A-001",
                barberId = "b1",
                status = BookingStatus.IN_PROGRESS.name,
                bookingType = BookingType.LIVE_QUEUE.name,
                queueOrder = 1,
                serviceDurationSnapshot = 20,
                actualStartMillis = now - 10 * oneMin // 10 min remaining
            ),
            Booking(
                id = "bk2",
                ticketNumber = "A-002",
                barberId = "b1",
                status = BookingStatus.WAITING.name,
                bookingType = BookingType.LIVE_QUEUE.name,
                queueOrder = 2,
                serviceDurationSnapshot = 20
            ),
            Booking(
                id = "bk3",
                ticketNumber = "A-003",
                barberId = "b1",
                status = BookingStatus.CHECKED_IN.name,
                bookingType = BookingType.WALK_IN.name,
                bookingSource = BookingSource.WALK_IN.name,
                queueOrder = 3,
                serviceDurationSnapshot = 30
            ),
            Booking(
                id = "bk4",
                ticketNumber = "A-004",
                barberId = "b1",
                status = BookingStatus.WAITING.name,
                bookingType = BookingType.LIVE_QUEUE.name,
                queueOrder = 4,
                serviceDurationSnapshot = 20
            )
        )

        val result = QueueCalculationEngine.calculateBarberQueue(
            barber = testBarber(),
            barberBookings = bookings,
            nowMillis = now,
            newJoinerDurationMinutes = 20
        )

        assertEquals(10, result.activeRemainingMinutes)
        assertEquals(3, result.waitingCount)
        assertEquals(10, result.ticketByBookingId["bk2"]?.estimatedWaitMinutes)
        assertEquals(1, result.ticketByBookingId["bk2"]?.customersAhead)
        assertEquals(30, result.ticketByBookingId["bk3"]?.estimatedWaitMinutes)
        assertEquals(2, result.ticketByBookingId["bk3"]?.customersAhead)
        assertEquals(60, result.ticketByBookingId["bk4"]?.estimatedWaitMinutes)
        assertEquals(3, result.ticketByBookingId["bk4"]?.customersAhead)
        assertEquals(80, result.estimatedWaitMinutesForNewJoiner)
        assertFalse(result.delayed)
    }

    @Test
    fun `active service overrun sets delayed flag and clamps remaining minutes to zero`() {
        val now = CairoTimeUtils.dateAndTimeToMillis(dateKey, 12, 35)
        val bookings = listOf(
            Booking(
                id = "bk_over",
                ticketNumber = "A-010",
                barberId = "b1",
                status = BookingStatus.IN_PROGRESS.name,
                queueOrder = 1,
                serviceDurationSnapshot = 20,
                actualStartMillis = now - 35 * oneMin // 15 min overdue
            ),
            Booking(
                id = "bk_next",
                ticketNumber = "A-011",
                barberId = "b1",
                status = BookingStatus.WAITING.name,
                queueOrder = 2,
                serviceDurationSnapshot = 25
            )
        )

        val result = QueueCalculationEngine.calculateBarberQueue(
            barber = testBarber(),
            barberBookings = bookings,
            nowMillis = now,
            newJoinerDurationMinutes = 20
        )

        assertTrue(result.delayed)
        assertEquals(0, result.activeRemainingMinutes)
        assertEquals(0, result.ticketByBookingId["bk_next"]?.estimatedWaitMinutes)
        assertEquals(25, result.estimatedWaitMinutesForNewJoiner)
    }

    @Test
    fun `reserved fixed appointment blocks overlap and shifts waiting customer after appointment`() {
        // Now is 12:00. A fixed appointment is reserved for 12:15 - 12:45 (30m).
        // A waiting customer needs 20m: cannot fit in 12:00..12:15 (only 15m gap), so must start at 12:45 (45m wait).
        val now = CairoTimeUtils.dateAndTimeToMillis(dateKey, 12, 0)
        val apptStart = CairoTimeUtils.dateAndTimeToMillis(dateKey, 12, 15)
        val bookings = listOf(
            Booking(
                id = "appt1",
                ticketNumber = "M-001",
                barberId = "b1",
                bookingType = BookingType.APPOINTMENT.name,
                status = BookingStatus.RESERVED.name,
                queueOrder = 1,
                serviceDurationSnapshot = 30,
                scheduledStartMillis = apptStart
            ),
            Booking(
                id = "q1",
                ticketNumber = "A-002",
                barberId = "b1",
                bookingType = BookingType.LIVE_QUEUE.name,
                status = BookingStatus.WAITING.name,
                queueOrder = 2,
                serviceDurationSnapshot = 20
            )
        )

        val result = QueueCalculationEngine.calculateBarberQueue(
            barber = testBarber(),
            barberBookings = bookings,
            nowMillis = now,
            newJoinerDurationMinutes = 15
        )

        assertEquals(45, result.ticketByBookingId["q1"]?.estimatedWaitMinutes)
        assertEquals(CairoTimeUtils.dateAndTimeToMillis(dateKey, 12, 45), result.ticketByBookingId["q1"]?.estimatedStartMillis)
        assertEquals(65, result.estimatedWaitMinutesForNewJoiner)
    }

    @Test
    fun `barber break window shifts live queue beyond break`() {
        // Barber has break 15:00 - 15:30. Now is 14:50. Waiting customer needs 20m -> cannot fit before 15:00 -> starts 15:30 (40m wait).
        val now = CairoTimeUtils.dateAndTimeToMillis(dateKey, 14, 50)
        val bookings = listOf(
            Booking(
                id = "q_brk",
                ticketNumber = "A-020",
                barberId = "b1",
                status = BookingStatus.WAITING.name,
                queueOrder = 1,
                serviceDurationSnapshot = 20
            )
        )

        val result = QueueCalculationEngine.calculateBarberQueue(
            barber = testBarber(hasBreak = true),
            barberBookings = bookings,
            nowMillis = now,
            newJoinerDurationMinutes = 15
        )

        assertEquals(40, result.ticketByBookingId["q_brk"]?.estimatedWaitMinutes)
        assertEquals(CairoTimeUtils.dateAndTimeToMillis(dateKey, 15, 30), result.ticketByBookingId["q_brk"]?.estimatedStartMillis)
    }
}
