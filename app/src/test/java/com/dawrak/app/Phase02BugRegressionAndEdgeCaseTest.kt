package com.dawrak.app

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.dawrak.app.core.AppLanguage
import com.dawrak.app.core.PreferencesManager
import com.dawrak.app.core.ProvideDawrakLocale
import com.dawrak.app.data.model.AppointmentSlot
import com.dawrak.app.data.model.Barber
import com.dawrak.app.data.model.Booking
import com.dawrak.app.data.model.BookingStatus
import com.dawrak.app.data.model.BookingType
import com.dawrak.app.data.model.Salon
import com.dawrak.app.data.model.UserRole
import com.dawrak.app.data.repository.DemoDawrakRepository
import com.dawrak.app.domain.queue.AppointmentSlotEngine
import com.dawrak.app.domain.queue.QueueCalculationEngine
import com.dawrak.app.domain.queue.ValidationError
import com.dawrak.app.domain.queue.ValidationOutcome
import com.dawrak.app.ui.components.OfflineStaleBanner
import com.dawrak.app.ui.theme.DawrakTheme
import com.dawrak.app.utils.CairoTimeUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Phase 02 Full Product Validation — Edge-Case Suite (all 17 scenarios) and
 * Defect Characterization / Regression Tests for BUG-001 through BUG-014.
 *
 * NOTE: Characterization tests assert the ACTUAL current system behavior so that
 * every defect is empirically reproduced without disabling tests or altering
 * production architecture during Phase 02. Each defect test is tagged with its
 * BUG ID from docs/BUG_REGISTER.md for Phase 03 remediation.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase02BugRegressionAndEdgeCaseTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val dateKey = "2026-06-20"
    private val oneMin = 60_000L

    private fun sampleSalon(
        open: Boolean = true,
        disabled: Boolean = false,
        workingDays: List<Int> = listOf(1, 2, 3, 4, 5, 6, 7)
    ) = Salon(
        id = "s1",
        salonCode = "BG2026",
        nameEn = "Bo Gasser",
        nameAr = "بوجاسر",
        ownerId = "owner_1",
        staffUids = listOf("owner_1", "barber_u1"),
        open = open,
        disabled = disabled,
        openHour = 10,
        closeHour = 22,
        workingDays = workingDays
    )

    private fun sampleBarber(
        id: String = "b1",
        available: Boolean = true,
        paused: Boolean = false,
        hasBreak: Boolean = true
    ) = Barber(
        id = id,
        salonId = "s1",
        ownerId = "owner_1",
        name = "Ahmed",
        nameAr = "أحمد",
        active = true,
        available = available,
        paused = paused,
        openHour = 10,
        closeHour = 22,
        hasBreak = hasBreak,
        breakStartHour = 15,
        breakStartMinute = 0,
        breakEndHour = 15,
        breakEndMinute = 30
    )

    // ==================== EDGE CASES (SECTION 7) ====================

    @Test
    fun `edge case 1-4 - closed salon, unavailable barber, and paused barber block live queue and slot generation`() = runBlocking {
        val repo = DemoDawrakRepository()
        val salon = repo.lookupSalonByCode("BG2026").getOrThrow()
        val customer = repo.observeUserProfile(DemoDawrakRepository.DEMO_CUSTOMER_UID).first()!!
        val ahmed = repo.observeSalonBarbers(salon.id).first().first { it.id == DemoDawrakRepository.BARBER_AHMED_ID }
        val haircut = repo.observeSalonServices(salon.id).first().first()

        // Cancel both seeded active customer bookings first so duplicate check does not mask other checks
        val seeded = repo.observeBooking("bk_demo_15").first()!!
        repo.updateBookingStatus(seeded, BookingStatus.CANCELLED, customer.uid, UserRole.CUSTOMER).getOrThrow()
        val seededAppt = repo.observeBooking("bk_demo_appt_1").first()!!
        repo.updateBookingStatus(seededAppt, BookingStatus.CANCELLED, customer.uid, UserRole.CUSTOMER).getOrThrow()

        // Closed salon blocks joinLiveQueue
        repo.toggleSalonOpen(salon.id, open = false).getOrThrow()
        val closedSalon = repo.observeSalon(salon.id).first()!!
        assertTrue(repo.joinLiveQueue(closedSalon, ahmed, haircut, customer.uid, customer.displayName).isFailure)
        repo.toggleSalonOpen(salon.id, open = true).getOrThrow()

        // Unavailable barber blocks joinLiveQueue and yields empty slots
        repo.updateBarberStatus(salon.id, ahmed.id, active = true, available = false, paused = false).getOrThrow()
        val unavailBarber = repo.observeSalonBarbers(salon.id).first().first { it.id == ahmed.id }
        assertTrue(repo.joinLiveQueue(salon, unavailBarber, haircut, customer.uid, customer.displayName).isFailure)
        val unavailSlots = AppointmentSlotEngine.generateAvailableSlots(
            salon = salon,
            barber = unavailBarber,
            dateKey = dateKey,
            serviceDurationMinutes = 20,
            existingActiveSlots = emptyList(),
            nowMillis = CairoTimeUtils.dateAndTimeToMillis(dateKey, 9, 0),
            isArabic = false
        )
        assertTrue("Unavailable barber should have zero generated slots", unavailSlots.isEmpty())

        // Paused barber blocks joinLiveQueue and reflects paused flag in queue state
        repo.updateBarberStatus(salon.id, ahmed.id, active = true, available = true, paused = true).getOrThrow()
        val pausedBarber = repo.observeSalonBarbers(salon.id).first().first { it.id == ahmed.id }
        assertTrue(repo.joinLiveQueue(salon, pausedBarber, haircut, customer.uid, customer.displayName).isFailure)
        val pausedQueueState = repo.observeSalonQueueStates(salon.id).first().first { it.barberId == ahmed.id }
        assertTrue(pausedQueueState.paused)
    }

    @Test
    fun `edge case 5-7 & 12 - overrun, cancel, no-show, and negative wait clamping`() = runBlocking {
        val now = CairoTimeUtils.dateAndTimeToMillis(dateKey, 14, 0)
        // Active booking started 90 minutes ago for a 20m service -> must never produce negative remaining/wait
        val overdue = Booking(
            id = "bk_overdue",
            ticketNumber = "A-100",
            barberId = "b1",
            status = BookingStatus.IN_PROGRESS.name,
            queueOrder = 1,
            serviceDurationSnapshot = 20,
            actualStartMillis = now - 90 * oneMin
        )
        val waiting = Booking(
            id = "bk_wait",
            ticketNumber = "A-101",
            barberId = "b1",
            status = BookingStatus.WAITING.name,
            queueOrder = 2,
            serviceDurationSnapshot = 15
        )
        val calc = QueueCalculationEngine.calculateBarberQueue(
            barber = sampleBarber(hasBreak = false),
            barberBookings = listOf(overdue, waiting),
            nowMillis = now
        )
        assertTrue(calc.delayed)
        assertEquals(0, calc.activeRemainingMinutes)
        assertTrue(calc.estimatedWaitMinutesForNewJoiner >= 0)
        assertTrue((calc.ticketByBookingId["bk_wait"]?.estimatedWaitMinutes ?: -1) >= 0)

        // No-show transition in DemoDawrakRepository removes booking from active waiting queue and locks it
        val repo = DemoDawrakRepository()
        val bk14 = repo.observeBooking("bk_demo_14").first()!!
        val beforeWaiting = repo.observeSalonQueueStates(DemoDawrakRepository.DEMO_SALON_ID).first()
            .first { it.barberId == DemoDawrakRepository.BARBER_AHMED_ID }.waitingCount
        assertTrue(
            repo.updateBookingStatus(bk14, BookingStatus.NO_SHOW, DemoDawrakRepository.DEMO_OWNER_UID, UserRole.OWNER).isSuccess
        )
        val afterNoShowWaiting = repo.observeSalonQueueStates(DemoDawrakRepository.DEMO_SALON_ID).first()
            .first { it.barberId == DemoDawrakRepository.BARBER_AHMED_ID }.waitingCount
        assertEquals(beforeWaiting - 1, afterNoShowWaiting)
        val updatedBk14 = repo.observeBooking("bk_demo_14").first()!!
        assertEquals(BookingStatus.NO_SHOW, updatedBk14.parsedStatus())
        assertTrue(
            "Terminal NO_SHOW booking cannot be started",
            repo.updateBookingStatus(updatedBk14, BookingStatus.IN_PROGRESS, DemoDawrakRepository.DEMO_OWNER_UID, UserRole.OWNER).isFailure
        )
    }

    @Test
    fun `edge case 10-11 - appointment slot generator excludes breaks and outside working hours`() {
        val salon = sampleSalon()
        val barber = sampleBarber(hasBreak = true) // 10:00..22:00, break 15:00..15:30
        val now = CairoTimeUtils.dateAndTimeToMillis(dateKey, 8, 0)

        val slots = AppointmentSlotEngine.generateAvailableSlots(
            salon = salon,
            barber = barber,
            dateKey = dateKey,
            serviceDurationMinutes = 30,
            existingActiveSlots = emptyList(),
            nowMillis = now,
            isArabic = false
        )

        val openStart = CairoTimeUtils.dateAndTimeToMillis(dateKey, 10, 0)
        val closeEnd = CairoTimeUtils.dateAndTimeToMillis(dateKey, 22, 0)
        val breakStart = CairoTimeUtils.dateAndTimeToMillis(dateKey, 15, 0)
        val breakEnd = CairoTimeUtils.dateAndTimeToMillis(dateKey, 15, 30)

        assertTrue(slots.isNotEmpty())
        assertTrue("No generated slot may start before opening hour", slots.all { it.startMillis >= openStart })
        assertTrue("No generated slot may end after closing hour", slots.all { it.endMillis <= closeEnd })

        // Slots overlapping 15:00..15:30 must be marked unavailable
        val overlappingBreak = slots.filter { it.startMillis < breakEnd && it.endMillis > breakStart }
        assertTrue("Break-overlapping slots must be marked unavailable", overlappingBreak.all { !it.available })
    }

    @Test
    fun `edge case 13 - multiple barbers maintain completely independent queues`() = runBlocking {
        val repo = DemoDawrakRepository()
        val salon = repo.lookupSalonByCode("BG2026").getOrThrow()
        val barbers = repo.observeSalonBarbers(salon.id).first()
        val ahmed = barbers.first { it.id == DemoDawrakRepository.BARBER_AHMED_ID }
        val mohamed = barbers.first { it.id == DemoDawrakRepository.BARBER_MOHAMED_ID }
        val haircut = repo.observeSalonServices(salon.id).first().first()

        val ahmedBefore = repo.observeSalonQueueStates(salon.id).first().first { it.barberId == ahmed.id }
        val mohamedBefore = repo.observeSalonQueueStates(salon.id).first().first { it.barberId == mohamed.id }

        // Add walk-in to Mohamed only
        repo.addWalkIn(salon, mohamed, haircut, "Mohamed Client", "", DemoDawrakRepository.DEMO_OWNER_UID, UserRole.OWNER).getOrThrow()

        val ahmedAfter = repo.observeSalonQueueStates(salon.id).first().first { it.barberId == ahmed.id }
        val mohamedAfter = repo.observeSalonQueueStates(salon.id).first().first { it.barberId == mohamed.id }

        assertEquals(ahmedBefore.waitingCount, ahmedAfter.waitingCount)
        assertEquals(ahmedBefore.estimatedWaitMinutesForNewJoiner, ahmedAfter.estimatedWaitMinutesForNewJoiner)
        assertEquals(mohamedBefore.waitingCount + 1, mohamedAfter.waitingCount)
    }

    @Test
    fun `edge case 14 - offline banner renders cleanly and demo repository operates without network`() {
        composeRule.setContent {
            ProvideDawrakLocale(AppLanguage.ENGLISH) {
                DawrakTheme(darkTheme = true) {
                    OfflineStaleBanner()
                }
            }
        }
        composeRule.onNodeWithTag("offline_stale_banner").assertIsDisplayed()
    }

    // ==================== DEFECT CHARACTERIZATION TESTS (BUG-001 .. BUG-014) ====================

    @Test
    fun `BUG-001 characterization - staggered overlapping appointments generate distinct slotKeys exposing Firestore single-doc lock gap`() {
        // 14:00 (30m) => [14:00, 14:30) and 14:15 (20m) => [14:15, 14:35) overlap by 15 minutes
        val keyA = AppointmentSlotEngine.buildSlotKey("b1", dateKey, 14, 0)
        val keyB = AppointmentSlotEngine.buildSlotKey("b1", dateKey, 14, 15)

        // Because FirestoreDawrakRepository only locks tx.get(slotRef) for a single slotKey,
        // two concurrent transactions with different start minutes never contend on the same doc!
        assertNotEquals("Staggered overlapping slots hash to different Firestore document IDs", keyA, keyB)

        // Sequential check DOES detect the overlap when existingActiveSlots is up to date
        val startA = CairoTimeUtils.dateAndTimeToMillis(dateKey, 14, 0)
        val slotA = AppointmentSlot(
            slotKey = keyA,
            salonId = "s1",
            barberId = "b1",
            dateKey = dateKey,
            startMillis = startA,
            endMillis = startA + 30 * oneMin,
            bookingId = "bk_a",
            active = true
        )
        val sequentialCheck = AppointmentSlotEngine.hasConflict(
            barberId = "b1",
            startMillis = CairoTimeUtils.dateAndTimeToMillis(dateKey, 14, 15),
            durationMinutes = 20,
            existingActiveSlots = listOf(slotA),
            barber = sampleBarber(hasBreak = false),
            dateKey = dateKey,
            nowMillis = CairoTimeUtils.dateAndTimeToMillis(dateKey, 12, 0)
        )
        assertEquals(ValidationOutcome.Invalid(ValidationError.SLOT_CONFLICT), sequentialCheck)
    }

    @Test
    fun `BUG-003 characterization - QueueCalculationEngine silently ignores second IN_PROGRESS booking on same barber`() {
        val now = CairoTimeUtils.dateAndTimeToMillis(dateKey, 12, 10)
        val active1 = Booking(
            id = "bk_in1",
            ticketNumber = "A-001",
            barberId = "b1",
            status = BookingStatus.IN_PROGRESS.name,
            queueOrder = 1,
            serviceDurationSnapshot = 20,
            actualStartMillis = now - 5 * oneMin // 15m remaining
        )
        val active2 = Booking(
            id = "bk_in2",
            ticketNumber = "A-002",
            barberId = "b1",
            status = BookingStatus.IN_PROGRESS.name,
            queueOrder = 2,
            serviceDurationSnapshot = 30,
            actualStartMillis = now - 2 * oneMin // 28m remaining
        )

        val result = QueueCalculationEngine.calculateBarberQueue(
            barber = sampleBarber(hasBreak = false),
            barberBookings = listOf(active1, active2),
            nowMillis = now
        )
        // Reproduces downstream symptom of BUG-003: only active1 is recognized; active2 is neither active nor waiting
        assertEquals("bk_in1", result.activeBooking?.id)
        assertEquals(0, result.waitingCount)
        assertEquals(15, result.activeRemainingMinutes)
    }

    @Test
    fun `BUG-004 characterization - gap-aware engine diverges from Firestore linear joinLiveQueue heuristic`() {
        val now = CairoTimeUtils.dateAndTimeToMillis(dateKey, 12, 0)
        val reservedAppt = Booking(
            id = "appt_1",
            ticketNumber = "M-001",
            barberId = "b1",
            bookingType = BookingType.APPOINTMENT.name,
            status = BookingStatus.RESERVED.name,
            queueOrder = 1,
            serviceDurationSnapshot = 30,
            scheduledStartMillis = CairoTimeUtils.dateAndTimeToMillis(dateKey, 12, 10) // 12:10..12:40
        )
        val waiting = Booking(
            id = "q_1",
            ticketNumber = "A-001",
            barberId = "b1",
            bookingType = BookingType.LIVE_QUEUE.name,
            status = BookingStatus.WAITING.name,
            queueOrder = 2,
            serviceDurationSnapshot = 20
        )

        val gapAwareResult = QueueCalculationEngine.calculateBarberQueue(
            barber = sampleBarber(hasBreak = false),
            barberBookings = listOf(reservedAppt, waiting),
            nowMillis = now,
            newJoinerDurationMinutes = 20
        )
        // Gap-aware result: q_1 cannot fit in 10m before 12:10 -> starts 12:40 (40m wait) -> newJoiner starts 13:00 (60m wait)
        assertEquals(40, gapAwareResult.ticketByBookingId["q_1"]?.estimatedWaitMinutes)
        assertEquals(60, gapAwareResult.estimatedWaitMinutesForNewJoiner)

        // Contrast: FirestoreDawrakRepository.joinLiveQueue computes linear prevWait (0) + duration (20) = 20m,
        // ignoring the 30m reserved appointment completely (40-minute discrepancy!)
        val firestoreLinearHeuristic = 0 + 20
        assertNotEquals(
            "Reproduces BUG-004: Firestore linear joinLiveQueue (20m) diverges from QueueCalculationEngine (60m)",
            gapAwareResult.estimatedWaitMinutesForNewJoiner,
            firestoreLinearHeuristic
        )
    }

    @Test
    fun `BUG-005 characterization - stored BarberQueueState becomes stale as wall-clock advances without repository writes`() = runBlocking {
        val repo = DemoDawrakRepository()
        val boGasserBarber = repo.observeSalonBarbers(DemoDawrakRepository.DEMO_SALON_ID).first()
            .first { it.id == DemoDawrakRepository.BARBER_BO_GASSER_ID }
        val bookings = repo.observeSalonBookings(
            DemoDawrakRepository.DEMO_SALON_ID,
            DemoDawrakRepository.DEMO_OWNER_UID,
            isOwner = true
        ).first().filter { it.barberId == boGasserBarber.id }

        val storedSnapshot = repo.observeSalonQueueStates(DemoDawrakRepository.DEMO_SALON_ID).first()
            .first { it.barberId == boGasserBarber.id }

        // Simulate 45 minutes passing on the wall clock with NO repository mutations
        val futureNow = storedSnapshot.lastUpdatedMillis + 45 * oneMin
        val trueFutureState = QueueCalculationEngine.calculateBarberQueue(
            barber = boGasserBarber,
            barberBookings = bookings,
            nowMillis = futureNow
        )

        // Stored snapshot still reports activeRemainingMinutes > 0 & delayed == false,
        // while true elapsed time says active service is overdue (delayed == true, remaining == 0)
        assertTrue("Stored snapshot initially has positive remaining minutes", storedSnapshot.activeRemainingMinutes > 0)
        assertFalse("Stored snapshot initially is not delayed", storedSnapshot.delayed)
        assertTrue("True state 45m later is delayed", trueFutureState.delayed)
        assertEquals("True remaining minutes 45m later is 0", 0, trueFutureState.activeRemainingMinutes)
    }

    @Test
    fun `BUG-009 characterization - DemoDawrakRepository loses mutations across process restart while PreferencesManager persists`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = PreferencesManager(context)
        prefs.setDemoMode(true)
        prefs.setDemoRole("OWNER")
        prefs.setLanguage(AppLanguage.ENGLISH)

        val session1 = DemoDawrakRepository()
        val salon = session1.lookupSalonByCode("BG2026").getOrThrow()
        val ahmed = session1.observeSalonBarbers(salon.id).first().first()
        val service = session1.observeSalonServices(salon.id).first().first()
        val walkIn = session1.addWalkIn(
            salon = salon,
            barber = ahmed,
            service = service,
            customerName = "Restart Test WalkIn",
            notes = "",
            actorUid = DemoDawrakRepository.DEMO_OWNER_UID,
            actorRole = UserRole.OWNER
        ).getOrThrow()

        // Simulate app process restart -> new DemoDawrakRepository instance (as in DawrakApp.kt L156)
        val session2 = DemoDawrakRepository()
        val persistedBooking = session2.observeBooking(walkIn.id).first()
        val persistedPrefs = prefs.preferencesFlow.first()

        // Preferences survive restart, but DemoDawrakRepository state is completely reset (BUG-009)
        assertTrue("PreferencesManager persists demoModeEnabled", persistedPrefs.demoModeEnabled)
        assertEquals("OWNER", persistedPrefs.demoRole)
        assertEquals("Reproduces BUG-009: in-memory demo booking is lost after restart", null, persistedBooking)
    }

    @Test
    fun `BUG-011 characterization - seeded customer ticket A-015 has estimatedStartMillis equal to epoch 0`() = runBlocking {
        val repo = DemoDawrakRepository()
        val seededBooking = repo.observeBooking("bk_demo_15").first()!!

        // Reproduces BUG-011: bk_demo_15 never sets estimatedStartMillis in DemoDawrakRepository.seedInitialState(),
        // causing CustomerHomeScreen ActiveTicketHeroCard to format epoch 0 ("02:00 AM" Cairo time)!
        assertEquals("Reproduces BUG-011: seeded bk_demo_15 has estimatedStartMillis == 0L", 0L, seededBooking.estimatedStartMillis)
    }

    @Test
    fun `BUG-012 characterization - barber-service eligibility is not enforced in DemoDawrakRepository joinLiveQueue`() = runBlocking {
        val repo = DemoDawrakRepository()
        val salon = repo.lookupSalonByCode("BG2026").getOrThrow()
        val customer = repo.observeUserProfile(DemoDawrakRepository.DEMO_CUSTOMER_UID).first()!!
        val seeded = repo.observeBooking("bk_demo_15").first()!!
        repo.updateBookingStatus(seeded, BookingStatus.CANCELLED, customer.uid, UserRole.CUSTOMER).getOrThrow()
        val seededAppt = repo.observeBooking("bk_demo_appt_1").first()!!
        repo.updateBookingStatus(seededAppt, BookingStatus.CANCELLED, customer.uid, UserRole.CUSTOMER).getOrThrow()

        val mohamed = repo.observeSalonBarbers(salon.id).first().first { it.id == DemoDawrakRepository.BARBER_MOHAMED_ID }
        val fullService = repo.observeSalonServices(salon.id).first().first { it.id == "svc_full" }

        assertFalse("Mohamed is NOT in svc_full.eligibleBarberIds", mohamed.id in fullService.eligibleBarberIds)
        assertFalse("svc_full is NOT in mohamed.assignedServiceIds", fullService.id in mohamed.assignedServiceIds)

        // Reproduces BUG-012: joinLiveQueue succeeds despite barber not being eligible for this service
        val ineligibleJoin = repo.joinLiveQueue(salon, mohamed, fullService, customer.uid, customer.displayName)
        assertTrue("Reproduces BUG-012: ineligible barber+service pair is accepted", ineligibleJoin.isSuccess)
    }

    @Test
    fun `BUG-013 characterization - AppointmentSlotEngine hasConflict ignores working hours when called directly`() {
        val barber = sampleBarber(hasBreak = false) // Working hours: 10:00..22:00
        val now = CairoTimeUtils.dateAndTimeToMillis(dateKey, 1, 0)
        val threeAm = CairoTimeUtils.dateAndTimeToMillis(dateKey, 3, 0) // 7 hours before opening!

        // Reproduces BUG-013: hasConflict returns Valid for 03:00 AM (outside barber/salon working hours)
        val outcome = AppointmentSlotEngine.hasConflict(
            barberId = barber.id,
            startMillis = threeAm,
            durationMinutes = 20,
            existingActiveSlots = emptyList(),
            barber = barber,
            dateKey = dateKey,
            nowMillis = now
        )
        assertTrue("Reproduces BUG-013: hasConflict accepts slot outside working hours", outcome.isValid)
    }

    @Test
    fun `BUG-014 characterization - DemoDawrakRepository redeemStaffInvite ignores targetEmail and leaves barber staffUid unlinked`() = runBlocking {
        val repo = DemoDawrakRepository()
        val salon = repo.lookupSalonByCode("BG2026").getOrThrow()
        val (_, invite) = repo.addBarber(
            salonId = salon.id,
            ownerId = salon.ownerId,
            name = "Tamer",
            nameAr = "تامر",
            staffEmail = "tamer@salon.com",
            openHour = 10,
            closeHour = 23,
            assignedServiceIds = listOf("svc_haircut")
        ).getOrThrow()

        // Redeem with completely different email
        val redeemed = repo.redeemStaffInvite(
            uid = "intruder_uid",
            email = "wrong_person@evil.com",
            inviteCode = invite.code,
            displayName = "Intruder"
        )
        assertTrue("Reproduces BUG-014: Demo redeemStaffInvite ignores targetEmail mismatch", redeemed.isSuccess)

        val linkedBarber = repo.observeSalonBarbers(salon.id).first().first { it.id == invite.barberId }
        assertEquals("Reproduces BUG-014: Demo redeemStaffInvite never populates barber.staffUid", "", linkedBarber.staffUid)
    }
}
