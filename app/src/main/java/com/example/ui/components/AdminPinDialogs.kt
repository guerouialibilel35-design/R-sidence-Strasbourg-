package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.UserRole
import com.example.util.AdminPinHelper
import kotlinx.coroutines.delay

@Composable
fun AdminPinUnlockDialog(
    targetRole: UserRole,
    onVerifyPin: (String) -> Boolean,
    onUnlocked: () -> Unit,
    onDismiss: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var showPin by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var failedAttempts by remember { mutableIntStateOf(0) }
    var lockoutSeconds by remember { mutableIntStateOf(0) }

    LaunchedEffect(lockoutSeconds) {
        if (lockoutSeconds > 0) {
            delay(1000L)
            lockoutSeconds -= 1
            if (lockoutSeconds == 0) {
                errorMessage = null
            }
        }
    }

    val isLockedOut = lockoutSeconds > 0

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Code administrateur requis",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Entrez le code admin pour passer ce smartphone en mode « ${targetRole.labelFr} ».",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { input ->
                        if (input.length <= AdminPinHelper.MAX_LENGTH && input.all { it.isDigit() }) {
                            pin = input
                            if (!isLockedOut) errorMessage = null
                        }
                    },
                    enabled = !isLockedOut,
                    label = { Text("Code admin (4 à 8 chiffres)") },
                    singleLine = true,
                    isError = errorMessage != null,
                    visualTransformation = if (showPin) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    trailingIcon = {
                        IconButton(
                            onClick = { showPin = !showPin },
                            modifier = Modifier.testTag("admin_pin_unlock_visibility")
                        ) {
                            Icon(
                                imageVector = if (showPin) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showPin) "Masquer le code" else "Afficher le code"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_pin_unlock_input")
                )
                if (errorMessage != null || isLockedOut) {
                    Text(
                        text = if (isLockedOut) {
                            "Trop de tentatives. Réessayez dans ${lockoutSeconds} s."
                        } else {
                            errorMessage.orEmpty()
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isLockedOut) return@Button
                    if (onVerifyPin(pin)) {
                        onUnlocked()
                    } else {
                        failedAttempts += 1
                        pin = ""
                        if (failedAttempts >= 5) {
                            lockoutSeconds = 30
                            failedAttempts = 0
                            errorMessage = null
                        } else {
                            val remaining = 5 - failedAttempts
                            errorMessage = "Code incorrect ($remaining essai(s) restant(s))."
                        }
                    }
                },
                enabled = !isLockedOut && pin.length >= AdminPinHelper.MIN_LENGTH,
                modifier = Modifier.testTag("admin_pin_unlock_confirm")
            ) {
                Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Valider")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("admin_pin_unlock_cancel")
            ) {
                Text("Annuler")
            }
        }
    )
}

private enum class AdminPinDialogMode {
    CREATE,
    CHANGE,
    REMOVE
}

@Composable
fun AdminPinSetupDialog(
    isAlreadyEnabled: Boolean,
    onSetPin: (newPin: String) -> String?,
    onChangePin: (currentPin: String, newPin: String) -> String?,
    onRemovePin: (currentPin: String) -> String?,
    onDismiss: () -> Unit
) {
    var mode by remember(isAlreadyEnabled) {
        mutableStateOf(if (isAlreadyEnabled) AdminPinDialogMode.CHANGE else AdminPinDialogMode.CREATE)
    }
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var showPins by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val title = when (mode) {
        AdminPinDialogMode.CREATE -> "Activer le code admin"
        AdminPinDialogMode.CHANGE -> "Modifier le code admin"
        AdminPinDialogMode.REMOVE -> "Désactiver le code admin"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = if (mode == AdminPinDialogMode.REMOVE) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                }
            )
        },
        title = {
            Text(text = title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isAlreadyEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TextButton(
                            onClick = {
                                mode = AdminPinDialogMode.CHANGE
                                errorMessage = null
                            },
                            modifier = Modifier.testTag("admin_pin_mode_change")
                        ) {
                            Text(
                                "Modifier",
                                fontWeight = if (mode == AdminPinDialogMode.CHANGE) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                        TextButton(
                            onClick = {
                                mode = AdminPinDialogMode.REMOVE
                                errorMessage = null
                            },
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier.testTag("admin_pin_mode_remove")
                        ) {
                            Text(
                                "Désactiver",
                                fontWeight = if (mode == AdminPinDialogMode.REMOVE) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }

                Text(
                    text = when (mode) {
                        AdminPinDialogMode.CREATE ->
                            "Protège le changement de rôle (Syndic ↔ Gardien). Lors de la prochaine synchro P2P depuis le téléphone Syndic, le téléphone du gardien sera automatiquement verrouillé avec ce code."
                        AdminPinDialogMode.CHANGE ->
                            "Saisissez votre code actuel puis choisissez un nouveau code de 4 à 8 chiffres."
                        AdminPinDialogMode.REMOVE ->
                            "Saisissez votre code admin actuel pour retirer la protection du changement de rôle."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val visual = if (showPins) VisualTransformation.None else PasswordVisualTransformation()
                val numericKb = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)

                if (isAlreadyEnabled) {
                    OutlinedTextField(
                        value = currentPin,
                        onValueChange = { input ->
                            if (input.length <= AdminPinHelper.MAX_LENGTH && input.all { it.isDigit() }) {
                                currentPin = input
                                errorMessage = null
                            }
                        },
                        label = { Text("Code actuel") },
                        singleLine = true,
                        visualTransformation = visual,
                        keyboardOptions = numericKb,
                        trailingIcon = {
                            IconButton(onClick = { showPins = !showPins }) {
                                Icon(
                                    imageVector = if (showPins) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showPins) "Masquer" else "Afficher"
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_pin_current_input")
                    )
                }

                if (mode != AdminPinDialogMode.REMOVE) {
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { input ->
                            if (input.length <= AdminPinHelper.MAX_LENGTH && input.all { it.isDigit() }) {
                                newPin = input
                                errorMessage = null
                            }
                        },
                        label = { Text("Nouveau code (4 à 8 chiffres)") },
                        singleLine = true,
                        visualTransformation = visual,
                        keyboardOptions = numericKb,
                        trailingIcon = if (!isAlreadyEnabled) {
                            {
                                IconButton(onClick = { showPins = !showPins }) {
                                    Icon(
                                        imageVector = if (showPins) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = if (showPins) "Masquer" else "Afficher"
                                    )
                                }
                            }
                        } else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_pin_new_input")
                    )
                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = { input ->
                            if (input.length <= AdminPinHelper.MAX_LENGTH && input.all { it.isDigit() }) {
                                confirmPin = input
                                errorMessage = null
                            }
                        },
                        label = { Text("Confirmer le nouveau code") },
                        singleLine = true,
                        visualTransformation = visual,
                        keyboardOptions = numericKb,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_pin_confirm_input")
                    )
                }

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val err = when (mode) {
                        AdminPinDialogMode.CREATE -> {
                            when {
                                !AdminPinHelper.isValidPinFormat(newPin) ->
                                    "Choisissez un code de 4 à 8 chiffres."
                                newPin != confirmPin ->
                                    "Les deux codes ne correspondent pas."
                                else -> onSetPin(newPin)
                            }
                        }
                        AdminPinDialogMode.CHANGE -> {
                            when {
                                currentPin.length < AdminPinHelper.MIN_LENGTH ->
                                    "Saisissez le code admin actuel."
                                !AdminPinHelper.isValidPinFormat(newPin) ->
                                    "Le nouveau code doit contenir 4 à 8 chiffres."
                                newPin != confirmPin ->
                                    "Les deux nouveaux codes ne correspondent pas."
                                else -> onChangePin(currentPin, newPin)
                            }
                        }
                        AdminPinDialogMode.REMOVE -> {
                            if (currentPin.length < AdminPinHelper.MIN_LENGTH) {
                                "Saisissez le code admin actuel."
                            } else {
                                onRemovePin(currentPin)
                            }
                        }
                    }
                    if (err != null) {
                        errorMessage = err
                    } else {
                        onDismiss()
                    }
                },
                colors = if (mode == AdminPinDialogMode.REMOVE) {
                    ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                } else {
                    ButtonDefaults.buttonColors()
                },
                modifier = Modifier.testTag("admin_pin_setup_save")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        when (mode) {
                            AdminPinDialogMode.CREATE -> "Activer"
                            AdminPinDialogMode.CHANGE -> "Enregistrer"
                            AdminPinDialogMode.REMOVE -> "Désactiver"
                        }
                    )
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("admin_pin_setup_cancel")
            ) {
                Text("Annuler")
            }
        }
    )
}
