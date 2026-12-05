package com.dawrak.app.ui.customer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dawrak.app.core.AppLanguage
import com.dawrak.app.core.LocalAppLanguage
import com.dawrak.app.core.dawrakString
import com.dawrak.app.data.model.BarberQueueState
import com.dawrak.app.data.model.Booking
import com.dawrak.app.data.model.BookingStatus
import com.dawrak.app.ui.components.BookingStatusBadge
import com.dawrak.app.ui.components.ConfirmActionDialog
import com.dawrak.app.ui.components.DawrakCard
import com.dawrak.app.ui.components.DawrakLoadingState
import com.dawrak.app.ui.theme.DawrakThemeTokens
import com.dawrak.app.ui.theme.JetBrainsMonoFontFamily
import com.dawrak.app.utils.CairoTimeUtils
import com.example.R

@Composable
fun LiveQueueTrackingScreen(
    booking: Booking?,
    queueState: BarberQueueState?,
    onCancelBooking: (Booking) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val isArabic = LocalAppLanguage.current == AppLanguage.ARABIC
    val tokens = DawrakThemeTokens.colors
    var showCancelConfirm by remember { mutableStateOf(false) }

    if (booking == null) {
        DawrakLoadingState()
        return
    }

    val status = booking.parsedStatus()
    val ticketSummary = queueState?.tickets?.firstOrNull { it.bookingId == booking.id }
    val customersAhead = when {
        status == BookingStatus.IN_PROGRESS || status == BookingStatus.CALLED -> 0
        ticketSummary != null -> ticketSummary.customersAhead
        else -> 0
    }
    val waitMinutes = when {
        status == BookingStatus.IN_PROGRESS || status == BookingStatus.CALLED -> 0
        ticketSummary != null -> ticketSummary.estimatedWaitMinutes
        else -> ((booking.estimatedStartMillis - CairoTimeUtils.nowMillis()) / 60_000L).toInt().coerceAtLeast(0)
    }
    val expectedStart = ticketSummary?.estimatedStartMillis?.takeIf { it > 0L }
        ?: booking.estimatedStartMillis.takeIf { it > 0L }
        ?: booking.scheduledStartMillis

    val headlineTurnMessage = when {
        status == BookingStatus.IN_PROGRESS || status == BookingStatus.CALLED -> dawrakString(R.string.your_turn_now)
        customersAhead == 0 -> dawrakString(R.string.no_one_ahead)
        customersAhead == 1 -> dawrakString(R.string.one_person_ahead)
        else -> dawrakString(R.string.people_ahead_format, customersAhead)
    }

    val progress = when {
        status == BookingStatus.COMPLETED -> 1f
        status == BookingStatus.IN_PROGRESS -> 0.92f
        status == BookingStatus.CALLED -> 0.85f
        status.isTerminal -> 0f
        else -> (1f - (customersAhead / 6f)).coerceIn(0.15f, 0.80f)
    }

    if (showCancelConfirm) {
        ConfirmActionDialog(
            title = dawrakString(R.string.cancel_booking),
            message = dawrakString(R.string.cancel_booking_confirm),
            confirmLabel = dawrakString(R.string.confirm_cancel),
            dismissLabel = dawrakString(R.string.keep_booking),
            isDestructive = true,
            onConfirm = {
                showCancelConfirm = false
                onCancelBooking(booking)
            },
            onDismiss = { showCancelConfirm = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("live_queue_tracking_screen"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("live_tracking_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = dawrakString(R.string.back_action))
            }
            Text(
                text = dawrakString(R.string.live_tracking_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }

        // Delay Warning Banner
        if (queueState?.delayed == true && !status.isTerminal) {
            Surface(
                color = tokens.warningContainer,
                border = BorderStroke(1.dp, tokens.warning),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("queue_delay_warning_banner")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = tokens.warning)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = dawrakString(R.string.queue_delayed_warning),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Flagship Ticket Hero Card
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(2.dp, tokens.gold),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("live_ticket_hero_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                BookingStatusBadge(status = status)
                Spacer(Modifier.height(12.dp))
                Text(
                    text = dawrakString(R.string.ticket_number_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = booking.ticketNumber,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 48.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = tokens.gold,
                    modifier = Modifier.testTag("live_ticket_number")
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = headlineTurnMessage,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = if (status == BookingStatus.IN_PROGRESS || status == BookingStatus.CALLED) {
                        tokens.success
                    } else MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(14.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp),
                    color = tokens.gold,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }
        }

        // Live Wait & Start Time Metrics
        if (!status.isTerminal) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DawrakCard(modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.AccessTime, contentDescription = null, tint = tokens.gold, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = dawrakString(R.string.estimated_wait),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = dawrakString(R.string.minutes_format, waitMinutes),
                        style = MaterialTheme.typography.titleLarge,
                        color = tokens.gold,
                        fontWeight = FontWeight.Bold
                    )
                }

                DawrakCard(modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.People, contentDescription = null, tint = tokens.gold, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = dawrakString(R.string.expected_start_time),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = CairoTimeUtils.formatTime(expectedStart, isArabic),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Booking Metadata Card
        DawrakCard(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.ContentCut, contentDescription = null, tint = tokens.gold)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = booking.localizedSalonName(isArabic),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${booking.barberName} • ${booking.localizedServiceName(isArabic)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = tokens.cardBorder)
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = dawrakString(R.string.minutes_format, booking.serviceDurationSnapshot),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = dawrakString(R.string.egp_format, booking.servicePriceSnapshot),
                    style = MaterialTheme.typography.titleSmall,
                    color = tokens.gold,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(8.dp))
            val lastUpdated = queueState?.lastUpdatedMillis?.takeIf { it > 0L } ?: CairoTimeUtils.nowMillis()
            Text(
                text = dawrakString(R.string.last_updated_format, CairoTimeUtils.formatTime(lastUpdated, isArabic)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = dawrakString(R.string.estimate_disclaimer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Cancel Booking CTA (only while non-terminal and not already in progress)
        if (!status.isTerminal && status != BookingStatus.IN_PROGRESS) {
            OutlinedButton(
                onClick = { showCancelConfirm = true },
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, tokens.error),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = tokens.error),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("live_tracking_cancel_button")
            ) {
                Text(dawrakString(R.string.cancel_booking), fontWeight = FontWeight.Bold)
            }
        }
    }
}
