package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Appointment
import com.example.data.model.AppointmentStatus
import com.example.data.model.Bill
import com.example.data.model.BillStatus
import com.example.data.model.DoctorInfo
import com.example.data.model.MedicalRecord
import com.example.data.model.PatientProfile
import com.example.data.model.PaymentMethod
import com.example.data.model.RecordType
import com.example.data.repository.ClinicRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class ClinicMessage(
    val text: String,
    val isError: Boolean = false,
)

class ClinicViewModel(
    private val repository: ClinicRepository,
    private val currentUserId: String,
    private val displayNameHint: String,
) : ViewModel() {

    private val _busy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _messages = MutableSharedFlow<ClinicMessage>(extraBufferCapacity = 4)
    val messages: SharedFlow<ClinicMessage> = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            val res = repository.ensureInitialProfileAndSeed(displayNameHint)
            res.onFailure { err ->
                Log.w(TAG, "Initial profile seed failed", err)
            }
        }
    }

    val profileState: StateFlow<UiState<PatientProfile?>> = repository.observeProfile(currentUserId)
        .map<PatientProfile?, UiState<PatientProfile?>> { UiState.Success(it) }
        .catch { error -> emit(unwrapToError(error, "读取患者档案失败")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val appointmentsState: StateFlow<UiState<List<Appointment>>> = repository.observeAppointments(currentUserId)
        .map<List<Appointment>, UiState<List<Appointment>>> { UiState.Success(it) }
        .catch { error -> emit(unwrapToError(error, "读取挂号记录失败")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val recordsState: StateFlow<UiState<List<MedicalRecord>>> = repository.observeRecords(currentUserId)
        .map<List<MedicalRecord>, UiState<List<MedicalRecord>>> { UiState.Success(it) }
        .catch { error -> emit(unwrapToError(error, "读取电子病历失败")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val billsState: StateFlow<UiState<List<Bill>>> = repository.observeBills(currentUserId)
        .map<List<Bill>, UiState<List<Bill>>> { UiState.Success(it) }
        .catch { error -> emit(unwrapToError(error, "读取缴费账单失败")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val unpaidBillCount: StateFlow<Int> = billsState
        .map { state ->
            (state as? UiState.Success)?.data?.count { it.status == BillStatus.UNPAID.name } ?: 0
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    val totalUnpaidAmount: StateFlow<Double> = billsState
        .map { state ->
            (state as? UiState.Success)?.data
                ?.filter { it.status == BillStatus.UNPAID.name }
                ?.sumOf { it.patientPayAmount } ?: 0.0
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0.0)

    val totalPaidAmount: StateFlow<Double> = billsState
        .map { state ->
            (state as? UiState.Success)?.data
                ?.filter { it.status == BillStatus.PAID.name }
                ?.sumOf { it.patientPayAmount } ?: 0.0
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0.0)

    val totalInsuranceSaved: StateFlow<Double> = billsState
        .map { state ->
            (state as? UiState.Success)?.data
                ?.filter { it.status == BillStatus.PAID.name }
                ?.sumOf { it.insuranceCovered } ?: 0.0
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0.0)

    val activeAppointment: StateFlow<Appointment?> = combine(appointmentsState) { states ->
        val list = (states[0] as? UiState.Success)?.data.orEmpty()
        list.firstOrNull { it.status == AppointmentStatus.IN_PROGRESS.name }
            ?: list.firstOrNull { it.status == AppointmentStatus.WAITING.name }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    fun currentPatientName(): String =
        (profileState.value as? UiState.Success)?.data?.patientName?.ifBlank { displayNameHint }
            ?: displayNameHint.ifBlank { "林晓明" }

    fun updateProfile(
        patientName: String,
        gender: String,
        age: Long,
        phone: String,
        medicareCardNo: String,
        allergyInfo: String,
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.updateProfile(
                patientName = patientName,
                gender = gender,
                age = age,
                phone = phone,
                medicareCardNo = medicareCardNo,
                allergyInfo = allergyInfo,
            )
            _busy.value = false
            result.onSuccess {
                _messages.tryEmit(ClinicMessage("患者档案已更新"))
                onDone()
            }.onFailure {
                _messages.tryEmit(ClinicMessage(it.localizedMessage ?: "更新失败，请重试", isError = true))
            }
        }
    }

    fun bookAppointment(
        doctor: DoctorInfo,
        visitDate: String,
        timeSlot: String,
        symptomNote: String,
        onBooked: (appointmentId: String, billId: String) -> Unit,
    ) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.createAppointmentAndBill(
                patientName = currentPatientName(),
                doctor = doctor,
                visitDate = visitDate,
                timeSlot = timeSlot,
                symptomNote = symptomNote,
            )
            _busy.value = false
            result.onSuccess { (apptId, billId) ->
                _messages.tryEmit(ClinicMessage("挂号成功，已生成待缴挂号费账单"))
                onBooked(apptId, billId)
            }.onFailure {
                _messages.tryEmit(ClinicMessage(it.localizedMessage ?: "预约挂号失败", isError = true))
            }
        }
    }

    fun advanceAppointment(appointment: Appointment) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.advanceAppointmentStatus(appointment)
            _busy.value = false
            result.onSuccess { next ->
                val msg = when (next) {
                    AppointmentStatus.IN_PROGRESS -> "已叫号，进入就诊中状态"
                    AppointmentStatus.COMPLETED -> "就诊已完成，已自动生成电子病历与处方账单"
                    else -> "状态已更新"
                }
                _messages.tryEmit(ClinicMessage(msg))
            }.onFailure {
                _messages.tryEmit(ClinicMessage(it.localizedMessage ?: "状态更新失败", isError = true))
            }
        }
    }

    fun cancelAppointment(appointment: Appointment, onCancelled: () -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            val allBills = (billsState.value as? UiState.Success)?.data.orEmpty()
            val linkedUnpaid = allBills.filter {
                it.appointmentId == appointment.id && it.status == BillStatus.UNPAID.name
            }
            val result = repository.cancelAppointment(appointment, linkedUnpaid)
            _busy.value = false
            result.onSuccess {
                val msg = if (linkedUnpaid.isNotEmpty()) {
                    "已取消挂号，并自动关闭关联待缴账单"
                } else {
                    "已取消本次挂号"
                }
                _messages.tryEmit(ClinicMessage(msg))
                onCancelled()
            }.onFailure {
                _messages.tryEmit(ClinicMessage(it.localizedMessage ?: "取消挂号失败", isError = true))
            }
        }
    }

    fun addExternalRecord(
        departmentName: String,
        doctorName: String,
        visitDate: String,
        recordType: RecordType,
        chiefComplaint: String,
        diagnosis: String,
        examinationSummary: String,
        treatmentAdvice: String,
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.addMedicalRecord(
                patientName = currentPatientName(),
                departmentName = departmentName,
                doctorName = doctorName,
                visitDate = visitDate,
                recordType = recordType,
                chiefComplaint = chiefComplaint,
                diagnosis = diagnosis,
                examinationSummary = examinationSummary,
                treatmentAdvice = treatmentAdvice,
            )
            _busy.value = false
            result.onSuccess {
                _messages.tryEmit(ClinicMessage("已新增电子病历记录"))
                onDone()
            }.onFailure {
                _messages.tryEmit(ClinicMessage(it.localizedMessage ?: "新增病历失败", isError = true))
            }
        }
    }

    fun payBill(billId: String, method: PaymentMethod, onPaid: () -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.payBill(billId, method)
            _busy.value = false
            result.onSuccess {
                _messages.tryEmit(ClinicMessage("缴费成功（${method.label}）"))
                onPaid()
            }.onFailure {
                _messages.tryEmit(ClinicMessage(it.localizedMessage ?: "支付失败，请重试", isError = true))
            }
        }
    }

    fun payBillsBatch(billIds: List<String>, method: PaymentMethod, onPaid: () -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.payBillsBatch(billIds, method)
            _busy.value = false
            result.onSuccess {
                _messages.tryEmit(ClinicMessage("已完成 ${billIds.size} 笔账单合并支付"))
                onPaid()
            }.onFailure {
                _messages.tryEmit(ClinicMessage(it.localizedMessage ?: "批量支付失败", isError = true))
            }
        }
    }

    fun updateAppointmentSymptom(appointmentId: String, symptomNote: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.updateAppointmentSymptom(appointmentId, symptomNote)
            _busy.value = false
            result.onSuccess {
                _messages.tryEmit(ClinicMessage("症状描述已更新"))
                onDone()
            }.onFailure {
                _messages.tryEmit(ClinicMessage(it.localizedMessage ?: "更新症状失败", isError = true))
            }
        }
    }

    fun updateMedicalRecord(
        recordId: String,
        chiefComplaint: String,
        diagnosis: String,
        examinationSummary: String,
        treatmentAdvice: String,
        vitalsSummary: String,
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.updateMedicalRecord(
                recordId = recordId,
                chiefComplaint = chiefComplaint,
                diagnosis = diagnosis,
                examinationSummary = examinationSummary,
                treatmentAdvice = treatmentAdvice,
                vitalsSummary = vitalsSummary,
            )
            _busy.value = false
            result.onSuccess {
                _messages.tryEmit(ClinicMessage("电子病历已更新"))
                onDone()
            }.onFailure {
                _messages.tryEmit(ClinicMessage(it.localizedMessage ?: "更新病历失败", isError = true))
            }
        }
    }

    fun deleteMedicalRecord(recordId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.deleteMedicalRecord(recordId)
            _busy.value = false
            result.onSuccess {
                _messages.tryEmit(ClinicMessage("已删除该条病历记录"))
                onDeleted()
            }.onFailure {
                _messages.tryEmit(ClinicMessage(it.localizedMessage ?: "删除病历失败", isError = true))
            }
        }
    }

    private fun unwrapToError(error: Throwable, fallback: String): UiState.Error {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, fallback, rootError)
        return UiState.Error(rootError.localizedMessage ?: fallback)
    }

    private companion object {
        const val TAG = "ClinicViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
