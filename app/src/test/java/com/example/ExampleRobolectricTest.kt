package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.hasTenant
import com.example.data.model.occupantName
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }
  @Test
  fun `syndic view model initializes without crashing`() {
    val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    val vm = com.example.ui.SyndicViewModel(app)
    assertTrue("Expected ViewModel uiState non-null", vm.uiState.value.selectedMonthKey.isNotBlank())
  }
  @Test
  fun `admin pin hashing verifies correct pin and rejects wrong pin`() {
    val salt = com.example.util.AdminPinHelper.generateSaltHex()
    val hash = com.example.util.AdminPinHelper.hashPin("2468", salt)
    assertTrue(com.example.util.AdminPinHelper.isValidPinFormat("2468"))
    assertTrue(!com.example.util.AdminPinHelper.isValidPinFormat("12"))
    assertTrue(!com.example.util.AdminPinHelper.isValidPinFormat("12ab"))
    assertTrue(com.example.util.AdminPinHelper.verifyPin("2468", salt, hash))
    assertTrue(!com.example.util.AdminPinHelper.verifyPin("1357", salt, hash))
  }
  @Test
  fun `apartment auto increment continues from bottom resident`() {
    val residents = listOf(
      com.example.data.model.ResidentEntity(
        syncId = "r1", apartmentNumber = "A-101", building = "Bloc A", floor = 1,
        fullName = "Un", phone = "", email = "", residentType = "PROPRIETAIRE",
        monthlyFee = 100.0, moveInDate = "2026-01-01", notes = ""
      ),
      com.example.data.model.ResidentEntity(
        syncId = "r2", apartmentNumber = "B-304", building = "Bloc B", floor = 3,
        fullName = "Deux", phone = "", email = "", residentType = "PROPRIETAIRE",
        monthlyFee = 100.0, moveInDate = "2026-01-01", notes = ""
      )
    )
    assertTrue(
      com.example.util.AttachmentStorage.suggestNextApartmentNumber(
        residents = residents, building = "Bloc B", floor = 3, anchorResident = residents.last()
      ) == "B-305"
    )
    assertTrue(com.example.util.AttachmentStorage.incrementApartmentNumber("A-09", emptyList()) == "A-10")
    assertTrue(com.example.util.AttachmentStorage.incrementApartmentNumber("12", emptyList()) == "13")
    assertTrue(com.example.util.AttachmentStorage.incrementApartmentNumber("Appt 04", emptyList()) == "Appt 05")
    val withCollision = residents + com.example.data.model.ResidentEntity(
      syncId = "r3", apartmentNumber = "B-305", building = "Bloc B", floor = 3,
      fullName = "Trois", phone = "", email = "", residentType = "PROPRIETAIRE",
      monthlyFee = 100.0, moveInDate = "2026-01-01", notes = ""
    )
    assertTrue(com.example.util.AttachmentStorage.incrementApartmentNumber("B-304", withCollision) == "B-306")
  }
  @Test
  fun `accounting report exporter builds csv excel and pdf respecting criteria`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val now = 1_767_225_600_000L // 2026-01-01 approx
    val resident = com.example.data.model.ResidentEntity(
      syncId = "r1", apartmentNumber = "A-101", building = "Bloc A", floor = 1,
      fullName = "Alice Martin", phone = "0600000000", email = "", residentType = "PROPRIETAIRE",
      monthlyFee = 120.0, moveInDate = "2026-01-01", notes = ""
    )
    val payment = com.example.data.model.PaymentEntity(
      syncId = "p1", residentSyncId = "r1", periodMonth = "2026-01",
      amountPaid = 120.0, expectedAmount = 120.0, paymentDate = now,
      method = "ESPECES", receiptRef = "REC-1", collectedByRole = "GARDIEN"
    )
    val state = com.example.ui.SyndicUiState(
      settings = com.example.data.local.AppSettings(
        residenceName = "Residence Strasbourg",
        residenceAddress = "12 rue Test",
        currencySymbol = "€"
      ),
      residents = listOf(resident),
      ledgerEntries = listOf(
        com.example.data.model.LedgerEntryEntity(
          syncId = "l1", type = "RECETTE", category = "COTISATION", title = "Cotisation; Alice Martin",
          description = "Note", amount = 120.0, entryDate = now, method = "ESPECES",
          receiptRef = "REC-1", recordedByRole = "SYNDIC", linkedPaymentSyncId = "p1"
        ),
        com.example.data.model.LedgerEntryEntity(
          syncId = "l3", type = "RECETTE", category = "COTISATION_EXTRA", title = "Extra Citerne Alice Martin",
          description = "", amount = 30.0, entryDate = now, method = "ESPECES",
          receiptRef = "EXT-1", recordedByRole = "SYNDIC"
        ),
        com.example.data.model.LedgerEntryEntity(
          syncId = "l2", type = "DEPENSE", category = "EAU", title = "Facture eau & gaz",
          description = "", amount = 45.5, entryDate = now, method = "VIREMENT",
          receiptRef = "FAC-1", recordedByRole = "SYNDIC"
        )
      ),
      payments = listOf(payment)
    )
    val customRange = com.example.util.AccountingReportExporter.computeDateRange(
      preset = com.example.util.ReportPeriodPreset.CUSTOM,
      customStartMs = now - 86_400_000L,
      customEndMs = now + 86_400_000L
    )
    val onlyMonthlyCriteria = com.example.util.ReportCriteria(
      includeSummary = true, includeMonthlyIncome = true, includeExtraIncome = false,
      includeOtherIncome = false, includeExpenses = false, includeExtras = false,
      includePayments = false, includeArrears = false
    )
    val detailedDataset = com.example.util.AccountingReportExporter.buildDataset(state, customRange, onlyMonthlyCriteria, com.example.util.ReportOptions(), now)
    assertTrue(detailedDataset.totalMonthlyIncome == 120.0 && detailedDataset.totalExtraIncome == 30.0 && detailedDataset.totalExpense == 45.5)

    val detailedCsv = com.example.util.AccountingReportExporter.buildCsv(detailedDataset)
    assertTrue(detailedCsv.startsWith("\uFEFF"))
    assertTrue(detailedCsv.contains("\"Cotisation; Alice Martin\""))
    assertTrue(!detailedCsv.contains("DÉPENSES ("))

    // Mode anonyme par bloc sans noms
    val anonOptions = com.example.util.ReportOptions(
      detailMode = com.example.util.ReportDetailMode.SUMMARY_BY_GROUP,
      grouping = com.example.util.ReportGrouping.BY_BLOCK,
      theme = com.example.util.ReportTheme.SLATE_BLUE,
      customSubtitle = "Assemblée Générale 2026"
    )
    val anonDataset = com.example.util.AccountingReportExporter.buildDataset(state, customRange, com.example.util.ReportCriteria(), anonOptions, now)
    val anonCsv = com.example.util.AccountingReportExporter.buildCsv(anonDataset)
    assertTrue(!anonCsv.contains("Alice Martin"))
    assertTrue(anonCsv.contains("Bloc A"))
    assertTrue(anonCsv.contains("RECETTES MENSUALITÉS"))
    assertTrue(anonCsv.contains("RECETTES EXTRAS"))
    assertTrue(anonCsv.contains("Assemblée Générale 2026"))

    val excel = com.example.util.AccountingReportExporter.buildExcelXml(anonDataset)
    assertTrue(excel.contains("<Workbook"))
    assertTrue(!excel.contains("Alice Martin"))
    assertTrue(excel.contains("Synthèse"))
    assertTrue(excel.contains("Recettes"))
    assertTrue(excel.contains("#1E3A5F")) // Bleu officiel

    val csvRes = com.example.util.AccountingReportExporter.exportReport(
      context = context, state = state, format = com.example.util.ReportFormat.CSV,
      dateRange = customRange, criteria = com.example.util.ReportCriteria(), options = anonOptions
    )
    assertTrue("Expected CSV export success: ${csvRes.exceptionOrNull()}", csvRes.isSuccess)
    val csvReport = csvRes.getOrThrow()
    assertTrue(csvReport.file.exists() && csvReport.byteSize > 0L)

    val excelRes = com.example.util.AccountingReportExporter.exportReport(
      context = context, state = state, format = com.example.util.ReportFormat.EXCEL,
      dateRange = customRange, criteria = com.example.util.ReportCriteria(), options = anonOptions
    )
    assertTrue("Expected Excel export success: ${excelRes.exceptionOrNull()}", excelRes.isSuccess)
    val excelReport = excelRes.getOrThrow()
    assertTrue(excelReport.file.exists() && excelReport.byteSize > 0L)

    com.example.util.AccountingReportExporter.markUploadedOnline(context, excelReport.fileName)
    val savedList = com.example.util.AccountingReportExporter.listSavedReports(context)
    assertTrue(savedList.any { it.fileName == excelReport.fileName && it.uploadedOnline })

    com.example.util.AccountingReportExporter.deleteSavedReport(context, csvReport)
    com.example.util.AccountingReportExporter.deleteSavedReport(context, excelReport)
  }

  @Test
  fun `occupant name and historical payer snapshot survive tenant change`() {
    val now = 1_767_225_600_000L
    val owner = com.example.data.model.ResidentEntity(
      syncId = "r-occ", apartmentNumber = "A-204", building = "Bloc A", floor = 2,
      fullName = "Karim Benali", tenantName = "", phone = "", email = "",
      residentType = "PROPRIETAIRE", monthlyFee = 100.0, moveInDate = "2025-01-01", notes = ""
    )
    assertTrue(owner.occupantName() == "Karim Benali" && !owner.hasTenant())

    val withOldTenant = owner.copy(tenantName = "Ancien Locataire")
    assertTrue(withOldTenant.occupantName() == "Ancien Locataire" && withOldTenant.hasTenant())

    val janPayment = com.example.data.model.PaymentEntity(
      syncId = "p-jan", residentSyncId = "r-occ", periodMonth = "2026-01",
      amountPaid = 100.0, expectedAmount = 100.0, paymentDate = now,
      method = "ESPECES", receiptRef = "REC-JAN", collectedByRole = "GARDIEN",
      payerName = "Ancien Locataire"
    )
    // Nouveau locataire arrive en février
    val withNewTenant = owner.copy(tenantName = "Nouveau Locataire")
    val febPayment = com.example.data.model.PaymentEntity(
      syncId = "p-feb", residentSyncId = "r-occ", periodMonth = "2026-02",
      amountPaid = 100.0, expectedAmount = 100.0, paymentDate = now + 86_400_000L * 30,
      method = "ESPECES", receiptRef = "REC-FEB", collectedByRole = "GARDIEN",
      payerName = "Nouveau Locataire"
    )
    val state = com.example.ui.SyndicUiState(
      settings = com.example.data.local.AppSettings(residenceName = "Residence Strasbourg", currencySymbol = "€"),
      residents = listOf(withNewTenant),
      payments = listOf(janPayment, febPayment)
    )
    val range = com.example.util.AccountingReportExporter.computeDateRange(
      preset = com.example.util.ReportPeriodPreset.CUSTOM,
      customStartMs = now - 86_400_000L,
      customEndMs = now + 86_400_000L * 40
    )
    val criteria = com.example.util.ReportCriteria(
      includeSummary = false, includeMonthlyIncome = false, includeExtraIncome = false,
      includeOtherIncome = false, includeExpenses = false, includeExtras = false,
      includePayments = true, includeArrears = false
    )
    val dataset = com.example.util.AccountingReportExporter.buildDataset(state, range, criteria, com.example.util.ReportOptions(), now)
    val csv = com.example.util.AccountingReportExporter.buildCsv(dataset)
    val excel = com.example.util.AccountingReportExporter.buildExcelXml(dataset)
    assertTrue("CSV must keep old tenant name for Jan", csv.contains("Ancien Locataire"))
    assertTrue("CSV must show new tenant name for Feb", csv.contains("Nouveau Locataire"))
    assertTrue("Excel must keep old tenant name for Jan", excel.contains("Ancien Locataire"))
    assertTrue("Excel must show new tenant name for Feb", excel.contains("Nouveau Locataire"))
  }

  @Test
  fun `multi month allocation and tenant calendar timeline work accurately`() {
    val allocExact = com.example.util.TenantHistoryHelper.allocatePaymentAcrossMonths(
      selectedMonths = listOf("2026-03", "2026-01", "2026-02"),
      totalAmount = 250.0,
      remainingByMonth = mapOf("2026-01" to 100.0, "2026-02" to 50.0, "2026-03" to 100.0),
      defaultMonthlyFee = 100.0
    )
    assertTrue(allocExact == listOf("2026-01" to 100.0, "2026-02" to 50.0, "2026-03" to 100.0))

    val allocPartial = com.example.util.TenantHistoryHelper.allocatePaymentAcrossMonths(
      selectedMonths = listOf("2026-01", "2026-02", "2026-03"),
      totalAmount = 140.0,
      remainingByMonth = mapOf("2026-01" to 100.0, "2026-02" to 100.0, "2026-03" to 100.0),
      defaultMonthlyFee = 100.0
    )
    assertTrue(allocPartial == listOf("2026-01" to 100.0, "2026-02" to 40.0))

    val resident = com.example.data.model.ResidentEntity(
      syncId = "r-hist", apartmentNumber = "B-102", building = "Bloc B", floor = 1,
      fullName = "Karim Benali", tenantName = "Nadia Haddad", phone = "", email = "",
      residentType = "LOCATAIRE", monthlyFee = 100.0, moveInDate = "2026-01-01", notes = ""
    )
    val payments = listOf(
      com.example.data.model.PaymentEntity(
        syncId = "p1", residentSyncId = "r-hist", periodMonth = "2026-01",
        amountPaid = 100.0, expectedAmount = 100.0, paymentDate = 1000L,
        method = "ESPECES", receiptRef = "R1", payerName = "Youssef Ali"
      ),
      com.example.data.model.PaymentEntity(
        syncId = "p2", residentSyncId = "r-hist", periodMonth = "2026-02",
        amountPaid = 100.0, expectedAmount = 100.0, paymentDate = 2000L,
        method = "ESPECES", receiptRef = "R2", payerName = "Youssef Ali"
      ),
      com.example.data.model.PaymentEntity(
        syncId = "p3", residentSyncId = "r-hist", periodMonth = "2026-03",
        amountPaid = 100.0, expectedAmount = 100.0, paymentDate = 3000L,
        method = "VIREMENT", receiptRef = "R3", payerName = "Nadia Haddad"
      )
    )
    val cells = com.example.util.TenantHistoryHelper.buildApartmentYearCells(2026, resident, payments, "2026-06")
    assertTrue(cells.size == 12)
    assertTrue(cells[0].isFormerOccupant && !cells[0].isTenantChange)
    assertTrue(!cells[1].isTenantChange)
    assertTrue(cells[2].isTenantChange && !cells[2].isFormerOccupant)
    assertTrue(com.example.util.TenantHistoryHelper.hasOccupantChangeInYear(cells))

    val timeline = com.example.util.TenantHistoryHelper.buildResidentYearTimeline(2026, resident, payments)
    assertTrue(timeline.size == 2)
    assertTrue(timeline[0].payerName == "Youssef Ali" && timeline[0].monthsCount == 2 && timeline[0].isFormerOccupant)
    assertTrue(timeline[1].payerName == "Nadia Haddad" && timeline[1].monthsCount == 1 && !timeline[1].isFormerOccupant)
    assertTrue(com.example.util.TenantHistoryHelper.shortPayerLabel("Youssef Ali") == "Y. Ali")
    assertTrue(com.example.util.TenantHistoryHelper.shortPayerLabel("Nadia") == "Nadia")
  }

  @Test
  fun `grouped payments compact months monthly recap and chart selection work correctly`() {
    // 1. Formatage compact des mois
    assertTrue(
      com.example.util.AccountingReportExporter.formatCompactMonths(emptyList()) == "—"
    )
    assertTrue(
      com.example.util.AccountingReportExporter.formatCompactMonths(
        listOf("2026-05", "2026-01", "2026-03", "2026-02", "2026-02")
      ) == "Janv.–Mars, Mai 2026"
    )
    assertTrue(
      com.example.util.AccountingReportExporter.formatCompactMonths(
        listOf("2025-11", "2025-12", "2026-01", "2026-02")
      ) == "Nov.–Déc. 2025, Janv.–Févr. 2026"
    )

    // 2. Regroupement des paiements par payeur en séparant ancien et nouveau locataire
    val janTs = 1_767_225_600_000L // ~2026-01-01
    val febTs = janTs + 86_400_000L * 32
    val marTs = janTs + 86_400_000L * 60
    val mayTs = janTs + 86_400_000L * 120
    val resident = com.example.data.model.ResidentEntity(
      syncId = "r-grp", apartmentNumber = "A-101", building = "Bloc A", floor = 1,
      fullName = "Karim Benali", tenantName = "Nadia Haddad", phone = "", email = "",
      residentType = "LOCATAIRE", monthlyFee = 100.0, moveInDate = "2026-01-01", notes = ""
    )
    val payments = listOf(
      com.example.data.model.PaymentEntity(
        syncId = "p1", residentSyncId = "r-grp", periodMonth = "2026-01",
        amountPaid = 100.0, expectedAmount = 100.0, paymentDate = janTs,
        method = "ESPECES", receiptRef = "R1", payerName = "Youssef Ali"
      ),
      com.example.data.model.PaymentEntity(
        syncId = "p2", residentSyncId = "r-grp", periodMonth = "2026-02",
        amountPaid = 100.0, expectedAmount = 100.0, paymentDate = febTs,
        method = "ESPECES", receiptRef = "R2", payerName = "Youssef Ali"
      ),
      com.example.data.model.PaymentEntity(
        syncId = "p3", residentSyncId = "r-grp", periodMonth = "2026-03",
        amountPaid = 100.0, expectedAmount = 100.0, paymentDate = marTs,
        method = "VIREMENT", receiptRef = "R3", payerName = "Nadia Haddad"
      ),
      com.example.data.model.PaymentEntity(
        syncId = "p4", residentSyncId = "r-grp", periodMonth = "2026-05",
        amountPaid = 100.0, expectedAmount = 100.0, paymentDate = mayTs,
        method = "VIREMENT", receiptRef = "R4", payerName = "Nadia Haddad"
      )
    )
    val ledger = listOf(
      com.example.data.model.LedgerEntryEntity(
        syncId = "l1", type = "RECETTE", category = "COTISATION", title = "Cotisation Janv",
        description = "", amount = 100.0, entryDate = janTs, method = "ESPECES",
        receiptRef = "R1", recordedByRole = "SYNDIC", linkedPaymentSyncId = "p1"
      ),
      com.example.data.model.LedgerEntryEntity(
        syncId = "l2", type = "DEPENSE", category = "EAU", title = "Facture eau",
        description = "", amount = 40.0, entryDate = marTs, method = "VIREMENT",
        receiptRef = "F1", recordedByRole = "SYNDIC"
      )
    )
    val state = com.example.ui.SyndicUiState(
      settings = com.example.data.local.AppSettings(residenceName = "Residence Strasbourg", currencySymbol = "€"),
      residents = listOf(resident),
      payments = payments,
      ledgerEntries = ledger
    )
    val range = com.example.util.AccountingReportExporter.computeDateRange(
      preset = com.example.util.ReportPeriodPreset.CUSTOM,
      customStartMs = janTs - 86_400_000L,
      customEndMs = mayTs + 86_400_000L
    )
    val criteria = com.example.util.ReportCriteria(
      includeSummary = true, includeMonthlyIncome = true, includeExtraIncome = true,
      includeOtherIncome = true, includeExpenses = true, includeExtras = false,
      includePayments = true, includeArrears = false
    )
    val groupedOptions = com.example.util.ReportOptions(
      detailMode = com.example.util.ReportDetailMode.DETAILED,
      paymentsDisplayMode = com.example.util.ReportPaymentsDisplayMode.GROUPED_BY_PAYER,
      includePdfCharts = true,
      selectedCharts = setOf(
        com.example.util.ReportChartType.CASHFLOW_CURVE,
        com.example.util.ReportChartType.MONTHLY_BARS
      )
    )
    val dataset = com.example.util.AccountingReportExporter.buildDataset(state, range, criteria, groupedOptions, mayTs)
    assertTrue("Expected 2 grouped payer rows", dataset.groupedByPayerPayments.size == 2)
    val youssef = dataset.groupedByPayerPayments.firstOrNull { it.payerName == "Youssef Ali" }
    val nadia = dataset.groupedByPayerPayments.firstOrNull { it.payerName == "Nadia Haddad" }
    assertTrue(youssef != null && youssef.totalAmount == 200.0 && youssef.monthsLabel == "Janv.–Févr. 2026")
    assertTrue(nadia != null && nadia.totalAmount == 200.0 && nadia.monthsLabel == "Mars, Mai 2026")
    assertTrue("Expected monthly series with filled gap months", dataset.monthlySeries.size >= 3)

    // 3. CSV et Excel contiennent les colonnes regroupées et le récapitulatif mensuel
    val csv = com.example.util.AccountingReportExporter.buildCsv(dataset)
    assertTrue(csv.contains("RÉCAPITULATIF MENSUEL"))
    assertTrue(csv.contains("Mois concernés"))
    assertTrue(csv.contains("Janv.–Févr. 2026"))
    assertTrue(csv.contains("Mars, Mai 2026"))

    val excel = com.example.util.AccountingReportExporter.buildExcelXml(dataset)
    assertTrue(excel.contains("Évolution mensuelle"))
    assertTrue(excel.contains("Mois concernés"))
    assertTrue(excel.contains("Janv.–Févr. 2026"))
    assertTrue(excel.contains("Mars, Mai 2026"))

    // 4. Filtrage des graphiques sélectionnables
    assertTrue(
      groupedOptions.activeCharts == setOf(
        com.example.util.ReportChartType.CASHFLOW_CURVE,
        com.example.util.ReportChartType.MONTHLY_BARS
      )
    )
    assertTrue(groupedOptions.copy(includePdfCharts = false).activeCharts.isEmpty())
    assertTrue(groupedOptions.copy(selectedCharts = emptySet()).activeCharts.isEmpty())
  }

  @Test
  fun `caisse helper filters mensualites and expenses by month or date range and date helper preserves day`() {
    // 1. Conversion DatePicker UTC <-> local sans décalage de jour
    val isoOriginal = "2026-04-15"
    val parsedLocal = com.example.util.DateHelper.parseIsoDateToMillis(isoOriginal)!!
    val utcPicker = com.example.util.DateHelper.localMillisToUtcPickerMillis(parsedLocal)
    val roundTripLocal = com.example.util.DateHelper.utcPickerMillisToLocalMillis(utcPicker)
    assertTrue(com.example.util.DateHelper.millisToIsoDate(roundTripLocal) == isoOriginal)

    // 2. Jeux d'écritures : mensualité, dépense, extra (exclu), autre recette (exclue)
    val jan15 = com.example.util.DateHelper.parseIsoDateToMillis("2026-01-15")!!
    val feb10 = com.example.util.DateHelper.parseIsoDateToMillis("2026-02-10")!!
    val mar05 = com.example.util.DateHelper.parseIsoDateToMillis("2026-03-05")!!
    val entries = listOf(
      com.example.data.model.LedgerEntryEntity(
        syncId = "c1", type = "RECETTE", category = "COTISATION", title = "Mensualité A-101",
        amount = 100.0, entryDate = jan15
      ),
      com.example.data.model.LedgerEntryEntity(
        syncId = "c2", type = "DEPENSE", category = "EAU", title = "Facture eau",
        amount = 40.0, entryDate = jan15
      ),
      com.example.data.model.LedgerEntryEntity(
        syncId = "c3", type = "RECETTE", category = "COTISATION_EXTRA", title = "Extra citerne",
        amount = 75.0, entryDate = feb10
      ),
      com.example.data.model.LedgerEntryEntity(
        syncId = "c4", type = "RECETTE", category = "PARKING", title = "Autre recette",
        amount = 50.0, entryDate = feb10
      ),
      com.example.data.model.LedgerEntryEntity(
        syncId = "c5", type = "RECETTE", category = "COTISATION", title = "Mensualité A-102",
        amount = 120.0, entryDate = feb10
      ),
      com.example.data.model.LedgerEntryEntity(
        syncId = "c6", type = "DEPENSE", category = "ELECTRICITE", title = "Facture élec",
        amount = 55.0, entryDate = mar05
      )
    )

    // Tout l'historique : exclut extras et autres recettes
    val allReport = com.example.util.CaisseHelper.buildCaisseReport(
      allLedgerEntries = entries,
      periodMode = com.example.util.CaissePeriodMode.TOUS,
      selectedMonthKey = "2026-02",
      startDateMillis = jan15,
      endDateMillis = mar05,
      typeFilter = com.example.util.CaisseTypeFilter.TOUT
    )
    assertTrue(allReport.totalCount == 4)
    assertTrue(allReport.totalIncome == 220.0)
    assertTrue(allReport.totalExpense == 95.0)
    assertTrue(allReport.netBalance == 125.0)
    assertTrue(allReport.monthGroups.map { it.monthKey } == listOf("2026-03", "2026-02", "2026-01"))

    // Filtrage par mois précis (Janvier 2026)
    val janReport = com.example.util.CaisseHelper.buildCaisseReport(
      allLedgerEntries = entries,
      periodMode = com.example.util.CaissePeriodMode.PAR_MOIS,
      selectedMonthKey = "2026-01",
      startDateMillis = jan15,
      endDateMillis = mar05,
      typeFilter = com.example.util.CaisseTypeFilter.TOUT
    )
    assertTrue(janReport.monthGroups.size == 1 && janReport.totalIncome == 100.0 && janReport.totalExpense == 40.0)

    // Filtrage entre 2 dates (01 févr. -> 10 mars) + dépenses uniquement
    val rangeExpReport = com.example.util.CaisseHelper.buildCaisseReport(
      allLedgerEntries = entries,
      periodMode = com.example.util.CaissePeriodMode.ENTRE_DATES,
      selectedMonthKey = "2026-02",
      startDateMillis = com.example.util.DateHelper.parseIsoDateToMillis("2026-02-01")!!,
      endDateMillis = com.example.util.DateHelper.parseIsoDateToMillis("2026-03-10")!!,
      typeFilter = com.example.util.CaisseTypeFilter.DEPENSES
    )
    assertTrue(rangeExpReport.totalCount == 1 && rangeExpReport.totalExpense == 55.0 && rangeExpReport.totalIncome == 0.0)
  }

  @Test
  fun `caisse display model separates global totals from selected month recap and groups categories`() {
    val jan10 = com.example.util.DateHelper.parseIsoDateToMillis("2026-01-10")!!
    val jan15 = com.example.util.DateHelper.parseIsoDateToMillis("2026-01-15")!!
    val jan20 = com.example.util.DateHelper.parseIsoDateToMillis("2026-01-20")!!
    val feb05 = com.example.util.DateHelper.parseIsoDateToMillis("2026-02-05")!!
    val entries = listOf(
      com.example.data.model.LedgerEntryEntity(
        syncId = "m1", type = "RECETTE", category = "COTISATION", title = "Mensualité A-101",
        amount = 100.0, entryDate = jan10
      ),
      com.example.data.model.LedgerEntryEntity(
        syncId = "m2", type = "RECETTE", category = "COTISATION", title = "Mensualité A-102",
        amount = 120.0, entryDate = jan15
      ),
      com.example.data.model.LedgerEntryEntity(
        syncId = "e1", type = "DEPENSE", category = "EAU", title = "Eau 1",
        amount = 30.0, entryDate = jan10
      ),
      com.example.data.model.LedgerEntryEntity(
        syncId = "e2", type = "DEPENSE", category = "EAU", title = "Eau 2",
        amount = 20.0, entryDate = jan20
      ),
      com.example.data.model.LedgerEntryEntity(
        syncId = "e3", type = "DEPENSE", category = "ELECTRICITE", title = "Électricité",
        amount = 60.0, entryDate = jan15
      ),
      // Février 2026 (inclus dans le global, exclu du récap Janvier)
      com.example.data.model.LedgerEntryEntity(
        syncId = "m3", type = "RECETTE", category = "COTISATION", title = "Mensualité B-201",
        amount = 150.0, entryDate = feb05
      ),
      com.example.data.model.LedgerEntryEntity(
        syncId = "e4", type = "DEPENSE", category = "ENTRETIEN", title = "Entretien",
        amount = 40.0, entryDate = feb05
      ),
      // Extra exclu de la caisse
      com.example.data.model.LedgerEntryEntity(
        syncId = "x1", type = "RECETTE", category = "COTISATION_EXTRA", title = "Extra",
        amount = 999.0, entryDate = jan15
      )
    )

    val model = com.example.util.CaisseHelper.buildDisplayModel(
      allLedgerEntries = entries,
      attachments = emptyList(),
      currency = "€",
      periodMode = com.example.util.CaissePeriodMode.PAR_MOIS,
      selectedMonthKey = "2026-01",
      startDateMillis = jan10,
      endDateMillis = feb05,
      typeFilter = com.example.util.CaisseTypeFilter.TOUT
    )

    // Global = toutes les opérations caisse (Janv + Févr = 7, hors Extra)
    assertTrue("Expected globalTotalCount=7, got ${model.globalTotalCount}", model.globalTotalCount == 7)
    assertTrue(model.globalIncomeLabel == com.example.util.Formatters.signedMoney(370.0, true, "€"))
    assertTrue(model.globalExpenseLabel == com.example.util.Formatters.signedMoney(150.0, false, "€"))
    assertTrue(model.globalNetBalanceLabel == com.example.util.Formatters.money(220.0, "€"))

    // Période sélectionnée = Janvier uniquement (5 opérations : 2 entrées, 3 sorties)
    assertTrue(model.periodCount == 5)
    assertTrue(model.periodIncomeCount == 2)
    assertTrue(model.periodExpenseCount == 3)
    assertTrue(model.periodIncomeLabel == com.example.util.Formatters.signedMoney(220.0, true, "€"))
    assertTrue(model.periodExpenseLabel == com.example.util.Formatters.signedMoney(110.0, false, "€"))
    assertTrue(model.periodNetBalanceLabel == com.example.util.Formatters.money(110.0, "€"))
    assertTrue(model.periodIsPositive)

    // Résumé par catégorie sur le mois sélectionné (Mensualités d'abord, puis par nombre desc)
    assertTrue(
      "Unexpected summary keys: ${model.periodCategorySummary.map { it.categoryKey }}",
      model.periodCategorySummary.map { it.categoryKey } == listOf("MENSUALITES", "EAU", "ELECTRICITE")
    )
    assertTrue(model.periodCategorySummary.first().count == 2)

    // Regroupement par catégorie dans la section mensuelle (Mensualités d'abord, puis montant desc)
    assertTrue(model.sections.size == 1)
    val groups = model.sections.first().categoryGroups
    assertTrue(
      "Unexpected group order: ${groups.map { it.categoryKey }}",
      groups.map { it.categoryKey } == listOf("MENSUALITES", "ELECTRICITE", "EAU")
    )
    assertTrue(groups[0].label == "Mensualités" && groups[0].count == 2 && groups[0].rows.size == 2)
    assertTrue(groups[2].count == 2 && groups[2].totalAmount == 50.0)

    // Le filtre Dépenses ne change pas le global ni le récapitulatif du mois, seulement les sections affichées
    val depOnlyModel = com.example.util.CaisseHelper.buildDisplayModel(
      allLedgerEntries = entries,
      attachments = emptyList(),
      currency = "€",
      periodMode = com.example.util.CaissePeriodMode.PAR_MOIS,
      selectedMonthKey = "2026-01",
      startDateMillis = jan10,
      endDateMillis = feb05,
      typeFilter = com.example.util.CaisseTypeFilter.DEPENSES
    )
    assertTrue(depOnlyModel.globalTotalCount == 7)
    assertTrue(depOnlyModel.periodCount == 5)
    assertTrue(depOnlyModel.sections.first().categoryGroups.none { it.isIncome })
  }

  @Test
  fun `caisse calendar basis groups mensualites by periodMonth supports custom categories and defaults to especes`() {
    // 1. Mode de paiement par défaut = Espèces
    val defaultLedger = com.example.data.model.LedgerEntryEntity(title = "Test", amount = 50.0)
    val defaultPayment = com.example.data.model.PaymentEntity(
      residentSyncId = "r1", periodMonth = "2026-01", amountPaid = 50.0, expectedAmount = 50.0, receiptRef = "R1"
    )
    val defaultExtra = com.example.data.model.ExtraContributionEntity(
      assessmentSyncId = "a1", residentSyncId = "r1", amountPaid = 50.0, receiptRef = "E1"
    )
    assertTrue(defaultLedger.method == com.example.data.model.PaymentMethod.ESPECES.name)
    assertTrue(defaultPayment.method == com.example.data.model.PaymentMethod.ESPECES.name)
    assertTrue(defaultExtra.method == com.example.data.model.PaymentMethod.ESPECES.name)

    // 2. Catégories personnalisées
    val key1 = com.example.data.model.LedgerCategoryResolver.createKey("Jardinage & Espaces verts")
    val key2 = com.example.data.model.LedgerCategoryResolver.createKey("Jardinage & Espaces verts", setOf(key1))
    assertTrue(key1.startsWith(com.example.data.model.LedgerCategoryResolver.CUSTOM_PREFIX))
    assertTrue(key2 != key1)
    val customCat = com.example.data.model.CustomLedgerCategory(
      key = key1, label = "Jardinage", type = com.example.data.model.LedgerType.DEPENSE
    )
    assertTrue(com.example.data.model.LedgerCategoryResolver.labelFor(key1, listOf(customCat)) == "Jardinage")
    assertTrue(
      com.example.data.model.LedgerCategoryResolver.optionsFor(
        com.example.data.model.LedgerType.DEPENSE, listOf(customCat)
      ).any { it.key == key1 && it.isCustom && it.label == "Jardinage" }
    )

    // 3. Paiement de Janvier et Février saisis à la hâte en Avril 2026
    val apr20 = com.example.util.DateHelper.parseIsoDateToMillis("2026-04-20")!!
    val jan12 = com.example.util.DateHelper.parseIsoDateToMillis("2026-01-12")!!
    val payments = listOf(
      com.example.data.model.PaymentEntity(
        syncId = "p-jan", residentSyncId = "r1", periodMonth = "2026-01",
        amountPaid = 100.0, expectedAmount = 100.0, paymentDate = apr20, receiptRef = "R-JAN"
      ),
      com.example.data.model.PaymentEntity(
        syncId = "p-feb", residentSyncId = "r1", periodMonth = "2026-02",
        amountPaid = 100.0, expectedAmount = 100.0, paymentDate = apr20, receiptRef = "R-FEB"
      )
    )
    val entries = listOf(
      com.example.data.model.LedgerEntryEntity(
        syncId = "l-jan", type = "RECETTE", category = "COTISATION", title = "Cotisation A-101",
        amount = 100.0, entryDate = apr20, linkedPaymentSyncId = "p-jan"
      ),
      com.example.data.model.LedgerEntryEntity(
        syncId = "l-feb", type = "RECETTE", category = "COTISATION", title = "Cotisation A-101",
        amount = 100.0, entryDate = apr20, linkedPaymentSyncId = "p-feb"
      ),
      com.example.data.model.LedgerEntryEntity(
        syncId = "l-jardin", type = "DEPENSE", category = key1, title = "Taille des haies",
        amount = 45.0, entryDate = jan12
      )
    )

    // En mode CALENDRIER, Janvier contient la mensualité de Janvier (bien que saisie en Avril) + la dépense Jardinage
    val calJan = com.example.util.CaisseHelper.buildDisplayModel(
      allLedgerEntries = entries,
      attachments = emptyList(),
      currency = "€",
      periodMode = com.example.util.CaissePeriodMode.PAR_MOIS,
      selectedMonthKey = "2026-01",
      startDateMillis = jan12,
      endDateMillis = apr20,
      typeFilter = com.example.util.CaisseTypeFilter.TOUT,
      payments = payments,
      dateBasis = com.example.util.CaisseMensualiteDateBasis.CALENDRIER,
      customCategories = listOf(customCat)
    )
    assertTrue("Expected 2 ops in Jan (calendar basis), got ${calJan.periodCount}", calJan.periodCount == 2)
    assertTrue(calJan.periodIncomeCount == 1 && calJan.periodExpenseCount == 1)
    assertTrue(calJan.periodCategorySummary.any { it.label == "Jardinage" && it.isCustomCategory })
    assertTrue(calJan.sections.first().categoryGroups.any { it.label == "Jardinage" })
    assertTrue(calJan.sections.first().rows.any { it.subtitle.contains("Mois payé") })

    // En mode DATE_ENTREE, Janvier ne contient que la dépense Jardinage (pas les mensualités saisies en Avril)
    val entryJan = com.example.util.CaisseHelper.buildDisplayModel(
      allLedgerEntries = entries,
      attachments = emptyList(),
      currency = "€",
      periodMode = com.example.util.CaissePeriodMode.PAR_MOIS,
      selectedMonthKey = "2026-01",
      startDateMillis = jan12,
      endDateMillis = apr20,
      typeFilter = com.example.util.CaisseTypeFilter.TOUT,
      payments = payments,
      dateBasis = com.example.util.CaisseMensualiteDateBasis.DATE_ENTREE,
      customCategories = listOf(customCat)
    )
    assertTrue(entryJan.periodCount == 1 && entryJan.periodIncomeCount == 0 && entryJan.periodExpenseCount == 1)
  }

  @Test
  fun `saved title helper deduplicates case insensitively and preserves recency`() {
    val merged = com.example.data.local.SavedTitleHelper.merge(
      persisted = listOf("Facture eau", "  ", "Jardinage", "facture EAU"),
      fromRecords = listOf("jardinage", "Électricité", "Nettoyage escaliers")
    )
    assertTrue(merged == listOf("Facture eau", "Jardinage", "Électricité", "Nettoyage escaliers"))

    val prepended = com.example.data.local.SavedTitleHelper.prepend(merged, "  électricité ")
    assertTrue(prepended == listOf("électricité", "Facture eau", "Jardinage", "Nettoyage escaliers"))

    val capped = com.example.data.local.SavedTitleHelper.merge(
      persisted = (1..70).map { "Titre $it" },
      fromRecords = emptyList(),
      maxCount = 5
    )
    assertTrue(capped.size == 5 && capped.first() == "Titre 1")
  }

  @Test
  fun `app settings json encodes decodes merges and bounds custom categories and saved titles`() {
    val cats = listOf(
      com.example.data.model.CustomLedgerCategory("CUSTOM_JARDIN", "Jardinage", com.example.data.model.LedgerType.DEPENSE),
      com.example.data.model.CustomLedgerCategory("CUSTOM_PARKING_B", "Parking B", com.example.data.model.LedgerType.RECETTE)
    )
    val encodedCats = com.example.data.local.AppSettingsJson.encodeCustomCategoriesBounded(cats)
    val decodedCats = com.example.data.local.AppSettingsJson.decodeCustomCategories(encodedCats)
    assertTrue(decodedCats == cats)

    val mergedCats = com.example.data.local.AppSettingsJson.mergeCustomCategories(
      primary = listOf(cats[0]),
      secondary = listOf(
        com.example.data.model.CustomLedgerCategory("CUSTOM_DUP", "jardinage", com.example.data.model.LedgerType.DEPENSE),
        cats[1]
      )
    )
    assertTrue(mergedCats.size == 2 && mergedCats.map { it.key } == listOf("CUSTOM_JARDIN", "CUSTOM_PARKING_B"))

    val manyCats = (1..300).map {
      com.example.data.model.CustomLedgerCategory("CUSTOM_CAT_$it", "Catégorie numéro $it avec un libellé assez long", com.example.data.model.LedgerType.DEPENSE)
    }
    val boundedCatsJson = com.example.data.local.AppSettingsJson.encodeCustomCategoriesBounded(manyCats, maxLength = 500)
    assertTrue(boundedCatsJson.length <= 500)
    assertTrue(com.example.data.local.AppSettingsJson.decodeCustomCategories(boundedCatsJson).isNotEmpty())

    val titles = listOf("Facture eau", "Ascenseur", "Citerne été")
    val encodedTitles = com.example.data.local.AppSettingsJson.encodeStringListBounded(titles)
    assertTrue(com.example.data.local.AppSettingsJson.decodeStringList(encodedTitles) == titles)

    val manyTitles = (1..200).map { "Intitulé de dépense numéro $it" }
    val boundedTitlesJson = com.example.data.local.AppSettingsJson.encodeStringListBounded(manyTitles, maxLength = 300)
    assertTrue(boundedTitlesJson.length <= 300)
    assertTrue(com.example.data.local.AppSettingsJson.decodeStringList(boundedTitlesJson).isNotEmpty())
  }
}


