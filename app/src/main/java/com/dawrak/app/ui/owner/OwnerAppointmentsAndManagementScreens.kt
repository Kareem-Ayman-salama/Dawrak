package com.dawrak.app.ui.owner

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dawrak.app.core.AppLanguage
import com.dawrak.app.core.LocalAppLanguage
import com.dawrak.app.core.dawrakString
import com.dawrak.app.data.model.Barber
import com.dawrak.app.data.model.BarberService
import com.dawrak.app.data.model.Booking
import com.dawrak.app.data.model.BookingStatus
import com.dawrak.app.data.model.BookingType
import com.dawrak.app.data.model.Salon
import com.dawrak.app.data.model.StaffInvite
import com.dawrak.app.domain.queue.AppointmentSlotEngine
import com.dawrak.app.domain.queue.TimeSlotOption
import com.dawrak.app.ui.components.BookingStatusBadge
import com.dawrak.app.ui.components.DawrakCard
import com.dawrak.app.ui.components.DawrakEmptyState
import com.dawrak.app.ui.components.SalonAvatar
import com.dawrak.app.ui.components.StatusPill
import com.dawrak.app.ui.theme.DawrakThemeTokens
import com.dawrak.app.ui.theme.JetBrainsMonoFontFamily
import com.dawrak.app.ui.viewmodel.SalonDetailBundle
import com.dawrak.app.utils.CairoTimeUtils
import com.dawrak.app.utils.QrCodeUtils
import com.example.R

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OwnerAppointmentsScreen(
    detail: SalonDetailBundle,
    bookings: List<Booking>,
    selectedDateKey: String,
    onSelectDateKey: (String) -> Unit,
    onUpdateBookingStatus: (Booking, BookingStatus) -> Unit,
    onCreateManualAppointment: (Barber, BarberService, customerName: String, TimeSlotOption, notes: String) -> Unit
) {
    val isArabic = LocalAppLanguage.current == AppLanguage.ARABIC
    val tokens = DawrakThemeTokens.colors
    val salon = detail.salon ?: return
    val dateKeys = remember { CairoTimeUtils.upcomingDateKeys(7) }
    var filterBarberId by remember { mutableStateOf("") }
    var showManualDialog by remember { mutableStateOf(false) }

    val appointments = remember(bookings, selectedDateKey, filterBarberId) {
        bookings.filter { b ->
            b.parsedType() == BookingType.APPOINTMENT &&
                (b.scheduledStartMillis == 0L || CairoTimeUtils.dateKeyFromMillis(b.scheduledStartMillis) == selectedDateKey) &&
                (filterBarberId.isBlank() || b.barberId == filterBarberId)
        }.sortedBy { it.scheduledStartMillis }
    }

    if (showManualDialog && detail.barbers.isNotEmpty() && detail.services.isNotEmpty()) {
        ManualAppointmentDialog(
            salon = salon,
            barbers = detail.barbers.filter { it.active },
            services = detail.services.filter { it.active },
            dateKey = selectedDateKey,
            existingSlots = detail.slotsForSelectedDate,
            onConfirm = { barber, service, name, slot, notes ->
                showManualDialog = false
                onCreateManualAppointment(barber, service, name, slot, notes)
            },
            onDismiss = { showManualDialog = false }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("owner_appointments_screen"),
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
                    text = dawrakString(R.string.nav_appointments),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Button(
                    onClick = { showManualDialog = true },
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.gold, contentColor = tokens.onGold),
                    modifier = Modifier.testTag("owner_add_manual_appt_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(dawrakString(R.string.source_manual))
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(dateKeys) { key ->
                    FilterChip(
                        selected = key == selectedDateKey,
                        onClick = { onSelectDateKey(key) },
                        label = { Text(CairoTimeUtils.formatDateLabel(key, isArabic)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = tokens.gold,
                            selectedLabelColor = tokens.onGold
                        )
                    )
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = filterBarberId.isBlank(),
                        onClick = { filterBarberId = "" },
                        label = { Text(dawrakString(R.string.barbers_section)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = tokens.gold,
                            selectedLabelColor = tokens.onGold
                        )
                    )
                }
                items(detail.barbers.filter { it.active }, key = { it.id }) { b ->
                    FilterChip(
                        selected = filterBarberId == b.id,
                        onClick = { filterBarberId = b.id },
                        label = { Text(b.localizedName(isArabic)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = tokens.gold,
                            selectedLabelColor = tokens.onGold
                        )
                    )
                }
            }
        }

        if (appointments.isEmpty()) {
            item {
                DawrakEmptyState(
                    icon = Icons.Default.CalendarMonth,
                    title = dawrakString(R.string.no_bookings_empty),
                    subtitle = dawrakString(R.string.book_appointment)
                )
            }
        } else {
            items(appointments, key = { it.id }) { appt ->
                val status = appt.parsedStatus()
                DawrakCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = CairoTimeUtils.formatTime(appt.scheduledStartMillis, isArabic),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = tokens.gold
                        )
                        BookingStatusBadge(status = status)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${appt.customerDisplayName} (${appt.ticketNumber})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${appt.barberName} • ${appt.localizedServiceName(isArabic)} (${dawrakString(R.string.egp_format, appt.servicePriceSnapshot)})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!status.isTerminal) {
                        Spacer(Modifier.height(10.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (status == BookingStatus.RESERVED) {
                                Button(
                                    onClick = { onUpdateBookingStatus(appt, BookingStatus.CHECKED_IN) },
                                    shape = MaterialTheme.shapes.small,
                                    colors = ButtonDefaults.buttonColors(containerColor = tokens.gold, contentColor = tokens.onGold)
                                ) {
                                    Text(dawrakString(R.string.action_mark_arrived))
                                }
                            }
                            if (status == BookingStatus.CHECKED_IN || status == BookingStatus.RESERVED) {
                                OutlinedButton(
                                    onClick = { onUpdateBookingStatus(appt, BookingStatus.IN_PROGRESS) },
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text(dawrakString(R.string.action_start_service))
                                }
                            }
                            if (status == BookingStatus.IN_PROGRESS) {
                                Button(
                                    onClick = { onUpdateBookingStatus(appt, BookingStatus.COMPLETED) },
                                    shape = MaterialTheme.shapes.small,
                                    colors = ButtonDefaults.buttonColors(containerColor = tokens.success, contentColor = tokens.onGold)
                                ) {
                                    Text(dawrakString(R.string.action_complete_service))
                                }
                            }
                            if (status != BookingStatus.IN_PROGRESS) {
                                OutlinedButton(
                                    onClick = { onUpdateBookingStatus(appt, BookingStatus.NO_SHOW) },
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text(dawrakString(R.string.action_no_show))
                                }
                                TextButton(onClick = { onUpdateBookingStatus(appt, BookingStatus.CANCELLED) }) {
                                    Text(dawrakString(R.string.cancel_booking), color = tokens.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManualAppointmentDialog(
    salon: Salon,
    barbers: List<Barber>,
    services: List<BarberService>,
    dateKey: String,
    existingSlots: List<com.dawrak.app.data.model.AppointmentSlot>,
    onConfirm: (Barber, BarberService, String, TimeSlotOption, String) -> Unit,
    onDismiss: () -> Unit
) {
    val isArabic = LocalAppLanguage.current == AppLanguage.ARABIC
    val tokens = DawrakThemeTokens.colors
    var customerName by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var selectedBarberId by remember { mutableStateOf(barbers.firstOrNull()?.id.orEmpty()) }
    var selectedServiceId by remember { mutableStateOf(services.firstOrNull()?.id.orEmpty()) }
    var selectedSlotKey by remember { mutableStateOf("") }

    val barber = barbers.firstOrNull { it.id == selectedBarberId } ?: barbers.first()
    val service = services.firstOrNull { it.id == selectedServiceId } ?: services.first()
    val slots = remember(salon, barber, service, dateKey, existingSlots, isArabic) {
        AppointmentSlotEngine.generateAvailableSlots(
            salon = salon,
            barber = barber,
            dateKey = dateKey,
            serviceDurationMinutes = service.durationMinutes,
            existingActiveSlots = existingSlots,
            nowMillis = CairoTimeUtils.nowMillis(),
            isArabic = isArabic
        ).filter { it.available }
    }
    val chosenSlot = slots.firstOrNull { it.slotKey == selectedSlotKey }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dawrakString(R.string.source_manual)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = customerName,
                    onValueChange = { customerName = it },
                    label = { Text(dawrakString(R.string.walkin_customer_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(barbers, key = { it.id }) { b ->
                        FilterChip(
                            selected = b.id == selectedBarberId,
                            onClick = { selectedBarberId = b.id; selectedSlotKey = "" },
                            label = { Text(b.localizedName(isArabic)) }
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(services, key = { it.id }) { s ->
                        FilterChip(
                            selected = s.id == selectedServiceId,
                            onClick = { selectedServiceId = s.id; selectedSlotKey = "" },
                            label = { Text(s.localizedName(isArabic)) }
                        )
                    }
                }
                if (slots.isEmpty()) {
                    Text(dawrakString(R.string.no_slots_available), color = tokens.error, style = MaterialTheme.typography.bodySmall)
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(slots, key = { it.slotKey }) { slot ->
                            FilterChip(
                                selected = slot.slotKey == selectedSlotKey,
                                onClick = { selectedSlotKey = slot.slotKey },
                                label = { Text(slot.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = tokens.gold,
                                    selectedLabelColor = tokens.onGold
                                )
                            )
                        }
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
                onClick = {
                    if (chosenSlot != null) onConfirm(barber, service, customerName, chosenSlot, notes)
                },
                enabled = customerName.isNotBlank() && chosenSlot != null,
                colors = ButtonDefaults.buttonColors(containerColor = tokens.gold, contentColor = tokens.onGold)
            ) {
                Text(dawrakString(R.string.save_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(dawrakString(R.string.cancel_action)) }
        }
    )
}

@Composable
fun OwnerManagementScreen(
    detail: SalonDetailBundle,
    staffInvites: List<StaffInvite>,
    initialTab: Int = 0,
    onAddBarber: (name: String, nameAr: String, email: String, onInvite: (StaffInvite) -> Unit) -> Unit,
    onUpdateBarberStatus: (Barber, active: Boolean, available: Boolean, paused: Boolean) -> Unit,
    onSaveService: (BarberService) -> Unit,
    onToggleServiceActive: (String, Boolean) -> Unit
) {
    val isArabic = LocalAppLanguage.current == AppLanguage.ARABIC
    val tokens = DawrakThemeTokens.colors
    val salon = detail.salon ?: return
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var showAddBarberDialog by remember { mutableStateOf(false) }
    var showAddServiceDialog by remember { mutableStateOf(false) }
    var editingService by remember { mutableStateOf<BarberService?>(null) }
    var latestInvite by remember { mutableStateOf<StaffInvite?>(null) }

    if (showAddBarberDialog) {
        AddBarberDialog(
            onConfirm = { name, email ->
                showAddBarberDialog = false
                onAddBarber(name, name, email) { invite -> latestInvite = invite }
            },
            onDismiss = { showAddBarberDialog = false }
        )
    }

    if (showAddServiceDialog || editingService != null) {
        SaveServiceDialog(
            existing = editingService,
            onConfirm = { svc ->
                showAddServiceDialog = false
                editingService = null
                onSaveService(svc)
            },
            onDismiss = {
                showAddServiceDialog = false
                editingService = null
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("owner_management_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = dawrakString(R.string.nav_management),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    0 to R.string.salon_code_qr_title,
                    1 to R.string.manage_staff,
                    2 to R.string.manage_services
                ).forEach { (idx, resId) ->
                    FilterChip(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        label = { Text(dawrakString(resId), maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = tokens.gold,
                            selectedLabelColor = tokens.onGold
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("mgmt_tab_$idx")
                    )
                }
            }
        }

        when (selectedTab) {
            0 -> {
                item {
                    SalonCodeQrCard(salon = salon, isArabic = isArabic)
                }
            }
            1 -> {
                item {
                    Button(
                        onClick = { showAddBarberDialog = true },
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.buttonColors(containerColor = tokens.gold, contentColor = tokens.onGold),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("mgmt_add_barber_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(dawrakString(R.string.add_barber_title), fontWeight = FontWeight.Bold)
                    }
                }
                if (latestInvite != null) {
                    item {
                        InviteCodeCard(invite = latestInvite!!)
                    }
                }
                items(detail.barbers, key = { it.id }) { barber ->
                    DawrakCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                SalonAvatar(initials = barber.avatarInitials.ifBlank { barber.name.take(2) }, size = 44.dp)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(barber.localizedName(isArabic), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = if (barber.available) dawrakString(R.string.barber_available) else dawrakString(R.string.barber_offline),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (barber.available) tokens.success else tokens.error
                                    )
                                }
                            }
                            Switch(
                                checked = barber.available,
                                onCheckedChange = { avail ->
                                    onUpdateBarberStatus(barber, barber.active, avail, barber.paused)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = tokens.onGold,
                                    checkedTrackColor = tokens.gold
                                )
                            )
                        }
                    }
                }
                if (staffInvites.isNotEmpty()) {
                    items(staffInvites, key = { it.code }) { invite ->
                        InviteCodeCard(invite = invite)
                    }
                }
            }
            else -> {
                item {
                    Button(
                        onClick = { showAddServiceDialog = true },
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.buttonColors(containerColor = tokens.gold, contentColor = tokens.onGold),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("mgmt_add_service_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(dawrakString(R.string.add_service_title), fontWeight = FontWeight.Bold)
                    }
                }
                items(detail.services, key = { it.id }) { svc ->
                    DawrakCard(
                        onClick = { editingService = svc },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(svc.localizedName(isArabic), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "${dawrakString(R.string.minutes_format, svc.durationMinutes)} • ${dawrakString(R.string.egp_format, svc.priceEgp)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.gold
                                )
                            }
                            Switch(
                                checked = svc.active,
                                onCheckedChange = { active -> onToggleServiceActive(svc.id, active) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = tokens.onGold,
                                    checkedTrackColor = tokens.gold
                                )
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun InviteCodeCard(invite: StaffInvite) {
    val tokens = DawrakThemeTokens.colors
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    DawrakCard(borderColor = tokens.gold, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(invite.barberName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = dawrakString(R.string.invite_code_created_format, invite.code),
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = tokens.gold
                )
                if (invite.targetEmail.isNotBlank()) {
                    Text(invite.targetEmail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconButton(
                onClick = {
                    clipboard.setText(AnnotatedString(invite.code))
                    Toast.makeText(context, invite.code, Toast.LENGTH_SHORT).show()
                }
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = dawrakString(R.string.copy_code), tint = tokens.gold)
            }
        }
    }
}

@Composable
fun SalonCodeQrCard(salon: Salon, isArabic: Boolean) {
    val tokens = DawrakThemeTokens.colors
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val qrBitmap = remember(salon.salonCode) { QrCodeUtils.generateQrBitmap(salon.salonCode, 512) }
    val copiedMsg = dawrakString(R.string.code_copied)

    DawrakCard(
        borderColor = tokens.gold,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("salon_code_qr_card")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = salon.localizedName(isArabic),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            Surface(
                color = tokens.goldContainer,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.5.dp, tokens.gold)
            ) {
                Text(
                    text = salon.salonCode,
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 3.sp
                    ),
                    color = tokens.gold,
                    modifier = Modifier
                        .padding(horizontal = 24.dp, vertical = 10.dp)
                        .testTag("owner_salon_code_value")
                )
            }

            Spacer(Modifier.height(16.dp))

            if (qrBitmap != null) {
                Box(
                    modifier = Modifier
                        .size(220.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = dawrakString(R.string.salon_code_qr_title),
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = dawrakString(R.string.share_code_arabic_explain),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(salon.salonCode))
                        Toast.makeText(context, copiedMsg, Toast.LENGTH_SHORT).show()
                    },
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("copy_salon_code_button")
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(dawrakString(R.string.copy_code), maxLines = 1)
                }
                Button(
                    onClick = { QrCodeUtils.shareSalonCodeText(context, salon.salonCode, salon.localizedName(isArabic)) },
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.gold, contentColor = tokens.onGold),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("share_salon_code_button")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(dawrakString(R.string.share_code), maxLines = 1, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(8.dp))

            OutlinedButton(
                onClick = { QrCodeUtils.shareQrBitmap(context, salon.salonCode, salon.localizedName(isArabic)) },
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, tokens.gold),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("share_qr_image_button")
            ) {
                Icon(Icons.Default.QrCode2, contentDescription = null, tint = tokens.gold, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(dawrakString(R.string.share_qr), color = tokens.gold, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun AddBarberDialog(
    onConfirm: (name: String, email: String) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = DawrakThemeTokens.colors
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dawrakString(R.string.add_barber_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(dawrakString(R.string.barber_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text(dawrakString(R.string.barber_email_optional)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim(), email.trim()) },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = tokens.gold, contentColor = tokens.onGold)
            ) {
                Text(dawrakString(R.string.generate_invite_code))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(dawrakString(R.string.cancel_action)) } }
    )
}

@Composable
private fun SaveServiceDialog(
    existing: BarberService?,
    onConfirm: (BarberService) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = DawrakThemeTokens.colors
    var nameAr by remember(existing) { mutableStateOf(existing?.nameAr.orEmpty()) }
    var nameEn by remember(existing) { mutableStateOf(existing?.nameEn.orEmpty()) }
    var duration by remember(existing) { mutableStateOf((existing?.durationMinutes ?: 20).toString()) }
    var price by remember(existing) { mutableStateOf((existing?.priceEgp ?: 100).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dawrakString(R.string.add_service_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = nameAr,
                    onValueChange = { nameAr = it },
                    label = { Text(dawrakString(R.string.service_name_ar_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = nameEn,
                    onValueChange = { nameEn = it },
                    label = { Text(dawrakString(R.string.service_name_en_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = duration,
                    onValueChange = { duration = it.filter(Char::isDigit).take(3) },
                    label = { Text(dawrakString(R.string.service_duration_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = price,
                    onValueChange = { price = it.filter(Char::isDigit).take(5) },
                    label = { Text(dawrakString(R.string.service_price_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val base = existing ?: BarberService()
                    onConfirm(
                        base.copy(
                            nameAr = nameAr.ifBlank { nameEn }.trim(),
                            nameEn = nameEn.ifBlank { nameAr }.trim(),
                            durationMinutes = (duration.toIntOrNull() ?: 20).coerceIn(5, 240),
                            priceEgp = (price.toIntOrNull() ?: 0).coerceIn(0, 50000),
                            active = true
                        )
                    )
                },
                enabled = nameAr.isNotBlank() || nameEn.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = tokens.gold, contentColor = tokens.onGold)
            ) {
                Text(dawrakString(R.string.save_action))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(dawrakString(R.string.cancel_action)) } }
    )
}
