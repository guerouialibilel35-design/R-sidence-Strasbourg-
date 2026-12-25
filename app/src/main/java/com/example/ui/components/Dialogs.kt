package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AttachmentEntity
import com.example.data.model.ExtraAssessmentEntity
import com.example.data.model.ExtraCategory
import com.example.data.model.ExtraUrgency
import com.example.data.model.LedgerCategory
import com.example.data.model.LedgerEntryEntity
import com.example.data.model.LedgerType
import com.example.data.model.PaymentMethod
import com.example.data.model.ResidentColorPalette
import com.example.data.model.ResidentEntity
import com.example.data.model.ResidentType
import com.example.util.AttachmentStorage
import com.example.util.Formatters
import com.example.util.MonthUtils

@Composable
fun AddEditResidentDialog(
    existing: ResidentEntity? = null,
    existingResidents: List<ResidentEntity> = emptyList(),
    existingAttachments: List<AttachmentEntity> = emptyList(),
    defaultMonthlyFee: Double,
    currency: String,
    onDeleteExistingAttachment: (AttachmentEntity) -> Unit = {},
    onPreviewAttachment: (AttachmentEntity) -> Unit = {},
    onDismiss: () -> Unit,
    onSave: (
        apartmentNumber: String,
        building: String,
        floor: Int,
        fullName: String,
        tenantName: String,
        phone: String,
        email: String,
        residentType: ResidentType,
        monthlyFee: Double,
        moveInDate: String,
        notes: String,
        colorTagHex: String,
        newAttachmentUris: List<Uri>
    ) -> Unit
) {
    var building by remember { mutableStateOf(existing?.building ?: "Bloc A") }
    var floorText by remember { mutableStateOf(existing?.floor?.toString() ?: "1") }
    val suggestedApt = remember(existingResidents, building, floorText) {
        AttachmentStorage.suggestNextApartmentNumber(
            residents = existingResidents,
            building = building,
            floor = floorText.toIntOrNull() ?: 1
        )
    }
    var aptManuallyEdited by remember { mutableStateOf(existing != null) }
    var apt by remember { mutableStateOf(existing?.apartmentNumber ?: suggestedApt) }
    LaunchedEffect(suggestedApt, existing, aptManuallyEdited) {
        if (existing == null && !aptManuallyEdited) {
            apt = suggestedApt
        }
    }

    var fullName by remember { mutableStateOf(existing?.fullName ?: "") }
    var tenantName by remember { mutableStateOf(existing?.tenantName ?: "") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var email by remember { mutableStateOf(existing?.email ?: "") }
    var residentType by remember {
        mutableStateOf(existing?.let { ResidentType.fromName(it.residentType) } ?: ResidentType.PROPRIETAIRE)
    }
    var feeText by remember { mutableStateOf((existing?.monthlyFee ?: defaultMonthlyFee).toString().removeSuffix(".0")) }
    var moveInDate by remember { mutableStateOf(existing?.moveInDate ?: "2026-01-01") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var colorTagHex by remember { mutableStateOf(existing?.colorTagHex ?: ResidentColorPalette.options.first().hex) }
    var showError by remember { mutableStateOf(false) }

    val pendingUris = remember { mutableStateListOf<Uri>() }
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris ->
        uris.forEach { uri -> if (uri !in pendingUris) pendingUris.add(uri) }
    }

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
                    label = { Text("Nom du propriétaire / voisin *") },
                    singleLine = true,
                    isError = showError && fullName.isBlank(),
                    modifier = Modifier.fillMaxWidth().testTag("resident_name_input")
                )
                OutlinedTextField(
                    value = tenantName,
                    onValueChange = { tenantName = it },
                    label = { Text("Nom du locataire (optionnel)") },
                    placeholder = { Text("Ex : M. Karim Benali") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("resident_tenant_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = apt,
                        onValueChange = {
                            apt = it
                            aptManuallyEdited = true
                            showError = false
                        },
                        label = { Text("N° Appt *") },
                        placeholder = { Text(suggestedApt) },
                        singleLine = true,
                        isError = showError && apt.isBlank(),
                        modifier = Modifier.weight(1f).testTag("resident_apt_input")
                    )
                    OutlinedTextField(
                        value = building,
                        onValueChange = { building = it },
                        label = { Text("Bloc") },
                        placeholder = { Text("Bloc A") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("resident_block_input")
                    )
                }
                if (existing == null) {
                    AssistChip(
                        onClick = {
                            apt = suggestedApt
                            aptManuallyEdited = false
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = "Suggestion automatique",
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Suggestion auto : $suggestedApt") },
                        modifier = Modifier.testTag("apt_auto_suggestion_chip")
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
                Text(
                    text = "Code couleur : ${ResidentColorPalette.labelFor(colorTagHex)}",
                    style = MaterialTheme.typography.labelLarge
                )
                ColorTagPicker(
                    selectedHex = colorTagHex,
                    onSelect = { colorTagHex = it },
                    modifier = Modifier.testTag("resident_color_picker")
                )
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

                Text(
                    text = "Pièces jointes & photos (CNI, bail…)",
                    style = MaterialTheme.typography.labelLarge
                )
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.fillMaxWidth().testTag("resident_add_photos_button")
                ) {
                    Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Ajouter des photos")
                }
                AttachmentThumbnailStrip(
                    existingAttachments = existingAttachments,
                    pendingUris = pendingUris,
                    onPreviewExisting = onPreviewAttachment,
                    onRemoveExisting = onDeleteExistingAttachment,
                    onRemovePendingUri = { pendingUris.remove(it) }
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
                            apt, building, floorText.toIntOrNull() ?: 0, fullName, tenantName.trim(),
                            phone, email, residentType, fee, moveInDate, notes, colorTagHex,
                            pendingUris.toList()
                        )
                    }
                },
                modifier = Modifier.testTag("save_resident_button")
            ) {
                Text("Enregistrer")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@Composable
fun AddExtraAssessmentDialog(
    residents: List<ResidentEntity>,
    availableBuildings: List<String>,
    currency: String,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        category: ExtraCategory,
        urgency: ExtraUrgency,
        description: String,
        totalTargetAmount: Double,
        perResidentAmount: Double,
        targetScope: String,
        participantIdsCsv: String
    ) -> Unit
) {
    var category by remember { mutableStateOf(ExtraCategory.CITERNE_EAU) }
    var urgency by remember { mutableStateOf(ExtraUrgency.URGENT) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var splitModeTotal by remember { mutableStateOf(true) } // true = diviser total, false = montant fixe / voisin
    var amountText by remember { mutableStateOf("") }
    var targetScope by remember { mutableStateOf("TOUS") } // "TOUS", bloc name, or "SELECTION"
    val selectedIds = remember { mutableStateListOf<String>().apply { addAll(residents.map { it.syncId }) } }
    var showError by remember { mutableStateOf(false) }

    val activeParticipants = remember(targetScope, selectedIds.size, residents) {
        when (targetScope) {
            "TOUS" -> residents
            "SELECTION" -> residents.filter { it.syncId in selectedIds }
            else -> residents.filter { it.building == targetScope }
        }
    }
    val enteredAmount = amountText.toDoubleOrNull() ?: 0.0
    val computedTotal = if (splitModeTotal) enteredAmount else enteredAmount * activeParticipants.size
    val computedPerRes = if (splitModeTotal) {
        if (activeParticipants.isNotEmpty()) enteredAmount / activeParticipants.size else 0.0
    } else enteredAmount

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Nouvelle dépense hors mensualité", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Urgence, citerne d'eau, réparation…",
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
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Type d'intervention", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExtraCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = {
                                category = cat
                                if (title.isBlank()) title = cat.labelFr
                            },
                            label = { Text("${cat.emoji} ${cat.labelFr}") }
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; showError = false },
                    label = { Text("Intitulé *") },
                    placeholder = { Text("Ex : Citerne d'eau 10 000L") },
                    singleLine = true,
                    isError = showError && title.isBlank(),
                    modifier = Modifier.fillMaxWidth().testTag("extra_title_input")
                )
                Text("Priorité", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(ExtraUrgency.URGENT, ExtraUrgency.PLANIFIE).forEach { u ->
                        FilterChip(
                            selected = urgency == u,
                            onClick = { urgency = u },
                            label = { Text(u.labelFr) }
                        )
                    }
                }
                Text("Mode de calcul des cotisations", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = splitModeTotal,
                        onClick = { splitModeTotal = true },
                        label = { Text("Partager un total") }
                    )
                    FilterChip(
                        selected = !splitModeTotal,
                        onClick = { splitModeTotal = false },
                        label = { Text("Fixe / voisin") }
                    )
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.replace(',', '.'); showError = false },
                    label = {
                        Text(if (splitModeTotal) "Budget total à réunir ($currency) *" else "Quote-part par voisin ($currency) *")
                    },
                    supportingText = {
                        if (enteredAmount > 0 && activeParticipants.isNotEmpty()) {
                            Text(
                                "${activeParticipants.size} voisin(s) · ${Formatters.money(computedPerRes, currency)} / voisin · Total ${Formatters.money(computedTotal, currency)}"
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    isError = showError && enteredAmount <= 0,
                    modifier = Modifier.fillMaxWidth().testTag("extra_amount_input")
                )
                Text("Voisins concernés", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = targetScope == "TOUS",
                        onClick = { targetScope = "TOUS" },
                        label = { Text("Tous (${residents.size})") }
                    )
                    availableBuildings.forEach { bloc ->
                        val count = residents.count { it.building == bloc }
                        FilterChip(
                            selected = targetScope == bloc,
                            onClick = { targetScope = bloc },
                            label = { Text("$bloc ($count)") }
                        )
                    }
                    FilterChip(
                        selected = targetScope == "SELECTION",
                        onClick = { targetScope = "SELECTION" },
                        label = { Text("Choix manuel") }
                    )
                }
                if (targetScope == "SELECTION") {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        residents.forEach { r ->
                            val checked = r.syncId in selectedIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (checked) selectedIds.remove(r.syncId) else selectedIds.add(r.syncId)
                                    }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = {
                                        if (it) {
                                            if (r.syncId !in selectedIds) selectedIds.add(r.syncId)
                                        } else {
                                            selectedIds.remove(r.syncId)
                                        }
                                    }
                                )
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(parseNeighborColor(r.colorTagHex))
                                )
                                Text(
                                    text = "  ${r.apartmentNumber} · ${r.fullName}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Détails (fournisseur, motif…)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isBlank() || enteredAmount <= 0.0 || activeParticipants.isEmpty()) {
                        showError = true
                    } else {
                        val csv = if (targetScope == "TOUS") "" else activeParticipants.joinToString(",") { it.syncId }
                        onSave(title, category, urgency, description, computedTotal, computedPerRes, targetScope, csv)
                    }
                },
                modifier = Modifier.testTag("save_extra_button")
            ) {
                Text("Créer la collecte")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@Composable
fun RecordExtraContributionDialog(
    assessmentTitle: String,
    resident: ResidentEntity,
    expectedShare: Double,
    remainingAmount: Double,
    currency: String,
    onDismiss: () -> Unit,
    onConfirm: (amount: Double, method: PaymentMethod, notes: String) -> Unit
) {
    var amountText by remember {
        mutableStateOf(
            (if (remainingAmount > 0.01) remainingAmount else expectedShare)
                .toString().removeSuffix(".0")
        )
    }
    var method by remember { mutableStateOf(PaymentMethod.ESPECES) }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Encaisser · Hors mensualité", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    "$assessmentTitle — ${resident.apartmentNumber} · ${resident.fullName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.replace(',', '.') },
                    label = { Text("Montant versé ($currency)") },
                    supportingText = { Text("Quote-part : ${Formatters.money(expectedShare, currency)}") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("extra_pay_amount_input")
                )
                Text("Mode de paiement", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PaymentMethod.entries.forEach { m ->
                        FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m.labelFr) })
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Note (optionnel)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    if (amt > 0.0) onConfirm(amt, method, notes)
                },
                modifier = Modifier.testTag("confirm_extra_pay_button")
            ) { Text("Valider") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@Composable
fun RecordExtraInvoiceDialog(
    assessment: ExtraAssessmentEntity,
    existingLedgerEntry: LedgerEntryEntity? = null,
    existingAttachments: List<AttachmentEntity> = emptyList(),
    currency: String,
    onDeleteExistingAttachment: (AttachmentEntity) -> Unit = {},
    onPreviewAttachment: (AttachmentEntity) -> Unit = {},
    onDismiss: () -> Unit,
    onConfirm: (actualCost: Double, method: PaymentMethod, supplierRef: String, newAttachmentUris: List<Uri>) -> Unit
) {
    var costText by remember {
        mutableStateOf(
            (existingLedgerEntry?.amount ?: assessment.totalTargetAmount)
                .toString().removeSuffix(".0")
        )
    }
    var method by remember {
        mutableStateOf(existingLedgerEntry?.let { PaymentMethod.fromName(it.method) } ?: PaymentMethod.ESPECES)
    }
    var supplierRef by remember { mutableStateOf(existingLedgerEntry?.receiptRef ?: "") }
    val pendingUris = remember { mutableStateListOf<Uri>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (existingLedgerEntry == null) "Enregistrer la facture réelle" else "Facture fournisseur",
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
                Text(
                    "Ajoute la dépense payée au fournisseur pour « ${assessment.title} » dans la comptabilité et synchronise les justificatifs.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = costText,
                    onValueChange = { costText = it.replace(',', '.') },
                    label = { Text("Coût réel payé ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("extra_invoice_cost_input")
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PaymentMethod.entries.forEach { m ->
                        FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m.labelFr) })
                    }
                }
                OutlinedTextField(
                    value = supplierRef,
                    onValueChange = { supplierRef = it },
                    label = { Text("N° Facture / Nom fournisseur") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("extra_invoice_ref_input")
                )
                DocumentAttachmentPickerSection(
                    title = "Photo de facture / Bon de livraison",
                    tagPrefix = "extra_invoice",
                    existingAttachments = existingAttachments,
                    pendingUris = pendingUris,
                    onAddUris = { uris ->
                        uris.forEach { uri -> if (uri !in pendingUris) pendingUris.add(uri) }
                    },
                    onPreviewExisting = onPreviewAttachment,
                    onRemoveExisting = onDeleteExistingAttachment,
                    onRemovePendingUri = { pendingUris.remove(it) }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cost = costText.toDoubleOrNull() ?: 0.0
                    if (cost > 0.0) onConfirm(cost, method, supplierRef, pendingUris.toList())
                },
                modifier = Modifier.testTag("confirm_extra_invoice_button")
            ) {
                Text(if (existingLedgerEntry == null) "Comptabiliser" else "Mettre à jour")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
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
    val currentYear = MonthUtils.parseMonthKey(currentMonth).first
    val monthOptions = remember(currentYear) {
        (1..12).map { m -> String.format(java.util.Locale.US, "%04d-%02d", currentYear, m) }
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
                Text("Mois concerné ($currentYear)", style = MaterialTheme.typography.labelLarge)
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
                        FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m.labelFr) })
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
                    if (amount > 0.0) onConfirm(selectedMonth, amount, method, notes)
                },
                modifier = Modifier.testTag("confirm_payment_button")
            ) { Text("Valider le reçu") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@Composable
fun AddEditLedgerDialog(
    initialType: LedgerType = LedgerType.DEPENSE,
    existing: LedgerEntryEntity? = null,
    existingAttachments: List<AttachmentEntity> = emptyList(),
    currency: String,
    onDeleteExistingAttachment: (AttachmentEntity) -> Unit = {},
    onPreviewAttachment: (AttachmentEntity) -> Unit = {},
    onDismiss: () -> Unit,
    onSave: (
        type: LedgerType,
        category: LedgerCategory,
        title: String,
        description: String,
        amount: Double,
        method: PaymentMethod,
        receiptRef: String,
        newAttachmentUris: List<Uri>
    ) -> Unit
) {
    var type by remember { mutableStateOf(existing?.let { LedgerType.fromName(it.type) } ?: initialType) }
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
    var method by remember { mutableStateOf(existing?.let { PaymentMethod.fromName(it.method) } ?: PaymentMethod.VIREMENT) }
    var receiptRef by remember { mutableStateOf(existing?.receiptRef ?: "") }
    var showError by remember { mutableStateOf(false) }

    val pendingUris = remember { mutableStateListOf<Uri>() }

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
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LedgerType.entries.forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = { type = t },
                            label = { Text(t.labelFr, fontWeight = FontWeight.SemiBold) },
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
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat.labelFr) })
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; showError = false },
                    label = { Text("Intitulé *") },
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
                        FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m.labelFr) })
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

                DocumentAttachmentPickerSection(
                    title = "Justificatifs (facture, bon d'achat…)",
                    tagPrefix = "ledger",
                    existingAttachments = existingAttachments,
                    pendingUris = pendingUris,
                    onAddUris = { uris ->
                        uris.forEach { uri -> if (uri !in pendingUris) pendingUris.add(uri) }
                    },
                    onPreviewExisting = onPreviewAttachment,
                    onRemoveExisting = onDeleteExistingAttachment,
                    onRemovePendingUri = { pendingUris.remove(it) }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    if (title.isBlank() || amt <= 0.0) showError = true
                    else onSave(type, category, title, description, amt, method, receiptRef, pendingUris.toList())
                },
                modifier = Modifier.testTag("save_ledger_button")
            ) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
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
            ) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@Composable
private fun DocumentAttachmentPickerSection(
    title: String,
    tagPrefix: String,
    existingAttachments: List<AttachmentEntity>,
    pendingUris: List<Uri>,
    onAddUris: (List<Uri>) -> Unit,
    onPreviewExisting: (AttachmentEntity) -> Unit,
    onRemoveExisting: (AttachmentEntity) -> Unit,
    onRemovePendingUri: (Uri) -> Unit
) {
    val context = LocalContext.current
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            onAddUris(listOf(uri))
        }
        pendingCameraUri = null
    }
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris ->
        if (uris.isNotEmpty()) onAddUris(uris)
    }
    val docPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onAddUris(listOf(uri))
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(
                onClick = {
                    val uri = AttachmentStorage.createTempCameraUri(context)
                    if (uri != null) {
                        pendingCameraUri = uri
                        runCatching { cameraLauncher.launch(uri) }
                            .onFailure { pendingCameraUri = null }
                    }
                },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f).testTag("${tagPrefix}_add_camera_button")
            ) {
                Icon(Icons.Rounded.PhotoCamera, contentDescription = "Prendre une photo", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Caméra", style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
            OutlinedButton(
                onClick = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f).testTag("${tagPrefix}_add_photo_button")
            ) {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = "Choisir une image", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Galerie", style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
            OutlinedButton(
                onClick = {
                    docPickerLauncher.launch(arrayOf("image/*", "application/pdf"))
                },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f).testTag("${tagPrefix}_add_doc_button")
            ) {
                Icon(Icons.Rounded.AttachFile, contentDescription = "Joindre un document PDF", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("PDF", style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
        }
        AttachmentThumbnailStrip(
            existingAttachments = existingAttachments,
            pendingUris = pendingUris,
            onPreviewExisting = onPreviewExisting,
            onRemoveExisting = onRemoveExisting,
            onRemovePendingUri = onRemovePendingUri
        )
    }
}

