package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.data.model.AccountingCategoryGroup
import com.example.data.model.CustomLedgerCategory
import com.example.data.model.ExtraAssessmentEntity
import com.example.data.model.ExtraCategory
import com.example.data.model.ExtraUrgency
import com.example.data.model.LedgerCategory
import com.example.data.model.LedgerCategoryResolver
import com.example.data.model.LedgerEntryEntity
import com.example.data.model.LedgerType
import com.example.data.model.PaymentEntity
import com.example.data.model.PaymentMethod
import com.example.data.model.ResidentEntity
import com.example.data.model.occupantName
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

enum class ReportDetailMode(val labelFr: String, val descriptionFr: String) {
    DETAILED("Détaillé (avec noms)", "Affiche les noms, appartements et chaque opération"),
    SUMMARY_BY_GROUP("Sans noms (synthèse)", "Masque les noms : totaux par bloc, catégorie ou mois")
}

enum class ReportPaymentsDisplayMode(val labelFr: String, val descriptionFr: String) {
    INDIVIDUAL("Ligne par paiement", "Chaque reçu affiché sur une ligne séparée"),
    GROUPED_BY_PAYER("Regroupé (mois à côté)", "1 ligne par locataire/appt avec les mois regroupés (ex: Janv.–Mars 2026)")
}

enum class ReportChartType(val labelFr: String) {
    MONTHLY_BARS("Diagramme mensuel"),
    CASHFLOW_CURVE("Courbe évolution"),
    INCOME_DONUT("Camembert recettes"),
    EXPENSE_BARS("Barres dépenses")
}

enum class ReportGrouping(val labelFr: String) {
    TOTAL("Totalités"),
    BY_BLOCK("Par bloc"),
    BY_CATEGORY("Par catégorie"),
    BY_MONTH("Par mois")
}

enum class ReportOrientation(val labelFr: String, val widthPt: Int, val heightPt: Int) {
    PORTRAIT("Portrait", 595, 842),
    LANDSCAPE("Paysage", 842, 595)
}

enum class ReportTheme(
    val labelFr: String,
    val primaryHex: String,
    val secondaryHex: String,
    val lightHex: String,
    val subtitleTextHex: String
) {
    EMERALD("Émeraude", "#0F5C4D", "#1E7462", "#E6F4F1", "#0B3F35"),
    SLATE_BLUE("Bleu officiel", "#1E3A5F", "#2C5282", "#E8F0F8", "#102A43"),
    MINIMAL("Sobre (N&B)", "#1F2937", "#4B5563", "#F3F4F6", "#111827")
}

data class ReportCriteria(
    val includeSummary: Boolean = true,
    val includeMonthlyIncome: Boolean = true,
    val includeExtraIncome: Boolean = true,
    val includeOtherIncome: Boolean = true,
    val includeExpenses: Boolean = true,
    val includeExtras: Boolean = true,
    val includePayments: Boolean = true,
    val includeArrears: Boolean = true
) {
    val hasAnyIncomeSelected: Boolean
        get() = includeMonthlyIncome || includeExtraIncome || includeOtherIncome

    val hasAnySelected: Boolean
        get() = includeSummary || hasAnyIncomeSelected || includeExpenses ||
            includeExtras || includePayments || includeArrears

    fun allSelected(): Boolean =
        includeSummary && includeMonthlyIncome && includeExtraIncome && includeOtherIncome &&
            includeExpenses && includeExtras && includePayments && includeArrears
}

data class ReportOptions(
    val detailMode: ReportDetailMode = ReportDetailMode.DETAILED,
    val paymentsDisplayMode: ReportPaymentsDisplayMode = ReportPaymentsDisplayMode.GROUPED_BY_PAYER,
    val grouping: ReportGrouping = ReportGrouping.BY_BLOCK,
    val orientation: ReportOrientation = ReportOrientation.PORTRAIT,
    val theme: ReportTheme = ReportTheme.EMERALD,
    val includeBlockBreakdown: Boolean = true,
    val includePdfCharts: Boolean = true,
    val selectedCharts: Set<ReportChartType> = setOf(
        ReportChartType.MONTHLY_BARS,
        ReportChartType.INCOME_DONUT,
        ReportChartType.EXPENSE_BARS
    ),
    val includeReceiptRefs: Boolean = true,
    val includeNotes: Boolean = false,
    val includeSignatures: Boolean = false,
    val customSubtitle: String = ""
) {
    val hideNames: Boolean get() = detailMode == ReportDetailMode.SUMMARY_BY_GROUP
    val groupPaymentsByPayer: Boolean get() = !hideNames && paymentsDisplayMode == ReportPaymentsDisplayMode.GROUPED_BY_PAYER
    val activeCharts: Set<ReportChartType> get() = if (includePdfCharts) selectedCharts else emptySet()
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

data class BlockFinancialSummary(
    val blockName: String,
    val residentCount: Int,
    val paymentsCount: Int,
    val monthlyPaid: Double,
    val extraPaid: Double,
    val totalPaid: Double,
    val arrearsAmount: Double,
    val unpaidResidentsCount: Int
)

data class GroupedFinancialRow(
    val label: String,
    val detail: String,
    val count: Int,
    val amount: Double
)

data class GroupedPayerPaymentRow(
    val apartmentNumber: String,
    val building: String,
    val payerName: String,
    val monthsLabel: String,
    val monthsCount: Int,
    val methodsLabel: String,
    val receiptRefsLabel: String,
    val totalAmount: Double
)

data class MonthlyReportPoint(
    val monthKey: String,
    val shortLabel: String,
    val monthlyIncome: Double,
    val extraIncome: Double,
    val otherIncome: Double,
    val totalIncome: Double,
    val totalExpense: Double,
    val net: Double,
    val cumulativeNet: Double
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
    val options: ReportOptions,
    val monthlyIncomeEntries: List<LedgerEntryEntity>,
    val extraIncomeEntries: List<LedgerEntryEntity>,
    val otherIncomeEntries: List<LedgerEntryEntity>,
    val expenseEntries: List<LedgerEntryEntity>,
    val payments: List<Pair<PaymentEntity, ResidentEntity?>>,
    val groupedByPayerPayments: List<GroupedPayerPaymentRow>,
    val extras: List<ExtraAssessmentSummary>,
    val arrears: List<ResidentMonthSummary>,
    val totalMonthlyIncome: Double,
    val totalExtraIncome: Double,
    val totalOtherIncome: Double,
    val totalIncome: Double,
    val totalExpense: Double,
    val netBalance: Double,
    val totalPaymentsAmount: Double,
    val totalExtrasCollected: Double,
    val totalExtrasTarget: Double,
    val totalArrearsAmount: Double,
    val monthlySeries: List<MonthlyReportPoint>,
    val expenseByCategory: List<Pair<LedgerCategory, Double>>,
    val blockSummaries: List<BlockFinancialSummary>,
    val groupedMonthlyRows: List<GroupedFinancialRow>,
    val groupedExtraRows: List<GroupedFinancialRow>,
    val groupedOtherRows: List<GroupedFinancialRow>,
    val groupedExpenseRows: List<GroupedFinancialRow>,
    val groupedPaymentsRows: List<GroupedFinancialRow>,
    val groupedArrearsRows: List<GroupedFinancialRow>,
    val customCategories: List<CustomLedgerCategory> = emptyList()
) {
    val selectedIncomeEntries: List<LedgerEntryEntity>
        get() = buildList {
            if (criteria.includeMonthlyIncome) addAll(monthlyIncomeEntries)
            if (criteria.includeExtraIncome) addAll(extraIncomeEntries)
            if (criteria.includeOtherIncome) addAll(otherIncomeEntries)
        }.sortedByDescending { it.entryDate }
}

object AccountingReportExporter {

    private const val REPORTS_DIR_NAME = "reports"
    private const val UPLOADED_INDEX_FILE = ".cloud_uploaded.txt"
    private const val MAX_INLINE_BASE64_BYTES = 512_000L

    private val frLocale = Locale.FRENCH
    private val fileDateFmt = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US)
    private val displayDateFmt = SimpleDateFormat("dd/MM/yyyy", frLocale)
    private val displayDateTimeFmt = SimpleDateFormat("dd/MM/yyyy à HH:mm", frLocale)
    private val monthKeyFmt = SimpleDateFormat("yyyy-MM", Locale.US)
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
                val start = (nowCal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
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

            ReportPeriodPreset.ALL -> ReportDateRange(0L, Long.MAX_VALUE, "Toutes les périodes")

            ReportPeriodPreset.CUSTOM -> {
                val rawStart = customStartMs ?: nowMs
                val rawEnd = customEndMs ?: nowMs
                val low = minOf(rawStart, rawEnd)
                val high = maxOf(rawStart, rawEnd)
                val s = startOfDay(Calendar.getInstance().apply { timeInMillis = low })
                val e = endOfDay(Calendar.getInstance().apply { timeInMillis = high })
                ReportDateRange(s, e, "Du ${displayDateFmt.format(Date(s))} au ${displayDateFmt.format(Date(e))}")
            }
        }
    }

    fun buildDataset(
        state: SyndicUiState,
        dateRange: ReportDateRange,
        criteria: ReportCriteria,
        options: ReportOptions = ReportOptions(),
        nowMs: Long = System.currentTimeMillis()
    ): ReportDataset {
        val residentsById = state.residents.associateBy { it.syncId }
        val paymentsById = state.payments.associateBy { it.syncId }
        val extraContribToResident = mutableMapOf<String, ResidentEntity>()
        state.extraSummaries.forEach { ex ->
            ex.participants.forEach { p ->
                p.contributions.forEach { c ->
                    extraContribToResident[c.syncId] = p.resident
                }
            }
        }

        val inRange: (Long) -> Boolean = { ts -> ts in dateRange.startMs..dateRange.endMs }

        val periodLedger = state.ledgerEntries
            .filter { !it.isDeleted && inRange(it.entryDate) }
            .sortedByDescending { it.entryDate }

        val allMonthly = periodLedger.filter { AccountingCategoryGroup.of(it) == AccountingCategoryGroup.MENSUALITES }
        val allExtrasInc = periodLedger.filter { AccountingCategoryGroup.of(it) == AccountingCategoryGroup.EXTRAS }
        val allOtherInc = periodLedger.filter { AccountingCategoryGroup.of(it) == AccountingCategoryGroup.AUTRES_RECETTES }
        val allExpenses = periodLedger.filter { AccountingCategoryGroup.of(it) == AccountingCategoryGroup.DEPENSES }

        val payments = state.payments
            .filter { !it.isDeleted && inRange(it.paymentDate) }
            .sortedByDescending { it.paymentDate }
            .map { it to residentsById[it.residentSyncId] }

        val extras = state.extraSummaries
            .filter { !it.assessment.isDeleted && inRange(it.assessment.createdAt) }

        val arrears = state.arrearsSummaries
            .filter { it.totalArrears > 0.01 }
            .sortedByDescending { it.totalArrears }

        val totalMonthly = allMonthly.sumOf { it.amount }
        val totalExtrasInc = allExtrasInc.sumOf { it.amount }
        val totalOtherInc = allOtherInc.sumOf { it.amount }
        val totalIncome = totalMonthly + totalExtrasInc + totalOtherInc
        val totalExpense = allExpenses.sumOf { it.amount }

        val expenseByCategory = allExpenses
            .groupBy { LedgerCategory.fromName(it.category) }
            .map { (cat, list) -> cat to list.sumOf { it.amount } }
            .sortedByDescending { it.second }

        fun blockForLedger(entry: LedgerEntryEntity): String {
            val linkedId = entry.linkedPaymentSyncId
            if (!linkedId.isNullOrBlank()) {
                paymentsById[linkedId]?.let { pay ->
                    residentsById[pay.residentSyncId]?.building?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
                }
                extraContribToResident[linkedId]?.building?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
            }
            return "Général / Non rattaché"
        }

        // Ventilation par bloc
        val allBlocks = buildSet {
            state.residents.mapNotNull { it.building.trim().takeIf { b -> b.isNotEmpty() } }.forEach { add(it) }
            payments.mapNotNull { it.second?.building?.trim()?.takeIf { b -> b.isNotEmpty() } }.forEach { add(it) }
            allExtrasInc.map { blockForLedger(it) }.filter { it != "Général / Non rattaché" }.forEach { add(it) }
        }.sorted()

        val blockSummaries = allBlocks.map { block ->
            val blockResCount = state.residents.count { it.building.trim() == block }
            val blockPayments = payments.filter { it.second?.building?.trim() == block }
            val monthlyPaid = allMonthly.filter { blockForLedger(it) == block }.sumOf { it.amount }
                .takeIf { it > 0.0 } ?: blockPayments.sumOf { it.first.amountPaid }
            val extraPaid = allExtrasInc.filter { blockForLedger(it) == block }.sumOf { it.amount }
            val blockArrears = arrears.filter { it.resident.building.trim() == block }
            BlockFinancialSummary(
                blockName = block,
                residentCount = blockResCount,
                paymentsCount = blockPayments.size,
                monthlyPaid = monthlyPaid,
                extraPaid = extraPaid,
                totalPaid = monthlyPaid + extraPaid,
                arrearsAmount = blockArrears.sumOf { it.totalArrears },
                unpaidResidentsCount = blockArrears.size
            )
        }

        fun groupLedger(entries: List<LedgerEntryEntity>, defaultLabel: String): List<GroupedFinancialRow> {
            if (entries.isEmpty()) return emptyList()
            return when (options.grouping) {
                ReportGrouping.TOTAL -> listOf(
                    GroupedFinancialRow(
                        label = defaultLabel,
                        detail = "${entries.size} opération(s)",
                        count = entries.size,
                        amount = entries.sumOf { it.amount }
                    )
                )

                ReportGrouping.BY_BLOCK -> entries
                    .groupBy { blockForLedger(it) }
                    .map { (blk, list) ->
                        GroupedFinancialRow(blk, "${list.size} opération(s)", list.size, list.sumOf { it.amount })
                    }
                    .sortedBy { it.label }

                ReportGrouping.BY_CATEGORY -> entries
                    .groupBy { LedgerCategoryResolver.labelFor(it.category, state.settings.customCategories) }
                    .map { (cat, list) ->
                        GroupedFinancialRow(cat, "${list.size} opération(s)", list.size, list.sumOf { it.amount })
                    }
                    .sortedByDescending { it.amount }

                ReportGrouping.BY_MONTH -> entries
                    .groupBy { monthKeyFmt.format(Date(it.entryDate)) }
                    .toSortedMap(compareByDescending { it })
                    .map { (mk, list) ->
                        GroupedFinancialRow(
                            MonthUtils.formatMonthLabel(mk),
                            "${list.size} opération(s)",
                            list.size,
                            list.sumOf { it.amount }
                        )
                    }
            }
        }

        val groupedPayments = when {
            payments.isEmpty() -> emptyList()
            options.grouping == ReportGrouping.TOTAL -> listOf(
                GroupedFinancialRow("Total paiements mensualités", "${payments.size} reçu(s)", payments.size, payments.sumOf { it.first.amountPaid })
            )
            options.grouping == ReportGrouping.BY_MONTH -> payments
                .groupBy { it.first.periodMonth }
                .toSortedMap(compareByDescending { it })
                .map { (mk, list) ->
                    GroupedFinancialRow(MonthUtils.formatMonthLabel(mk), "${list.size} paiement(s)", list.size, list.sumOf { it.first.amountPaid })
                }
            else -> payments
                .groupBy { it.second?.building?.trim().takeUnless { b -> b.isNullOrEmpty() } ?: "Non rattaché" }
                .map { (blk, list) ->
                    GroupedFinancialRow(blk, "${list.size} paiement(s)", list.size, list.sumOf { it.first.amountPaid })
                }
                .sortedBy { it.label }
        }

        val groupedArrears = when {
            arrears.isEmpty() -> emptyList()
            options.grouping == ReportGrouping.TOTAL -> listOf(
                GroupedFinancialRow("Total impayés cumulés", "${arrears.size} logement(s)", arrears.size, arrears.sumOf { it.totalArrears })
            )
            else -> arrears
                .groupBy { it.resident.building.trim().ifBlank { "Non rattaché" } }
                .map { (blk, list) ->
                    GroupedFinancialRow(blk, "${list.size} logement(s) en retard", list.size, list.sumOf { it.totalArrears })
                }
                .sortedBy { it.label }
        }

        val groupedByPayerPayments = payments
            .groupBy { (p, res) ->
                val payer = p.payerName.trim().ifBlank { res?.occupantName() ?: "Voisin supprimé" }
                Triple(
                    res?.building?.trim().orEmpty(),
                    res?.apartmentNumber?.trim().orEmpty(),
                    payer
                )
            }
            .map { (key, list) ->
                val (bld, apt, payer) = key
                val monthKeys = list.map { it.first.periodMonth }.distinct().sorted()
                val methods = list.map { PaymentMethod.fromName(it.first.method).labelFr }.distinct().joinToString(", ")
                val refs = list.map { it.first.receiptRef }.filter { it.isNotBlank() }.distinct().joinToString(", ")
                GroupedPayerPaymentRow(
                    apartmentNumber = apt.ifBlank { "—" },
                    building = bld.ifBlank { "—" },
                    payerName = payer,
                    monthsLabel = formatCompactMonths(monthKeys),
                    monthsCount = monthKeys.size,
                    methodsLabel = methods,
                    receiptRefsLabel = refs,
                    totalAmount = list.sumOf { it.first.amountPaid }
                )
            }
            .sortedWith(compareBy({ it.building }, { it.apartmentNumber }, { it.payerName.lowercase(frLocale) }))

        val monthlySeries = buildMonthlySeries(allMonthly, allExtrasInc, allOtherInc, allExpenses)

        return ReportDataset(
            residenceName = state.settings.residenceName.ifBlank { "Residence Strasbourg" },
            residenceAddress = state.settings.residenceAddress,
            currency = state.settings.currencySymbol.ifBlank { "€" },
            periodLabel = dateRange.labelFr,
            startMs = dateRange.startMs,
            endMs = dateRange.endMs,
            generatedAtMs = nowMs,
            criteria = criteria,
            options = options,
            monthlyIncomeEntries = allMonthly,
            extraIncomeEntries = allExtrasInc,
            otherIncomeEntries = allOtherInc,
            expenseEntries = allExpenses,
            payments = payments,
            groupedByPayerPayments = groupedByPayerPayments,
            extras = extras,
            arrears = arrears,
            totalMonthlyIncome = totalMonthly,
            totalExtraIncome = totalExtrasInc,
            totalOtherIncome = totalOtherInc,
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            netBalance = totalIncome - totalExpense,
            totalPaymentsAmount = payments.sumOf { it.first.amountPaid },
            totalExtrasCollected = extras.sumOf { it.collectedAmount },
            totalExtrasTarget = extras.sumOf { it.expectedTotal },
            totalArrearsAmount = arrears.sumOf { it.totalArrears },
            monthlySeries = monthlySeries,
            expenseByCategory = expenseByCategory,
            blockSummaries = blockSummaries,
            groupedMonthlyRows = groupLedger(allMonthly, "Total recettes mensualités"),
            groupedExtraRows = groupLedger(allExtrasInc, "Total recettes extras"),
            groupedOtherRows = groupLedger(allOtherInc, "Total autres recettes"),
            groupedExpenseRows = groupLedger(allExpenses, "Total dépenses"),
            groupedPaymentsRows = groupedPayments,
            groupedArrearsRows = groupedArrears,
            customCategories = state.settings.customCategories
        )
    }

    /** Regroupe une liste de clés "YYYY-MM" en intervalles lisibles : ex. "Janv.–Mars, Mai 2026". */
    fun formatCompactMonths(monthKeys: List<String>): String {
        val sorted = monthKeys.map { it.trim() }.filter { it.length >= 7 }.distinct().sorted()
        if (sorted.isEmpty()) return "—"
        val byYear = sorted.groupBy { MonthUtils.parseMonthKey(it).first }.toSortedMap()
        return byYear.entries.joinToString(", ") { (year, keys) ->
            val monthNums = keys.map { MonthUtils.parseMonthKey(it).second }.distinct().sorted()
            val runs = mutableListOf<Pair<Int, Int>>()
            var start = monthNums.first()
            var prev = start
            for (m in monthNums.drop(1)) {
                if (m == prev + 1) {
                    prev = m
                } else {
                    runs.add(start to prev)
                    start = m
                    prev = m
                }
            }
            runs.add(start to prev)
            val labels = runs.joinToString(", ") { (a, b) ->
                val aLbl = MonthUtils.formatMonthShort(String.format(Locale.US, "%04d-%02d", year, a))
                if (a == b) aLbl
                else {
                    val bLbl = MonthUtils.formatMonthShort(String.format(Locale.US, "%04d-%02d", year, b))
                    "$aLbl–$bLbl"
                }
            }
            "$labels $year"
        }
    }

    private fun buildMonthlySeries(
        monthly: List<LedgerEntryEntity>,
        extras: List<LedgerEntryEntity>,
        others: List<LedgerEntryEntity>,
        expenses: List<LedgerEntryEntity>
    ): List<MonthlyReportPoint> {
        val monthlyByMk = monthly.groupBy { monthKeyFmt.format(Date(it.entryDate)) }
        val extrasByMk = extras.groupBy { monthKeyFmt.format(Date(it.entryDate)) }
        val othersByMk = others.groupBy { monthKeyFmt.format(Date(it.entryDate)) }
        val expensesByMk = expenses.groupBy { monthKeyFmt.format(Date(it.entryDate)) }
        val activeKeys = (monthlyByMk.keys + extrasByMk.keys + othersByMk.keys + expensesByMk.keys).sorted()
        if (activeKeys.isEmpty()) return emptyList()

        // Remplir les mois intermédiaires si l'écart est raisonnable (<= 18 mois) pour une courbe fluide
        val keys = buildList {
            var cur = activeKeys.first()
            val last = activeKeys.last()
            var guard = 0
            while (cur <= last && guard < 18) {
                add(cur)
                if (cur == last) break
                cur = MonthUtils.offsetMonth(cur, 1)
                guard++
            }
            if (cur != last) {
                clear()
                addAll(activeKeys)
            }
        }
        val multiYear = keys.map { MonthUtils.parseMonthKey(it).first }.distinct().size > 1
        var runningCumulative = 0.0
        return keys.map { mk ->
            val mInc = monthlyByMk[mk]?.sumOf { it.amount } ?: 0.0
            val eInc = extrasByMk[mk]?.sumOf { it.amount } ?: 0.0
            val oInc = othersByMk[mk]?.sumOf { it.amount } ?: 0.0
            val totInc = mInc + eInc + oInc
            val totExp = expensesByMk[mk]?.sumOf { it.amount } ?: 0.0
            val net = totInc - totExp
            runningCumulative += net
            val (y, _) = MonthUtils.parseMonthKey(mk)
            val short = if (multiYear) "${MonthUtils.formatMonthShort(mk)} ${y % 100}" else MonthUtils.formatMonthShort(mk)
            MonthlyReportPoint(
                monthKey = mk,
                shortLabel = short,
                monthlyIncome = mInc,
                extraIncome = eInc,
                otherIncome = oInc,
                totalIncome = totInc,
                totalExpense = totExp,
                net = net,
                cumulativeNet = runningCumulative
            )
        }
    }

    fun exportReport(
        context: Context,
        state: SyndicUiState,
        format: ReportFormat,
        dateRange: ReportDateRange,
        criteria: ReportCriteria,
        options: ReportOptions = ReportOptions()
    ): Result<GeneratedReport> {
        return runCatching {
            val dataset = buildDataset(state, dateRange, criteria, options)
            val dir = reportsDir(context)
            val slug = dataset.residenceName
                .lowercase(frLocale)
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .take(20)
                .ifBlank { "residence" }
            val modeSuffix = if (options.hideNames) "_synthese" else "_detail"
            val stamp = fileDateFmt.format(Date(dataset.generatedAtMs))
            val fileName = "rapport_compta_${slug}${modeSuffix}_$stamp.${format.extension}"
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
        sb.append('\uFEFF')
        val c = dataset.currency
        val opt = dataset.options

        fun row(vararg cols: String) {
            sb.append(cols.joinToString(";") { csvEscape(it) }).append("\r\n")
        }

        row("RAPPORT COMPTABLE", dataset.residenceName)
        if (opt.customSubtitle.isNotBlank()) row("Objet", opt.customSubtitle.trim())
        if (dataset.residenceAddress.isNotBlank()) row("Adresse", dataset.residenceAddress)
        row("Période", dataset.periodLabel)
        row("Présentation", if (opt.hideNames) "Synthèse sans noms (${opt.grouping.labelFr})" else "Détaillé avec noms")
        row("Généré le", displayDateTimeFmt.format(Date(dataset.generatedAtMs)))
        row("Devise", c)
        sb.append("\r\n")

        if (dataset.criteria.includeSummary) {
            row("SYNTHÈSE FINANCIÈRE")
            row("Indicateur", "Montant ($c)")
            row("Recettes mensualités", csvNumberFmt.format(dataset.totalMonthlyIncome))
            row("Recettes extras", csvNumberFmt.format(dataset.totalExtraIncome))
            row("Autres recettes", csvNumberFmt.format(dataset.totalOtherIncome))
            row("Total recettes", csvNumberFmt.format(dataset.totalIncome))
            row("Total dépenses", csvNumberFmt.format(dataset.totalExpense))
            row("Solde net", csvNumberFmt.format(dataset.netBalance))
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
            if (dataset.monthlySeries.isNotEmpty()) {
                sb.append("\r\n")
                row("RÉCAPITULATIF MENSUEL (ENTRÉES / DÉPENSES / SOLDE CUMULÉ)")
                row("Mois", "Mensualités ($c)", "Extras ($c)", "Autres ($c)", "Total entrées ($c)", "Dépenses ($c)", "Solde mois ($c)", "Solde cumulé ($c)")
                dataset.monthlySeries.forEach { pt ->
                    row(
                        pt.shortLabel,
                        csvNumberFmt.format(pt.monthlyIncome),
                        csvNumberFmt.format(pt.extraIncome),
                        csvNumberFmt.format(pt.otherIncome),
                        csvNumberFmt.format(pt.totalIncome),
                        csvNumberFmt.format(pt.totalExpense),
                        csvNumberFmt.format(pt.net),
                        csvNumberFmt.format(pt.cumulativeNet)
                    )
                }
            }
            sb.append("\r\n")
        }

        if (opt.includeBlockBreakdown && dataset.blockSummaries.isNotEmpty()) {
            row("VENTILATION PAR BLOC")
            row("Bloc", "Logements", "Mensualités ($c)", "Extras ($c)", "Total encaissé ($c)", "Impayés ($c)")
            dataset.blockSummaries.forEach { b ->
                row(
                    b.blockName,
                    b.residentCount.toString(),
                    csvNumberFmt.format(b.monthlyPaid),
                    csvNumberFmt.format(b.extraPaid),
                    csvNumberFmt.format(b.totalPaid),
                    csvNumberFmt.format(b.arrearsAmount)
                )
            }
            sb.append("\r\n")
        }

        fun writeLedgerCsvSection(title: String, entries: List<LedgerEntryEntity>, grouped: List<GroupedFinancialRow>, hideDetailTitles: Boolean) {
            if (hideDetailTitles) {
                row("$title — ${opt.grouping.labelFr.uppercase(frLocale)}")
                row("Libellé", "Nombre", "Montant ($c)")
                grouped.forEach { g ->
                    row(g.label, g.count.toString(), csvNumberFmt.format(g.amount))
                }
            } else {
                row("$title (${entries.size})")
                val headers = buildList {
                    add("Date")
                    add("Intitulé")
                    add("Catégorie")
                    add("Mode")
                    if (opt.includeReceiptRefs) add("Référence")
                    add("Montant ($c)")
                    if (opt.includeNotes) add("Notes")
                }
                row(*headers.toTypedArray())
                entries.forEach { e ->
                    val cols = buildList {
                        add(displayDateFmt.format(Date(e.entryDate)))
                        add(e.title)
                        add(LedgerCategoryResolver.labelFor(e.category, dataset.customCategories))
                        add(PaymentMethod.fromName(e.method).labelFr)
                        if (opt.includeReceiptRefs) add(e.receiptRef)
                        add(csvNumberFmt.format(e.amount))
                        if (opt.includeNotes) add(e.description)
                    }
                    row(*cols.toTypedArray())
                }
            }
            sb.append("\r\n")
        }

        if (dataset.criteria.includeMonthlyIncome) {
            writeLedgerCsvSection("RECETTES MENSUALITÉS", dataset.monthlyIncomeEntries, dataset.groupedMonthlyRows, opt.hideNames)
        }
        if (dataset.criteria.includeExtraIncome) {
            writeLedgerCsvSection("RECETTES EXTRAS", dataset.extraIncomeEntries, dataset.groupedExtraRows, opt.hideNames)
        }
        if (dataset.criteria.includeOtherIncome) {
            writeLedgerCsvSection("AUTRES RECETTES", dataset.otherIncomeEntries, dataset.groupedOtherRows, opt.hideNames)
        }
        if (dataset.criteria.includeExpenses) {
            writeLedgerCsvSection("DÉPENSES", dataset.expenseEntries, dataset.groupedExpenseRows, opt.hideNames)
        }

        if (dataset.criteria.includePayments) {
            if (opt.hideNames) {
                row("PAIEMENTS MENSUALITÉS (SANS NOMS — ${opt.grouping.labelFr.uppercase(frLocale)})")
                row("Groupe", "Nombre", "Montant ($c)")
                dataset.groupedPaymentsRows.forEach { g ->
                    row(g.label, g.count.toString(), csvNumberFmt.format(g.amount))
                }
            } else if (opt.groupPaymentsByPayer) {
                row("PAIEMENTS REGROUPÉS PAR VOISIN / LOCATAIRE (${dataset.groupedByPayerPayments.size} ligne(s))")
                val headers = buildList {
                    add("Appartement"); add("Bloc"); add("Payeur / Locataire"); add("Mois concernés"); add("Nb mois"); add("Mode(s)")
                    if (opt.includeReceiptRefs) add("Reçus")
                    add("Montant total ($c)")
                }
                row(*headers.toTypedArray())
                dataset.groupedByPayerPayments.forEach { gp ->
                    val cols = buildList {
                        add(gp.apartmentNumber)
                        add(gp.building)
                        add(gp.payerName)
                        add(gp.monthsLabel)
                        add(gp.monthsCount.toString())
                        add(gp.methodsLabel)
                        if (opt.includeReceiptRefs) add(gp.receiptRefsLabel)
                        add(csvNumberFmt.format(gp.totalAmount))
                    }
                    row(*cols.toTypedArray())
                }
                val totalCols = buildList {
                    add("TOTAL"); add(""); add("${dataset.groupedByPayerPayments.size} payeur(s)"); add("")
                    add(dataset.payments.size.toString()); add("")
                    if (opt.includeReceiptRefs) add("")
                    add(csvNumberFmt.format(dataset.totalPaymentsAmount))
                }
                row(*totalCols.toTypedArray())
            } else {
                row("DÉTAIL DES PAIEMENTS PAR VOISIN (${dataset.payments.size})")
                val headers = buildList {
                    add("Date"); add("Appartement"); add("Bloc"); add("Voisin"); add("Mois"); add("Mode")
                    if (opt.includeReceiptRefs) add("Reçu")
                    add("Montant payé ($c)")
                    if (opt.includeNotes) add("Notes")
                }
                row(*headers.toTypedArray())
                dataset.payments.forEach { (p, res) ->
                    val cols = buildList {
                        add(displayDateFmt.format(Date(p.paymentDate)))
                        add(res?.apartmentNumber ?: "—")
                        add(res?.building ?: "—")
                        add(p.payerName.trim().ifBlank { res?.occupantName() ?: "Voisin supprimé" })
                        add(p.periodMonth)
                        add(PaymentMethod.fromName(p.method).labelFr)
                        if (opt.includeReceiptRefs) add(p.receiptRef)
                        add(csvNumberFmt.format(p.amountPaid))
                        if (opt.includeNotes) add(p.notes)
                    }
                    row(*cols.toTypedArray())
                }
            }
            sb.append("\r\n")
        }

        if (dataset.criteria.includeExtras) {
            row("ÉTAT DES COLLECTES HORS MENSUALITÉS (${dataset.extras.size})")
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
            if (opt.hideNames) {
                row("IMPAYÉS CUMULÉS (SANS NOMS)")
                row("Groupe", "Logements en retard", "Total dû ($c)")
                dataset.groupedArrearsRows.forEach { g ->
                    row(g.label, g.count.toString(), csvNumberFmt.format(g.amount))
                }
            } else {
                row("IMPAYÉS EN COURS (${dataset.arrears.size})")
                row("Appartement", "Bâtiment", "Voisin", "Téléphone", "Mois impayés", "Total dû ($c)")
                dataset.arrears.forEach { s ->
                    row(
                        s.resident.apartmentNumber,
                        s.resident.building,
                        s.resident.occupantName(),
                        s.resident.phone,
                        s.unpaidMonths.joinToString(", ") { MonthUtils.formatMonthShort(it) },
                        csvNumberFmt.format(s.totalArrears)
                    )
                }
            }
        }

        return sb.toString()
    }

    fun buildExcelXml(dataset: ReportDataset): String {
        val sb = StringBuilder()
        val c = xmlEscape(dataset.currency)
        val opt = dataset.options
        val theme = opt.theme

        fun textCell(value: String, styleId: String = "sCell"): String =
            """<Cell ss:StyleID="$styleId"><Data ss:Type="String">${xmlEscape(value)}</Data></Cell>"""

        fun numCell(value: Double, styleId: String = "sMoney"): String =
            """<Cell ss:StyleID="$styleId"><Data ss:Type="Number">${xmlNumberFmt.format(value)}</Data></Cell>"""

        fun row(cells: String) {
            sb.append("<Row>").append(cells).append("</Row>\n")
        }

        fun sheetHeader(title: String, colCount: Int) {
            val subtitle = buildString {
                append(dataset.residenceName)
                if (opt.customSubtitle.isNotBlank()) append(" · ${opt.customSubtitle.trim()}")
                append(" · ${dataset.periodLabel}")
                if (opt.hideNames) append(" · Mode sans noms")
                append(" · ${displayDateTimeFmt.format(Date(dataset.generatedAtMs))}")
            }
            sb.append("""<Row ss:Height="24"><Cell ss:MergeAcross="${colCount - 1}" ss:StyleID="sBanner"><Data ss:Type="String">${xmlEscape(title)}</Data></Cell></Row>""").append("\n")
            sb.append("""<Row ss:Height="18"><Cell ss:MergeAcross="${colCount - 1}" ss:StyleID="sSubtitle"><Data ss:Type="String">${xmlEscape(subtitle)}</Data></Cell></Row>""").append("\n")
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
  <Interior ss:Color="${theme.primaryHex}" ss:Pattern="Solid"/>
  <Font ss:FontName="Calibri" ss:Size="13" ss:Bold="1" ss:Color="#FFFFFF"/>
  <Alignment ss:Vertical="Center" ss:Indent="1"/>
 </Style>
 <Style ss:ID="sSubtitle">
  <Interior ss:Color="${theme.lightHex}" ss:Pattern="Solid"/>
  <Font ss:FontName="Calibri" ss:Size="9" ss:Italic="1" ss:Color="${theme.subtitleTextHex}"/>
  <Alignment ss:Vertical="Center" ss:Indent="1"/>
 </Style>
 <Style ss:ID="sHeader">
  <Interior ss:Color="${theme.secondaryHex}" ss:Pattern="Solid"/>
  <Font ss:FontName="Calibri" ss:Size="10" ss:Bold="1" ss:Color="#FFFFFF"/>
  <Borders>
   <Border ss:Position="Bottom" ss:LineStyle="Continuous" ss:Weight="1" ss:Color="${theme.primaryHex}"/>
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
  <Font ss:FontName="Calibri" ss:Size="10" ss:Bold="1" ss:Color="${theme.primaryHex}"/>
  <Interior ss:Color="${theme.lightHex}" ss:Pattern="Solid"/>
 </Style>
</Styles>
"""
        )

        if (dataset.criteria.includeSummary) {
            sb.append("""<Worksheet ss:Name="Synthèse"><Table>""").append("\n")
            sb.append("""<Column ss:Width="230"/><Column ss:Width="130"/><Column ss:Width="120"/>""").append("\n")
            sheetHeader("RAPPORT COMPTABLE — SYNTHÈSE", 3)
            if (dataset.residenceAddress.isNotBlank()) {
                row(textCell("Adresse", "sBold") + textCell(dataset.residenceAddress) + textCell(""))
            }
            row(textCell("Indicateur", "sHeader") + textCell("Montant ($c)", "sHeader") + textCell("Détail", "sHeader"))
            row(textCell("Recettes mensualités") + numCell(dataset.totalMonthlyIncome) + textCell("${dataset.monthlyIncomeEntries.size} écriture(s)"))
            row(textCell("Recettes extras") + numCell(dataset.totalExtraIncome) + textCell("${dataset.extraIncomeEntries.size} écriture(s)"))
            row(textCell("Autres recettes") + numCell(dataset.totalOtherIncome) + textCell("${dataset.otherIncomeEntries.size} écriture(s)"))
            row(textCell("Total recettes", "sBold") + numCell(dataset.totalIncome, "sMoneyBold") + textCell("", "sBold"))
            row(textCell("Total dépenses") + numCell(dataset.totalExpense) + textCell("${dataset.expenseEntries.size} écriture(s)"))
            row(textCell("Solde net", "sBold") + numCell(dataset.netBalance, "sMoneyBold") + textCell(if (dataset.netBalance >= 0) "Excédent" else "Déficit", "sBold"))
            if (dataset.criteria.includeArrears) {
                row(textCell("Total impayés cumulés") + numCell(dataset.totalArrearsAmount) + textCell("${dataset.arrears.size} logement(s)"))
            }
            if (opt.includeBlockBreakdown && dataset.blockSummaries.isNotEmpty()) {
                sb.append("<Row/>\n")
                row(textCell("Bloc", "sHeader") + textCell("Total encaissé ($c)", "sHeader") + textCell("Impayés ($c)", "sHeader"))
                dataset.blockSummaries.forEach { b ->
                    row(textCell("${b.blockName} (${b.residentCount} log.)") + numCell(b.totalPaid) + numCell(b.arrearsAmount))
                }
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

            if (dataset.monthlySeries.isNotEmpty()) {
                sb.append("""<Worksheet ss:Name="Évolution mensuelle"><Table>""").append("\n")
                sb.append("""<Column ss:Width="85"/><Column ss:Width="90"/><Column ss:Width="80"/><Column ss:Width="80"/><Column ss:Width="95"/><Column ss:Width="90"/><Column ss:Width="90"/><Column ss:Width="95"/>""").append("\n")
                sheetHeader("ÉVOLUTION MENSUELLE — ENTRÉES, DÉPENSES & SOLDE CUMULÉ", 8)
                row(
                    textCell("Mois", "sHeader") + textCell("Mensualités ($c)", "sHeader") +
                        textCell("Extras ($c)", "sHeader") + textCell("Autres ($c)", "sHeader") +
                        textCell("Total entrées ($c)", "sHeader") + textCell("Dépenses ($c)", "sHeader") +
                        textCell("Solde mois ($c)", "sHeader") + textCell("Cumulé ($c)", "sHeader")
                )
                dataset.monthlySeries.forEach { pt ->
                    row(
                        textCell(pt.shortLabel) + numCell(pt.monthlyIncome) + numCell(pt.extraIncome) +
                            numCell(pt.otherIncome) + numCell(pt.totalIncome) + numCell(pt.totalExpense) +
                            numCell(pt.net) + numCell(pt.cumulativeNet)
                    )
                }
                row(
                    textCell("TOTAL", "sBold") + numCell(dataset.totalMonthlyIncome, "sMoneyBold") +
                        numCell(dataset.totalExtraIncome, "sMoneyBold") + numCell(dataset.totalOtherIncome, "sMoneyBold") +
                        numCell(dataset.totalIncome, "sMoneyBold") + numCell(dataset.totalExpense, "sMoneyBold") +
                        numCell(dataset.netBalance, "sMoneyBold") + numCell(dataset.monthlySeries.last().cumulativeNet, "sMoneyBold")
                )
                sb.append("</Table></Worksheet>\n")
            }
        }

        if (dataset.criteria.hasAnyIncomeSelected) {
            sb.append("""<Worksheet ss:Name="Recettes"><Table>""").append("\n")
            if (opt.hideNames) {
                sb.append("""<Column ss:Width="180"/><Column ss:Width="140"/><Column ss:Width="90"/><Column ss:Width="110"/>""").append("\n")
                sheetHeader("RECETTES — SYNTHÈSE (${opt.grouping.labelFr.uppercase(frLocale)})", 4)
                row(textCell("Type", "sHeader") + textCell("Groupe", "sHeader") + textCell("Nombre", "sHeader") + textCell("Montant ($c)", "sHeader"))
                if (dataset.criteria.includeMonthlyIncome) {
                    dataset.groupedMonthlyRows.forEach { g ->
                        row(textCell("Mensualités") + textCell(g.label) + numCell(g.count.toDouble()) + numCell(g.amount))
                    }
                }
                if (dataset.criteria.includeExtraIncome) {
                    dataset.groupedExtraRows.forEach { g ->
                        row(textCell("Extras") + textCell(g.label) + numCell(g.count.toDouble()) + numCell(g.amount))
                    }
                }
                if (dataset.criteria.includeOtherIncome) {
                    dataset.groupedOtherRows.forEach { g ->
                        row(textCell("Autres recettes") + textCell(g.label) + numCell(g.count.toDouble()) + numCell(g.amount))
                    }
                }
            } else {
                val colCount = 6 + (if (opt.includeReceiptRefs) 1 else 0) + (if (opt.includeNotes) 1 else 0)
                sb.append("""<Column ss:Width="80"/><Column ss:Width="90"/><Column ss:Width="170"/><Column ss:Width="110"/><Column ss:Width="80"/>""")
                if (opt.includeReceiptRefs) sb.append("""<Column ss:Width="95"/>""")
                sb.append("""<Column ss:Width="90"/>""")
                if (opt.includeNotes) sb.append("""<Column ss:Width="150"/>""")
                sb.append("\n")
                sheetHeader("RECETTES DÉTAILLÉES", colCount)
                val hdr = buildString {
                    append(textCell("Date", "sHeader"))
                    append(textCell("Type", "sHeader"))
                    append(textCell("Intitulé", "sHeader"))
                    append(textCell("Catégorie", "sHeader"))
                    append(textCell("Mode", "sHeader"))
                    if (opt.includeReceiptRefs) append(textCell("Référence", "sHeader"))
                    append(textCell("Montant ($c)", "sHeader"))
                    if (opt.includeNotes) append(textCell("Notes", "sHeader"))
                }
                row(hdr)
                dataset.selectedIncomeEntries.forEach { e ->
                    val grp = AccountingCategoryGroup.of(e).shortLabelFr
                    val r = buildString {
                        append(textCell(displayDateFmt.format(Date(e.entryDate))))
                        append(textCell(grp))
                        append(textCell(e.title))
                        append(textCell(LedgerCategoryResolver.labelFor(e.category, dataset.customCategories)))
                        append(textCell(PaymentMethod.fromName(e.method).labelFr))
                        if (opt.includeReceiptRefs) append(textCell(e.receiptRef))
                        append(numCell(e.amount))
                        if (opt.includeNotes) append(textCell(e.description))
                    }
                    row(r)
                }
            }
            sb.append("</Table></Worksheet>\n")
        }

        if (dataset.criteria.includeExpenses) {
            sb.append("""<Worksheet ss:Name="Dépenses"><Table>""").append("\n")
            if (opt.hideNames) {
                sb.append("""<Column ss:Width="200"/><Column ss:Width="90"/><Column ss:Width="110"/>""").append("\n")
                sheetHeader("DÉPENSES — SYNTHÈSE (${opt.grouping.labelFr.uppercase(frLocale)})", 3)
                row(textCell("Groupe", "sHeader") + textCell("Nombre", "sHeader") + textCell("Montant ($c)", "sHeader"))
                dataset.groupedExpenseRows.forEach { g ->
                    row(textCell(g.label) + numCell(g.count.toDouble()) + numCell(g.amount))
                }
            } else {
                val colCount = 5 + (if (opt.includeReceiptRefs) 1 else 0) + (if (opt.includeNotes) 1 else 0)
                sb.append("""<Column ss:Width="80"/><Column ss:Width="180"/><Column ss:Width="115"/><Column ss:Width="85"/>""")
                if (opt.includeReceiptRefs) sb.append("""<Column ss:Width="95"/>""")
                sb.append("""<Column ss:Width="95"/>""")
                if (opt.includeNotes) sb.append("""<Column ss:Width="150"/>""")
                sb.append("\n")
                sheetHeader("DÉPENSES DÉTAILLÉES", colCount)
                val hdr = buildString {
                    append(textCell("Date", "sHeader"))
                    append(textCell("Intitulé", "sHeader"))
                    append(textCell("Catégorie", "sHeader"))
                    append(textCell("Mode", "sHeader"))
                    if (opt.includeReceiptRefs) append(textCell("Référence", "sHeader"))
                    append(textCell("Montant ($c)", "sHeader"))
                    if (opt.includeNotes) append(textCell("Notes", "sHeader"))
                }
                row(hdr)
                dataset.expenseEntries.forEach { e ->
                    val r = buildString {
                        append(textCell(displayDateFmt.format(Date(e.entryDate))))
                        append(textCell(e.title))
                        append(textCell(LedgerCategoryResolver.labelFor(e.category, dataset.customCategories)))
                        append(textCell(PaymentMethod.fromName(e.method).labelFr))
                        if (opt.includeReceiptRefs) append(textCell(e.receiptRef))
                        append(numCell(e.amount))
                        if (opt.includeNotes) append(textCell(e.description))
                    }
                    row(r)
                }
            }
            sb.append("</Table></Worksheet>\n")
        }

        if (dataset.criteria.includePayments) {
            sb.append("""<Worksheet ss:Name="Paiements"><Table>""").append("\n")
            if (opt.hideNames) {
                sb.append("""<Column ss:Width="200"/><Column ss:Width="90"/><Column ss:Width="110"/>""").append("\n")
                sheetHeader("PAIEMENTS — SANS NOMS (${opt.grouping.labelFr.uppercase(frLocale)})", 3)
                row(textCell("Groupe", "sHeader") + textCell("Reçus", "sHeader") + textCell("Montant ($c)", "sHeader"))
                dataset.groupedPaymentsRows.forEach { g ->
                    row(textCell(g.label) + numCell(g.count.toDouble()) + numCell(g.amount))
                }
                row(textCell("TOTAL", "sBold") + numCell(dataset.payments.size.toDouble(), "sBold") + numCell(dataset.totalPaymentsAmount, "sMoneyBold"))
            } else if (opt.groupPaymentsByPayer) {
                val colCount = 7 + (if (opt.includeReceiptRefs) 1 else 0)
                sb.append("""<Column ss:Width="65"/><Column ss:Width="75"/><Column ss:Width="145"/><Column ss:Width="175"/><Column ss:Width="60"/><Column ss:Width="95"/>""")
                if (opt.includeReceiptRefs) sb.append("""<Column ss:Width="140"/>""")
                sb.append("""<Column ss:Width="95"/>""")
                sb.append("\n")
                sheetHeader("PAIEMENTS REGROUPÉS PAR VOISIN / LOCATAIRE", colCount)
                val hdr = buildString {
                    append(textCell("Appt", "sHeader")); append(textCell("Bloc", "sHeader"))
                    append(textCell("Payeur / Locataire", "sHeader")); append(textCell("Mois concernés", "sHeader"))
                    append(textCell("Nb mois", "sHeader")); append(textCell("Mode(s)", "sHeader"))
                    if (opt.includeReceiptRefs) append(textCell("Reçus", "sHeader"))
                    append(textCell("Total ($c)", "sHeader"))
                }
                row(hdr)
                dataset.groupedByPayerPayments.forEach { gp ->
                    val r = buildString {
                        append(textCell(gp.apartmentNumber))
                        append(textCell(gp.building))
                        append(textCell(gp.payerName))
                        append(textCell(gp.monthsLabel))
                        append(numCell(gp.monthsCount.toDouble()))
                        append(textCell(gp.methodsLabel))
                        if (opt.includeReceiptRefs) append(textCell(gp.receiptRefsLabel))
                        append(numCell(gp.totalAmount))
                    }
                    row(r)
                }
                val totalCells = buildString {
                    append(textCell("TOTAL", "sBold")); append(textCell("", "sBold"))
                    append(textCell("${dataset.groupedByPayerPayments.size} payeur(s)", "sBold"))
                    append(textCell("", "sBold"))
                    append(numCell(dataset.payments.size.toDouble(), "sBold"))
                    append(textCell("", "sBold"))
                    if (opt.includeReceiptRefs) append(textCell("", "sBold"))
                    append(numCell(dataset.totalPaymentsAmount, "sMoneyBold"))
                }
                row(totalCells)
            } else {
                val colCount = 6 + (if (opt.includeReceiptRefs) 1 else 0) + (if (opt.includeNotes) 1 else 0)
                sb.append("""<Column ss:Width="80"/><Column ss:Width="65"/><Column ss:Width="145"/><Column ss:Width="75"/><Column ss:Width="85"/>""")
                if (opt.includeReceiptRefs) sb.append("""<Column ss:Width="100"/>""")
                sb.append("""<Column ss:Width="90"/>""")
                if (opt.includeNotes) sb.append("""<Column ss:Width="140"/>""")
                sb.append("\n")
                sheetHeader("DÉTAIL DES PAIEMENTS PAR VOISIN", colCount)
                val hdr = buildString {
                    append(textCell("Date", "sHeader")); append(textCell("Appt", "sHeader")); append(textCell("Voisin", "sHeader"))
                    append(textCell("Mois", "sHeader")); append(textCell("Mode", "sHeader"))
                    if (opt.includeReceiptRefs) append(textCell("Reçu", "sHeader"))
                    append(textCell("Montant ($c)", "sHeader"))
                    if (opt.includeNotes) append(textCell("Notes", "sHeader"))
                }
                row(hdr)
                dataset.payments.forEach { (p, res) ->
                    val r = buildString {
                        append(textCell(displayDateFmt.format(Date(p.paymentDate))))
                        append(textCell(res?.apartmentNumber ?: "—"))
                        append(textCell(p.payerName.trim().ifBlank { res?.occupantName() ?: "Voisin supprimé" }))
                        append(textCell(p.periodMonth))
                        append(textCell(PaymentMethod.fromName(p.method).labelFr))
                        if (opt.includeReceiptRefs) append(textCell(p.receiptRef))
                        append(numCell(p.amountPaid))
                        if (opt.includeNotes) append(textCell(p.notes))
                    }
                    row(r)
                }
            }
            sb.append("</Table></Worksheet>\n")
        }

        if (dataset.criteria.includeExtras) {
            sb.append("""<Worksheet ss:Name="Collectes"><Table>""").append("\n")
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
            if (opt.hideNames) {
                sb.append("""<Column ss:Width="200"/><Column ss:Width="120"/><Column ss:Width="110"/>""").append("\n")
                sheetHeader("IMPAYÉS — SANS NOMS", 3)
                row(textCell("Groupe", "sHeader") + textCell("Logements", "sHeader") + textCell("Total dû ($c)", "sHeader"))
                dataset.groupedArrearsRows.forEach { g ->
                    row(textCell(g.label) + numCell(g.count.toDouble()) + numCell(g.amount))
                }
                row(textCell("TOTAL", "sBold") + numCell(dataset.arrears.size.toDouble(), "sBold") + numCell(dataset.totalArrearsAmount, "sMoneyBold"))
            } else {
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
                            textCell(s.resident.occupantName()) +
                            textCell(s.resident.phone) +
                            textCell(s.unpaidMonths.joinToString(", ") { MonthUtils.formatMonthShort(it) }) +
                            numCell(s.totalArrears)
                    )
                }
                row(textCell("TOTAL", "sBold") + textCell("", "sBold") + textCell("", "sBold") + textCell("", "sBold") + textCell("", "sBold") + numCell(dataset.totalArrearsAmount, "sMoneyBold"))
            }
            sb.append("</Table></Worksheet>\n")
        }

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
        val opt = dataset.options
        val pageWidth = opt.orientation.widthPt
        val pageHeight = opt.orientation.heightPt
        val margin = 34f
        val contentWidth = pageWidth - margin * 2
        val bottomLimit = pageHeight - 48f

        val primaryColor = Color.parseColor(opt.theme.primaryHex)
        val lightBg = Color.parseColor(opt.theme.lightHex)
        val secondaryColor = Color.parseColor(opt.theme.secondaryHex)
        val slateDark = Color.rgb(17, 24, 39)
        val slateMuted = Color.rgb(107, 114, 128)
        val zebra = Color.rgb(246, 248, 247)
        val border = Color.rgb(220, 226, 224)
        val redText = if (opt.theme == ReportTheme.MINIMAL) Color.rgb(55, 65, 81) else Color.rgb(185, 28, 28)
        val greenText = if (opt.theme == ReportTheme.MINIMAL) Color.rgb(17, 24, 39) else Color.rgb(4, 120, 87)
        val amberBar = if (opt.theme == ReportTheme.MINIMAL) Color.rgb(107, 114, 128) else Color.rgb(217, 119, 6)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 17f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(230, 255, 255, 255)
            textSize = 9.2f
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryColor
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.2f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateDark
            textSize = 8.1f
        }
        val bodyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateDark
            textSize = 8.3f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slateMuted
            textSize = 7.8f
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
                    val bannerBottom = if (opt.customSubtitle.isNotBlank()) 114f else 102f
                    paint.color = primaryColor
                    c.drawRoundRect(RectF(margin, 24f, pageWidth - margin, bannerBottom), 10f, 10f, paint)
                    c.drawText(dataset.residenceName.uppercase(frLocale), margin + 16f, 48f, titlePaint)
                    var lineY = 66f
                    if (opt.customSubtitle.isNotBlank()) {
                        c.drawText(ellipsize(opt.customSubtitle.trim(), subtitlePaint, contentWidth - 32f), margin + 16f, lineY, subtitlePaint)
                        lineY += 15f
                    }
                    val modeTag = if (opt.hideNames) "Synthèse sans noms (${opt.grouping.labelFr})" else "Rapport détaillé"
                    c.drawText("Rapport comptable · ${dataset.periodLabel} · $modeTag", margin + 16f, lineY, subtitlePaint)
                    val meta = buildString {
                        if (dataset.residenceAddress.isNotBlank()) append("${dataset.residenceAddress} · ")
                        append("Généré le ${displayDateTimeFmt.format(Date(dataset.generatedAtMs))}")
                    }
                    c.drawText(ellipsize(meta, subtitlePaint, contentWidth - 32f), margin + 16f, lineY + 15f, subtitlePaint)
                    y = bannerBottom + 16f
                } else {
                    paint.color = primaryColor
                    c.drawRect(margin, 24f, pageWidth - margin, 27f, paint)
                    c.drawText("${dataset.residenceName} · ${dataset.periodLabel}", margin, 39f, mutedPaint)
                    y = 54f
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
                paint.color = lightBg
                c.drawRoundRect(RectF(margin, y, pageWidth - margin, y + 19f), 4f, 4f, paint)
                c.drawText(title, margin + 8f, y + 13f, sectionPaint)
                y += 26f
            }

            fun drawTableHeader(cols: List<Pair<String, Float>>, rightAlignLast: Boolean = true) {
                ensureSpace(22f)
                val c = canvas ?: return
                paint.color = secondaryColor
                c.drawRect(margin, y, pageWidth - margin, y + 16.5f, paint)
                var x = margin + 5f
                cols.forEachIndexed { idx, (label, width) ->
                    if (rightAlignLast && idx == cols.lastIndex) {
                        val tw = headerTextPaint.measureText(label)
                        c.drawText(label, x + width - tw - 8f, y + 11f, headerTextPaint)
                    } else {
                        c.drawText(ellipsize(label, headerTextPaint, width - 6f), x, y + 11f, headerTextPaint)
                    }
                    x += width
                }
                y += 16.5f
            }

            fun drawTableRow(
                values: List<String>,
                widths: List<Float>,
                index: Int,
                rightAlignLast: Boolean = true,
                lastColor: Int? = null
            ) {
                ensureSpace(16.5f)
                val c = canvas ?: return
                if (index % 2 == 1) {
                    paint.color = zebra
                    c.drawRect(margin, y, pageWidth - margin, y + 15f, paint)
                }
                paint.color = border
                paint.strokeWidth = 0.5f
                c.drawLine(margin, y + 15f, pageWidth - margin, y + 15f, paint)

                var x = margin + 5f
                values.forEachIndexed { idx, text ->
                    val w = widths[idx]
                    if (rightAlignLast && idx == values.lastIndex) {
                        val prevColor = bodyBoldPaint.color
                        if (lastColor != null) bodyBoldPaint.color = lastColor
                        val tw = bodyBoldPaint.measureText(text)
                        c.drawText(text, x + w - tw - 8f, y + 10.5f, bodyBoldPaint)
                        bodyBoldPaint.color = prevColor
                    } else {
                        c.drawText(ellipsize(text, bodyPaint, w - 6f), x, y + 10.5f, bodyPaint)
                    }
                    x += w
                }
                y += 15f
            }

            fun drawBarChart(title: String, items: List<Triple<String, Double, Int>>) {
                val maxVal = items.maxOfOrNull { it.second }?.takeIf { it > 0.0 } ?: return
                val totalVal = items.sumOf { it.second }.takeIf { it > 0.0 } ?: 1.0
                drawSectionTitle(title)
                val cardH = items.size * 17f + 14f
                ensureSpace(cardH + 8f)
                val c = canvas ?: return
                val cardTop = y
                paint.color = Color.WHITE
                c.drawRoundRect(RectF(margin, cardTop, pageWidth - margin, cardTop + cardH), 8f, 8f, paint)
                val strokeP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 0.8f; color = border
                }
                c.drawRoundRect(RectF(margin, cardTop, pageWidth - margin, cardTop + cardH), 8f, 8f, strokeP)
                y += 8f
                val labelW = contentWidth * 0.34f
                val valueW = contentWidth * 0.25f
                val barMaxW = contentWidth - labelW - valueW - 22f
                items.forEach { (label, value, color) ->
                    val cc = canvas ?: return@forEach
                    cc.drawText(ellipsize(label, bodyPaint, labelW - 10f), margin + 10f, y + 10f, bodyPaint)
                    val barLeft = margin + labelW
                    paint.color = lightBg
                    cc.drawRoundRect(RectF(barLeft, y + 2f, barLeft + barMaxW, y + 11f), 4f, 4f, paint)
                    val fillW = ((value / maxVal).toFloat() * barMaxW).coerceAtLeast(4f)
                    paint.color = color
                    cc.drawRoundRect(RectF(barLeft, y + 2f, barLeft + fillW, y + 11f), 4f, 4f, paint)
                    val pct = String.format(frLocale, "%.0f%%", (value / totalVal) * 100.0)
                    val valTxt = "${amountFmt.format(value)} ${dataset.currency} ($pct)"
                    val tw = bodyBoldPaint.measureText(valTxt)
                    cc.drawText(valTxt, pageWidth - margin - tw - 10f, y + 10f, bodyBoldPaint)
                    y += 17f
                }
                y = cardTop + cardH + 10f
            }

            fun drawMonthlyBarsChart(series: List<MonthlyReportPoint>) {
                if (series.isEmpty()) return
                val maxVal = series.maxOf { maxOf(it.totalIncome, it.totalExpense) }.takeIf { it > 0.0 } ?: return
                val niceMax = maxVal * 1.15
                drawSectionTitle("Diagramme mensuel · Entrées vs Dépenses")
                val chartCardH = 166f
                ensureSpace(chartCardH + 10f)
                val c = canvas ?: return
                val cardTop = y
                paint.color = Color.WHITE
                c.drawRoundRect(RectF(margin, cardTop, pageWidth - margin, cardTop + chartCardH), 8f, 8f, paint)
                val strokeP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 0.8f; color = border }
                c.drawRoundRect(RectF(margin, cardTop, pageWidth - margin, cardTop + chartCardH), 8f, 8f, strokeP)

                // Légende en haut à droite
                val legendPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slateDark; textSize = 7.4f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
                val lx = pageWidth - margin - 134f
                paint.color = greenText; c.drawRoundRect(RectF(lx, cardTop + 8f, lx + 8f, cardTop + 15f), 2f, 2f, paint)
                c.drawText("Entrées", lx + 11f, cardTop + 14.5f, legendPaint)
                paint.color = redText; c.drawRoundRect(RectF(lx + 58f, cardTop + 8f, lx + 66f, cardTop + 15f), 2f, 2f, paint)
                c.drawText("Dépenses", lx + 69f, cardTop + 14.5f, legendPaint)

                val plotLeft = margin + 48f
                val plotRight = pageWidth - margin - 14f
                val plotTop = cardTop + 26f
                val plotBottom = cardTop + chartCardH - 26f
                val plotW = plotRight - plotLeft
                val plotH = plotBottom - plotTop

                val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 0.6f; color = border
                    pathEffect = DashPathEffect(floatArrayOf(3f, 3f), 0f)
                }
                val axisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slateMuted; textSize = 6.6f }
                for (step in 0..3) {
                    val frac = step / 3f
                    val gy = plotBottom - frac * plotH
                    c.drawLine(plotLeft, gy, plotRight, gy, gridPaint)
                    val tickVal = niceMax * frac
                    val lbl = if (tickVal >= 1000) String.format(frLocale, "%.1fk", tickVal / 1000.0) else String.format(frLocale, "%.0f", tickVal)
                    val tw = axisPaint.measureText(lbl)
                    c.drawText(lbl, plotLeft - tw - 6f, gy + 2.5f, axisPaint)
                }

                val slotW = plotW / series.size.toFloat()
                val pairGap = 2f
                val barW = ((slotW * 0.66f) - pairGap).div(2f).coerceIn(4f, 18f)
                val valLblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 6.0f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }

                series.forEachIndexed { idx, pt ->
                    val cx = plotLeft + slotW * idx + slotW / 2f
                    val incH = ((pt.totalIncome / niceMax).toFloat() * plotH).coerceAtLeast(if (pt.totalIncome > 0) 2f else 0f)
                    val expH = ((pt.totalExpense / niceMax).toFloat() * plotH).coerceAtLeast(if (pt.totalExpense > 0) 2f else 0f)

                    if (incH > 0f) {
                        val rect = RectF(cx - barW - pairGap / 2f, plotBottom - incH, cx - pairGap / 2f, plotBottom)
                        paint.color = greenText
                        c.drawRoundRect(rect, 2.5f, 2.5f, paint)
                        if (series.size <= 8) {
                            val t = String.format(frLocale, "%.0f", pt.totalIncome)
                            valLblPaint.color = greenText
                            c.drawText(t, rect.centerX() - valLblPaint.measureText(t) / 2f, rect.top - 3f, valLblPaint)
                        }
                    }
                    if (expH > 0f) {
                        val rect = RectF(cx + pairGap / 2f, plotBottom - expH, cx + pairGap / 2f + barW, plotBottom)
                        paint.color = redText
                        c.drawRoundRect(rect, 2.5f, 2.5f, paint)
                        if (series.size <= 8) {
                            val t = String.format(frLocale, "%.0f", pt.totalExpense)
                            valLblPaint.color = redText
                            c.drawText(t, rect.centerX() - valLblPaint.measureText(t) / 2f, rect.top - 3f, valLblPaint)
                        }
                    }

                    val mLbl = ellipsize(pt.shortLabel, axisPaint, slotW - 2f)
                    c.drawText(mLbl, cx - axisPaint.measureText(mLbl) / 2f, plotBottom + 13f, axisPaint)
                }

                // Ligne de base
                paint.color = slateMuted; paint.strokeWidth = 0.8f
                c.drawLine(plotLeft, plotBottom, plotRight, plotBottom, paint)
                y = cardTop + chartCardH + 10f
            }

            fun drawCashflowCurveChart(series: List<MonthlyReportPoint>) {
                if (series.size < 2) return
                val allVals = series.flatMap { listOf(it.totalIncome, it.totalExpense, it.cumulativeNet, 0.0) }
                val rawMin = allVals.minOrNull() ?: 0.0
                val rawMax = allVals.maxOrNull() ?: 1.0
                val span = (rawMax - rawMin).takeIf { it > 0.01 } ?: 1.0
                val niceMin = if (rawMin < 0) rawMin * 1.1 else 0.0
                val niceMax = rawMax + span * 0.14
                val ySpan = (niceMax - niceMin).takeIf { it > 0.01 } ?: 1.0

                drawSectionTitle("Courbe d'évolution · Trésorerie & flux cumulés")
                val chartCardH = 168f
                ensureSpace(chartCardH + 10f)
                val c = canvas ?: return
                val cardTop = y
                paint.color = Color.WHITE
                c.drawRoundRect(RectF(margin, cardTop, pageWidth - margin, cardTop + chartCardH), 8f, 8f, paint)
                val strokeBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 0.8f; color = border }
                c.drawRoundRect(RectF(margin, cardTop, pageWidth - margin, cardTop + chartCardH), 8f, 8f, strokeBorder)

                // Légende
                val legendPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slateDark; textSize = 7.3f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
                val lx = pageWidth - margin - 208f
                paint.color = greenText; c.drawCircle(lx + 4f, cardTop + 12f, 3.2f, paint); c.drawText("Entrées", lx + 10f, cardTop + 14.5f, legendPaint)
                paint.color = redText; c.drawCircle(lx + 62f, cardTop + 12f, 3.2f, paint); c.drawText("Dépenses", lx + 68f, cardTop + 14.5f, legendPaint)
                paint.color = primaryColor; c.drawCircle(lx + 126f, cardTop + 12f, 3.2f, paint); c.drawText("Solde cumulé", lx + 132f, cardTop + 14.5f, legendPaint)

                val plotLeft = margin + 48f
                val plotRight = pageWidth - margin - 16f
                val plotTop = cardTop + 26f
                val plotBottom = cardTop + chartCardH - 26f
                val plotW = plotRight - plotLeft
                val plotH = plotBottom - plotTop

                fun xFor(i: Int): Float = plotLeft + (i.toFloat() / (series.size - 1).coerceAtLeast(1)) * plotW
                fun yFor(v: Double): Float = plotBottom - (((v - niceMin) / ySpan).toFloat() * plotH)

                val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 0.6f; color = border
                    pathEffect = DashPathEffect(floatArrayOf(3f, 3f), 0f)
                }
                val axisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slateMuted; textSize = 6.6f }
                for (step in 0..3) {
                    val frac = step / 3f
                    val tickVal = niceMin + ySpan * frac
                    val gy = yFor(tickVal)
                    c.drawLine(plotLeft, gy, plotRight, gy, gridPaint)
                    val lbl = if (kotlin.math.abs(tickVal) >= 1000) String.format(frLocale, "%.1fk", tickVal / 1000.0) else String.format(frLocale, "%.0f", tickVal)
                    c.drawText(lbl, plotLeft - axisPaint.measureText(lbl) - 6f, gy + 2.5f, axisPaint)
                }

                fun smoothPath(values: List<Double>): Path {
                    val path = Path()
                    values.forEachIndexed { idx, v ->
                        val px = xFor(idx); val py = yFor(v)
                        if (idx == 0) path.moveTo(px, py)
                        else {
                            val prevX = xFor(idx - 1); val prevY = yFor(values[idx - 1])
                            val midX = (prevX + px) / 2f
                            path.cubicTo(midX, prevY, midX, py, px, py)
                        }
                    }
                    return path
                }

                // Aire douce sous la courbe Entrées
                val incValues = series.map { it.totalIncome }
                val incPath = smoothPath(incValues)
                val areaPath = Path(incPath).apply {
                    lineTo(xFor(series.lastIndex), yFor(0.0).coerceIn(plotTop, plotBottom))
                    lineTo(xFor(0), yFor(0.0).coerceIn(plotTop, plotBottom))
                    close()
                }
                val areaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    shader = LinearGradient(
                        0f, plotTop, 0f, plotBottom,
                        Color.argb(65, Color.red(greenText), Color.green(greenText), Color.blue(greenText)),
                        Color.argb(5, Color.red(greenText), Color.green(greenText), Color.blue(greenText)),
                        Shader.TileMode.CLAMP
                    )
                }
                c.drawPath(areaPath, areaPaint)

                // Lignes lissées
                val incLine = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.0f; color = greenText }
                val expLine = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.8f; color = redText }
                val cumLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 2.0f; color = primaryColor
                    pathEffect = DashPathEffect(floatArrayOf(5f, 3f), 0f)
                }
                c.drawPath(incPath, incLine)
                c.drawPath(smoothPath(series.map { it.totalExpense }), expLine)
                c.drawPath(smoothPath(series.map { it.cumulativeNet }), cumLine)

                // Marqueurs circulaires + étiquettes axe X
                series.forEachIndexed { idx, pt ->
                    val px = xFor(idx)
                    listOf(pt.totalIncome to greenText, pt.totalExpense to redText, pt.cumulativeNet to primaryColor).forEach { (v, clr) ->
                        val py = yFor(v)
                        paint.color = clr; c.drawCircle(px, py, 2.8f, paint)
                        paint.color = Color.WHITE; c.drawCircle(px, py, 1.3f, paint)
                    }
                    val lbl = pt.shortLabel
                    c.drawText(lbl, px - axisPaint.measureText(lbl) / 2f, plotBottom + 13f, axisPaint)
                }
                y = cardTop + chartCardH + 10f
            }

            fun drawIncomeDonutChart() {
                if (dataset.totalIncome <= 0.0) return
                val slices = buildList {
                    if (dataset.totalMonthlyIncome > 0.0) add(Triple("Mensualités", dataset.totalMonthlyIncome, greenText))
                    if (dataset.totalExtraIncome > 0.0) add(Triple("Extras", dataset.totalExtraIncome, amberBar))
                    if (dataset.totalOtherIncome > 0.0) add(Triple("Autres recettes", dataset.totalOtherIncome, secondaryColor))
                }
                if (slices.isEmpty()) return
                drawSectionTitle("Répartition des entrées (Camembert)")
                val cardH = 128f
                ensureSpace(cardH + 10f)
                val c = canvas ?: return
                val cardTop = y
                paint.color = Color.WHITE
                c.drawRoundRect(RectF(margin, cardTop, pageWidth - margin, cardTop + cardH), 8f, 8f, paint)
                val strokeBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 0.8f; color = border }
                c.drawRoundRect(RectF(margin, cardTop, pageWidth - margin, cardTop + cardH), 8f, 8f, strokeBorder)

                val cx = margin + 84f
                val cy = cardTop + cardH / 2f
                val radius = 42f
                val arcRect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
                val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 17f }
                var startAngle = -90f
                slices.forEach { (_, amt, clr) ->
                    val sweep = ((amt / dataset.totalIncome).toFloat() * 360f).coerceAtLeast(1.5f)
                    ringPaint.color = clr
                    c.drawArc(arcRect, startAngle, sweep - 1.2f, false, ringPaint)
                    startAngle += sweep
                }
                // Texte centré dans l'anneau
                val centerLbl = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slateMuted; textSize = 6.8f; textAlign = Paint.Align.CENTER }
                val centerVal = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slateDark; textSize = 9.0f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); textAlign = Paint.Align.CENTER }
                c.drawText("TOTAL ENTRÉES", cx, cy - 3f, centerLbl)
                c.drawText(ellipsize("${amountFmt.format(dataset.totalIncome)} ${dataset.currency}", centerVal, 62f), cx, cy + 9f, centerVal)

                // Légende détaillée à droite
                var ly = cardTop + 34f
                val lx = margin + 158f
                slices.forEach { (label, amt, clr) ->
                    val pct = String.format(frLocale, "%.1f %%", (amt / dataset.totalIncome) * 100.0)
                    paint.color = clr
                    c.drawRoundRect(RectF(lx, ly - 8f, lx + 10f, ly + 2f), 2.5f, 2.5f, paint)
                    c.drawText(label, lx + 16f, ly, bodyBoldPaint)
                    val amtStr = "${amountFmt.format(amt)} ${dataset.currency}  ($pct)"
                    val tw = bodyBoldPaint.measureText(amtStr)
                    c.drawText(amtStr, pageWidth - margin - tw - 16f, ly, bodyBoldPaint)
                    paint.color = lightBg
                    val barW = (pageWidth - margin - 16f) - (lx + 16f)
                    c.drawRoundRect(RectF(lx + 16f, ly + 5f, lx + 16f + barW, ly + 9f), 2f, 2f, paint)
                    paint.color = clr
                    c.drawRoundRect(RectF(lx + 16f, ly + 5f, lx + 16f + (barW * (amt / dataset.totalIncome).toFloat()).coerceAtLeast(3f), ly + 9f), 2f, 2f, paint)
                    ly += 28f
                }
                y = cardTop + cardH + 10f
            }

            fun money(v: Double): String = "${amountFmt.format(v)} ${dataset.currency}"

            fun drawGroupedSection(title: String, rows: List<GroupedFinancialRow>, color: Int) {
                drawSectionTitle(title)
                if (rows.isEmpty()) {
                    ensureSpace(16f)
                    canvas?.drawText("Aucune donnée sur cette période.", margin + 6f, y + 10f, mutedPaint)
                    y += 18f
                } else {
                    val cols = listOf("Groupe" to contentWidth * 0.56f, "Nombre" to contentWidth * 0.16f, "Montant" to contentWidth * 0.28f)
                    drawTableHeader(cols)
                    rows.forEachIndexed { i, g ->
                        drawTableRow(listOf(g.label, "${g.count}", money(g.amount)), cols.map { it.second }, i, lastColor = color)
                    }
                    y += 10f
                }
            }

            fun drawDetailedLedgerSection(title: String, entries: List<LedgerEntryEntity>, isIncome: Boolean) {
                drawSectionTitle("$title (${entries.size})")
                if (entries.isEmpty()) {
                    ensureSpace(16f)
                    canvas?.drawText("Aucune écriture sur cette période.", margin + 6f, y + 10f, mutedPaint)
                    y += 18f
                    return
                }
                val dateW = 60f
                val modeW = 72f
                val refW = if (opt.includeReceiptRefs) 76f else 0f
                val amtW = 86f
                val catW = 88f
                val titleW = contentWidth - dateW - modeW - refW - amtW - catW

                val cols = buildList {
                    add("Date" to dateW)
                    add("Intitulé" to titleW)
                    add("Catégorie" to catW)
                    add("Mode" to modeW)
                    if (opt.includeReceiptRefs) add("Réf." to refW)
                    add("Montant" to amtW)
                }
                drawTableHeader(cols)
                entries.forEachIndexed { i, e ->
                    val labelTitle = if (opt.includeNotes && e.description.isNotBlank()) {
                        "${e.title} — ${e.description}"
                    } else e.title
                    val vals = buildList {
                        add(displayDateFmt.format(Date(e.entryDate)))
                        add(labelTitle)
                        add(LedgerCategoryResolver.labelFor(e.category, dataset.customCategories))
                        add(PaymentMethod.fromName(e.method).labelFr)
                        if (opt.includeReceiptRefs) add(e.receiptRef.ifBlank { "—" })
                        add((if (isIncome) "+" else "-") + money(e.amount))
                    }
                    drawTableRow(vals, cols.map { it.second }, i, lastColor = if (isIncome) greenText else redText)
                }
                y += 10f
            }

            startPage(isFirst = true)

            if (dataset.criteria.includeSummary) {
                val c = canvas!!
                val gap = 8f
                val cardW = (contentWidth - gap * 3) / 4f
                val cards = listOf(
                    Triple("TOTAL ENTRÉES", money(dataset.totalIncome), greenText),
                    Triple("DÉPENSES", money(dataset.totalExpense), redText),
                    Triple("SOLDE NET", money(dataset.netBalance), if (dataset.netBalance >= 0) primaryColor else redText),
                    if (dataset.criteria.includeArrears) {
                        Triple("IMPAYÉS", money(dataset.totalArrearsAmount), amberBar)
                    } else {
                        Triple("EXTRAS", money(dataset.totalExtraIncome), amberBar)
                    }
                )
                cards.forEachIndexed { idx, (label, value, color) ->
                    val left = margin + idx * (cardW + gap)
                    paint.color = lightBg
                    c.drawRoundRect(RectF(left, y, left + cardW, y + 54f), 7f, 7f, paint)
                    // Bande d'accent supérieure
                    paint.color = color
                    c.drawRoundRect(RectF(left, y, left + cardW, y + 4.5f), 2f, 2f, paint)
                    c.drawText(label, left + 8f, y + 19f, mutedPaint)
                    val valPaint = Paint(bodyBoldPaint).apply {
                        this.color = color
                        textSize = 11.4f
                    }
                    c.drawText(ellipsize(value, valPaint, cardW - 14f), left + 8f, y + 38f, valPaint)
                    val subHint = when (idx) {
                        0 -> "${dataset.monthlyIncomeEntries.size + dataset.extraIncomeEntries.size + dataset.otherIncomeEntries.size} entrée(s)"
                        1 -> "${dataset.expenseEntries.size} écriture(s)"
                        2 -> if (dataset.netBalance >= 0) "Excédent" else "Déficit"
                        else -> if (dataset.criteria.includeArrears) "${dataset.arrears.size} logement(s)" else "Collectes"
                    }
                    c.drawText(subHint, left + 8f, y + 49f, Paint(mutedPaint).apply { textSize = 6.8f })
                }
                y += 64f

                // Tableau récapitulatif synthétique (Recettes / Entrées / Dépenses / Solde)
                drawSectionTitle("Résumé récapitulatif de la période")
                val recapCols = listOf(
                    "Rubrique" to contentWidth * 0.48f,
                    "Opérations" to contentWidth * 0.16f,
                    "Part / Ratio" to contentWidth * 0.14f,
                    "Montant" to contentWidth * 0.22f
                )
                drawTableHeader(recapCols)
                val incDenom = dataset.totalIncome.takeIf { it > 0.0 } ?: 1.0
                val recapRows = listOf(
                    Triple("Recettes mensualités", "${dataset.monthlyIncomeEntries.size}" to String.format(frLocale, "%.0f %%", (dataset.totalMonthlyIncome / incDenom) * 100.0), money(dataset.totalMonthlyIncome) to greenText),
                    Triple("Recettes extras (collectes)", "${dataset.extraIncomeEntries.size}" to String.format(frLocale, "%.0f %%", (dataset.totalExtraIncome / incDenom) * 100.0), money(dataset.totalExtraIncome) to amberBar),
                    Triple("Autres recettes", "${dataset.otherIncomeEntries.size}" to String.format(frLocale, "%.0f %%", (dataset.totalOtherIncome / incDenom) * 100.0), money(dataset.totalOtherIncome) to secondaryColor),
                    Triple("TOTAL ENTRÉES / RECETTES", "${dataset.monthlyIncomeEntries.size + dataset.extraIncomeEntries.size + dataset.otherIncomeEntries.size}" to "100 %", money(dataset.totalIncome) to greenText),
                    Triple("TOTAL DÉPENSES", "${dataset.expenseEntries.size}" to (if (dataset.totalIncome > 0.0) String.format(frLocale, "%.0f %%", (dataset.totalExpense / dataset.totalIncome) * 100.0) else "—"), "-${money(dataset.totalExpense)}" to redText),
                    Triple("SOLDE NET (ENTRÉES − DÉPENSES)", "—" to (if (dataset.netBalance >= 0) "Excédent" else "Déficit"), money(dataset.netBalance) to (if (dataset.netBalance >= 0) primaryColor else redText))
                )
                recapRows.forEachIndexed { idx, (label, meta, amtPair) ->
                    drawTableRow(
                        listOf(label, meta.first, meta.second, amtPair.first),
                        recapCols.map { it.second },
                        idx,
                        lastColor = amtPair.second
                    )
                }
                y += 10f

                // Graphiques sélectionnés par l'utilisateur
                val activeCharts = opt.activeCharts
                if (ReportChartType.MONTHLY_BARS in activeCharts && dataset.monthlySeries.isNotEmpty()) {
                    drawMonthlyBarsChart(dataset.monthlySeries)
                }
                if (ReportChartType.CASHFLOW_CURVE in activeCharts && dataset.monthlySeries.size >= 2) {
                    drawCashflowCurveChart(dataset.monthlySeries)
                }
                if (ReportChartType.INCOME_DONUT in activeCharts && dataset.totalIncome > 0.0) {
                    drawIncomeDonutChart()
                }
                if (ReportChartType.EXPENSE_BARS in activeCharts && dataset.expenseByCategory.isNotEmpty()) {
                    drawBarChart(
                        "Ventilation des dépenses par catégorie",
                        dataset.expenseByCategory.take(8).map { (cat, amt) -> Triple(cat.labelFr, amt, primaryColor) }
                    )
                }
            }

            if (opt.includeBlockBreakdown && dataset.blockSummaries.isNotEmpty()) {
                drawSectionTitle("Ventilation financière par bloc")
                val cols = listOf(
                    "Bloc" to contentWidth * 0.24f,
                    "Log." to contentWidth * 0.08f,
                    "Mensualités" to contentWidth * 0.17f,
                    "Extras" to contentWidth * 0.16f,
                    "Total enc." to contentWidth * 0.18f,
                    "Impayés" to contentWidth * 0.17f
                )
                drawTableHeader(cols)
                dataset.blockSummaries.forEachIndexed { i, b ->
                    drawTableRow(
                        listOf(
                            b.blockName,
                            "${b.residentCount}",
                            money(b.monthlyPaid),
                            money(b.extraPaid),
                            money(b.totalPaid),
                            money(b.arrearsAmount)
                        ),
                        cols.map { it.second },
                        i,
                        lastColor = if (b.arrearsAmount > 0.0) redText else greenText
                    )
                }
                y += 10f
            }

            if (dataset.criteria.includeMonthlyIncome) {
                if (opt.hideNames) {
                    drawGroupedSection("Recettes mensualités (${opt.grouping.labelFr})", dataset.groupedMonthlyRows, greenText)
                } else {
                    drawDetailedLedgerSection("Recettes mensualités", dataset.monthlyIncomeEntries, true)
                }
            }

            if (dataset.criteria.includeExtraIncome) {
                if (opt.hideNames) {
                    drawGroupedSection("Recettes extras (${opt.grouping.labelFr})", dataset.groupedExtraRows, amberBar)
                } else {
                    drawDetailedLedgerSection("Recettes extras", dataset.extraIncomeEntries, true)
                }
            }

            if (dataset.criteria.includeOtherIncome && (dataset.otherIncomeEntries.isNotEmpty() || !opt.hideNames)) {
                if (opt.hideNames) {
                    drawGroupedSection("Autres recettes (${opt.grouping.labelFr})", dataset.groupedOtherRows, secondaryColor)
                } else {
                    drawDetailedLedgerSection("Autres recettes", dataset.otherIncomeEntries, true)
                }
            }

            if (dataset.criteria.includeExpenses) {
                if (opt.hideNames) {
                    drawGroupedSection("Dépenses (${opt.grouping.labelFr})", dataset.groupedExpenseRows, redText)
                } else {
                    drawDetailedLedgerSection("Dépenses", dataset.expenseEntries, false)
                }
            }

            if (dataset.criteria.includePayments) {
                if (opt.hideNames) {
                    drawGroupedSection("Paiements mensualités — sans noms (${opt.grouping.labelFr})", dataset.groupedPaymentsRows, greenText)
                } else if (opt.groupPaymentsByPayer) {
                    drawSectionTitle("Paiements regroupés par voisin / locataire (${dataset.groupedByPayerPayments.size} ligne(s))")
                    if (dataset.groupedByPayerPayments.isEmpty()) {
                        ensureSpace(16f)
                        canvas?.drawText("Aucun paiement enregistré sur cette période.", margin + 6f, y + 10f, mutedPaint)
                        y += 18f
                    } else {
                        val cols = listOf(
                            "Appt" to 46f,
                            "Bloc" to 58f,
                            "Payeur / Locataire" to contentWidth * 0.25f,
                            "Mois concernés" to contentWidth - 236f - contentWidth * 0.25f,
                            "Mode" to 56f,
                            "Total" to 76f
                        )
                        drawTableHeader(cols)
                        dataset.groupedByPayerPayments.forEachIndexed { i, gp ->
                            drawTableRow(
                                listOf(
                                    gp.apartmentNumber,
                                    gp.building,
                                    gp.payerName,
                                    gp.monthsLabel,
                                    gp.methodsLabel,
                                    money(gp.totalAmount)
                                ),
                                cols.map { it.second },
                                i,
                                lastColor = greenText
                            )
                        }
                        y += 10f
                    }
                } else {
                    drawSectionTitle("Détail des paiements par voisin (${dataset.payments.size})")
                    if (dataset.payments.isEmpty()) {
                        ensureSpace(16f)
                        canvas?.drawText("Aucun paiement enregistré sur cette période.", margin + 6f, y + 10f, mutedPaint)
                        y += 18f
                    } else {
                        val cols = listOf(
                            "Date" to 60f,
                            "Appt" to 46f,
                            "Bloc" to 62f,
                            "Voisin" to contentWidth - 368f,
                            "Mois" to 56f,
                            "Mode" to 64f,
                            "Montant" to 80f
                        )
                        drawTableHeader(cols)
                        dataset.payments.forEachIndexed { i, (p, res) ->
                            drawTableRow(
                                listOf(
                                    displayDateFmt.format(Date(p.paymentDate)),
                                    res?.apartmentNumber ?: "—",
                                    res?.building ?: "—",
                                    p.payerName.trim().ifBlank { res?.occupantName() ?: "Supprimé" },
                                    p.periodMonth,
                                    PaymentMethod.fromName(p.method).labelFr,
                                    money(p.amountPaid)
                                ),
                                cols.map { it.second },
                                i,
                                lastColor = greenText
                            )
                        }
                        y += 10f
                    }
                }
            }

            if (dataset.criteria.includeExtras) {
                drawSectionTitle("État des collectes hors mensualités (${dataset.extras.size})")
                if (dataset.extras.isEmpty()) {
                    ensureSpace(16f)
                    canvas?.drawText("Aucune collecte exceptionnelle sur cette période.", margin + 6f, y + 10f, mutedPaint)
                    y += 18f
                } else {
                    val cols = listOf(
                        "Titre" to contentWidth * 0.36f,
                        "Catégorie" to contentWidth * 0.22f,
                        "Urgence" to contentWidth * 0.14f,
                        "Collecté / Budget" to contentWidth * 0.28f
                    )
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
                    y += 10f
                }
            }

            if (dataset.criteria.includeArrears) {
                if (opt.hideNames) {
                    drawGroupedSection("Impayés cumulés — sans noms (${money(dataset.totalArrearsAmount)})", dataset.groupedArrearsRows, redText)
                } else {
                    drawSectionTitle("Impayés cumulés (${dataset.arrears.size} logement(s) · ${money(dataset.totalArrearsAmount)})")
                    if (dataset.arrears.isEmpty()) {
                        ensureSpace(16f)
                        canvas?.drawText("Aucun impayé actuellement.", margin + 6f, y + 10f, mutedPaint)
                        y += 18f
                    } else {
                        val cols = listOf(
                            "Appt" to 52f,
                            "Bloc" to 64f,
                            "Voisin" to contentWidth * 0.26f,
                            "Mois impayés" to contentWidth - 198f - contentWidth * 0.26f,
                            "Dû" to 82f
                        )
                        drawTableHeader(cols)
                        dataset.arrears.forEachIndexed { i, s ->
                            drawTableRow(
                                listOf(
                                    s.resident.apartmentNumber,
                                    s.resident.building,
                                    s.resident.occupantName(),
                                    s.unpaidMonths.joinToString(", ") { MonthUtils.formatMonthShort(it) },
                                    money(s.totalArrears)
                                ),
                                cols.map { it.second },
                                i,
                                lastColor = redText
                            )
                        }
                        y += 10f
                    }
                }
            }

            if (opt.includeSignatures) {
                ensureSpace(80f)
                y += 10f
                val c = canvas!!
                val boxW = (contentWidth - 20f) / 2f
                listOf("Le Syndic / Administrateur", "Contrôleur / Conseil syndical").forEachIndexed { idx, label ->
                    val left = margin + idx * (boxW + 20f)
                    paint.color = lightBg
                    c.drawRoundRect(RectF(left, y, left + boxW, y + 60f), 6f, 6f, paint)
                    c.drawText(label, left + 10f, y + 16f, bodyBoldPaint)
                    c.drawText("Nom, signature et cachet :", left + 10f, y + 30f, mutedPaint)
                }
            }

            currentPage?.let { page ->
                val fc = page.canvas
                paint.color = border
                paint.strokeWidth = 0.7f
                fc.drawLine(margin, pageHeight - 36f, pageWidth - margin, pageHeight - 36f, paint)
                fc.drawText(
                    "${dataset.residenceName} · ${if (opt.hideNames) "Synthèse anonyme" else "Rapport comptable confidentiel"}",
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
        if (maxWidth <= 0f || paint.measureText(text) <= maxWidth) return text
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
        return runCatching { Base64.encodeToString(file.readBytes(), Base64.NO_WRAP) }.getOrNull()
    }

    fun shareReport(context: Context, report: GeneratedReport): Boolean {
        return runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", report.file)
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
                report.file.inputStream().use { input -> input.copyTo(output) }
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
