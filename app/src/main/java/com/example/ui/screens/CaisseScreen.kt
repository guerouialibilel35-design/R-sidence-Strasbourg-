package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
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
import com.example.data.model.LedgerCategory
import com.example.data.model.LedgerEntryEntity
import com.example.data.model.LedgerType
import com.example.data.model.PaymentMethod
import com.example.data.model.UserRole
import com.example.ui.SyndicUiState
import com.example.ui.components.CompactTag
import com.example.ui.components.DateFieldRow
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SyndicCard
import com.example.ui.components.categoryIcon
import com.example.ui.theme.LocalSyndicColors
import com.example.ui.theme.MonoAmountStyle
import com.example.util.CaisseHelper
import com.example.util.CaisseMonthGroup
import com.example.util.CaissePeriodMode
import com.example.util.CaisseTypeFilter
import com.example.util.DateHelper
import com.example.util.Formatters
import com.example.util.MonthUtils
import java.util.Calendar

private val CaisseDarkTeal = Color(0xFF0C3B4E)
private val CaisseMidTeal = Color(0xFF14667E)

@Composable
fun CaisseScreen(
    state: SyndicUiState,
    onAddEntry: (LedgerType) -> Unit,
    onEditEntry: (LedgerEntryEntity) -> Unit,
    onDeleteEntry: (LedgerEntryEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val currency = state.settings.currencySymbol
    val semantic = LocalSyndicColors.current
    val isAdmin = state.settings.userRole == UserRole.SYNDIC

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

    val availableMonths = remember(state.ledgerEntries) {
        CaisseHelper.availableMonthKeys(state.ledgerEntries)
    }

    val report = remember(
        state.ledgerEntries, periodMode, selectedMonthKey, startDateMillis, endDateMillis, typeFilter
    ) {
        CaisseHelper.buildCaisseReport(
            allLedgerEntries = state.ledgerEntries,
            periodMode = periodMode,
            selectedMonthKey = selectedMonthKey,
            startDateMillis = startDateMillis,
            endDateMillis = endDateMillis,
            typeFilter = typeFilter
        )
    }

    val expandedStates = remember { mutableStateMapOf<String, Boolean>() }

    val periodSubtitle = when (periodMode) {
        CaissePeriodMode.TOUS -> "Tout l'historique"
        CaissePeriodMode.PAR_MOIS -> MonthUtils.formatMonthLabel(selectedMonthKey)
        CaissePeriodMode.ENTRE_DATES -> {
            val lo = minOf(startDateMillis, endDateMillis)
            val hi = maxOf(startDateMillis, endDateMillis)
            "Du ${Formatters.dateShort(lo)} au ${Formatters.dateShort(hi)}"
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // En-tête
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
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

            // Carte héro Solde Caisse (dégradé bleu pétrole pour distinguer de Compta & Extras)
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = Color.Transparent
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.linearGradient(listOf(CaisseDarkTeal, CaisseMidTeal)))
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
                                        text = "${report.totalCount} op.",
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = Formatters.money(report.netBalance, currency),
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
                                            tint = Color(0xFF9BF0D5),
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
                                        text = Formatters.signedMoney(report.totalIncome, isIncome = true, currency = currency),
                                        style = MonoAmountStyle.copy(fontSize = 15.sp),
                                        color = Color(0xFF9BF0D5)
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
                                            tint = Color(0xFFFFC1B8),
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
                                        text = Formatters.signedMoney(report.totalExpense, isIncome = false, currency = currency),
                                        style = MonoAmountStyle.copy(fontSize = 15.sp),
                                        color = Color(0xFFFFC1B8)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bloc filtres période (Tous / Par mois / Entre 2 dates)
            item {
                SyndicCard(modifier = Modifier.fillMaxWidth()) {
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
                                    onClick = { periodModeName = mode.name },
                                    leadingIcon = if (selected) {
                                        { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    } else null,
                                    label = { Text(mode.labelFr, maxLines = 1) },
                                    modifier = Modifier.testTag("caisse_mode_${mode.name.lowercase()}")
                                )
                            }
                        }

                        AnimatedVisibility(visible = periodMode == CaissePeriodMode.PAR_MOIS) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    IconButton(
                                        onClick = { selectedMonthKey = MonthUtils.offsetMonth(selectedMonthKey, -1) },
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
                                                onClick = { selectedMonthKey = currentMonth },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                            ) {
                                                Text("Revenir à ce mois", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                    IconButton(
                                        onClick = { selectedMonthKey = MonthUtils.offsetMonth(selectedMonthKey, 1) },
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
                                                onClick = { selectedMonthKey = mk },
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

                        AnimatedVisibility(visible = periodMode == CaissePeriodMode.ENTRE_DATES) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    DateFieldRow(
                                        label = "Du",
                                        dateMillis = startDateMillis,
                                        onDateSelected = { picked ->
                                            startDateMillis = picked
                                            if (picked > endDateMillis) endDateMillis = picked
                                        },
                                        pickerTitle = "Date de début",
                                        modifier = Modifier.weight(1f),
                                        testTag = "caisse_start_date_picker"
                                    )
                                    DateFieldRow(
                                        label = "Au",
                                        dateMillis = endDateMillis,
                                        onDateSelected = { picked ->
                                            endDateMillis = picked
                                            if (picked < startDateMillis) startDateMillis = picked
                                        },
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
                                            startDateMillis = DateHelper.offsetDaysMillis(now, -30)
                                            endDateMillis = now
                                        },
                                        label = { Text("30 derniers jours") }
                                    )
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            val now = System.currentTimeMillis()
                                            startDateMillis = DateHelper.startOfMonthMillis(MonthUtils.offsetMonth(currentMonth, -2))
                                            endDateMillis = now
                                        },
                                        label = { Text("3 derniers mois") }
                                    )
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            val now = System.currentTimeMillis()
                                            val year = Calendar.getInstance().get(Calendar.YEAR)
                                            startDateMillis = DateHelper.startOfMonthMillis("$year-01")
                                            endDateMillis = now
                                        },
                                        label = { Text("Année en cours") }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Filtres type d'opération (Tout / Mensualités / Dépenses)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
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

            if (report.monthGroups.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Rounded.PointOfSale,
                        title = "Aucun mouvement de caisse",
                        subtitle = "Aucune mensualité ni dépense ne correspond à cette période."
                    )
                }
            } else {
                report.monthGroups.forEachIndexed { groupIdx, group ->
                    val isExpanded = expandedStates[group.monthKey] ?: (groupIdx < 3 || periodMode != CaissePeriodMode.TOUS)
                    item(key = "caisse_month_${group.monthKey}") {
                        CaisseMonthSection(
                            group = group,
                            currency = currency,
                            expanded = isExpanded,
                            isAdmin = isAdmin,
                            attachments = state.attachments,
                            onToggleExpand = {
                                expandedStates[group.monthKey] = !isExpanded
                            },
                            onEditEntry = onEditEntry,
                            onDeleteEntry = onDeleteEntry
                        )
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
private fun CaisseMonthSection(
    group: CaisseMonthGroup,
    currency: String,
    expanded: Boolean,
    isAdmin: Boolean,
    attachments: List<com.example.data.model.AttachmentEntity>,
    onToggleExpand: () -> Unit,
    onEditEntry: (LedgerEntryEntity) -> Unit,
    onDeleteEntry: (LedgerEntryEntity) -> Unit
) {
    val semantic = LocalSyndicColors.current
    SyndicCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // En-tête mensuel cliquable
            Surface(
                onClick = onToggleExpand,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("caisse_month_header_${group.monthKey}")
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
                                text = group.monthLabel,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            CompactTag(
                                text = "${group.entries.size} op.",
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
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MonthStatPill(
                            label = "Entrées",
                            value = Formatters.signedMoney(group.totalIncome, isIncome = true, currency = currency),
                            color = semantic.paid,
                            modifier = Modifier.weight(1f)
                        )
                        MonthStatPill(
                            label = "Sorties",
                            value = Formatters.signedMoney(group.totalExpense, isIncome = false, currency = currency),
                            color = semantic.overdue,
                            modifier = Modifier.weight(1f)
                        )
                        MonthStatPill(
                            label = "Solde",
                            value = Formatters.money(group.netBalance, currency),
                            color = if (group.netBalance >= 0.0) CaisseMidTeal else semantic.overdue,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    group.entries.forEachIndexed { idx, entry ->
                        if (idx > 0) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                            )
                        }
                        val isIncome = entry.type == LedgerType.RECETTE.name
                        val cat = LedgerCategory.fromName(entry.category)
                        val method = PaymentMethod.fromName(entry.method)
                        val attachCount = attachments.count {
                            !it.isDeleted && it.ownerType == "LEDGER" && it.ownerSyncId == entry.syncId
                        }
                        Surface(
                            onClick = if (isAdmin) { { onEditEntry(entry) } } else { {} },
                            enabled = isAdmin,
                            color = Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("caisse_entry_${entry.syncId}")
                        ) {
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
                                        imageVector = if (isIncome) Icons.Rounded.ArrowDownward else categoryIcon(cat),
                                        contentDescription = cat.labelFr,
                                        tint = if (isIncome) semantic.paid else semantic.overdue,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${Formatters.dateShort(entry.entryDate)} · ${method.labelFr}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        modifier = Modifier.padding(top = 3.dp).horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        CompactTag(
                                            text = if (isIncome) "Mensualité" else cat.labelFr,
                                            containerColor = if (isIncome) semantic.paidContainer else semantic.overdueContainer,
                                            contentColor = if (isIncome) semantic.paid else semantic.overdue
                                        )
                                        if (isAdmin) {
                                            CompactTag(
                                                text = "Modifier date",
                                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                                contentColor = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        if (attachCount > 0) {
                                            CompactTag(
                                                text = "📎 $attachCount",
                                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = Formatters.signedMoney(entry.amount, isIncome, currency),
                                        style = MonoAmountStyle.copy(fontSize = 14.sp),
                                        color = if (isIncome) semantic.income else semantic.expense
                                    )
                                    if (isAdmin) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = { onEditEntry(entry) },
                                                modifier = Modifier.testTag("caisse_edit_${entry.syncId}")
                                            ) {
                                                Icon(
                                                    Icons.Rounded.EditCalendar,
                                                    contentDescription = "Modifier la date et les détails",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { onDeleteEntry(entry) },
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
                                }
                            }
                        }
                    }
                }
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
