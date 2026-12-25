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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import com.example.data.model.PaymentEntity
import com.example.data.model.PaymentMethod
import com.example.data.model.ResidentType
import com.example.data.model.UserRole
import com.example.data.repository.ResidentMonthSummary
import com.example.ui.components.CompactTag
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SectionHeader
import com.example.ui.components.SyndicCard
import com.example.ui.theme.LocalSyndicColors
import com.example.ui.theme.MonoAmountStyle
import com.example.ui.theme.MonoBadgeStyle
import com.example.util.Formatters
import com.example.util.MonthUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResidentDetailScreen(
    summary: ResidentMonthSummary,
    payments: List<PaymentEntity>,
    currency: String,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onRecordPaymentForMonth: (String, Double) -> Unit,
    onDeletePayment: (PaymentEntity) -> Unit,
    onCall: () -> Unit,
    onSendSms: () -> Unit,
    onSendNotification: () -> Unit
) {
    val semantic = LocalSyndicColors.current
    val r = summary.resident
    val currentMonth = MonthUtils.currentMonthKey()
    val recentMonths = (5 downTo 0).map { MonthUtils.offsetMonth(currentMonth, -it) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Fiche · Apt. ${r.apartmentNumber}",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Retour")
                    }
                },
                actions = {
                    IconButton(onClick = onEdit, modifier = Modifier.testTag("detail_edit_button")) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Modifier le voisin")
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.testTag("detail_delete_button")) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Supprimer le voisin")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Carte d'identité personnelle du voisin
            item {
                SyndicCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(60.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = Formatters.initials(r.fullName),
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = r.fullName,
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${r.building} · Étage ${r.floor} · Appt. ${r.apartmentNumber}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    CompactTag(
                                        text = ResidentType.fromName(r.residentType).labelFr,
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    CompactTag(
                                        text = "${Formatters.money(r.monthlyFee, currency)} / mois",
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        monospace = true
                                    )
                                }
                            }
                        }

                        if (r.phone.isNotBlank() || r.email.isNotBlank() || r.notes.isNotBlank()) {
                            Spacer(modifier = Modifier.height(14.dp))
                            if (r.phone.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Call,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(r.phone, style = MaterialTheme.typography.bodySmall)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                            if (r.email.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Email,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(r.email, style = MaterialTheme.typography.bodySmall)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                            Text(
                                text = "Entrée : ${r.moveInDate}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (r.notes.isNotBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = r.notes,
                                        modifier = Modifier.padding(10.dp),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    val targetMonth = summary.unpaidMonths.firstOrNull() ?: currentMonth
                                    val paid = payments.filter { it.periodMonth == targetMonth }.sumOf { it.amountPaid }
                                    onRecordPaymentForMonth(targetMonth, (r.monthlyFee - paid).coerceAtLeast(r.monthlyFee))
                                },
                                modifier = Modifier.weight(1f).testTag("detail_record_payment_button")
                            ) {
                                Icon(Icons.Rounded.AddCard, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Encaisser")
                            }
                            FilledTonalButton(
                                onClick = onCall,
                                modifier = Modifier.testTag("detail_call_button")
                            ) {
                                Icon(Icons.Rounded.Call, contentDescription = "Appeler", modifier = Modifier.size(18.dp))
                            }
                            FilledTonalButton(
                                onClick = onSendSms,
                                modifier = Modifier.testTag("detail_sms_button")
                            ) {
                                Icon(Icons.Rounded.Sms, contentDescription = "Rappel SMS", modifier = Modifier.size(18.dp))
                            }
                            FilledTonalButton(
                                onClick = onSendNotification,
                                modifier = Modifier.testTag("detail_notif_button")
                            ) {
                                Icon(Icons.Rounded.NotificationsActive, contentDescription = "Notification rappel", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // Résumé financier du voisin
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SyndicCard(modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Total versé", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                Formatters.money(summary.totalPaidAllTime, currency),
                                style = MonoAmountStyle.copy(fontSize = 18.sp),
                                color = semantic.paid
                            )
                        }
                    }
                    SyndicCard(modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Reste impayé", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                Formatters.money(summary.totalArrears, currency),
                                style = MonoAmountStyle.copy(fontSize = 18.sp),
                                color = if (summary.totalArrears > 0.01) semantic.overdue else semantic.paid
                            )
                            Text(
                                "${summary.unpaidMonths.size} mois en retard",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Grille des 6 derniers mois
            item {
                SectionHeader(title = "Suivi des mensualités (6 mois)")
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    recentMonths.chunked(3).forEach { rowMonths ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowMonths.forEach { mk ->
                                val paid = payments.filter { it.periodMonth == mk }.sumOf { it.amountPaid }
                                val status = when {
                                    paid >= r.monthlyFee - 0.01 && r.monthlyFee > 0 -> MonthStatus.PAYE
                                    paid > 0.01 -> MonthStatus.PARTIEL
                                    else -> MonthStatus.IMPAYE
                                }
                                val (fg, bg) = when (status) {
                                    MonthStatus.PAYE -> semantic.paid to semantic.paidContainer
                                    MonthStatus.PARTIEL -> semantic.partial to semantic.partialContainer
                                    MonthStatus.IMPAYE -> semantic.overdue to semantic.overdueContainer
                                }
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            if (status != MonthStatus.PAYE) {
                                                onRecordPaymentForMonth(mk, (r.monthlyFee - paid).coerceAtLeast(1.0))
                                            }
                                        },
                                    shape = RoundedCornerShape(14.dp),
                                    color = bg
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = MonthUtils.formatMonthShort(mk),
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = fg
                                        )
                                        Text(
                                            text = status.labelFr,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = fg
                                        )
                                        Text(
                                            text = Formatters.money(paid, currency),
                                            style = MonoBadgeStyle.copy(fontSize = 10.sp),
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

            // Historique des reçus
            item {
                Spacer(modifier = Modifier.height(6.dp))
                SectionHeader(title = "Historique des reçus (${payments.size})")
            }

            if (payments.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Rounded.ReceiptLong,
                        title = "Aucun paiement enregistré",
                        subtitle = "Appuyez sur Encaisser ou sur un mois pour enregistrer un versement."
                    )
                }
            } else {
                items(payments, key = { it.syncId }) { payment ->
                    SyndicCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = MonthUtils.formatMonthLabel(payment.periodMonth),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${PaymentMethod.fromName(payment.method).labelFr} · ${Formatters.dateShort(payment.paymentDate)} · ${UserRole.fromName(payment.collectedByRole).shortLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    CompactTag(
                                        text = payment.receiptRef,
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        monospace = true
                                    )
                                    if (payment.isPendingSync) {
                                        CompactTag(
                                            text = "En att. sync",
                                            containerColor = semantic.syncContainer,
                                            contentColor = semantic.sync
                                        )
                                    }
                                }
                            }
                            Text(
                                text = Formatters.money(payment.amountPaid, currency),
                                style = MonoAmountStyle.copy(fontSize = 15.sp),
                                color = semantic.paid
                            )
                            IconButton(
                                onClick = { onDeletePayment(payment) },
                                modifier = Modifier.testTag("delete_payment_${payment.syncId}")
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Annuler ce paiement",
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
