package com.example

import com.example.data.model.AppointmentStatus
import com.example.data.model.BillCategory
import com.example.data.model.BillLineItem
import com.example.data.model.BillStatus
import com.example.data.model.HospitalCatalog
import com.example.data.model.PaymentMethod
import com.example.data.model.RecordType
import com.example.ui.components.formatCny
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun enumParsing_fallsBackSafelyOnUnknownValues() {
        assertEquals(AppointmentStatus.WAITING, AppointmentStatus.fromRaw("UNKNOWN"))
        assertEquals(AppointmentStatus.COMPLETED, AppointmentStatus.fromRaw("COMPLETED"))
        assertEquals(RecordType.OUTPATIENT, RecordType.fromRaw("BAD"))
        assertEquals(RecordType.LAB, RecordType.fromRaw("LAB"))
        assertEquals(BillCategory.REGISTRATION, BillCategory.fromRaw("NONE"))
        assertEquals(BillStatus.UNPAID, BillStatus.fromRaw("INVALID"))
        assertEquals(PaymentMethod.MEDICARE, PaymentMethod.fromRaw("CRYPTO"))
    }

    @Test
    fun billLineItem_computesLineTotalAndMap() {
        val item = BillLineItem(name = "五分类血常规", spec = "次", unitPrice = 32.5, quantity = 2L)
        assertEquals(65.0, item.lineTotal(), 0.001)
        val map = item.toMap()
        assertEquals("五分类血常规", map["name"])
        assertEquals(2L, map["quantity"])
    }

    @Test
    fun hospitalCatalog_containsValidDepartmentsAndDoctors() {
        assertTrue(HospitalCatalog.departments.size >= 8)
        assertTrue(HospitalCatalog.doctors.size >= 8)
        HospitalCatalog.departments.forEach { dept ->
            val docs = HospitalCatalog.doctorsForDepartment(dept.id)
            assertTrue("Expected at least one doctor in ${dept.name}", docs.isNotEmpty())
        }
    }

    @Test
    fun formatCny_formatsTwoDecimalPlaces() {
        assertEquals("¥15.00", formatCny(15.0))
        assertEquals("¥29.60", formatCny(29.6))
    }
}
