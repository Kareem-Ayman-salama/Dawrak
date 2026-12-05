package com.dawrak.app.ui.barber

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.unit.dp
import com.dawrak.app.core.AppLanguage
import com.dawrak.app.core.LocalAppLanguage
import com.dawrak.app.core.dawrakString
import com.dawrak.app.data.model.Barber
import com.dawrak.app.data.model.BarberService
import com.dawrak.app.data.model.Booking
import com.dawrak.app.data.model.BookingStatus
import com.dawrak.app.data.model.BookingType
import com.dawrak.app.ui.components.BookingStatusBadge
import com.dawrak.app.ui.components.DawrakCard
import com.dawrak.app.ui.components.DawrakSectionHeader
import com.dawrak.app.ui.components.StatusPill
import com.dawrak.app.ui.customer.localizedErrorMessage
import com.dawrak.app.ui.owner.AddWalkInDialog
import com.dawrak.app.ui.theme.DawrakThemeTokens
import com.dawrak.app.ui.theme.JetBrainsMonoFontFamily
import com.dawrak.app.ui.viewmodel.SalonDetailBundle
import com.dawrak.app.utils.CairoTimeUtils
import com.example.R

/**
 * Simplified, oversized shop-floor Barber / Staff Mode scoped to the barber's own queue.
 */
@Composable
fun BarberModeScreen(
    detail: SalonDetailBundle,
    linkedBarberId: String,
    bookings: List<Booking>,
    errorMessage: String?,
    onToggleAvailabilityAndPause: (Barber, available: Boolean, paused: Boolean) -> Unit,
    onUpdateBookingStatus: (Booking, BookingStatus) -> Unit,
    onAddWalkIn: (Barber, BarberService, customerName: String, notes: String) -> Unit
) {
    val isArabic = LocalAppLanguage.current == AppLanguage.ARABIC
    val tokens = DawrakThemeTokens.colors
    val myBarber = detail.barbers.firstOrNull { it.id == linkedBarberId } ?: detail.barbers.firstOrNull()
    val activeServices = detail.services.filter { it.active }
    var showWalkInDialog by remember { mutableStateOf(false) }

    if (myBarber == null) {
        Column(modifier = Modifier.fillMaxSize().padding(24.dp)) {
            Text(dawrakString(R.string.barber_no_active_customer), style = MaterialTheme.typography.titleMedium)
        }
        return
    }

    val myBookings = remember(bookings, myBarber.id) {
        bookings.filter { it.barberId == myBarber.id }
    }
    val currentCustomer = myBookings.firstOrNull { it.parsedStatus() == BookingStatus.IN_PROGRESS }
    val waitingQueue = myBookings
        .filter { it.parsedStatus().isWaitingForService }
        .sortedBy { it.queueOrder }
    val nextCustomer = waitingQueue.firstOrNull()
    val todayAppointments = myBookings
        .filter { it.parsedType() == BookingType.APPOINTMENT && it.parsedStatus() == BookingStatus.RESERVED }
        .sortedBy { it.scheduledStartMillis }
    val completedToday = myBookings
        .filter { it.parsedStatus() == BookingStatus.COMPLETED }
        .sortedByDescending { it.actualEndMillis }

    if (showWalkInDialog && activeServices.isNotEmpty()) {
        AddWalkInDialog(
            barbers = listOf(myBarber),
            initialBarber = myBarber,
            services = activeServices,
            allowBarberSelection = false,
            onConfirm = { barber, service, name, notes ->
                showWalkInDialog = false
                onAddWalkIn(barber, service, name, notes)
            },
            onDismiss = { showWalkInDialog = false }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("barber_mode_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Barber Header + Availability & Pause Controls
        item {
            DawrakCard(borderColor = tokens.gold, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = myBarber.localizedName(isArabic),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = detail.salon?.localizedName(isArabic).orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = dawrakString(if (myBarber.available) R.string.barber_available else R.string.barber_offline),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (myBarber.available) tokens.success else tokens.error
                        )
                        Switch(
                            checked = myBarber.available,
                            onCheckedChange = { avail -> onToggleAvailabilityAndPause(myBarber, avail, myBarber.paused) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = tokens.onGold,
                                checkedTrackColor = tokens.gold
                            ),
                            modifier = Modifier.testTag("barber_availability_switch")
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { showWalkInDialog = true },
                        enabled = activeServices.isNotEmpty(),
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.buttonColors(containerColor = tokens.gold, contentColor = tokens.onGold),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("barber_add_walkin_button")
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(dawrakString(R.string.quick_add_walkin), fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { onToggleAvailabilityAndPause(myBarber, myBarber.available, !myBarber.paused) },
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, if (myBarber.paused) tokens.success else tokens.warning),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("barber_pause_button")
                    ) {
                        Icon(
                            imageVector = if (myBarber.paused) Icons.Default.PlayArrow else Icons.Default.Pause,
                            contentDescription = null,
                            tint = if (myBarber.paused) tokens.success else tokens.warning
                        )
                    }
                }
            }
        }

        if (errorMessage != null) {
            item {
                Surface(color = tokens.errorContainer, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = localizedErrorMessage(errorMessage),
                        color = tokens.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        // Oversized Current Customer Card
        item {
            DawrakSectionHeader(title = dawrakString(R.string.barber_current_customer))
            Spacer(Modifier.height(6.dp))
            if (currentCustomer == null) {
                DawrakCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = dawrakString(R.string.barber_no_active_customer),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                DawrakCard(
                    borderColor = tokens.success,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("barber_current_customer_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = currentCustomer.ticketNumber,
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = tokens.gold
                        )
                        BookingStatusBadge(status = BookingStatus.IN_PROGRESS)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = currentCustomer.customerDisplayName,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${currentCustomer.localizedServiceName(isArabic)} • ${dawrakString(R.string.minutes_format, currentCustomer.serviceDurationSnapshot)} • ${dawrakString(R.string.egp_format, currentCustomer.servicePriceSnapshot)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = { onUpdateBookingStatus(currentCustomer, BookingStatus.COMPLETED) },
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(containerColor = tokens.success, contentColor = tokens.onGold),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("barber_complete_service_button")
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(dawrakString(R.string.action_complete_service), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Next Customer Action Card
        item {
            DawrakSectionHeader(title = "${dawrakString(R.string.barber_next_customer)} (${waitingQueue.size})")
            Spacer(Modifier.height(6.dp))
            if (nextCustomer == null) {
                DawrakCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = dawrakString(R.string.barber_no_waiting_customer),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                DawrakCard(
                    borderColor = tokens.gold,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("barber_next_customer_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = nextCustomer.ticketNumber,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = tokens.gold
                            )
                            Text(
                                text = nextCustomer.customerDisplayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${nextCustomer.localizedServiceName(isArabic)} • ${dawrakString(R.string.minutes_format, nextCustomer.serviceDurationSnapshot)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        BookingStatusBadge(status = nextCustomer.parsedStatus())
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { onUpdateBookingStatus(nextCustomer, BookingStatus.IN_PROGRESS) },
                        enabled = currentCustomer == null,
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(containerColor = tokens.gold, contentColor = tokens.onGold),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("barber_start_next_button")
                    ) {
                        Text(dawrakString(R.string.action_start_service), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onUpdateBookingStatus(nextCustomer, BookingStatus.SKIPPED) },
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("barber_skip_next_button")
                        ) {
                            Text(dawrakString(R.string.action_skip))
                        }
                        OutlinedButton(
                            onClick = { onUpdateBookingStatus(nextCustomer, BookingStatus.NO_SHOW) },
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("barber_noshow_next_button")
                        ) {
                            Text(dawrakString(R.string.action_no_show))
                        }
                    }
                }
            }
        }

        // Remaining Waiting List
        if (waitingQueue.size > 1) {
            items(waitingQueue.drop(1), key = { it.id }) { item ->
                DawrakCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "${item.ticketNumber} • ${item.customerDisplayName}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${item.localizedServiceName(isArabic)} (${dawrakString(R.string.minutes_format, item.serviceDurationSnapshot)})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        BookingStatusBadge(status = item.parsedStatus())
                    }
                }
            }
        }

        // Today's Appointments
        if (todayAppointments.isNotEmpty()) {
            item { DawrakSectionHeader(title = dawrakString(R.string.barber_today_appointments)) }
            items(todayAppointments, key = { it.id }) { appt ->
                DawrakCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "${CairoTimeUtils.formatTime(appt.scheduledStartMillis, isArabic)} • ${appt.customerDisplayName}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(appt.localizedServiceName(isArabic), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(
                            onClick = { onUpdateBookingStatus(appt, BookingStatus.CHECKED_IN) },
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(dawrakString(R.string.action_mark_arrived))
                        }
                    }
                }
            }
        }

        // Completed Services Today
        if (completedToday.isNotEmpty()) {
            item { DawrakSectionHeader(title = "${dawrakString(R.string.barber_completed_today)} (${completedToday.size})") }
            items(completedToday.take(5), key = { it.id }) { done ->
                DawrakCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${done.ticketNumber} • ${done.customerDisplayName}", style = MaterialTheme.typography.bodyMedium)
                        StatusPill(
                            label = dawrakString(R.string.egp_format, done.servicePriceSnapshot),
                            containerColor = tokens.successContainer,
                            contentColor = tokens.success
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
