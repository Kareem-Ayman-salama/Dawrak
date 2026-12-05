package com.dawrak.app.ui.owner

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dawrak.app.core.AppLanguage
import com.dawrak.app.core.LocalAppLanguage
import com.dawrak.app.core.dawrakString
import com.dawrak.app.data.model.Booking
import com.dawrak.app.data.model.BookingStatus
import com.dawrak.app.ui.components.DawrakCard
import com.dawrak.app.ui.components.StatusPill
import com.dawrak.app.ui.theme.DawrakThemeTokens
import com.dawrak.app.ui.theme.JetBrainsMonoFontFamily
import com.dawrak.app.ui.viewmodel.SalonDetailBundle
import com.example.R

@Composable
fun OwnerDashboardScreen(
    detail: SalonDetailBundle,
    bookings: List<Booking>,
    onToggleSalonOpen: (Boolean) -> Unit,
    onQuickAddWalkIn: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenAppointments: () -> Unit,
    onOpenShareCode: () -> Unit
) {
    val isArabic = LocalAppLanguage.current == AppLanguage.ARABIC
    val tokens = DawrakThemeTokens.colors
    val salon = detail.salon ?: return

    val waitingCount = bookings.count { it.parsedStatus().isWaitingForService }
    val activeServices = bookings.count { it.parsedStatus() == BookingStatus.IN_PROGRESS }
    val availableBarbers = detail.barbers.count { it.active && it.available && !it.paused }
    val completedBookings = bookings.filter { it.parsedStatus() == BookingStatus.COMPLETED }
    val cancelledCount = bookings.count {
        val st = it.parsedStatus()
        st == BookingStatus.CANCELLED || st == BookingStatus.NO_SHOW || st == BookingStatus.SKIPPED
    }
    val avgWait = detail.queueStates.values
        .map { it.estimatedWaitMinutesForNewJoiner }
        .takeIf { it.isNotEmpty() }
        ?.average()
        ?.toInt() ?: 0
    val estimatedRevenue = bookings
        .filter { it.parsedStatus() == BookingStatus.COMPLETED || it.parsedStatus() == BookingStatus.IN_PROGRESS || it.parsedStatus().isWaitingForService }
        .sumOf { it.servicePriceSnapshot }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("owner_dashboard_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Salon Header & Open/Closed Switch
        item {
            DawrakCard(borderColor = tokens.gold, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = salon.localizedName(isArabic),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            StatusPill(
                                label = salon.salonCode,
                                containerColor = tokens.goldContainer,
                                contentColor = tokens.gold
                            )
                            StatusPill(
                                label = dawrakString(if (salon.open) R.string.salon_open else R.string.salon_closed),
                                containerColor = if (salon.open) tokens.successContainer else tokens.errorContainer,
                                contentColor = if (salon.open) tokens.success else tokens.error
                            )
                        }
                    }
                    Switch(
                        checked = salon.open,
                        onCheckedChange = onToggleSalonOpen,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = tokens.onGold,
                            checkedTrackColor = tokens.gold
                        ),
                        modifier = Modifier.testTag("owner_salon_open_switch")
                    )
                }
            }
        }

        // Quick Actions Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onQuickAddWalkIn,
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.gold, contentColor = tokens.onGold),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("dashboard_add_walkin_button")
                ) {
                    Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(dawrakString(R.string.quick_add_walkin), maxLines = 1, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onOpenShareCode,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, tokens.gold),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("dashboard_share_code_button")
                ) {
                    Icon(Icons.Default.QrCode2, contentDescription = null, tint = tokens.gold, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(dawrakString(R.string.quick_share_code), color = tokens.gold, maxLines = 1, fontWeight = FontWeight.Bold)
                }
            }
        }

        // 8 KPI Cards (2x4 grid)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiCard(dawrakString(R.string.kpi_today_bookings), bookings.size.toString(), tokens.gold, Modifier.weight(1f))
                    KpiCard(dawrakString(R.string.kpi_waiting), waitingCount.toString(), tokens.warning, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiCard(dawrakString(R.string.kpi_active_services), activeServices.toString(), tokens.success, Modifier.weight(1f))
                    KpiCard(dawrakString(R.string.kpi_available_barbers), "$availableBarbers/${detail.barbers.size}", tokens.gold, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiCard(dawrakString(R.string.kpi_completed), completedBookings.size.toString(), tokens.success, Modifier.weight(1f))
                    KpiCard(dawrakString(R.string.kpi_cancelled), cancelledCount.toString(), tokens.error, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiCard(dawrakString(R.string.kpi_avg_wait), dawrakString(R.string.minutes_format, avgWait), tokens.gold, Modifier.weight(1f))
                    KpiCard(dawrakString(R.string.kpi_estimated_revenue), dawrakString(R.string.egp_format, estimatedRevenue), tokens.gold, Modifier.weight(1f))
                }
            }
        }

        // Navigation Shortcuts
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenQueue,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("dashboard_manage_queue_button")
                ) {
                    Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(dawrakString(R.string.quick_manage_queue), maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenAppointments,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("dashboard_appointments_button")
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(dawrakString(R.string.nav_appointments), maxLines = 1)
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun KpiCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    DawrakCard(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = accent
        )
    }
}
