package com.dawrak.app.domain.queue

import com.dawrak.app.data.model.Barber
import com.dawrak.app.data.model.BarberQueueState
import com.dawrak.app.data.model.Booking
import com.dawrak.app.data.model.BookingStatus
import com.dawrak.app.data.model.BookingType
import com.dawrak.app.data.model.QueueTicketSummary
import com.dawrak.app.utils.CairoTimeUtils
import kotlin.math.ceil
import kotlin.math.max

/**
 * Immutable time interval in epoch milliseconds [startMillis, endMillis).
 */
data class BlockedInterval(
    val startMillis: Long,
    val endMillis: Long,
    val reason: String
)

data class QueueCalculationResult(
    val barberId: String,
    val activeBooking: Booking?,
    val activeRemainingMinutes: Int,
    val delayed: Boolean,
    val orderedWaiting: List<QueueTicketSummary>,
    val waitingCount: Int,
    val estimatedWaitMinutesForNewJoiner: Int,
    val expectedStartMillisForNewJoiner: Long,
    val ticketByBookingId: Map<String, QueueTicketSummary>
) {
    fun toBarberQueueState(salonId: String, ownerId: String, paused: Boolean, nowMillis: Long): BarberQueueState {
        return BarberQueueState(
            barberId = barberId,
            salonId = salonId,
            ownerId = ownerId,
            paused = paused,
            delayed = delayed,
            activeBookingId = activeBooking?.id.orEmpty(),
            activeTicketNumber = activeBooking?.ticketNumber.orEmpty(),
            activeStartMillis = activeBooking?.actualStartMillis ?: 0L,
            activeDurationMinutes = activeBooking?.serviceDurationSnapshot ?: 0,
            activeRemainingMinutes = activeRemainingMinutes,
            waitingCount = waitingCount,
            estimatedWaitMinutesForNewJoiner = estimatedWaitMinutesForNewJoiner,
            expectedStartMillisForNewJoiner = expectedStartMillisForNewJoiner,
            tickets = orderedWaiting,
            lastUpdatedMillis = nowMillis
        )
    }
}

/**
 * Deterministic, gap-aware live queue scheduling engine.
 *
 * Rules:
 * 1. Remaining duration of the active IN_PROGRESS service is max(0, expectedEnd - now).
 *    If now > expectedEnd, remaining is 0 and `delayed = true`.
 * 2. Waiting live-queue customers (WAITING, CHECKED_IN, CALLED) are ordered strictly FIFO by queueOrder.
 *    Walk-ins participate in the exact same FIFO queue as app bookings.
 * 3. Fixed RESERVED appointments and barber breaks form immovable blocked windows.
 * 4. Each waiting customer is placed into the earliest available gap >= their serviceDurationSnapshot
 *    without overlapping any fixed appointment or barber break.
 * 5. Waiting times are never negative.
 */
object QueueCalculationEngine {

    private const val ONE_MINUTE_MS = 60_000L

    fun calculateBarberQueue(
        barber: Barber,
        barberBookings: List<Booking>,
        nowMillis: Long,
        newJoinerDurationMinutes: Int = 20
    ): QueueCalculationResult {
        val activeBooking = barberBookings.firstOrNull { it.parsedStatus() == BookingStatus.IN_PROGRESS }

        val activeRemainingMinutes: Int
        val delayed: Boolean
        val activeFinishMillis: Long

        if (activeBooking != null) {
            val start = if (activeBooking.actualStartMillis > 0L) activeBooking.actualStartMillis else nowMillis
            val expectedEnd = start + activeBooking.serviceDurationSnapshot.coerceAtLeast(1) * ONE_MINUTE_MS
            val diffMs = expectedEnd - nowMillis
            if (diffMs < 0L) {
                delayed = true
                activeRemainingMinutes = 0
                activeFinishMillis = nowMillis
            } else {
                delayed = false
                activeRemainingMinutes = ceil(diffMs.toDouble() / ONE_MINUTE_MS).toInt().coerceAtLeast(0)
                activeFinishMillis = expectedEnd
            }
        } else {
            delayed = false
            activeRemainingMinutes = 0
            activeFinishMillis = nowMillis
        }

        // Fixed immovable blocks: upcoming RESERVED appointments + today's barber breaks
        val blockedIntervals = buildBlockedIntervals(
            barber = barber,
            barberBookings = barberBookings,
            nowMillis = nowMillis
        )

        // Eligible FIFO live queue items (app live queue + walk-ins + checked-in appointments)
        val waitingBookings = barberBookings
            .filter { booking ->
                val st = booking.parsedStatus()
                val isLiveQueueEligible = st.isWaitingForService &&
                    (booking.parsedType() != BookingType.APPOINTMENT || st == BookingStatus.CHECKED_IN || st == BookingStatus.CALLED)
                isLiveQueueEligible
            }
            .sortedWith(compareBy<Booking> { it.queueOrder }.thenBy { it.createdAt?.seconds ?: Long.MAX_VALUE }.thenBy { it.id })

        var cursorMillis = max(nowMillis, activeFinishMillis)
        val summaries = mutableListOf<QueueTicketSummary>()
        val summaryMap = mutableMapOf<String, QueueTicketSummary>()

        waitingBookings.forEachIndexed { index, booking ->
            val durationMinutes = booking.serviceDurationSnapshot.coerceAtLeast(1)
            val startMillis = findEarliestGap(
                earliestPossibleMillis = cursorMillis,
                durationMillis = durationMinutes * ONE_MINUTE_MS,
                blockedIntervals = blockedIntervals
            )
            val waitMinutes = max(0, ceil((startMillis - nowMillis).toDouble() / ONE_MINUTE_MS).toInt())
            val summary = QueueTicketSummary(
                bookingId = booking.id,
                ticketNumber = booking.ticketNumber,
                status = booking.status,
                durationMinutes = durationMinutes,
                queueOrder = booking.queueOrder,
                estimatedWaitMinutes = waitMinutes,
                estimatedStartMillis = startMillis,
                customersAhead = index + if (activeBooking != null) 1 else 0
            )
            summaries.add(summary)
            summaryMap[booking.id] = summary
            cursorMillis = startMillis + durationMinutes * ONE_MINUTE_MS
        }

        val nextJoinStart = findEarliestGap(
            earliestPossibleMillis = cursorMillis,
            durationMillis = newJoinerDurationMinutes.coerceAtLeast(1) * ONE_MINUTE_MS,
            blockedIntervals = blockedIntervals
        )
        val nextJoinWaitMinutes = max(0, ceil((nextJoinStart - nowMillis).toDouble() / ONE_MINUTE_MS).toInt())

        return QueueCalculationResult(
            barberId = barber.id,
            activeBooking = activeBooking,
            activeRemainingMinutes = activeRemainingMinutes,
            delayed = delayed,
            orderedWaiting = summaries,
            waitingCount = summaries.size,
            estimatedWaitMinutesForNewJoiner = nextJoinWaitMinutes,
            expectedStartMillisForNewJoiner = nextJoinStart,
            ticketByBookingId = summaryMap
        )
    }

    /**
     * Convenience calculation for a customer previewing joining a barber's queue with a specific service duration.
     */
    fun estimateWaitForNewCustomer(
        barber: Barber,
        barberBookings: List<Booking>,
        serviceDurationMinutes: Int,
        nowMillis: Long
    ): Pair<Int, Long> {
        val result = calculateBarberQueue(
            barber = barber,
            barberBookings = barberBookings,
            nowMillis = nowMillis,
            newJoinerDurationMinutes = serviceDurationMinutes
        )
        return result.estimatedWaitMinutesForNewJoiner to result.expectedStartMillisForNewJoiner
    }

    internal fun buildBlockedIntervals(
        barber: Barber,
        barberBookings: List<Booking>,
        nowMillis: Long
    ): List<BlockedInterval> {
        val intervals = mutableListOf<BlockedInterval>()

        // Reserved future appointments (not yet checked in or started)
        barberBookings
            .filter { it.parsedStatus() == BookingStatus.RESERVED && it.scheduledStartMillis > 0L }
            .forEach { appt ->
                val end = appt.scheduledStartMillis + appt.serviceDurationSnapshot.coerceAtLeast(1) * ONE_MINUTE_MS
                if (end > nowMillis) {
                    intervals.add(
                        BlockedInterval(
                            startMillis = appt.scheduledStartMillis,
                            endMillis = end,
                            reason = "APPOINTMENT:${appt.id}"
                        )
                    )
                }
            }

        // Today's barber breaks in Africa/Cairo timezone
        val todayDateKey = CairoTimeUtils.dateKeyFromMillis(nowMillis)
        barber.breaks().forEach { brk ->
            val breakStart = CairoTimeUtils.dateAndTimeToMillis(todayDateKey, brk.startHour, brk.startMinute)
            val breakEnd = CairoTimeUtils.dateAndTimeToMillis(todayDateKey, brk.endHour, brk.endMinute)
            if (breakEnd > nowMillis && breakEnd > breakStart) {
                intervals.add(
                    BlockedInterval(
                        startMillis = breakStart,
                        endMillis = breakEnd,
                        reason = "BREAK:${brk.label}"
                    )
                )
            }
        }

        return intervals.sortedBy { it.startMillis }
    }

    /**
     * Finds the earliest start timestamp >= earliestPossibleMillis where [start, start + durationMillis)
     * does not overlap any blocked interval.
     */
    internal fun findEarliestGap(
        earliestPossibleMillis: Long,
        durationMillis: Long,
        blockedIntervals: List<BlockedInterval>
    ): Long {
        var candidateStart = earliestPossibleMillis
        for (block in blockedIntervals) {
            val candidateEnd = candidateStart + durationMillis
            if (candidateEnd <= block.startMillis) {
                // Fits strictly before this block
                break
            }
            if (candidateStart < block.endMillis && candidateEnd > block.startMillis) {
                // Overlaps this block — shift candidate to right after the block ends
                candidateStart = max(candidateStart, block.endMillis)
            }
        }
        return candidateStart
    }
}
