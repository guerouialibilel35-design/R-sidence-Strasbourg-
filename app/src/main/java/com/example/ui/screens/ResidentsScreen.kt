package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.CalendarMonth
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MonthStatus
import com.example.data.model.ResidentEntity
import com.example.data.model.ResidentFilter
import com.example.data.model.ResidentType
import com.example.data.model.hasTenant
import com.example.data.model.occupantName
import com.example.data.repository.ResidentMonthSummary
import com.example.ui.SyndicUiState
import com.example.ui.components.AnnualYearProgressStrip
import com.example.ui.components.CompactTag
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.StatusPill
import com.example.ui.components.SyndicCard
import com.example.ui.components.parseNeighborColor
import com.example.ui.theme.LocalSyndicColors
import com.example.ui.theme.MonoAmountStyle
import com.example.ui.theme.MonoBadgeStyle
import com.example.util.Formatters

@Composable
fun ResidentsScreen(
    state: SyndicUiState,
    onSearchChange: (String) -> Unit,
    onFilterChange: (ResidentFilter) -> Unit,
    onBuildingFilterChange: (String?) -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onOpenResidentDetail: (String) -> Unit,
    onQuickPay: (ResidentMonthSummary) -> Unit,
    onAddResident: () -> Unit,
    onOpenTenantHistory: () -> Unit = {},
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Voisins & mensualités",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${state.residents.size} logements · ${state.availableBuildings.size} bloc(s) · Suivi ${state.selectedYear}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    FilledTonalButton(
                        onClick = onOpenTenantHistory,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("open_tenant_history_button")
                    ) {
                        Icon(
                            Icons.Rounded.CalendarMonth,
                            contentDescription = "Calendrier des locataires",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Locataires", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Rechercher (nom, locataire, A-101, Bloc B)…") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Rechercher") },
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
                    modifier = Modifier.fillMaxWidth().testTag("residents_search_input")
                )
            }

            // Filtre par bloc / bâtiment
            if (state.availableBuildings.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = state.selectedBuilding == null,
                            onClick = { onBuildingFilterChange(null) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Apartment, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("Tous blocs") },
                            modifier = Modifier.testTag("block_filter_all")
                        )
                        state.availableBuildings.forEach { bloc ->
                            val count = state.residents.count { it.building == bloc }
                            FilterChip(
                                selected = state.selectedBuilding == bloc,
                                onClick = {
                                    onBuildingFilterChange(if (state.selectedBuilding == bloc) null else bloc)
                                },
                                label = { Text("$bloc ($count)") },
                                modifier = Modifier.testTag("block_filter_${bloc.lowercase().replace(" ", "_")}")
                            )
                        }
                    }
                }
            }

            item {
                MonthSelectorBar(
                    monthKey = state.selectedMonthKey,
                    onPrevious = onPrevMonth,
                    onNext = onNextMonth
                )
            }

            item {
                val scopeSummaries = if (state.selectedBuilding == null) state.residentSummaries
                else state.residentSummaries.filter { it.resident.building == state.selectedBuilding }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ResidentFilter.entries.forEach { filter ->
                        val count = when (filter) {
                            ResidentFilter.TOUS -> scopeSummaries.size
                            ResidentFilter.IMPAYES -> scopeSummaries.count { it.statusForMonth == MonthStatus.IMPAYE }
                            ResidentFilter.PARTIELS -> scopeSummaries.count { it.statusForMonth == MonthStatus.PARTIEL }
                            ResidentFilter.A_JOUR -> scopeSummaries.count { it.statusForMonth == MonthStatus.PAYE }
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
                        subtitle = "Essayez un autre nom, un bloc ou modifiez le filtre."
                    )
                }
            } else {
                items(state.filteredSummaries, key = { it.resident.syncId }) { summary ->
                    val attachCount = state.attachments.count {
                        !it.isDeleted && it.ownerType == "RESIDENT" && it.ownerSyncId == summary.resident.syncId
                    }
                    ResidentRowCard(
                        summary = summary,
                        currency = currency,
                        attachmentsCount = attachCount,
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
    attachmentsCount: Int,
    onClick: () -> Unit,
    onQuickPay: () -> Unit
) {
    val semantic = LocalSyndicColors.current
    val r: ResidentEntity = summary.resident
    val typeLabel = ResidentType.fromName(r.residentType).labelFr
    val tagColor = parseNeighborColor(r.colorTagHex)

    SyndicCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("resident_card_${r.apartmentNumber.lowercase()}"),
        onClick = onClick
    ) {
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            // Bande verticale colorée propre à chaque voisin
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .fillMaxHeight()
                    .background(tagColor)
            )
            Column(modifier = Modifier.weight(1f).padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(tagColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = r.apartmentNumber,
                            style = MonoBadgeStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                            color = tagColor,
                            maxLines = 1
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = r.occupantName(),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (r.hasTenant()) {
                            Text(
                                text = "Propriétaire : ${r.fullName}",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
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
                            if (attachmentsCount > 0) {
                                CompactTag(
                                    text = "📎 $attachmentsCount",
                                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                    contentColor = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    StatusPill(status = summary.statusForMonth)
                }

                Spacer(modifier = Modifier.height(11.dp))

                // Barre de progression sur 1 année (12 mois)
                AnnualYearProgressStrip(
                    year = summary.selectedYear,
                    monthsStatuses = summary.yearMonthsStatuses,
                    paidMonthsCount = summary.yearPaidMonthsCount,
                    yearProgress = summary.yearProgress
                )

                Spacer(modifier = Modifier.height(11.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Mois : ${Formatters.money(summary.paidForMonth, currency)} / ${Formatters.money(r.monthlyFee, currency)}",
                            style = MonoBadgeStyle,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (summary.totalArrears > 0.01) {
                            Text(
                                text = "Impayés : ${Formatters.money(summary.totalArrears, currency)} (${summary.unpaidMonths.size} mois)",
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
                            Icon(Icons.Rounded.AddCard, contentDescription = "Encaisser", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Encaisser", style = MaterialTheme.typography.labelLarge)
                        }
                    } else {
                        Text(
                            text = Formatters.money(summary.paidForMonth, currency),
                            style = MonoAmountStyle.copy(fontSize = 15.sp),
                            color = Color(0xFF157F5C)
                        )
                    }
                }
            }
        }
    }
}
