package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ExtraAssessmentEntity
import com.example.data.model.ExtraCategory
import com.example.data.model.ExtraContributionEntity
import com.example.data.model.ExtraUrgency
import com.example.data.model.MonthStatus
import com.example.data.repository.ExtraAssessmentSummary
import com.example.data.repository.ExtraParticipantSummary
import com.example.ui.SyndicUiState
import com.example.ui.components.CompactTag
import com.example.ui.components.EmptyStateView
import com.example.ui.components.StatusPill
import com.example.ui.components.SyndicCard
import com.example.ui.components.parseNeighborColor
import com.example.ui.theme.LocalSyndicColors
import com.example.ui.theme.MonoAmountStyle
import com.example.ui.theme.MonoBadgeStyle
import com.example.util.Formatters

@Composable
fun ExtraExpensesScreen(
    state: SyndicUiState,
    onAddAssessment: () -> Unit,
    onEditAssessment: (ExtraAssessmentEntity) -> Unit,
    onRecordContribution: (ExtraAssessmentEntity, ExtraParticipantSummary) -> Unit,
    onEditContribution: (ExtraAssessmentEntity, ExtraParticipantSummary, ExtraContributionEntity) -> Unit = { _, _, _ -> },
    onSendSmsReminder: (ExtraAssessmentEntity, ExtraParticipantSummary) -> Unit,
    onRecordInvoice: (ExtraAssessmentEntity) -> Unit,
    onToggleUrgency: (ExtraAssessmentEntity, ExtraUrgency) -> Unit,
    onDeleteAssessment: (ExtraAssessmentEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val currency = state.settings.currencySymbol
    val semantic = LocalSyndicColors.current
    var filterUrgency by remember { mutableStateOf<ExtraUrgency?>(null) }
    var expandedId by remember { mutableStateOf<String?>(state.extraSummaries.firstOrNull()?.assessment?.syncId) }

    val visibleList = remember(state.extraSummaries, filterUrgency) {
        if (filterUrgency == null) state.extraSummaries
        else state.extraSummaries.filter { it.assessment.urgency == filterUrgency?.name }
    }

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
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Hors mensualités",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Urgences, citernes d'eau, réparations & cotisations spéciales",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Carte héro Terracotta / Ambre pour distinguer immédiatement des mensualités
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
                                Brush.linearGradient(
                                    listOf(Color(0xFF7C3210), Color(0xFFC86D3B))
                                )
                            )
                            .padding(20.dp)
                    ) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "FONDS SPÉCIAUX COLLECTÉS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.82f)
                                )
                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = Color.White.copy(alpha = 0.2f)
                                ) {
                                    Text(
                                        text = "${state.activeExtrasCount} en cours",
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = Formatters.money(state.totalExtrasCollected, currency),
                                style = MonoAmountStyle.copy(fontSize = 30.sp),
                                color = Color.White
                            )
                            Text(
                                text = "sur ${Formatters.money(state.totalExtrasExpected, currency)} attendus",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.86f)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            val globalProgress = if (state.totalExtrasExpected > 0) {
                                (state.totalExtrasCollected / state.totalExtrasExpected).toFloat().coerceIn(0f, 1f)
                            } else 0f
                            LinearProgressIndicator(
                                progress = { globalProgress },
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(99.dp)),
                                color = Color(0xFFFFE4C4),
                                trackColor = Color.White.copy(alpha = 0.24f),
                                strokeCap = StrokeCap.Round
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Reste à réunir : ${Formatters.money(state.totalExtrasRemaining, currency)}",
                                    style = MonoBadgeStyle,
                                    color = Color.White
                                )
                                Text(
                                    text = "${(globalProgress * 100).toInt()} %",
                                    style = MonoBadgeStyle,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            // Filtres par statut
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = filterUrgency == null,
                        onClick = { filterUrgency = null },
                        label = { Text("Toutes (${state.extraSummaries.size})") }
                    )
                    ExtraUrgency.entries.forEach { u ->
                        val count = state.extraSummaries.count { it.assessment.urgency == u.name }
                        FilterChip(
                            selected = filterUrgency == u,
                            onClick = { filterUrgency = u },
                            label = { Text("${u.labelFr} ($count)") },
                            modifier = Modifier.testTag("extra_filter_${u.name.lowercase()}")
                        )
                    }
                }
            }

            if (visibleList.isEmpty()) {
                item {
                    SyndicCard(modifier = Modifier.fillMaxWidth()) {
                        EmptyStateView(
                            icon = Icons.Rounded.VolunteerActivism,
                            title = "Aucune collecte spéciale",
                            subtitle = "Créez une dépense d'urgence (citerne d'eau, réparation, toiture…) pour répartir et suivre les cotisations des voisins."
                        )
                    }
                }
            } else {
                items(visibleList, key = { it.assessment.syncId }) { summary ->
                    val isExpanded = expandedId == summary.assessment.syncId
                    val invoiceAttachCount = state.attachments.count {
                        !it.isDeleted && it.ownerType == "LEDGER" && it.ownerSyncId == "exp-ext-${summary.assessment.syncId}"
                    }
                    ExtraAssessmentCard(
                        summary = summary,
                        currency = currency,
                        expanded = isExpanded,
                        invoiceAttachmentsCount = invoiceAttachCount,
                        onToggleExpand = {
                            expandedId = if (isExpanded) null else summary.assessment.syncId
                        },
                        onEdit = { onEditAssessment(summary.assessment) },
                        onRecordContribution = { p -> onRecordContribution(summary.assessment, p) },
                        onEditContribution = { p, c -> onEditContribution(summary.assessment, p, c) },
                        onSendSmsReminder = { p -> onSendSmsReminder(summary.assessment, p) },
                        onRecordInvoice = { onRecordInvoice(summary.assessment) },
                        onToggleUrgency = { u -> onToggleUrgency(summary.assessment, u) },
                        onDelete = { onDeleteAssessment(summary.assessment) }
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = onAddAssessment,
            containerColor = MaterialTheme.colorScheme.secondary,
            contentColor = MaterialTheme.colorScheme.onSecondary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp)
                .testTag("add_extra_fab")
        ) {
            Row(modifier = Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Add, contentDescription = "Nouvelle collecte")
                Spacer(modifier = Modifier.width(6.dp))
                Text("Nouvelle collecte", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun ExtraAssessmentCard(
    summary: ExtraAssessmentSummary,
    currency: String,
    expanded: Boolean,
    invoiceAttachmentsCount: Int,
    onToggleExpand: () -> Unit,
    onEdit: () -> Unit,
    onRecordContribution: (ExtraParticipantSummary) -> Unit,
    onEditContribution: (ExtraParticipantSummary, ExtraContributionEntity) -> Unit,
    onSendSmsReminder: (ExtraParticipantSummary) -> Unit,
    onRecordInvoice: () -> Unit,
    onToggleUrgency: (ExtraUrgency) -> Unit,
    onDelete: () -> Unit
) {
    val semantic = LocalSyndicColors.current
    val a = summary.assessment
    val cat = ExtraCategory.fromName(a.category)
    val urgency = ExtraUrgency.fromName(a.urgency)
    val (uFg, uBg) = when (urgency) {
        ExtraUrgency.URGENT -> semantic.overdue to semantic.overdueContainer
        ExtraUrgency.PLANIFIE -> semantic.partial to semantic.partialContainer
        ExtraUrgency.CLOTURE -> semantic.paid to semantic.paidContainer
    }

    SyndicCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().clickable(onClick = onToggleExpand),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(cat.emoji, fontSize = 22.sp)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CompactTag(text = urgency.labelFr, containerColor = uBg, contentColor = uFg)
                        CompactTag(
                            text = if (a.targetScope == "TOUS") "Tous les blocs" else a.targetScope,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = a.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = Formatters.dateShort(a.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (a.description.isNotBlank()) {
                        Text(
                            text = a.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = if (expanded) 4 else 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Réduire" else "Détails",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Barre de progression de la collecte
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${Formatters.money(summary.collectedAmount, currency)} / ${Formatters.money(summary.expectedTotal, currency)}",
                    style = MonoAmountStyle.copy(fontSize = 15.sp),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${(summary.progress * 100).toInt()} % · ${summary.paidCount}/${summary.participants.size} payés",
                    style = MonoBadgeStyle,
                    color = if (summary.progress >= 0.99f) semantic.paid else MaterialTheme.colorScheme.secondary
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { summary.progress },
                modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(99.dp)),
                color = if (summary.progress >= 0.99f) semantic.paid else MaterialTheme.colorScheme.secondary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                strokeCap = StrokeCap.Round
            )
            Spacer(modifier = Modifier.height(8.dp))

            // Pastilles colorées rapides des voisins participants
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Part : ${Formatters.money(a.perResidentAmount, currency)}",
                    style = MonoBadgeStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                summary.participants.forEach { p ->
                    val dotColor = parseNeighborColor(p.resident.colorTagHex)
                    val bg = when (p.status) {
                        MonthStatus.PAYE -> semantic.paidContainer
                        MonthStatus.PARTIEL -> semantic.partialContainer
                        MonthStatus.IMPAYE -> semantic.overdueContainer
                    }
                    val fg = when (p.status) {
                        MonthStatus.PAYE -> semantic.paid
                        MonthStatus.PARTIEL -> semantic.partial
                        MonthStatus.IMPAYE -> semantic.overdue
                    }
                    Surface(color = bg, shape = RoundedCornerShape(99.dp)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(dotColor))
                            Text(
                                text = p.resident.apartmentNumber,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = fg
                            )
                        }
                    }
                }
            }

            // Détail extensible des participants & actions
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column(modifier = Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider()

                    // Actions sur la collecte
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!a.expenseRecordedInLedger) {
                            OutlinedButton(
                                onClick = onRecordInvoice,
                                modifier = Modifier.testTag("extra_invoice_button_${a.syncId}"),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Facture fournisseur", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                            }
                        } else {
                            FilledTonalButton(
                                onClick = onRecordInvoice,
                                modifier = Modifier.testTag("extra_invoice_view_${a.syncId}"),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (invoiceAttachmentsCount > 0) "Facture · 📎 $invoiceAttachmentsCount" else "✓ Facture",
                                    maxLines = 1,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                        if (urgency != ExtraUrgency.CLOTURE) {
                            FilledTonalButton(
                                onClick = { onToggleUrgency(ExtraUrgency.CLOTURE) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Clôturer", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_extra_${a.syncId}")) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Modifier cette collecte", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_extra_${a.syncId}")) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Supprimer cette collecte", tint = MaterialTheme.colorScheme.error)
                        }
                    }

                    // Liste individuelle des voisins concernés
                    summary.participants.forEach { participant ->
                        val color = parseNeighborColor(participant.resident.colorTagHex)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(color),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = Formatters.initials(participant.resident.fullName),
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${participant.resident.apartmentNumber} · ${participant.resident.fullName}",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${Formatters.money(participant.paidAmount, currency)} / ${Formatters.money(participant.expectedShare, currency)}",
                                            style = MonoBadgeStyle.copy(fontSize = 10.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (participant.status == MonthStatus.PAYE) {
                                        StatusPill(status = MonthStatus.PAYE)
                                    } else {
                                        IconButton(
                                            onClick = { onSendSmsReminder(participant) },
                                            modifier = Modifier.testTag("extra_sms_${participant.resident.apartmentNumber.lowercase()}")
                                        ) {
                                            Icon(
                                                Icons.Rounded.Sms,
                                                contentDescription = "Rappel SMS",
                                                modifier = Modifier.size(18.dp),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Button(
                                            onClick = { onRecordContribution(participant) },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier.testTag("extra_pay_${participant.resident.apartmentNumber.lowercase()}")
                                        ) {
                                            Icon(Icons.Rounded.AddCard, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Payer", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                                if (participant.contributions.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState())
                                            .padding(start = 10.dp, end = 10.dp, bottom = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        participant.contributions.forEach { contrib ->
                                            FilterChip(
                                                selected = false,
                                                onClick = { onEditContribution(participant, contrib) },
                                                leadingIcon = {
                                                    Icon(
                                                        Icons.Rounded.Edit,
                                                        contentDescription = "Modifier la date du versement",
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                },
                                                label = {
                                                    Text(
                                                        "${Formatters.dateShort(contrib.paymentDate)} · ${Formatters.money(contrib.amountPaid, currency)}",
                                                        style = MaterialTheme.typography.labelSmall
                                                    )
                                                }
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
