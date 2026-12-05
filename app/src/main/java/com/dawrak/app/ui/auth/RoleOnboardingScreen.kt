package com.dawrak.app.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dawrak.app.core.dawrakString
import com.dawrak.app.data.model.UserRole
import com.dawrak.app.ui.theme.DawrakThemeTokens
import com.example.R

@Composable
fun RoleOnboardingScreen(
    initialDisplayName: String,
    email: String,
    isLoading: Boolean,
    errorMessage: String?,
    onCompleteCustomerOrOwner: (role: UserRole, displayName: String, phone: String) -> Unit,
    onRedeemBarberInvite: (inviteCode: String, displayName: String) -> Unit,
    onSignOut: () -> Unit
) {
    var selectedRole by remember { mutableStateOf(UserRole.CUSTOMER) }
    var displayName by remember(initialDisplayName) { mutableStateOf(initialDisplayName) }
    var phone by remember { mutableStateOf("") }
    var inviteCode by remember { mutableStateOf("") }
    val tokens = DawrakThemeTokens.colors

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
            .widthIn(max = 600.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = dawrakString(R.string.choose_role_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            TextButton(onClick = onSignOut) {
                Text(dawrakString(R.string.logout_action), color = tokens.error)
            }
        }

        Text(
            text = dawrakString(R.string.choose_role_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (email.isNotBlank()) {
            Text(
                text = email,
                style = MaterialTheme.typography.labelMedium,
                color = tokens.gold
            )
        }

        RoleOptionCard(
            icon = Icons.Default.Person,
            title = dawrakString(R.string.role_customer),
            description = dawrakString(R.string.role_customer_desc),
            selected = selectedRole == UserRole.CUSTOMER,
            onClick = { selectedRole = UserRole.CUSTOMER },
            testTag = "select_role_customer"
        )

        RoleOptionCard(
            icon = Icons.Default.Storefront,
            title = dawrakString(R.string.role_owner),
            description = dawrakString(R.string.role_owner_desc),
            selected = selectedRole == UserRole.OWNER,
            onClick = { selectedRole = UserRole.OWNER },
            testTag = "select_role_owner"
        )

        RoleOptionCard(
            icon = Icons.Default.ContentCut,
            title = dawrakString(R.string.role_barber),
            description = dawrakString(R.string.role_barber_desc),
            selected = selectedRole == UserRole.BARBER,
            onClick = { selectedRole = UserRole.BARBER },
            testTag = "select_role_barber"
        )

        OutlinedTextField(
            value = displayName,
            onValueChange = { displayName = it },
            label = { Text(dawrakString(R.string.display_name_label)) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("onboarding_name_input")
        )

        if (selectedRole == UserRole.BARBER) {
            OutlinedTextField(
                value = inviteCode,
                onValueChange = { inviteCode = it.uppercase() },
                label = { Text(dawrakString(R.string.staff_invite_code_label)) },
                placeholder = { Text(dawrakString(R.string.staff_invite_hint)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_invite_code_input")
            )
        } else {
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text(dawrakString(R.string.phone_optional_label)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_phone_input")
            )
        }

        if (errorMessage != null) {
            Surface(
                color = tokens.errorContainer,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.error,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        Button(
            onClick = {
                if (selectedRole == UserRole.BARBER) {
                    onRedeemBarberInvite(inviteCode, displayName)
                } else {
                    onCompleteCustomerOrOwner(selectedRole, displayName, phone)
                }
            },
            enabled = !isLoading && displayName.isNotBlank() && (selectedRole != UserRole.BARBER || inviteCode.isNotBlank()),
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.buttonColors(
                containerColor = tokens.gold,
                contentColor = tokens.onGold
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("onboarding_continue_button")
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = tokens.onGold,
                    strokeWidth = 2.5.dp
                )
            } else {
                Text(
                    text = dawrakString(R.string.continue_action),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun RoleOptionCard(
    icon: ImageVector,
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val tokens = DawrakThemeTokens.colors
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = if (selected) tokens.goldContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) tokens.gold else tokens.cardBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) tokens.gold else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(28.dp)
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
