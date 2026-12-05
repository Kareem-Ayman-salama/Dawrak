package com.dawrak.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.dawrak.app.core.dawrakString
import com.dawrak.app.data.model.BookingStatus
import com.dawrak.app.data.model.UserRole
import com.dawrak.app.ui.theme.DawrakThemeTokens
import com.example.R

@Composable
fun DawrakCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = DawrakThemeTokens.colors.cardBorder,
    content: @Composable ColumnScope.() -> Unit
) {
    val cardModifier = if (onClick != null) {
        modifier.clip(MaterialTheme.shapes.medium).clickable(onClick = onClick)
    } else modifier

    Card(
        modifier = cardModifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

@Composable
fun DemoModeBanner(
    currentRole: UserRole,
    onSelectRole: (UserRole) -> Unit,
    onExitDemo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = DawrakThemeTokens.colors
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("demo_mode_banner"),
        color = tokens.warningContainer,
        border = BorderStroke(1.dp, tokens.warning.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Science,
                        contentDescription = null,
                        tint = tokens.warning,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = dawrakString(R.string.demo_banner_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(
                    onClick = onExitDemo,
                    modifier = Modifier.testTag("demo_exit_button")
                ) {
                    Text(
                        text = dawrakString(R.string.demo_exit),
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.warning,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    UserRole.CUSTOMER to R.string.role_customer,
                    UserRole.OWNER to R.string.role_owner,
                    UserRole.BARBER to R.string.role_barber
                ).forEach { (role, labelRes) ->
                    val selected = currentRole == role
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectRole(role) },
                        label = {
                            Text(
                                text = dawrakString(labelRes),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = tokens.gold,
                            selectedLabelColor = tokens.onGold
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("demo_role_${role.name.lowercase()}")
                    )
                }
            }
        }
    }
}

@Composable
fun OfflineStaleBanner(modifier: Modifier = Modifier) {
    val tokens = DawrakThemeTokens.colors
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("offline_stale_banner"),
        color = tokens.errorContainer,
        border = BorderStroke(1.dp, tokens.error.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.CloudOff,
                contentDescription = dawrakString(R.string.offline_banner_title),
                tint = tokens.error,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = dawrakString(R.string.offline_banner_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = tokens.error
                )
                Text(
                    text = dawrakString(R.string.offline_banner_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
fun StatusPill(
    label: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = containerColor
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            maxLines = 1
        )
    }
}

@Composable
fun BookingStatusBadge(status: BookingStatus, modifier: Modifier = Modifier) {
    val tokens = DawrakThemeTokens.colors
    val (resId, bg, fg) = when (status) {
        BookingStatus.RESERVED -> Triple(R.string.status_reserved, tokens.goldContainer, tokens.gold)
        BookingStatus.WAITING -> Triple(R.string.status_waiting, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurface)
        BookingStatus.CHECKED_IN -> Triple(R.string.status_checked_in, tokens.goldContainer, tokens.gold)
        BookingStatus.CALLED -> Triple(R.string.status_called, tokens.warningContainer, tokens.warning)
        BookingStatus.IN_PROGRESS -> Triple(R.string.status_in_progress, tokens.successContainer, tokens.success)
        BookingStatus.COMPLETED -> Triple(R.string.status_completed, tokens.successContainer, tokens.success)
        BookingStatus.CANCELLED -> Triple(R.string.status_cancelled, tokens.errorContainer, tokens.error)
        BookingStatus.SKIPPED -> Triple(R.string.status_skipped, tokens.warningContainer, tokens.warning)
        BookingStatus.NO_SHOW -> Triple(R.string.status_no_show, tokens.errorContainer, tokens.error)
    }
    StatusPill(label = dawrakString(resId), containerColor = bg, contentColor = fg, modifier = modifier)
}

@Composable
fun SalonAvatar(
    initials: String,
    imageUri: String = "",
    size: Dp = 48.dp,
    modifier: Modifier = Modifier
) {
    val tokens = DawrakThemeTokens.colors
    if (imageUri.isNotBlank()) {
        AsyncImage(
            model = imageUri,
            contentDescription = initials,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(tokens.goldContainer)
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(tokens.goldContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initials.ifBlank { "DR" }.take(2).uppercase(),
                style = MaterialTheme.typography.titleMedium,
                color = tokens.gold,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun DawrakSectionHeader(
    title: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold
        )
        if (actionLabel != null && onActionClick != null) {
            TextButton(onClick = onActionClick) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = DawrakThemeTokens.colors.gold
                )
            }
        }
    }
}

@Composable
fun DawrakEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(DawrakThemeTokens.colors.goldContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = DawrakThemeTokens.colors.gold,
                modifier = Modifier.size(30.dp)
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onAction,
                shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.buttonColors(
                    containerColor = DawrakThemeTokens.colors.gold,
                    contentColor = DawrakThemeTokens.colors.onGold
                )
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun DawrakLoadingState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator(color = DawrakThemeTokens.colors.gold)
        Spacer(Modifier.height(12.dp))
        Text(
            text = dawrakString(R.string.loading_label),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun ConfirmActionDialog(
    title: String,
    message: String,
    confirmLabel: String,
    dismissLabel: String,
    isDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(text = message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = if (isDestructive) {
                    ButtonDefaults.buttonColors(
                        containerColor = DawrakThemeTokens.colors.error,
                        contentColor = Color.White
                    )
                } else {
                    ButtonDefaults.buttonColors(
                        containerColor = DawrakThemeTokens.colors.gold,
                        contentColor = DawrakThemeTokens.colors.onGold
                    )
                }
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(dismissLabel)
            }
        }
    )
}
