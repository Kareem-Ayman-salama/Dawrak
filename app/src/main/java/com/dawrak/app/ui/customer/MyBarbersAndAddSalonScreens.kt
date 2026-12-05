package com.dawrak.app.ui.customer

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.dawrak.app.data.model.Salon
import com.dawrak.app.ui.components.ConfirmActionDialog
import com.dawrak.app.ui.components.DawrakCard
import com.dawrak.app.ui.components.DawrakEmptyState
import com.dawrak.app.ui.components.QrScannerDialog
import com.dawrak.app.ui.components.SalonAvatar
import com.dawrak.app.ui.components.StatusPill
import com.dawrak.app.ui.theme.DawrakThemeTokens
import com.dawrak.app.ui.theme.JetBrainsMonoFontFamily
import com.dawrak.app.utils.CairoTimeUtils
import com.example.R

@Composable
fun MyBarbersScreen(
    savedSalons: List<Salon>,
    onAddSalonClick: () -> Unit,
    onOpenSalon: (String) -> Unit,
    onRemoveSalon: (String) -> Unit
) {
    val isArabic = LocalAppLanguage.current == AppLanguage.ARABIC
    val tokens = DawrakThemeTokens.colors
    var salonPendingDelete by remember { mutableStateOf<Salon?>(null) }

    if (salonPendingDelete != null) {
        ConfirmActionDialog(
            title = dawrakString(R.string.remove_salon),
            message = dawrakString(R.string.remove_salon_confirm),
            confirmLabel = dawrakString(R.string.remove_salon),
            dismissLabel = dawrakString(R.string.cancel_action),
            isDestructive = true,
            onConfirm = {
                salonPendingDelete?.let { onRemoveSalon(it.id) }
                salonPendingDelete = null
            },
            onDismiss = { salonPendingDelete = null }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("my_barbers_screen"),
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
                    text = dawrakString(R.string.nav_my_barbers),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Button(
                    onClick = onAddSalonClick,
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.gold,
                        contentColor = tokens.onGold
                    ),
                    modifier = Modifier.testTag("my_barbers_add_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(dawrakString(R.string.add_salon_button))
                }
            }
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
                    onOpen = { onOpenSalon(salon.id) },
                    trailingAction = {
                        IconButton(
                            onClick = { salonPendingDelete = salon },
                            modifier = Modifier.testTag("remove_salon_${salon.salonCode}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = dawrakString(R.string.remove_salon),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun AddSalonScreen(
    previewSalon: Salon?,
    isLoading: Boolean,
    errorCode: String?,
    onValidateCode: (String) -> Unit,
    onConfirmAdd: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val isArabic = LocalAppLanguage.current == AppLanguage.ARABIC
    val tokens = DawrakThemeTokens.colors
    var codeInput by remember { mutableStateOf("") }
    var showQrScanner by remember { mutableStateOf(false) }

    if (showQrScanner) {
        QrScannerDialog(
            onCodeScanned = { scannedCode ->
                showQrScanner = false
                codeInput = scannedCode
                onValidateCode(scannedCode)
            },
            onDismiss = { showQrScanner = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("add_salon_screen"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("add_salon_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = dawrakString(R.string.back_action)
                )
            }
            Text(
                text = dawrakString(R.string.add_salon_button),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }

        DawrakCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = dawrakString(R.string.enter_salon_code),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = dawrakString(R.string.onboarding_slide2_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(14.dp))

            OutlinedTextField(
                value = codeInput,
                onValueChange = { codeInput = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(10) },
                label = { Text(dawrakString(R.string.enter_salon_code)) },
                placeholder = { Text(dawrakString(R.string.salon_code_hint)) },
                singleLine = true,
                textStyle = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("salon_code_input")
            )

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onValidateCode(codeInput) },
                    enabled = !isLoading && codeInput.length >= 4,
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.gold,
                        contentColor = tokens.onGold
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("validate_salon_code_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = tokens.onGold,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(dawrakString(R.string.validate_code_button), fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedButton(
                    onClick = { showQrScanner = true },
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, tokens.gold),
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("open_qr_scanner_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.QrCodeScanner,
                        contentDescription = dawrakString(R.string.scan_qr_button),
                        tint = tokens.gold
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(dawrakString(R.string.scan_qr_button), color = tokens.gold)
                }
            }
        }

        if (errorCode != null) {
            Surface(
                color = tokens.errorContainer,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_salon_error_banner")
            ) {
                Text(
                    text = localizedErrorMessage(errorCode),
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.error,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }

        if (previewSalon != null) {
            DawrakCard(
                borderColor = tokens.gold,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_salon_preview_card")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SalonAvatar(
                        initials = previewSalon.nameEn.ifBlank { previewSalon.nameAr }.take(2),
                        imageUri = previewSalon.imageUri,
                        size = 56.dp
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = previewSalon.localizedName(isArabic),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${previewSalon.nameEn} • ${previewSalon.salonCode}",
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.gold
                        )
                    }
                    StatusPill(
                        label = dawrakString(if (previewSalon.open) R.string.salon_open else R.string.salon_closed),
                        containerColor = if (previewSalon.open) tokens.successContainer else tokens.errorContainer,
                        contentColor = if (previewSalon.open) tokens.success else tokens.error
                    )
                }
                Spacer(Modifier.height(10.dp))
                if (previewSalon.address.isNotBlank()) {
                    Text(
                        text = previewSalon.address,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "${dawrakString(R.string.working_hours_label)}: ${
                        CairoTimeUtils.formatWorkingHours(
                            previewSalon.openHour,
                            previewSalon.openMinute,
                            previewSalon.closeHour,
                            previewSalon.closeMinute,
                            isArabic
                        )
                    }",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = dawrakString(R.string.barbers_count_format, previewSalon.barberCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = onConfirmAdd,
                    enabled = !isLoading,
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.gold,
                        contentColor = tokens.onGold
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("confirm_add_salon_button")
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(dawrakString(R.string.confirm_add_salon), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun localizedErrorMessage(rawError: String): String {
    return when {
        rawError.contains("INVALID_SALON_CODE", ignoreCase = true) -> dawrakString(R.string.error_invalid_salon_code)
        rawError.contains("DUPLICATE_SALON", ignoreCase = true) -> dawrakString(R.string.error_duplicate_salon)
        rawError.contains("SALON_DISABLED", ignoreCase = true) -> dawrakString(R.string.error_disabled_salon)
        rawError.contains("SALON_CLOSED", ignoreCase = true) -> dawrakString(R.string.error_salon_closed)
        rawError.contains("BARBER_UNAVAILABLE", ignoreCase = true) ||
            rawError.contains("BARBER_PAUSED", ignoreCase = true) -> dawrakString(R.string.error_barber_unavailable)
        rawError.contains("DUPLICATE_ACTIVE_BOOKING", ignoreCase = true) -> dawrakString(R.string.error_duplicate_booking)
        rawError.contains("BARBER_ALREADY_IN_SERVICE", ignoreCase = true) -> dawrakString(R.string.error_barber_busy_already)
        rawError.contains("SLOT_CONFLICT", ignoreCase = true) -> dawrakString(R.string.error_slot_conflict)
        rawError.contains("PAST_APPOINTMENT", ignoreCase = true) -> dawrakString(R.string.error_past_appointment)
        else -> rawError.ifBlank { dawrakString(R.string.error_generic) }
    }
}
