package com.example.util

import com.example.data.model.MonthStatus
import com.example.data.model.PaymentEntity
import com.example.data.model.ResidentEntity
import com.example.data.model.occupantName
import java.util.Locale
import kotlin.math.roundToLong

data class TenantMonthCell(
    val monthKey: String,
    val status: MonthStatus,
    val isFuture: Boolean,
    val totalPaid: Double,
    val expectedAmount: Double,
    val primaryPayerName: String,
    val distinctPayers: List<String>,
    val payments: List<PaymentEntity>,
    val isTenantChange: Boolean,
    val isFormerOccupant: Boolean
)

data class TenantTimelineSegment(
    val startMonthKey: String,
    val endMonthKey: String,
    val monthsCount: Int,
    val payerName: String,
    val totalPaid: Double,
    val isFormerOccupant: Boolean
) {
    fun formatPeriodRange(): String {
        return if (startMonthKey == endMonthKey) {
            MonthUtils.formatMonthShort(startMonthKey)
        } else {
            "${MonthUtils.formatMonthShort(startMonthKey)} – ${MonthUtils.formatMonthShort(endMonthKey)}"
        }
    }
}

object TenantHistoryHelper {

    /**
     * Répartit un montant total sur plusieurs mois sélectionnés par ordre chronologique.
     * Si le montant correspond à la somme des restes dus, chaque mois reçoit exactement son dû.
     */
    fun allocatePaymentAcrossMonths(
        selectedMonths: List<String>,
        totalAmount: Double,
        remainingByMonth: Map<String, Double>,
        defaultMonthlyFee: Double
    ): List<Pair<String, Double>> {
        val sorted = selectedMonths.map { it.trim() }.filter { it.isNotBlank() }.distinct().sorted()
        if (sorted.isEmpty() || totalAmount <= 0.009) return emptyList()
        if (sorted.size == 1) {
            return listOf(sorted.first() to round2(totalAmount))
        }

        val result = mutableListOf<Pair<String, Double>>()
        var remainingToDistribute = round2(totalAmount)

        sorted.forEachIndexed { index, mk ->
            if (remainingToDistribute <= 0.009) return@forEachIndexed
            val isLast = index == sorted.lastIndex
            if (isLast) {
                result.add(mk to round2(remainingToDistribute))
                remainingToDistribute = 0.0
            } else {
                val monthTarget = remainingByMonth[mk]?.takeIf { it > 0.01 }
                    ?: defaultMonthlyFee.coerceAtLeast(0.01)
                val allocated = minOf(remainingToDistribute, monthTarget)
                if (allocated > 0.009) {
                    result.add(mk to round2(allocated))
                    remainingToDistribute = round2(remainingToDistribute - allocated)
                }
            }
        }
        return result
    }

    /**
     * Calcule la grille 12 mois d'un appartement pour une année donnée en repérant les changements
     * de payeur/locataire d'un mois payé au suivant.
     */
    fun buildApartmentYearCells(
        year: Int,
        resident: ResidentEntity,
        residentPayments: List<PaymentEntity>,
        currentMonthKey: String = MonthUtils.currentMonthKey()
    ): List<TenantMonthCell> {
        val months = (1..12).map { m -> String.format(Locale.US, "%04d-%02d", year, m) }
        val byMonth = residentPayments.filter { !it.isDeleted }.groupBy { it.periodMonth }
        val currentOcc = resident.occupantName().trim()
        val ownerName = resident.fullName.trim()
        var previousMonthPayer: String? = null

        return months.map { mk ->
            val monthPayments = byMonth[mk].orEmpty().sortedBy { it.paymentDate }
            val paid = monthPayments.sumOf { it.amountPaid }
            val isFuture = mk > currentMonthKey
            val status = when {
                paid >= resident.monthlyFee - 0.01 && resident.monthlyFee > 0 -> MonthStatus.PAYE
                paid > 0.01 -> MonthStatus.PARTIEL
                else -> MonthStatus.IMPAYE
            }
            val payers = monthPayments
                .map { it.payerName.trim().ifBlank { currentOcc } }
                .distinct()
            val primaryPayer = payers.firstOrNull().orEmpty()
            val isChange = primaryPayer.isNotBlank() &&
                previousMonthPayer != null &&
                !primaryPayer.equals(previousMonthPayer, ignoreCase = true)
            if (primaryPayer.isNotBlank()) {
                previousMonthPayer = primaryPayer
            }
            val isFormer = primaryPayer.isNotBlank() &&
                !primaryPayer.equals(currentOcc, ignoreCase = true) &&
                !primaryPayer.equals(ownerName, ignoreCase = true)

            TenantMonthCell(
                monthKey = mk,
                status = status,
                isFuture = isFuture,
                totalPaid = paid,
                expectedAmount = resident.monthlyFee,
                primaryPayerName = primaryPayer,
                distinctPayers = payers,
                payments = monthPayments,
                isTenantChange = isChange,
                isFormerOccupant = isFormer
            )
        }
    }

    /**
     * Regroupe les mois payés consécutifs ayant le même nom de payeur/locataire.
     */
    fun buildResidentYearTimeline(
        year: Int,
        resident: ResidentEntity,
        residentPayments: List<PaymentEntity>
    ): List<TenantTimelineSegment> {
        val cells = buildApartmentYearCells(year, resident, residentPayments)
        val paidCells = cells.filter { it.totalPaid > 0.01 && it.primaryPayerName.isNotBlank() }
        if (paidCells.isEmpty()) return emptyList()

        val segments = mutableListOf<TenantTimelineSegment>()
        var currentStart = paidCells.first().monthKey
        var currentEnd = currentStart
        var currentPayer = paidCells.first().distinctPayers.joinToString(", ")
        var currentCount = 1
        var currentSum = paidCells.first().totalPaid
        var currentFormer = paidCells.first().isFormerOccupant

        for (cell in paidCells.drop(1)) {
            val cellPayerLabel = cell.distinctPayers.joinToString(", ")
            val isSamePayer = cellPayerLabel.equals(currentPayer, ignoreCase = true)
            if (isSamePayer) {
                currentEnd = cell.monthKey
                currentCount++
                currentSum += cell.totalPaid
            } else {
                segments.add(
                    TenantTimelineSegment(
                        startMonthKey = currentStart,
                        endMonthKey = currentEnd,
                        monthsCount = currentCount,
                        payerName = currentPayer,
                        totalPaid = round2(currentSum),
                        isFormerOccupant = currentFormer
                    )
                )
                currentStart = cell.monthKey
                currentEnd = cell.monthKey
                currentPayer = cellPayerLabel
                currentCount = 1
                currentSum = cell.totalPaid
                currentFormer = cell.isFormerOccupant
            }
        }
        segments.add(
            TenantTimelineSegment(
                startMonthKey = currentStart,
                endMonthKey = currentEnd,
                monthsCount = currentCount,
                payerName = currentPayer,
                totalPaid = round2(currentSum),
                isFormerOccupant = currentFormer
            )
        )
        return segments
    }

    /** Vrai si plus d'un nom de payeur distinct apparaît sur l'année pour cet appartement. */
    fun hasOccupantChangeInYear(cells: List<TenantMonthCell>): Boolean {
        val distinctNames = cells
            .flatMap { it.distinctPayers }
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotBlank() }
            .distinct()
        return distinctNames.size > 1 || cells.any { it.isFormerOccupant }
    }

    /** Formate un nom de locataire/payeur pour l'affichage compact dans une cellule du calendrier. */
    fun shortPayerLabel(name: String): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        return when {
            parts.isEmpty() -> "—"
            parts.size == 1 -> parts[0]
            else -> "${parts[0].first().uppercaseChar()}. ${parts.last()}"
        }
    }

    private fun round2(value: Double): Double = (value * 100.0).roundToLong() / 100.0
}
