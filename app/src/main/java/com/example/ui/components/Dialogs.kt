package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AttachmentEntity
import com.example.data.model.CustomLedgerCategory
import com.example.data.model.ExtraAssessmentEntity
import com.example.data.model.ExtraCategory
import com.example.data.model.ExtraContributionEntity
import com.example.data.model.ExtraUrgency
import com.example.data.model.LedgerCategory
import com.example.data.model.LedgerCategoryResolver
import com.example.data.model.LedgerEntryEntity
import com.example.data.model.LedgerType
import com.example.data.model.PaymentEntity
import com.example.data.model.PaymentMethod
import com.example.data.model.ResidentColorPalette
import com.example.data.model.ResidentEntity
import com.example.data.model.ResidentType
import com.example.data.model.hasTenant
import com.example.data.model.occupantName
import com.example.util.AttachmentStorage
import com.example.util.DateHelper
import com.example.util.Formatters
import com.example.util.MonthUtils
import com.example.util.TenantHistoryHelper
import java.util.Locale
import kotlin.math.roundToLong

@Composable
fun AddEditResidentDialog(
    existing: ResidentEntity? = null,
    existingResidents: List<ResidentEntity> = emptyList(),
    lastResident: ResidentEntity? = existingResidents.lastOrNull(),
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
    val anchorResident = remember(existingResidents, lastResident) {
        lastResident ?: existingResidents.lastOrNull()
    }
    var building by remember {
        mutableStateOf(
            existing?.building
                ?: anchorResident?.building?.takeIf { it.isNotBlank() }
                ?: "Bloc A"
        )
    }
    var floorText by remember {
        mutableStateOf(
            existing?.floor?.toString()
                ?: anchorResident?.floor?.toString()
                ?: "1"
        )
    }
    val suggestedApt = remember(existingResidents, anchorResident, building, floorText) {
        AttachmentStorage.suggestNextApartmentNumber(
            residents = existingResidents,
            building = building,
            floor = floorText.toIntOrNull() ?: (anchorResident?.floor ?: 1),
            anchorResident = anchorResident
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
                        label = {
                            Text(
                                if (anchorResident != null && anchorResident.apartmentNumber.isNotBlank()) {
                                    "Suite de ${anchorResident.apartmentNumber} → $suggestedApt"
                                } else {
                                    "Suggestion auto : $suggestedApt"
                                }
                            )
                        },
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
                DateFieldRow(
                    label = "Date d'entrée",
                    dateMillis = DateHelper.parseIsoDateToMillis(moveInDate) ?: System.currentTimeMillis(),
                    onDateSelected = { picked -> moveInDate = DateHelper.millisToIsoDate(picked) },
                    pickerTitle = "Choisir la date d'entrée",
                    testTag = "resident_move_in_date_picker"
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

private fun formatEditableAmount(value: Double): String {
    if (value <= 0.0) return ""
    val rounded = kotlin.math.round(value * 100.0) / 100.0
    return if (rounded % 1.0 == 0.0) {
        rounded.toLong().toString()
    } else {
        String.format(java.util.Locale.US, "%.2f", rounded).trimEnd('0').trimEnd('.')
    }
}

private enum class ExtraBudgetAnchor {
    TOTAL,
    PER_RESIDENT
}

@Composable
fun AddExtraAssessmentDialog(
    existing: ExtraAssessmentEntity? = null,
    residents: List<ResidentEntity>,
    availableBuildings: List<String>,
    currency: String,
    savedTitles: List<String> = emptyList(),
    removableTitles: Set<String> = emptySet(),
    onRemoveSavedTitle: ((String) -> Unit)? = null,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        category: ExtraCategory,
        urgency: ExtraUrgency,
        description: String,
        totalTargetAmount: Double,
        perResidentAmount: Double,
        targetScope: String,
        participantIdsCsv: String,
        createdAtMillis: Long
    ) -> Unit
) {
    var category by remember(existing) {
        mutableStateOf(existing?.let { ExtraCategory.fromName(it.category) } ?: ExtraCategory.CITERNE_EAU)
    }
    var urgency by remember(existing) {
        mutableStateOf(existing?.let { ExtraUrgency.fromName(it.urgency) } ?: ExtraUrgency.URGENT)
    }
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var description by remember(existing) { mutableStateOf(existing?.description ?: "") }
    var targetScope by remember(existing) { mutableStateOf(existing?.targetScope?.ifBlank { "TOUS" } ?: "TOUS") }
    val selectedIds = remember(existing, residents) {
        mutableStateListOf<String>().apply {
            val savedIds = existing?.participantIdsCsv
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                .orEmpty()
            if (savedIds.isNotEmpty()) {
                addAll(savedIds)
            } else {
                addAll(residents.map { it.syncId })
            }
        }
    }
    var totalText by remember(existing) {
        mutableStateOf(existing?.totalTargetAmount?.let(::formatEditableAmount) ?: "")
    }
    var perResText by remember(existing) {
        mutableStateOf(existing?.perResidentAmount?.let(::formatEditableAmount) ?: "")
    }
    var budgetAnchor by remember(existing) { mutableStateOf(ExtraBudgetAnchor.TOTAL) }
    var extraDateMillis by remember(existing) {
        mutableStateOf(existing?.createdAt ?: System.currentTimeMillis())
    }
    var showError by remember { mutableStateOf(false) }

    val activeParticipants = remember(targetScope, selectedIds.size, residents) {
        when (targetScope) {
            "TOUS" -> residents
            "SELECTION" -> residents.filter { it.syncId in selectedIds }
            else -> residents.filter { it.building == targetScope }
        }
    }

    LaunchedEffect(activeParticipants.size, budgetAnchor) {
        val count = activeParticipants.size
        if (count <= 0) return@LaunchedEffect
        when (budgetAnchor) {
            ExtraBudgetAnchor.TOTAL -> {
                val tot = totalText.toDoubleOrNull() ?: 0.0
                if (tot > 0.0) perResText = formatEditableAmount(tot / count)
            }
            ExtraBudgetAnchor.PER_RESIDENT -> {
                val per = perResText.toDoubleOrNull() ?: 0.0
                if (per > 0.0) totalText = formatEditableAmount(per * count)
            }
        }
    }

    val totalValue = totalText.toDoubleOrNull() ?: 0.0
    val perResValue = perResText.toDoubleOrNull() ?: 0.0
    val resolvedTotal = if (totalValue > 0.0) totalValue else perResValue * activeParticipants.size
    val resolvedPerRes = if (perResValue > 0.0) {
        perResValue
    } else if (activeParticipants.isNotEmpty()) {
        resolvedTotal / activeParticipants.size
    } else 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = if (existing == null) "Nouvelle dépense hors mensualité" else "Modifier la collecte",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "Urgence, citerne d'eau, réparation…",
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
                SavedTitleDropdownField(
                    value = title,
                    onValueChange = { title = it; showError = false },
                    suggestions = savedTitles,
                    label = "Intitulé *",
                    placeholder = "Ex : Citerne d'eau 10 000L",
                    isError = showError && title.isBlank(),
                    removableSuggestions = removableTitles,
                    onRemoveSuggestion = onRemoveSavedTitle,
                    testTag = "extra_title_input"
                )
                Text("Priorité / Statut", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val statuses = if (existing != null) {
                        ExtraUrgency.entries
                    } else {
                        listOf(ExtraUrgency.URGENT, ExtraUrgency.PLANIFIE)
                    }
                    statuses.forEach { u ->
                        FilterChip(
                            selected = urgency == u,
                            onClick = { urgency = u },
                            label = { Text(u.labelFr) },
                            modifier = Modifier.testTag("extra_urgency_${u.name.lowercase()}")
                        )
                    }
                }
                Text("Budget total & somme par voisin", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = totalText,
                        onValueChange = { input ->
                            val clean = input.replace(',', '.')
                            totalText = clean
                            budgetAnchor = ExtraBudgetAnchor.TOTAL
                            showError = false
                            val tot = clean.toDoubleOrNull()
                            if (tot != null && tot > 0.0 && activeParticipants.isNotEmpty()) {
                                perResText = formatEditableAmount(tot / activeParticipants.size)
                            } else if (clean.isBlank()) {
                                perResText = ""
                            }
                        },
                        label = { Text("Budget total ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        isError = showError && resolvedTotal <= 0.0,
                        modifier = Modifier.weight(1f).testTag("extra_total_input")
                    )
                    OutlinedTextField(
                        value = perResText,
                        onValueChange = { input ->
                            val clean = input.replace(',', '.')
                            perResText = clean
                            budgetAnchor = ExtraBudgetAnchor.PER_RESIDENT
                            showError = false
                            val per = clean.toDoubleOrNull()
                            if (per != null && per > 0.0 && activeParticipants.isNotEmpty()) {
                                totalText = formatEditableAmount(per * activeParticipants.size)
                            } else if (clean.isBlank()) {
                                totalText = ""
                            }
                        },
                        label = { Text("Par voisin ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        isError = showError && resolvedPerRes <= 0.0,
                        modifier = Modifier.weight(1f).testTag("extra_per_resident_input")
                    )
                }
                if (activeParticipants.isNotEmpty() && resolvedTotal > 0.0) {
                    Text(
                        text = "${activeParticipants.size} voisin(s) · Part ${Formatters.money(resolvedPerRes, currency)} / voisin · Total ${Formatters.money(resolvedTotal, currency)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Text(
                        text = "Modifiez l'un des deux montants : l'autre se calcule automatiquement selon le nombre de voisins.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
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
                DateFieldRow(
                    label = "Date de la collecte",
                    dateMillis = extraDateMillis,
                    onDateSelected = { extraDateMillis = it },
                    pickerTitle = "Date de la collecte",
                    testTag = "extra_date_picker"
                )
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
                    if (title.isBlank() || resolvedTotal <= 0.0 || resolvedPerRes <= 0.0 || activeParticipants.isEmpty()) {
                        showError = true
                    } else {
                        val csv = if (targetScope == "TOUS") "" else activeParticipants.joinToString(",") { it.syncId }
                        onSave(title, category, urgency, description, resolvedTotal, resolvedPerRes, targetScope, csv, extraDateMillis)
                    }
                },
                modifier = Modifier.testTag("save_extra_button")
            ) {
                Text(if (existing == null) "Créer la collecte" else "Enregistrer")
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
    existing: ExtraContributionEntity? = null,
    onDismiss: () -> Unit,
    onConfirm: (amount: Double, method: PaymentMethod, notes: String, paymentDateMillis: Long) -> Unit
) {
    var amountText by remember(existing) {
        mutableStateOf(
            (existing?.amountPaid ?: if (remainingAmount > 0.01) remainingAmount else expectedShare)
                .toString().removeSuffix(".0")
        )
    }
    var method by remember(existing) {
        mutableStateOf(existing?.let { PaymentMethod.fromName(it.method) } ?: PaymentMethod.ESPECES)
    }
    var notes by remember(existing) { mutableStateOf(existing?.notes ?: "") }
    var paymentDateMillis by remember(existing) {
        mutableStateOf(existing?.paymentDate ?: System.currentTimeMillis())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = if (existing == null) "Encaisser · Hors mensualité" else "Modifier la participation",
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    "$assessmentTitle — ${resident.apartmentNumber} · ${resident.fullName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.replace(',', '.') },
                    label = { Text("Montant versé ($currency)") },
                    supportingText = { Text("Quote-part : ${Formatters.money(expectedShare, currency)}") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("extra_pay_amount_input")
                )
                DateFieldRow(
                    label = "Date du versement",
                    dateMillis = paymentDateMillis,
                    onDateSelected = { paymentDateMillis = it },
                    pickerTitle = "Date du versement",
                    testTag = "extra_pay_date_picker"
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
                    if (amt > 0.0) onConfirm(amt, method, notes, paymentDateMillis)
                },
                modifier = Modifier.testTag("confirm_extra_pay_button")
            ) { Text(if (existing == null) "Valider" else "Enregistrer") }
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
    onConfirm: (actualCost: Double, method: PaymentMethod, supplierRef: String, newAttachmentUris: List<Uri>, invoiceDateMillis: Long) -> Unit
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
    var invoiceDateMillis by remember(existingLedgerEntry) {
        mutableStateOf(existingLedgerEntry?.entryDate ?: System.currentTimeMillis())
    }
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
                DateFieldRow(
                    label = "Date de la facture",
                    dateMillis = invoiceDateMillis,
                    onDateSelected = { invoiceDateMillis = it },
                    pickerTitle = "Date de la facture",
                    testTag = "extra_invoice_date_picker"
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
                    if (cost > 0.0) onConfirm(cost, method, supplierRef, pendingUris.toList(), invoiceDateMillis)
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
    existingPayments: List<PaymentEntity> = emptyList(),
    onDismiss: () -> Unit,
    onConfirm: (allocations: List<Pair<String, Double>>, method: PaymentMethod, notes: String, payerName: String, paymentDateMillis: Long) -> Unit
) {
    val currentMonth = MonthUtils.currentMonthKey()
    var displayYear by remember(initialMonthKey) {
        mutableStateOf(MonthUtils.parseMonthKey(initialMonthKey).first)
    }
    val paidByMonth = remember(existingPayments) {
        existingPayments
            .filter { !it.isDeleted }
            .groupBy { it.periodMonth }
            .mapValues { (_, list) -> list.sumOf { it.amountPaid } }
    }
    fun remainingFor(mk: String): Double {
        val alreadyPaid = paidByMonth[mk] ?: 0.0
        val rem = resident.monthlyFee - alreadyPaid
        return if (rem > 0.01) ((rem * 100.0).roundToLong() / 100.0) else 0.0
    }
    fun formatClean(value: Double): String {
        val rounded = (value * 100.0).roundToLong() / 100.0
        return if (rounded % 1.0 == 0.0) rounded.toLong().toString()
        else String.format(Locale.US, "%.2f", rounded)
    }

    val monthOptions = remember(displayYear) {
        (1..12).map { m -> String.format(Locale.US, "%04d-%02d", displayYear, m) }
    }
    val unpaidInYear = remember(monthOptions, paidByMonth, resident.monthlyFee, currentMonth) {
        monthOptions.filter { mk -> mk <= currentMonth && remainingFor(mk) > 0.01 }
    }

    var selectedMonths by remember(initialMonthKey) {
        mutableStateOf(setOf(initialMonthKey))
    }
    val sortedSelected = remember(selectedMonths) { selectedMonths.sorted() }

    fun recomputeSuggestedTotal(months: Set<String>): Double {
        if (months.isEmpty()) return 0.0
        return months.sumOf { mk ->
            val rem = remainingFor(mk)
            if (rem > 0.01) rem else resident.monthlyFee
        }
    }

    var amountText by remember(initialMonthKey) {
        val initialAmt = if (suggestedAmount > 0.0) suggestedAmount else {
            val rem = remainingFor(initialMonthKey)
            if (rem > 0.01) rem else resident.monthlyFee
        }
        mutableStateOf(formatClean(initialAmt))
    }

    fun applySelection(newSet: Set<String>) {
        val sanitized = newSet.ifEmpty { setOf(initialMonthKey) }
        selectedMonths = sanitized
        amountText = formatClean(recomputeSuggestedTotal(sanitized))
    }

    var method by remember { mutableStateOf(PaymentMethod.ESPECES) }
    var payerName by remember(resident.syncId) { mutableStateOf(resident.occupantName()) }
    var notes by remember { mutableStateOf("") }
    var paymentDateMillis by remember { mutableStateOf(System.currentTimeMillis()) }

    val totalAmount = amountText.toDoubleOrNull() ?: 0.0
    val remainingMap = remember(sortedSelected, paidByMonth, resident.monthlyFee) {
        sortedSelected.associateWith { mk ->
            val rem = remainingFor(mk)
            if (rem > 0.01) rem else resident.monthlyFee
        }
    }
    val previewAllocations = remember(sortedSelected, totalAmount, remainingMap, resident.monthlyFee) {
        TenantHistoryHelper.allocatePaymentAcrossMonths(
            selectedMonths = sortedSelected,
            totalAmount = totalAmount,
            remainingByMonth = remainingMap,
            defaultMonthlyFee = resident.monthlyFee
        )
    }
    val otherYearSelected = remember(selectedMonths, displayYear) {
        selectedMonths.filter { MonthUtils.parseMonthKey(it).first != displayYear }.sorted()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = if (sortedSelected.size > 1) "Encaisser ${sortedSelected.size} mensualités" else "Encaisser une mensualité",
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = buildString {
                        append("${resident.apartmentNumber} · ${resident.occupantName()}")
                        if (resident.hasTenant()) append(" (Prop. : ${resident.fullName})")
                    },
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Mois sélectionnés (${sortedSelected.size})",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.weight(1f)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { displayYear -= 1 },
                            modifier = Modifier.testTag("payment_prev_year")
                        ) {
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Année précédente")
                        }
                        Text(
                            text = displayYear.toString(),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        IconButton(
                            onClick = { displayYear += 1 },
                            modifier = Modifier.testTag("payment_next_year")
                        ) {
                            Icon(Icons.Rounded.ChevronRight, contentDescription = "Année suivante")
                        }
                    }
                }

                // Raccourcis de sélection multiple
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (unpaidInYear.isNotEmpty()) {
                        FilterChip(
                            selected = unpaidInYear.all { it in selectedMonths } && selectedMonths.size == unpaidInYear.size,
                            onClick = { applySelection(unpaidInYear.toSet()) },
                            label = { Text("Impayés (${unpaidInYear.size})") },
                            modifier = Modifier.testTag("select_unpaid_months_chip")
                        )
                    }
                    FilterChip(
                        selected = false,
                        onClick = {
                            val anchor = sortedSelected.lastOrNull() ?: initialMonthKey
                            val nextThree = (0..2).map { offset -> MonthUtils.offsetMonth(anchor, offset) }
                            applySelection(selectedMonths + nextThree)
                        },
                        label = { Text("+3 mois") },
                        modifier = Modifier.testTag("select_next_3_months_chip")
                    )
                    FilterChip(
                        selected = monthOptions.all { it in selectedMonths },
                        onClick = { applySelection(monthOptions.toSet()) },
                        label = { Text("Année $displayYear") },
                        modifier = Modifier.testTag("select_full_year_chip")
                    )
                    if (selectedMonths.size > 1) {
                        FilterChip(
                            selected = false,
                            onClick = { applySelection(setOf(initialMonthKey)) },
                            label = { Text("1 seul") },
                            modifier = Modifier.testTag("reset_single_month_chip")
                        )
                    }
                }

                // Grille 3x4 interactive pour sélection multiple rapide
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    monthOptions.chunked(3).forEach { rowMonths ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowMonths.forEach { mk ->
                                val isSelected = mk in selectedMonths
                                val alreadyPaid = paidByMonth[mk] ?: 0.0
                                val rem = remainingFor(mk)
                                val isPaidFull = alreadyPaid >= resident.monthlyFee - 0.01 && resident.monthlyFee > 0
                                val isPartial = alreadyPaid > 0.01 && !isPaidFull
                                val bg = when {
                                    isSelected -> MaterialTheme.colorScheme.primaryContainer
                                    isPaidFull -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                                    isPartial -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                }
                                val fg = when {
                                    isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                                    isPaidFull -> MaterialTheme.colorScheme.onSecondaryContainer
                                    isPartial -> MaterialTheme.colorScheme.onTertiaryContainer
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                                Surface(
                                    onClick = {
                                        val next = if (isSelected && selectedMonths.size > 1) {
                                            selectedMonths - mk
                                        } else {
                                            selectedMonths + mk
                                        }
                                        applySelection(next)
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = bg,
                                    border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("payment_month_cell_$mk")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            if (isSelected) {
                                                Icon(
                                                    Icons.Rounded.CheckCircle,
                                                    contentDescription = "Sélectionné",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                            Text(
                                                text = MonthUtils.formatMonthShort(mk),
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                                                ),
                                                color = fg,
                                                maxLines = 1
                                            )
                                        }
                                        Text(
                                            text = when {
                                                isPaidFull -> "Payé"
                                                isPartial -> "Reste ${formatClean(rem)}"
                                                else -> formatClean(resident.monthlyFee)
                                            },
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                            color = fg.copy(alpha = 0.85f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (otherYearSelected.isNotEmpty()) {
                    Text(
                        text = "Autres années sélectionnées : ${otherYearSelected.joinToString(", ") { "${MonthUtils.formatMonthShort(it)} ${MonthUtils.parseMonthKey(it).first}" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                OutlinedTextField(
                    value = payerName,
                    onValueChange = { payerName = it },
                    label = { Text("Payé par (nom conservé dans l'historique)") },
                    supportingText = {
                        Text("Ce nom restera figé même si le locataire change plus tard.")
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("payment_payer_name_input")
                )
                if (resident.hasTenant()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = payerName.trim().equals(resident.tenantName.trim(), ignoreCase = true),
                            onClick = { payerName = resident.tenantName.trim() },
                            label = { Text("Locataire : ${resident.tenantName.trim()}") }
                        )
                        FilterChip(
                            selected = payerName.trim().equals(resident.fullName.trim(), ignoreCase = true),
                            onClick = { payerName = resident.fullName.trim() },
                            label = { Text("Propriétaire : ${resident.fullName.trim()}") }
                        )
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.replace(',', '.') },
                    label = {
                        Text(
                            if (sortedSelected.size > 1) "Montant total encaissé ($currency)"
                            else "Montant encaissé ($currency)"
                        )
                    },
                    supportingText = {
                        val expectedTotal = recomputeSuggestedTotal(selectedMonths)
                        Text(
                            if (sortedSelected.size > 1) {
                                "${sortedSelected.size} mois · Total dû estimé : ${Formatters.money(expectedTotal, currency)}"
                            } else {
                                "Mensualité normale : ${Formatters.money(resident.monthlyFee, currency)}"
                            }
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("payment_amount_input")
                )

                if (sortedSelected.size == 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = false,
                            onClick = { amountText = formatClean(resident.monthlyFee) },
                            label = { Text("Totalité") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = { amountText = formatClean(resident.monthlyFee / 2.0) },
                            label = { Text("Moitié (50 %)") }
                        )
                    }
                } else if (previewAllocations.isNotEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Répartition (${previewAllocations.size} reçu(s) généré(s))",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = previewAllocations.joinToString(" · ") { (mk, amt) ->
                                    "${MonthUtils.formatMonthShort(mk)} ${Formatters.money(amt, currency)}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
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
                DateFieldRow(
                    label = "Date du paiement",
                    dateMillis = paymentDateMillis,
                    onDateSelected = { paymentDateMillis = it },
                    pickerTitle = "Date du paiement",
                    supportingText = "Cette date sera enregistrée dans la Caisse, la Comptabilité et le reçu.",
                    testTag = "payment_date_picker"
                )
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
                enabled = previewAllocations.isNotEmpty(),
                onClick = {
                    if (previewAllocations.isNotEmpty()) {
                        val resolvedPayer = payerName.trim().ifBlank { resident.occupantName() }
                        onConfirm(previewAllocations, method, notes, resolvedPayer, paymentDateMillis)
                    }
                },
                modifier = Modifier.testTag("confirm_payment_button")
            ) {
                Text(
                    if (previewAllocations.size > 1) "Valider ${previewAllocations.size} reçus"
                    else "Valider le reçu"
                )
            }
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
    customCategories: List<CustomLedgerCategory> = emptyList(),
    onAddCustomCategory: ((label: String, type: LedgerType) -> String)? = null,
    savedTitles: List<String> = emptyList(),
    removableTitles: Set<String> = emptySet(),
    onRemoveSavedTitle: ((String) -> Unit)? = null,
    onDismiss: () -> Unit,
    onSave: (
        type: LedgerType,
        categoryKey: String,
        title: String,
        description: String,
        amount: Double,
        method: PaymentMethod,
        receiptRef: String,
        newAttachmentUris: List<Uri>,
        entryDateMillis: Long
    ) -> Unit
) {
    var type by remember { mutableStateOf(existing?.let { LedgerType.fromName(it.type) } ?: initialType) }
    val categoryOptions = remember(type, customCategories) {
        LedgerCategoryResolver.optionsFor(type, customCategories)
    }
    var categoryKey by remember {
        val currentKey = existing?.category
        val initialOpts = LedgerCategoryResolver.optionsFor(type, customCategories)
        val valid = currentKey != null && (initialOpts.any { it.key == currentKey } || LedgerCategoryResolver.isCustom(currentKey))
        mutableStateOf(
            if (valid) currentKey!!
            else initialOpts.firstOrNull()?.key ?: LedgerCategory.forType(type).first().name
        )
    }
    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var amountText by remember { mutableStateOf(existing?.amount?.toString()?.removeSuffix(".0") ?: "") }
    var method by remember { mutableStateOf(existing?.let { PaymentMethod.fromName(it.method) } ?: PaymentMethod.ESPECES) }
    var receiptRef by remember { mutableStateOf(existing?.receiptRef ?: "") }
    var entryDateMillis by remember(existing) { mutableStateOf(existing?.entryDate ?: System.currentTimeMillis()) }
    var showError by remember { mutableStateOf(false) }

    val pendingUris = remember { mutableStateListOf<Uri>() }

    if (showAddCategoryDialog && onAddCustomCategory != null) {
        val allExistingLabels = remember(customCategories) {
            buildSet {
                LedgerCategory.entries.forEach { add(it.labelFr) }
                customCategories.forEach { add(it.label) }
            }
        }
        AddCustomCategoryDialog(
            initialType = type,
            existingLabels = allExistingLabels,
            onDismiss = { showAddCategoryDialog = false },
            onCreate = { newLabel, newType ->
                val createdKey = onAddCustomCategory(newLabel, newType)
                type = newType
                categoryKey = createdKey
                showAddCategoryDialog = false
            }
        )
    }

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
                            onClick = {
                                if (type != t) {
                                    type = t
                                    val nextOpts = LedgerCategoryResolver.optionsFor(t, customCategories)
                                    categoryKey = nextOpts.firstOrNull()?.key ?: LedgerCategory.forType(t).first().name
                                }
                            },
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
                    categoryOptions.forEach { opt ->
                        FilterChip(
                            selected = categoryKey == opt.key,
                            onClick = { categoryKey = opt.key },
                            label = { Text(opt.label) }
                        )
                    }
                    if (onAddCustomCategory != null) {
                        AssistChip(
                            onClick = { showAddCategoryDialog = true },
                            leadingIcon = {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("Catégorie") },
                            modifier = Modifier.testTag("ledger_add_category_chip")
                        )
                    }
                }
                SavedTitleDropdownField(
                    value = title,
                    onValueChange = { title = it; showError = false },
                    suggestions = savedTitles,
                    label = "Intitulé *",
                    placeholder = "Choisir ou saisir un intitulé",
                    isError = showError && title.isBlank(),
                    removableSuggestions = removableTitles,
                    onRemoveSuggestion = onRemoveSavedTitle,
                    testTag = "ledger_title_input"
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
                DateFieldRow(
                    label = "Date de l'opération",
                    dateMillis = entryDateMillis,
                    onDateSelected = { entryDateMillis = it },
                    pickerTitle = "Date de l'opération",
                    testTag = "ledger_date_picker"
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
                    else onSave(type, categoryKey, title, description, amt, method, receiptRef, pendingUris.toList(), entryDateMillis)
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

@Composable
fun EditPaymentDialog(
    payment: PaymentEntity,
    resident: ResidentEntity,
    currency: String,
    onDismiss: () -> Unit,
    onSave: (
        periodMonth: String,
        amountPaid: Double,
        method: PaymentMethod,
        notes: String,
        payerName: String,
        paymentDateMillis: Long
    ) -> Unit
) {
    var periodMonth by remember(payment.syncId) { mutableStateOf(payment.periodMonth) }
    var amountText by remember(payment.syncId) {
        mutableStateOf(formatEditableAmount(payment.amountPaid))
    }
    var method by remember(payment.syncId) {
        mutableStateOf(PaymentMethod.fromName(payment.method))
    }
    var payerName by remember(payment.syncId) {
        mutableStateOf(payment.payerName.ifBlank { resident.occupantName() })
    }
    var notes by remember(payment.syncId) { mutableStateOf(payment.notes) }
    var paymentDateMillis by remember(payment.syncId) { mutableStateOf(payment.paymentDate) }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Modifier le paiement", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${resident.apartmentNumber} · Reçu ${payment.receiptRef}",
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
                DateFieldRow(
                    label = "Date du paiement",
                    dateMillis = paymentDateMillis,
                    onDateSelected = { paymentDateMillis = it },
                    pickerTitle = "Modifier la date du paiement",
                    supportingText = "La date sera aussi mise à jour dans la Caisse et la Comptabilité.",
                    testTag = "edit_payment_date_picker"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Mois concerné",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { periodMonth = MonthUtils.offsetMonth(periodMonth, -1) },
                            modifier = Modifier.testTag("edit_payment_prev_month")
                        ) {
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Mois précédent")
                        }
                        Text(
                            text = MonthUtils.formatMonthLabel(periodMonth),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        IconButton(
                            onClick = { periodMonth = MonthUtils.offsetMonth(periodMonth, 1) },
                            modifier = Modifier.testTag("edit_payment_next_month")
                        ) {
                            Icon(Icons.Rounded.ChevronRight, contentDescription = "Mois suivant")
                        }
                    }
                }
                OutlinedTextField(
                    value = payerName,
                    onValueChange = { payerName = it },
                    label = { Text("Payé par") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_payment_payer_input")
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.replace(',', '.'); showError = false },
                    label = { Text("Montant encaissé ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    isError = showError && (amountText.toDoubleOrNull() ?: 0.0) <= 0.0,
                    modifier = Modifier.fillMaxWidth().testTag("edit_payment_amount_input")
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
                    label = { Text("Note / Référence (optionnel)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    if (amt <= 0.0) {
                        showError = true
                    } else {
                        onSave(
                            periodMonth,
                            amt,
                            method,
                            notes,
                            payerName.trim().ifBlank { resident.occupantName() },
                            paymentDateMillis
                        )
                    }
                },
                modifier = Modifier.testTag("save_edit_payment_button")
            ) {
                Text("Enregistrer")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}


