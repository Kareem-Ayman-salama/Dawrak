package com.dawrak.app.ui.owner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Queue
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.dawrak.app.data.model.BookingSource
import com.dawrak.app.data.model.BookingStatus
import com.dawrak.app.data.model.UserRole
import com.dawrak.app.ui.components.BookingStatusBadge
import com.dawrak.app.ui.components.DawrakCard
import com.dawrak.app.ui.components.DawrakEmptyState
import com.dawrak.app.ui.components.StatusPill
import com.dawrak.app.ui.customer.localizedErrorMessage
import com.dawrak.app.ui.theme.DawrakThemeTokens
import com.dawrak.app.ui.theme.JetBrainsMonoFontFamily
import com.dawrak.app.ui.viewmodel.SalonDetailBundle
import com.dawrak.app.utils.CairoTimeUtils
import com.example.R

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OwnerQueueAndWalkInScreen(
    detail: SalonDetailBundle,
    bookings: List<Booking>,
    errorMessage: String?,
    onToggleBarberPause: (Barber) -> Unit,
    onUpdateBookingStatus: (Booking, BookingStatus) -> Unit,
    onAddWalkIn: (Barber, BarberService, customerName: String, notes: String) -> Unit
) {
    val isArabic = LocalAppLanguage.current == AppLanguage.ARABIC
    val tokens = DawrakThemeTokens.colors
    val activeBarbers = detail.barbers.filter { it.active }
    val activeServices = detail.services.filter { it.active }

    var selectedBarberId by remember(activeBarbers) {
        mutableStateOf(activeBarbers.firstOrNull()?.id.orEmpty())
    }
    var showWalkInDialog by remember { mutableStateOf(false) }

    val selectedBarber = activeBarbers.firstOrNull { it.id == selectedBarberId } ?: activeBarbers.firstOrNull()
    val barberQueueBookings = remember(bookings, selectedBarber) {
        if (selectedBarber == null) emptyList()
        else bookings
            .filter { it.barberId == selectedBarber.id && it.parsedStatus().isActiveQueueItem }
            .sortedWith(compareBy<Booking> { it.parsedStatus() != BookingStatus.IN_PROGRESS }.thenBy { it.queueOrder })
    }
    val hasInProgress = barberQueueBookings.any { it.parsedStatus() == BookingStatus.IN_PROGRESS }

    if (showWalkInDialog && selectedBarber != null && activeServices.isNotEmpty()) {
        AddWalkInDialog(
            barbers = activeBarbers,
            initialBarber = selectedBarber,
            services = activeServices,
            allowBarberSelection = true,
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
            .testTag("owner_queue_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = dawrakString(R.string.quick_manage_queue),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Button(
                    onClick = { showWalkInDialog = true },
                    enabled = selectedBarber != null && activeServices.isNotEmpty(),
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.gold, contentColor = tokens.onGold),
                    modifier = Modifier.testTag("queue_add_walkin_button")
                ) {
                    Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(dawrakString(R.string.quick_add_walkin))
                }
            }
        }

        // Per-barber tabs
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(activeBarbers, key = { it.id }) { barber ->
                    val count = detail.queueStates[barber.id]?.waitingCount ?: 0
                    FilterChip(
                        selected = barber.id == selectedBarber?.id,
                        onClick = { selectedBarberId = barber.id },
                        label = { Text("${barber.localizedName(isArabic)} ($count)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = tokens.gold,
                            selectedLabelColor = tokens.onGold
                        ),
                        modifier = Modifier.testTag("queue_barber_tab_${barber.id}")
                    )
                }
            }
        }

        // Selected barber pause/resume bar
        if (selectedBarber != null) {
            item {
                val qState = detail.queueStates[selectedBarber.id]
                DawrakCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedBarber.localizedName(isArabic),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${dawrakString(R.string.waiting_count_format, qState?.waitingCount ?: 0)} • ${dawrakString(R.string.minutes_format, qState?.estimatedWaitMinutesForNewJoiner ?: 0)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.gold
                            )
                        }
                        OutlinedButton(
                            onClick = { onToggleBarberPause(selectedBarber) },
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, if (selectedBarber.paused) tokens.success else tokens.warning),
                            modifier = Modifier.testTag("toggle_barber_pause_${selectedBarber.id}")
                        ) {
                            Icon(
                                imageVector = if (selectedBarber.paused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                contentDescription = null,
                                tint = if (selectedBarber.paused) tokens.success else tokens.warning,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = dawrakString(if (selectedBarber.paused) R.string.action_resume_queue else R.string.action_pause_queue),
                                color = if (selectedBarber.paused) tokens.success else tokens.warning
                            )
                        }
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

        if (barberQueueBookings.isEmpty()) {
            item {
                DawrakEmptyState(
                    icon = Icons.Default.Queue,
                    title = dawrakString(R.string.barber_no_waiting_customer),
                    subtitle = dawrakString(R.string.add_walkin_title),
                    actionLabel = dawrakString(R.string.quick_add_walkin),
                    onAction = { showWalkInDialog = true }
                )
            }
        } else {
            items(barberQueueBookings, key = { it.id }) { booking ->
                StaffQueueBookingCard(
                    booking = booking,
                    isArabic = isArabic,
                    barberHasInProgress = hasInProgress,
                    onUpdateStatus = { newStatus -> onUpdateBookingStatus(booking, newStatus) }
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StaffQueueBookingCard(
    booking: Booking,
    isArabic: Boolean,
    barberHasInProgress: Boolean,
    onUpdateStatus: (BookingStatus) -> Unit
) {
    val tokens = DawrakThemeTokens.colors
    val status = booking.parsedStatus()
    val sourceRes = when (booking.parsedSource()) {
        BookingSource.APP -> R.string.source_app
        BookingSource.WALK_IN -> R.string.source_walkin
        BookingSource.MANUAL_APPOINTMENT -> R.string.source_manual
    }

    DawrakCard(
        borderColor = if (status == BookingStatus.IN_PROGRESS) tokens.success else tokens.cardBorder,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("staff_booking_card_${booking.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = booking.ticketNumber,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = tokens.gold
                )
                StatusPill(
                    label = dawrakString(sourceRes),
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            BookingStatusBadge(status = status)
        }

        Spacer(Modifier.height(6.dp))
        Text(
            text = booking.customerDisplayName.ifBlank { booking.ticketNumber },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "${booking.localizedServiceName(isArabic)} • ${dawrakString(R.string.minutes_format, booking.serviceDurationSnapshot)} • ${dawrakString(R.string.egp_format, booking.servicePriceSnapshot)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (booking.notes.isNotBlank()) {
            Text(
                text = booking.notes,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.gold
            )
        }
        if (booking.actualStartMillis > 0L) {
            Text(
                text = CairoTimeUtils.formatTime(booking.actualStartMillis, isArabic),
                style = MaterialTheme.typography.labelSmall,
                color = tokens.success
            )
        }

        Spacer(Modifier.height(10.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (status == BookingStatus.IN_PROGRESS) {
                Button(
                    onClick = { onUpdateStatus(BookingStatus.COMPLETED) },
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.success, contentColor = tokens.onGold),
                    modifier = Modifier.testTag("action_complete_${booking.id}")
                ) {
                    Text(dawrakString(R.string.action_complete_service), fontWeight = FontWeight.Bold)
                }
            } else {
                if (status == BookingStatus.WAITING) {
                    OutlinedButton(
                        onClick = { onUpdateStatus(BookingStatus.CHECKED_IN) },
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.testTag("action_checkin_${booking.id}")
                    ) {
                        Text(dawrakString(R.string.action_mark_arrived))
                    }
                }
                if (status == BookingStatus.WAITING || status == BookingStatus.CHECKED_IN) {
                    OutlinedButton(
                        onClick = { onUpdateStatus(BookingStatus.CALLED) },
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.testTag("action_call_${booking.id}")
                    ) {
                        Text(dawrakString(R.string.action_call_customer))
                    }
                }
                Button(
                    onClick = { onUpdateStatus(BookingStatus.IN_PROGRESS) },
                    enabled = !barberHasInProgress,
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.gold, contentColor = tokens.onGold),
                    modifier = Modifier.testTag("action_start_${booking.id}")
                ) {
                    Text(dawrakString(R.string.action_start_service), fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { onUpdateStatus(BookingStatus.SKIPPED) },
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.testTag("action_skip_${booking.id}")
                ) {
                    Text(dawrakString(R.string.action_skip))
                }
                OutlinedButton(
                    onClick = { onUpdateStatus(BookingStatus.NO_SHOW) },
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.testTag("action_noshow_${booking.id}")
                ) {
                    Text(dawrakString(R.string.action_no_show))
                }
                TextButton(
                    onClick = { onUpdateStatus(BookingStatus.CANCELLED) },
                    modifier = Modifier.testTag("action_cancel_${booking.id}")
                ) {
                    Text(dawrakString(R.string.cancel_booking), color = tokens.error)
                }
            }
        }
    }
}

@Composable
fun AddWalkInDialog(
    barbers: List<Barber>,
    initialBarber: Barber,
    services: List<BarberService>,
    allowBarberSelection: Boolean,
    onConfirm: (Barber, BarberService, customerName: String, notes: String) -> Unit,
    onDismiss: () -> Unit
) {
    val isArabic = LocalAppLanguage.current == AppLanguage.ARABIC
    val tokens = DawrakThemeTokens.colors
    var selectedBarberId by remember { mutableStateOf(initialBarber.id) }
    var selectedServiceId by remember { mutableStateOf(services.firstOrNull()?.id.orEmpty()) }
    var customerName by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    val chosenBarber = barbers.firstOrNull { it.id == selectedBarberId } ?: initialBarber
    val chosenService = services.firstOrNull { it.id == selectedServiceId } ?: services.first()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dawrakString(R.string.add_walkin_title), style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = customerName,
                    onValueChange = { customerName = it },
                    label = { Text(dawrakString(R.string.walkin_customer_name)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("walkin_name_input")
                )

                if (allowBarberSelection && barbers.size > 1) {
                    Text(dawrakString(R.string.select_barber_title), style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(barbers, key = { it.id }) { b ->
                            FilterChip(
                                selected = b.id == selectedBarberId,
                                onClick = { selectedBarberId = b.id },
                                label = { Text(b.localizedName(isArabic)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = tokens.gold,
                                    selectedLabelColor = tokens.onGold
                                )
                            )
                        }
                    }
                }

                Text(dawrakString(R.string.select_service_title), style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(services, key = { it.id }) { s ->
                        FilterChip(
                            selected = s.id == selectedServiceId,
                            onClick = { selectedServiceId = s.id },
                            label = { Text("${s.localizedName(isArabic)} (${s.durationMinutes}m)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = tokens.gold,
                                selectedLabelColor = tokens.onGold
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(dawrakString(R.string.walkin_notes)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(chosenBarber, chosenService, customerName, notes) },
                enabled = customerName.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = tokens.gold, contentColor = tokens.onGold),
                modifier = Modifier.testTag("walkin_confirm_button")
            ) {
                Text(dawrakString(R.string.add_walkin_confirm), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(dawrakString(R.string.cancel_action))
            }
        }
    )
}
