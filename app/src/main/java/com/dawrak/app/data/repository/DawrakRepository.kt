package com.dawrak.app.data.repository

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
import kotlinx.coroutines.flow.Flow

interface DawrakRepository {
    val isDemoMode: Boolean

    // User & Staff Authorization
    fun observeUserProfile(uid: String): Flow<UserProfile?>
    suspend fun upsertUserProfile(profile: UserProfile): Result<UserProfile>
    suspend fun redeemStaffInvite(
        uid: String,
        email: String,
        inviteCode: String,
        displayName: String
    ): Result<UserProfile>

    // Salons & Customer List
    fun observeSavedSalons(uid: String): Flow<List<Salon>>
    suspend fun lookupSalonByCode(rawCode: String): Result<Salon>
    suspend fun addSavedSalon(uid: String, salon: Salon): Result<Unit>
    suspend fun removeSavedSalon(uid: String, salonId: String): Result<Unit>
    fun observeSalon(salonId: String): Flow<Salon?>
    fun observeSalonBarbers(salonId: String): Flow<List<Barber>>
    fun observeSalonServices(salonId: String): Flow<List<BarberService>>
    fun observeSalonQueueStates(salonId: String): Flow<List<BarberQueueState>>
    fun observeAppointmentSlots(salonId: String, dateKey: String): Flow<List<AppointmentSlot>>

    // Salon Owner Management
    suspend fun createSalon(
        ownerId: String,
        nameEn: String,
        nameAr: String,
        address: String,
        contactPhone: String,
        openHour: Int,
        closeHour: Int,
        workingDays: List<Int>,
        imageUri: String,
        initialServices: List<BarberService>
    ): Result<Salon>

    suspend fun toggleSalonOpen(salonId: String, open: Boolean): Result<Unit>
    suspend fun addBarber(
        salonId: String,
        ownerId: String,
        name: String,
        nameAr: String,
        staffEmail: String,
        openHour: Int,
        closeHour: Int,
        assignedServiceIds: List<String>
    ): Result<Pair<Barber, StaffInvite>>

    suspend fun updateBarberStatus(
        salonId: String,
        barberId: String,
        active: Boolean?,
        available: Boolean,
        paused: Boolean
    ): Result<Unit>

    suspend fun saveService(
        salonId: String,
        ownerId: String,
        service: BarberService
    ): Result<BarberService>

    suspend fun toggleServiceActive(
        salonId: String,
        serviceId: String,
        active: Boolean
    ): Result<Unit>

    fun observeStaffInvites(ownerId: String): Flow<List<StaffInvite>>

    // Bookings & Live Queue Operations
    fun observeCustomerBookings(customerId: String): Flow<List<Booking>>
    fun observeSalonBookings(salonId: String, actorUid: String, isOwner: Boolean): Flow<List<Booking>>
    fun observeBooking(bookingId: String): Flow<Booking?>

    suspend fun joinLiveQueue(
        salon: Salon,
        barber: Barber,
        service: BarberService,
        customerId: String,
        customerName: String
    ): Result<Booking>

    suspend fun bookAppointment(
        salon: Salon,
        barber: Barber,
        service: BarberService,
        customerId: String,
        customerName: String,
        dateKey: String,
        slotStartMillis: Long,
        slotKey: String,
        source: BookingSource = BookingSource.APP,
        notes: String = ""
    ): Result<Booking>

    suspend fun addWalkIn(
        salon: Salon,
        barber: Barber,
        service: BarberService,
        customerName: String,
        notes: String,
        actorUid: String,
        actorRole: UserRole
    ): Result<Booking>

    suspend fun updateBookingStatus(
        booking: Booking,
        newStatus: BookingStatus,
        actorUid: String,
        actorRole: UserRole
    ): Result<Unit>

    // In-App Notifications
    fun observeNotifications(uid: String): Flow<List<DawrakNotification>>
    suspend fun markNotificationRead(uid: String, notificationId: String): Result<Unit>
    suspend fun markAllNotificationsRead(uid: String): Result<Unit>
}
