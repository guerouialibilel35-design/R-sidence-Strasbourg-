package com.example.util

import com.example.data.model.AccountingCategoryGroup
import com.example.data.model.AttachmentEntity
import com.example.data.model.LedgerCategory
import com.example.data.model.LedgerEntryEntity
import com.example.data.model.LedgerType
import com.example.data.model.PaymentMethod
import java.util.Calendar
import java.util.Locale

enum class CaissePeriodMode(val labelFr: String) {
    TOUS("Tous"),
    PAR_MOIS("Par mois"),
    ENTRE_DATES("Entre 2 dates")
}

enum class CaisseTypeFilter(val labelFr: String) {
    TOUT("Tout"),
    MENSUALITES("Mensualités"),
    DEPENSES("Dépenses")
}

data class CaisseMonthGroup(
    val monthKey: String,
    val monthLabel: String,
    val entries: List<LedgerEntryEntity>,
    val totalIncome: Double,
    val totalExpense: Double
) {
    val netBalance: Double get() = totalIncome - totalExpense
}

data class CaisseReport(
    val monthGroups: List<CaisseMonthGroup>,
    val totalIncome: Double,
    val totalExpense: Double,
    val totalCount: Int
) {
    val netBalance: Double get() = totalIncome - totalExpense
}

/** Ligne pré-formatée pour éviter tout formatage de date/montant pendant le défilement. */
data class CaisseEntryRow(
    val entry: LedgerEntryEntity,
    val isIncome: Boolean,
    val category: LedgerCategory,
    val tagLabel: String,
    val subtitle: String,
    val formattedAmount: String,
    val attachmentCount: Int
)

data class CaisseMonthSectionData(
    val monthKey: String,
    val monthLabel: String,
    val countLabel: String,
    val incomeLabel: String,
    val expenseLabel: String,
    val balanceLabel: String,
    val isBalancePositive: Boolean,
    val rows: List<CaisseEntryRow>
)

data class CaisseDisplayModel(
    val sections: List<CaisseMonthSectionData>,
    val totalIncomeLabel: String,
    val totalExpenseLabel: String,
    val netBalanceLabel: String,
    val totalCount: Int,
    val availableMonths: List<String>
)

object CaisseHelper {

    /**
     * Filtre les écritures de caisse (mensualités + dépenses uniquement) selon le mode de période
     * et le type d'opération, puis les regroupe par mois du plus récent au plus ancien.
     * Réutilise une unique instance Calendar pour minimiser les allocations mémoire.
     */
    fun buildCaisseReport(
        allLedgerEntries: List<LedgerEntryEntity>,
        periodMode: CaissePeriodMode,
        selectedMonthKey: String,
        startDateMillis: Long,
        endDateMillis: Long,
        typeFilter: CaisseTypeFilter
    ): CaisseReport {
        val (rangeStart, rangeEnd) = when (periodMode) {
            CaissePeriodMode.TOUS -> Long.MIN_VALUE to Long.MAX_VALUE
            CaissePeriodMode.PAR_MOIS ->
                DateHelper.startOfMonthMillis(selectedMonthKey) to DateHelper.endOfMonthMillis(selectedMonthKey)
            CaissePeriodMode.ENTRE_DATES -> {
                val lo = minOf(startDateMillis, endDateMillis)
                val hi = maxOf(startDateMillis, endDateMillis)
                DateHelper.startOfDayMillis(lo) to DateHelper.endOfDayMillis(hi)
            }
        }

        val cal = Calendar.getInstance()
        val buckets = HashMap<String, MutableList<LedgerEntryEntity>>()
        var totalIncome = 0.0
        var totalExpense = 0.0
        var totalCount = 0

        for (entry in allLedgerEntries) {
            if (entry.isDeleted) continue
            val isExpense = entry.type == LedgerType.DEPENSE.name
            val isMonthlyIncome = !isExpense && entry.category == LedgerCategory.COTISATION.name
            if (!isExpense && !isMonthlyIncome) continue

            val matchesType = when (typeFilter) {
                CaisseTypeFilter.TOUT -> true
                CaisseTypeFilter.MENSUALITES -> isMonthlyIncome
                CaisseTypeFilter.DEPENSES -> isExpense
            }
            if (!matchesType) continue

            val dateMs = entry.entryDate
            if (dateMs < rangeStart || dateMs > rangeEnd) continue

            val mk = monthKeyFast(cal, dateMs)
            buckets.getOrPut(mk) { ArrayList() }.add(entry)
            if (isExpense) totalExpense += entry.amount else totalIncome += entry.amount
            totalCount++
        }

        val grouped = buckets.entries
            .sortedByDescending { it.key }
            .map { (monthKey, items) ->
                items.sortByDescending { it.entryDate }
                var income = 0.0
                var expense = 0.0
                for (it in items) {
                    if (it.type == LedgerType.RECETTE.name) income += it.amount else expense += it.amount
                }
                CaisseMonthGroup(
                    monthKey = monthKey,
                    monthLabel = MonthUtils.formatMonthLabel(monthKey),
                    entries = items,
                    totalIncome = income,
                    totalExpense = expense
                )
            }

        return CaisseReport(
            monthGroups = grouped,
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            totalCount = totalCount
        )
    }

    /** Construit en une seule passe le modèle prêt à afficher (chaînes pré-formatées + compteurs O(1)). */
    fun buildDisplayModel(
        allLedgerEntries: List<LedgerEntryEntity>,
        attachments: List<AttachmentEntity>,
        currency: String,
        periodMode: CaissePeriodMode,
        selectedMonthKey: String,
        startDateMillis: Long,
        endDateMillis: Long,
        typeFilter: CaisseTypeFilter
    ): CaisseDisplayModel {
        val report = buildCaisseReport(
            allLedgerEntries = allLedgerEntries,
            periodMode = periodMode,
            selectedMonthKey = selectedMonthKey,
            startDateMillis = startDateMillis,
            endDateMillis = endDateMillis,
            typeFilter = typeFilter
        )

        val attachCounts = HashMap<String, Int>()
        for (att in attachments) {
            if (!att.isDeleted && att.ownerType == "LEDGER") {
                attachCounts[att.ownerSyncId] = (attachCounts[att.ownerSyncId] ?: 0) + 1
            }
        }

        val sections = report.monthGroups.map { group ->
            val rows = group.entries.map { entry ->
                val isIncome = entry.type == LedgerType.RECETTE.name
                val cat = LedgerCategory.fromName(entry.category)
                val method = PaymentMethod.fromName(entry.method)
                CaisseEntryRow(
                    entry = entry,
                    isIncome = isIncome,
                    category = cat,
                    tagLabel = if (isIncome) "Mensualité" else cat.labelFr,
                    subtitle = "${Formatters.dateShort(entry.entryDate)} · ${method.labelFr}",
                    formattedAmount = Formatters.signedMoney(entry.amount, isIncome, currency),
                    attachmentCount = attachCounts[entry.syncId] ?: 0
                )
            }
            CaisseMonthSectionData(
                monthKey = group.monthKey,
                monthLabel = group.monthLabel,
                countLabel = "${group.entries.size} op.",
                incomeLabel = Formatters.signedMoney(group.totalIncome, isIncome = true, currency = currency),
                expenseLabel = Formatters.signedMoney(group.totalExpense, isIncome = false, currency = currency),
                balanceLabel = Formatters.money(group.netBalance, currency),
                isBalancePositive = group.netBalance >= 0.0,
                rows = rows
            )
        }

        return CaisseDisplayModel(
            sections = sections,
            totalIncomeLabel = Formatters.signedMoney(report.totalIncome, isIncome = true, currency = currency),
            totalExpenseLabel = Formatters.signedMoney(report.totalExpense, isIncome = false, currency = currency),
            netBalanceLabel = Formatters.money(report.netBalance, currency),
            totalCount = report.totalCount,
            availableMonths = availableMonthKeys(allLedgerEntries)
        )
    }

    /** Retourne tous les mois présents dans les écritures de caisse (mensualités + dépenses), plus le mois courant. */
    fun availableMonthKeys(allLedgerEntries: List<LedgerEntryEntity>): List<String> {
        val cal = Calendar.getInstance()
        val set = HashSet<String>()
        set.add(MonthUtils.currentMonthKey())
        for (entry in allLedgerEntries) {
            if (entry.isDeleted) continue
            val group = AccountingCategoryGroup.of(entry)
            if (group == AccountingCategoryGroup.MENSUALITES || group == AccountingCategoryGroup.DEPENSES) {
                set.add(monthKeyFast(cal, entry.entryDate))
            }
        }
        return set.sortedDescending()
    }

    private fun monthKeyFast(cal: Calendar, millis: Long): String {
        cal.timeInMillis = millis
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        return String.format(Locale.US, "%04d-%02d", y, m)
    }
}
