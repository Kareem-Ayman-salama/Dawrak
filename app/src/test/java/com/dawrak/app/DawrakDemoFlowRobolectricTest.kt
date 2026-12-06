package com.dawrak.app

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.dawrak.app.core.PreferencesManager
import com.dawrak.app.data.firebase.FirebaseRuntimeGate
import com.dawrak.app.data.firebase.OperationType
import com.dawrak.app.data.firebase.handleFirestoreError
import com.dawrak.app.navigation.DawrakApp
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DawrakDemoFlowRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun resetDemoPreferences() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        PreferencesManager(context).setDemoMode(false)
    }

    @Test
    fun `firebase runtime config degrades safely when google services are absent`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertFalse(FirebaseRuntimeGate.isLiveFirebaseConfigured(context))
        assertEquals("", FirebaseRuntimeGate.getDatabaseId(context))
        assertEquals("", FirebaseRuntimeGate.getWebClientId(context))
        assertNull(FirebaseRuntimeGate.currentUserOrNull(context))

        // Must not throw even when FirebaseApp is not initialized
        handleFirestoreError(
            error = IllegalStateException("Test diagnostic error"),
            operationType = OperationType.GET,
            path = "salons/test"
        )
    }

    @Test
    fun `welcome screen renders without firebase and handles google sign in click gracefully`() {
        composeRule.setContent {
            DawrakApp()
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("enter_demo_mode_button").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("firebase_not_configured_banner")
            .performScrollTo()
            .assertIsDisplayed()

        composeRule.onNodeWithTag("google_sign_in_button")
            .performScrollTo()
            .performClick()

        composeRule.onNodeWithTag("welcome_auth_error_banner")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `demo mode launches without firebase and switches cleanly across customer owner and barber roles`() {
        composeRule.setContent {
            DawrakApp()
        }

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("enter_demo_mode_button").fetchSemanticsNodes().isNotEmpty()
        }

        // Enter Interactive Demo Mode (Customer)
        composeRule.onNodeWithTag("enter_demo_mode_button")
            .performScrollTo()
            .performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("customer_home_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("demo_mode_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("customer_home_screen").assertIsDisplayed()

        // Navigate Customer tabs
        composeRule.onNodeWithTag("nav_customer_barbers").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_customer_bookings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_customer_notifications").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_customer_profile").performClick()
        composeRule.waitForIdle()

        // Switch Demo Role -> Owner
        composeRule.onNodeWithTag("demo_role_owner").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("owner_dashboard_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("owner_dashboard_screen").assertIsDisplayed()

        // Navigate Owner tabs
        composeRule.onNodeWithTag("nav_owner_queue").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_owner_appointments").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_owner_management").performClick()
        composeRule.waitForIdle()

        // Switch Demo Role -> Barber
        composeRule.onNodeWithTag("demo_role_barber").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("barber_mode_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("barber_mode_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_barber_profile").performClick()
        composeRule.waitForIdle()

        // Exit Demo Mode cleanly back to Welcome screen
        composeRule.onNodeWithTag("demo_exit_button").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("enter_demo_mode_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("enter_demo_mode_button")
            .performScrollTo()
            .assertIsDisplayed()
    }
}
