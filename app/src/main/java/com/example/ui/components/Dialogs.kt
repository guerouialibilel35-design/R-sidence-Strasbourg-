package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.LedgerCategory
import com.example.data.model.LedgerEntryEntity
import com.example.data.model.LedgerType
import com.example.data.model.PaymentMethod
import com.example.data.model.ResidentEntity
import com.example.data.model.ResidentType
import com.example.util.Formatters
import com.example.util.MonthUtils

@Composable
fun AddEditResidentDialog(
    existing: ResidentEntity? = null,
    defaultMonthlyFee: Double,
    currency: String,
    onDismiss: () -> Unit,
    onSave: (
        apartmentNumber: String,
        building: String,
        floor: Int,
        fullName: String,
        phone: String,
        email: String,
        residentType: ResidentType,
        monthlyFee: Double,
        moveInDate: String,
        notes: String
    ) -> Unit
) {
    var apt by remember { mutableStateOf(existing?.apartmentNumber ?: "") }
    var building by remember { mutableStateOf(existing?.building ?: "Bât. A") }
    var floorText by remember { mutableStateOf(existing?.floor?.toString() ?: "1") }
    var fullName by remember { mutableStateOf(existing?.fullName ?: "") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var email by remember { mutableStateOf(existing?.email ?: "") }
    var residentType by remember {
        mutableStateOf(existing?.let { ResidentType.fromName(it.residentType) } ?: ResidentType.PROPRIETAIRE)
    }
    var feeText by remember { mutableStateOf((existing?.monthlyFee ?: defaultMonthlyFee).toString().removeSuffix(".0")) }
    var moveInDate by remember { mutableStateOf(existing?.moveInDate ?: "2026-01-01") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (existing == null) "Ajouter un voisin" else "Modifier la fiche voisin",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it; showError = false },
                    label = { Text("Nom complet *") },
                    singleLine = true,
                    isError = showError && fullName.isBlank(),
                    modifier = Modifier.fillMaxWidth().testTag("resident_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = apt,
                        onValueChange = { apt = it; showError = false },
                        label = { Text("N° Appt *") },
                        placeholder = { Text("A-101") },
                        singleLine = true,
                        isError = showError && apt.isBlank(),
                        modifier = Modifier.weight(1f).testTag("resident_apt_input")
                    )
                    OutlinedTextField(
                        value = building,
                        onValueChange = { building = it },
                        label = { Text("Bâtiment") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = floorText,
                        onValueChange = { floorText = it.filter { c -> c.isDigit() || c == '-' } },
                        label = { Text("Étage") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = feeText,
                        onValueChange = { feeText = it.replace(',', '.') },
                        label = { Text("Mensualité ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1.3f).testTag("resident_fee_input")
                    )
                }
                Text("Statut d'occupation", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ResidentType.entries.forEach { type ->
                        FilterChip(
                            selected = residentType == type,
                            onClick = { residentType = type },
                            label = { Text(type.labelFr) }
                        )
                    }
                }
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Téléphone") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("E-mail") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = moveInDate,
                    onValueChange = { moveInDate = it },
                    label = { Text("Date d'entrée") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes personnelles") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (fullName.isBlank() || apt.isBlank()) {
                        showError = true
                    } else {
                        val fee = feeText.toDoubleOrNull() ?: defaultMonthlyFee
                        onSave(
                            apt, building, floorText.toIntOrNull() ?: 0, fullName,
                            phone, email, residentType, fee, moveInDate, notes
                        )
                    }
                },
                modifier = Modifier.testTag("save_resident_button")
            ) {
                Text("Enregistrer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}

@Composable
fun RecordPaymentDialog(
    resident: ResidentEntity,
    initialMonthKey: String,
    suggestedAmount: Double,
    currency: String,
    onDismiss: () -> Unit,
    onConfirm: (periodMonth: String, amount: Double, method: PaymentMethod, notes: String) -> Unit
) {
    val currentMonth = MonthUtils.currentMonthKey()
    val monthOptions = remember(currentMonth) {
        (5 downTo 0).map { MonthUtils.offsetMonth(currentMonth, -it) }
    }
    var selectedMonth by remember { mutableStateOf(initialMonthKey) }
    var amountText by remember {
        mutableStateOf(
            (if (suggestedAmount > 0) suggestedAmount else resident.monthlyFee)
                .toString().removeSuffix(".0")
        )
    }
    var method by remember { mutableStateOf(PaymentMethod.ESPECES) }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Encaisser une mensualité", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${resident.apartmentNumber} · ${resident.fullName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Mois concerné", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    monthOptions.forEach { mk ->
                        FilterChip(
                            selected = selectedMonth == mk,
                            onClick = { selectedMonth = mk },
                            label = { Text(MonthUtils.formatMonthShort(mk)) }
                        )
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.replace(',', '.') },
                    label = { Text("Montant encaissé ($currency)") },
                    supportingText = { Text("Mensualité normale : ${Formatters.money(resident.monthlyFee, currency)}") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("payment_amount_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = false,
                        onClick = { amountText = resident.monthlyFee.toString().removeSuffix(".0") },
                        label = { Text("Totalité") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = { amountText = (resident.monthlyFee / 2.0).toString().removeSuffix(".0") },
                        label = { Text("Moitié (50 %)") }
                    )
                }
                Text("Mode de paiement", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PaymentMethod.entries.forEach { m ->
                        FilterChip(
                            selected = method == m,
                            onClick = { method = m },
                            label = { Text(m.labelFr) }
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Note / Référence (optionnel)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull() ?: 0.0
                    if (amount > 0.0) {
                        onConfirm(selectedMonth, amount, method, notes)
                    }
                },
                modifier = Modifier.testTag("confirm_payment_button")
            ) {
                Text("Valider le reçu")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}

@Composable
fun AddEditLedgerDialog(
    initialType: LedgerType = LedgerType.DEPENSE,
    existing: LedgerEntryEntity? = null,
    currency: String,
    onDismiss: () -> Unit,
    onSave: (
        type: LedgerType,
        category: LedgerCategory,
        title: String,
        description: String,
        amount: Double,
        method: PaymentMethod,
        receiptRef: String
    ) -> Unit
) {
    var type by remember {
        mutableStateOf(existing?.let { LedgerType.fromName(it.type) } ?: initialType)
    }
    var category by remember(type) {
        val currentValid = existing?.let { LedgerCategory.fromName(it.category) }
        mutableStateOf(
            if (currentValid != null && currentValid.type == type) currentValid
            else LedgerCategory.forType(type).first()
        )
    }
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var amountText by remember { mutableStateOf(existing?.amount?.toString()?.removeSuffix(".0") ?: "") }
    var method by remember {
        mutableStateOf(existing?.let { PaymentMethod.fromName(it.method) } ?: PaymentMethod.VIREMENT)
    }
    var receiptRef by remember { mutableStateOf(existing?.receiptRef ?: "") }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (existing == null) "Nouvelle écriture comptable" else "Modifier l'écriture",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LedgerType.entries.forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = { type = t },
                            label = {
                                Text(t.labelFr, fontWeight = FontWeight.SemiBold)
                            },
                            modifier = Modifier.testTag("ledger_type_${t.name.lowercase()}")
                        )
                    }
                }
                Text("Catégorie", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LedgerCategory.forType(type).forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.labelFr) }
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; showError = false },
                    label = { Text("Intitulé *") },
                    placeholder = { Text(if (type == LedgerType.DEPENSE) "Ex: Facture électricité" else "Ex: Location parking") },
                    singleLine = true,
                    isError = showError && title.isBlank(),
                    modifier = Modifier.fillMaxWidth().testTag("ledger_title_input")
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.replace(',', '.'); showError = false },
                    label = { Text("Montant ($currency) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    isError = showError && (amountText.toDoubleOrNull() ?: 0.0) <= 0.0,
                    modifier = Modifier.fillMaxWidth().testTag("ledger_amount_input")
                )
                Text("Mode de règlement", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PaymentMethod.entries.forEach { m ->
                        FilterChip(
                            selected = method == m,
                            onClick = { method = m },
                            label = { Text(m.labelFr) }
                        )
                    }
                }
                OutlinedTextField(
                    value = receiptRef,
                    onValueChange = { receiptRef = it },
                    label = { Text("N° Facture / Pièce (optionnel)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Détails (optionnel)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    if (title.isBlank() || amt <= 0.0) {
                        showError = true
                    } else {
                        onSave(type, category, title, description, amt, method, receiptRef)
                    }
                },
                modifier = Modifier.testTag("save_ledger_button")
            ) {
                Text("Enregistrer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}

@Composable
fun ConfirmDeleteDialog(
    title: String,
    message: String,
    confirmLabel: String = "Supprimer",
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.testTag("confirm_delete_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}
