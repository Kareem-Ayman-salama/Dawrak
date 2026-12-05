package com.dawrak.app.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole {
    CUSTOMER,
    OWNER,
    BARBER;

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CUSTOMER
    }
}

enum class BookingType {
    LIVE_QUEUE,
    APPOINTMENT,
    WALK_IN;

    companion object {
        fun fromRaw(raw: String?): BookingType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: LIVE_QUEUE
    }
}

enum class BookingSource {
    APP,
    WALK_IN,
    MANUAL_APPOINTMENT;

    companion object {
        fun fromRaw(raw: String?): BookingSource =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: APP
    }
}

enum class BookingStatus {
    RESERVED,
    WAITING,
    CHECKED_IN,
    CALLED,
    IN_PROGRESS,
    COMPLETED,
    CANCELLED,
    SKIPPED,
    NO_SHOW;

    val isTerminal: Boolean
        get() = this == COMPLETED || this == CANCELLED || this == SKIPPED || this == NO_SHOW

    val isActiveQueueItem: Boolean
        get() = this == WAITING || this == CHECKED_IN || this == CALLED || this == IN_PROGRESS

    val isWaitingForService: Boolean
        get() = this == WAITING || this == CHECKED_IN || this == CALLED

    companion object {
        fun fromRaw(raw: String?): BookingStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: WAITING
    }
}

enum class NotificationType {
    BOOKING_CONFIRMED,
    APPOINTMENT_REMINDER,
    TWO_CUSTOMERS_REMAINING,
    TURN_APPROACHING,
    TURN_READY,
    QUEUE_DELAY,
    BOOKING_CANCELLED,
    SALON_CLOSED;

    companion object {
        fun fromRaw(raw: String?): NotificationType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BOOKING_CONFIRMED
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val uid: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val phone: String = "",
    val role: String = UserRole.CUSTOMER.name,
    val preferredLanguage: String = "ar",
    val managedSalonId: String = "",
    val linkedBarberId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedRole(): UserRole = UserRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class SavedSalonRef(
    @DocumentId val salonId: String = "",
    val salonCode: String = "",
    val salonNameEn: String = "",
    val salonNameAr: String = "",
    @ServerTimestamp val addedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WorkingHours(
    val openHour: Int = 10,
    val openMinute: Int = 0,
    val closeHour: Int = 23,
    val closeMinute: Int = 0,
    val workingDays: List<Int> = listOf(1, 2, 3, 4, 5, 6, 7)
) {
    val openTotalMinutes: Int get() = openHour * 60 + openMinute
    val closeTotalMinutes: Int get() = closeHour * 60 + closeMinute
}

@Keep
@IgnoreExtraProperties
data class BarberBreak(
    val startHour: Int = 15,
    val startMinute: Int = 0,
    val endHour: Int = 15,
    val endMinute: Int = 30,
    val label: String = "Break"
) {
    val startTotalMinutes: Int get() = startHour * 60 + startMinute
    val endTotalMinutes: Int get() = endHour * 60 + endMinute
}

@Keep
@IgnoreExtraProperties
data class Salon(
    @DocumentId val id: String = "",
    val salonCode: String = "",
    val nameEn: String = "",
    val nameAr: String = "",
    val address: String = "",
    val contactPhone: String = "",
    val ownerId: String = "",
    val staffUids: List<String> = emptyList(),
    val open: Boolean = true,
    val disabled: Boolean = false,
    val openHour: Int = 10,
    val openMinute: Int = 0,
    val closeHour: Int = 23,
    val closeMinute: Int = 0,
    val workingDays: List<Int> = listOf(1, 2, 3, 4, 5, 6, 7),
    val barberCount: Int = 0,
    val ticketSequence: Long = 0L,
    val imageUri: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun workingHours(): WorkingHours = WorkingHours(
        openHour = openHour,
        openMinute = openMinute,
        closeHour = closeHour,
        closeMinute = closeMinute,
        workingDays = workingDays
    )

    fun localizedName(isArabic: Boolean): String =
        if (isArabic && nameAr.isNotBlank()) nameAr else nameEn.ifBlank { nameAr }
}

@Keep
@IgnoreExtraProperties
data class Barber(
    @DocumentId val id: String = "",
    val salonId: String = "",
    val ownerId: String = "",
    val name: String = "",
    val nameAr: String = "",
    val staffUid: String = "",
    val staffEmail: String = "",
    val active: Boolean = true,
    val available: Boolean = true,
    val paused: Boolean = false,
    val openHour: Int = 10,
    val openMinute: Int = 0,
    val closeHour: Int = 23,
    val closeMinute: Int = 0,
    val breakStartHour: Int = 15,
    val breakStartMinute: Int = 0,
    val breakEndHour: Int = 15,
    val breakEndMinute: Int = 30,
    val hasBreak: Boolean = true,
    val assignedServiceIds: List<String> = emptyList(),
    val avatarInitials: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun localizedName(isArabic: Boolean): String =
        if (isArabic && nameAr.isNotBlank()) nameAr else name.ifBlank { nameAr }

    fun workingHours(): WorkingHours = WorkingHours(
        openHour = openHour,
        openMinute = openMinute,
        closeHour = closeHour,
        closeMinute = closeMinute
    )

    fun breaks(): List<BarberBreak> = if (hasBreak) {
        listOf(BarberBreak(breakStartHour, breakStartMinute, breakEndHour, breakEndMinute))
    } else emptyList()
}

@Keep
@IgnoreExtraProperties
data class BarberService(
    @DocumentId val id: String = "",
    val salonId: String = "",
    val ownerId: String = "",
    val nameEn: String = "",
    val nameAr: String = "",
    val durationMinutes: Int = 20,
    val priceEgp: Int = 100,
    val active: Boolean = true,
    val eligibleBarberIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun localizedName(isArabic: Boolean): String =
        if (isArabic && nameAr.isNotBlank()) nameAr else nameEn.ifBlank { nameAr }
}

@Keep
@IgnoreExtraProperties
data class Booking(
    @DocumentId val id: String = "",
    val ticketNumber: String = "",
    val salonId: String = "",
    val salonNameEn: String = "",
    val salonNameAr: String = "",
    val barberId: String = "",
    val barberName: String = "",
    val customerId: String = "",
    val customerDisplayName: String = "",
    val salonOwnerId: String = "",
    val salonStaffUids: List<String> = emptyList(),
    val serviceId: String = "",
    val serviceNameEn: String = "",
    val serviceNameAr: String = "",
    val bookingType: String = BookingType.LIVE_QUEUE.name,
    val bookingSource: String = BookingSource.APP.name,
    val status: String = BookingStatus.WAITING.name,
    val queueOrder: Long = 0L,
    val serviceDurationSnapshot: Int = 20,
    val servicePriceSnapshot: Int = 100,
    val scheduledStartMillis: Long = 0L,
    val estimatedStartMillis: Long = 0L,
    val checkInMillis: Long = 0L,
    val actualStartMillis: Long = 0L,
    val actualEndMillis: Long = 0L,
    val notes: String = "",
    val slotKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedStatus(): BookingStatus = BookingStatus.fromRaw(status)
    fun parsedType(): BookingType = BookingType.fromRaw(bookingType)
    fun parsedSource(): BookingSource = BookingSource.fromRaw(bookingSource)

    fun localizedSalonName(isArabic: Boolean): String =
        if (isArabic && salonNameAr.isNotBlank()) salonNameAr else salonNameEn.ifBlank { salonNameAr }

    fun localizedServiceName(isArabic: Boolean): String =
        if (isArabic && serviceNameAr.isNotBlank()) serviceNameAr else serviceNameEn.ifBlank { serviceNameAr }
}

/**
 * Anonymous customer-visible queue item (contains NO customer PII: no name, email, phone, or UID).
 */
@Keep
@IgnoreExtraProperties
data class QueueTicketSummary(
    val bookingId: String = "",
    val ticketNumber: String = "",
    val status: String = BookingStatus.WAITING.name,
    val durationMinutes: Int = 20,
    val queueOrder: Long = 0L,
    val estimatedWaitMinutes: Int = 0,
    val estimatedStartMillis: Long = 0L,
    val customersAhead: Int = 0
)

/**
 * Anonymous live queue summary per barber, readable by signed-in customers without leaking PII.
 */
@Keep
@IgnoreExtraProperties
data class BarberQueueState(
    @DocumentId val barberId: String = "",
    val salonId: String = "",
    val ownerId: String = "",
    val paused: Boolean = false,
    val delayed: Boolean = false,
    val activeBookingId: String = "",
    val activeTicketNumber: String = "",
    val activeStartMillis: Long = 0L,
    val activeDurationMinutes: Int = 0,
    val activeRemainingMinutes: Int = 0,
    val waitingCount: Int = 0,
    val estimatedWaitMinutesForNewJoiner: Int = 0,
    val expectedStartMillisForNewJoiner: Long = 0L,
    val tickets: List<QueueTicketSummary> = emptyList(),
    val lastUpdatedMillis: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

/**
 * Anonymous occupied appointment slot lock document — prevents double-booking and hides customer PII.
 */
@Keep
@IgnoreExtraProperties
data class AppointmentSlot(
    @DocumentId val slotKey: String = "",
    val salonId: String = "",
    val barberId: String = "",
    val dateKey: String = "",
    val startMillis: Long = 0L,
    val endMillis: Long = 0L,
    val bookingId: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StaffInvite(
    @DocumentId val code: String = "",
    val salonId: String = "",
    val salonNameEn: String = "",
    val salonNameAr: String = "",
    val barberId: String = "",
    val barberName: String = "",
    val ownerId: String = "",
    val targetEmail: String = "",
    val redeemed: Boolean = false,
    val redeemedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DawrakNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val salonId: String = "",
    val bookingId: String = "",
    val type: String = NotificationType.BOOKING_CONFIRMED.name,
    val titleAr: String = "",
    val titleEn: String = "",
    val bodyAr: String = "",
    val bodyEn: String = "",
    val read: Boolean = false,
    val createdAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun parsedType(): NotificationType = NotificationType.fromRaw(type)
    fun localizedTitle(isArabic: Boolean): String = if (isArabic) titleAr else titleEn
    fun localizedBody(isArabic: Boolean): String = if (isArabic) bodyAr else bodyEn
}

@Keep
@IgnoreExtraProperties
data class AuditLogEntry(
    @DocumentId val id: String = "",
    val salonId: String = "",
    val actorUid: String = "",
    val actorRole: String = "",
    val action: String = "",
    val targetBookingId: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)
