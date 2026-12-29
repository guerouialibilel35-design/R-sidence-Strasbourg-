package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AttachmentEntity
import com.example.data.model.MonthStatus
import com.example.data.model.PaymentEntity
import com.example.data.model.PaymentMethod
import com.example.data.model.ResidentColorPalette
import com.example.data.model.ResidentType
import com.example.data.model.UserRole
import com.example.data.model.hasTenant
import com.example.data.model.occupantName
import com.example.data.repository.ResidentMonthSummary
import com.example.ui.components.AnnualYearProgressStrip
import com.example.ui.components.AttachmentThumbnailStrip
import com.example.ui.components.CompactTag
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SectionHeader
import com.example.ui.components.SyndicCard
import com.example.ui.components.parseNeighborColor
import com.example.ui.theme.LocalSyndicColors
import com.example.ui.theme.MonoAmountStyle
import com.example.ui.theme.MonoBadgeStyle
import com.example.util.Formatters
import com.example.util.MonthUtils
import com.example.util.TenantHistoryHelper
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResidentDetailScreen(
    summary: ResidentMonthSummary,
    payments: List<PaymentEntity>,
    attachments: List<AttachmentEntity>,
    currency: String,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onRecordPaymentForMonth: (String, Double) -> Unit,
    onEditPayment: (PaymentEntity) -> Unit = {},
    onDeletePayment: (PaymentEntity) -> Unit,
    onAddAttachments: (List<Uri>) -> Unit,
    onPreviewAttachment: (AttachmentEntity) -> Unit,
    onDeleteAttachment: (AttachmentEntity) -> Unit,
    onCall: () -> Unit,
    onSendSms: () -> Unit,
    onSendNotification: () -> Unit,
    onOpenTenantHistory: () -> Unit = {}
) {
    val semantic = LocalSyndicColors.current
    val r = summary.resident
    val tagColor = parseNeighborColor(r.colorTagHex)
    val currentMonth = MonthUtils.currentMonthKey()
    val fullYearMonths = (1..12).map { m -> String.format(Locale.US, "%04d-%02d", summary.selectedYear, m) }
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris ->
        if (uris.isNotEmpty()) onAddAttachments(uris)
    }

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
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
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
            // Carte d'identité personnelle avec code couleur du voisin
            item {
                SyndicCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(tagColor)
                                    .border(3.dp, tagColor.copy(alpha = 0.28f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = Formatters.initials(r.occupantName()),
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = r.occupantName(),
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
                                        containerColor = tagColor.copy(alpha = 0.16f),
                                        contentColor = tagColor
                                    )
                                    CompactTag(
                                        text = ResidentColorPalette.labelFor(r.colorTagHex),
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    CompactTag(
                                        text = "${Formatters.money(r.monthlyFee, currency)}/m",
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        monospace = true
                                    )
                                }
                            }
                        }

                        if (r.hasTenant() || r.phone.isNotBlank() || r.email.isNotBlank() || r.notes.isNotBlank()) {
                            Spacer(modifier = Modifier.height(14.dp))
                            if (r.hasTenant()) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                    Text(
                                        text = "Propriétaire : ${r.fullName}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                            if (r.phone.isNotBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(r.phone, style = MaterialTheme.typography.bodySmall)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                            if (r.email.isNotBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.Email, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(r.email, style = MaterialTheme.typography.bodySmall)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                            Text(
                                text = "Entrée : ${com.example.util.DateHelper.formatIsoDateFr(r.moveInDate)}",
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
                            FilledTonalButton(onClick = onCall, modifier = Modifier.testTag("detail_call_button")) {
                                Icon(Icons.Rounded.Call, contentDescription = "Appeler", modifier = Modifier.size(18.dp))
                            }
                            FilledTonalButton(onClick = onSendSms, modifier = Modifier.testTag("detail_sms_button")) {
                                Icon(Icons.Rounded.Sms, contentDescription = "Rappel SMS", modifier = Modifier.size(18.dp))
                            }
                            FilledTonalButton(onClick = onSendNotification, modifier = Modifier.testTag("detail_notif_button")) {
                                Icon(Icons.Rounded.NotificationsActive, contentDescription = "Notification rappel", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // Pièces jointes & photos (CNI, bail, justificatifs...)
            item {
                SyndicCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Pièces jointes & photos (${attachments.size})",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "Pièce d'identité, contrat de bail, état des lieux…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            FilledTonalButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.testTag("detail_add_photo_button")
                            ) {
                                Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Ajouter")
                            }
                        }
                        if (attachments.isEmpty()) {
                            Text(
                                text = "Aucune photo ajoutée pour ce voisin.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            AttachmentThumbnailStrip(
                                existingAttachments = attachments,
                                onPreviewExisting = onPreviewAttachment,
                                onRemoveExisting = onDeleteAttachment
                            )
                        }
                    }
                }
            }

            // Carte de progression annuelle sur 12 mois
            item {
                SyndicCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    "Bilan annuel ${summary.selectedYear}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    "${Formatters.money(summary.yearPaidAmount, currency)} / ${Formatters.money(summary.yearExpectedAmount, currency)}",
                                    style = MonoBadgeStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "${(summary.yearProgress * 100).toInt()} %",
                                style = MonoAmountStyle.copy(fontSize = 22.sp),
                                color = if (summary.yearProgress >= 0.99f) semantic.paid else tagColor
                            )
                        }
                        LinearProgressIndicator(
                            progress = { summary.yearProgress },
                            modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(99.dp)),
                            color = tagColor,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            strokeCap = StrokeCap.Round
                        )
                        AnnualYearProgressStrip(
                            year = summary.selectedYear,
                            monthsStatuses = summary.yearMonthsStatuses,
                            paidMonthsCount = summary.yearPaidMonthsCount,
                            yearProgress = summary.yearProgress,
                            showMonthInitials = true
                        )
                    }
                }
            }

            // Résumé financier rapide
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SyndicCard(modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Total versé", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(Formatters.money(summary.totalPaidAllTime, currency), style = MonoAmountStyle.copy(fontSize = 18.sp), color = semantic.paid)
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
                            Text("${summary.unpaidMonths.size} mois en retard", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // Chronologie des occupants / locataires sur l'année
            item {
                val timeline = TenantHistoryHelper.buildResidentYearTimeline(
                    year = summary.selectedYear,
                    resident = r,
                    residentPayments = payments
                )
                SyndicCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Historique des occupants (${summary.selectedYear})",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            TextButton(
                                onClick = onOpenTenantHistory,
                                modifier = Modifier.testTag("detail_open_tenant_history_button")
                            ) {
                                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Tout voir")
                            }
                        }
                        if (timeline.isEmpty()) {
                            Text(
                                text = "Aucun paiement enregistré sur ${summary.selectedYear}. Les noms des occupants s'afficheront ici automatiquement.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            timeline.forEach { seg ->
                                Surface(
                                    color = if (seg.isFormerOccupant) semantic.partialContainer.copy(alpha = 0.65f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = seg.formatPeriodRange(),
                                                    style = MonoBadgeStyle.copy(fontWeight = FontWeight.Bold),
                                                    color = if (seg.isFormerOccupant) semantic.partial else MaterialTheme.colorScheme.primary
                                                )
                                                if (seg.isFormerOccupant) {
                                                    CompactTag(
                                                        text = "Ancien occupant",
                                                        containerColor = semantic.partialContainer,
                                                        contentColor = semantic.partial
                                                    )
                                                }
                                            }
                                            Text(
                                                text = seg.payerName,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = Formatters.money(seg.totalPaid, currency),
                                                style = MonoBadgeStyle.copy(fontWeight = FontWeight.Bold),
                                                color = semantic.paid
                                            )
                                            Text(
                                                text = "${seg.monthsCount} mois",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Grille complète 12 mois (Janv. -> Déc.)
            item {
                SectionHeader(title = "Calendrier ${summary.selectedYear} (12 mois)")
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    fullYearMonths.chunked(3).forEach { rowMonths ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rowMonths.forEach { mk ->
                                val monthPayments = payments.filter { it.periodMonth == mk }
                                val paid = monthPayments.sumOf { it.amountPaid }
                                val payersText = monthPayments
                                    .map { it.payerName.trim().ifBlank { r.occupantName() } }
                                    .distinct()
                                    .joinToString(", ")
                                val isFuture = mk > currentMonth
                                val status = when {
                                    paid >= r.monthlyFee - 0.01 && r.monthlyFee > 0 -> MonthStatus.PAYE
                                    paid > 0.01 -> MonthStatus.PARTIEL
                                    else -> MonthStatus.IMPAYE
                                }
                                val (fg, bg) = when {
                                    status == MonthStatus.PAYE -> semantic.paid to semantic.paidContainer
                                    status == MonthStatus.PARTIEL -> semantic.partial to semantic.partialContainer
                                    isFuture -> MaterialTheme.colorScheme.onSurfaceVariant to MaterialTheme.colorScheme.surfaceVariant
                                    else -> semantic.overdue to semantic.overdueContainer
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
                                        modifier = Modifier.padding(10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = MonthUtils.formatMonthShort(mk),
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = fg
                                        )
                                        Text(
                                            text = if (isFuture && status == MonthStatus.IMPAYE) "À venir" else status.labelFr,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = fg
                                        )
                                        Text(
                                            text = Formatters.money(paid, currency),
                                            style = MonoBadgeStyle.copy(fontSize = 10.sp),
                                            color = fg,
                                            maxLines = 1
                                        )
                                        if (paid > 0.01 && payersText.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = payersText,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Medium),
                                                color = fg.copy(alpha = 0.88f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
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
                    val payerDisplay = payment.payerName.trim().ifBlank { r.occupantName() }
                    val isFormerOccupant = payment.payerName.isNotBlank() &&
                        !payerDisplay.equals(r.occupantName().trim(), ignoreCase = true) &&
                        !payerDisplay.equals(r.fullName.trim(), ignoreCase = true)
                    SyndicCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onEditPayment(payment) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = MonthUtils.formatMonthLabel(payment.periodMonth),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "Payé par : $payerDisplay",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (isFormerOccupant) semantic.partial else MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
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
                                    if (isFormerOccupant) {
                                        CompactTag(
                                            text = "Ancien occupant",
                                            containerColor = semantic.partialContainer,
                                            contentColor = semantic.partial
                                        )
                                    }
                                    if (payment.isPendingSync) {
                                        CompactTag(
                                            text = "En att. sync",
                                            containerColor = semantic.syncContainer,
                                            contentColor = semantic.sync
                                        )
                                    }
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = Formatters.money(payment.amountPaid, currency),
                                    style = MonoAmountStyle.copy(fontSize = 15.sp),
                                    color = semantic.paid
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onEditPayment(payment) },
                                        modifier = Modifier.testTag("edit_payment_${payment.syncId}")
                                    ) {
                                        Icon(
                                            Icons.Rounded.Edit,
                                            contentDescription = "Modifier la date et le paiement",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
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
    }
}
