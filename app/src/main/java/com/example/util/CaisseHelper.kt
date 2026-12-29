package com.example.util

import com.example.data.model.AccountingCategoryGroup
import com.example.data.model.LedgerEntryEntity
import com.example.data.model.LedgerType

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

object CaisseHelper {

    /**
     * Filtre les écritures de caisse (mensualités + dépenses uniquement) selon le mode de période
     * et le type d'opération, puis les regroupe par mois du plus récent au plus ancien.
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

        val caisseEntries = allLedgerEntries.filter { entry ->
            if (entry.isDeleted) return@filter false
            val group = AccountingCategoryGroup.of(entry)
            val isCaisseGroup = group == AccountingCategoryGroup.MENSUALITES ||
                group == AccountingCategoryGroup.DEPENSES
            if (!isCaisseGroup) return@filter false

            val matchesType = when (typeFilter) {
                CaisseTypeFilter.TOUT -> true
                CaisseTypeFilter.MENSUALITES -> group == AccountingCategoryGroup.MENSUALITES
                CaisseTypeFilter.DEPENSES -> group == AccountingCategoryGroup.DEPENSES
            }
            if (!matchesType) return@filter false

            entry.entryDate in rangeStart..rangeEnd
        }

        val grouped = caisseEntries
            .groupBy { MonthUtils.monthKeyFromMillis(it.entryDate) }
            .entries
            .sortedByDescending { it.key }
            .map { (monthKey, items) ->
                val sortedItems = items.sortedByDescending { it.entryDate }
                val income = sortedItems.filter { it.type == LedgerType.RECETTE.name }.sumOf { it.amount }
                val expense = sortedItems.filter { it.type == LedgerType.DEPENSE.name }.sumOf { it.amount }
                CaisseMonthGroup(
                    monthKey = monthKey,
                    monthLabel = MonthUtils.formatMonthLabel(monthKey),
                    entries = sortedItems,
                    totalIncome = income,
                    totalExpense = expense
                )
            }

        val totalIncome = caisseEntries.filter { it.type == LedgerType.RECETTE.name }.sumOf { it.amount }
        val totalExpense = caisseEntries.filter { it.type == LedgerType.DEPENSE.name }.sumOf { it.amount }

        return CaisseReport(
            monthGroups = grouped,
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            totalCount = caisseEntries.size
        )
    }

    /** Retourne tous les mois présents dans les écritures de caisse (mensualités + dépenses), plus le mois courant. */
    fun availableMonthKeys(allLedgerEntries: List<LedgerEntryEntity>): List<String> {
        val fromData = allLedgerEntries
            .filter {
                !it.isDeleted && (
                    AccountingCategoryGroup.of(it) == AccountingCategoryGroup.MENSUALITES ||
                        AccountingCategoryGroup.of(it) == AccountingCategoryGroup.DEPENSES
                    )
            }
            .map { MonthUtils.monthKeyFromMillis(it.entryDate) }
        return (fromData + MonthUtils.currentMonthKey()).distinct().sortedDescending()
    }
}
