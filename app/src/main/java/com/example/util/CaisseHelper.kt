package com.example.util

import com.example.data.model.AccountingCategoryGroup
import com.example.data.model.AttachmentEntity
import com.example.data.model.CustomLedgerCategory
import com.example.data.model.LedgerCategory
import com.example.data.model.LedgerCategoryResolver
import com.example.data.model.LedgerEntryEntity
import com.example.data.model.LedgerType
import com.example.data.model.PaymentEntity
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

enum class CaisseMensualiteDateBasis(val labelFr: String, val shortLabelFr: String) {
    CALENDRIER("Calendrier (mois payé)", "Calendrier"),
    DATE_ENTREE("Date d'entrée", "Date d'entrée")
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
    val isCustomCategory: Boolean,
    val tagLabel: String,
    val subtitle: String,
    val formattedAmount: String,
    val attachmentCount: Int
)

/** Groupe de catégories similaires (ex. Mensualités, Eau, Électricité ou catégorie personnalisée) à l'intérieur d'un mois. */
data class CaisseCategoryGroupData(
    val groupKey: String,
    val categoryKey: String,
    val isIncome: Boolean,
    val category: LedgerCategory,
    val isCustomCategory: Boolean,
    val label: String,
    val count: Int,
    val countLabel: String,
    val totalAmount: Double,
    val formattedTotal: String,
    val rows: List<CaisseEntryRow>
)

/** Ligne synthétique pour le récapitulatif du mois / de la période sélectionnée. */
data class CaisseCategorySummaryItem(
    val categoryKey: String,
    val isIncome: Boolean,
    val category: LedgerCategory,
    val isCustomCategory: Boolean,
    val label: String,
    val count: Int,
    val formattedTotal: String
)

data class CaisseMonthSectionData(
    val monthKey: String,
    val monthLabel: String,
    val countLabel: String,
    val incomeLabel: String,
    val expenseLabel: String,
    val balanceLabel: String,
    val isBalancePositive: Boolean,
    val rows: List<CaisseEntryRow>,
    val categoryGroups: List<CaisseCategoryGroupData>
)

data class CaisseDisplayModel(
    val sections: List<CaisseMonthSectionData>,
    // Soldes globaux de la caisse (toujours affichés dans la carte principale)
    val globalIncomeLabel: String,
    val globalExpenseLabel: String,
    val globalNetBalanceLabel: String,
    val globalTotalCount: Int,
    // Détail uniquement sur la période / le mois sélectionné
    val periodIncomeLabel: String,
    val periodExpenseLabel: String,
    val periodNetBalanceLabel: String,
    val periodIsPositive: Boolean,
    val periodCount: Int,
    val periodIncomeCount: Int,
    val periodExpenseCount: Int,
    val periodCategorySummary: List<CaisseCategorySummaryItem>,
    val availableMonths: List<String>,
    val dateBasis: CaisseMensualiteDateBasis
)

object CaisseHelper {

    private fun resolveEffectiveMonthKey(
        entry: LedgerEntryEntity,
        isMonthlyIncome: Boolean,
        dateBasis: CaisseMensualiteDateBasis,
        paymentsById: Map<String, PaymentEntity>,
        cal: Calendar
    ): Pair<String, Boolean> {
        if (isMonthlyIncome && dateBasis == CaisseMensualiteDateBasis.CALENDRIER) {
            val linkedId = entry.linkedPaymentSyncId
            if (!linkedId.isNullOrBlank()) {
                val pm = paymentsById[linkedId]?.periodMonth?.trim()
                if (!pm.isNullOrBlank() && pm.matches(MONTH_KEY_REGEX)) {
                    return pm to true
                }
            }
        }
        return monthKeyFast(cal, entry.entryDate) to false
    }

    private fun matchesPeriod(
        monthKey: String,
        entryDateMs: Long,
        usesCalendarMonth: Boolean,
        periodMode: CaissePeriodMode,
        selectedMonthKey: String,
        rangeStart: Long,
        rangeEnd: Long
    ): Boolean {
        return when (periodMode) {
            CaissePeriodMode.TOUS -> true
            CaissePeriodMode.PAR_MOIS -> {
                if (usesCalendarMonth) {
                    monthKey == selectedMonthKey
                } else {
                    entryDateMs in rangeStart..rangeEnd
                }
            }
            CaissePeriodMode.ENTRE_DATES -> {
                if (usesCalendarMonth) {
                    val mStart = DateHelper.startOfMonthMillis(monthKey)
                    val mEnd = DateHelper.endOfMonthMillis(monthKey)
                    mStart <= rangeEnd && mEnd >= rangeStart
                } else {
                    entryDateMs in rangeStart..rangeEnd
                }
            }
        }
    }

    /**
     * Filtre les écritures de caisse (mensualités + dépenses uniquement) selon le mode de période,
     * la base de calcul (calendrier des mois payés ou date d'entrée) et le type d'opération.
     */
    fun buildCaisseReport(
        allLedgerEntries: List<LedgerEntryEntity>,
        periodMode: CaissePeriodMode,
        selectedMonthKey: String,
        startDateMillis: Long,
        endDateMillis: Long,
        typeFilter: CaisseTypeFilter,
        payments: List<PaymentEntity> = emptyList(),
        dateBasis: CaisseMensualiteDateBasis = CaisseMensualiteDateBasis.DATE_ENTREE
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

        val paymentsById = HashMap<String, PaymentEntity>()
        if (dateBasis == CaisseMensualiteDateBasis.CALENDRIER) {
            for (p in payments) {
                if (!p.isDeleted) paymentsById[p.syncId] = p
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

            val (mk, usesCalendar) = resolveEffectiveMonthKey(entry, isMonthlyIncome, dateBasis, paymentsById, cal)
            if (!matchesPeriod(mk, entry.entryDate, usesCalendar, periodMode, selectedMonthKey, rangeStart, rangeEnd)) {
                continue
            }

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

    /** Construit en une seule passe le modèle prêt à afficher (soldes globaux, récap période, regroupements par catégorie). */
    fun buildDisplayModel(
        allLedgerEntries: List<LedgerEntryEntity>,
        attachments: List<AttachmentEntity>,
        currency: String,
        periodMode: CaissePeriodMode,
        selectedMonthKey: String,
        startDateMillis: Long,
        endDateMillis: Long,
        typeFilter: CaisseTypeFilter,
        payments: List<PaymentEntity> = emptyList(),
        dateBasis: CaisseMensualiteDateBasis = CaisseMensualiteDateBasis.DATE_ENTREE,
        customCategories: List<CustomLedgerCategory> = emptyList()
    ): CaisseDisplayModel {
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

        val paymentsById = HashMap<String, PaymentEntity>()
        if (dateBasis == CaisseMensualiteDateBasis.CALENDRIER) {
            for (p in payments) {
                if (!p.isDeleted) paymentsById[p.syncId] = p
            }
        }

        val attachCounts = HashMap<String, Int>()
        for (att in attachments) {
            if (!att.isDeleted && att.ownerType == "LEDGER") {
                attachCounts[att.ownerSyncId] = (attachCounts[att.ownerSyncId] ?: 0) + 1
            }
        }

        val cal = Calendar.getInstance()
        val monthSet = HashSet<String>().apply { add(MonthUtils.currentMonthKey()) }
        val buckets = HashMap<String, MutableList<Triple<LedgerEntryEntity, String, Boolean>>>()

        // Totaux globaux de la caisse (toutes mensualités + toutes dépenses, indépendant du filtre)
        var globalIncome = 0.0
        var globalExpense = 0.0
        var globalCount = 0

        // Totaux strictement sur la période / le mois sélectionné (toutes catégories caisse de la période)
        var periodIncome = 0.0
        var periodExpense = 0.0
        var periodIncomeCount = 0
        var periodExpenseCount = 0
        val periodCategorySums = HashMap<String, Triple<String, Int, Double>>()

        for (entry in allLedgerEntries) {
            if (entry.isDeleted) continue
            val isExpense = entry.type == LedgerType.DEPENSE.name
            val isMonthlyIncome = !isExpense && entry.category == LedgerCategory.COTISATION.name
            if (!isExpense && !isMonthlyIncome) continue

            val (mk, usesCalendar) = resolveEffectiveMonthKey(entry, isMonthlyIncome, dateBasis, paymentsById, cal)
            monthSet.add(mk)

            if (isExpense) globalExpense += entry.amount else globalIncome += entry.amount
            globalCount++

            if (!matchesPeriod(mk, entry.entryDate, usesCalendar, periodMode, selectedMonthKey, rangeStart, rangeEnd)) {
                continue
            }

            // Alimenter le récapitulatif de la période sélectionnée
            val catKey = if (isMonthlyIncome) "MENSUALITES" else entry.category
            val catLabel = if (isMonthlyIncome) {
                "Mensualités"
            } else {
                LedgerCategoryResolver.labelFor(entry.category, customCategories)
            }
            val prev = periodCategorySums[catKey]
            periodCategorySums[catKey] = Triple(
                catLabel,
                (prev?.second ?: 0) + 1,
                (prev?.third ?: 0.0) + entry.amount
            )
            if (isExpense) {
                periodExpense += entry.amount
                periodExpenseCount++
            } else {
                periodIncome += entry.amount
                periodIncomeCount++
            }

            // Appliquer le filtre de type pour la liste affichée
            val matchesType = when (typeFilter) {
                CaisseTypeFilter.TOUT -> true
                CaisseTypeFilter.MENSUALITES -> isMonthlyIncome
                CaisseTypeFilter.DEPENSES -> isExpense
            }
            if (!matchesType) continue

            buckets.getOrPut(mk) { ArrayList() }.add(Triple(entry, mk, usesCalendar))
        }

        val sections = buckets.entries
            .sortedByDescending { it.key }
            .map { (monthKey, items) ->
                items.sortByDescending { it.first.entryDate }
                var income = 0.0
                var expense = 0.0
                val catBuckets = LinkedHashMap<String, MutableList<CaisseEntryRow>>()
                val rows = items.map { (entry, effMonthKey, usesCalendar) ->
                    val isIncome = entry.type == LedgerType.RECETTE.name
                    if (isIncome) income += entry.amount else expense += entry.amount
                    val isCustom = !isIncome && LedgerCategoryResolver.isCustom(entry.category)
                    val cat = LedgerCategoryResolver.builtInOrFallback(
                        entry.category,
                        if (isIncome) LedgerType.RECETTE else LedgerType.DEPENSE
                    )
                    val resolvedLabel = if (isIncome) {
                        "Mensualité"
                    } else {
                        LedgerCategoryResolver.labelFor(entry.category, customCategories)
                    }
                    val method = PaymentMethod.fromName(entry.method)
                    val subtitle = if (usesCalendar) {
                        val (yr, _) = MonthUtils.parseMonthKey(effMonthKey)
                        "Mois payé : ${MonthUtils.formatMonthShort(effMonthKey)} $yr · ${method.labelFr}"
                    } else {
                        "${Formatters.dateShort(entry.entryDate)} · ${method.labelFr}"
                    }
                    val row = CaisseEntryRow(
                        entry = entry,
                        isIncome = isIncome,
                        category = cat,
                        isCustomCategory = isCustom,
                        tagLabel = resolvedLabel,
                        subtitle = subtitle,
                        formattedAmount = Formatters.signedMoney(entry.amount, isIncome, currency),
                        attachmentCount = attachCounts[entry.syncId] ?: 0
                    )
                    val catKey = if (isIncome) "MENSUALITES" else entry.category
                    catBuckets.getOrPut(catKey) { ArrayList() }.add(row)
                    row
                }

                // Trier : Mensualités en premier, puis catégories de dépenses par montant décroissant
                val categoryGroups = catBuckets.entries
                    .map { (catKey, catRows) ->
                        val first = catRows.first()
                        val sum = catRows.sumOf { it.entry.amount }
                        val groupLabel = if (first.isIncome) {
                            "Mensualités"
                        } else {
                            LedgerCategoryResolver.labelFor(catKey, customCategories)
                        }
                        CaisseCategoryGroupData(
                            groupKey = "cat_${monthKey}_$catKey",
                            categoryKey = catKey,
                            isIncome = first.isIncome,
                            category = first.category,
                            isCustomCategory = first.isCustomCategory,
                            label = groupLabel,
                            count = catRows.size,
                            countLabel = "${catRows.size} op.",
                            totalAmount = sum,
                            formattedTotal = Formatters.signedMoney(sum, first.isIncome, currency),
                            rows = catRows
                        )
                    }
                    .sortedWith(
                        compareByDescending<CaisseCategoryGroupData> { it.isIncome }
                            .thenByDescending { it.totalAmount }
                    )

                CaisseMonthSectionData(
                    monthKey = monthKey,
                    monthLabel = MonthUtils.formatMonthLabel(monthKey),
                    countLabel = "${items.size} op.",
                    incomeLabel = Formatters.signedMoney(income, isIncome = true, currency = currency),
                    expenseLabel = Formatters.signedMoney(expense, isIncome = false, currency = currency),
                    balanceLabel = Formatters.money(income - expense, currency),
                    isBalancePositive = (income - expense) >= 0.0,
                    rows = rows,
                    categoryGroups = categoryGroups
                )
            }

        val periodCategorySummary = periodCategorySums.entries
            .map { (catKey, triple) ->
                val isIncome = catKey == "MENSUALITES"
                val isCustom = !isIncome && LedgerCategoryResolver.isCustom(catKey)
                CaisseCategorySummaryItem(
                    categoryKey = catKey,
                    isIncome = isIncome,
                    category = LedgerCategoryResolver.builtInOrFallback(
                        catKey,
                        if (isIncome) LedgerType.RECETTE else LedgerType.DEPENSE
                    ),
                    isCustomCategory = isCustom,
                    label = triple.first,
                    count = triple.second,
                    formattedTotal = Formatters.signedMoney(triple.third, isIncome, currency)
                )
            }
            .sortedWith(
                compareByDescending<CaisseCategorySummaryItem> { it.isIncome }
                    .thenByDescending { it.count }
            )

        val periodBalance = periodIncome - periodExpense

        return CaisseDisplayModel(
            sections = sections,
            globalIncomeLabel = Formatters.signedMoney(globalIncome, isIncome = true, currency = currency),
            globalExpenseLabel = Formatters.signedMoney(globalExpense, isIncome = false, currency = currency),
            globalNetBalanceLabel = Formatters.money(globalIncome - globalExpense, currency),
            globalTotalCount = globalCount,
            periodIncomeLabel = Formatters.signedMoney(periodIncome, isIncome = true, currency = currency),
            periodExpenseLabel = Formatters.signedMoney(periodExpense, isIncome = false, currency = currency),
            periodNetBalanceLabel = Formatters.money(periodBalance, currency),
            periodIsPositive = periodBalance >= 0.0,
            periodCount = periodIncomeCount + periodExpenseCount,
            periodIncomeCount = periodIncomeCount,
            periodExpenseCount = periodExpenseCount,
            periodCategorySummary = periodCategorySummary,
            availableMonths = monthSet.sortedDescending(),
            dateBasis = dateBasis
        )
    }

    /** Retourne tous les mois présents dans les écritures de caisse (mensualités + dépenses), plus le mois courant. */
    fun availableMonthKeys(
        allLedgerEntries: List<LedgerEntryEntity>,
        payments: List<PaymentEntity> = emptyList(),
        dateBasis: CaisseMensualiteDateBasis = CaisseMensualiteDateBasis.DATE_ENTREE
    ): List<String> {
        val cal = Calendar.getInstance()
        val paymentsById = HashMap<String, PaymentEntity>()
        if (dateBasis == CaisseMensualiteDateBasis.CALENDRIER) {
            for (p in payments) {
                if (!p.isDeleted) paymentsById[p.syncId] = p
            }
        }
        val set = HashSet<String>()
        set.add(MonthUtils.currentMonthKey())
        for (entry in allLedgerEntries) {
            if (entry.isDeleted) continue
            val isExpense = entry.type == LedgerType.DEPENSE.name
            val isMonthlyIncome = !isExpense && entry.category == LedgerCategory.COTISATION.name
            if (isExpense || isMonthlyIncome) {
                val (mk, _) = resolveEffectiveMonthKey(entry, isMonthlyIncome, dateBasis, paymentsById, cal)
                set.add(mk)
            }
        }
        return set.sortedDescending()
    }

    private val MONTH_KEY_REGEX = Regex("^\\d{4}-\\d{2}$")

    private fun monthKeyFast(cal: Calendar, millis: Long): String {
        cal.timeInMillis = millis
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        return String.format(Locale.US, "%04d-%02d", y, m)
    }
}
