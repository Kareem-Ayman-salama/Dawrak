package com.dawrak.app.ui.owner

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.dawrak.app.core.dawrakString
import com.dawrak.app.data.model.BarberService
import com.dawrak.app.ui.components.DawrakCard
import com.dawrak.app.ui.components.SalonAvatar
import com.dawrak.app.ui.theme.DawrakThemeTokens
import com.example.R

@Composable
fun OwnerSalonSetupScreen(
    isLoading: Boolean,
    errorMessage: String?,
    onCreateSalon: (
        nameEn: String,
        nameAr: String,
        address: String,
        contactPhone: String,
        openHour: Int,
        closeHour: Int,
        workingDays: List<Int>,
        imageUri: String,
        initialServices: List<BarberService>
    ) -> Unit
) {
    val tokens = DawrakThemeTokens.colors
    var nameAr by remember { mutableStateOf("") }
    var nameEn by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var openHourText by remember { mutableStateOf("10") }
    var closeHourText by remember { mutableStateOf("23") }
    var imageUri by remember { mutableStateOf("") }

    // Zero-permission Android Photo Picker (Google Play compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) imageUri = uri.toString()
    }

    val starterServices = remember {
        listOf(
            BarberService(nameEn = "Haircut", nameAr = "حلاقة شعر", durationMinutes = 20, priceEgp = 100),
            BarberService(nameEn = "Beard Trim", nameAr = "تحديد ذقن", durationMinutes = 15, priceEgp = 60),
            BarberService(nameEn = "Haircut & Beard", nameAr = "شعر وذقن", durationMinutes = 35, priceEgp = 150)
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("owner_salon_setup_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Storefront, contentDescription = null, tint = tokens.gold, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                text = dawrakString(R.string.create_salon_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }

        DawrakCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SalonAvatar(
                    initials = nameEn.ifBlank { nameAr }.ifBlank { "DR" }.take(2),
                    imageUri = imageUri,
                    size = 56.dp
                )
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, tokens.gold),
                    modifier = Modifier.testTag("pick_salon_photo_button")
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = tokens.gold, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(dawrakString(R.string.pick_salon_photo), color = tokens.gold)
                }
            }

            Spacer(Modifier.height(14.dp))

            OutlinedTextField(
                value = nameAr,
                onValueChange = { nameAr = it },
                label = { Text(dawrakString(R.string.salon_name_ar_label)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("setup_salon_name_ar")
            )
            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = nameEn,
                onValueChange = { nameEn = it },
                label = { Text(dawrakString(R.string.salon_name_en_label)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("setup_salon_name_en")
            )
            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text(dawrakString(R.string.salon_address_label)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("setup_salon_address")
            )
            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text(dawrakString(R.string.salon_phone_label)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("setup_salon_phone")
            )
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = openHourText,
                    onValueChange = { openHourText = it.filter(Char::isDigit).take(2) },
                    label = { Text(dawrakString(R.string.opening_time_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = closeHourText,
                    onValueChange = { closeHourText = it.filter(Char::isDigit).take(2) },
                    label = { Text(dawrakString(R.string.closing_time_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (errorMessage != null) {
            Surface(color = tokens.errorContainer, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = errorMessage,
                    color = tokens.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        Button(
            onClick = {
                val openH = (openHourText.toIntOrNull() ?: 10).coerceIn(0, 22)
                val closeH = (closeHourText.toIntOrNull() ?: 23).coerceIn(openH + 1, 23)
                onCreateSalon(
                    nameEn.ifBlank { nameAr }.trim(),
                    nameAr.ifBlank { nameEn }.trim(),
                    address.trim(),
                    phone.trim(),
                    openH,
                    closeH,
                    listOf(1, 2, 3, 4, 5, 6, 7),
                    imageUri,
                    starterServices
                )
            },
            enabled = !isLoading && (nameAr.isNotBlank() || nameEn.isNotBlank()),
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.buttonColors(containerColor = tokens.gold, contentColor = tokens.onGold),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("create_salon_submit_button")
        ) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), color = tokens.onGold, strokeWidth = 2.dp)
            } else {
                Text(dawrakString(R.string.create_salon_button), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}
