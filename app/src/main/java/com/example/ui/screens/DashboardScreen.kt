package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.CurrencyOption
import com.example.data.model.LedgerCategory
import com.example.data.model.LedgerEntryEntity
import com.example.data.model.LedgerType
import com.example.data.model.UserRole
import com.example.sync.ConnectionPhase
import com.example.ui.SyndicUiState
import com.example.ui.components.CashflowBarChart
import com.example.ui.components.CompactTag
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SectionHeader
import com.example.ui.components.SyncStatusChip
import com.example.ui.components.SyndicCard
import com.example.ui.components.categoryIcon
import com.example.ui.theme.LocalSyndicColors
import com.example.ui.theme.MonoAmountStyle
import com.example.util.Formatters
import com.example.util.MonthUtils

@Composable
fun DashboardScreen(
    state: SyndicUiState,
    onOpenResidents: () -> Unit,
    onOpenExtras: () -> Unit,
    onOpenArrears: () -> Unit,
    onOpenAccounting: () -> Unit,
    onOpenSync: () -> Unit,
    onOpenSettings: () -> Unit,
    onQuickAddExpense: () -> Unit,
    onQuickRecordPayment: () -> Unit,
    onToggleRole: (UserRole) -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSyndicColors.current
    val currency = state.settings.currencySymbol
    val currencyOption = CurrencyOption.fromSymbol(currency)
    val previewHero = if (LocalInspectionMode.current) painterResource(R.drawable.img_residence_hero) else null
    val progress = if (state.monthExpectedDues > 0) {
        (state.monthCollectedDues / state.monthExpectedDues).toFloat().coerceIn(0f, 1f)
    } else 0f
    val yearProgress = if (state.yearTotalExpectedDues > 0) {
        (state.yearTotalCollectedDues / state.yearTotalExpectedDues).toFloat().coerceIn(0f, 1f)
    } else 0f

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        // Bannière architecturale héro
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(216.dp)
            ) {
                AsyncImage(
                    model = R.drawable.img_residence_hero,
                    contentDescription = "Façade de la résidence",
                    placeholder = previewHero,
                    error = previewHero,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0xAA08261F), Color(0x660B352B), Color(0xE80A2D25))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SyncStatusChip(
                            isConnected = state.syncState.phase == ConnectionPhase.CONNECTED,
                            transport = state.syncState.connectedPeerTransport,
                            pendingCount = state.pendingSyncCount,
                            onClick = onOpenSync
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("dashboard_role_toggle")
                                    .clickable {
                                        val next = if (state.settings.userRole == UserRole.SYNDIC) UserRole.GARDIEN else UserRole.SYNDIC
                                        onToggleRole(next)
                                    },
                                shape = RoundedCornerShape(99.dp),
                                color = Color.White.copy(alpha = 0.2f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = "${currencyOption.flag} ${state.settings.userRole.labelFr}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                    if (state.settings.isRoleLockEnabled) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = "Rôle protégé par code admin",
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                            if (state.settings.userRole == UserRole.SYNDIC) {
                                IconButton(
                                    onClick = onOpenSettings,
                                    modifier = Modifier.testTag("dashboard_settings_button")
                                ) {
                                    Icon(Icons.Rounded.Settings, contentDescription = "Paramètres", tint = Color.White)
                                }
                            }
                        }
                    }

                    Column {
                        Text(
                            text = state.settings.residenceName,
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${state.settings.residenceAddress} · ${state.residents.size} appts · ${state.availableBuildings.size} bloc(s)",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = Formatters.money(state.netBalance, currency),
                                style = MonoAmountStyle.copy(fontSize = 30.sp),
                                color = Color.White
                            )
                            Text(
                                text = "Solde (${currencyOption.code})",
                                modifier = Modifier.padding(bottom = 5.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
            }
        }

        // Actions rapides
        item {
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    icon = Icons.Rounded.AddCard, label = "Encaisser", tint = semantic.paid,
                    bg = semantic.paidContainer, onClick = onQuickRecordPayment,
                    modifier = Modifier.weight(1f).testTag("quick_action_pay")
                )
                QuickActionTile(
                    icon = Icons.Rounded.VolunteerActivism, label = "Extras", tint = MaterialTheme.colorScheme.secondary,
                    bg = MaterialTheme.colorScheme.secondaryContainer, onClick = onOpenExtras,
                    modifier = Modifier.weight(1f).testTag("quick_action_extras")
                )
                QuickActionTile(
                    icon = Icons.Rounded.NotificationsActive, label = "Rappels", tint = semantic.overdue,
                    bg = semantic.overdueContainer, onClick = onOpenArrears,
                    modifier = Modifier.weight(1f).testTag("quick_action_reminders")
                )
                QuickActionTile(
                    icon = Icons.Rounded.Sync, label = "Sync P2P", tint = semantic.sync,
                    bg = semantic.syncContainer, onClick = onOpenSync,
                    modifier = Modifier.weight(1f).testTag("quick_action_sync")
                )
            }
        }

        // Recettes vs Dépenses du mois
        item {
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SyndicCard(modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier.size(28.dp).clip(CircleShape).background(semantic.paidContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.ArrowDownward, contentDescription = "Recettes", tint = semantic.paid, modifier = Modifier.size(16.dp))
                            }
                            Text("Recettes", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(Formatters.money(state.monthIncome, currency), style = MonoAmountStyle.copy(fontSize = 17.sp), color = semantic.paid, maxLines = 1)
                        Text(MonthUtils.formatMonthLabel(state.selectedMonthKey), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                SyndicCard(modifier = Modifier.weight(1f)) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier.size(28.dp).clip(CircleShape).background(semantic.overdueContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Dépenses", tint = semantic.overdue, modifier = Modifier.size(16.dp))
                            }
                            Text("Dépenses", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(Formatters.money(state.monthExpense, currency), style = MonoAmountStyle.copy(fontSize = 17.sp), color = semantic.overdue, maxLines = 1)
                        Text(MonthUtils.formatMonthLabel(state.selectedMonthKey), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // Encaissements mensuel + annuel
        item {
            Spacer(modifier = Modifier.height(14.dp))
            SyndicCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                onClick = onOpenResidents
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Encaissements · ${MonthUtils.formatMonthLabel(state.selectedMonthKey)}", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${Formatters.money(state.monthCollectedDues, currency)} / ${Formatters.money(state.monthExpectedDues, currency)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text("${(progress * 100).toInt()} %", style = MonoAmountStyle.copy(fontSize = 19.sp), color = MaterialTheme.colorScheme.primary)
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(99.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        strokeCap = StrokeCap.Round
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Objectif annuel ${state.selectedYear} : ${Formatters.money(state.yearTotalCollectedDues, currency)} / ${Formatters.money(state.yearTotalExpectedDues, currency)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text("${(yearProgress * 100).toInt()} %", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = semantic.paid)
                    }
                    LinearProgressIndicator(
                        progress = { yearProgress },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp)),
                        color = semantic.paid,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        strokeCap = StrokeCap.Round
                    )
                }
            }
        }

        // Carte Hors mensualités (Urgences / Citernes d'eau / Réparations)
        item {
            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clickable(onClick = onOpenExtras),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("💧", fontSize = 20.sp)
                        }
                        Column {
                            Text(
                                "Dépenses hors mensualités",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                "${state.activeExtrasCount} collecte(s) active(s) · Reste ${Formatters.money(state.totalExtrasRemaining, currency)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                            )
                        }
                    }
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "Ouvrir Extras",
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }

        // Carte d'alerte : Récapitulatif des impayés
        item {
            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("dashboard_arrears_card")
                    .clickable(onClick = onOpenArrears),
                shape = MaterialTheme.shapes.medium,
                color = semantic.overdueContainer
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(semantic.overdue.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = "Impayés", tint = semantic.overdue, modifier = Modifier.size(24.dp))
                        }
                        Column {
                            Text(
                                text = "Récapitulatif des impayés",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = semantic.overdue
                            )
                            Text(
                                text = if (state.unpaidResidentsCount == 0) "Tous les voisins sont à jour !"
                                else "${state.unpaidResidentsCount} voisin(s) · ${state.totalUnpaidMonthsCount} mois en retard",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (state.totalArrearsAmount > 0.0) {
                                Text(Formatters.money(state.totalArrearsAmount, currency), style = MonoAmountStyle.copy(fontSize = 18.sp), color = semantic.overdue)
                            }
                        }
                    }
                    Button(
                        onClick = onOpenArrears,
                        colors = ButtonDefaults.buttonColors(containerColor = semantic.overdue, contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("open_arrears_button")
                    ) {
                        Text("Voir", style = MaterialTheme.typography.labelLarge)
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Ouvrir impayés", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Graphique d'évolution comptable
        item {
            Spacer(modifier = Modifier.height(20.dp))
            SectionHeader(
                title = "Évolution financière (4 mois)",
                actionLabel = "Comptabilité",
                onActionClick = onOpenAccounting,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            SyndicCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                CashflowBarChart(points = state.cashflowSeries, currency = currency, modifier = Modifier.padding(16.dp))
            }
        }

        // Dernières écritures
        item {
            Spacer(modifier = Modifier.height(20.dp))
            SectionHeader(
                title = "Activité récente",
                actionLabel = "Tout voir",
                onActionClick = onOpenAccounting,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        if (state.ledgerEntries.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Rounded.ReceiptLong,
                    title = "Aucune écriture récente",
                    subtitle = "Les encaissements et dépenses apparaîtront ici."
                )
            }
        } else {
            items(state.ledgerEntries.take(5), key = { it.syncId }) { entry ->
                RecentLedgerRow(
                    entry = entry,
                    currency = currency,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    bg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, LocalSyndicColors.current.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(bg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun RecentLedgerRow(
    entry: LedgerEntryEntity,
    currency: String,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSyndicColors.current
    val isIncome = entry.type == LedgerType.RECETTE.name
    val cat = LedgerCategory.fromName(entry.category)
    val roleLabel = UserRole.fromName(entry.recordedByRole).shortLabel

    SyndicCard(modifier = modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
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
                Icon(categoryIcon(cat), contentDescription = cat.labelFr, tint = if (isIncome) semantic.paid else semantic.overdue, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(Formatters.dateShort(entry.entryDate), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    CompactTag(text = roleLabel, containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (entry.isPendingSync) {
                        CompactTag(text = "Local", containerColor = semantic.syncContainer, contentColor = semantic.sync)
                    }
                }
            }
            Text(
                text = Formatters.signedMoney(entry.amount, isIncome, currency),
                style = MonoAmountStyle.copy(fontSize = 14.sp),
                color = if (isIncome) semantic.income else semantic.expense,
                maxLines = 1
            )
        }
    }
}
