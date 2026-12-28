package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.SyndicUiState
import com.example.util.AccountingReportExporter
import com.example.util.Formatters
import com.example.util.GeneratedReport
import com.example.util.ReportChartType
import com.example.util.ReportCriteria
import com.example.util.ReportDetailMode
import com.example.util.ReportFormat
import com.example.util.ReportGrouping
import com.example.util.ReportOptions
import com.example.util.ReportOrientation
import com.example.util.ReportPaymentsDisplayMode
import com.example.util.ReportPeriodPreset
import com.example.util.ReportTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AccountingExportDialog(
    state: SyndicUiState,
    onUploadOnline: (GeneratedReport, (Boolean, String) -> Unit) -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dateFmt = remember { SimpleDateFormat("dd/MM/yyyy", Locale.FRENCH) }
    val currency = state.settings.currencySymbol

    var selectedPreset by remember { mutableStateOf(ReportPeriodPreset.ONE_MONTH) }
    var customStartMs by remember {
        mutableStateOf(AccountingReportExporter.computeDateRange(ReportPeriodPreset.ONE_MONTH).startMs)
    }
    var customEndMs by remember { mutableStateOf(System.currentTimeMillis()) }
    var pickingStartDate by remember { mutableStateOf(false) }
    var pickingEndDate by remember { mutableStateOf(false) }

    var criteria by remember { mutableStateOf(ReportCriteria()) }
    var options by remember { mutableStateOf(ReportOptions()) }
    var selectedFormat by remember { mutableStateOf(ReportFormat.PDF) }
    var autoUploadOnline by remember { mutableStateOf(state.isCloudSignedIn) }

    var isGenerating by remember { mutableStateOf(false) }
    var isUploading by remember { mutableStateOf(false) }
    var lastReport by remember { mutableStateOf<GeneratedReport?>(null) }
    var pendingSaveReport by remember { mutableStateOf<GeneratedReport?>(null) }
    var savedReports by remember { mutableStateOf(AccountingReportExporter.listSavedReports(context)) }

    val saveDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { destUri ->
        val target = pendingSaveReport
        pendingSaveReport = null
        if (destUri != null && target != null) {
            AccountingReportExporter.copyReportToUri(context, target, destUri)
                .onSuccess { onShowMessage("Rapport enregistré : ${target.fileName}") }
                .onFailure { err -> onShowMessage(err.localizedMessage ?: "Échec de l'enregistrement.") }
        }
    }

    val activeRange = remember(selectedPreset, customStartMs, customEndMs) {
        AccountingReportExporter.computeDateRange(selectedPreset, customStartMs, customEndMs)
    }
    val previewDataset = remember(
        state.ledgerEntries, state.payments, state.extraSummaries, state.arrearsSummaries,
        activeRange, criteria, options
    ) {
        AccountingReportExporter.buildDataset(state, activeRange, criteria, options)
    }

    fun refreshSavedList() {
        savedReports = AccountingReportExporter.listSavedReports(context)
    }

    fun triggerUpload(report: GeneratedReport) {
        if (!state.isCloudSignedIn) {
            onShowMessage("Connectez-vous d'abord avec Google dans l'onglet Sync.")
            return
        }
        isUploading = true
        onUploadOnline(report) { success, _ ->
            isUploading = false
            if (success) {
                if (lastReport?.fileName == report.fileName) {
                    lastReport = lastReport?.copy(uploadedOnline = true)
                }
                refreshSavedList()
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 780.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // En-tête
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Exporter la comptabilité",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Personnalisez la période, le niveau de détail, les rubriques et la mise en forme.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // 1. Période
                ExportSectionLabel("1. Période")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ReportPeriodPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = selectedPreset == preset,
                            onClick = { selectedPreset = preset },
                            label = { Text(preset.labelFr) },
                            modifier = Modifier.testTag("export_period_${preset.name.lowercase()}")
                        )
                    }
                }

                if (selectedPreset == ReportPeriodPreset.CUSTOM) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { pickingStartDate = true },
                            modifier = Modifier.weight(1f).testTag("export_date_start")
                        ) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(dateFmt.format(Date(customStartMs)), maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { pickingEndDate = true },
                            modifier = Modifier.weight(1f).testTag("export_date_end")
                        ) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(dateFmt.format(Date(customEndMs)), maxLines = 1)
                        }
                    }
                }

                // 2. Niveau de détail & regroupement
                HorizontalDivider()
                ExportSectionLabel("2. Niveau de détail & regroupement")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ReportDetailMode.entries.forEach { mode ->
                        FilterChip(
                            selected = options.detailMode == mode,
                            onClick = { options = options.copy(detailMode = mode) },
                            leadingIcon = if (mode == ReportDetailMode.SUMMARY_BY_GROUP) {
                                { Icon(Icons.Rounded.VisibilityOff, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            label = { Text(mode.labelFr) },
                            modifier = Modifier.testTag("export_detail_${mode.name.lowercase()}")
                        )
                    }
                }
                Text(
                    text = options.detailMode.descriptionFr,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (options.hideNames) {
                    Text(
                        text = "Regrouper les données par :",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ReportGrouping.entries.forEach { grp ->
                            FilterChip(
                                selected = options.grouping == grp,
                                onClick = { options = options.copy(grouping = grp) },
                                label = { Text(grp.labelFr) },
                                modifier = Modifier.testTag("export_group_${grp.name.lowercase()}")
                            )
                        }
                    }
                } else {
                    Text(
                        text = "Affichage des paiements mensualités :",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ReportPaymentsDisplayMode.entries.forEach { pm ->
                            FilterChip(
                                selected = options.paymentsDisplayMode == pm,
                                onClick = { options = options.copy(paymentsDisplayMode = pm) },
                                leadingIcon = {
                                    Icon(
                                        if (pm == ReportPaymentsDisplayMode.GROUPED_BY_PAYER) Icons.Rounded.Layers
                                        else Icons.Rounded.FormatListBulleted,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(pm.labelFr) },
                                modifier = Modifier.testTag("export_payments_mode_${pm.name.lowercase()}")
                            )
                        }
                    }
                    Text(
                        text = options.paymentsDisplayMode.descriptionFr,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // 3. Contenu (séparation mensualités / extras / autres)
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ExportSectionLabel("3. Rubriques à inclure")
                    TextButton(
                        onClick = {
                            criteria = if (criteria.allSelected()) {
                                ReportCriteria(
                                    includeSummary = false, includeMonthlyIncome = false,
                                    includeExtraIncome = false, includeOtherIncome = false,
                                    includeExpenses = false, includeExtras = false,
                                    includePayments = false, includeArrears = false
                                )
                            } else ReportCriteria()
                        }
                    ) {
                        Text(if (criteria.allSelected()) "Tout décocher" else "Tout cocher")
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    CriteriaCheckRow("Synthèse financière (KPI & totaux)", criteria.includeSummary) {
                        criteria = criteria.copy(includeSummary = it)
                    }
                    CriteriaCheckRow(
                        "Recettes mensualités (${previewDataset.monthlyIncomeEntries.size} · ${Formatters.money(previewDataset.totalMonthlyIncome, currency)})",
                        criteria.includeMonthlyIncome
                    ) { criteria = criteria.copy(includeMonthlyIncome = it) }
                    CriteriaCheckRow(
                        "Recettes extras (${previewDataset.extraIncomeEntries.size} · ${Formatters.money(previewDataset.totalExtraIncome, currency)})",
                        criteria.includeExtraIncome
                    ) { criteria = criteria.copy(includeExtraIncome = it) }
                    CriteriaCheckRow(
                        "Autres recettes (${previewDataset.otherIncomeEntries.size} · ${Formatters.money(previewDataset.totalOtherIncome, currency)})",
                        criteria.includeOtherIncome
                    ) { criteria = criteria.copy(includeOtherIncome = it) }
                    CriteriaCheckRow(
                        "Dépenses (${previewDataset.expenseEntries.size} · ${Formatters.money(previewDataset.totalExpense, currency)})",
                        criteria.includeExpenses
                    ) { criteria = criteria.copy(includeExpenses = it) }
                    CriteriaCheckRow(
                        when {
                            options.hideNames -> "Paiements mensualités (regroupés sans noms)"
                            options.groupPaymentsByPayer -> "Paiements regroupés par locataire (${previewDataset.groupedByPayerPayments.size} ligne(s))"
                            else -> "Détail des paiements par voisin (${previewDataset.payments.size})"
                        },
                        criteria.includePayments
                    ) { criteria = criteria.copy(includePayments = it) }
                    CriteriaCheckRow(
                        "État des collectes extras (${previewDataset.extras.size})",
                        criteria.includeExtras
                    ) { criteria = criteria.copy(includeExtras = it) }
                    CriteriaCheckRow(
                        if (options.hideNames) "Impayés cumulés (sans noms)" else "Impayés en cours (${previewDataset.arrears.size})",
                        criteria.includeArrears
                    ) { criteria = criteria.copy(includeArrears = it) }
                }

                // 4. Format & forme du rapport
                HorizontalDivider()
                ExportSectionLabel("4. Format & mise en forme")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ReportFormat.entries.forEach { format ->
                        val icon = when (format) {
                            ReportFormat.PDF -> Icons.Rounded.PictureAsPdf
                            ReportFormat.EXCEL -> Icons.Rounded.TableChart
                            ReportFormat.CSV -> Icons.Rounded.Description
                        }
                        FilterChip(
                            selected = selectedFormat == format,
                            onClick = { selectedFormat = format },
                            leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(format.labelFr, maxLines = 1) },
                            modifier = Modifier.testTag("export_format_${format.name.lowercase()}")
                        )
                    }
                }

                OutlinedTextField(
                    value = options.customSubtitle,
                    onValueChange = { options = options.copy(customSubtitle = it.take(80)) },
                    label = { Text("Objet / sous-titre (optionnel)") },
                    placeholder = { Text("Ex : Assemblée Générale 2026") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("export_custom_subtitle")
                )

                if (selectedFormat == ReportFormat.PDF) {
                    Text(
                        text = "Orientation PDF",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReportOrientation.entries.forEach { ori ->
                            FilterChip(
                                selected = options.orientation == ori,
                                onClick = { options = options.copy(orientation = ori) },
                                label = { Text(ori.labelFr) },
                                modifier = Modifier.testTag("export_orientation_${ori.name.lowercase()}")
                            )
                        }
                    }
                }

                if (selectedFormat != ReportFormat.CSV) {
                    Text(
                        text = "Style visuel",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ReportTheme.entries.forEach { theme ->
                            FilterChip(
                                selected = options.theme == theme,
                                onClick = { options = options.copy(theme = theme) },
                                label = { Text(theme.labelFr) },
                                modifier = Modifier.testTag("export_theme_${theme.name.lowercase()}")
                            )
                        }
                    }
                }

                // Graphiques personnalisables pour le PDF
                if (selectedFormat == ReportFormat.PDF) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Graphiques du résumé (${options.selectedCharts.size}/${ReportChartType.entries.size})",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        TextButton(
                            onClick = {
                                val next = if (options.selectedCharts.size == ReportChartType.entries.size) {
                                    emptySet()
                                } else ReportChartType.entries.toSet()
                                options = options.copy(
                                    selectedCharts = next,
                                    includePdfCharts = next.isNotEmpty()
                                )
                            }
                        ) {
                            Text(if (options.selectedCharts.size == ReportChartType.entries.size) "Aucun" else "Tous")
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ReportChartType.entries.forEach { chart ->
                            val selected = chart in options.selectedCharts
                            val icon = when (chart) {
                                ReportChartType.MONTHLY_BARS -> Icons.Rounded.BarChart
                                ReportChartType.CASHFLOW_CURVE -> Icons.Rounded.ShowChart
                                ReportChartType.INCOME_DONUT -> Icons.Rounded.DonutLarge
                                ReportChartType.EXPENSE_BARS -> Icons.Rounded.BarChart
                            }
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    val next = if (selected) options.selectedCharts - chart else options.selectedCharts + chart
                                    options = options.copy(
                                        selectedCharts = next,
                                        includePdfCharts = next.isNotEmpty()
                                    )
                                },
                                leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text(chart.labelFr) },
                                modifier = Modifier.testTag("export_chart_${chart.name.lowercase()}")
                            )
                        }
                    }
                }

                // Options avancées de présentation
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    CriteriaCheckRow("Tableau de ventilation par bloc", options.includeBlockBreakdown) {
                        options = options.copy(includeBlockBreakdown = it)
                    }
                    if (selectedFormat == ReportFormat.PDF) {
                        CriteriaCheckRow("Zone de signatures en bas du rapport", options.includeSignatures) {
                            options = options.copy(includeSignatures = it)
                        }
                    }
                    if (!options.hideNames) {
                        CriteriaCheckRow("Inclure les numéros de reçus & références", options.includeReceiptRefs) {
                            options = options.copy(includeReceiptRefs = it)
                        }
                        if (!options.groupPaymentsByPayer) {
                            CriteriaCheckRow("Inclure les notes & descriptions", options.includeNotes) {
                                options = options.copy(includeNotes = it)
                            }
                        }
                    }
                }

                // Enregistrement en ligne automatique
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Enregistrer aussi en ligne",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (state.isCloudSignedIn) {
                                "Archive sur votre compte Google (${state.cloudUserEmail ?: "connecté"})."
                            } else {
                                "Connectez Google dans Sync pour activer."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = autoUploadOnline && state.isCloudSignedIn,
                        onCheckedChange = { autoUploadOnline = it },
                        enabled = state.isCloudSignedIn,
                        modifier = Modifier.testTag("export_auto_upload_switch")
                    )
                }

                // Résumé aperçu
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                        .padding(10.dp)
                ) {
                    Text(
                        text = buildString {
                            append(activeRange.labelFr)
                            when {
                                options.hideNames -> append(" · Sans noms (${options.grouping.labelFr})")
                                options.groupPaymentsByPayer -> append(" · Paiements regroupés")
                            }
                            append("\nEntrées : ${Formatters.money(previewDataset.totalIncome, currency)}")
                            append(" · Dépenses : ${Formatters.money(previewDataset.totalExpense, currency)}")
                            append(" · Solde : ${Formatters.money(previewDataset.netBalance, currency)}")
                            if (selectedFormat == ReportFormat.PDF && options.selectedCharts.isNotEmpty()) {
                                append("\n${options.selectedCharts.size} graphique(s) inclus · ${previewDataset.monthlySeries.size} mois")
                            }
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }

                // Bouton générer
                Button(
                    onClick = {
                        if (!criteria.hasAnySelected) {
                            onShowMessage("Cochez au moins une rubrique à inclure dans le rapport.")
                            return@Button
                        }
                        isGenerating = true
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                AccountingReportExporter.exportReport(
                                    context = context,
                                    state = state,
                                    format = selectedFormat,
                                    dateRange = activeRange,
                                    criteria = criteria,
                                    options = options
                                )
                            }
                            isGenerating = false
                            result.onSuccess { report ->
                                lastReport = report
                                refreshSavedList()
                                onShowMessage("Rapport ${report.format.labelFr} généré.")
                                if (autoUploadOnline && state.isCloudSignedIn) {
                                    triggerUpload(report)
                                }
                            }.onFailure { err ->
                                onShowMessage(err.localizedMessage ?: "Erreur lors de la génération du rapport.")
                            }
                        }
                    },
                    enabled = !isGenerating && criteria.hasAnySelected,
                    modifier = Modifier.fillMaxWidth().testTag("export_generate_button")
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Génération en cours…")
                    } else {
                        Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Générer le rapport ${selectedFormat.labelFr}")
                    }
                }

                // Actions sur le rapport généré
                lastReport?.let { report ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    if (report.uploadedOnline) Icons.Rounded.CloudDone else Icons.Rounded.Description,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = report.fileName,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = buildString {
                                            append(AccountingReportExporter.formatFileSize(report.byteSize))
                                            if (report.uploadedOnline) append(" · Enregistré en ligne")
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        pendingSaveReport = report
                                        saveDocumentLauncher.launch(report.fileName)
                                    },
                                    modifier = Modifier.weight(1f).testTag("export_save_device_button")
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Enregistrer", maxLines = 1)
                                }
                                Button(
                                    onClick = {
                                        val ok = AccountingReportExporter.shareReport(context, report)
                                        if (!ok) onShowMessage("Impossible d'ouvrir le menu de partage.")
                                    },
                                    modifier = Modifier.weight(1f).testTag("export_share_button")
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Envoyer", maxLines = 1)
                                }
                            }
                            if (!report.uploadedOnline) {
                                OutlinedButton(
                                    onClick = { triggerUpload(report) },
                                    enabled = !isUploading && state.isCloudSignedIn,
                                    modifier = Modifier.fillMaxWidth().testTag("export_upload_online_button")
                                ) {
                                    if (isUploading) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Envoi en ligne…")
                                    } else {
                                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            if (state.isCloudSignedIn) "Enregistrer en ligne" else "Connexion Google requise"
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Historique des rapports enregistrés
                if (savedReports.isNotEmpty()) {
                    HorizontalDivider()
                    ExportSectionLabel("Rapports enregistrés (${savedReports.size})")
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        savedReports.take(8).forEach { r ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                                    .padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = r.fileName,
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = buildString {
                                            append("${r.format.labelFr} · ${AccountingReportExporter.formatFileSize(r.byteSize)}")
                                            if (r.uploadedOnline) append(" · En ligne")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        pendingSaveReport = r
                                        saveDocumentLauncher.launch(r.fileName)
                                    }
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = "Enregistrer", modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = {
                                        val ok = AccountingReportExporter.shareReport(context, r)
                                        if (!ok) onShowMessage("Partage impossible.")
                                    }
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = "Envoyer", modifier = Modifier.size(18.dp))
                                }
                                if (!r.uploadedOnline && state.isCloudSignedIn) {
                                    IconButton(onClick = { triggerUpload(r) }) {
                                        Icon(Icons.Rounded.CloudUpload, contentDescription = "Enregistrer en ligne", modifier = Modifier.size(18.dp))
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        AccountingReportExporter.deleteSavedReport(context, r)
                                        if (lastReport?.fileName == r.fileName) lastReport = null
                                        refreshSavedList()
                                    }
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Supprimer le rapport",
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("export_close_button")
                    ) {
                        Text("Fermer")
                    }
                }
            }
        }
    }

    if (pickingStartDate) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = customStartMs)
        DatePickerDialog(
            onDismissRequest = { pickingStartDate = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { customStartMs = it }
                        pickingStartDate = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { pickingStartDate = false }) { Text("Annuler") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (pickingEndDate) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = customEndMs)
        DatePickerDialog(
            onDismissRequest = { pickingEndDate = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { customEndMs = it }
                        pickingEndDate = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { pickingEndDate = false }) { Text("Annuler") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun ExportSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface
    )
}

@Composable
private fun CriteriaCheckRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}
