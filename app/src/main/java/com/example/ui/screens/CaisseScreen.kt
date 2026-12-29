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
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material3.AssistChip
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
import com.example.data.model.CustomLedgerCategory
import com.example.data.model.LedgerEntryEntity
import com.example.data.model.LedgerType
import com.example.data.model.PaymentEntity
import com.example.ui.components.CompactTag
import com.example.ui.components.DateFieldRow
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SyndicCard
import com.example.ui.components.categoryIcon
import com.example.ui.theme.LocalSyndicColors
import com.example.ui.theme.MonoAmountStyle
import com.example.util.CaisseCategoryGroupData
import com.example.util.CaisseDisplayModel
import com.example.util.CaisseEntryRow
import com.example.util.CaisseHelper
import com.example.util.CaisseMensualiteDateBasis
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
    payments: List<PaymentEntity>,
    attachments: List<AttachmentEntity>,
    customCategories: List<CustomLedgerCategory>,
    currency: String,
    isAdmin: Boolean,
    onAddEntry: (LedgerType) -> Unit,
    onEditEntry: (LedgerEntryEntity) -> Unit,
    onDeleteEntry: (LedgerEntryEntity) -> Unit,
    onManageCategories: () -> Unit,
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
    var dateBasisName by rememberSaveable { mutableStateOf(CaisseMensualiteDateBasis.CALENDRIER.name) }
    var groupByCategory by rememberSaveable { mutableStateOf(true) }

    val periodMode = CaissePeriodMode.entries.firstOrNull { it.name == periodModeName } ?: CaissePeriodMode.TOUS
    val typeFilter = CaisseTypeFilter.entries.firstOrNull { it.name == typeFilterName } ?: CaisseTypeFilter.TOUT
    val dateBasis = CaisseMensualiteDateBasis.entries.firstOrNull { it.name == dateBasisName }
        ?: CaisseMensualiteDateBasis.CALENDRIER

    // Calcul + pré-formatage en une seule passe (Calendar réutilisé, thread-safe avec Formatters)
    val displayModel = remember(
        ledgerEntries, payments, attachments, customCategories, currency,
        periodMode, selectedMonthKey, startDateMillis, endDateMillis, typeFilter, dateBasis
    ) {
        CaisseHelper.buildDisplayModel(
            allLedgerEntries = ledgerEntries,
            attachments = attachments,
            currency = currency,
            periodMode = periodMode,
            selectedMonthKey = selectedMonthKey,
            startDateMillis = startDateMillis,
            endDateMillis = endDateMillis,
            typeFilter = typeFilter,
            payments = payments,
            dateBasis = dateBasis,
            customCategories = customCategories
        )
    }

    val expandedMonths = remember { mutableStateMapOf<String, Boolean>() }
    val expandedCategories = remember { mutableStateMapOf<String, Boolean>() }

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

            // Carte héro : solde global actuel de la caisse (toujours visible)
            item(key = "caisse_hero", contentType = "hero") {
                CaisseHeroCard(
                    model = displayModel,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }

            // Récapitulatif argent STRICTEMENT du mois ou de la période sélectionnée, juste sous le solde global
            if (periodMode != CaissePeriodMode.TOUS) {
                item(key = "caisse_selected_period_recap", contentType = "period_recap") {
                    CaisseSelectedPeriodRecapCard(
                        title = if (periodMode == CaissePeriodMode.PAR_MOIS) {
                            "Récapitulatif · $periodSubtitle"
                        } else {
                            "Récapitulatif période · $periodSubtitle"
                        },
                        model = displayModel,
                        onSelectCategoryKey = { catKey ->
                            if (groupByCategory) {
                                displayModel.sections.forEach { sec ->
                                    expandedMonths[sec.monthKey] = true
                                    sec.categoryGroups.firstOrNull { it.categoryKey == catKey }?.let { grp ->
                                        expandedCategories[grp.groupKey] = !(expandedCategories[grp.groupKey] ?: false)
                                    }
                                }
                            }
                        },
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                }
            }

            // Bloc filtres période (Tous / Par mois / Entre 2 dates)
            item(key = "caisse_period_filters", contentType = "filters") {
                CaissePeriodFilterCard(
                    periodMode = periodMode,
                    dateBasis = dateBasis,
                    selectedMonthKey = selectedMonthKey,
                    currentMonth = currentMonth,
                    availableMonths = displayModel.availableMonths,
                    startDateMillis = startDateMillis,
                    endDateMillis = endDateMillis,
                    onSelectMode = { periodModeName = it.name },
                    onSelectDateBasis = { dateBasisName = it.name },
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

            // Filtres type d'opération + regroupement par catégorie + gestion des catégories
            item(key = "caisse_type_filters", contentType = "type_chips") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = groupByCategory,
                        onClick = { groupByCategory = !groupByCategory },
                        leadingIcon = {
                            Icon(Icons.Rounded.Layers, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text("Par catégorie", maxLines = 1) },
                        modifier = Modifier.testTag("caisse_group_by_category_chip")
                    )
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
                    if (isAdmin) {
                        AssistChip(
                            onClick = onManageCategories,
                            leadingIcon = {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("Catégories", maxLines = 1) },
                            modifier = Modifier.testTag("caisse_manage_categories_chip")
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
                    val defaultMonthExpanded = groupIdx == 0 || periodMode != CaissePeriodMode.TOUS
                    val isMonthExpanded = expandedMonths[section.monthKey] ?: defaultMonthExpanded

                    item(key = "hdr_${section.monthKey}", contentType = "month_header") {
                        CaisseMonthHeaderItem(
                            section = section,
                            expanded = isMonthExpanded,
                            onToggleExpand = {
                                expandedMonths[section.monthKey] = !isMonthExpanded
                            }
                        )
                    }

                    if (isMonthExpanded) {
                        if (groupByCategory) {
                            section.categoryGroups.forEachIndexed { catIdx, catGroup ->
                                // Par défaut : Mensualités réduites (car souvent nombreuses), petites catégories de dépenses ouvertes
                                val defaultCatExpanded = !catGroup.isIncome && catGroup.count <= 2
                                val isCatExpanded = expandedCategories[catGroup.groupKey] ?: defaultCatExpanded
                                val isLastCategory = catIdx == section.categoryGroups.lastIndex

                                item(key = catGroup.groupKey, contentType = "category_header") {
                                    CaisseCategoryHeaderItem(
                                        group = catGroup,
                                        expanded = isCatExpanded,
                                        isBottomRounded = isLastCategory && !isCatExpanded,
                                        onToggleExpand = {
                                            expandedCategories[catGroup.groupKey] = !isCatExpanded
                                        }
                                    )
                                }

                                if (isCatExpanded) {
                                    itemsIndexed(
                                        items = catGroup.rows,
                                        key = { _, row -> row.entry.syncId },
                                        contentType = { _, _ -> "caisse_row" }
                                    ) { rowIdx, row ->
                                        val isLastInMonth = isLastCategory && rowIdx == catGroup.rows.lastIndex
                                        CaisseEntryRowItem(
                                            row = row,
                                            isAdmin = isAdmin,
                                            isLast = isLastInMonth,
                                            indented = true,
                                            onEdit = { onEditEntry(row.entry) },
                                            onDelete = { onDeleteEntry(row.entry) }
                                        )
                                    }
                                }
                            }
                        } else {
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
                                    indented = false,
                                    onEdit = { onEditEntry(row.entry) },
                                    onDelete = { onDeleteEntry(row.entry) }
                                )
                            }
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
                        text = "SOLDE CAISSE GLOBAL · TOUT L'HISTORIQUE",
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
                            text = "${model.globalTotalCount} op.",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = model.globalNetBalanceLabel,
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
                            text = model.globalIncomeLabel,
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
                            text = model.globalExpenseLabel,
                            style = MonoAmountStyle.copy(fontSize = 15.sp),
                            color = CaisseExpenseTint
                        )
                    }
                }
            }
        }
    }
}

/** Carte affichée directement sous le solde global pour détailler l'argent uniquement du mois ou de la période sélectionnée. */
@Composable
private fun CaisseSelectedPeriodRecapCard(
    title: String,
    model: CaisseDisplayModel,
    onSelectCategoryKey: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSyndicColors.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("caisse_selected_period_recap"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, CaisseMidTeal.copy(alpha = 0.45f)),
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = CaisseMidTeal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                CompactTag(
                    text = "${model.periodCount} op.",
                    containerColor = CaisseMidTeal.copy(alpha = 0.12f),
                    contentColor = CaisseMidTeal
                )
            }
            Text(
                text = if (model.dateBasis == CaisseMensualiteDateBasis.CALENDRIER) {
                    "Mensualités calculées selon le calendrier de paiement (mois payés)"
                } else {
                    "Mensualités calculées selon la date d'entrée"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MonthStatPill(
                    label = "Entrées (${model.periodIncomeCount})",
                    value = model.periodIncomeLabel,
                    color = semantic.paid,
                    containerColor = semantic.paidContainer.copy(alpha = 0.55f),
                    modifier = Modifier.weight(1f)
                )
                MonthStatPill(
                    label = "Sorties (${model.periodExpenseCount})",
                    value = model.periodExpenseLabel,
                    color = semantic.overdue,
                    containerColor = semantic.overdueContainer.copy(alpha = 0.55f),
                    modifier = Modifier.weight(1f)
                )
                MonthStatPill(
                    label = "Solde",
                    value = model.periodNetBalanceLabel,
                    color = if (model.periodIsPositive) CaisseMidTeal else semantic.overdue,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.weight(1f)
                )
            }
            if (model.periodCategorySummary.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    model.periodCategorySummary.forEach { catItem ->
                        Surface(
                            onClick = { onSelectCategoryKey(catItem.categoryKey) },
                            shape = RoundedCornerShape(8.dp),
                            color = Color.Transparent,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = when {
                                            catItem.isIncome -> Icons.Rounded.ArrowDownward
                                            catItem.isCustomCategory -> Icons.Rounded.Label
                                            else -> categoryIcon(catItem.category)
                                        },
                                        contentDescription = catItem.label,
                                        tint = if (catItem.isIncome) semantic.paid else semantic.overdue,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "${catItem.label} (${catItem.count})",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = catItem.formattedTotal,
                                    style = MonoAmountStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                                    color = if (catItem.isIncome) semantic.income else semantic.expense
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CaissePeriodFilterCard(
    periodMode: CaissePeriodMode,
    dateBasis: CaisseMensualiteDateBasis,
    selectedMonthKey: String,
    currentMonth: String,
    availableMonths: List<String>,
    startDateMillis: Long,
    endDateMillis: Long,
    onSelectMode: (CaissePeriodMode) -> Unit,
    onSelectDateBasis: (CaisseMensualiteDateBasis) -> Unit,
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

            // Base de calcul des mensualités (calendrier des mois payés vs date d'entrée)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Calcul des mensualités par :",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CaisseMensualiteDateBasis.entries.forEach { basis ->
                        val selected = dateBasis == basis
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectDateBasis(basis) },
                            leadingIcon = if (selected) {
                                { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            label = { Text(basis.labelFr, maxLines = 1) },
                            modifier = Modifier.testTag("caisse_basis_${basis.name.lowercase()}")
                        )
                    }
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

/** En-tête de catégorie cliquable pour réduire/déplier les lignes similaires (ex. toutes les mensualités du mois). */
@Composable
private fun CaisseCategoryHeaderItem(
    group: CaisseCategoryGroupData,
    expanded: Boolean,
    isBottomRounded: Boolean,
    onToggleExpand: () -> Unit
) {
    val semantic = LocalSyndicColors.current
    val shape = if (isBottomRounded) MonthCardBottomShape else MonthCardMiddleShape
    val tintBg = if (group.isIncome) semantic.paidContainer.copy(alpha = 0.4f)
    else semantic.overdueContainer.copy(alpha = 0.32f)
    val tintFg = if (group.isIncome) semantic.paid else semantic.overdue

    Surface(
        onClick = onToggleExpand,
        shape = shape,
        color = tintBg,
        border = if (isBottomRounded) BorderStroke(1.dp, semantic.cardBorder) else null,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("caisse_cat_header_${group.groupKey}")
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when {
                            group.isIncome -> Icons.Rounded.ArrowDownward
                            group.isCustomCategory -> Icons.Rounded.Label
                            else -> categoryIcon(group.category)
                        },
                        contentDescription = group.label,
                        tint = tintFg,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = group.label,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${group.countLabel} · ${if (expanded) "Appuyer pour réduire" else "Appuyer pour détailler"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                Text(
                    text = group.formattedTotal,
                    style = MonoAmountStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                    color = if (group.isIncome) semantic.income else semantic.expense,
                    maxLines = 1
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Réduire ${group.label}" else "Déplier ${group.label}",
                    tint = tintFg
                )
            }
            if (!isBottomRounded) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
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
    indented: Boolean,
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
                    .padding(
                        start = if (indented) 26.dp else 14.dp,
                        end = if (isAdmin) 4.dp else 14.dp,
                        top = 10.dp,
                        bottom = 10.dp
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(if (indented) 32.dp else 38.dp)
                        .clip(RoundedCornerShape(if (indented) 8.dp else 10.dp))
                        .background(if (isIncome) semantic.paidContainer else semantic.overdueContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when {
                            isIncome -> Icons.Rounded.ArrowDownward
                            row.isCustomCategory -> Icons.Rounded.Label
                            else -> categoryIcon(row.category)
                        },
                        contentDescription = row.tagLabel,
                        tint = if (isIncome) semantic.paid else semantic.overdue,
                        modifier = Modifier.size(if (indented) 16.dp else 19.dp)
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
                    if (!indented || row.attachmentCount > 0) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (!indented) {
                                Text(
                                    text = row.tagLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isIncome) semantic.paid else semantic.overdue,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (row.attachmentCount > 0) {
                                Text(
                                    text = "📎 ${row.attachmentCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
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
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = containerColor
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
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
