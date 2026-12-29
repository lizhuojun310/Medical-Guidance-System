package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AppointmentStatus(val label: String) {
    WAITING("待就诊"),
    IN_PROGRESS("就诊中"),
    COMPLETED("已完成"),
    CANCELLED("已取消");

    companion object {
        fun fromRaw(raw: String): AppointmentStatus =
            entries.firstOrNull { it.name == raw } ?: WAITING
    }
}

enum class RecordType(val label: String) {
    OUTPATIENT("门诊病历"),
    LAB("检查报告"),
    PRESCRIPTION("处方单");

    companion object {
        fun fromRaw(raw: String): RecordType =
            entries.firstOrNull { it.name == raw } ?: OUTPATIENT
    }
}

enum class BillCategory(val label: String) {
    REGISTRATION("挂号费"),
    MEDICATION("药品费"),
    EXAM("检查费"),
    TREATMENT("治疗费");

    companion object {
        fun fromRaw(raw: String): BillCategory =
            entries.firstOrNull { it.name == raw } ?: REGISTRATION
    }
}

enum class BillStatus(val label: String) {
    UNPAID("待缴费"),
    PAID("已缴费"),
    REFUNDED("已退费");

    companion object {
        fun fromRaw(raw: String): BillStatus =
            entries.firstOrNull { it.name == raw } ?: UNPAID
    }
}

enum class PaymentMethod(val label: String, val subtitle: String) {
    MEDICARE("医保电子凭证", "优先使用医保个人账户余额"),
    WECHAT("微信支付", "快捷零钱/银行卡免密支付"),
    ALIPAY("支付宝", "支持花呗与储蓄卡支付");

    companion object {
        fun fromRaw(raw: String): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: MEDICARE
    }
}

@Keep
@IgnoreExtraProperties
data class PatientProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val patientName: String = "林晓明",
    val gender: String = "男",
    val age: Long = 32L,
    val phone: String = "",
    val medicareCardNo: String = "",
    val allergyInfo: String = "",
    val starterSeeded: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Appointment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val ticketNumber: String = "",
    val patientName: String = "",
    val departmentId: String = "",
    val departmentName: String = "",
    val doctorId: String = "",
    val doctorName: String = "",
    val doctorTitle: String = "",
    val visitDate: String = "",
    val timeSlot: String = "",
    val roomLocation: String = "",
    val fee: Double = 0.0,
    val status: String = AppointmentStatus.WAITING.name,
    val symptomNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun statusEnum(): AppointmentStatus = AppointmentStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class PrescriptionItem(
    val name: String = "",
    val dosage: String = "",
    val frequency: String = "",
    val duration: String = "",
    val price: Double = 0.0,
) {
    fun toMap(): Map<String, Any> = mapOf(
        "name" to name,
        "dosage" to dosage,
        "frequency" to frequency,
        "duration" to duration,
        "price" to price,
    )
}

@Keep
@IgnoreExtraProperties
data class MedicalRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val recordNumber: String = "",
    val appointmentId: String = "",
    val patientName: String = "",
    val departmentName: String = "",
    val doctorName: String = "",
    val doctorTitle: String = "",
    val visitDate: String = "",
    val chiefComplaint: String = "",
    val diagnosis: String = "",
    val examinationSummary: String = "",
    val treatmentAdvice: String = "",
    val vitalsSummary: String = "",
    val prescriptions: List<PrescriptionItem> = emptyList(),
    val recordType: String = RecordType.OUTPATIENT.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun typeEnum(): RecordType = RecordType.fromRaw(recordType)
}

@Keep
@IgnoreExtraProperties
data class BillLineItem(
    val name: String = "",
    val spec: String = "",
    val unitPrice: Double = 0.0,
    val quantity: Long = 1L,
) {
    fun lineTotal(): Double = unitPrice * quantity

    fun toMap(): Map<String, Any> = mapOf(
        "name" to name,
        "spec" to spec,
        "unitPrice" to unitPrice,
        "quantity" to quantity,
    )
}

@Keep
@IgnoreExtraProperties
data class Bill(
    @DocumentId val id: String = "",
    val userId: String = "",
    val billNumber: String = "",
    val appointmentId: String = "",
    val recordId: String = "",
    val title: String = "",
    val category: String = BillCategory.REGISTRATION.name,
    val departmentName: String = "",
    val doctorName: String = "",
    val items: List<BillLineItem> = emptyList(),
    val totalAmount: Double = 0.0,
    val insuranceCovered: Double = 0.0,
    val patientPayAmount: Double = 0.0,
    val status: String = BillStatus.UNPAID.name,
    val paymentMethod: String = "",
    val paidAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun categoryEnum(): BillCategory = BillCategory.fromRaw(category)
    fun statusEnum(): BillStatus = BillStatus.fromRaw(status)
    fun paymentMethodEnum(): PaymentMethod? =
        paymentMethod.takeIf { it.isNotBlank() }?.let { PaymentMethod.fromRaw(it) }
}

// Static reference catalog models (bundled in-app)
data class DepartmentInfo(
    val id: String,
    val name: String,
    val buildingFloor: String,
    val description: String,
    val waitingCount: Int,
    val iconKey: String,
)

data class DoctorInfo(
    val id: String,
    val departmentId: String,
    val departmentName: String,
    val name: String,
    val title: String,
    val specialty: String,
    val roomLocation: String,
    val fee: Double,
    val rating: Double,
    val remainingSlots: Int,
    val avatarKey: String,
    val availableSlots: List<String>,
)
