package com.dawrak.app

import com.dawrak.app.data.model.AppointmentSlot
import com.dawrak.app.data.model.Barber
import com.dawrak.app.data.model.Booking
import com.dawrak.app.data.model.BookingStatus
import com.dawrak.app.data.model.Salon
import com.dawrak.app.data.model.UserProfile
import com.dawrak.app.data.model.UserRole
import com.dawrak.app.domain.queue.AppointmentSlotEngine
import com.dawrak.app.domain.queue.BookingStateMachine
import com.dawrak.app.domain.queue.ValidationError
import com.dawrak.app.domain.queue.ValidationOutcome
import com.dawrak.app.utils.CairoTimeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BookingAndSlotValidationTest {

    private val dateKey = "2026-06-20"
    private val oneMin = 60_000L

    private val openSalon = Salon(
        id = "salon_1",
        salonCode = "BG2026",
        nameEn = "Bo Gasser",
        nameAr = "بوجاسر",
        ownerId = "owner_1",
        staffUids = listOf("owner_1", "barber_u1"),
        open = true,
        disabled = false,
        openHour = 10,
        closeHour = 22,
        workingDays = listOf(1, 2, 3, 4, 5, 6, 7)
    )

    private val activeBarber = Barber(
        id = "b_1",
        salonId = "salon_1",
        ownerId = "owner_1",
        name = "Ahmed",
        nameAr = "أحمد",
        staffUid = "barber_u1",
        active = true,
        available = true,
        paused = false,
        openHour = 10,
        closeHour = 22,
        hasBreak = true,
        breakStartHour = 15,
        breakStartMinute = 0,
        breakEndHour = 15,
        breakEndMinute = 30
    )

    @Test
    fun `salon code normalization and format validation`() {
        assertEquals("BG2026", BookingStateMachine.normalizeSalonCode("  dawrak:bg2026  "))
        assertTrue(BookingStateMachine.isValidSalonCodeFormat("BG2026"))
        assertTrue(BookingStateMachine.isValidSalonCodeFormat("DAWRAK:K7M4P9"))
        assertFalse(BookingStateMachine.isValidSalonCodeFormat("12"))
        assertFalse(BookingStateMachine.isValidSalonCodeFormat("BG-2026!"))
    }

    @Test
    fun `terminal booking states cannot transition further`() {
        val terminals = listOf(
            BookingStatus.COMPLETED,
            BookingStatus.CANCELLED,
            BookingStatus.SKIPPED,
            BookingStatus.NO_SHOW
        )
        terminals.forEach { from ->
            BookingStatus.entries.forEach { to ->
                assertFalse("Terminal $from should never transition to $to", BookingStateMachine.canTransition(from, to))
            }
        }
        assertTrue(BookingStateMachine.canTransition(BookingStatus.WAITING, BookingStatus.IN_PROGRESS))
        assertTrue(BookingStateMachine.canTransition(BookingStatus.IN_PROGRESS, BookingStatus.COMPLETED))
    }

    @Test
    fun `prevents barber from serving two customers simultaneously`() {
        val inProgress = Booking(id = "bk1", barberId = "b_1", status = BookingStatus.IN_PROGRESS.name)
        val waiting = Booking(id = "bk2", barberId = "b_1", status = BookingStatus.WAITING.name)

        val outcome = BookingStateMachine.validateStatusTransition(
            targetBooking = waiting,
            newStatus = BookingStatus.IN_PROGRESS,
            barberCurrentBookings = listOf(inProgress, waiting)
        )
        assertEquals(ValidationOutcome.Invalid(ValidationError.BARBER_ALREADY_IN_SERVICE), outcome)
    }

    @Test
    fun `join live queue blocks closed salon, paused barber, and duplicate active booking`() {
        val closedOutcome = BookingStateMachine.validateJoinLiveQueue(
            salon = openSalon.copy(open = false),
            barber = activeBarber,
            customerId = "cust_1",
            existingCustomerBookingsAtSalon = emptyList()
        )
        assertEquals(ValidationOutcome.Invalid(ValidationError.SALON_CLOSED), closedOutcome)

        val pausedOutcome = BookingStateMachine.validateJoinLiveQueue(
            salon = openSalon,
            barber = activeBarber.copy(paused = true),
            customerId = "cust_1",
            existingCustomerBookingsAtSalon = emptyList()
        )
        assertEquals(ValidationOutcome.Invalid(ValidationError.BARBER_UNAVAILABLE), pausedOutcome)

        val existing = Booking(id = "bk_dup", salonId = openSalon.id, customerId = "cust_1", status = BookingStatus.WAITING.name)
        val dupOutcome = BookingStateMachine.validateJoinLiveQueue(
            salon = openSalon,
            barber = activeBarber,
            customerId = "cust_1",
            existingCustomerBookingsAtSalon = listOf(existing)
        )
        assertEquals(ValidationOutcome.Invalid(ValidationError.DUPLICATE_ACTIVE_BOOKING), dupOutcome)
    }

    @Test
    fun `appointment slot engine rejects past times, breaks, and overlapping bookings`() {
        val now = CairoTimeUtils.dateAndTimeToMillis(dateKey, 12, 0)
        val existingStart = CairoTimeUtils.dateAndTimeToMillis(dateKey, 14, 0)
        val existingSlot = AppointmentSlot(
            slotKey = "b_1_${dateKey}_840",
            salonId = openSalon.id,
            barberId = activeBarber.id,
            dateKey = dateKey,
            startMillis = existingStart,
            endMillis = existingStart + 30 * oneMin,
            bookingId = "bk_exist",
            active = true
        )

        // Past rejection
        val pastOutcome = AppointmentSlotEngine.hasConflict(
            barberId = activeBarber.id,
            startMillis = now - 10 * oneMin,
            durationMinutes = 20,
            existingActiveSlots = listOf(existingSlot),
            barber = activeBarber,
            dateKey = dateKey,
            nowMillis = now
        )
        assertEquals(ValidationOutcome.Invalid(ValidationError.PAST_APPOINTMENT), pastOutcome)

        // Overlap rejection (14:15..14:35 overlaps 14:00..14:30)
        val overlapOutcome = AppointmentSlotEngine.hasConflict(
            barberId = activeBarber.id,
            startMillis = CairoTimeUtils.dateAndTimeToMillis(dateKey, 14, 15),
            durationMinutes = 20,
            existingActiveSlots = listOf(existingSlot),
            barber = activeBarber,
            dateKey = dateKey,
            nowMillis = now
        )
        assertEquals(ValidationOutcome.Invalid(ValidationError.SLOT_CONFLICT), overlapOutcome)

        // Break overlap rejection (15:00..15:30)
        val breakOutcome = AppointmentSlotEngine.hasConflict(
            barberId = activeBarber.id,
            startMillis = CairoTimeUtils.dateAndTimeToMillis(dateKey, 14, 50),
            durationMinutes = 20,
            existingActiveSlots = listOf(existingSlot),
            barber = activeBarber,
            dateKey = dateKey,
            nowMillis = now
        )
        assertEquals(ValidationOutcome.Invalid(ValidationError.SLOT_CONFLICT), breakOutcome)

        // Clean slot succeeds (16:00..16:20)
        val cleanOutcome = AppointmentSlotEngine.hasConflict(
            barberId = activeBarber.id,
            startMillis = CairoTimeUtils.dateAndTimeToMillis(dateKey, 16, 0),
            durationMinutes = 20,
            existingActiveSlots = listOf(existingSlot),
            barber = activeBarber,
            dateKey = dateKey,
            nowMillis = now
        )
        assertTrue(cleanOutcome.isValid)
    }

    @Test
    fun `rbac denies customer from managing salon or barber queues`() {
        val customer = UserProfile(uid = "cust_1", role = UserRole.CUSTOMER.name)
        val owner = UserProfile(uid = "owner_1", role = UserRole.OWNER.name, managedSalonId = openSalon.id)
        val barberUser = UserProfile(uid = "barber_u1", role = UserRole.BARBER.name, managedSalonId = openSalon.id, linkedBarberId = activeBarber.id)

        assertFalse(BookingStateMachine.canManageSalon(customer, openSalon))
        assertFalse(BookingStateMachine.canManageBarberQueue(customer, openSalon, activeBarber))
        assertTrue(BookingStateMachine.canManageSalon(owner, openSalon))
        assertTrue(BookingStateMachine.canManageBarberQueue(barberUser, openSalon, activeBarber))
    }
}
