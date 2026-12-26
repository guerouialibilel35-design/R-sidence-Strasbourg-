package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.CurrencyOption
import com.example.ui.SyndicUiState
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.GoogleCloudBackupCard
import com.example.ui.components.SyndicCard
import com.google.firebase.auth.FirebaseUser

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: SyndicUiState,
    onBack: () -> Unit,
    onSaveResidence: (name: String, address: String, defaultFee: Double, currency: String, deviceLabel: String) -> Unit,
    onUpdateReminders: (enabled: Boolean, dayOfMonth: Int) -> Unit,
    onTestNotification: () -> Unit,
    onResetSampleData: () -> Unit,
    onClearAllData: () -> Unit,
    onCloudSignedIn: (FirebaseUser) -> Unit,
    onCloudSignedOut: () -> Unit,
    onCloudAuthError: (String) -> Unit,
    onBackupCloudNow: () -> Unit,
    onRestoreCloudNow: () -> Unit,
    onToggleAutoCloudBackup: (Boolean) -> Unit,
    onOpenAdminPinSetup: () -> Unit
) {
    val s = state.settings
    var name by remember(s.residenceName) { mutableStateOf(s.residenceName) }
    var address by remember(s.residenceAddress) { mutableStateOf(s.residenceAddress) }
    var feeText by remember(s.defaultMonthlyFee) { mutableStateOf(s.defaultMonthlyFee.toString().removeSuffix(".0")) }
    var currency by remember(s.currencySymbol) { mutableStateOf(s.currencySymbol) }
    var deviceLabel by remember(s.deviceLabel) { mutableStateOf(s.deviceLabel) }
    var remindersEnabled by remember(s.remindersEnabled) { mutableStateOf(s.remindersEnabled) }
    var reminderDay by remember(s.reminderDayOfMonth) { mutableFloatStateOf(s.reminderDayOfMonth.toFloat()) }

    var showClearDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    val selectedOption = CurrencyOption.fromSymbol(currency)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Paramètres", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Retour")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                GoogleCloudBackupCard(
                    state = state,
                    onSignedIn = onCloudSignedIn,
                    onSignedOut = onCloudSignedOut,
                    onAuthError = onCloudAuthError,
                    onBackupNow = onBackupCloudNow,
                    onRestoreNow = onRestoreCloudNow,
                    onToggleAutoBackup = onToggleAutoCloudBackup
                )
            }
            item {
                SyndicCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            "Identité de la résidence",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Nom de la résidence") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = it },
                            label = { Text("Adresse") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = deviceLabel,
                            onValueChange = { deviceLabel = it },
                            label = { Text("Nom de ce téléphone (visible en synchro P2P)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = feeText,
                            onValueChange = { feeText = it.replace(',', '.') },
                            label = { Text("Mensualité par défaut (${selectedOption.symbol})") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text(
                            text = "Devise active : ${selectedOption.fullLabel}",
                            style = MaterialTheme.typography.labelLarge
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CurrencyOption.entries.forEach { opt ->
                                FilterChip(
                                    selected = selectedOption == opt,
                                    onClick = { currency = opt.symbol },
                                    label = { Text("${opt.flag} ${opt.symbol} · ${opt.code}") },
                                    modifier = Modifier.testTag("currency_${opt.code.lowercase()}")
                                )
                            }
                        }

                        Button(
                            onClick = {
                                onSaveResidence(
                                    name,
                                    address,
                                    feeText.toDoubleOrNull() ?: s.defaultMonthlyFee,
                                    currency,
                                    deviceLabel
                                )
                            },
                            modifier = Modifier.fillMaxWidth().testTag("save_settings_button")
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Enregistrer les paramètres")
                        }
                    }
                }
            }

            item {
                SyndicCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (s.isRoleLockEnabled) Icons.Rounded.Lock else Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Code admin (protection du rôle)",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        Text(
                            text = if (s.isRoleLockEnabled) {
                                "Activé · Le gardien ne peut pas changer le rôle du smartphone sans ce code. Il se synchronise automatiquement depuis un téléphone Syndic vers le gardien."
                            } else {
                                "Désactivé · Définissez un code secret (4 à 8 chiffres) pour empêcher le gardien de basculer son téléphone en mode Syndic."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onOpenAdminPinSetup,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_admin_pin_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                if (s.isRoleLockEnabled) {
                                    "Modifier ou désactiver le code admin"
                                } else {
                                    "Définir un code admin"
                                }
                            )
                        }
                    }
                }
            }

            item {
                SyndicCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Notifications de rappel", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Activer les rappels d'impayés", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "Alerte le ${reminderDay.toInt()} de chaque mois",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = remindersEnabled,
                                onCheckedChange = {
                                    remindersEnabled = it
                                    onUpdateReminders(it, reminderDay.toInt())
                                }
                            )
                        }
                        Slider(
                            value = reminderDay,
                            onValueChange = { reminderDay = it },
                            valueRange = 1f..28f,
                            steps = 26,
                            onValueChangeFinished = { onUpdateReminders(remindersEnabled, reminderDay.toInt()) }
                        )
                        OutlinedButton(
                            onClick = onTestNotification,
                            modifier = Modifier.fillMaxWidth().testTag("test_notification_button")
                        ) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Tester une notification de rappel")
                        }
                    }
                }
            }

            item {
                SyndicCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Données hors ligne", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        Text(
                            "Les données sont stockées localement sur votre smartphone et peuvent être échangées en temps réel via Bluetooth ou Wi-Fi Direct.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(onClick = { showResetDialog = true }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Recharger les données de démo")
                        }
                        OutlinedButton(
                            onClick = { showClearDialog = true },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Vider toutes les données")
                        }
                    }
                }
            }
        }
    }

    if (showResetDialog) {
        ConfirmDeleteDialog(
            title = "Recharger la démo ?",
            message = "Les données actuelles seront remplacées par l'immeuble d'exemple (Residence Strasbourg).",
            confirmLabel = "Recharger",
            onDismiss = { showResetDialog = false },
            onConfirm = {
                showResetDialog = false
                onResetSampleData()
            }
        )
    }
    if (showClearDialog) {
        ConfirmDeleteDialog(
            title = "Effacer toutes les données ?",
            message = "Cette action supprimera tous les voisins, paiements, extras et écritures stockés localement.",
            confirmLabel = "Tout effacer",
            onDismiss = { showClearDialog = false },
            onConfirm = {
                showClearDialog = false
                onClearAllData()
            }
        )
    }
}
