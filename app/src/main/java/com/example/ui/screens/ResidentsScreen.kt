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
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MonthStatus
import com.example.data.model.ResidentEntity
import com.example.data.model.ResidentFilter
import com.example.data.model.ResidentType
import com.example.data.repository.ResidentMonthSummary
import com.example.ui.SyndicUiState
import com.example.ui.components.CompactTag
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.StatusPill
import com.example.ui.components.SyndicCard
import com.example.ui.theme.LocalSyndicColors
import com.example.ui.theme.MonoAmountStyle
import com.example.ui.theme.MonoBadgeStyle
import com.example.util.Formatters

@Composable
fun ResidentsScreen(
    state: SyndicUiState,
    onSearchChange: (String) -> Unit,
    onFilterChange: (ResidentFilter) -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onOpenResidentDetail: (String) -> Unit,
    onQuickPay: (ResidentMonthSummary) -> Unit,
    onAddResident: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currency = state.settings.currencySymbol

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
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Voisins & mensualités",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${state.residents.size} logements suivis · Recherche par nom ou n° d'appartement",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Rechercher (ex: Benali, A-101, B-202)…") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = "Rechercher")
                    },
                    trailingIcon = {
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchChange("") },
                                modifier = Modifier.testTag("clear_search_button")
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Effacer la recherche")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("residents_search_input")
                )
            }

            item {
                MonthSelectorBar(
                    monthKey = state.selectedMonthKey,
                    onPrevious = onPrevMonth,
                    onNext = onNextMonth
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ResidentFilter.entries.forEach { filter ->
                        val count = when (filter) {
                            ResidentFilter.TOUS -> state.residentSummaries.size
                            ResidentFilter.IMPAYES -> state.residentSummaries.count { it.statusForMonth == MonthStatus.IMPAYE }
                            ResidentFilter.PARTIELS -> state.residentSummaries.count { it.statusForMonth == MonthStatus.PARTIEL }
                            ResidentFilter.A_JOUR -> state.residentSummaries.count { it.statusForMonth == MonthStatus.PAYE }
                        }
                        FilterChip(
                            selected = state.residentFilter == filter,
                            onClick = { onFilterChange(filter) },
                            label = { Text("${filter.labelFr} ($count)") },
                            modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}")
                        )
                    }
                }
            }

            if (state.filteredSummaries.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Rounded.Search,
                        title = "Aucun voisin trouvé",
                        subtitle = "Essayez un autre nom, un numéro d'appartement ou changez le filtre."
                    )
                }
            } else {
                items(state.filteredSummaries, key = { it.resident.syncId }) { summary ->
                    ResidentRowCard(
                        summary = summary,
                        currency = currency,
                        onClick = { onOpenResidentDetail(summary.resident.syncId) },
                        onQuickPay = { onQuickPay(summary) }
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = onAddResident,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp)
                .testTag("add_resident_fab")
        ) {
            Icon(Icons.Rounded.PersonAdd, contentDescription = "Ajouter un voisin")
        }
    }
}

@Composable
private fun ResidentRowCard(
    summary: ResidentMonthSummary,
    currency: String,
    onClick: () -> Unit,
    onQuickPay: () -> Unit
) {
    val semantic = LocalSyndicColors.current
    val r: ResidentEntity = summary.resident
    val typeLabel = ResidentType.fromName(r.residentType).labelFr

    SyndicCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("resident_card_${r.apartmentNumber.lowercase()}"),
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = r.apartmentNumber,
                        style = MonoBadgeStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = r.fullName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${r.building} · Ét. ${r.floor}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        CompactTag(
                            text = typeLabel,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                StatusPill(status = summary.statusForMonth)
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Payé : ${Formatters.money(summary.paidForMonth, currency)} / ${Formatters.money(r.monthlyFee, currency)}",
                        style = MonoBadgeStyle,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (summary.totalArrears > 0.01) {
                        Text(
                            text = "Cumul impayés : ${Formatters.money(summary.totalArrears, currency)} (${summary.unpaidMonths.size} mois)",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.overdue
                        )
                    }
                }

                if (summary.statusForMonth != MonthStatus.PAYE) {
                    FilledTonalButton(
                        onClick = onQuickPay,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("quick_pay_${r.apartmentNumber.lowercase()}")
                    ) {
                        Icon(
                            Icons.Rounded.AddCard,
                            contentDescription = "Encaisser",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Encaisser", style = MaterialTheme.typography.labelLarge)
                    }
                } else {
                    Text(
                        text = Formatters.money(summary.paidForMonth, currency),
                        style = MonoAmountStyle.copy(fontSize = 15.sp),
                        color = semantic.paid
                    )
                }
            }
        }
    }
}
