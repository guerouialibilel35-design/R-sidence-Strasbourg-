package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AttachmentEntity
import com.example.data.model.LedgerEntryEntity
import com.example.data.model.LedgerType
import com.example.ui.components.CompactTag
import com.example.ui.components.DateFieldRow
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SyndicCard
import com.example.ui.components.categoryIcon
import com.example.ui.theme.LocalSyndicColors
import com.example.ui.theme.MonoAmountStyle
import com.example.util.CaisseDisplayModel
import com.example.util.CaisseEntryRow
import com.example.util.CaisseHelper
import com.example.util.CaisseMonthSectionData
import com.example.util.CaissePeriodMode
import com.example.util.CaisseTypeFilter
import com.example.util.DateHelper
import com.example.util.Formatters
import com.example.util.MonthUtils
import java.util.Calendar

private val CaisseDarkTeal = Color(0xFF0C3B4E)
private val CaisseMidTeal = Color(0xFF14667E)
private val CaisseHeroBrush = Brush.linearGradient(listOf(CaisseDarkTeal, CaisseMidTeal))
private val CaisseIncomeTint = Color(0xFF9BF0D5)
private val CaisseExpenseTint = Color(0xFFFFC1B8)
private val MonthCardTopShape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
private val MonthCardFullShape = RoundedCornerShape(16.dp)
private val MonthCardBottomShape = RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp)
private val MonthCardMiddleShape = RoundedCornerShape(0.dp)

@Composable
fun CaisseScreen(
    ledgerEntries: List<LedgerEntryEntity>,
    attachments: List<AttachmentEntity>,
    currency: String,
    isAdmin: Boolean,
    onAddEntry: (LedgerType) -> Unit,
    onEditEntry: (LedgerEntryEntity) -> Unit,
    onDeleteEntry: (LedgerEntryEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentMonth = remember { MonthUtils.currentMonthKey() }
    val defaultStartMs = remember {
        DateHelper.startOfMonthMillis(MonthUtils.offsetMonth(currentMonth, -2))
    }
    val defaultEndMs = remember { System.currentTimeMillis() }

    var periodModeName by rememberSaveable { mutableStateOf(CaissePeriodMode.TOUS.name) }
    var selectedMonthKey by rememberSaveable { mutableStateOf(currentMonth) }
    var startDateMillis by rememberSaveable { mutableLongStateOf(defaultStartMs) }
    var endDateMillis by rememberSaveable { mutableLongStateOf(defaultEndMs) }
    var typeFilterName by rememberSaveable { mutableStateOf(CaisseTypeFilter.TOUT.name) }

    val periodMode = CaissePeriodMode.entries.firstOrNull { it.name == periodModeName } ?: CaissePeriodMode.TOUS
    val typeFilter = CaisseTypeFilter.entries.firstOrNull { it.name == typeFilterName } ?: CaisseTypeFilter.TOUT

    // Calcul + pré-formatage en une seule passe (Calendar réutilisé, thread-safe avec Formatters)
    val displayModel = remember(
        ledgerEntries, attachments, currency, periodMode, selectedMonthKey, startDateMillis, endDateMillis, typeFilter
    ) {
        CaisseHelper.buildDisplayModel(
            allLedgerEntries = ledgerEntries,
            attachments = attachments,
            currency = currency,
            periodMode = periodMode,
            selectedMonthKey = selectedMonthKey,
            startDateMillis = startDateMillis,
            endDateMillis = endDateMillis,
            typeFilter = typeFilter
        )
    }

    val expandedStates = remember { mutableStateMapOf<String, Boolean>() }

    val periodSubtitle = remember(periodMode, selectedMonthKey, startDateMillis, endDateMillis) {
        when (periodMode) {
            CaissePeriodMode.TOUS -> "Tout l'historique"
            CaissePeriodMode.PAR_MOIS -> MonthUtils.formatMonthLabel(selectedMonthKey)
            CaissePeriodMode.ENTRE_DATES -> {
                val lo = minOf(startDateMillis, endDateMillis)
                val hi = maxOf(startDateMillis, endDateMillis)
                "Du ${Formatters.dateShort(lo)} au ${Formatters.dateShort(hi)}"
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            // En-tête
            item(key = "caisse_header", contentType = "header") {
                Column(
                    modifier = Modifier.padding(bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Caisse",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Mensualités (entrées) et dépenses (sorties) classées par mois",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!isAdmin) {
                item(key = "caisse_readonly", contentType = "banner") {
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Lock,
                                contentDescription = "Lecture seule",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Lecture seule · Les modifications de la caisse sont réservées à l'administrateur (Syndic).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Carte héro Solde Caisse
            item(key = "caisse_hero", contentType = "hero") {
                CaisseHeroCard(
                    periodSubtitle = periodSubtitle,
                    model = displayModel,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }

            // Bloc filtres période (Tous / Par mois / Entre 2 dates)
            item(key = "caisse_period_filters", contentType = "filters") {
                CaissePeriodFilterCard(
                    periodMode = periodMode,
                    selectedMonthKey = selectedMonthKey,
                    currentMonth = currentMonth,
                    availableMonths = displayModel.availableMonths,
                    startDateMillis = startDateMillis,
                    endDateMillis = endDateMillis,
                    onSelectMode = { periodModeName = it.name },
                    onSelectMonth = { selectedMonthKey = it },
                    onStartDateChange = { picked ->
                        startDateMillis = picked
                        if (picked > endDateMillis) endDateMillis = picked
                    },
                    onEndDateChange = { picked ->
                        endDateMillis = picked
                        if (picked < startDateMillis) startDateMillis = picked
                    },
                    modifier = Modifier.padding(bottom = 10.dp)
                )
            }

            // Filtres type d'opération (Tout / Mensualités / Dépenses)
            item(key = "caisse_type_filters", contentType = "type_chips") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CaisseTypeFilter.entries.forEach { tf ->
                        val selected = typeFilter == tf
                        FilterChip(
                            selected = selected,
                            onClick = { typeFilterName = tf.name },
                            leadingIcon = if (selected) {
                                { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            label = { Text(tf.labelFr, maxLines = 1) },
                            modifier = Modifier.testTag("caisse_type_${tf.name.lowercase()}")
                        )
                    }
                }
            }

            if (displayModel.sections.isEmpty()) {
                item(key = "caisse_empty", contentType = "empty") {
                    EmptyStateView(
                        icon = Icons.Rounded.PointOfSale,
                        title = "Aucun mouvement de caisse",
                        subtitle = "Aucune mensualité ni dépense ne correspond à cette période."
                    )
                }
            } else {
                displayModel.sections.forEachIndexed { groupIdx, section ->
                    val defaultExpanded = groupIdx == 0 || periodMode != CaissePeriodMode.TOUS
                    val isExpanded = expandedStates[section.monthKey] ?: defaultExpanded

                    item(key = "hdr_${section.monthKey}", contentType = "month_header") {
                        CaisseMonthHeaderItem(
                            section = section,
                            expanded = isExpanded,
                            onToggleExpand = {
                                expandedStates[section.monthKey] = !isExpanded
                            }
                        )
                    }

                    if (isExpanded) {
                        itemsIndexed(
                            items = section.rows,
                            key = { _, row -> row.entry.syncId },
                            contentType = { _, _ -> "caisse_row" }
                        ) { idx, row ->
                            val isLast = idx == section.rows.lastIndex
                            CaisseEntryRowItem(
                                row = row,
                                isAdmin = isAdmin,
                                isLast = isLast,
                                onEdit = { onEditEntry(row.entry) },
                                onDelete = { onDeleteEntry(row.entry) }
                            )
                        }
                    }

                    item(key = "gap_${section.monthKey}", contentType = "spacer") {
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }
        }

        if (isAdmin) {
            FloatingActionButton(
                onClick = {
                    val defaultType = if (typeFilter == CaisseTypeFilter.MENSUALITES) {
                        LedgerType.RECETTE
                    } else {
                        LedgerType.DEPENSE
                    }
                    onAddEntry(defaultType)
                },
                containerColor = CaisseMidTeal,
                contentColor = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 16.dp)
                    .testTag("caisse_add_fab")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Nouveau mouvement de caisse")
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Mouvement", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun CaisseHeroCard(
    periodSubtitle: String,
    model: CaisseDisplayModel,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = Color.Transparent
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(CaisseHeroBrush)
                .padding(20.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SOLDE CAISSE · ${periodSubtitle.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = Color.White.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = "${model.totalCount} op.",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = model.netBalanceLabel,
                    style = MonoAmountStyle.copy(fontSize = 30.sp),
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Rounded.ArrowDownward,
                                contentDescription = null,
                                tint = CaisseIncomeTint,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                "Entrées mensualités",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = model.totalIncomeLabel,
                            style = MonoAmountStyle.copy(fontSize = 15.sp),
                            color = CaisseIncomeTint
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Rounded.ArrowUpward,
                                contentDescription = null,
                                tint = CaisseExpenseTint,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                "Sorties dépenses",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = model.totalExpenseLabel,
                            style = MonoAmountStyle.copy(fontSize = 15.sp),
                            color = CaisseExpenseTint
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CaissePeriodFilterCard(
    periodMode: CaissePeriodMode,
    selectedMonthKey: String,
    currentMonth: String,
    availableMonths: List<String>,
    startDateMillis: Long,
    endDateMillis: Long,
    onSelectMode: (CaissePeriodMode) -> Unit,
    onSelectMonth: (String) -> Unit,
    onStartDateChange: (Long) -> Unit,
    onEndDateChange: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    SyndicCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Filtrer par période",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CaissePeriodMode.entries.forEach { mode ->
                    val selected = periodMode == mode
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectMode(mode) },
                        leadingIcon = if (selected) {
                            { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        label = { Text(mode.labelFr, maxLines = 1) },
                        modifier = Modifier.testTag("caisse_mode_${mode.name.lowercase()}")
                    )
                }
            }

            if (periodMode == CaissePeriodMode.PAR_MOIS) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = { onSelectMonth(MonthUtils.offsetMonth(selectedMonthKey, -1)) },
                            modifier = Modifier.testTag("caisse_prev_month")
                        ) {
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Mois précédent")
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = MonthUtils.formatMonthLabel(selectedMonthKey),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (selectedMonthKey != currentMonth) {
                                TextButton(
                                    onClick = { onSelectMonth(currentMonth) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text("Revenir à ce mois", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        IconButton(
                            onClick = { onSelectMonth(MonthUtils.offsetMonth(selectedMonthKey, 1)) },
                            modifier = Modifier.testTag("caisse_next_month")
                        ) {
                            Icon(Icons.Rounded.ChevronRight, contentDescription = "Mois suivant")
                        }
                    }
                    if (availableMonths.size > 1) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            availableMonths.forEach { mk ->
                                FilterChip(
                                    selected = mk == selectedMonthKey,
                                    onClick = { onSelectMonth(mk) },
                                    label = {
                                        Text(
                                            "${MonthUtils.formatMonthShort(mk)} ${MonthUtils.parseMonthKey(mk).first}",
                                            maxLines = 1
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (periodMode == CaissePeriodMode.ENTRE_DATES) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DateFieldRow(
                            label = "Du",
                            dateMillis = startDateMillis,
                            onDateSelected = onStartDateChange,
                            pickerTitle = "Date de début",
                            modifier = Modifier.weight(1f),
                            testTag = "caisse_start_date_picker"
                        )
                        DateFieldRow(
                            label = "Au",
                            dateMillis = endDateMillis,
                            onDateSelected = onEndDateChange,
                            pickerTitle = "Date de fin",
                            modifier = Modifier.weight(1f),
                            testTag = "caisse_end_date_picker"
                        )
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = false,
                            onClick = {
                                val now = System.currentTimeMillis()
                                onStartDateChange(DateHelper.offsetDaysMillis(now, -30))
                                onEndDateChange(now)
                            },
                            label = { Text("30 derniers jours") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                val now = System.currentTimeMillis()
                                onStartDateChange(DateHelper.startOfMonthMillis(MonthUtils.offsetMonth(currentMonth, -2)))
                                onEndDateChange(now)
                            },
                            label = { Text("3 derniers mois") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                val now = System.currentTimeMillis()
                                val year = Calendar.getInstance().get(Calendar.YEAR)
                                onStartDateChange(DateHelper.startOfMonthMillis("$year-01"))
                                onEndDateChange(now)
                            },
                            label = { Text("Année en cours") }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CaisseMonthHeaderItem(
    section: CaisseMonthSectionData,
    expanded: Boolean,
    onToggleExpand: () -> Unit
) {
    val semantic = LocalSyndicColors.current
    val shape = if (expanded) MonthCardTopShape else MonthCardFullShape
    Surface(
        onClick = onToggleExpand,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, semantic.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("caisse_month_header_${section.monthKey}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = section.monthLabel,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    CompactTag(
                        text = section.countLabel,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Réduire le mois" else "Afficher le mois",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MonthStatPill(
                    label = "Entrées",
                    value = section.incomeLabel,
                    color = semantic.paid,
                    modifier = Modifier.weight(1f)
                )
                MonthStatPill(
                    label = "Sorties",
                    value = section.expenseLabel,
                    color = semantic.overdue,
                    modifier = Modifier.weight(1f)
                )
                MonthStatPill(
                    label = "Solde",
                    value = section.balanceLabel,
                    color = if (section.isBalancePositive) CaisseMidTeal else semantic.overdue,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun CaisseEntryRowItem(
    row: CaisseEntryRow,
    isAdmin: Boolean,
    isLast: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = LocalSyndicColors.current
    val shape = if (isLast) MonthCardBottomShape else MonthCardMiddleShape
    val entry = row.entry
    val isIncome = row.isIncome

    Surface(
        onClick = if (isAdmin) onEdit else ({}),
        enabled = isAdmin,
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        border = if (isLast) BorderStroke(1.dp, semantic.cardBorder) else null,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("caisse_entry_${entry.syncId}")
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = if (isAdmin) 4.dp else 14.dp, top = 11.dp, bottom = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isIncome) semantic.paidContainer else semantic.overdueContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isIncome) Icons.Rounded.ArrowDownward else categoryIcon(row.category),
                        contentDescription = row.category.labelFr,
                        tint = if (isIncome) semantic.paid else semantic.overdue,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = entry.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isAdmin) {
                            Icon(
                                imageVector = Icons.Rounded.EditCalendar,
                                contentDescription = "Modifier la date",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        Text(
                            text = row.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = row.tagLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isIncome) semantic.paid else semantic.overdue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (row.attachmentCount > 0) {
                            Text(
                                text = "· 📎 ${row.attachmentCount}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
                Text(
                    text = row.formattedAmount,
                    style = MonoAmountStyle.copy(fontSize = 14.sp),
                    color = if (isIncome) semantic.income else semantic.expense,
                    maxLines = 1
                )
                if (isAdmin) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("caisse_delete_${entry.syncId}")
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Supprimer le mouvement",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            if (!isLast) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )
            }
        }
    }
}

@Composable
private fun MonthStatPill(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MonoAmountStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
