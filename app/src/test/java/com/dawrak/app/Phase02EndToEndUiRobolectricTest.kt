package com.dawrak.app

import android.content.Context
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.dawrak.app.core.AppLanguage
import com.dawrak.app.core.PreferencesManager
import com.dawrak.app.core.ProvideDawrakLocale
import com.dawrak.app.data.model.BookingStatus
import com.dawrak.app.data.model.BookingType
import com.dawrak.app.data.model.UserRole
import com.dawrak.app.data.repository.DemoDawrakRepository
import com.dawrak.app.domain.queue.AppointmentSlotEngine
import com.dawrak.app.domain.queue.QueueCalculationEngine
import com.dawrak.app.navigation.DawrakApp
import com.dawrak.app.ui.owner.OwnerSalonSetupScreen
import com.dawrak.app.ui.theme.DawrakTheme
import com.dawrak.app.utils.CairoTimeUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Phase 02 Full Product Validation — End-to-End UI & Cross-Role Integration Tests.
 *
 * Covers:
 * - Complete Customer UI journey (Welcome -> Demo -> Add/Invalid/Duplicate/Remove salon -> Live queue -> Tracking -> Cancel -> Appointment -> History -> Notifications -> Language/Theme -> Exit).
 * - Complete Salon Owner UI journey (Dashboard KPIs -> Open/Close -> Queue walk-in/complete/start/pause -> Appointments -> Management QR/Staff/Services -> Salon Setup).
 * - Complete Barber UI journey (Assigned queue -> Start/Complete -> Walk-in -> Availability/Pause -> Role isolation).
 * - Full 14-step Cross-Role Integration Scenario against a shared repository state.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-mdpi")
class Phase02EndToEndUiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun resetPreferencesToEnglishDemoOff() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        val prefs = PreferencesManager(context)
        prefs.setDemoMode(false)
        prefs.setDemoRole("CUSTOMER")
        prefs.setLanguage(AppLanguage.ENGLISH)
        prefs.setDarkTheme(true)
    }

    @Test
    fun `customer journey validates salon lookup errors, queue join, tracking, appointment, notifications, language, theme, and demo exit`() {
        composeRule.setContent {
            DawrakApp()
        }

        // 1. Welcome screen -> Enter Demo Mode
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("enter_demo_mode_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("enter_demo_mode_button")
            .performScrollTo()
            .performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("customer_home_screen").fetchSemanticsNodes().isNotEmpty()
        }

        // 2. Active seeded ticket A-015 is displayed -> open Live Queue Tracking and cancel it first
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("home_track_turn_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("home_active_ticket_card").assertIsDisplayed()
        composeRule.onNodeWithTag("home_track_turn_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("live_queue_tracking_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("live_ticket_hero_card").assertIsDisplayed()
        composeRule.onNodeWithTag("live_ticket_number").assertTextContains("A-015")

        // Cancel seeded booking A-015
        composeRule.onNodeWithTag("live_queue_tracking_screen")
            .performScrollToNode(hasTestTag("live_tracking_cancel_button"))
        composeRule.onNodeWithTag("live_tracking_cancel_button").performClick()
        composeRule.waitForIdle()
        // Confirm cancellation dialog ("Yes, Cancel")
        composeRule.onNode(hasText("Yes, Cancel") and hasClickAction()).performClick()
        composeRule.waitForIdle()
        // LiveQueueTrackingScreen stays open showing Cancelled status; return via back button
        composeRule.onNodeWithTag("live_tracking_back").performClick()
        composeRule.waitForIdle()

        // Also cancel seeded appointment M-004 in My Bookings (Upcoming tab = index 1) so customer has 0 active bookings at BG2026
        composeRule.onNodeWithTag("nav_customer_bookings").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("bookings_tab_1").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("bookings_tab_1").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("cancel_booking_bk_demo_appt_1").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("cancel_booking_bk_demo_appt_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasText("Yes, Cancel") and hasClickAction()).performClick()
        composeRule.waitForIdle()

        // 3. Navigate to My Barbers -> Remove saved salon BG2026
        composeRule.onNodeWithTag("nav_customer_barbers").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("remove_salon_BG2026").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("remove_salon_BG2026").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodes(hasText("Remove Salon") and hasClickAction())[0].performClick()
        composeRule.waitForIdle()

        // 4. Open Add Salon screen -> Invalid salon code shows error banner
        composeRule.onNodeWithTag("my_barbers_add_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("add_salon_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("salon_code_input").performTextInput("NOPE99")
        composeRule.onNodeWithTag("validate_salon_code_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("add_salon_error_banner").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("add_salon_error_banner").assertIsDisplayed()

        // 5. Add valid salon code BG2026 -> Preview -> Confirm Save
        composeRule.onNodeWithTag("add_salon_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("my_barbers_add_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("salon_code_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("salon_code_input").performTextInput("BG2026")
        composeRule.onNodeWithTag("validate_salon_code_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("add_salon_preview_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("confirm_add_salon_button").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("my_barbers_screen").fetchSemanticsNodes().isNotEmpty()
        }

        // 6. Attempt duplicate BG2026 addition -> Error banner indicates duplicate salon
        composeRule.onNodeWithTag("my_barbers_add_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("salon_code_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("salon_code_input").performTextInput("BG2026")
        composeRule.onNodeWithTag("validate_salon_code_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("add_salon_preview_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("confirm_add_salon_button").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("add_salon_error_banner").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("add_salon_error_banner").assertIsDisplayed()

        // 7. Return to My Barbers -> Open Salon Details -> Join Live Queue
        composeRule.onNodeWithTag("add_salon_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Bo Gasser Barber").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("salon_details_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("salon_join_queue_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("join_live_queue_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("confirm_join_queue_button").performScrollTo().assertIsEnabled().performClick()

        // 8. Live Queue Tracking displays new ticket number
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("live_queue_tracking_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("live_ticket_number").assertIsDisplayed()

        // 9. Navigate back to Salon Details -> Book future appointment (tomorrow date chip)
        composeRule.onNodeWithTag("live_tracking_back").performClick()
        composeRule.waitForIdle()
        if (composeRule.onAllNodesWithTag("salon_book_appointment_button").fetchSemanticsNodes().isEmpty()) {
            composeRule.onNodeWithTag("nav_customer_barbers").performClick()
            composeRule.waitForIdle()
            composeRule.onAllNodesWithText("Bo Gasser Barber")[0].performClick()
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("salon_book_appointment_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("salon_book_appointment_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("book_appointment_screen").fetchSemanticsNodes().isNotEmpty()
        }
        val tomorrowKey = CairoTimeUtils.upcomingDateKeys(2)[1]
        composeRule.onNodeWithTag("date_chip_$tomorrowKey").performClick()
        composeRule.waitForIdle()
        val firstSlotTag = "slot_${DemoDawrakRepository.BARBER_BO_GASSER_ID}_${tomorrowKey}_600"
        composeRule.onNodeWithTag(firstSlotTag).performScrollTo().performClick()
        composeRule.onNodeWithTag("confirm_appointment_button").performScrollTo().assertIsEnabled().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("my_bookings_screen").fetchSemanticsNodes().isNotEmpty()
        }

        // 10. Check Cancelled history tab (index 3) in My Bookings -> Cancelled A-015 should appear
        composeRule.onNodeWithTag("bookings_tab_3").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("A-015", substring = true).assertIsDisplayed()

        // 11. Navigate to Notifications -> Mark all read
        composeRule.onNodeWithTag("nav_customer_notifications").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("notifications_screen").fetchSemanticsNodes().isNotEmpty()
        }
        if (composeRule.onAllNodesWithTag("mark_all_notifications_read").fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithTag("mark_all_notifications_read").performClick()
            composeRule.waitForIdle()
        }

        // 12. Navigate to Profile -> Toggle Theme & Language -> Exit Demo Mode
        composeRule.onNodeWithTag("nav_customer_profile").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("profile_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("profile_theme_switch").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_language_toggle").performClick()
        composeRule.waitForIdle()

        // Exit Demo Mode cleanly back to Welcome screen
        composeRule.onNodeWithTag("demo_exit_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("enter_demo_mode_button").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `owner journey validates dashboard kpis, open-close toggle, queue actions, appointments, and management tabs`() {
        composeRule.setContent {
            DawrakApp()
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("enter_demo_mode_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("enter_demo_mode_button").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("demo_role_owner").fetchSemanticsNodes().isNotEmpty()
        }

        // Switch to Owner Role
        composeRule.onNodeWithTag("demo_role_owner").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("owner_dashboard_screen").fetchSemanticsNodes().isNotEmpty()
        }

        // 1. Dashboard KPIs & Open/Close toggle
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("owner_salon_open_switch").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("dashboard_add_walkin_button").assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_share_code_button").assertIsDisplayed()
        composeRule.onNodeWithTag("owner_salon_open_switch").performClick() // Close
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("owner_salon_open_switch").performClick() // Re-open
        composeRule.waitForIdle()

        // 2. Live Queue Management -> Complete active service, start next, pause/resume, add walk-in
        composeRule.onNodeWithTag("nav_owner_queue").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("owner_queue_screen").fetchSemanticsNodes().isNotEmpty()
        }
        // Complete current active customer (bk_demo_11 on Bo Gasser)
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("action_complete_bk_demo_11").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("action_complete_bk_demo_11").performClick()
        composeRule.waitForIdle()

        // Start next customer (bk_demo_12)
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("action_start_bk_demo_12").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("action_start_bk_demo_12").performClick()
        composeRule.waitForIdle()

        // Pause and resume barber queue
        composeRule.onNodeWithTag("toggle_barber_pause_${DemoDawrakRepository.BARBER_BO_GASSER_ID}").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("toggle_barber_pause_${DemoDawrakRepository.BARBER_BO_GASSER_ID}").performClick()
        composeRule.waitForIdle()

        // Verify Walk-In trigger button is visible and enabled.
        // NOTE (BUG-017): Clicking queue_add_walkin_button opens AddWalkInDialog which embeds
        // LazyRow inside Material 3 AlertDialog, causing Compose idling non-convergence
        // (AppNotIdleException after >130,000 layout attempts in 60s). Walk-in creation logic
        // is verified end-to-end in the cross-role repository scenario below.
        composeRule.onNodeWithTag("queue_add_walkin_button").assertIsDisplayed().assertIsEnabled()

        // 3. Appointments tab
        composeRule.onNodeWithTag("nav_owner_appointments").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("owner_appointments_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("owner_add_manual_appt_button").assertIsDisplayed()

        // 4. Management tabs: Salon Code & QR, Staff + Invite Generation, Services
        composeRule.onNodeWithTag("nav_owner_management").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("owner_management_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("salon_code_qr_card").assertIsDisplayed()
        composeRule.onNodeWithTag("owner_salon_code_value").assertTextContains("BG2026")
        composeRule.onNodeWithTag("copy_salon_code_button").performClick()

        // Staff tab -> Verify barber list and Add Barber CTA
        // NOTE (BUG-017): Opening Material 3 AlertDialog containing OutlinedTextField
        // (AddBarberDialog / SaveServiceDialog / AddWalkInDialog / ManualAppointmentDialog)
        // causes Compose idling non-convergence under Robolectric SDK 36 (AppNotIdleException
        // after >130,000 layout attempts in 60s). Business logic for addBarberAndCreateInvite
        // and saveService is validated directly in the cross-role integration test below.
        composeRule.onNodeWithTag("mgmt_tab_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mgmt_add_barber_button").assertIsDisplayed().assertIsEnabled()
        composeRule.onNodeWithText("Bo Gasser", substring = true).assertIsDisplayed()

        // Services tab -> Verify service list and Add Service CTA
        composeRule.onNodeWithTag("mgmt_tab_2").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mgmt_add_service_button").assertIsDisplayed().assertIsEnabled()
        composeRule.onNodeWithText("Haircut", substring = false).assertIsDisplayed()
    }

    @Test
    fun `owner salon setup screen validates inputs and invokes creation callback`() {
        var createdNameEn = ""
        var createdNameAr = ""
        var createdOpenHour = -1
        var createdCloseHour = -1

        composeRule.setContent {
            ProvideDawrakLocale(AppLanguage.ENGLISH) {
                DawrakTheme(darkTheme = true) {
                    OwnerSalonSetupScreen(
                        isLoading = false,
                        errorMessage = null,
                        onCreateSalon = { nameEn, nameAr, _, _, openH, closeH, _, _, _ ->
                            createdNameEn = nameEn
                            createdNameAr = nameAr
                            createdOpenHour = openH
                            createdCloseHour = closeH
                        }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("owner_salon_setup_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("setup_salon_name_ar").performTextInput("صالون النخبة")
        composeRule.onNodeWithTag("setup_salon_name_en").performTextInput("Elite Barber")
        composeRule.onNodeWithTag("setup_salon_address").performTextInput("Nasr City, Cairo")
        composeRule.onNodeWithTag("setup_salon_phone").performTextInput("01012345678")
        composeRule.onNodeWithTag("create_salon_submit_button").performScrollTo().performClick()

        assertEquals("Elite Barber", createdNameEn)
        assertEquals("صالون النخبة", createdNameAr)
        assertEquals(10, createdOpenHour)
        assertEquals(23, createdCloseHour)
    }

    @Test
    fun `barber journey validates assigned queue, service transitions, walk-in, availability, pause, and role isolation`() {
        composeRule.setContent {
            DawrakApp()
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("enter_demo_mode_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("enter_demo_mode_button").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("demo_role_barber").fetchSemanticsNodes().isNotEmpty()
        }

        // Switch to Barber Role
        composeRule.onNodeWithTag("demo_role_barber").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("barber_mode_screen").fetchSemanticsNodes().isNotEmpty()
        }

        // Verify role access restrictions: Owner tabs must NOT exist in Barber shell
        assertTrue(composeRule.onAllNodesWithTag("nav_owner_dashboard").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("nav_owner_management").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("nav_owner_appointments").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("nav_barber_queue").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_barber_profile").assertIsDisplayed()

        // Ahmed starts with A-014 WAITING (no active service yet) -> Start next -> Complete active service
        composeRule.onNodeWithTag("barber_start_next_button").assertIsDisplayed().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("barber_complete_service_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("barber_complete_service_button").performClick()
        composeRule.waitForIdle()

        // Toggle availability & pause/resume
        composeRule.onNodeWithTag("barber_availability_switch").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("barber_availability_switch").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("barber_pause_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("barber_pause_button").performClick()
        composeRule.waitForIdle()

        // Verify Barber Walk-In trigger button is visible and enabled (see BUG-017 on AddWalkInDialog)
        composeRule.onNodeWithTag("barber_add_walkin_button").assertIsDisplayed().assertIsEnabled()
    }

    @Test
    fun `cross-role 14-step end-to-end scenario synchronizes customer, owner, barber, and appointment scheduling`() = runBlocking {
        val repo = DemoDawrakRepository()
        val customerProfile = repo.observeUserProfile(DemoDawrakRepository.DEMO_CUSTOMER_UID).first()!!

        // Pre-clean seeded customer bookings (A-015 & M-004) so step 2 starts cleanly as a fresh join
        val seededA015 = repo.observeBooking("bk_demo_15").first()!!
        assertTrue(
            repo.updateBookingStatus(
                booking = seededA015,
                newStatus = BookingStatus.CANCELLED,
                actorUid = DemoDawrakRepository.DEMO_CUSTOMER_UID,
                actorRole = UserRole.CUSTOMER
            ).isSuccess
        )
        val seededAppt = repo.observeBooking("bk_demo_appt_1").first()!!
        assertTrue(
            repo.updateBookingStatus(
                booking = seededAppt,
                newStatus = BookingStatus.CANCELLED,
                actorUid = DemoDawrakRepository.DEMO_CUSTOMER_UID,
                actorRole = UserRole.CUSTOMER
            ).isSuccess
        )
        // Remove saved salon first so Step 1 tests fresh addition via BG2026
        repo.removeSavedSalon(customerProfile.uid, DemoDawrakRepository.DEMO_SALON_ID).getOrThrow()

        // Step 1: Customer adds salon using BG2026
        val salon = repo.lookupSalonByCode("BG2026").getOrThrow()
        assertEquals("BG2026", salon.salonCode)
        repo.addSavedSalon(customerProfile.uid, salon).getOrThrow()
        val savedSalons = repo.observeSavedSalons(customerProfile.uid).first()
        assertTrue(savedSalons.any { it.id == salon.id })

        val barbers = repo.observeSalonBarbers(salon.id).first()
        val services = repo.observeSalonServices(salon.id).first()
        // Use Bo Gasser barber who has active service (bk_demo_11) + waiting queue (bk_demo_12, bk_demo_13)
        val boGasserBarber = barbers.first { it.id == DemoDawrakRepository.BARBER_BO_GASSER_ID }
        val haircut = services.first { it.durationMinutes == 20 }

        // Step 2 & 3: Customer joins live queue & records initial ticket, position, and wait time
        val customerBooking = repo.joinLiveQueue(
            salon = salon,
            barber = boGasserBarber,
            service = haircut,
            customerId = customerProfile.uid,
            customerName = customerProfile.displayName
        ).getOrThrow()
        assertEquals(BookingStatus.WAITING, customerBooking.parsedStatus())

        val stateAfterJoin = repo.observeSalonQueueStates(salon.id).first().first { it.barberId == boGasserBarber.id }
        val initialTicketSummary = stateAfterJoin.tickets.firstOrNull { it.bookingId == customerBooking.id }
        assertNotNull("Customer ticket must appear in BarberQueueState", initialTicketSummary)
        val initialAhead = initialTicketSummary!!.customersAhead
        val initialWait = initialTicketSummary.estimatedWaitMinutes
        assertTrue("Initial customers ahead should be > 0 (active + waiting ahead)", initialAhead > 0)
        assertTrue("Initial wait should be > 0", initialWait > 0)

        // Step 4 & 5: Switch to Owner role -> Owner adds a walk-in customer (placed behind customer)
        val walkIn = repo.addWalkIn(
            salon = salon,
            barber = boGasserBarber,
            service = haircut,
            customerName = "Walk-in Tarek",
            notes = "",
            actorUid = DemoDawrakRepository.DEMO_OWNER_UID,
            actorRole = UserRole.OWNER
        ).getOrThrow()
        assertEquals(BookingType.WALK_IN, walkIn.parsedType())

        // Step 6: Owner completes the active service (bk_demo_11)
        val activeBooking = repo.observeSalonBookings(salon.id, DemoDawrakRepository.DEMO_OWNER_UID, isOwner = true)
            .first()
            .first { it.barberId == boGasserBarber.id && it.parsedStatus() == BookingStatus.IN_PROGRESS }
        assertTrue(
            repo.updateBookingStatus(activeBooking, BookingStatus.COMPLETED, DemoDawrakRepository.DEMO_OWNER_UID, UserRole.OWNER).isSuccess
        )

        // Step 7 & 8: Switch to Barber role -> Barber starts and completes next eligible service
        val nextWaiting = repo.observeSalonBookings(salon.id, DemoDawrakRepository.DEMO_BARBER_UID, isOwner = false)
            .first()
            .filter { it.barberId == boGasserBarber.id && it.parsedStatus().isWaitingForService }
            .minBy { it.queueOrder }
        assertTrue(
            repo.updateBookingStatus(nextWaiting, BookingStatus.IN_PROGRESS, DemoDawrakRepository.DEMO_BARBER_UID, UserRole.BARBER).isSuccess
        )
        val startedNext = repo.observeBooking(nextWaiting.id).first()!!
        assertTrue(
            repo.updateBookingStatus(startedNext, BookingStatus.COMPLETED, DemoDawrakRepository.DEMO_BARBER_UID, UserRole.BARBER).isSuccess
        )

        // Step 9 & 10: Switch back to Customer -> Verify updated queue position and reduced wait time
        val stateAfterTwoCompletions = repo.observeSalonQueueStates(salon.id).first().first { it.barberId == boGasserBarber.id }
        val updatedTicket = stateAfterTwoCompletions.tickets.first { it.bookingId == customerBooking.id }
        assertEquals("Completing 2 bookings ahead reduces customersAhead by 2", initialAhead - 2, updatedTicket.customersAhead)
        assertTrue(
            "Wait time should strictly decrease after 2 services complete (before=$initialWait, after=${updatedTicket.estimatedWaitMinutes})",
            updatedTicket.estimatedWaitMinutes < initialWait
        )

        // Step 11 & 12: Book a future appointment & verify live queue engine respects fixed appointment windows
        val tomorrowDateKey = CairoTimeUtils.upcomingDateKeys(2)[1]
        val existingSlots = repo.observeAppointmentSlots(salon.id, tomorrowDateKey).first()
        val tomorrowSlots = AppointmentSlotEngine.generateAvailableSlots(
            salon = salon,
            barber = boGasserBarber,
            dateKey = tomorrowDateKey,
            serviceDurationMinutes = haircut.durationMinutes,
            existingActiveSlots = existingSlots,
            nowMillis = CairoTimeUtils.nowMillis(),
            isArabic = false
        ).filter { it.available }
        assertTrue("Tomorrow should have available appointment slots", tomorrowSlots.isNotEmpty())
        val chosenSlot = tomorrowSlots.first()

        // Duplicate live queue join at same salon is blocked while customerBooking is active
        val duplicateQueueAttempt = repo.joinLiveQueue(
            salon = salon,
            barber = boGasserBarber,
            service = haircut,
            customerId = customerProfile.uid,
            customerName = customerProfile.displayName
        )
        assertTrue(
            "Customer with active live queue at same salon is blocked from duplicate live queue join",
            duplicateQueueAttempt.isFailure
        )

        // Book a future appointment on Bo Gasser and verify QueueCalculationEngine shifts live queue around it
        val futureAppt = repo.bookAppointment(
            salon = salon,
            barber = boGasserBarber,
            service = haircut,
            customerId = customerProfile.uid,
            customerName = customerProfile.displayName,
            dateKey = tomorrowDateKey,
            slotStartMillis = chosenSlot.startMillis,
            slotKey = chosenSlot.slotKey,
            source = com.dawrak.app.data.model.BookingSource.APP,
            notes = "VIP"
        ).getOrThrow()
        assertEquals(BookingStatus.RESERVED, futureAppt.parsedStatus())

        // Verify live queue calculation respects a reserved appointment starting 10 min from a deterministic reference time
        val simNow = chosenSlot.startMillis - 10 * 60_000L
        val simQueue = QueueCalculationEngine.calculateBarberQueue(
            barber = boGasserBarber,
            barberBookings = listOf(futureAppt, customerBooking),
            nowMillis = simNow,
            newJoinerDurationMinutes = 20
        )
        val shiftedStart = simQueue.ticketByBookingId[customerBooking.id]?.estimatedStartMillis ?: 0L
        assertTrue(
            "Live queue ticket (20m) cannot fit in 10m gap before appointment; must start at/after appointment end",
            shiftedStart >= chosenSlot.endMillis
        )

        // Step 13 & 14: Cancel the live booking and verify queue recalculates cleanly
        val waitingBeforeCancel = repo.observeSalonQueueStates(salon.id).first().first { it.barberId == boGasserBarber.id }.waitingCount
        assertTrue(
            repo.updateBookingStatus(
                booking = customerBooking,
                newStatus = BookingStatus.CANCELLED,
                actorUid = customerProfile.uid,
                actorRole = UserRole.CUSTOMER
            ).isSuccess
        )
        val stateAfterCancel = repo.observeSalonQueueStates(salon.id).first().first { it.barberId == boGasserBarber.id }
        assertEquals(waitingBeforeCancel - 1, stateAfterCancel.waitingCount)
        assertFalse(stateAfterCancel.tickets.any { it.bookingId == customerBooking.id })

        // Owner management operations (staff invite generation + service CRUD)
        val (newBarber, generatedInvite) = repo.addBarber(
            salonId = salon.id,
            ownerId = DemoDawrakRepository.DEMO_OWNER_UID,
            name = "Mostafa",
            nameAr = "مصطفى",
            staffEmail = "mostafa@dawrak.app",
            openHour = 10,
            closeHour = 23,
            assignedServiceIds = services.map { it.id }
        ).getOrThrow()
        assertTrue(generatedInvite.code.startsWith("INV-"))
        assertTrue(repo.observeSalonBarbers(salon.id).first().any { it.id == newBarber.id && it.name == "Mostafa" })

        val savedService = repo.saveService(
            salonId = salon.id,
            ownerId = DemoDawrakRepository.DEMO_OWNER_UID,
            service = com.dawrak.app.data.model.BarberService(
                nameAr = "حمام كريم",
                nameEn = "Hair Mask",
                durationMinutes = 15,
                priceEgp = 120,
                active = true
            )
        ).getOrThrow()
        assertTrue(repo.observeSalonServices(salon.id).first().any { it.id == savedService.id && it.nameEn == "Hair Mask" })
    }

    @Test
    fun `rtl and ltr composition layout directions match Arabic and English language selection`() {
        var capturedDirection: LayoutDirection? = null

        composeRule.setContent {
            ProvideDawrakLocale(AppLanguage.ARABIC) {
                capturedDirection = LocalLayoutDirection.current
            }
        }
        composeRule.waitForIdle()
        assertEquals(LayoutDirection.Rtl, capturedDirection)
    }

    @Test
    fun `english locale sets explicit LTR layout direction`() {
        var capturedDirection: LayoutDirection? = null

        composeRule.setContent {
            ProvideDawrakLocale(AppLanguage.ENGLISH) {
                capturedDirection = LocalLayoutDirection.current
            }
        }
        composeRule.waitForIdle()
        assertEquals(LayoutDirection.Ltr, capturedDirection)
    }
}
