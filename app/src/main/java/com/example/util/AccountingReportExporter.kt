package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.data.model.ExtraAssessmentEntity
import com.example.data.model.ExtraCategory
import com.example.data.model.ExtraUrgency
import com.example.data.model.LedgerCategory
import com.example.data.model.LedgerEntryEntity
import com.example.data.model.LedgerType
import com.example.data.model.PaymentEntity
import com.example.data.model.PaymentMethod
import com.example.data.model.ResidentEntity
import com.example.data.repository.ExtraAssessmentSummary
import com.example.data.repository.ResidentMonthSummary
import com.example.ui.SyndicUiState
import java.io.File
import java.io.FileOutputStream
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class ReportFormat(
    val labelFr: String,
    val extension: String,
    val mimeType: String
) {
    PDF("PDF", "pdf", "application/pdf"),
    EXCEL("Excel (.xls)", "xls", "application/vnd.ms-excel"),
    CSV("CSV", "csv", "text/csv")
}

enum class ReportPeriodPreset(val labelFr: String) {
    ONE_MONTH("1 mois"),
    THREE_MONTHS("3 mois"),
    SIX_MONTHS("6 mois"),
    CURRENT_YEAR("Année en cours"),
    ALL("Tout"),
    CUSTOM("Personnalisée")
}

data class ReportCriteria(
    val includeSummary: Boolean = true,
    val includeIncome: Boolean = true,
    val includeExpenses: Boolean = true,
    val includeExtras: Boolean = true,
    val includePayments: Boolean = true,
    val includeArrears: Boolean = true
) {
    val hasAnySelected: Boolean
        get() = includeSummary || includeIncome || includeExpenses ||
            includeExtras || includePayments || includeArrears
}

data class ReportDateRange(
    val startMs: Long,
    val endMs: Long,
    val labelFr: String
)

data class GeneratedReport(
    val file: File,
    val fileName: String,
    val mimeType: String,
    val format: ReportFormat,
    val periodLabel: String,
    val byteSize: Long,
    val createdAt: Long,
    val uploadedOnline: Boolean = false
)

data class ReportDataset(
    val residenceName: String,
    val residenceAddress: String,
    val currency: String,
    val periodLabel: String,
    val startMs: Long,
    val endMs: Long,
    val generatedAtMs: Long,
    val criteria: ReportCriteria,
    val incomeEntries: List<LedgerEntryEntity>,
    val expenseEntries: List<LedgerEntryEntity>,
    val payments: List<Pair<PaymentEntity, ResidentEntity?>>,
    val extras: List<ExtraAssessmentSummary>,
    val arrears: List<ResidentMonthSummary>,
    val totalIncome: Double,
    val totalExpense: Double,
    val netBalance: Double,
    val totalPaymentsAmount: Double,
    val totalExtrasCollected: Double,
    val totalExtrasTarget: Double,
    val totalArrearsAmount: Double,
    val expenseByCategory: List<Pair<LedgerCategory, Double>>
)

object AccountingReportExporter {

    private const val REPORTS_DIR_NAME = "reports"
    private const val UPLOADED_INDEX_FILE = ".cloud_uploaded.txt"
    private const val MAX_INLINE_BASE64_BYTES = 512_000L

    private val frLocale = Locale.FRENCH
    private val fileDateFmt = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US)
    private val displayDateFmt = SimpleDateFormat("dd/MM/yyyy", frLocale)
    private val displayDateTimeFmt = SimpleDateFormat("dd/MM/yyyy à HH:mm", frLocale)
    private val amountFmt = DecimalFormat("#,##0.00", DecimalFormatSymbols(frLocale).apply {
        groupingSeparator = ' '
        decimalSeparator = ','
    })
    private val csvNumberFmt = DecimalFormat("0.00", DecimalFormatSymbols(frLocale).apply {
        decimalSeparator = ','
    })
    private val xmlNumberFmt = DecimalFormat("0.00", DecimalFormatSymbols(Locale.US))

    fun computeDateRange(
        preset: ReportPeriodPreset,
        customStartMs: Long? = null,
        customEndMs: Long? = null,
        nowMs: Long = System.currentTimeMillis()
    ): ReportDateRange {
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMs }
        fun endOfDay(cal: Calendar): Long = cal.apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis

        fun startOfDay(cal: Calendar): Long = cal.apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        return when (preset) {
            ReportPeriodPreset.ONE_MONTH -> {
                val start = (nowCal.clone() as Calendar).apply {
                    set(Calendar.DAY_OF_MONTH, 1)
                }
                val s = startOfDay(start)
                val e = endOfDay(nowCal.clone() as Calendar)
                ReportDateRange(s, e, "1 mois (${displayDateFmt.format(Date(s))} - ${displayDateFmt.format(Date(e))})")
            }

            ReportPeriodPreset.THREE_MONTHS -> {
                val start = (nowCal.clone() as Calendar).apply {
                    set(Calendar.DAY_OF_MONTH, 1)
                    add(Calendar.MONTH, -2)
                }
                val s = startOfDay(start)
                val e = endOfDay(nowCal.clone() as Calendar)
                ReportDateRange(s, e, "3 mois (${displayDateFmt.format(Date(s))} - ${displayDateFmt.format(Date(e))})")
            }

            ReportPeriodPreset.SIX_MONTHS -> {
                val start = (nowCal.clone() as Calendar).apply {
                    set(Calendar.DAY_OF_MONTH, 1)
                    add(Calendar.MONTH, -5)
                }
                val s = startOfDay(start)
                val e = endOfDay(nowCal.clone() as Calendar)
                ReportDateRange(s, e, "6 mois (${displayDateFmt.format(Date(s))} - ${displayDateFmt.format(Date(e))})")
            }

            ReportPeriodPreset.CURRENT_YEAR -> {
                val start = (nowCal.clone() as Calendar).apply {
                    set(Calendar.MONTH, Calendar.JANUARY)
                    set(Calendar.DAY_OF_MONTH, 1)
                }
                val s = startOfDay(start)
                val e = endOfDay(nowCal.clone() as Calendar)
                ReportDateRange(s, e, "Année ${nowCal.get(Calendar.YEAR)}")
            }

            ReportPeriodPreset.ALL -> {
                ReportDateRange(0L, Long.MAX_VALUE, "Toutes les périodes")
            }

            ReportPeriodPreset.CUSTOM -> {
                val rawStart = customStartMs ?: nowMs
                val rawEnd = customEndMs ?: nowMs
                val low = minOf(rawStart, rawEnd)
                val high = maxOf(rawStart, rawEnd)
                val s = startOfDay(Calendar.getInstance().apply { timeInMillis = low })
                val e = endOfDay(Calendar.getInstance().apply { timeInMillis = high })
                ReportDateRange(
                    startMs = s,
                    endMs = e,
                    labelFr = "Du ${displayDateFmt.format(Date(s))} au ${displayDateFmt.format(Date(e))}"
                )
            }
        }
    }

    fun buildDataset(
        state: SyndicUiState,
        dateRange: ReportDateRange,
        criteria: ReportCriteria,
        nowMs: Long = System.currentTimeMillis()
    ): ReportDataset {
        val residentsById = state.residents.associateBy { it.syncId }
        val inRange: (Long) -> Boolean = { ts -> ts in dateRange.startMs..dateRange.endMs }

        val periodLedger = state.ledgerEntries
            .filter { !it.isDeleted && inRange(it.entryDate) }
            .sortedByDescending { it.entryDate }

        val incomeEntries = if (criteria.includeIncome || criteria.includeSummary) {
            periodLedger.filter { it.type == LedgerType.RECETTE.name }
        } else emptyList()

        val expenseEntries = if (criteria.includeExpenses || criteria.includeSummary) {
            periodLedger.filter { it.type == LedgerType.DEPENSE.name }
        } else emptyList()

        val payments = state.payments
            .filter { !it.isDeleted && inRange(it.paymentDate) }
            .sortedByDescending { it.paymentDate }
            .map { it to residentsById[it.residentSyncId] }

        val extras = state.extraSummaries
            .filter { !it.assessment.isDeleted && inRange(it.assessment.createdAt) }

        val arrears = state.arrearsSummaries
            .filter { it.totalArrears > 0.01 }
            .sortedByDescending { it.totalArrears }

        val totalIncome = periodLedger
            .filter { it.type == LedgerType.RECETTE.name }
            .sumOf { it.amount }
        val totalExpense = periodLedger
            .filter { it.type == LedgerType.DEPENSE.name }
            .sumOf { it.amount }

        val expenseByCategory = periodLedger
            .filter { it.type == LedgerType.DEPENSE.name }
            .groupBy { LedgerCategory.fromName(it.category) }
            .map { (cat, list) -> cat to list.sumOf { it.amount } }
            .sortedByDescending { it.second }

        return ReportDataset(
            residenceName = state.settings.residenceName.ifBlank { "Residence Strasbourg" },
            residenceAddress = state.settings.residenceAddress,
            currency = state.settings.currencySymbol.ifBlank { "€" },
            periodLabel = dateRange.labelFr,
            startMs = dateRange.startMs,
            endMs = dateRange.endMs,
            generatedAtMs = nowMs,
            criteria = criteria,
            incomeEntries = incomeEntries,
            expenseEntries = expenseEntries,
            payments = payments,
            extras = extras,
            arrears = arrears,
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            netBalance = totalIncome - totalExpense,
            totalPaymentsAmount = payments.sumOf { it.first.amountPaid },
            totalExtrasCollected = extras.sumOf { it.collectedAmount },
            totalExtrasTarget = extras.sumOf { it.expectedTotal },
            totalArrearsAmount = arrears.sumOf { it.totalArrears },
            expenseByCategory = expenseByCategory
        )
    }

    fun exportReport(
        context: Context,
        state: SyndicUiState,
        format: ReportFormat,
        dateRange: ReportDateRange,
        criteria: ReportCriteria
    ): Result<GeneratedReport> {
        return runCatching {
            val dataset = buildDataset(state, dateRange, criteria)
            val dir = reportsDir(context)
            val slug = dataset.residenceName
                .lowercase(frLocale)
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .take(24)
                .ifBlank { "residence" }
            val stamp = fileDateFmt.format(Date(dataset.generatedAtMs))
            val fileName = "rapport_compta_${slug}_$stamp.${format.extension}"
            val file = File(dir, fileName)

            when (format) {
                ReportFormat.PDF -> writePdf(file, dataset)
                ReportFormat.EXCEL -> file.writeText(buildExcelXml(dataset), Charsets.UTF_8)
                ReportFormat.CSV -> file.writeText(buildCsv(dataset), Charsets.UTF_8)
            }

            GeneratedReport(
                file = file,
                fileName = fileName,
                mimeType = format.mimeType,
                format = format,
                periodLabel = dateRange.labelFr,
                byteSize = file.length(),
                createdAt = dataset.generatedAtMs,
                uploadedOnline = false
            )
        }
    }

    fun buildCsv(dataset: ReportDataset): String {
        val sb = StringBuilder()
        // UTF-8 BOM pour ouverture correcte des accents dans Excel
        sb.append('\uFEFF')
        val c = dataset.currency

        fun row(vararg cols: String) {
            sb.append(cols.joinToString(";") { csvEscape(it) }).append("\r\n")
        }

        row("RAPPORT COMPTABLE", dataset.residenceName)
        if (dataset.residenceAddress.isNotBlank()) row("Adresse", dataset.residenceAddress)
        row("Période", dataset.periodLabel)
        row("Généré le", displayDateTimeFmt.format(Date(dataset.generatedAtMs)))
        row("Devise", c)
        sb.append("\r\n")

        if (dataset.criteria.includeSummary) {
            row("SYNTHÈSE FINANCIÈRE")
            row("Indicateur", "Montant ($c)")
            row("Total recettes", csvNumberFmt.format(dataset.totalIncome))
            row("Total dépenses", csvNumberFmt.format(dataset.totalExpense))
            row("Solde net", csvNumberFmt.format(dataset.netBalance))
            if (dataset.criteria.includePayments) {
                row("Paiements voisins encaissés", csvNumberFmt.format(dataset.totalPaymentsAmount))
            }
            if (dataset.criteria.includeExtras) {
                row("Extras collectés", csvNumberFmt.format(dataset.totalExtrasCollected))
                row("Extras objectif", csvNumberFmt.format(dataset.totalExtrasTarget))
            }
            if (dataset.criteria.includeArrears) {
                row("Total impayés cumulés", csvNumberFmt.format(dataset.totalArrearsAmount))
            }
            if (dataset.expenseByCategory.isNotEmpty()) {
                sb.append("\r\n")
                row("VENTILATION DES DÉPENSES PAR CATÉGORIE")
                row("Catégorie", "Montant ($c)", "Part (%)")
                val totalExp = dataset.totalExpense.takeIf { it > 0.0 } ?: 1.0
                dataset.expenseByCategory.forEach { (cat, amt) ->
                    row(cat.labelFr, csvNumberFmt.format(amt), csvNumberFmt.format((amt / totalExp) * 100.0))
                }
            }
            sb.append("\r\n")
        }

        if (dataset.criteria.includeIncome) {
            row("RECETTES (${dataset.incomeEntries.size})")
            row("Date", "Intitulé", "Catégorie", "Mode", "Référence", "Montant ($c)", "Notes")
            dataset.incomeEntries.forEach { e ->
                row(
                    displayDateFmt.format(Date(e.entryDate)),
                    e.title,
                    LedgerCategory.fromName(e.category).labelFr,
                    PaymentMethod.fromName(e.method).labelFr,
                    e.receiptRef,
                    csvNumberFmt.format(e.amount),
                    e.description
                )
            }
            sb.append("\r\n")
        }

        if (dataset.criteria.includeExpenses) {
            row("DÉPENSES (${dataset.expenseEntries.size})")
            row("Date", "Intitulé", "Catégorie", "Mode", "Référence", "Montant ($c)", "Notes")
            dataset.expenseEntries.forEach { e ->
                row(
                    displayDateFmt.format(Date(e.entryDate)),
                    e.title,
                    LedgerCategory.fromName(e.category).labelFr,
                    PaymentMethod.fromName(e.method).labelFr,
                    e.receiptRef,
                    csvNumberFmt.format(e.amount),
                    e.description
                )
            }
            sb.append("\r\n")
        }

        if (dataset.criteria.includePayments) {
            row("DÉTAIL DES PAIEMENTS PAR VOISIN (${dataset.payments.size})")
            row("Date", "Appartement", "Voisin", "Mois concerné", "Mode", "Reçu", "Montant payé ($c)", "Attendu ($c)")
            dataset.payments.forEach { (p, res) ->
                row(
                    displayDateFmt.format(Date(p.paymentDate)),
                    res?.apartmentNumber ?: "—",
                    res?.fullName ?: "Voisin supprimé",
                    p.periodMonth,
                    PaymentMethod.fromName(p.method).labelFr,
                    p.receiptRef,
                    csvNumberFmt.format(p.amountPaid),
                    csvNumberFmt.format(p.expectedAmount)
                )
            }
            sb.append("\r\n")
        }

        if (dataset.criteria.includeExtras) {
            row("COTISATIONS HORS MENSUALITÉS (${dataset.extras.size})")
            row("Titre", "Catégorie", "Urgence", "Cible", "Collecté ($c)", "Budget ($c)", "Restant ($c)", "Statut")
            dataset.extras.forEach { ex ->
                val a: ExtraAssessmentEntity = ex.assessment
                row(
                    a.title,
                    ExtraCategory.fromName(a.category).labelFr,
                    ExtraUrgency.fromName(a.urgency).labelFr,
                    a.targetScope,
                    csvNumberFmt.format(ex.collectedAmount),
                    csvNumberFmt.format(ex.expectedTotal),
                    csvNumberFmt.format(ex.remainingAmount),
                    "${ex.paidCount} payé(s) / ${ex.participants.size}"
                )
            }
            sb.append("\r\n")
        }

        if (dataset.criteria.includeArrears) {
            row("IMPAYÉS EN COURS (${dataset.arrears.size})")
            row("Appartement", "Bâtiment", "Voisin", "Téléphone", "Mois impayés", "Total dû ($c)")
            dataset.arrears.forEach { s ->
                row(
                    s.resident.apartmentNumber,
                    s.resident.building,
                    s.resident.fullName,
                    s.resident.phone,
                    s.unpaidMonths.joinToString(", ") { MonthUtils.formatMonthShort(it) },
                    csvNumberFmt.format(s.totalArrears)
                )
            }
        }

        return sb.toString()
    }

    fun buildExcelXml(dataset: ReportDataset): String {
        val sb = StringBuilder()
        val c = xmlEscape(dataset.currency)

        fun textCell(value: String, styleId: String = "sCell"): String =
            """<Cell ss:StyleID="$styleId"><Data ss:Type="String">${xmlEscape(value)}</Data></Cell>"""

        fun numCell(value: Double, styleId: String = "sMoney"): String =
            """<Cell ss:StyleID="$styleId"><Data ss:Type="Number">${xmlNumberFmt.format(value)}</Data></Cell>"""

        fun row(cells: String) {
            sb.append("<Row>").append(cells).append("</Row>\n")
        }

        fun sheetHeader(title: String, colCount: Int) {
            sb.append("""<Row ss:Height="24"><Cell ss:MergeAcross="${colCount - 1}" ss:StyleID="sBanner"><Data ss:Type="String">${xmlEscape(title)}</Data></Cell></Row>""").append("\n")
            sb.append("""<Row ss:Height="18"><Cell ss:MergeAcross="${colCount - 1}" ss:StyleID="sSubtitle"><Data ss:Type="String">${xmlEscape("${dataset.residenceName} · ${dataset.periodLabel} · Généré le ${displayDateTimeFmt.format(Date(dataset.generatedAtMs))}")}</Data></Cell></Row>""").append("\n")
            sb.append("<Row/>\n")
        }

        sb.append(
            """<?xml version="1.0" encoding="UTF-8"?>
<?mso-application progid="Excel.Sheet"?>
<Workbook xmlns="urn:schemas-microsoft-com:office:spreadsheet"
 xmlns:o="urn:schemas-microsoft-com:office:office"
 xmlns:x="urn:schemas-microsoft-com:office:excel"
 xmlns:ss="urn:schemas-microsoft-com:office:spreadsheet">
<Styles>
 <Style ss:ID="Default" ss:Name="Normal">
  <Font ss:FontName="Calibri" ss:Size="10" ss:Color="#1F2937"/>
 </Style>
 <Style ss:ID="sBanner">
  <Interior ss:Color="#0F5C4D" ss:Pattern="Solid"/>
  <Font ss:FontName="Calibri" ss:Size="13" ss:Bold="1" ss:Color="#FFFFFF"/>
  <Alignment ss:Vertical="Center" ss:Indent="1"/>
 </Style>
 <Style ss:ID="sSubtitle">
  <Interior ss:Color="#E6F4F1" ss:Pattern="Solid"/>
  <Font ss:FontName="Calibri" ss:Size="9" ss:Italic="1" ss:Color="#0B3F35"/>
  <Alignment ss:Vertical="Center" ss:Indent="1"/>
 </Style>
 <Style ss:ID="sHeader">
  <Interior ss:Color="#1E7462" ss:Pattern="Solid"/>
  <Font ss:FontName="Calibri" ss:Size="10" ss:Bold="1" ss:Color="#FFFFFF"/>
  <Borders>
   <Border ss:Position="Bottom" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#0B3F35"/>
  </Borders>
 </Style>
 <Style ss:ID="sCell">
  <Borders>
   <Border ss:Position="Bottom" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E5E7EB"/>
  </Borders>
 </Style>
 <Style ss:ID="sBold">
  <Font ss:FontName="Calibri" ss:Size="10" ss:Bold="1" ss:Color="#111827"/>
  <Interior ss:Color="#F3F4F6" ss:Pattern="Solid"/>
 </Style>
 <Style ss:ID="sMoney">
  <NumberFormat ss:Format="#,##0.00"/>
  <Borders>
   <Border ss:Position="Bottom" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="#E5E7EB"/>
  </Borders>
 </Style>
 <Style ss:ID="sMoneyBold">
  <NumberFormat ss:Format="#,##0.00"/>
  <Font ss:FontName="Calibri" ss:Size="10" ss:Bold="1" ss:Color="#0F5C4D"/>
  <Interior ss:Color="#E6F4F1" ss:Pattern="Solid"/>
 </Style>
</Styles>
"""
        )

        if (dataset.criteria.includeSummary) {
            sb.append("""<Worksheet ss:Name="Synthèse"><Table>""").append("\n")
            sb.append("""<Column ss:Width="230"/><Column ss:Width="130"/><Column ss:Width="90"/>""").append("\n")
            sheetHeader("RAPPORT COMPTABLE — SYNTHÈSE", 3)
            if (dataset.residenceAddress.isNotBlank()) {
                row(textCell("Adresse", "sBold") + textCell(dataset.residenceAddress) + textCell(""))
            }
            row(textCell("Indicateur", "sHeader") + textCell("Montant ($c)", "sHeader") + textCell("Détail", "sHeader"))
            row(textCell("Total recettes") + numCell(dataset.totalIncome) + textCell("${dataset.incomeEntries.size} écriture(s)"))
            row(textCell("Total dépenses") + numCell(dataset.totalExpense) + textCell("${dataset.expenseEntries.size} écriture(s)"))
            row(textCell("Solde net", "sBold") + numCell(dataset.netBalance, "sMoneyBold") + textCell(if (dataset.netBalance >= 0) "Excédent" else "Déficit", "sBold"))
            if (dataset.criteria.includePayments) {
                row(textCell("Paiements voisins encaissés") + numCell(dataset.totalPaymentsAmount) + textCell("${dataset.payments.size} reçu(s)"))
            }
            if (dataset.criteria.includeExtras) {
                row(textCell("Cotisations extras collectées") + numCell(dataset.totalExtrasCollected) + textCell("sur ${amountFmt.format(dataset.totalExtrasTarget)} ${dataset.currency}"))
            }
            if (dataset.criteria.includeArrears) {
                row(textCell("Total impayés cumulés") + numCell(dataset.totalArrearsAmount) + textCell("${dataset.arrears.size} voisin(s)"))
            }
            if (dataset.expenseByCategory.isNotEmpty()) {
                sb.append("<Row/>\n")
                row(textCell("Catégorie de dépense", "sHeader") + textCell("Montant ($c)", "sHeader") + textCell("Part %", "sHeader"))
                val totalExp = dataset.totalExpense.takeIf { it > 0.0 } ?: 1.0
                dataset.expenseByCategory.forEach { (cat, amt) ->
                    row(textCell(cat.labelFr) + numCell(amt) + numCell((amt / totalExp) * 100.0))
                }
            }
            sb.append("</Table></Worksheet>\n")
        }

        if (dataset.criteria.includeIncome || dataset.criteria.includeExpenses) {
            sb.append("""<Worksheet ss:Name="Écritures"><Table>""").append("\n")
            sb.append("""<Column ss:Width="80"/><Column ss:Width="75"/><Column ss:Width="170"/><Column ss:Width="115"/><Column ss:Width="85"/><Column ss:Width="95"/><Column ss:Width="95"/>""").append("\n")
            sheetHeader("LIVRE COMPTABLE", 7)
            row(
                textCell("Date", "sHeader") + textCell("Type", "sHeader") +
                    textCell("Intitulé", "sHeader") + textCell("Catégorie", "sHeader") +
                    textCell("Mode", "sHeader") + textCell("Référence", "sHeader") +
                    textCell("Montant ($c)", "sHeader")
            )
            val combined = buildList {
                if (dataset.criteria.includeIncome) addAll(dataset.incomeEntries)
                if (dataset.criteria.includeExpenses) addAll(dataset.expenseEntries)
            }.sortedByDescending { it.entryDate }

            combined.forEach { e ->
                row(
                    textCell(displayDateFmt.format(Date(e.entryDate))) +
                        textCell(if (e.type == LedgerType.RECETTE.name) "Recette" else "Dépense") +
                        textCell(e.title) +
                        textCell(LedgerCategory.fromName(e.category).labelFr) +
                        textCell(PaymentMethod.fromName(e.method).labelFr) +
                        textCell(e.receiptRef) +
                        numCell(e.amount)
                )
            }
            sb.append("</Table></Worksheet>\n")
        }

        if (dataset.criteria.includePayments) {
            sb.append("""<Worksheet ss:Name="Paiements"><Table>""").append("\n")
            sb.append("""<Column ss:Width="80"/><Column ss:Width="65"/><Column ss:Width="150"/><Column ss:Width="75"/><Column ss:Width="85"/><Column ss:Width="105"/><Column ss:Width="90"/>""").append("\n")
            sheetHeader("DÉTAIL DES PAIEMENTS PAR VOISIN", 7)
            row(
                textCell("Date", "sHeader") + textCell("Appt", "sHeader") +
                    textCell("Voisin", "sHeader") + textCell("Mois", "sHeader") +
                    textCell("Mode", "sHeader") + textCell("Reçu", "sHeader") +
                    textCell("Montant ($c)", "sHeader")
            )
            dataset.payments.forEach { (p, res) ->
                row(
                    textCell(displayDateFmt.format(Date(p.paymentDate))) +
                        textCell(res?.apartmentNumber ?: "—") +
                        textCell(res?.fullName ?: "Voisin supprimé") +
                        textCell(p.periodMonth) +
                        textCell(PaymentMethod.fromName(p.method).labelFr) +
                        textCell(p.receiptRef) +
                        numCell(p.amountPaid)
                )
            }
            row(textCell("TOTAL", "sBold") + textCell("", "sBold") + textCell("", "sBold") + textCell("", "sBold") + textCell("", "sBold") + textCell("", "sBold") + numCell(dataset.totalPaymentsAmount, "sMoneyBold"))
            sb.append("</Table></Worksheet>\n")
        }

        if (dataset.criteria.includeExtras) {
            sb.append("""<Worksheet ss:Name="Extras"><Table>""").append("\n")
            sb.append("""<Column ss:Width="170"/><Column ss:Width="105"/><Column ss:Width="80"/><Column ss:Width="95"/><Column ss:Width="95"/><Column ss:Width="95"/>""").append("\n")
            sheetHeader("COTISATIONS HORS MENSUALITÉS", 6)
            row(
                textCell("Titre", "sHeader") + textCell("Catégorie", "sHeader") +
                    textCell("Urgence", "sHeader") + textCell("Collecté ($c)", "sHeader") +
                    textCell("Budget ($c)", "sHeader") + textCell("Restant ($c)", "sHeader")
            )
            dataset.extras.forEach { ex ->
                row(
                    textCell(ex.assessment.title) +
                        textCell(ExtraCategory.fromName(ex.assessment.category).labelFr) +
                        textCell(ExtraUrgency.fromName(ex.assessment.urgency).labelFr) +
                        numCell(ex.collectedAmount) +
                        numCell(ex.expectedTotal) +
                        numCell(ex.remainingAmount)
                )
            }
            sb.append("</Table></Worksheet>\n")
        }

        if (dataset.criteria.includeArrears) {
            sb.append("""<Worksheet ss:Name="Impayés"><Table>""").append("\n")
            sb.append("""<Column ss:Width="70"/><Column ss:Width="80"/><Column ss:Width="150"/><Column ss:Width="100"/><Column ss:Width="140"/><Column ss:Width="95"/>""").append("\n")
            sheetHeader("IMPAYÉS EN COURS", 6)
            row(
                textCell("Appt", "sHeader") + textCell("Bâtiment", "sHeader") +
                    textCell("Voisin", "sHeader") + textCell("Téléphone", "sHeader") +
                    textCell("Mois impayés", "sHeader") + textCell("Total dû ($c)", "sHeader")
            )
            dataset.arrears.forEach { s ->
                row(
                    textCell(s.resident.apartmentNumber) +
                        textCell(s.resident.building) +
                        textCell(s.resident.fullName) +
                        textCell(s.resident.phone) +
                        textCell(s.unpaidMonths.joinToString(", ") { MonthUtils.formatMonthShort(it) }) +
                        numCell(s.totalArrears)
                )
            }
            row(textCell("TOTAL", "sBold") + textCell("", "sBold") + textCell("", "sBold") + textCell("", "sBold") + textCell("", "sBold") + numCell(dataset.totalArrearsAmount, "sMoneyBold"))
            sb.append("</Table></Worksheet>\n")
        }

        // Assure au moins 1 feuille si aucune case
        if (!dataset.criteria.hasAnySelected) {
            sb.append("""<Worksheet ss:Name="Rapport"><Table>""")
            sheetHeader("RAPPORT VIDE", 1)
            row(textCell("Aucun critère sélectionné."))
            sb.append("</Table></Worksheet>\n")
        }

        sb.append("</Workbook>")
        return sb.toString()
    }

    private fun writePdf(file: File, dataset: ReportDataset) {
        val pageWidth = 595
        val pageHeight = 842
        val margin = 36f
        val contentWidth = pageWidth - margin * 2
        val bottomLimit = pageHeight - 48f

        val emerald = Color.rgb(15, 92, 77)
        val emeraldLight = Color.rgb(230, 244, 241)
        val slateDark = Color.rgb(17, 24, 39)
        val slateMuted = Color.rgb(107, 114, 128)
        val zebra = Color.rgb(246, 248, 247)
        val border = Color.rgb(222, 228, 226)
        val redText = Color.rgb(185, 28, 28)
        val greenText = Color.rgb(4, 120, 87)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(225, 255, 255, 255)
            textSize = 9.5f
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = emerald
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateDark
            textSize = 8.3f
        }
        val bodyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateDark
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateMuted
            textSize = 8f
        }

        val pdf = PdfDocument()
        try {
        val pages = mutableListOf<PdfDocument.Page>()
        var currentPage: PdfDocument.Page? = null
        var canvas: Canvas? = null
        var y = 0f

        fun startPage(isFirst: Boolean) {
            currentPage?.let { pdf.finishPage(it) }
            val info = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pages.size + 1).create()
            val page = pdf.startPage(info)
            pages.add(page)
            currentPage = page
            val c = page.canvas
            canvas = c

            if (isFirst) {
                paint.color = emerald
                c.drawRoundRect(RectF(margin, 28f, pageWidth - margin, 108f), 10f, 10f, paint)
                c.drawText(dataset.residenceName.uppercase(frLocale), margin + 16f, 54f, titlePaint)
                c.drawText("Rapport comptable · ${dataset.periodLabel}", margin + 16f, 74f, subtitlePaint)
                val meta = buildString {
                    if (dataset.residenceAddress.isNotBlank()) append("${dataset.residenceAddress} · ")
                    append("Généré le ${displayDateTimeFmt.format(Date(dataset.generatedAtMs))}")
                }
                c.drawText(ellipsize(meta, subtitlePaint, contentWidth - 32f), margin + 16f, 92f, subtitlePaint)
                y = 126f
            } else {
                paint.color = emerald
                c.drawRect(margin, 26f, pageWidth - margin, 29f, paint)
                c.drawText("${dataset.residenceName} · ${dataset.periodLabel}", margin, 42f, mutedPaint)
                y = 58f
            }
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > bottomLimit) {
                startPage(isFirst = false)
            }
        }

        fun drawSectionTitle(title: String) {
            ensureSpace(34f)
            val c = canvas ?: return
            paint.color = emeraldLight
            c.drawRoundRect(RectF(margin, y, pageWidth - margin, y + 20f), 4f, 4f, paint)
            c.drawText(title, margin + 8f, y + 14f, sectionPaint)
            y += 28f
        }

        fun drawTableHeader(cols: List<Pair<String, Float>>, rightAlignLast: Boolean = true) {
            ensureSpace(22f)
            val c = canvas ?: return
            paint.color = emerald
            c.drawRect(margin, y, pageWidth - margin, y + 17f, paint)
            var x = margin + 5f
            cols.forEachIndexed { idx, (label, width) ->
                if (rightAlignLast && idx == cols.lastIndex) {
                    val tw = headerTextPaint.measureText(label)
                    c.drawText(label, x + width - tw - 8f, y + 11.5f, headerTextPaint)
                } else {
                    c.drawText(ellipsize(label, headerTextPaint, width - 6f), x, y + 11.5f, headerTextPaint)
                }
                x += width
            }
            y += 17f
        }

        fun drawTableRow(
            values: List<String>,
            widths: List<Float>,
            index: Int,
            rightAlignLast: Boolean = true,
            lastColor: Int? = null
        ) {
            ensureSpace(17f)
            val c = canvas ?: return
            if (index % 2 == 1) {
                paint.color = zebra
                c.drawRect(margin, y, pageWidth - margin, y + 15.5f, paint)
            }
            paint.color = border
            paint.strokeWidth = 0.5f
            c.drawLine(margin, y + 15.5f, pageWidth - margin, y + 15.5f, paint)

            var x = margin + 5f
            values.forEachIndexed { idx, text ->
                val w = widths[idx]
                if (rightAlignLast && idx == values.lastIndex) {
                    val prevColor = bodyBoldPaint.color
                    if (lastColor != null) bodyBoldPaint.color = lastColor
                    val tw = bodyBoldPaint.measureText(text)
                    c.drawText(text, x + w - tw - 8f, y + 10.8f, bodyBoldPaint)
                    bodyBoldPaint.color = prevColor
                } else {
                    c.drawText(ellipsize(text, bodyPaint, w - 6f), x, y + 10.8f, bodyPaint)
                }
                x += w
            }
            y += 15.5f
        }

        fun money(v: Double): String = "${amountFmt.format(v)} ${dataset.currency}"

        startPage(isFirst = true)

        if (dataset.criteria.includeSummary) {
            val c = canvas!!
            val gap = 10f
            val cardW = (contentWidth - gap * 2) / 3f
            val cards = listOf(
                Triple("TOTAL RECETTES", money(dataset.totalIncome), greenText),
                Triple("TOTAL DÉPENSES", money(dataset.totalExpense), redText),
                Triple("SOLDE NET", money(dataset.netBalance), if (dataset.netBalance >= 0) emerald else redText)
            )
            cards.forEachIndexed { idx, (label, value, color) ->
                val left = margin + idx * (cardW + gap)
                paint.color = emeraldLight
                c.drawRoundRect(RectF(left, y, left + cardW, y + 52f), 6f, 6f, paint)
                c.drawText(label, left + 10f, y + 17f, mutedPaint)
                val valPaint = Paint(bodyBoldPaint).apply {
                    this.color = color
                    textSize = 13f
                }
                c.drawText(ellipsize(value, valPaint, cardW - 18f), left + 10f, y + 38f, valPaint)
            }
            y += 66f

            if (dataset.expenseByCategory.isNotEmpty()) {
                drawSectionTitle("Ventilation des dépenses par catégorie")
                val cols = listOf("Catégorie" to 280f, "Part" to 100f, "Montant" to contentWidth - 380f)
                drawTableHeader(cols)
                val totalExp = dataset.totalExpense.takeIf { it > 0.0 } ?: 1.0
                dataset.expenseByCategory.forEachIndexed { i, (cat, amt) ->
                    val pct = String.format(frLocale, "%.1f %%", (amt / totalExp) * 100.0)
                    drawTableRow(listOf(cat.labelFr, pct, money(amt)), cols.map { it.second }, i, lastColor = slateDark)
                }
                y += 12f
            }
        }

        if (dataset.criteria.includeIncome) {
            drawSectionTitle("Recettes (${dataset.incomeEntries.size})")
            if (dataset.incomeEntries.isEmpty()) {
                ensureSpace(16f)
                canvas?.drawText("Aucune recette sur cette période.", margin + 6f, y + 10f, mutedPaint)
                y += 20f
            } else {
                val cols = listOf("Date" to 64f, "Intitulé" to 176f, "Catégorie" to 96f, "Mode" to 82f, "Montant" to contentWidth - 418f)
                drawTableHeader(cols)
                dataset.incomeEntries.forEachIndexed { i, e ->
                    drawTableRow(
                        listOf(
                            displayDateFmt.format(Date(e.entryDate)),
                            e.title,
                            LedgerCategory.fromName(e.category).labelFr,
                            PaymentMethod.fromName(e.method).labelFr,
                            "+${money(e.amount)}"
                        ),
                        cols.map { it.second },
                        i,
                        lastColor = greenText
                    )
                }
                y += 12f
            }
        }

        if (dataset.criteria.includeExpenses) {
            drawSectionTitle("Dépenses (${dataset.expenseEntries.size})")
            if (dataset.expenseEntries.isEmpty()) {
                ensureSpace(16f)
                canvas?.drawText("Aucune dépense sur cette période.", margin + 6f, y + 10f, mutedPaint)
                y += 20f
            } else {
                val cols = listOf("Date" to 64f, "Intitulé" to 176f, "Catégorie" to 96f, "Mode" to 82f, "Montant" to contentWidth - 418f)
                drawTableHeader(cols)
                dataset.expenseEntries.forEachIndexed { i, e ->
                    drawTableRow(
                        listOf(
                            displayDateFmt.format(Date(e.entryDate)),
                            e.title,
                            LedgerCategory.fromName(e.category).labelFr,
                            PaymentMethod.fromName(e.method).labelFr,
                            "-${money(e.amount)}"
                        ),
                        cols.map { it.second },
                        i,
                        lastColor = redText
                    )
                }
                y += 12f
            }
        }

        if (dataset.criteria.includePayments) {
            drawSectionTitle("Détail des paiements par voisin (${dataset.payments.size})")
            if (dataset.payments.isEmpty()) {
                ensureSpace(16f)
                canvas?.drawText("Aucun paiement enregistré sur cette période.", margin + 6f, y + 10f, mutedPaint)
                y += 20f
            } else {
                val cols = listOf("Date" to 62f, "Appt" to 50f, "Voisin" to 150f, "Mois" to 62f, "Mode" to 90f, "Montant" to contentWidth - 414f)
                drawTableHeader(cols)
                dataset.payments.forEachIndexed { i, (p, res) ->
                    drawTableRow(
                        listOf(
                            displayDateFmt.format(Date(p.paymentDate)),
                            res?.apartmentNumber ?: "—",
                            res?.fullName ?: "Supprimé",
                            p.periodMonth,
                            PaymentMethod.fromName(p.method).labelFr,
                            money(p.amountPaid)
                        ),
                        cols.map { it.second },
                        i,
                        lastColor = greenText
                    )
                }
                y += 12f
            }
        }

        if (dataset.criteria.includeExtras) {
            drawSectionTitle("Cotisations hors mensualités (${dataset.extras.size})")
            if (dataset.extras.isEmpty()) {
                ensureSpace(16f)
                canvas?.drawText("Aucune collecte exceptionnelle sur cette période.", margin + 6f, y + 10f, mutedPaint)
                y += 20f
            } else {
                val cols = listOf("Titre" to 170f, "Catégorie" to 95f, "Urgence" to 72f, "Collecté / Budget" to contentWidth - 337f)
                drawTableHeader(cols)
                dataset.extras.forEachIndexed { i, ex ->
                    drawTableRow(
                        listOf(
                            ex.assessment.title,
                            ExtraCategory.fromName(ex.assessment.category).labelFr,
                            ExtraUrgency.fromName(ex.assessment.urgency).labelFr,
                            "${money(ex.collectedAmount)} / ${money(ex.expectedTotal)}"
                        ),
                        cols.map { it.second },
                        i
                    )
                }
                y += 12f
            }
        }

        if (dataset.criteria.includeArrears) {
            drawSectionTitle("Impayés cumulés (${dataset.arrears.size} voisin(s) · ${money(dataset.totalArrearsAmount)})")
            if (dataset.arrears.isEmpty()) {
                ensureSpace(16f)
                canvas?.drawText("Aucun impayé actuellement.", margin + 6f, y + 10f, mutedPaint)
                y += 20f
            } else {
                val cols = listOf("Appt" to 58f, "Voisin" to 150f, "Mois impayés" to 190f, "Dû" to contentWidth - 398f)
                drawTableHeader(cols)
                dataset.arrears.forEachIndexed { i, s ->
                    drawTableRow(
                        listOf(
                            s.resident.apartmentNumber,
                            s.resident.fullName,
                            s.unpaidMonths.joinToString(", ") { MonthUtils.formatMonthShort(it) },
                            money(s.totalArrears)
                        ),
                        cols.map { it.second },
                        i,
                        lastColor = redText
                    )
                }
            }
        }

        // Pied de page sur la dernière page (Note : PdfDocument ne permet pas de réécrire les pages finies)
        currentPage?.let { page ->
            val fc = page.canvas
            paint.color = border
            paint.strokeWidth = 0.7f
            fc.drawLine(margin, pageHeight - 36f, pageWidth - margin, pageHeight - 36f, paint)
            fc.drawText(
                "${dataset.residenceName} · Rapport comptable confidentiel",
                margin,
                pageHeight - 22f,
                mutedPaint
            )
            val pageLabel = "Page ${pages.size}"
            val tw = mutedPaint.measureText(pageLabel)
            fc.drawText(pageLabel, pageWidth - margin - tw, pageHeight - 22f, mutedPaint)
            pdf.finishPage(page)
        }

        FileOutputStream(file).use { out ->
            pdf.writeTo(out)
        }
        } finally {
            pdf.close()
        }
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var trimmed = text
        while (trimmed.length > 1 && paint.measureText("$trimmed…") > maxWidth) {
            trimmed = trimmed.dropLast(1)
        }
        return "$trimmed…"
    }

    private fun csvEscape(raw: String): String {
        val cleaned = raw.replace("\r", " ").replace("\n", " ")
        return if (cleaned.contains(';') || cleaned.contains('"')) {
            "\"${cleaned.replace("\"", "\"\"")}\""
        } else cleaned
    }

    private fun xmlEscape(raw: String): String {
        return raw
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }

    fun readBase64ForCloud(file: File): String? {
        if (!file.exists() || file.length() > MAX_INLINE_BASE64_BYTES) return null
        return runCatching {
            Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
        }.getOrNull()
    }

    fun shareReport(context: Context, report: GeneratedReport): Boolean {
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                report.file
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = report.mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Rapport comptable · ${report.periodLabel}")
                putExtra(Intent.EXTRA_TEXT, "Veuillez trouver ci-joint le rapport comptable (${report.fileName}).")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, "Envoyer le rapport")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    fun copyReportToUri(context: Context, report: GeneratedReport, destUri: Uri): Result<Unit> {
        return runCatching {
            val out = context.contentResolver.openOutputStream(destUri)
                ?: throw IllegalStateException("Impossible d'écrire à l'emplacement sélectionné.")
            out.use { output ->
                report.file.inputStream().use { input ->
                    input.copyTo(output)
                }
            }
        }
    }

    fun markUploadedOnline(context: Context, fileName: String) {
        val indexFile = File(reportsDir(context), UPLOADED_INDEX_FILE)
        val existing = readUploadedIndex(context).toMutableSet()
        existing.add(fileName)
        indexFile.writeText(existing.joinToString("\n"), Charsets.UTF_8)
    }

    private fun readUploadedIndex(context: Context): Set<String> {
        val indexFile = File(reportsDir(context), UPLOADED_INDEX_FILE)
        if (!indexFile.exists()) return emptySet()
        return runCatching {
            indexFile.readLines(Charsets.UTF_8).map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        }.getOrDefault(emptySet())
    }

    fun listSavedReports(context: Context): List<GeneratedReport> {
        val dir = reportsDir(context)
        val uploaded = readUploadedIndex(context)
        return dir.listFiles()
            .orEmpty()
            .filter { it.isFile && !it.name.startsWith(".") }
            .sortedByDescending { it.lastModified() }
            .map { file ->
                val format = when (file.extension.lowercase(Locale.US)) {
                    "pdf" -> ReportFormat.PDF
                    "xls", "xlsx" -> ReportFormat.EXCEL
                    else -> ReportFormat.CSV
                }
                GeneratedReport(
                    file = file,
                    fileName = file.name,
                    mimeType = format.mimeType,
                    format = format,
                    periodLabel = displayDateFmt.format(Date(file.lastModified())),
                    byteSize = file.length(),
                    createdAt = file.lastModified(),
                    uploadedOnline = file.name in uploaded
                )
            }
    }

    fun deleteSavedReport(context: Context, report: GeneratedReport): Boolean {
        val deleted = runCatching { report.file.delete() }.getOrDefault(false)
        if (deleted) {
            val indexFile = File(reportsDir(context), UPLOADED_INDEX_FILE)
            val remaining = readUploadedIndex(context) - report.fileName
            runCatching { indexFile.writeText(remaining.joinToString("\n"), Charsets.UTF_8) }
        }
        return deleted
    }

    fun formatFileSize(bytes: Long): String {
        return when {
            bytes < 1024L -> "$bytes o"
            bytes < 1024L * 1024L -> String.format(frLocale, "%.1f Ko", bytes / 1024.0)
            else -> String.format(frLocale, "%.2f Mo", bytes / (1024.0 * 1024.0))
        }
    }

    private fun reportsDir(context: Context): File {
        val dir = File(context.filesDir, REPORTS_DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }
}
