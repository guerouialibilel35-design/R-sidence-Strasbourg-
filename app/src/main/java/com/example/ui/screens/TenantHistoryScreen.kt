package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MonthStatus
import com.example.data.model.PaymentEntity
import com.example.data.model.PaymentMethod
import com.example.data.model.ResidentEntity
import com.example.data.model.UserRole
import com.example.data.model.hasTenant
import com.example.data.model.occupantName
import com.example.ui.SyndicUiState
import com.example.ui.components.CompactTag
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SyndicCard
import com.example.ui.components.parseNeighborColor
import com.example.ui.theme.LocalSyndicColors
import com.example.ui.theme.MonoAmountStyle
import com.example.ui.theme.MonoBadgeStyle
import com.example.util.Formatters
import com.example.util.MonthUtils
import com.example.util.TenantHistoryHelper
import com.example.util.TenantMonthCell
import java.util.Locale

private val APT_COL_WIDTH = 122.dp
private val MONTH_COL_WIDTH = 92.dp
private val ROW_MIN_HEIGHT = 60.dp

private data class ApartmentCalendarRow(
    val resident: ResidentEntity,
    val cells: List<TenantMonthCell>,
    val hasChangeInYear: Boolean,
    val allPayersSearchIndex: String
)

private data class SelectedCellInfo(
    val resident: ResidentEntity,
    val cell: TenantMonthCell
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TenantHistoryScreen(
    state: SyndicUiState,
    onBack: () -> Unit,
    onOpenResidentDetail: (String) -> Unit,
    onRecordPaymentForMonth: (ResidentEntity, String, Double) -> Unit
) {
    BackHandler(onBack = onBack)

    val semantic = LocalSyndicColors.current
    val currency = state.settings.currencySymbol
    val currentMonthKey = MonthUtils.currentMonthKey()
    var selectedYear by remember(state.selectedYear) { mutableIntStateOf(state.selectedYear) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedBuilding by remember { mutableStateOf<String?>(null) }
    var onlyChanges by remember { mutableStateOf(false) }
    var selectedCellInfo by remember { mutableStateOf<SelectedCellInfo?>(null) }

    val horizontalScrollState = rememberScrollState()
    val monthKeys = remember(selectedYear) {
        (1..12).map { m -> String.format(Locale.US, "%04d-%02d", selectedYear, m) }
    }

    val allRows = remember(state.residents, state.payments, selectedYear, currentMonthKey) {
        val paymentsByResident = state.payments.filter { !it.isDeleted }.groupBy { it.residentSyncId }
        state.residents
            .filter { !it.isDeleted }
            .sortedWith(compareBy({ it.building }, { it.apartmentNumber }))
            .map { resident ->
                val resPayments = paymentsByResident[resident.syncId].orEmpty()
                val cells = TenantHistoryHelper.buildApartmentYearCells(
                    year = selectedYear,
                    resident = resident,
                    residentPayments = resPayments,
                    currentMonthKey = currentMonthKey
                )
                val historicalPayers = resPayments
                    .map { it.payerName.trim() }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString(" ")
                ApartmentCalendarRow(
                    resident = resident,
                    cells = cells,
                    hasChangeInYear = TenantHistoryHelper.hasOccupantChangeInYear(cells),
                    allPayersSearchIndex = "${resident.apartmentNumber} ${resident.building} ${resident.fullName} ${resident.tenantName} $historicalPayers".lowercase(Locale.ROOT)
                )
            }
    }

    val filteredRows = remember(allRows, searchQuery, selectedBuilding, onlyChanges) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        allRows.filter { row ->
            val matchesBuilding = selectedBuilding == null || row.resident.building == selectedBuilding
            val matchesChange = !onlyChanges || row.hasChangeInYear
            val matchesQuery = q.isEmpty() || row.allPayersSearchIndex.contains(q)
            matchesBuilding && matchesChange && matchesQuery
        }
    }

    val totalChangesCount = remember(allRows) { allRows.count { it.hasChangeInYear } }
    val paidCellsCount = remember(filteredRows) { filteredRows.sumOf { r -> r.cells.count { it.status == MonthStatus.PAYE } } }
    val dueCellsCount = remember(filteredRows) {
        filteredRows.sumOf { r -> r.cells.count { !it.isFuture || it.totalPaid > 0.01 } }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Calendrier des locataires",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${allRows.size} logements · Historique mensuel par appartement",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("tenant_history_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Retour")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Contrôles compacts en haut (année, recherche, filtres, KPI)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Sélecteur d'année + synthèse rapide
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { selectedYear -= 1 },
                                modifier = Modifier.testTag("history_prev_year")
                            ) {
                                Icon(Icons.Rounded.ChevronLeft, contentDescription = "Année précédente")
                            }
                            Text(
                                text = selectedYear.toString(),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            IconButton(
                                onClick = { selectedYear += 1 },
                                modifier = Modifier.testTag("history_next_year")
                            ) {
                                Icon(Icons.Rounded.ChevronRight, contentDescription = "Année suivante")
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        color = if (totalChangesCount > 0) semantic.partialContainer else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.SwapHoriz,
                                contentDescription = null,
                                tint = if (totalChangesCount > 0) semantic.partial else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "$totalChangesCount changement(s)",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (totalChangesCount > 0) semantic.partial else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "$paidCellsCount / $dueCellsCount mois réglés",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Barre de recherche (incluant anciens locataires)
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Chercher appt, locataire actuel ou ancien…") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Rechercher") },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Effacer")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("tenant_history_search")
                )

                // Filtres bloc + changements
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = onlyChanges,
                        onClick = { onlyChanges = !onlyChanges },
                        leadingIcon = { Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Changements ($totalChangesCount)") },
                        modifier = Modifier.testTag("filter_only_changes_chip")
                    )
                    FilterChip(
                        selected = selectedBuilding == null,
                        onClick = { selectedBuilding = null },
                        leadingIcon = { Icon(Icons.Rounded.Apartment, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Tous blocs") }
                    )
                    state.availableBuildings.forEach { bloc ->
                        FilterChip(
                            selected = selectedBuilding == bloc,
                            onClick = { selectedBuilding = if (selectedBuilding == bloc) null else bloc },
                            label = { Text(bloc) }
                        )
                    }
                }

                // Légende compacte
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot(color = semantic.paid, label = "Payé")
                    LegendDot(color = semantic.partial, label = "Partiel")
                    LegendDot(color = semantic.overdue, label = "Impayé")
                    LegendDot(color = MaterialTheme.colorScheme.primary, label = "⇄ Changement de locataire")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (filteredRows.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyStateView(
                        icon = Icons.Rounded.CalendarMonth,
                        title = "Aucun appartement correspondant",
                        subtitle = if (onlyChanges) {
                            "Aucun changement de locataire détecté sur $selectedYear."
                        } else {
                            "Essayez un autre nom de locataire ou modifiez le filtre."
                        }
                    )
                }
            } else {
                // En-tête figé horizontalement synchronisé avec les 12 colonnes de mois
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(APT_COL_WIDTH)
                                .padding(horizontal = 10.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = "Appt / Occupant",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(horizontalScrollState)
                        ) {
                            monthKeys.forEach { mk ->
                                val isCurrent = mk == currentMonthKey
                                Box(
                                    modifier = Modifier
                                        .width(MONTH_COL_WIDTH)
                                        .background(
                                            if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
                                            else Color.Transparent
                                        )
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = MonthUtils.formatMonthShort(mk),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Lignes d'appartements (défilement vertical + horizontal parfaitement aligné)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("tenant_history_matrix"),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(filteredRows, key = { it.resident.syncId }) { row ->
                        val r = row.resident
                        val tagColor = parseNeighborColor(r.colorTagHex)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = ROW_MIN_HEIGHT)
                                .background(MaterialTheme.colorScheme.surface),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Colonne figée : Appartement + Occupant en gras
                            Row(
                                modifier = Modifier
                                    .width(APT_COL_WIDTH)
                                    .heightIn(min = ROW_MIN_HEIGHT)
                                    .clickable { onOpenResidentDetail(r.syncId) }
                                    .padding(end = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .height(ROW_MIN_HEIGHT)
                                        .background(tagColor)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column(
                                    modifier = Modifier.weight(1f).padding(vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(1.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = r.apartmentNumber,
                                            style = MonoBadgeStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                            color = tagColor,
                                            maxLines = 1
                                        )
                                        if (row.hasChangeInYear) {
                                            Icon(
                                                Icons.Rounded.SwapHoriz,
                                                contentDescription = "Changement d'occupant",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = r.occupantName(),
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (r.hasTenant()) {
                                        Text(
                                            text = "P: ${TenantHistoryHelper.shortPayerLabel(r.fullName)}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    } else {
                                        Text(
                                            text = r.building,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            // 12 cellules mensuelles alignées
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(horizontalScrollState),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                row.cells.forEach { cell ->
                                    val (bg, fg) = when {
                                        cell.status == MonthStatus.PAYE -> semantic.paidContainer to semantic.paid
                                        cell.status == MonthStatus.PARTIEL -> semantic.partialContainer to semantic.partial
                                        cell.isFuture -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f) to MaterialTheme.colorScheme.onSurfaceVariant
                                        else -> semantic.overdueContainer.copy(alpha = 0.72f) to semantic.overdue
                                    }
                                    Box(
                                        modifier = Modifier
                                            .width(MONTH_COL_WIDTH)
                                            .heightIn(min = ROW_MIN_HEIGHT)
                                            .padding(horizontal = 2.dp, vertical = 4.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(bg)
                                            .clickable { selectedCellInfo = SelectedCellInfo(r, cell) }
                                            .padding(horizontal = 4.dp, vertical = 4.dp)
                                            .testTag("history_cell_${r.apartmentNumber.lowercase()}_${cell.monthKey}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (cell.isTenantChange) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopStart)
                                                    .padding(top = 1.dp, start = 1.dp)
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary)
                                            )
                                        }
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            when {
                                                cell.totalPaid > 0.01 -> {
                                                    Text(
                                                        text = TenantHistoryHelper.shortPayerLabel(cell.primaryPayerName),
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold
                                                        ),
                                                        color = if (cell.isFormerOccupant) MaterialTheme.colorScheme.primary else fg,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        textAlign = TextAlign.Center
                                                    )
                                                    Text(
                                                        text = if (cell.distinctPayers.size > 1) {
                                                            "+${cell.distinctPayers.size - 1} · ${Formatters.money(cell.totalPaid, currency)}"
                                                        } else {
                                                            Formatters.money(cell.totalPaid, currency)
                                                        },
                                                        style = MonoBadgeStyle.copy(fontSize = 9.sp),
                                                        color = fg.copy(alpha = 0.9f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                cell.isFuture -> {
                                                    Text(
                                                        text = "—",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = fg.copy(alpha = 0.6f)
                                                    )
                                                }
                                                else -> {
                                                    Text(
                                                        text = "Impayé",
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Medium
                                                        ),
                                                        color = fg,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }
            }
        }
    }

    selectedCellInfo?.let { info ->
        TenantCellDetailDialog(
            resident = info.resident,
            cell = info.cell,
            currency = currency,
            onDismiss = { selectedCellInfo = null },
            onOpenResident = {
                selectedCellInfo = null
                onOpenResidentDetail(info.resident.syncId)
            },
            onRecordPayment = {
                val remaining = (info.resident.monthlyFee - info.cell.totalPaid).coerceAtLeast(info.resident.monthlyFee)
                selectedCellInfo = null
                onRecordPaymentForMonth(info.resident, info.cell.monthKey, remaining)
            }
        )
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun TenantCellDetailDialog(
    resident: ResidentEntity,
    cell: TenantMonthCell,
    currency: String,
    onDismiss: () -> Unit,
    onOpenResident: () -> Unit,
    onRecordPayment: () -> Unit
) {
    val semantic = LocalSyndicColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = "${resident.apartmentNumber} · ${MonthUtils.formatMonthLabel(cell.monthKey)}",
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = buildString {
                        append("Occupant actuel : ${resident.occupantName()}")
                        if (resident.hasTenant()) append(" (Prop. : ${resident.fullName})")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (cell.isTenantChange) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Changement d'occupant/payeur détecté sur ce mois.",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                if (cell.payments.isEmpty()) {
                    Text(
                        text = if (cell.isFuture) "Échéance à venir (${Formatters.money(cell.expectedAmount, currency)})."
                        else "Aucun paiement enregistré pour ce mois (${Formatters.money(cell.expectedAmount, currency)} dû).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    cell.payments.forEach { p: PaymentEntity ->
                        val payer = p.payerName.trim().ifBlank { resident.occupantName() }
                        val isFormer = p.payerName.isNotBlank() &&
                            !payer.equals(resident.occupantName().trim(), ignoreCase = true) &&
                            !payer.equals(resident.fullName.trim(), ignoreCase = true)
                        SyndicCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                        Text(
                                            text = payer,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = Formatters.money(p.amountPaid, currency),
                                        style = MonoAmountStyle.copy(fontSize = 14.sp),
                                        color = semantic.paid
                                    )
                                }
                                Text(
                                    text = "${PaymentMethod.fromName(p.method).labelFr} · ${Formatters.dateShort(p.paymentDate)} · ${UserRole.fromName(p.collectedByRole).shortLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    CompactTag(
                                        text = p.receiptRef,
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        monospace = true
                                    )
                                    if (isFormer) {
                                        CompactTag(
                                            text = "Ancien occupant",
                                            containerColor = semantic.partialContainer,
                                            contentColor = semantic.partial
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (cell.status != MonthStatus.PAYE) {
                Button(onClick = onRecordPayment) {
                    Icon(Icons.Rounded.AddCard, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Encaisser")
                }
            } else {
                Button(onClick = onOpenResident) { Text("Voir fiche") }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (cell.status != MonthStatus.PAYE) {
                    TextButton(onClick = onOpenResident) { Text("Voir fiche") }
                }
                TextButton(onClick = onDismiss) { Text("Fermer") }
            }
        }
    )
}
