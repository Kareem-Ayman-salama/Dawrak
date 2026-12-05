package com.dawrak.app.domain.queue

import com.dawrak.app.data.model.Barber
import com.dawrak.app.data.model.Booking
import com.dawrak.app.data.model.BookingStatus
import com.dawrak.app.data.model.Salon
import com.dawrak.app.data.model.UserProfile
import com.dawrak.app.data.model.UserRole

enum class ValidationError {
    INVALID_SALON_CODE,
    SALON_DISABLED,
    SALON_CLOSED,
    BARBER_UNAVAILABLE,
    DUPLICATE_ACTIVE_BOOKING,
    BARBER_ALREADY_IN_SERVICE,
    INVALID_STATE_TRANSITION,
    SLOT_CONFLICT,
    PAST_APPOINTMENT,
    UNAUTHORIZED_ROLE,
    INVALID_SERVICE
}

sealed interface ValidationOutcome {
    data object Valid : ValidationOutcome
    data class Invalid(val error: ValidationError) : ValidationOutcome

    val isValid: Boolean get() = this is Valid
}

/**
 * Authoritative business-rule validator for booking transitions, salon code format,
 * duplicate prevention, single-chair concurrency, and RBAC authorization.
 */
object BookingStateMachine {

    private val SALON_CODE_REGEX = Regex("^[A-Z0-9]{4,10}$")

    private val allowedTransitions: Map<BookingStatus, Set<BookingStatus>> = mapOf(
        BookingStatus.RESERVED to setOf(
            BookingStatus.CHECKED_IN,
            BookingStatus.CALLED,
            BookingStatus.IN_PROGRESS,
            BookingStatus.CANCELLED,
            BookingStatus.NO_SHOW
        ),
        BookingStatus.WAITING to setOf(
            BookingStatus.CHECKED_IN,
            BookingStatus.CALLED,
            BookingStatus.IN_PROGRESS,
            BookingStatus.SKIPPED,
            BookingStatus.CANCELLED,
            BookingStatus.NO_SHOW
        ),
        BookingStatus.CHECKED_IN to setOf(
            BookingStatus.CALLED,
            BookingStatus.IN_PROGRESS,
            BookingStatus.SKIPPED,
            BookingStatus.CANCELLED,
            BookingStatus.NO_SHOW
        ),
        BookingStatus.CALLED to setOf(
            BookingStatus.IN_PROGRESS,
            BookingStatus.SKIPPED,
            BookingStatus.CANCELLED,
            BookingStatus.NO_SHOW
        ),
        BookingStatus.IN_PROGRESS to setOf(
            BookingStatus.COMPLETED,
            BookingStatus.CANCELLED
        ),
        // Terminal states cannot transition further
        BookingStatus.COMPLETED to emptySet(),
        BookingStatus.CANCELLED to emptySet(),
        BookingStatus.SKIPPED to emptySet(),
        BookingStatus.NO_SHOW to emptySet()
    )

    fun normalizeSalonCode(raw: String): String =
        raw.trim().uppercase().removePrefix("DAWRAK:").trim()

    fun isValidSalonCodeFormat(raw: String): Boolean {
        val code = normalizeSalonCode(raw)
        return SALON_CODE_REGEX.matches(code)
    }

    fun canTransition(from: BookingStatus, to: BookingStatus): Boolean {
        if (from.isTerminal) return false
        return allowedTransitions[from]?.contains(to) == true
    }

    fun validateStatusTransition(
        targetBooking: Booking,
        newStatus: BookingStatus,
        barberCurrentBookings: List<Booking>
    ): ValidationOutcome {
        val currentStatus = targetBooking.parsedStatus()
        if (!canTransition(currentStatus, newStatus)) {
            return ValidationOutcome.Invalid(ValidationError.INVALID_STATE_TRANSITION)
        }
        // Prevent a barber from serving two customers simultaneously
        if (newStatus == BookingStatus.IN_PROGRESS) {
            val anotherInProgress = barberCurrentBookings.any {
                it.id != targetBooking.id &&
                    it.barberId == targetBooking.barberId &&
                    it.parsedStatus() == BookingStatus.IN_PROGRESS
            }
            if (anotherInProgress) {
                return ValidationOutcome.Invalid(ValidationError.BARBER_ALREADY_IN_SERVICE)
            }
        }
        return ValidationOutcome.Valid
    }

    fun validateJoinLiveQueue(
        salon: Salon,
        barber: Barber,
        customerId: String,
        existingCustomerBookingsAtSalon: List<Booking>
    ): ValidationOutcome {
        if (salon.disabled) return ValidationOutcome.Invalid(ValidationError.SALON_DISABLED)
        if (!salon.open) return ValidationOutcome.Invalid(ValidationError.SALON_CLOSED)
        if (!barber.active || !barber.available || barber.paused) {
            return ValidationOutcome.Invalid(ValidationError.BARBER_UNAVAILABLE)
        }
        val hasActive = existingCustomerBookingsAtSalon.any {
            it.customerId == customerId &&
                it.salonId == salon.id &&
                it.parsedStatus().isActiveQueueItem
        }
        if (hasActive) {
            return ValidationOutcome.Invalid(ValidationError.DUPLICATE_ACTIVE_BOOKING)
        }
        return ValidationOutcome.Valid
    }

    fun canManageSalon(user: UserProfile, salon: Salon): Boolean {
        return when (user.parsedRole()) {
            UserRole.OWNER -> salon.ownerId == user.uid
            UserRole.BARBER -> salon.ownerId == user.uid || salon.staffUids.contains(user.uid)
            UserRole.CUSTOMER -> false
        }
    }

    fun canManageBarberQueue(user: UserProfile, salon: Salon, barber: Barber): Boolean {
        return when (user.parsedRole()) {
            UserRole.OWNER -> salon.ownerId == user.uid
            UserRole.BARBER -> salon.staffUids.contains(user.uid) &&
                (barber.staffUid == user.uid || user.linkedBarberId == barber.id)
            UserRole.CUSTOMER -> false
        }
    }

    fun canCancelBooking(user: UserProfile, booking: Booking, salon: Salon?): Boolean {
        if (booking.parsedStatus().isTerminal) return false
        if (booking.customerId == user.uid) return true
        if (salon != null && canManageSalon(user, salon)) return true
        return false
    }
}
