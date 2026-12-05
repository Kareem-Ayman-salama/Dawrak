package com.dawrak.app.domain.queue

import com.dawrak.app.data.model.AppointmentSlot
import com.dawrak.app.data.model.Barber
import com.dawrak.app.data.model.Salon
import com.dawrak.app.utils.CairoTimeUtils

data class TimeSlotOption(
    val slotKey: String,
    val dateKey: String,
    val startMillis: Long,
    val endMillis: Long,
    val label: String,
    val available: Boolean
)

/**
 * Generates and validates conflict-free appointment time slots respecting:
 * - Salon working hours & working days
 * - Barber working hours & breaks
 * - Service duration
 * - Existing active appointment slots
 * - No past slots (Africa/Cairo timezone)
 */
object AppointmentSlotEngine {

    private const val SLOT_STEP_MINUTES = 15
    private const val ONE_MINUTE_MS = 60_000L

    fun buildSlotKey(barberId: String, dateKey: String, startHour: Int, startMinute: Int): String {
        val totalMinutes = startHour * 60 + startMinute
        return "${barberId}_${dateKey}_$totalMinutes"
    }

    fun generateAvailableSlots(
        salon: Salon,
        barber: Barber,
        dateKey: String,
        serviceDurationMinutes: Int,
        existingActiveSlots: List<AppointmentSlot>,
        nowMillis: Long,
        isArabic: Boolean = true
    ): List<TimeSlotOption> {
        if (salon.disabled || !barber.active || !barber.available) return emptyList()

        val dayOfWeek = CairoTimeUtils.dayOfWeekFromDateKey(dateKey)
        if (!salon.workingDays.contains(dayOfWeek)) return emptyList()

        val openMinutes = maxOf(salon.openHour * 60 + salon.openMinute, barber.openHour * 60 + barber.openMinute)
        val closeMinutes = minOf(salon.closeHour * 60 + salon.closeMinute, barber.closeHour * 60 + barber.closeMinute)
        val duration = serviceDurationMinutes.coerceAtLeast(5)

        if (closeMinutes - openMinutes < duration) return emptyList()

        val activeBarberSlots = existingActiveSlots.filter {
            it.active && it.barberId == barber.id && it.dateKey == dateKey
        }

        val breaks = barber.breaks().map { brk ->
            CairoTimeUtils.dateAndTimeToMillis(dateKey, brk.startHour, brk.startMinute) to
                CairoTimeUtils.dateAndTimeToMillis(dateKey, brk.endHour, brk.endMinute)
        }

        val options = mutableListOf<TimeSlotOption>()
        var minuteCursor = openMinutes

        while (minuteCursor + duration <= closeMinutes) {
            val hour = minuteCursor / 60
            val minute = minuteCursor % 60
            val startMillis = CairoTimeUtils.dateAndTimeToMillis(dateKey, hour, minute)
            val endMillis = startMillis + duration * ONE_MINUTE_MS

            val isPast = startMillis <= nowMillis + 5 * ONE_MINUTE_MS
            val overlapsBreak = breaks.any { (bStart, bEnd) -> startMillis < bEnd && endMillis > bStart }
            val overlapsExisting = activeBarberSlots.any { slot ->
                startMillis < slot.endMillis && endMillis > slot.startMillis
            }

            if (!isPast && !overlapsBreak) {
                options.add(
                    TimeSlotOption(
                        slotKey = buildSlotKey(barber.id, dateKey, hour, minute),
                        dateKey = dateKey,
                        startMillis = startMillis,
                        endMillis = endMillis,
                        label = CairoTimeUtils.formatTime(startMillis, isArabic),
                        available = !overlapsExisting
                    )
                )
            }
            minuteCursor += SLOT_STEP_MINUTES
        }

        return options
    }

    fun hasConflict(
        barberId: String,
        startMillis: Long,
        durationMinutes: Int,
        existingActiveSlots: List<AppointmentSlot>,
        barber: Barber,
        dateKey: String,
        nowMillis: Long
    ): ValidationOutcome {
        if (startMillis <= nowMillis) {
            return ValidationOutcome.Invalid(ValidationError.PAST_APPOINTMENT)
        }
        val endMillis = startMillis + durationMinutes.coerceAtLeast(1) * ONE_MINUTE_MS
        val overlapsBreak = barber.breaks().any { brk ->
            val bStart = CairoTimeUtils.dateAndTimeToMillis(dateKey, brk.startHour, brk.startMinute)
            val bEnd = CairoTimeUtils.dateAndTimeToMillis(dateKey, brk.endHour, brk.endMinute)
            startMillis < bEnd && endMillis > bStart
        }
        if (overlapsBreak) {
            return ValidationOutcome.Invalid(ValidationError.SLOT_CONFLICT)
        }
        val overlapsExisting = existingActiveSlots.any { slot ->
            slot.active && slot.barberId == barberId && startMillis < slot.endMillis && endMillis > slot.startMillis
        }
        if (overlapsExisting) {
            return ValidationOutcome.Invalid(ValidationError.SLOT_CONFLICT)
        }
        return ValidationOutcome.Valid
    }
}
