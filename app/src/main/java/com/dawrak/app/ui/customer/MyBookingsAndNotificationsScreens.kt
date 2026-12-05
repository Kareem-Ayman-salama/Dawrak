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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dawrak.app.core.AppLanguage
import com.dawrak.app.core.LocalAppLanguage
import com.dawrak.app.core.dawrakString
import com.dawrak.app.data.model.Booking
import com.dawrak.app.data.model.BookingStatus
import com.dawrak.app.data.model.DawrakNotification
import com.dawrak.app.data.model.UserProfile
import com.dawrak.app.data.model.UserRole
import com.dawrak.app.ui.components.BookingStatusBadge
import com.dawrak.app.ui.components.ConfirmActionDialog
import com.dawrak.app.ui.components.DawrakCard
import com.dawrak.app.ui.components.DawrakEmptyState
import com.dawrak.app.ui.components.SalonAvatar
import com.dawrak.app.ui.components.StatusPill
import com.dawrak.app.ui.theme.DawrakThemeTokens
import com.dawrak.app.ui.theme.JetBrainsMonoFontFamily
import com.dawrak.app.utils.CairoTimeUtils
import com.example.R

@Composable
fun MyBookingsScreen(
    bookings: List<Booking>,
    onOpenLiveTracking: (String) -> Unit,
    onCancelBooking: (Booking) -> Unit
) {
    val isArabic = LocalAppLanguage.current == AppLanguage.ARABIC
    val tokens = DawrakThemeTokens.colors
    var selectedTab by remember { mutableIntStateOf(0) }
    var bookingToCancel by remember { mutableStateOf<Booking?>(null) }

    val tabs = listOf(
        R.string.tab_active,
        R.string.tab_upcoming,
        R.string.tab_completed,
        R.string.tab_cancelled
    )

    val filtered = remember(bookings, selectedTab) {
        when (selectedTab) {
            0 -> bookings.filter { it.parsedStatus().isActiveQueueItem }
            1 -> bookings.filter { it.parsedStatus() == BookingStatus.RESERVED }
            2 -> bookings.filter { it.parsedStatus() == BookingStatus.COMPLETED }
            else -> bookings.filter {
                val st = it.parsedStatus()
                st == BookingStatus.CANCELLED || st == BookingStatus.SKIPPED || st == BookingStatus.NO_SHOW
            }
        }
    }

    if (bookingToCancel != null) {
        ConfirmActionDialog(
            title = dawrakString(R.string.cancel_booking),
            message = dawrakString(R.string.cancel_booking_confirm),
            confirmLabel = dawrakString(R.string.confirm_cancel),
            dismissLabel = dawrakString(R.string.keep_booking),
            isDestructive = true,
            onConfirm = {
                bookingToCancel?.let(onCancelBooking)
                bookingToCancel = null
            },
            onDismiss = { bookingToCancel = null }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("my_bookings_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = dawrakString(R.string.nav_my_bookings),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tabs.forEachIndexed { idx, resId ->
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
                            .testTag("bookings_tab_$idx")
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                DawrakEmptyState(
                    icon = Icons.Default.CalendarMonth,
                    title = dawrakString(R.string.no_bookings_empty),
                    subtitle = dawrakString(R.string.brand_tagline)
                )
            }
        } else {
            items(filtered, key = { it.id }) { booking ->
                val status = booking.parsedStatus()
                DawrakCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("booking_card_${booking.id}"),
                    onClick = {
                        if (status.isActiveQueueItem) onOpenLiveTracking(booking.id)
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = booking.ticketNumber,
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
                        text = booking.localizedSalonName(isArabic),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${booking.barberName} • ${booking.localizedServiceName(isArabic)} (${dawrakString(R.string.egp_format, booking.servicePriceSnapshot)})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val timeMillis = booking.scheduledStartMillis.takeIf { it > 0L }
                        ?: booking.estimatedStartMillis.takeIf { it > 0L }
                        ?: booking.actualEndMillis
                    if (timeMillis > 0L) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = CairoTimeUtils.formatDateTime(timeMillis, isArabic),
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.gold
                        )
                    }
                    if (!status.isTerminal && status != BookingStatus.IN_PROGRESS) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (status.isActiveQueueItem) {
                                Button(
                                    onClick = { onOpenLiveTracking(booking.id) },
                                    shape = MaterialTheme.shapes.small,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = tokens.gold,
                                        contentColor = tokens.onGold
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(dawrakString(R.string.live_tracking_title))
                                }
                            }
                            OutlinedButton(
                                onClick = { bookingToCancel = booking },
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, tokens.error),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = tokens.error),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("cancel_booking_${booking.id}")
                            ) {
                                Text(dawrakString(R.string.cancel_booking))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationsScreen(
    notifications: List<DawrakNotification>,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: () -> Unit
) {
    val isArabic = LocalAppLanguage.current == AppLanguage.ARABIC
    val tokens = DawrakThemeTokens.colors
    val hasUnread = notifications.any { !it.read }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("notifications_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = dawrakString(R.string.nav_notifications),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                if (hasUnread) {
                    TextButton(
                        onClick = onMarkAllRead,
                        modifier = Modifier.testTag("mark_all_notifications_read")
                    ) {
                        Text(dawrakString(R.string.mark_all_read), color = tokens.gold)
                    }
                }
            }
        }

        if (notifications.isEmpty()) {
            item {
                DawrakEmptyState(
                    icon = Icons.Default.NotificationsNone,
                    title = dawrakString(R.string.notifications_empty),
                    subtitle = dawrakString(R.string.brand_tagline)
                )
            }
        } else {
            items(notifications, key = { it.id }) { item ->
                DawrakCard(
                    borderColor = if (!item.read) tokens.gold else tokens.cardBorder,
                    onClick = { if (!item.read) onMarkRead(item.id) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("notification_${item.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        if (!item.read) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(tokens.gold)
                            )
                            Spacer(Modifier.width(10.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.localizedTitle(isArabic),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = item.localizedBody(isArabic),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (item.createdAtMillis > 0L) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = CairoTimeUtils.formatDateTime(item.createdAtMillis, isArabic),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.gold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileScreen(
    profile: UserProfile?,
    isDemoMode: Boolean,
    isDarkTheme: Boolean,
    onToggleLanguage: () -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onSignOutOrExitDemo: () -> Unit
) {
    val tokens = DawrakThemeTokens.colors
    val roleLabelRes = when (profile?.parsedRole() ?: UserRole.CUSTOMER) {
        UserRole.OWNER -> R.string.role_owner
        UserRole.BARBER -> R.string.role_barber
        UserRole.CUSTOMER -> R.string.role_customer
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("profile_screen"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = dawrakString(R.string.nav_profile),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        // User Identity Card
        DawrakCard(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SalonAvatar(
                    initials = (profile?.displayName ?: "DR").take(2),
                    size = 58.dp
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile?.displayName?.ifBlank { "Dawrak User" } ?: "Dawrak User",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    if (!profile?.email.isNullOrBlank()) {
                        Text(
                            text = profile?.email.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill(
                            label = dawrakString(roleLabelRes),
                            containerColor = tokens.goldContainer,
                            contentColor = tokens.gold
                        )
                        if (isDemoMode) {
                            StatusPill(
                                label = dawrakString(R.string.demo_local_badge),
                                containerColor = tokens.warningContainer,
                                contentColor = tokens.warning
                            )
                        }
                    }
                }
            }
        }

        // Preferences Card (Arabic/English & Dark/Light)
        DawrakCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Language, contentDescription = null, tint = tokens.gold)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = dawrakString(R.string.switch_language),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                OutlinedButton(
                    onClick = onToggleLanguage,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.testTag("profile_language_toggle")
                ) {
                    Text(dawrakString(R.string.switch_language), color = tokens.gold)
                }
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = tokens.cardBorder)
            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (isDarkTheme) Icons.Default.DarkMode else Icons.Default.LightMode,
                        contentDescription = null,
                        tint = tokens.gold
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = dawrakString(if (isDarkTheme) R.string.dark_theme else R.string.light_theme),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Switch(
                    checked = isDarkTheme,
                    onCheckedChange = onToggleDarkTheme,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = tokens.onGold,
                        checkedTrackColor = tokens.gold
                    ),
                    modifier = Modifier.testTag("profile_theme_switch")
                )
            }
        }

        // Logout / Exit Demo CTA
        OutlinedButton(
            onClick = onSignOutOrExitDemo,
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, tokens.error),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = tokens.error),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("profile_sign_out_button")
        ) {
            Icon(
                imageVector = if (isDemoMode) Icons.Default.Science else Icons.Default.Logout,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = dawrakString(if (isDemoMode) R.string.demo_exit else R.string.logout_action),
                fontWeight = FontWeight.Bold
            )
        }
    }
}
