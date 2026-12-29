package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.data.model.AccountingCategoryGroup
import com.example.data.model.LedgerCategory
import com.example.data.model.LedgerCategoryResolver
import com.example.data.model.LedgerEntryEntity
import com.example.data.model.LedgerType
import com.example.data.model.PaymentMethod
import com.example.data.model.UserRole
import com.example.ui.SyndicUiState
import com.example.ui.components.CompactTag
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ExpenseDonutChart
import com.example.ui.components.SyndicCard
import com.example.ui.components.categoryIcon
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldPrimaryDark
import com.example.ui.theme.LocalSyndicColors
import com.example.ui.theme.MonoAmountStyle
import com.example.util.Formatters

@Composable
fun AccountingScreen(
    state: SyndicUiState,
    onToggleGroup: (AccountingCategoryGroup) -> Unit,
    onSelectAllGroups: () -> Unit,
    onAddEntry: (LedgerType) -> Unit,
    onEditEntry: (LedgerEntryEntity) -> Unit,
    onDeleteEntry: (LedgerEntryEntity) -> Unit,
    onOpenExport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currency = state.settings.currencySymbol
    val semantic = LocalSyndicColors.current
    val isAdmin = state.settings.userRole == UserRole.SYNDIC
    val selectedGroups = state.selectedAccountingGroups
    val allGroupsSelected = selectedGroups.size == AccountingCategoryGroup.entries.size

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
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Comptabilité immeuble",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Suivi détaillé des recettes, charges et factures",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isAdmin) {
                        FilledTonalButton(
                            onClick = onOpenExport,
                            modifier = Modifier.testTag("accounting_export_button")
                        ) {
                            Icon(
                                Icons.Rounded.FileDownload,
                                contentDescription = "Exporter la comptabilité",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Exporter", maxLines = 1)
                        }
                    }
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
                                text = "Lecture seule · Les modifications et l'export sont réservés à l'administrateur (Syndic).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Carte solde net avec dégradé émeraude
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = Color.Transparent
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(listOf(EmeraldPrimaryDark, EmeraldPrimary))
                            )
                            .padding(20.dp)
                    ) {
                        Column {
                            Text(
                                text = "SOLDE NET DE LA RÉSIDENCE",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.78f)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = Formatters.money(state.netBalance, currency),
                                style = MonoAmountStyle.copy(fontSize = 30.sp),
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Recettes mensualités",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White.copy(alpha = 0.78f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        Formatters.money(state.totalMonthlyIncomeAllTime, currency),
                                        style = MonoAmountStyle.copy(fontSize = 14.sp),
                                        color = Color(0xFF9BF0D5)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Recettes extras",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White.copy(alpha = 0.78f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        Formatters.money(state.totalExtraIncomeAllTime, currency),
                                        style = MonoAmountStyle.copy(fontSize = 14.sp),
                                        color = Color(0xFFFDE68A)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Autres recettes",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White.copy(alpha = 0.75f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        Formatters.money(state.totalOtherIncomeAllTime, currency),
                                        style = MonoAmountStyle.copy(fontSize = 14.sp),
                                        color = Color(0xFFC7E7FF)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Total dépenses",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White.copy(alpha = 0.75f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        Formatters.money(state.totalExpenseAllTime, currency),
                                        style = MonoAmountStyle.copy(fontSize = 14.sp),
                                        color = Color(0xFFFFC1B8)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Répartition des dépenses
            item {
                SyndicCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Répartition des dépenses",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        ExpenseDonutChart(
                            items = state.expenseBreakdown,
                            totalExpense = state.totalExpenseAllTime,
                            currency = currency
                        )
                    }
                }
            }

            // Filtres multi-sélection (libre choix)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = allGroupsSelected,
                            onClick = onSelectAllGroups,
                            leadingIcon = if (allGroupsSelected) {
                                { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            label = { Text("Tout") },
                            modifier = Modifier.testTag("accounting_filter_tout")
                        )
                        AccountingCategoryGroup.entries.forEach { group ->
                            val isSelected = group in selectedGroups
                            FilterChip(
                                selected = isSelected,
                                onClick = { onToggleGroup(group) },
                                leadingIcon = if (isSelected) {
                                    { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null,
                                label = { Text(group.shortLabelFr) },
                                modifier = Modifier.testTag("accounting_filter_${group.name.lowercase()}")
                            )
                        }
                    }
                    if (!allGroupsSelected && selectedGroups.isNotEmpty()) {
                        val selIncome = state.filteredLedgerEntries
                            .filter { it.type == LedgerType.RECETTE.name }
                            .sumOf { it.amount }
                        val selExpense = state.filteredLedgerEntries
                            .filter { it.type == LedgerType.DEPENSE.name }
                            .sumOf { it.amount }
                        val summaryText = buildString {
                            append("Sélection : ${state.filteredLedgerEntries.size} écriture(s)")
                            if (selIncome > 0.0) append(" · +${Formatters.money(selIncome, currency)}")
                            if (selExpense > 0.0) append(" · −${Formatters.money(selExpense, currency)}")
                        }
                        Text(
                            text = summaryText,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (state.filteredLedgerEntries.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Rounded.ReceiptLong,
                        title = if (selectedGroups.isEmpty()) "Aucune catégorie sélectionnée" else "Aucune écriture",
                        subtitle = if (selectedGroups.isEmpty()) {
                            "Sélectionnez au moins un filtre ci-dessus (Mensualités, Extras, Autres ou Dépenses)."
                        } else {
                            "Aucune écriture ne correspond à votre sélection."
                        }
                    )
                }
            } else {
                items(state.filteredLedgerEntries, key = { it.syncId }) { entry ->
                    val isIncome = entry.type == LedgerType.RECETTE.name
                    val isCustomCat = LedgerCategoryResolver.isCustom(entry.category)
                    val cat = LedgerCategoryResolver.builtInOrFallback(
                        entry.category,
                        if (isIncome) LedgerType.RECETTE else LedgerType.DEPENSE
                    )
                    val catLabel = LedgerCategoryResolver.labelFor(entry.category, state.settings.customCategories)
                    val method = PaymentMethod.fromName(entry.method)
                    SyndicCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = if (isAdmin) {
                            { onEditEntry(entry) }
                        } else null
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isIncome) semantic.paidContainer else semantic.overdueContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    if (isCustomCat) Icons.Rounded.Label else categoryIcon(cat),
                                    contentDescription = catLabel,
                                    tint = if (isIncome) semantic.paid else semantic.overdue,
                                    modifier = Modifier.size(21.dp)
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
                                    text = "$catLabel · ${method.labelFr} · ${Formatters.dateShort(entry.entryDate)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val group = AccountingCategoryGroup.of(entry)
                                val attachCount = state.attachments.count {
                                    !it.isDeleted && it.ownerType == "LEDGER" && it.ownerSyncId == entry.syncId
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val (badgeBg, badgeFg) = when (group) {
                                        AccountingCategoryGroup.MENSUALITES ->
                                            semantic.paidContainer to semantic.paid
                                        AccountingCategoryGroup.EXTRAS ->
                                            MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                                        AccountingCategoryGroup.AUTRES_RECETTES ->
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f) to MaterialTheme.colorScheme.primary
                                        AccountingCategoryGroup.DEPENSES ->
                                            semantic.overdueContainer to semantic.overdue
                                    }
                                    CompactTag(
                                        text = group.shortLabelFr,
                                        containerColor = badgeBg,
                                        contentColor = badgeFg
                                    )
                                    if (entry.receiptRef.isNotBlank()) {
                                        CompactTag(
                                            text = entry.receiptRef,
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            monospace = true
                                        )
                                    }
                                    if (attachCount > 0) {
                                        CompactTag(
                                            text = "📎 $attachCount",
                                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                            contentColor = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                            Column(
                                horizontalAlignment = Alignment.End,
                                modifier = Modifier.padding(end = if (isAdmin) 0.dp else 8.dp)
                            ) {
                                Text(
                                    text = Formatters.signedMoney(entry.amount, isIncome, currency),
                                    style = MonoAmountStyle.copy(fontSize = 14.sp),
                                    color = if (isIncome) semantic.income else semantic.expense
                                )
                                if (isAdmin) {
                                    IconButton(
                                        onClick = { onDeleteEntry(entry) },
                                        modifier = Modifier.testTag("delete_ledger_${entry.syncId}")
                                    ) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "Supprimer l'écriture",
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

        if (isAdmin) {
            FloatingActionButton(
                onClick = {
                    val onlyIncomeSelected = selectedGroups.isNotEmpty() &&
                        AccountingCategoryGroup.DEPENSES !in selectedGroups
                    val defaultType = if (onlyIncomeSelected) LedgerType.RECETTE else LedgerType.DEPENSE
                    onAddEntry(defaultType)
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 16.dp)
                    .testTag("add_ledger_fab")
            ) {
                Row(modifier = Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Add, contentDescription = "Nouvelle écriture")
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Écriture", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
