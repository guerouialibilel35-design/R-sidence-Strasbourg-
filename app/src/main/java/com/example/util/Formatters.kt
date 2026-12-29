package com.example.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object Formatters {
    private val frenchLocale = Locale.FRENCH

    private val amountFormat = DecimalFormat("#,##0.##", DecimalFormatSymbols(frenchLocale).apply {
        groupingSeparator = ' '
        decimalSeparator = ','
    })

    private val dateShortFormat = SimpleDateFormat("dd MMM yyyy", frenchLocale)
    private val dateTimeFormat = SimpleDateFormat("dd MMM · HH:mm", frenchLocale)
    private val timeOnlyFormat = SimpleDateFormat("HH:mm", frenchLocale)

    fun money(amount: Double, currency: String = "€"): String {
        return "${amountFormat.format(amount)} $currency"
    }

    fun signedMoney(amount: Double, isIncome: Boolean, currency: String = "€"): String {
        val sign = if (isIncome) "+" else "−"
        return "$sign${amountFormat.format(kotlin.math.abs(amount))} $currency"
    }

    fun dateShort(timestamp: Long): String = dateShortFormat.format(Date(timestamp))

    fun dateTime(timestamp: Long): String = dateTimeFormat.format(Date(timestamp))

    fun timeOnly(timestamp: Long): String = timeOnlyFormat.format(Date(timestamp))

    fun initials(fullName: String): String {
        val parts = fullName.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return when {
            parts.isEmpty() -> "?"
            parts.size == 1 -> parts[0].take(2).uppercase(frenchLocale)
            else -> "${parts.first().first()}${parts.last().first()}".uppercase(frenchLocale)
        }
    }

    fun buildReceiptRef(periodMonth: String, apartmentNumber: String): String {
        val monthDigits = periodMonth.replace("-", "")
        val aptClean = apartmentNumber.uppercase(frenchLocale).replace(Regex("[^A-Z0-9]"), "")
        val suffix = (System.currentTimeMillis() % 900 + 100)
        return "REC-$monthDigits-$aptClean-$suffix"
    }

    fun buildSmsReminder(
        residentName: String,
        apartmentNumber: String,
        residenceName: String,
        unpaidMonthsLabel: String,
        amountDue: Double,
        currency: String
    ): String {
        return "Bonjour $residentName, sauf erreur de notre part, votre cotisation syndicale " +
            "pour l'appartement $apartmentNumber ($residenceName) présente un solde dû de " +
            "${money(amountDue, currency)} ($unpaidMonthsLabel). Merci de régulariser auprès du " +
            "syndic ou du gardien. Cordialement."
    }

    fun buildExtraSmsReminder(
        residentName: String,
        apartmentNumber: String,
        residenceName: String,
        assessmentTitle: String,
        amountDue: Double,
        currency: String
    ): String {
        return "Bonjour $residentName, dans le cadre de la dépense exceptionnelle « $assessmentTitle » " +
            "($residenceName), votre quote-part restante pour l'appartement $apartmentNumber est de " +
            "${money(amountDue, currency)}. Merci de régler auprès du syndic ou du gardien."
    }
}

object MonthUtils {
    private val frenchMonths = listOf(
        "Janvier", "Février", "Mars", "Avril", "Mai", "Juin",
        "Juillet", "Août", "Septembre", "Octobre", "Novembre", "Décembre"
    )
    private val frenchMonthsShort = listOf(
        "Janv.", "Févr.", "Mars", "Avr.", "Mai", "Juin",
        "Juil.", "Août", "Sept.", "Oct.", "Nov.", "Déc."
    )

    fun currentMonthKey(): String {
        val cal = Calendar.getInstance()
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        return String.format(Locale.US, "%04d-%02d", year, month)
    }

    fun parseMonthKey(monthKey: String): Pair<Int, Int> {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)
        val month = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 12) ?: 1
        return year to month
    }

    fun offsetMonth(baseMonthKey: String, deltaMonths: Int): String {
        val (year, month) = parseMonthKey(baseMonthKey)
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, deltaMonths)
        }
        return String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun formatMonthLabel(monthKey: String): String {
        val (year, month) = parseMonthKey(monthKey)
        return "${frenchMonths[month - 1]} $year"
    }

    fun formatMonthShort(monthKey: String): String {
        val (_, month) = parseMonthKey(monthKey)
        return frenchMonthsShort[month - 1]
    }

    fun monthKeyFromMillis(millis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }
}

object DateHelper {
    private val utcTz = java.util.TimeZone.getTimeZone("UTC")
    private val isoFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    /** Convertit un timestamp local en minuit UTC correspondant pour Material 3 DatePicker (évite le décalage de jour). */
    fun localMillisToUtcPickerMillis(localMillis: Long): Long {
        val localCal = Calendar.getInstance().apply { timeInMillis = localMillis }
        val utcCal = Calendar.getInstance(utcTz).apply {
            clear()
            set(
                localCal.get(Calendar.YEAR),
                localCal.get(Calendar.MONTH),
                localCal.get(Calendar.DAY_OF_MONTH),
                0, 0, 0
            )
            set(Calendar.MILLISECOND, 0)
        }
        return utcCal.timeInMillis
    }

    /** Convertit la sélection UTC de Material 3 DatePicker vers la date locale en préservant l'heure existante (ou 12:00). */
    fun utcPickerMillisToLocalMillis(utcMillis: Long, preserveTimeFrom: Long? = null): Long {
        val utcCal = Calendar.getInstance(utcTz).apply { timeInMillis = utcMillis }
        val timeCal = preserveTimeFrom?.let { Calendar.getInstance().apply { timeInMillis = it } }
        val localCal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
            set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
            set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, timeCal?.get(Calendar.HOUR_OF_DAY) ?: 12)
            set(Calendar.MINUTE, timeCal?.get(Calendar.MINUTE) ?: 0)
            set(Calendar.SECOND, timeCal?.get(Calendar.SECOND) ?: 0)
            set(Calendar.MILLISECOND, 0)
        }
        return localCal.timeInMillis
    }

    fun startOfDayMillis(millis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun endOfDayMillis(millis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
    }

    fun startOfMonthMillis(monthKey: String): Long {
        val (year, month) = MonthUtils.parseMonthKey(monthKey)
        return Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun endOfMonthMillis(monthKey: String): Long {
        val (year, month) = MonthUtils.parseMonthKey(monthKey)
        return Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
    }

    fun parseIsoDateToMillis(isoDate: String): Long? {
        return runCatching {
            val cleaned = isoDate.trim()
            if (cleaned.length < 10) return null
            val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(cleaned.take(10))
            parsed?.time
        }.getOrNull()
    }

    fun millisToIsoDate(millis: Long): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))
    }

    fun formatIsoDateFr(isoDate: String): String {
        val ms = parseIsoDateToMillis(isoDate) ?: return isoDate
        return Formatters.dateShort(ms)
    }

    fun offsetDaysMillis(baseMillis: Long, deltaDays: Int): Long {
        return Calendar.getInstance().apply {
            timeInMillis = baseMillis
            add(Calendar.DAY_OF_YEAR, deltaDays)
        }.timeInMillis
    }
}

