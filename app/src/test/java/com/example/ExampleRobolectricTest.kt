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
}
