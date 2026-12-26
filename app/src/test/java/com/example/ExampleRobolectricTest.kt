package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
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
    val state = com.example.ui.SyndicUiState(
      settings = com.example.data.local.AppSettings(
        residenceName = "Residence Strasbourg",
        residenceAddress = "12 rue Test",
        currencySymbol = "€"
      ),
      residents = listOf(resident),
      ledgerEntries = listOf(
        com.example.data.model.LedgerEntryEntity(
          syncId = "l1", type = "RECETTE", category = "COTISATION", title = "Cotisation; Janvier",
          description = "Note", amount = 120.0, entryDate = now, method = "ESPECES",
          receiptRef = "REC-1", recordedByRole = "SYNDIC"
        ),
        com.example.data.model.LedgerEntryEntity(
          syncId = "l2", type = "DEPENSE", category = "EAU", title = "Facture eau & gaz",
          description = "", amount = 45.5, entryDate = now, method = "VIREMENT",
          receiptRef = "FAC-1", recordedByRole = "SYNDIC"
        )
      ),
      payments = listOf(
        com.example.data.model.PaymentEntity(
          syncId = "p1", residentSyncId = "r1", periodMonth = "2026-01",
          amountPaid = 120.0, expectedAmount = 120.0, paymentDate = now,
          method = "ESPECES", receiptRef = "REC-1", collectedByRole = "GARDIEN"
        )
      )
    )
    val customRange = com.example.util.AccountingReportExporter.computeDateRange(
      preset = com.example.util.ReportPeriodPreset.CUSTOM,
      customStartMs = now - 86_400_000L,
      customEndMs = now + 86_400_000L
    )
    val onlyIncomeCriteria = com.example.util.ReportCriteria(
      includeSummary = true, includeIncome = true, includeExpenses = false,
      includeExtras = false, includePayments = false, includeArrears = false
    )
    val dataset = com.example.util.AccountingReportExporter.buildDataset(state, customRange, onlyIncomeCriteria, now)
    assertTrue(dataset.totalIncome == 120.0 && dataset.totalExpense == 45.5)

    val csv = com.example.util.AccountingReportExporter.buildCsv(dataset)
    assertTrue(csv.startsWith("\uFEFF"))
    assertTrue(csv.contains("\"Cotisation; Janvier\""))
    assertTrue(!csv.contains("DÉPENSES ("))

    val excel = com.example.util.AccountingReportExporter.buildExcelXml(dataset)
    assertTrue(excel.contains("<Workbook"))
    assertTrue(excel.contains("Synthèse"))
    assertTrue(excel.contains("Écritures"))

    val csvRes = com.example.util.AccountingReportExporter.exportReport(
      context = context, state = state, format = com.example.util.ReportFormat.CSV,
      dateRange = customRange, criteria = com.example.util.ReportCriteria()
    )
    assertTrue("Expected CSV export success: ${csvRes.exceptionOrNull()}", csvRes.isSuccess)
    val csvReport = csvRes.getOrThrow()
    assertTrue(csvReport.file.exists() && csvReport.byteSize > 0L)

    val excelRes = com.example.util.AccountingReportExporter.exportReport(
      context = context, state = state, format = com.example.util.ReportFormat.EXCEL,
      dateRange = customRange, criteria = com.example.util.ReportCriteria()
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
}
