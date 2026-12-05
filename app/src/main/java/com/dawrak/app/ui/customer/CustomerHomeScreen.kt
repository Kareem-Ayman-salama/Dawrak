package com.dawrak.app.ui.customer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dawrak.app.core.AppLanguage
import com.dawrak.app.core.LocalAppLanguage
import com.dawrak.app.core.dawrakString
import com.dawrak.app.data.model.Booking
import com.dawrak.app.data.model.BookingStatus
import com.dawrak.app.data.model.BookingType
import com.dawrak.app.data.model.Salon
import com.dawrak.app.data.model.UserProfile
import com.dawrak.app.ui.components.BookingStatusBadge
import com.dawrak.app.ui.components.DawrakCard
import com.dawrak.app.ui.components.DawrakEmptyState
import com.dawrak.app.ui.components.DawrakSectionHeader
import com.dawrak.app.ui.components.SalonAvatar
import com.dawrak.app.ui.components.StatusPill
import com.dawrak.app.ui.theme.DawrakThemeTokens
import com.dawrak.app.ui.theme.JetBrainsMonoFontFamily
import com.dawrak.app.utils.CairoTimeUtils
import com.example.R

@Composable
fun CustomerHomeScreen(
    profile: UserProfile?,
    isDemoMode: Boolean,
    savedSalons: List<Salon>,
    bookings: List<Booking>,
    onAddSalonClick: () -> Unit,
    onOpenSalon: (String) -> Unit,
    onOpenLiveTracking: (String) -> Unit,
    onOpenAllBarbers: () -> Unit,
    onOpenAllBookings: () -> Unit
) {
    val isArabic = LocalAppLanguage.current == AppLanguage.ARABIC
    val tokens = DawrakThemeTokens.colors
    val activeBooking = bookings.firstOrNull { it.parsedStatus().isActiveQueueItem }
    val upcomingAppointments = bookings.filter {
        it.parsedType() == BookingType.APPOINTMENT && it.parsedStatus() == BookingStatus.RESERVED
    }.sortedBy { it.scheduledStartMillis }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("customer_home_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Greeting Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = dawrakString(
                            R.string.greeting_format,
                            profile?.displayName?.ifBlank { "عميل دورك" } ?: "عميل دورك"
                        ),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = dawrakString(R.string.brand_tagline),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                StatusPill(
                    label = dawrakString(if (isDemoMode) R.string.demo_local_badge else R.string.live_sync_badge),
                    containerColor = if (isDemoMode) tokens.warningContainer else tokens.successContainer,
                    contentColor = if (isDemoMode) tokens.warning else tokens.success
                )
            }
        }

        // Active Booking Hero Card
        if (activeBooking != null) {
            item {
                DawrakSectionHeader(title = dawrakString(R.string.active_booking_section))
                Spacer(Modifier.height(8.dp))
                ActiveTicketHeroCard(
                    booking = activeBooking,
                    isArabic = isArabic,
                    onClick = { onOpenLiveTracking(activeBooking.id) }
                )
            }
        }

        // Quick Add Salon Action Banner
        item {
            DawrakCard(
                containerColor = tokens.goldContainer,
                borderColor = tokens.gold.copy(alpha = 0.55f),
                onClick = onAddSalonClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_add_salon_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(tokens.gold),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.QrCodeScanner,
                                contentDescription = null,
                                tint = tokens.onGold,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = dawrakString(R.string.add_salon_button),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = dawrakString(R.string.enter_salon_code),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = dawrakString(R.string.add_salon_button),
                        tint = tokens.gold
                    )
                }
            }
        }

        // Saved Salons Section
        item {
            DawrakSectionHeader(
                title = dawrakString(R.string.saved_salons_section),
                actionLabel = if (savedSalons.isNotEmpty()) dawrakString(R.string.nav_my_barbers) else null,
                onActionClick = onOpenAllBarbers
            )
        }

        if (savedSalons.isEmpty()) {
            item {
                DawrakEmptyState(
                    icon = Icons.Default.Storefront,
                    title = dawrakString(R.string.no_salons_empty_title),
                    subtitle = dawrakString(R.string.no_salons_empty_body),
                    actionLabel = dawrakString(R.string.add_salon_button),
                    onAction = onAddSalonClick
                )
            }
        } else {
            items(savedSalons, key = { it.id }) { salon ->
                SavedSalonSummaryCard(
                    salon = salon,
                    isArabic = isArabic,
                    onOpen = { onOpenSalon(salon.id) }
                )
            }
        }

        // Upcoming Appointments Preview
        if (upcomingAppointments.isNotEmpty()) {
            item {
                DawrakSectionHeader(
                    title = dawrakString(R.string.upcoming_appointments_section),
                    actionLabel = dawrakString(R.string.nav_my_bookings),
                    onActionClick = onOpenAllBookings
                )
            }
            items(upcomingAppointments.take(3), key = { it.id }) { appt ->
                DawrakCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_upcoming_${appt.id}"),
                    onClick = onOpenAllBookings
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = null,
                                tint = tokens.gold,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = appt.localizedSalonName(isArabic),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${appt.barberName} • ${appt.localizedServiceName(isArabic)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = CairoTimeUtils.formatDateTime(appt.scheduledStartMillis, isArabic),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.gold
                                )
                            }
                        }
                        BookingStatusBadge(status = appt.parsedStatus())
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun ActiveTicketHeroCard(
    booking: Booking,
    isArabic: Boolean,
    onClick: () -> Unit
) {
    val tokens = DawrakThemeTokens.colors
    val status = booking.parsedStatus()
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, tokens.gold),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_active_ticket_card")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = dawrakString(R.string.ticket_number_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = booking.ticketNumber,
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = tokens.gold
                    )
                }
                BookingStatusBadge(status = status)
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = booking.localizedSalonName(isArabic),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${booking.barberName} • ${booking.localizedServiceName(isArabic)} (${dawrakString(R.string.egp_format, booking.servicePriceSnapshot)})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = tokens.gold,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (status == BookingStatus.IN_PROGRESS || status == BookingStatus.CALLED) {
                            dawrakString(R.string.your_turn_now)
                        } else {
                            "${dawrakString(R.string.expected_start_time)}: ${CairoTimeUtils.formatTime(booking.estimatedStartMillis, isArabic)}"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Button(
                    onClick = onClick,
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.gold,
                        contentColor = tokens.onGold
                    ),
                    modifier = Modifier.testTag("home_track_turn_button")
                ) {
                    Text(dawrakString(R.string.live_tracking_title))
                }
            }
        }
    }
}

@Composable
internal fun SavedSalonSummaryCard(
    salon: Salon,
    isArabic: Boolean,
    onOpen: () -> Unit,
    trailingAction: (@Composable () -> Unit)? = null
) {
    val tokens = DawrakThemeTokens.colors
    DawrakCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("saved_salon_card_${salon.salonCode}"),
        onClick = onOpen
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SalonAvatar(
                initials = salon.nameEn.ifBlank { salon.nameAr }.take(2),
                imageUri = salon.imageUri,
                size = 52.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = salon.localizedName(isArabic),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    StatusPill(
                        label = salon.salonCode,
                        containerColor = tokens.goldContainer,
                        contentColor = tokens.gold
                    )
                }
                if (salon.address.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = salon.address,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        label = dawrakString(if (salon.open) R.string.salon_open else R.string.salon_closed),
                        containerColor = if (salon.open) tokens.successContainer else tokens.errorContainer,
                        contentColor = if (salon.open) tokens.success else tokens.error
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.ContentCut,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = dawrakString(R.string.barbers_count_format, salon.barberCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (trailingAction != null) {
                trailingAction()
            }
        }
    }
}
