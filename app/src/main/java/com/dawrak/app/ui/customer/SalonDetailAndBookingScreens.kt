package com.dawrak.app.ui.customer

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.unit.dp
import com.dawrak.app.core.AppLanguage
import com.dawrak.app.core.LocalAppLanguage
import com.dawrak.app.core.dawrakString
import com.dawrak.app.data.model.Barber
import com.dawrak.app.data.model.BarberQueueState
import com.dawrak.app.data.model.BarberService
import com.dawrak.app.domain.queue.AppointmentSlotEngine
import com.dawrak.app.domain.queue.TimeSlotOption
import com.dawrak.app.ui.components.DawrakCard
import com.dawrak.app.ui.components.DawrakLoadingState
import com.dawrak.app.ui.components.DawrakSectionHeader
import com.dawrak.app.ui.components.SalonAvatar
import com.dawrak.app.ui.components.StatusPill
import com.dawrak.app.ui.theme.DawrakThemeTokens
import com.dawrak.app.ui.theme.JetBrainsMonoFontFamily
import com.dawrak.app.ui.viewmodel.SalonDetailBundle
import com.dawrak.app.utils.CairoTimeUtils
import com.example.R

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SalonDetailsScreen(
    detail: SalonDetailBundle,
    onBack: () -> Unit,
    onJoinQueueClick: (barberId: String?) -> Unit,
    onBookAppointmentClick: (barberId: String?) -> Unit
) {
    BackHandler(onBack = onBack)
    val isArabic = LocalAppLanguage.current == AppLanguage.ARABIC
    val tokens = DawrakThemeTokens.colors
    val salon = detail.salon

    if (salon == null) {
        DawrakLoadingState()
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("salon_details_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("salon_details_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = dawrakString(R.string.back_action)
                    )
                }
                Text(
                    text = salon.localizedName(isArabic),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                StatusPill(
                    label = salon.salonCode,
                    containerColor = tokens.goldContainer,
                    contentColor = tokens.gold
                )
            }
        }

        // Salon Info Header Card
        item {
            DawrakCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SalonAvatar(
                        initials = salon.nameEn.ifBlank { salon.nameAr }.take(2),
                        imageUri = salon.imageUri,
                        size = 56.dp
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = salon.localizedName(isArabic),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (salon.nameEn.isNotBlank() && salon.nameAr.isNotBlank()) {
                            Text(
                                text = if (isArabic) salon.nameEn else salon.nameAr,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    StatusPill(
                        label = dawrakString(if (salon.open) R.string.salon_open else R.string.salon_closed),
                        containerColor = if (salon.open) tokens.successContainer else tokens.errorContainer,
                        contentColor = if (salon.open) tokens.success else tokens.error
                    )
                }

                Spacer(Modifier.height(12.dp))

                if (salon.address.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = tokens.gold,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = salon.address,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                }

                if (salon.contactPhone.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Phone,
                            contentDescription = null,
                            tint = tokens.gold,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = salon.contactPhone,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = tokens.gold,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${dawrakString(R.string.working_hours_label)}: ${
                            CairoTimeUtils.formatWorkingHours(
                                salon.openHour, salon.openMinute, salon.closeHour, salon.closeMinute, isArabic
                            )
                        }",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onJoinQueueClick(null) },
                        enabled = salon.open && !salon.disabled,
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tokens.gold,
                            contentColor = tokens.onGold
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("salon_join_queue_button")
                    ) {
                        Icon(Icons.Default.ContentCut, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(dawrakString(R.string.join_live_queue), fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = { onBookAppointmentClick(null) },
                        enabled = !salon.disabled,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, tokens.gold),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("salon_book_appointment_button")
                    ) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = tokens.gold, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(dawrakString(R.string.book_appointment), color = tokens.gold, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Barbers Live Queue Overview
        item {
            DawrakSectionHeader(title = dawrakString(R.string.barbers_section))
        }

        items(detail.barbers.filter { it.active }, key = { it.id }) { barber ->
            val qState = detail.queueStates[barber.id]
            BarberQueueOverviewCard(
                barber = barber,
                queueState = qState,
                isArabic = isArabic,
                salonOpen = salon.open && !salon.disabled,
                onJoinBarber = { onJoinQueueClick(barber.id) }
            )
        }

        // Services & EGP Prices
        item {
            DawrakSectionHeader(title = dawrakString(R.string.services_section))
        }

        items(detail.services.filter { it.active }, key = { it.id }) { service ->
            DawrakCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = service.localizedName(isArabic),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = dawrakString(R.string.minutes_format, service.durationMinutes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(
                        label = dawrakString(R.string.egp_format, service.priceEgp),
                        containerColor = tokens.goldContainer,
                        contentColor = tokens.gold
                    )
                }
            }
        }

        // Anonymous Occupied Slots Today (no customer PII)
        if (detail.slotsForSelectedDate.isNotEmpty()) {
            item {
                DawrakSectionHeader(title = dawrakString(R.string.occupied_slots_section))
                Spacer(Modifier.height(8.dp))
                DawrakCard(modifier = Modifier.fillMaxWidth()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        detail.slotsForSelectedDate.sortedBy { it.startMillis }.forEach { slot ->
                            StatusPill(
                                label = "${CairoTimeUtils.formatTime(slot.startMillis, isArabic)} - ${CairoTimeUtils.formatTime(slot.endMillis, isArabic)}",
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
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
private fun BarberQueueOverviewCard(
    barber: Barber,
    queueState: BarberQueueState?,
    isArabic: Boolean,
    salonOpen: Boolean,
    onJoinBarber: () -> Unit
) {
    val tokens = DawrakThemeTokens.colors
    val waitingCount = queueState?.waitingCount ?: 0
    val waitMin = queueState?.estimatedWaitMinutesForNewJoiner ?: 0
    val isBusy = !queueState?.activeBookingId.isNullOrBlank()

    val (statusLabelRes, bg, fg) = when {
        !barber.available -> Triple(R.string.barber_offline, tokens.errorContainer, tokens.error)
        barber.paused -> Triple(R.string.barber_paused, tokens.warningContainer, tokens.warning)
        isBusy -> Triple(R.string.barber_busy, tokens.goldContainer, tokens.gold)
        else -> Triple(R.string.barber_available, tokens.successContainer, tokens.success)
    }

    DawrakCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("barber_card_${barber.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SalonAvatar(initials = barber.avatarInitials.ifBlank { barber.name.take(2) }, size = 46.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = barber.localizedName(isArabic),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = dawrakString(R.string.waiting_count_format, waitingCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "• ${dawrakString(R.string.minutes_format, waitMin)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.gold,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (!queueState?.activeTicketNumber.isNullOrBlank()) {
                    Text(
                        text = "${dawrakString(R.string.status_in_progress)}: ${queueState?.activeTicketNumber}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            StatusPill(label = dawrakString(statusLabelRes), containerColor = bg, contentColor = fg)
        }
        if (salonOpen && barber.available && !barber.paused) {
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onJoinBarber,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, tokens.gold.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .testTag("join_barber_queue_${barber.id}")
            ) {
                Text(
                    text = "${dawrakString(R.string.join_live_queue)} • ${barber.localizedName(isArabic)}",
                    color = tokens.gold,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun JoinLiveQueueScreen(
    detail: SalonDetailBundle,
    initialBarberId: String?,
    isLoading: Boolean,
    errorMessage: String?,
    onConfirmJoin: (Barber, BarberService) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val isArabic = LocalAppLanguage.current == AppLanguage.ARABIC
    val tokens = DawrakThemeTokens.colors
    val salon = detail.salon ?: return
    val eligibleBarbers = detail.barbers.filter { it.active && it.available && !it.paused }
    val activeServices = detail.services.filter { it.active }

    var selectedBarberId by remember(initialBarberId, eligibleBarbers) {
        mutableStateOf(
            eligibleBarbers.firstOrNull { it.id == initialBarberId }?.id
                ?: eligibleBarbers.firstOrNull()?.id.orEmpty()
        )
    }
    var selectedServiceId by remember(activeServices) {
        mutableStateOf(activeServices.firstOrNull()?.id.orEmpty())
    }

    val selectedBarber = eligibleBarbers.firstOrNull { it.id == selectedBarberId }
    val selectedService = activeServices.firstOrNull { it.id == selectedServiceId }
    val selectedQueue = selectedBarber?.let { detail.queueStates[it.id] }
    val estWait = selectedQueue?.estimatedWaitMinutesForNewJoiner ?: 0
    val estStart = selectedQueue?.expectedStartMillisForNewJoiner?.takeIf { it > 0L }
        ?: (CairoTimeUtils.nowMillis() + estWait * 60_000L)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("join_live_queue_screen"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("join_queue_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = dawrakString(R.string.back_action))
            }
            Text(
                text = dawrakString(R.string.join_live_queue),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }

        // Step 1: Select Barber
        Text(dawrakString(R.string.select_barber_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (eligibleBarbers.isEmpty()) {
            Surface(color = tokens.errorContainer, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = dawrakString(R.string.error_barber_unavailable),
                    color = tokens.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                eligibleBarbers.forEach { barber ->
                    val q = detail.queueStates[barber.id]
                    val selected = barber.id == selectedBarberId
                    Surface(
                        onClick = { selectedBarberId = barber.id },
                        shape = MaterialTheme.shapes.medium,
                        color = if (selected) tokens.goldContainer else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) tokens.gold else tokens.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pick_barber_${barber.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(barber.localizedName(isArabic), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = dawrakString(R.string.waiting_count_format, q?.waitingCount ?: 0),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = dawrakString(R.string.minutes_format, q?.estimatedWaitMinutesForNewJoiner ?: 0),
                                style = MaterialTheme.typography.titleSmall,
                                color = tokens.gold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Step 2: Select Service
        Text(dawrakString(R.string.select_service_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            activeServices.forEach { svc ->
                val selected = svc.id == selectedServiceId
                Surface(
                    onClick = { selectedServiceId = svc.id },
                    shape = MaterialTheme.shapes.medium,
                    color = if (selected) tokens.goldContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) tokens.gold else tokens.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pick_service_${svc.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(svc.localizedName(isArabic), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = dawrakString(R.string.minutes_format, svc.durationMinutes),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = dawrakString(R.string.egp_format, svc.priceEgp),
                            style = MaterialTheme.typography.titleSmall,
                            color = tokens.gold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Step 3: Live Estimate Review
        if (selectedBarber != null && selectedService != null) {
            DawrakCard(borderColor = tokens.gold, modifier = Modifier.fillMaxWidth()) {
                Text(dawrakString(R.string.review_booking_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text("${salon.localizedName(isArabic)} • ${selectedBarber.localizedName(isArabic)}")
                Text("${selectedService.localizedName(isArabic)} — ${dawrakString(R.string.egp_format, selectedService.priceEgp)}")
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(dawrakString(R.string.estimated_wait), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            dawrakString(R.string.minutes_format, estWait),
                            style = MaterialTheme.typography.titleLarge,
                            color = tokens.gold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(dawrakString(R.string.expected_start_time), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            CairoTimeUtils.formatTime(estStart, isArabic),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = dawrakString(R.string.estimate_disclaimer),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (errorMessage != null) {
            Surface(color = tokens.errorContainer, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = localizedErrorMessage(errorMessage),
                    color = tokens.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        Button(
            onClick = {
                if (selectedBarber != null && selectedService != null) {
                    onConfirmJoin(selectedBarber, selectedService)
                }
            },
            enabled = !isLoading && salon.open && selectedBarber != null && selectedService != null,
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.buttonColors(containerColor = tokens.gold, contentColor = tokens.onGold),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("confirm_join_queue_button")
        ) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), color = tokens.onGold, strokeWidth = 2.dp)
            } else {
                Text(dawrakString(R.string.confirm_join_queue), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BookAppointmentScreen(
    detail: SalonDetailBundle,
    selectedDateKey: String,
    initialBarberId: String?,
    isLoading: Boolean,
    errorMessage: String?,
    onSelectDateKey: (String) -> Unit,
    onConfirmAppointment: (Barber, BarberService, TimeSlotOption) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val isArabic = LocalAppLanguage.current == AppLanguage.ARABIC
    val tokens = DawrakThemeTokens.colors
    val salon = detail.salon ?: return
    val activeBarbers = detail.barbers.filter { it.active && it.available }
    val activeServices = detail.services.filter { it.active }
    val dateKeys = remember { CairoTimeUtils.upcomingDateKeys(7) }

    var selectedBarberId by remember(initialBarberId, activeBarbers) {
        mutableStateOf(
            activeBarbers.firstOrNull { it.id == initialBarberId }?.id
                ?: activeBarbers.firstOrNull()?.id.orEmpty()
        )
    }
    var selectedServiceId by remember(activeServices) {
        mutableStateOf(activeServices.firstOrNull()?.id.orEmpty())
    }
    var selectedSlotKey by remember(selectedDateKey, selectedBarberId, selectedServiceId) {
        mutableStateOf("")
    }

    val selectedBarber = activeBarbers.firstOrNull { it.id == selectedBarberId }
    val selectedService = activeServices.firstOrNull { it.id == selectedServiceId }

    val timeSlots = remember(salon, selectedBarber, selectedService, selectedDateKey, detail.slotsForSelectedDate, isArabic) {
        if (selectedBarber == null || selectedService == null) emptyList()
        else AppointmentSlotEngine.generateAvailableSlots(
            salon = salon,
            barber = selectedBarber,
            dateKey = selectedDateKey,
            serviceDurationMinutes = selectedService.durationMinutes,
            existingActiveSlots = detail.slotsForSelectedDate,
            nowMillis = CairoTimeUtils.nowMillis(),
            isArabic = isArabic
        )
    }
    val chosenSlot = timeSlots.firstOrNull { it.slotKey == selectedSlotKey && it.available }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("book_appointment_screen"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("book_appointment_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = dawrakString(R.string.back_action))
            }
            Text(
                text = dawrakString(R.string.book_appointment),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }

        // Date selector
        Text(dawrakString(R.string.select_date_label), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(dateKeys) { dateKey ->
                FilterChip(
                    selected = dateKey == selectedDateKey,
                    onClick = { onSelectDateKey(dateKey) },
                    label = { Text(CairoTimeUtils.formatDateLabel(dateKey, isArabic)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = tokens.gold,
                        selectedLabelColor = tokens.onGold
                    ),
                    modifier = Modifier.testTag("date_chip_$dateKey")
                )
            }
        }

        // Barber selector
        Text(dawrakString(R.string.select_barber_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(activeBarbers, key = { it.id }) { barber ->
                FilterChip(
                    selected = barber.id == selectedBarberId,
                    onClick = { selectedBarberId = barber.id },
                    label = { Text(barber.localizedName(isArabic)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = tokens.gold,
                        selectedLabelColor = tokens.onGold
                    ),
                    modifier = Modifier.testTag("appt_barber_${barber.id}")
                )
            }
        }

        // Service selector
        Text(dawrakString(R.string.select_service_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            activeServices.forEach { svc ->
                val selected = svc.id == selectedServiceId
                Surface(
                    onClick = { selectedServiceId = svc.id },
                    shape = MaterialTheme.shapes.medium,
                    color = if (selected) tokens.goldContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) tokens.gold else tokens.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("appt_service_${svc.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(svc.localizedName(isArabic), fontWeight = FontWeight.SemiBold)
                        Text(
                            "${dawrakString(R.string.minutes_format, svc.durationMinutes)} • ${dawrakString(R.string.egp_format, svc.priceEgp)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.gold
                        )
                    }
                }
            }
        }

        // Conflict-free Time Slot Grid
        Text(dawrakString(R.string.available_slots_label), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        val availableSlots = timeSlots.filter { it.available }
        if (availableSlots.isEmpty()) {
            DawrakCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = dawrakString(R.string.no_slots_available),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                timeSlots.forEach { slot ->
                    FilterChip(
                        selected = slot.slotKey == selectedSlotKey,
                        enabled = slot.available,
                        onClick = { selectedSlotKey = slot.slotKey },
                        label = { Text(slot.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = tokens.gold,
                            selectedLabelColor = tokens.onGold
                        ),
                        modifier = Modifier.testTag("slot_${slot.slotKey}")
                    )
                }
            }
        }

        if (errorMessage != null) {
            Surface(color = tokens.errorContainer, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = localizedErrorMessage(errorMessage),
                    color = tokens.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        Button(
            onClick = {
                if (selectedBarber != null && selectedService != null && chosenSlot != null) {
                    onConfirmAppointment(selectedBarber, selectedService, chosenSlot)
                }
            },
            enabled = !isLoading && selectedBarber != null && selectedService != null && chosenSlot != null,
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.buttonColors(containerColor = tokens.gold, contentColor = tokens.onGold),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("confirm_appointment_button")
        ) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), color = tokens.onGold, strokeWidth = 2.dp)
            } else {
                Text(dawrakString(R.string.confirm_appointment), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}
