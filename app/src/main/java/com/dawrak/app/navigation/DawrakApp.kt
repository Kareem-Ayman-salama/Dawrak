package com.dawrak.app.navigation

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.dawrak.app.core.ConnectivityMonitor
import com.dawrak.app.core.PreferencesManager
import com.dawrak.app.core.ProvideDawrakLocale
import com.dawrak.app.core.UserPreferences
import com.dawrak.app.core.dawrakString
import com.dawrak.app.data.firebase.FirebaseRuntimeGate
import com.dawrak.app.data.model.BookingSource
import com.dawrak.app.data.model.BookingStatus
import com.dawrak.app.data.model.UserProfile
import com.dawrak.app.data.model.UserRole
import com.dawrak.app.data.repository.DawrakRepository
import com.dawrak.app.data.repository.DemoDawrakRepository
import com.dawrak.app.data.repository.FirestoreDawrakRepository
import com.dawrak.app.ui.auth.GoogleAuthHelper
import com.dawrak.app.ui.auth.RoleOnboardingScreen
import com.dawrak.app.ui.auth.WelcomeAuthScreen
import com.dawrak.app.ui.barber.BarberModeScreen
import com.dawrak.app.ui.components.DawrakLoadingState
import com.dawrak.app.ui.components.DemoModeBanner
import com.dawrak.app.ui.components.OfflineStaleBanner
import com.dawrak.app.ui.customer.AddSalonScreen
import com.dawrak.app.ui.customer.BookAppointmentScreen
import com.dawrak.app.ui.customer.CustomerHomeScreen
import com.dawrak.app.ui.customer.JoinLiveQueueScreen
import com.dawrak.app.ui.customer.LiveQueueTrackingScreen
import com.dawrak.app.ui.customer.MyBarbersScreen
import com.dawrak.app.ui.customer.MyBookingsScreen
import com.dawrak.app.ui.customer.NotificationsScreen
import com.dawrak.app.ui.customer.ProfileScreen
import com.dawrak.app.ui.customer.SalonDetailsScreen
import com.dawrak.app.ui.owner.OwnerAppointmentsScreen
import com.dawrak.app.ui.owner.OwnerDashboardScreen
import com.dawrak.app.ui.owner.OwnerManagementScreen
import com.dawrak.app.ui.owner.OwnerQueueAndWalkInScreen
import com.dawrak.app.ui.owner.OwnerSalonSetupScreen
import com.dawrak.app.ui.theme.DawrakTheme
import com.dawrak.app.ui.theme.DawrakThemeTokens
import com.dawrak.app.ui.viewmodel.DawrakSessionViewModel
import com.dawrak.app.ui.viewmodel.UiState
import com.example.R
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

// ==================== TYPE-SAFE NAVIGATION ROUTES ====================
@Serializable data object CustomerHomeRoute
@Serializable data object CustomerMyBarbersRoute
@Serializable data object CustomerAddSalonRoute
@Serializable data class CustomerSalonDetailsRoute(val salonId: String)
@Serializable data class CustomerJoinQueueRoute(val salonId: String, val barberId: String = "")
@Serializable data class CustomerBookApptRoute(val salonId: String, val barberId: String = "")
@Serializable data class CustomerLiveTrackingRoute(val bookingId: String, val salonId: String)
@Serializable data object CustomerBookingsRoute
@Serializable data object CustomerNotificationsRoute
@Serializable data object CustomerProfileRoute

@Serializable data object OwnerDashboardRoute
@Serializable data object OwnerQueueRoute
@Serializable data object OwnerAppointmentsRoute
@Serializable data object OwnerManagementRoute
@Serializable data object OwnerProfileRoute

@Serializable data object BarberQueueRoute
@Serializable data object BarberProfileRoute

private data class NavTabItem(
    val route: Any,
    val labelRes: Int,
    val icon: ImageVector,
    val testTag: String,
    val badgeCount: Int = 0
)

@Composable
fun DawrakApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preferencesManager = remember(context) { PreferencesManager(context.applicationContext) }
    val connectivityMonitor = remember(context) { ConnectivityMonitor(context.applicationContext) }

    val isFirebaseConfigured = remember(context) {
        FirebaseRuntimeGate.isLiveFirebaseConfigured(context)
    }

    val prefs by preferencesManager.preferencesFlow.collectAsStateWithLifecycle(initialValue = UserPreferences())
    val isOnline by connectivityMonitor.observeOnlineStatus().collectAsStateWithLifecycle(initialValue = true)
    val initialFirebaseUser = remember(context, isFirebaseConfigured) {
        FirebaseRuntimeGate.currentUserOrNull(context)
    }
    val firebaseUser by remember(context, isFirebaseConfigured) {
        FirebaseRuntimeGate.authStateFlowOrNull(context)
    }.collectAsStateWithLifecycle(initialValue = initialFirebaseUser)

    // Singleton local demo repository shared across Demo role switches (Customer <-> Owner <-> Barber).
    // FirestoreDawrakRepository is intentionally NOT instantiated here so Demo Mode and cold launches
    // remain 100% independent of Firebase initialization.
    val demoRepository = remember { DemoDawrakRepository() }

    DawrakTheme(darkTheme = prefs.darkTheme) {
        ProvideDawrakLocale(language = prefs.language) {
            if (prefs.demoModeEnabled) {
                val demoRole = UserRole.fromRaw(prefs.demoRole)
                val demoUid = when (demoRole) {
                    UserRole.OWNER -> DemoDawrakRepository.DEMO_OWNER_UID
                    UserRole.BARBER -> DemoDawrakRepository.DEMO_BARBER_UID
                    UserRole.CUSTOMER -> DemoDawrakRepository.DEMO_CUSTOMER_UID
                }
                key("demo_$demoUid") {
                    AuthenticatedDawrakHost(
                        sessionKey = "demo_$demoUid",
                        uid = demoUid,
                        email = "",
                        initialName = "",
                        repository = demoRepository,
                        prefs = prefs,
                        isOnline = true,
                        onToggleLanguage = { scope.launch { preferencesManager.toggleLanguage(prefs.language) } },
                        onSetDarkTheme = { enabled -> scope.launch { preferencesManager.setDarkTheme(enabled) } },
                        onSwitchDemoRole = { role -> scope.launch { preferencesManager.setDemoRole(role.name) } },
                        onSignOutOrExitDemo = { scope.launch { preferencesManager.setDemoMode(false) } }
                    )
                }
            } else {
                val user = if (isFirebaseConfigured) firebaseUser else null
                if (user == null) {
                    WelcomeAuthScreen(
                        isDarkTheme = prefs.darkTheme,
                        isFirebaseConfigured = isFirebaseConfigured,
                        onToggleTheme = { scope.launch { preferencesManager.setDarkTheme(!prefs.darkTheme) } },
                        onToggleLanguage = { scope.launch { preferencesManager.toggleLanguage(prefs.language) } },
                        onGoogleAuthSuccess = { /* authStateFlow updates automatically */ },
                        onEnterDemoMode = {
                            scope.launch {
                                preferencesManager.setDemoRole(UserRole.CUSTOMER.name)
                                preferencesManager.setDemoMode(true)
                            }
                        }
                    )
                } else {
                    val liveRepository = remember(context, user.uid) {
                        FirestoreDawrakRepository(context.applicationContext)
                    }
                    val credentialManager = remember(context) { CredentialManager.create(context) }
                    key("live_${user.uid}") {
                        AuthenticatedDawrakHost(
                            sessionKey = "live_${user.uid}",
                            uid = user.uid,
                            email = user.email.orEmpty(),
                            initialName = user.displayName.orEmpty(),
                            repository = liveRepository,
                            prefs = prefs,
                            isOnline = isOnline,
                            onToggleLanguage = { scope.launch { preferencesManager.toggleLanguage(prefs.language) } },
                            onSetDarkTheme = { enabled -> scope.launch { preferencesManager.setDarkTheme(enabled) } },
                            onSwitchDemoRole = {},
                            onSignOutOrExitDemo = {
                                GoogleAuthHelper.signOut(credentialManager, scope)
                            }
                        )
                    }
                }
            }
        }
    }
}

@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
private fun AuthenticatedDawrakHost(
    sessionKey: String,
    uid: String,
    email: String,
    initialName: String,
    repository: DawrakRepository,
    prefs: UserPreferences,
    isOnline: Boolean,
    onToggleLanguage: () -> Unit,
    onSetDarkTheme: (Boolean) -> Unit,
    onSwitchDemoRole: (UserRole) -> Unit,
    onSignOutOrExitDemo: () -> Unit
) {
    val vm: DawrakSessionViewModel = viewModel(
        key = sessionKey,
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return DawrakSessionViewModel(repository, uid) as T
            }
        }
    )

    val profileState by vm.userProfileState.collectAsStateWithLifecycle()
    val actionLoading by vm.actionLoading.collectAsStateWithLifecycle()
    val actionError by vm.actionError.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        if (repository.isDemoMode) {
            DemoModeBanner(
                currentRole = UserRole.fromRaw(prefs.demoRole),
                onSelectRole = onSwitchDemoRole,
                onExitDemo = onSignOutOrExitDemo
            )
        } else if (!isOnline) {
            OfflineStaleBanner()
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (val st = profileState) {
                is UiState.Loading -> DawrakLoadingState(modifier = Modifier.align(Alignment.Center))
                is UiState.Error -> {
                    RoleOnboardingScreen(
                        initialDisplayName = initialName,
                        email = email,
                        isLoading = actionLoading,
                        errorMessage = actionError ?: st.message,
                        onCompleteCustomerOrOwner = { role, name, phone ->
                            vm.completeProfileOnboarding(role, name, email, phone, prefs.language.code)
                        },
                        onRedeemBarberInvite = { code, name ->
                            vm.redeemStaffInvite(email, code, name)
                        },
                        onSignOut = onSignOutOrExitDemo
                    )
                }
                is UiState.Success -> {
                    val profile = st.data
                    if (profile == null) {
                        RoleOnboardingScreen(
                            initialDisplayName = initialName,
                            email = email,
                            isLoading = actionLoading,
                            errorMessage = actionError,
                            onCompleteCustomerOrOwner = { role, name, phone ->
                                vm.completeProfileOnboarding(role, name, email, phone, prefs.language.code)
                            },
                            onRedeemBarberInvite = { code, name ->
                                vm.redeemStaffInvite(email, code, name)
                            },
                            onSignOut = onSignOutOrExitDemo
                        )
                    } else {
                        when (profile.parsedRole()) {
                            UserRole.CUSTOMER -> CustomerAppShell(
                                vm = vm,
                                profile = profile,
                                isDarkTheme = prefs.darkTheme,
                                onToggleLanguage = onToggleLanguage,
                                onSetDarkTheme = onSetDarkTheme,
                                onSignOutOrExitDemo = onSignOutOrExitDemo
                            )
                            UserRole.OWNER -> OwnerAppShell(
                                vm = vm,
                                profile = profile,
                                isDarkTheme = prefs.darkTheme,
                                onToggleLanguage = onToggleLanguage,
                                onSetDarkTheme = onSetDarkTheme,
                                onSignOutOrExitDemo = onSignOutOrExitDemo
                            )
                            UserRole.BARBER -> BarberAppShell(
                                vm = vm,
                                profile = profile,
                                isDarkTheme = prefs.darkTheme,
                                onToggleLanguage = onToggleLanguage,
                                onSetDarkTheme = onSetDarkTheme,
                                onSignOutOrExitDemo = onSignOutOrExitDemo
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomerAppShell(
    vm: DawrakSessionViewModel,
    profile: UserProfile,
    isDarkTheme: Boolean,
    onToggleLanguage: () -> Unit,
    onSetDarkTheme: (Boolean) -> Unit,
    onSignOutOrExitDemo: () -> Unit
) {
    val navController = rememberNavController()
    val savedSalons by vm.savedSalons.collectAsStateWithLifecycle()
    val bookings by vm.customerBookings.collectAsStateWithLifecycle()
    val notifications by vm.notifications.collectAsStateWithLifecycle()
    val selectedSalonDetail by vm.selectedSalonDetail.collectAsStateWithLifecycle()
    val selectedDateKey by vm.selectedDateKey.collectAsStateWithLifecycle()
    val previewSalon by vm.codeLookupPreview.collectAsStateWithLifecycle()
    val actionLoading by vm.actionLoading.collectAsStateWithLifecycle()
    val actionError by vm.actionError.collectAsStateWithLifecycle()

    val unreadCount = notifications.count { !it.read }
    val navItems = listOf(
        NavTabItem(CustomerHomeRoute, R.string.nav_home, Icons.Default.Home, "nav_customer_home"),
        NavTabItem(CustomerMyBarbersRoute, R.string.nav_my_barbers, Icons.Default.Storefront, "nav_customer_barbers"),
        NavTabItem(CustomerBookingsRoute, R.string.nav_my_bookings, Icons.Default.CalendarMonth, "nav_customer_bookings"),
        NavTabItem(CustomerNotificationsRoute, R.string.nav_notifications, Icons.Default.Notifications, "nav_customer_notifications", unreadCount),
        NavTabItem(CustomerProfileRoute, R.string.nav_profile, Icons.Default.Person, "nav_customer_profile")
    )

    AdaptiveNavigationScaffold(
        navItems = navItems,
        currentDestination = navController.currentBackStackEntryAsState().value?.destination,
        onNavigateTab = { route ->
            vm.clearMessages()
            navController.navigate(route) {
                popUpTo(CustomerHomeRoute) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    ) { contentModifier ->
        NavHost(
            navController = navController,
            startDestination = CustomerHomeRoute,
            modifier = contentModifier
        ) {
            composable<CustomerHomeRoute> {
                CustomerHomeScreen(
                    profile = profile,
                    isDemoMode = vm.isDemoMode,
                    savedSalons = savedSalons,
                    bookings = bookings,
                    onAddSalonClick = {
                        vm.clearMessages()
                        vm.clearCodePreview()
                        navController.navigate(CustomerAddSalonRoute)
                    },
                    onOpenSalon = { salonId ->
                        vm.selectSalon(salonId)
                        navController.navigate(CustomerSalonDetailsRoute(salonId))
                    },
                    onOpenLiveTracking = { bookingId ->
                        val booking = bookings.firstOrNull { it.id == bookingId }
                        if (booking != null) {
                            vm.selectSalon(booking.salonId)
                            navController.navigate(CustomerLiveTrackingRoute(bookingId, booking.salonId))
                        }
                    },
                    onOpenAllBarbers = { navController.navigate(CustomerMyBarbersRoute) },
                    onOpenAllBookings = { navController.navigate(CustomerBookingsRoute) }
                )
            }

            composable<CustomerMyBarbersRoute> {
                MyBarbersScreen(
                    savedSalons = savedSalons,
                    onAddSalonClick = {
                        vm.clearMessages()
                        vm.clearCodePreview()
                        navController.navigate(CustomerAddSalonRoute)
                    },
                    onOpenSalon = { salonId ->
                        vm.selectSalon(salonId)
                        navController.navigate(CustomerSalonDetailsRoute(salonId))
                    },
                    onRemoveSalon = { vm.removeSavedSalon(it) }
                )
            }

            composable<CustomerAddSalonRoute> {
                AddSalonScreen(
                    previewSalon = previewSalon,
                    isLoading = actionLoading,
                    errorCode = actionError,
                    onValidateCode = { vm.lookupSalonByCode(it) },
                    onConfirmAdd = {
                        vm.confirmAddPreviewSalon {
                            navController.popBackStack()
                        }
                    },
                    onBack = {
                        vm.clearMessages()
                        vm.clearCodePreview()
                        navController.popBackStack()
                    }
                )
            }

            composable<CustomerSalonDetailsRoute> { entry ->
                val args = entry.toRoute<CustomerSalonDetailsRoute>()
                LaunchedEffect(args.salonId) { vm.selectSalon(args.salonId) }
                SalonDetailsScreen(
                    detail = selectedSalonDetail,
                    onBack = { navController.popBackStack() },
                    onJoinQueueClick = { barberId ->
                        vm.clearMessages()
                        navController.navigate(CustomerJoinQueueRoute(args.salonId, barberId.orEmpty()))
                    },
                    onBookAppointmentClick = { barberId ->
                        vm.clearMessages()
                        navController.navigate(CustomerBookApptRoute(args.salonId, barberId.orEmpty()))
                    }
                )
            }

            composable<CustomerJoinQueueRoute> { entry ->
                val args = entry.toRoute<CustomerJoinQueueRoute>()
                LaunchedEffect(args.salonId) { vm.selectSalon(args.salonId) }
                JoinLiveQueueScreen(
                    detail = selectedSalonDetail,
                    initialBarberId = args.barberId.ifBlank { null },
                    isLoading = actionLoading,
                    errorMessage = actionError,
                    onConfirmJoin = { barber, service ->
                        val salon = selectedSalonDetail.salon ?: return@JoinLiveQueueScreen
                        vm.joinLiveQueue(salon, barber, service, profile.displayName) { booking ->
                            navController.navigate(CustomerLiveTrackingRoute(booking.id, booking.salonId)) {
                                popUpTo(CustomerSalonDetailsRoute(args.salonId)) { inclusive = false }
                            }
                        }
                    },
                    onBack = { navController.popBackStack() }
                )
            }

            composable<CustomerBookApptRoute> { entry ->
                val args = entry.toRoute<CustomerBookApptRoute>()
                LaunchedEffect(args.salonId) { vm.selectSalon(args.salonId) }
                BookAppointmentScreen(
                    detail = selectedSalonDetail,
                    selectedDateKey = selectedDateKey,
                    initialBarberId = args.barberId.ifBlank { null },
                    isLoading = actionLoading,
                    errorMessage = actionError,
                    onSelectDateKey = { vm.selectDateKey(it) },
                    onConfirmAppointment = { barber, service, slot ->
                        val salon = selectedSalonDetail.salon ?: return@BookAppointmentScreen
                        vm.bookAppointment(
                            salon = salon,
                            barber = barber,
                            service = service,
                            customerName = profile.displayName,
                            dateKey = slot.dateKey,
                            slotStartMillis = slot.startMillis,
                            slotKey = slot.slotKey
                        ) {
                            navController.navigate(CustomerBookingsRoute) {
                                popUpTo(CustomerHomeRoute) { inclusive = false }
                            }
                        }
                    },
                    onBack = { navController.popBackStack() }
                )
            }

            composable<CustomerLiveTrackingRoute> { entry ->
                val args = entry.toRoute<CustomerLiveTrackingRoute>()
                LaunchedEffect(args.salonId) { vm.selectSalon(args.salonId) }
                val liveBooking by remember(args.bookingId) { vm.observeSingleBooking(args.bookingId) }
                    .collectAsStateWithLifecycle(initialValue = bookings.firstOrNull { it.id == args.bookingId })
                val qState = liveBooking?.let { selectedSalonDetail.queueStates[it.barberId] }
                LiveQueueTrackingScreen(
                    booking = liveBooking,
                    queueState = qState,
                    onCancelBooking = { booking ->
                        vm.updateBookingStatus(booking, BookingStatus.CANCELLED, UserRole.CUSTOMER)
                    },
                    onBack = { navController.popBackStack() }
                )
            }

            composable<CustomerBookingsRoute> {
                MyBookingsScreen(
                    bookings = bookings,
                    onOpenLiveTracking = { bookingId ->
                        val booking = bookings.firstOrNull { it.id == bookingId }
                        if (booking != null) {
                            vm.selectSalon(booking.salonId)
                            navController.navigate(CustomerLiveTrackingRoute(bookingId, booking.salonId))
                        }
                    },
                    onCancelBooking = { booking ->
                        vm.updateBookingStatus(booking, BookingStatus.CANCELLED, UserRole.CUSTOMER)
                    }
                )
            }

            composable<CustomerNotificationsRoute> {
                NotificationsScreen(
                    notifications = notifications,
                    onMarkRead = { vm.markNotificationRead(it) },
                    onMarkAllRead = { vm.markAllNotificationsRead() }
                )
            }

            composable<CustomerProfileRoute> {
                ProfileScreen(
                    profile = profile,
                    isDemoMode = vm.isDemoMode,
                    isDarkTheme = isDarkTheme,
                    onToggleLanguage = onToggleLanguage,
                    onToggleDarkTheme = onSetDarkTheme,
                    onSignOutOrExitDemo = onSignOutOrExitDemo
                )
            }
        }
    }
}

@Composable
private fun OwnerAppShell(
    vm: DawrakSessionViewModel,
    profile: UserProfile,
    isDarkTheme: Boolean,
    onToggleLanguage: () -> Unit,
    onSetDarkTheme: (Boolean) -> Unit,
    onSignOutOrExitDemo: () -> Unit
) {
    val managedDetail by vm.managedSalonDetail.collectAsStateWithLifecycle()
    val managedBookings by vm.managedSalonBookings.collectAsStateWithLifecycle()
    val staffInvites by vm.staffInvites.collectAsStateWithLifecycle()
    val selectedDateKey by vm.selectedDateKey.collectAsStateWithLifecycle()
    val actionLoading by vm.actionLoading.collectAsStateWithLifecycle()
    val actionError by vm.actionError.collectAsStateWithLifecycle()

    // If owner hasn't created a salon yet, present Salon Setup Wizard first
    if (profile.managedSalonId.isBlank()) {
        OwnerSalonSetupScreen(
            isLoading = actionLoading,
            errorMessage = actionError,
            onCreateSalon = { nameEn, nameAr, address, phone, openH, closeH, days, imageUri, services ->
                vm.createSalon(nameEn, nameAr, address, phone, openH, closeH, days, imageUri, services) {}
            }
        )
        return
    }

    val navController = rememberNavController()
    var mgmtInitialTab by remember { mutableIntStateOf(0) }
    val navItems = listOf(
        NavTabItem(OwnerDashboardRoute, R.string.nav_dashboard, Icons.Default.Dashboard, "nav_owner_dashboard"),
        NavTabItem(OwnerQueueRoute, R.string.nav_queue, Icons.Default.Groups, "nav_owner_queue"),
        NavTabItem(OwnerAppointmentsRoute, R.string.nav_appointments, Icons.Default.CalendarMonth, "nav_owner_appointments"),
        NavTabItem(OwnerManagementRoute, R.string.nav_management, Icons.Default.Settings, "nav_owner_management"),
        NavTabItem(OwnerProfileRoute, R.string.nav_profile, Icons.Default.Person, "nav_owner_profile")
    )

    AdaptiveNavigationScaffold(
        navItems = navItems,
        currentDestination = navController.currentBackStackEntryAsState().value?.destination,
        onNavigateTab = { route ->
            vm.clearMessages()
            navController.navigate(route) {
                popUpTo(OwnerDashboardRoute) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    ) { contentModifier ->
        NavHost(
            navController = navController,
            startDestination = OwnerDashboardRoute,
            modifier = contentModifier
        ) {
            composable<OwnerDashboardRoute> {
                OwnerDashboardScreen(
                    detail = managedDetail,
                    bookings = managedBookings,
                    onToggleSalonOpen = { open ->
                        managedDetail.salon?.let { vm.toggleSalonOpen(it.id, open) }
                    },
                    onQuickAddWalkIn = { navController.navigate(OwnerQueueRoute) },
                    onOpenQueue = { navController.navigate(OwnerQueueRoute) },
                    onOpenAppointments = { navController.navigate(OwnerAppointmentsRoute) },
                    onOpenShareCode = {
                        mgmtInitialTab = 0
                        navController.navigate(OwnerManagementRoute)
                    }
                )
            }

            composable<OwnerQueueRoute> {
                OwnerQueueAndWalkInScreen(
                    detail = managedDetail,
                    bookings = managedBookings,
                    errorMessage = actionError,
                    onToggleBarberPause = { barber ->
                        managedDetail.salon?.let { salon ->
                            vm.updateBarberStatus(salon.id, barber.id, barber.active, barber.available, !barber.paused)
                        }
                    },
                    onUpdateBookingStatus = { booking, status ->
                        vm.updateBookingStatus(booking, status, UserRole.OWNER)
                    },
                    onAddWalkIn = { barber, service, name, notes ->
                        managedDetail.salon?.let { salon ->
                            vm.addWalkIn(salon, barber, service, name, notes, UserRole.OWNER) {}
                        }
                    }
                )
            }

            composable<OwnerAppointmentsRoute> {
                OwnerAppointmentsScreen(
                    detail = managedDetail,
                    bookings = managedBookings,
                    selectedDateKey = selectedDateKey,
                    onSelectDateKey = { vm.selectDateKey(it) },
                    onUpdateBookingStatus = { booking, status ->
                        vm.updateBookingStatus(booking, status, UserRole.OWNER)
                    },
                    onCreateManualAppointment = { barber, service, name, slot, notes ->
                        managedDetail.salon?.let { salon ->
                            vm.bookAppointment(
                                salon = salon,
                                barber = barber,
                                service = service,
                                customerId = "manual_${System.currentTimeMillis()}",
                                customerName = name,
                                dateKey = slot.dateKey,
                                slotStartMillis = slot.startMillis,
                                slotKey = slot.slotKey,
                                source = BookingSource.MANUAL_APPOINTMENT,
                                notes = notes
                            ) {}
                        }
                    }
                )
            }

            composable<OwnerManagementRoute> {
                OwnerManagementScreen(
                    detail = managedDetail,
                    staffInvites = staffInvites,
                    initialTab = mgmtInitialTab,
                    onAddBarber = { name, nameAr, staffEmail, onInvite ->
                        managedDetail.salon?.let { salon ->
                            vm.addBarber(
                                salonId = salon.id,
                                name = name,
                                nameAr = nameAr,
                                staffEmail = staffEmail,
                                openHour = salon.openHour,
                                closeHour = salon.closeHour,
                                assignedServiceIds = managedDetail.services.map { it.id },
                                onCreated = onInvite
                            )
                        }
                    },
                    onUpdateBarberStatus = { barber, active, available, paused ->
                        managedDetail.salon?.let { salon ->
                            vm.updateBarberStatus(salon.id, barber.id, active, available, paused)
                        }
                    },
                    onSaveService = { svc ->
                        managedDetail.salon?.let { salon ->
                            vm.saveService(salon.id, svc) {}
                        }
                    },
                    onToggleServiceActive = { svcId, active ->
                        managedDetail.salon?.let { salon ->
                            vm.toggleServiceActive(salon.id, svcId, active)
                        }
                    }
                )
            }

            composable<OwnerProfileRoute> {
                ProfileScreen(
                    profile = profile,
                    isDemoMode = vm.isDemoMode,
                    isDarkTheme = isDarkTheme,
                    onToggleLanguage = onToggleLanguage,
                    onToggleDarkTheme = onSetDarkTheme,
                    onSignOutOrExitDemo = onSignOutOrExitDemo
                )
            }
        }
    }
}

@Composable
private fun BarberAppShell(
    vm: DawrakSessionViewModel,
    profile: UserProfile,
    isDarkTheme: Boolean,
    onToggleLanguage: () -> Unit,
    onSetDarkTheme: (Boolean) -> Unit,
    onSignOutOrExitDemo: () -> Unit
) {
    val navController = rememberNavController()
    val managedDetail by vm.managedSalonDetail.collectAsStateWithLifecycle()
    val managedBookings by vm.managedSalonBookings.collectAsStateWithLifecycle()
    val actionError by vm.actionError.collectAsStateWithLifecycle()

    val navItems = listOf(
        NavTabItem(BarberQueueRoute, R.string.barber_my_queue, Icons.Default.ContentCut, "nav_barber_queue"),
        NavTabItem(BarberProfileRoute, R.string.nav_profile, Icons.Default.Person, "nav_barber_profile")
    )

    AdaptiveNavigationScaffold(
        navItems = navItems,
        currentDestination = navController.currentBackStackEntryAsState().value?.destination,
        onNavigateTab = { route ->
            vm.clearMessages()
            navController.navigate(route) {
                popUpTo(BarberQueueRoute) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    ) { contentModifier ->
        NavHost(
            navController = navController,
            startDestination = BarberQueueRoute,
            modifier = contentModifier
        ) {
            composable<BarberQueueRoute> {
                BarberModeScreen(
                    detail = managedDetail,
                    linkedBarberId = profile.linkedBarberId,
                    bookings = managedBookings,
                    errorMessage = actionError,
                    onToggleAvailabilityAndPause = { barber, available, paused ->
                        // active = null so Barber-role updates strictly match firestore.rules Action 2
                        managedDetail.salon?.let { salon ->
                            vm.updateBarberStatus(salon.id, barber.id, null, available, paused)
                        }
                    },
                    onUpdateBookingStatus = { booking, status ->
                        vm.updateBookingStatus(booking, status, UserRole.BARBER)
                    },
                    onAddWalkIn = { barber, service, name, notes ->
                        managedDetail.salon?.let { salon ->
                            vm.addWalkIn(salon, barber, service, name, notes, UserRole.BARBER) {}
                        }
                    }
                )
            }

            composable<BarberProfileRoute> {
                ProfileScreen(
                    profile = profile,
                    isDemoMode = vm.isDemoMode,
                    isDarkTheme = isDarkTheme,
                    onToggleLanguage = onToggleLanguage,
                    onToggleDarkTheme = onSetDarkTheme,
                    onSignOutOrExitDemo = onSignOutOrExitDemo
                )
            }
        }
    }
}

@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
private fun AdaptiveNavigationScaffold(
    navItems: List<NavTabItem>,
    currentDestination: androidx.navigation.NavDestination?,
    onNavigateTab: (Any) -> Unit,
    content: @Composable (Modifier) -> Unit
) {
    val tokens = DawrakThemeTokens.colors
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        if (useRail) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    navItems.forEach { item ->
                        val selected = currentDestination?.hasRoute(item.route::class) == true
                        NavigationRailItem(
                            selected = selected,
                            onClick = { onNavigateTab(item.route) },
                            icon = {
                                NavTabIcon(item)
                            },
                            label = { Text(dawrakString(item.labelRes), maxLines = 1) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = tokens.onGold,
                                selectedTextColor = tokens.gold,
                                indicatorColor = tokens.gold
                            ),
                            modifier = Modifier.testTag(item.testTag)
                        )
                    }
                }
                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    content(Modifier.fillMaxHeight().widthIn(max = 760.dp))
                }
            }
        } else {
            Scaffold(
                contentWindowInsets = WindowInsets.navigationBars,
                bottomBar = {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        navItems.forEach { item ->
                            val selected = currentDestination?.hasRoute(item.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { onNavigateTab(item.route) },
                                icon = { NavTabIcon(item) },
                                label = { Text(dawrakString(item.labelRes), maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = tokens.onGold,
                                    selectedTextColor = tokens.gold,
                                    indicatorColor = tokens.gold
                                ),
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            ) { innerPadding ->
                content(Modifier.fillMaxSize().padding(innerPadding))
            }
        }
    }
}

@Composable
private fun NavTabIcon(item: NavTabItem) {
    if (item.badgeCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = DawrakThemeTokens.colors.error,
                    contentColor = androidx.compose.ui.graphics.Color.White
                ) {
                    Text(item.badgeCount.coerceAtMost(99).toString())
                }
            }
        ) {
            Icon(item.icon, contentDescription = dawrakString(item.labelRes))
        }
    } else {
        Icon(item.icon, contentDescription = dawrakString(item.labelRes))
    }
}
