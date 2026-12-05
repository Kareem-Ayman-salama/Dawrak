package com.dawrak.app.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dawrak.app.data.model.AppointmentSlot
import com.dawrak.app.data.model.Barber
import com.dawrak.app.data.model.BarberQueueState
import com.dawrak.app.data.model.BarberService
import com.dawrak.app.data.model.Booking
import com.dawrak.app.data.model.BookingSource
import com.dawrak.app.data.model.BookingStatus
import com.dawrak.app.data.model.DawrakNotification
import com.dawrak.app.data.model.Salon
import com.dawrak.app.data.model.StaffInvite
import com.dawrak.app.data.model.UserProfile
import com.dawrak.app.data.model.UserRole
import com.dawrak.app.data.repository.DawrakRepository
import com.dawrak.app.utils.CairoTimeUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class SalonDetailBundle(
    val salon: Salon?,
    val barbers: List<Barber>,
    val services: List<BarberService>,
    val queueStates: Map<String, BarberQueueState>,
    val slotsForSelectedDate: List<AppointmentSlot>
)

@OptIn(ExperimentalCoroutinesApi::class)
class DawrakSessionViewModel(
    private val repository: DawrakRepository,
    val currentUserId: String
) : ViewModel() {

    val isDemoMode: Boolean get() = repository.isDemoMode

    private val _selectedSalonId = MutableStateFlow("")
    val selectedSalonId: StateFlow<String> = _selectedSalonId.asStateFlow()

    private val _selectedDateKey = MutableStateFlow(CairoTimeUtils.dateKeyFromMillis(CairoTimeUtils.nowMillis()))
    val selectedDateKey: StateFlow<String> = _selectedDateKey.asStateFlow()

    private val _actionLoading = MutableStateFlow(false)
    val actionLoading: StateFlow<Boolean> = _actionLoading.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    private val _actionFeedback = MutableStateFlow<String?>(null)
    val actionFeedback: StateFlow<String?> = _actionFeedback.asStateFlow()

    private val _codeLookupPreview = MutableStateFlow<Salon?>(null)
    val codeLookupPreview: StateFlow<Salon?> = _codeLookupPreview.asStateFlow()

    private fun <T> Flow<T>.toSafeUiState(initial: UiState<T> = UiState.Loading): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Stream error", root)
                emit(UiState.Error(root.message ?: "Stream error"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), initial)

    private fun <T> Flow<T>.toSafeListState(defaultValue: T): StateFlow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "List stream error", firestoreError ?: error)
            emit(defaultValue)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), defaultValue)

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).toSafeUiState()

    val savedSalons: StateFlow<List<Salon>> =
        repository.observeSavedSalons(currentUserId).toSafeListState(emptyList())

    val customerBookings: StateFlow<List<Booking>> =
        repository.observeCustomerBookings(currentUserId).toSafeListState(emptyList())

    val notifications: StateFlow<List<DawrakNotification>> =
        repository.observeNotifications(currentUserId).toSafeListState(emptyList())

    val selectedSalonDetail: StateFlow<SalonDetailBundle> =
        combine(_selectedSalonId, _selectedDateKey) { id, date -> id to date }
            .flatMapLatest { (salonId, dateKey) ->
                if (salonId.isBlank()) {
                    flowOf(SalonDetailBundle(null, emptyList(), emptyList(), emptyMap(), emptyList()))
                } else {
                    combine(
                        repository.observeSalon(salonId),
                        repository.observeSalonBarbers(salonId),
                        repository.observeSalonServices(salonId),
                        repository.observeSalonQueueStates(salonId),
                        repository.observeAppointmentSlots(salonId, dateKey)
                    ) { salon, barbers, services, queues, slots ->
                        SalonDetailBundle(
                            salon = salon,
                            barbers = barbers,
                            services = services,
                            queueStates = queues.associateBy { it.barberId },
                            slotsForSelectedDate = slots
                        )
                    }
                }
            }
            .toSafeListState(SalonDetailBundle(null, emptyList(), emptyList(), emptyMap(), emptyList()))

    // Managed Salon (Owner or Barber)
    private val managedSalonIdFlow: Flow<String> = userProfileState.map { st ->
        (st as? UiState.Success)?.data?.managedSalonId.orEmpty()
    }

    val managedSalonDetail: StateFlow<SalonDetailBundle> =
        combine(managedSalonIdFlow, _selectedDateKey) { salonId, dateKey -> salonId to dateKey }
            .flatMapLatest { (salonId, dateKey) ->
                if (salonId.isBlank()) {
                    flowOf(SalonDetailBundle(null, emptyList(), emptyList(), emptyMap(), emptyList()))
                } else {
                    combine(
                        repository.observeSalon(salonId),
                        repository.observeSalonBarbers(salonId),
                        repository.observeSalonServices(salonId),
                        repository.observeSalonQueueStates(salonId),
                        repository.observeAppointmentSlots(salonId, dateKey)
                    ) { salon, barbers, services, queues, slots ->
                        SalonDetailBundle(
                            salon = salon,
                            barbers = barbers,
                            services = services,
                            queueStates = queues.associateBy { it.barberId },
                            slotsForSelectedDate = slots
                        )
                    }
                }
            }
            .toSafeListState(SalonDetailBundle(null, emptyList(), emptyList(), emptyMap(), emptyList()))

    val managedSalonBookings: StateFlow<List<Booking>> =
        userProfileState.flatMapLatest { st ->
            val profile = (st as? UiState.Success)?.data
            val salonId = profile?.managedSalonId.orEmpty()
            if (salonId.isBlank() || profile == null) {
                flowOf(emptyList())
            } else {
                repository.observeSalonBookings(
                    salonId = salonId,
                    actorUid = currentUserId,
                    isOwner = profile.parsedRole() == UserRole.OWNER
                )
            }
        }.toSafeListState(emptyList())

    val staffInvites: StateFlow<List<StaffInvite>> =
        userProfileState.flatMapLatest { st ->
            val profile = (st as? UiState.Success)?.data
            if (profile?.parsedRole() == UserRole.OWNER) {
                repository.observeStaffInvites(currentUserId)
            } else {
                flowOf(emptyList())
            }
        }.toSafeListState(emptyList())

    fun selectSalon(salonId: String) {
        _selectedSalonId.value = salonId
    }

    fun selectDateKey(dateKey: String) {
        _selectedDateKey.value = dateKey
    }

    fun clearMessages() {
        _actionError.value = null
        _actionFeedback.value = null
    }

    fun clearCodePreview() {
        _codeLookupPreview.value = null
    }

    fun completeProfileOnboarding(
        role: UserRole,
        displayName: String,
        email: String,
        phone: String,
        preferredLanguage: String
    ) {
        viewModelScope.launch {
            _actionLoading.value = true
            _actionError.value = null
            val result = repository.upsertUserProfile(
                UserProfile(
                    uid = currentUserId,
                    userId = currentUserId,
                    displayName = displayName.trim(),
                    email = email,
                    phone = phone.trim(),
                    role = role.name,
                    preferredLanguage = preferredLanguage
                )
            )
            _actionLoading.value = false
            result.onFailure { _actionError.value = it.message ?: "Profile error" }
        }
    }

    fun redeemStaffInvite(email: String, inviteCode: String, displayName: String) {
        viewModelScope.launch {
            _actionLoading.value = true
            _actionError.value = null
            val result = repository.redeemStaffInvite(currentUserId, email, inviteCode, displayName)
            _actionLoading.value = false
            result.onFailure { _actionError.value = it.message ?: "Invalid invite code" }
        }
    }

    fun lookupSalonByCode(rawCode: String) {
        viewModelScope.launch {
            _actionLoading.value = true
            _actionError.value = null
            _codeLookupPreview.value = null
            val result = repository.lookupSalonByCode(rawCode)
            _actionLoading.value = false
            result
                .onSuccess { _codeLookupPreview.value = it }
                .onFailure { _actionError.value = it.message ?: "INVALID_SALON_CODE" }
        }
    }

    fun confirmAddPreviewSalon(onAdded: () -> Unit) {
        val salon = _codeLookupPreview.value ?: return
        viewModelScope.launch {
            _actionLoading.value = true
            _actionError.value = null
            val result = repository.addSavedSalon(currentUserId, salon)
            _actionLoading.value = false
            result
                .onSuccess {
                    _codeLookupPreview.value = null
                    _actionFeedback.value = "SALON_ADDED"
                    onAdded()
                }
                .onFailure { _actionError.value = it.message ?: "DUPLICATE_SALON" }
        }
    }

    fun removeSavedSalon(salonId: String) {
        viewModelScope.launch {
            repository.removeSavedSalon(currentUserId, salonId)
                .onFailure { _actionError.value = it.message }
        }
    }

    fun joinLiveQueue(
        salon: Salon,
        barber: Barber,
        service: BarberService,
        customerName: String,
        onBooked: (Booking) -> Unit
    ) {
        viewModelScope.launch {
            _actionLoading.value = true
            _actionError.value = null
            val result = repository.joinLiveQueue(salon, barber, service, currentUserId, customerName)
            _actionLoading.value = false
            result
                .onSuccess { onBooked(it) }
                .onFailure { _actionError.value = it.message ?: "ERROR" }
        }
    }

    fun bookAppointment(
        salon: Salon,
        barber: Barber,
        service: BarberService,
        customerId: String = currentUserId,
        customerName: String,
        dateKey: String,
        slotStartMillis: Long,
        slotKey: String,
        source: BookingSource = BookingSource.APP,
        notes: String = "",
        onBooked: (Booking) -> Unit
    ) {
        viewModelScope.launch {
            _actionLoading.value = true
            _actionError.value = null
            val result = repository.bookAppointment(
                salon, barber, service, customerId, customerName, dateKey, slotStartMillis, slotKey, source, notes
            )
            _actionLoading.value = false
            result
                .onSuccess { onBooked(it) }
                .onFailure { _actionError.value = it.message ?: "SLOT_CONFLICT" }
        }
    }

    fun createSalon(
        nameEn: String,
        nameAr: String,
        address: String,
        contactPhone: String,
        openHour: Int,
        closeHour: Int,
        workingDays: List<Int>,
        imageUri: String,
        initialServices: List<BarberService>,
        onCreated: (Salon) -> Unit
    ) {
        viewModelScope.launch {
            _actionLoading.value = true
            _actionError.value = null
            val result = repository.createSalon(
                currentUserId, nameEn, nameAr, address, contactPhone, openHour, closeHour, workingDays, imageUri, initialServices
            )
            _actionLoading.value = false
            result
                .onSuccess { onCreated(it) }
                .onFailure { _actionError.value = it.message ?: "CREATE_SALON_FAILED" }
        }
    }

    fun toggleSalonOpen(salonId: String, open: Boolean) {
        viewModelScope.launch {
            repository.toggleSalonOpen(salonId, open)
                .onFailure { _actionError.value = it.message }
        }
    }

    fun addBarber(
        salonId: String,
        name: String,
        nameAr: String,
        staffEmail: String,
        openHour: Int,
        closeHour: Int,
        assignedServiceIds: List<String>,
        onCreated: (StaffInvite) -> Unit
    ) {
        viewModelScope.launch {
            _actionLoading.value = true
            _actionError.value = null
            val result = repository.addBarber(
                salonId, currentUserId, name, nameAr, staffEmail, openHour, closeHour, assignedServiceIds
            )
            _actionLoading.value = false
            result
                .onSuccess { (_, invite) -> onCreated(invite) }
                .onFailure { _actionError.value = it.message }
        }
    }

    fun updateBarberStatus(salonId: String, barberId: String, active: Boolean?, available: Boolean, paused: Boolean) {
        viewModelScope.launch {
            repository.updateBarberStatus(salonId, barberId, active, available, paused)
                .onFailure { _actionError.value = it.message }
        }
    }

    fun saveService(salonId: String, service: BarberService, onSaved: () -> Unit) {
        viewModelScope.launch {
            _actionLoading.value = true
            val result = repository.saveService(salonId, currentUserId, service)
            _actionLoading.value = false
            result
                .onSuccess { onSaved() }
                .onFailure { _actionError.value = it.message }
        }
    }

    fun toggleServiceActive(salonId: String, serviceId: String, active: Boolean) {
        viewModelScope.launch {
            repository.toggleServiceActive(salonId, serviceId, active)
                .onFailure { _actionError.value = it.message }
        }
    }

    fun addWalkIn(
        salon: Salon,
        barber: Barber,
        service: BarberService,
        customerName: String,
        notes: String,
        actorRole: UserRole,
        onAdded: () -> Unit
    ) {
        viewModelScope.launch {
            _actionLoading.value = true
            _actionError.value = null
            val result = repository.addWalkIn(salon, barber, service, customerName, notes, currentUserId, actorRole)
            _actionLoading.value = false
            result
                .onSuccess { onAdded() }
                .onFailure { _actionError.value = it.message }
        }
    }

    fun updateBookingStatus(booking: Booking, newStatus: BookingStatus, actorRole: UserRole) {
        viewModelScope.launch {
            _actionError.value = null
            repository.updateBookingStatus(booking, newStatus, currentUserId, actorRole)
                .onFailure { _actionError.value = it.message ?: "INVALID_STATE_TRANSITION" }
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(currentUserId, notificationId)
        }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch {
            repository.markAllNotificationsRead(currentUserId)
        }
    }

    fun observeSingleBooking(bookingId: String): Flow<Booking?> = repository.observeBooking(bookingId)

    companion object {
        private const val TAG = "DawrakSessionVM"
    }
}
