package com.dawrak.app

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import com.dawrak.app.data.model.BookingStatus
import com.dawrak.app.data.model.UserRole
import com.dawrak.app.data.repository.DemoDawrakRepository
import com.example.R
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DawrakRobolectricTest {

    @Test
    fun `arabic and english localized resources load properly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val arConfig = Configuration(context.resources.configuration).apply {
            setLocale(Locale("ar"))
        }
        val arRes = context.createConfigurationContext(arConfig).resources
        assertEquals("اعرف دورك قبل ما تنزل من البيت", arRes.getString(R.string.brand_tagline))

        val enConfig = Configuration(context.resources.configuration).apply {
            setLocale(Locale("en"))
        }
        val enRes = context.createConfigurationContext(enConfig).resources
        assertEquals("Know your turn before leaving home", enRes.getString(R.string.brand_tagline))
    }

    @Test
    fun `demo repository end to end walk-in and status lifecycle recalculates live queue`() = runBlocking {
        val repo = DemoDawrakRepository()
        val salon = repo.lookupSalonByCode("BG2026").getOrThrow()
        assertEquals("Bo Gasser Barber", salon.nameEn)
        assertEquals("بوجاسر", salon.nameAr)

        val barbers = repo.observeSalonBarbers(salon.id).first()
        val services = repo.observeSalonServices(salon.id).first()
        val targetBarber = barbers.first { it.id == DemoDawrakRepository.BARBER_MOHAMED_ID }
        val haircut = services.first()

        val initialState = repo.observeSalonQueueStates(salon.id).first().first { it.barberId == targetBarber.id }
        val initialWaiting = initialState.waitingCount

        // Owner adds a walk-in to Mohamed's queue
        val walkIn = repo.addWalkIn(
            salon = salon,
            barber = targetBarber,
            service = haircut,
            customerName = "محمود حسن",
            notes = "قص خفيف",
            actorUid = DemoDawrakRepository.DEMO_OWNER_UID,
            actorRole = UserRole.OWNER
        ).getOrThrow()

        val afterWalkIn = repo.observeSalonQueueStates(salon.id).first().first { it.barberId == targetBarber.id }
        assertEquals(initialWaiting + 1, afterWalkIn.waitingCount)
        assertTrue(afterWalkIn.estimatedWaitMinutesForNewJoiner >= haircut.durationMinutes)

        // Start service -> Complete service
        val startRes = repo.updateBookingStatus(walkIn, BookingStatus.IN_PROGRESS, DemoDawrakRepository.DEMO_OWNER_UID, UserRole.OWNER)
        assertTrue(startRes.isSuccess)
        val updatedInProgress = repo.observeBooking(walkIn.id).first()
        assertNotNull(updatedInProgress)
        assertEquals(BookingStatus.IN_PROGRESS, updatedInProgress?.parsedStatus())

        val completeRes = repo.updateBookingStatus(updatedInProgress!!, BookingStatus.COMPLETED, DemoDawrakRepository.DEMO_OWNER_UID, UserRole.OWNER)
        assertTrue(completeRes.isSuccess)
        val afterComplete = repo.observeBooking(walkIn.id).first()
        assertEquals(BookingStatus.COMPLETED, afterComplete?.parsedStatus())

        // Terminal lock prevents re-opening completed booking
        val reopenAttempt = repo.updateBookingStatus(afterComplete!!, BookingStatus.WAITING, DemoDawrakRepository.DEMO_OWNER_UID, UserRole.OWNER)
        assertTrue(reopenAttempt.isFailure)
    }
}
