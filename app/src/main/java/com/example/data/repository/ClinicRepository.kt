package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.Appointment
import com.example.data.model.AppointmentStatus
import com.example.data.model.Bill
import com.example.data.model.BillCategory
import com.example.data.model.BillLineItem
import com.example.data.model.BillStatus
import com.example.data.model.DoctorInfo
import com.example.data.model.MedicalRecord
import com.example.data.model.PatientProfile
import com.example.data.model.PaymentMethod
import com.example.data.model.PrescriptionItem
import com.example.data.model.RecordType
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.random.Random

class ClinicRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("请先使用 Google 账号登录")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun appointmentsCol(uid: String) = userDoc(uid).collection("appointments")
    private fun recordsCol(uid: String) = userDoc(uid).collection("records")
    private fun billsCol(uid: String) = userDoc(uid).collection("bills")

    fun observeProfile(userId: String): Flow<PatientProfile?> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId"
        emitAll(
            userDoc(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            PatientProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error -> logFlowErrorIfActive(error, userId, OperationType.GET, path); throw error }
        )
    }

    fun observeAppointments(userId: String): Flow<List<Appointment>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId/appointments"
        emitAll(
            appointmentsCol(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Appointment::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowErrorIfActive(error, userId, OperationType.LIST, path); throw error }
        )
    }

    fun observeRecords(userId: String): Flow<List<MedicalRecord>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId/records"
        emitAll(
            recordsCol(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MedicalRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.visitDate }
                }
                .catch { error -> logFlowErrorIfActive(error, userId, OperationType.LIST, path); throw error }
        )
    }

    fun observeBills(userId: String): Flow<List<Bill>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId/bills"
        emitAll(
            billsCol(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Bill::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<Bill> { it.status != BillStatus.UNPAID.name }
                            .thenByDescending { it.createdAt?.seconds ?: 0L }
                    )
                }
                .catch { error -> logFlowErrorIfActive(error, userId, OperationType.LIST, path); throw error }
        )
    }

    private fun logFlowErrorIfActive(
        error: Throwable,
        userId: String,
        op: OperationType,
        path: String,
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    suspend fun ensureInitialProfileAndSeed(defaultName: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val snap = userDoc(uid).get().await()
            if (snap.exists()) return Result.success(Unit)

            val patientName = defaultName.trim().take(40).ifBlank { "林晓明" }
            val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            val today = dateFmt.format(Date())
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, 1)
            val tomorrow = dateFmt.format(cal.time)
            cal.add(Calendar.DAY_OF_YEAR, -4)
            val threeDaysAgo = dateFmt.format(cal.time)
            cal.add(Calendar.DAY_OF_YEAR, -10)
            val twoWeeksAgo = dateFmt.format(cal.time)

            val batch = db.batch()
            val profilePayload = mapOf(
                "userId" to uid,
                "patientName" to patientName,
                "gender" to "男",
                "age" to 32L,
                "phone" to "138****6210",
                "medicareCardNo" to "3101****8821",
                "allergyInfo" to "暂无已知药物过敏史",
                "starterSeeded" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            batch.set(userDoc(uid), profilePayload)

            // 1. Upcoming appointment + linked unpaid registration bill
            val upcomingApptRef = appointmentsCol(uid).document("seed_appt_upcoming")
            batch.set(
                upcomingApptRef,
                mapOf(
                    "userId" to uid,
                    "ticketNumber" to "A024",
                    "patientName" to patientName,
                    "departmentId" to "cardiology",
                    "departmentName" to "心内科",
                    "doctorId" to "dr_wang",
                    "doctorName" to "王雅琳",
                    "doctorTitle" to "主任医师",
                    "visitDate" to tomorrow,
                    "timeSlot" to "09:30-10:00",
                    "roomLocation" to "门诊楼 3层 302诊室",
                    "fee" to 50.0,
                    "status" to AppointmentStatus.WAITING.name,
                    "symptomNote" to "近期偶发心悸胸闷，预约心内科复查心电图。",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            val regBillRef = billsCol(uid).document("seed_bill_reg")
            batch.set(
                regBillRef,
                mapOf(
                    "userId" to uid,
                    "billNumber" to "BILL-${today.replace("-", "")}-001",
                    "appointmentId" to upcomingApptRef.id,
                    "title" to "心内科专家挂号费",
                    "category" to BillCategory.REGISTRATION.name,
                    "departmentName" to "心内科",
                    "doctorName" to "王雅琳",
                    "items" to listOf(
                        BillLineItem("主任医师门诊挂号费", "次", 50.0, 1L).toMap()
                    ),
                    "totalAmount" to 50.0,
                    "insuranceCovered" to 35.0,
                    "patientPayAmount" to 15.0,
                    "status" to BillStatus.UNPAID.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            // 2. Past completed appointment + medical record + unpaid medication bill
            val pastApptRef = appointmentsCol(uid).document("seed_appt_past")
            batch.set(
                pastApptRef,
                mapOf(
                    "userId" to uid,
                    "ticketNumber" to "B012",
                    "patientName" to patientName,
                    "departmentId" to "respiratory",
                    "departmentName" to "呼吸内科",
                    "doctorId" to "dr_li",
                    "doctorName" to "李建国",
                    "doctorTitle" to "主任医师",
                    "visitDate" to threeDaysAgo,
                    "timeSlot" to "14:30-15:00",
                    "roomLocation" to "门诊楼 2层 215诊室",
                    "fee" to 50.0,
                    "status" to AppointmentStatus.COMPLETED.name,
                    "symptomNote" to "干咳咽痛5天，夜间略加重。",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            val rec1Ref = recordsCol(uid).document("seed_record_outpatient")
            batch.set(
                rec1Ref,
                mapOf(
                    "userId" to uid,
                    "recordNumber" to "EMR-2026-0108",
                    "appointmentId" to pastApptRef.id,
                    "patientName" to patientName,
                    "departmentName" to "呼吸内科",
                    "doctorName" to "李建国",
                    "doctorTitle" to "主任医师",
                    "visitDate" to threeDaysAgo,
                    "chiefComplaint" to "阵发性干咳伴咽部不适5天，无明显发热。",
                    "diagnosis" to "急性上呼吸道感染（恢复期）",
                    "examinationSummary" to "双肺呼吸音清，未闻及明显干湿性啰音；咽后壁轻度充血。",
                    "treatmentAdvice" to "多饮温水，清淡饮食，室内保持适宜湿度；如出现高热或咳脓痰请及时复诊。",
                    "vitalsSummary" to "血压 120/76 mmHg · 心率 74 次/分 · 体温 36.5℃",
                    "prescriptions" to listOf(
                        PrescriptionItem("氢溴酸右美沙芬口服液", "10ml", "每日3次", "5天", 28.0).toMap(),
                        PrescriptionItem("蒲地蓝消炎口服液", "10ml", "每日3次", "5天", 46.0).toMap(),
                    ),
                    "recordType" to RecordType.OUTPATIENT.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            val medBillRef = billsCol(uid).document("seed_bill_med")
            batch.set(
                medBillRef,
                mapOf(
                    "userId" to uid,
                    "billNumber" to "BILL-${threeDaysAgo.replace("-", "")}-008",
                    "appointmentId" to pastApptRef.id,
                    "recordId" to rec1Ref.id,
                    "title" to "呼吸内科门诊处方药费",
                    "category" to BillCategory.MEDICATION.name,
                    "departmentName" to "呼吸内科",
                    "doctorName" to "李建国",
                    "items" to listOf(
                        BillLineItem("氢溴酸右美沙芬口服液", "100ml/瓶", 28.0, 1L).toMap(),
                        BillLineItem("蒲地蓝消炎口服液", "10ml×10支/盒", 46.0, 1L).toMap(),
                    ),
                    "totalAmount" to 74.0,
                    "insuranceCovered" to 44.4,
                    "patientPayAmount" to 29.6,
                    "status" to BillStatus.UNPAID.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            // 3. Past lab report + paid bill receipt
            val rec2Ref = recordsCol(uid).document("seed_record_lab")
            batch.set(
                rec2Ref,
                mapOf(
                    "userId" to uid,
                    "recordNumber" to "LAB-2026-0042",
                    "patientName" to patientName,
                    "departmentName" to "检验科",
                    "doctorName" to "陈思雨",
                    "doctorTitle" to "副主任医师",
                    "visitDate" to twoWeeksAgo,
                    "chiefComplaint" to "年度基础健康筛查复检。",
                    "diagnosis" to "血常规及生化指标基本正常",
                    "examinationSummary" to "白细胞 6.4×10⁹/L（正常），血红蛋白 148g/L（正常），空腹血糖 5.1mmol/L（正常）。",
                    "treatmentAdvice" to "保持均衡膳食与规律有氧运动，建议半年后复查血脂。",
                    "vitalsSummary" to "血压 118/75 mmHg · 心率 70 次/分 · BMI 22.1",
                    "prescriptions" to emptyList<Map<String, Any>>(),
                    "recordType" to RecordType.LAB.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            val paidBillRef = billsCol(uid).document("seed_bill_paid")
            batch.set(
                paidBillRef,
                mapOf(
                    "userId" to uid,
                    "billNumber" to "BILL-${twoWeeksAgo.replace("-", "")}-019",
                    "recordId" to rec2Ref.id,
                    "title" to "常规血检与生化检查费",
                    "category" to BillCategory.EXAM.name,
                    "departmentName" to "检验科",
                    "doctorName" to "陈思雨",
                    "items" to listOf(
                        BillLineItem("五分类血常规检查", "次", 32.0, 1L).toMap(),
                        BillLineItem("肝肾功能与空腹血糖组合", "套", 148.0, 1L).toMap(),
                    ),
                    "totalAmount" to 180.0,
                    "insuranceCovered" to 126.0,
                    "patientPayAmount" to 54.0,
                    "status" to BillStatus.PAID.name,
                    "paymentMethod" to PaymentMethod.MEDICARE.name,
                    "paidAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        patientName: String,
        gender: String,
        age: Long,
        phone: String,
        medicareCardNo: String,
        allergyInfo: String,
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val cleanName = patientName.trim().take(40)
            require(cleanName.isNotEmpty()) { "请输入患者姓名" }
            val safeGender = if (gender in listOf("男", "女", "保密")) gender else "保密"
            val safeAge = age.coerceIn(0L, 130L)
            val payload = mapOf(
                "patientName" to cleanName,
                "gender" to safeGender,
                "age" to safeAge,
                "phone" to phone.trim().take(30),
                "medicareCardNo" to medicareCardNo.trim().take(40),
                "allergyInfo" to allergyInfo.trim().take(200),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            userDoc(uid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createAppointmentAndBill(
        patientName: String,
        doctor: DoctorInfo,
        visitDate: String,
        timeSlot: String,
        symptomNote: String,
    ): Result<Pair<String, String>> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val cleanPatient = patientName.trim().take(40).ifBlank { "林晓明" }
            val cleanNote = symptomNote.trim().take(300)
            val apptRef = appointmentsCol(uid).document()
            val billRef = billsCol(uid).document()
            path = apptRef.path

            val prefix = when (doctor.departmentId) {
                "cardiology" -> "A"
                "respiratory" -> "B"
                "pediatrics" -> "C"
                "gastro" -> "D"
                else -> "E"
            }
            val ticketNum = "$prefix${Random.nextInt(10, 99)}${Random.nextInt(0, 9)}"
            val billNo = "BILL-${visitDate.replace("-", "")}-${Random.nextInt(100, 999)}"
            val insuranceCovered = roundMoney(doctor.fee * 0.7)
            val patientPay = roundMoney(doctor.fee - insuranceCovered)

            val apptPayload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "ticketNumber" to ticketNum,
                "patientName" to cleanPatient,
                "departmentId" to doctor.departmentId,
                "departmentName" to doctor.departmentName,
                "doctorId" to doctor.id,
                "doctorName" to doctor.name,
                "doctorTitle" to doctor.title,
                "visitDate" to visitDate.take(20),
                "timeSlot" to timeSlot.take(30),
                "roomLocation" to doctor.roomLocation.take(60),
                "fee" to doctor.fee,
                "status" to AppointmentStatus.WAITING.name,
                "symptomNote" to cleanNote.ifBlank { null },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            val billPayload = mapOf<String, Any>(
                "userId" to uid,
                "billNumber" to billNo,
                "appointmentId" to apptRef.id,
                "title" to "${doctor.departmentName}${doctor.title}挂号费",
                "category" to BillCategory.REGISTRATION.name,
                "departmentName" to doctor.departmentName,
                "doctorName" to doctor.name,
                "items" to listOf(
                    BillLineItem("${doctor.title}门诊挂号费", "次", doctor.fee, 1L).toMap()
                ),
                "totalAmount" to doctor.fee,
                "insuranceCovered" to insuranceCovered,
                "patientPayAmount" to patientPay,
                "status" to BillStatus.UNPAID.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )

            val batch = db.batch()
            batch.set(apptRef, apptPayload)
            batch.set(billRef, billPayload)
            batch.commit().await()
            Result.success(apptRef.id to billRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun advanceAppointmentStatus(appointment: Appointment): Result<AppointmentStatus> {
        var path = "users"
        return try {
            val uid = requireUserId()
            require(appointment.id.isNotBlank()) { "Appointment ID missing" }
            val current = appointment.statusEnum()
            val next = when (current) {
                AppointmentStatus.WAITING -> AppointmentStatus.IN_PROGRESS
                AppointmentStatus.IN_PROGRESS -> AppointmentStatus.COMPLETED
                else -> return Result.success(current)
            }
            val apptRef = appointmentsCol(uid).document(appointment.id)
            path = apptRef.path

            val batch = db.batch()
            batch.update(
                apptRef,
                mapOf(
                    "status" to next.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            if (next == AppointmentStatus.COMPLETED) {
                val recRef = recordsCol(uid).document()
                val billRef = billsCol(uid).document()
                val recNo = "EMR-${appointment.visitDate.replace("-", "")}-${Random.nextInt(100, 999)}"
                val billNo = "BILL-${appointment.visitDate.replace("-", "")}-${Random.nextInt(100, 999)}"
                val prescriptions = listOf(
                    PrescriptionItem("对症缓解颗粒", "1袋", "每日2次", "5天", 32.0),
                    PrescriptionItem("常规养护维生素片", "1片", "每日1次", "14天", 26.0),
                )
                val medTotal = roundMoney(prescriptions.sumOf { it.price })
                val examPrice = 60.0
                val total = roundMoney(medTotal + examPrice)
                val covered = roundMoney(total * 0.6)
                val patientPay = roundMoney(total - covered)

                val recPayload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "recordNumber" to recNo,
                    "appointmentId" to appointment.id,
                    "patientName" to appointment.patientName,
                    "departmentName" to appointment.departmentName,
                    "doctorName" to appointment.doctorName,
                    "doctorTitle" to appointment.doctorTitle,
                    "visitDate" to appointment.visitDate,
                    "chiefComplaint" to appointment.symptomNote.ifBlank { "常规门诊咨询与复诊评估。" },
                    "diagnosis" to "${appointment.departmentName}门诊评估（症状轻度）",
                    "examinationSummary" to "常规体格检查已完成，生命体征平稳，建议结合检查结果随访。",
                    "treatmentAdvice" to "按处方规律服药，注意作息与饮食；如症状持续请1周后复诊。",
                    "vitalsSummary" to "血压 121/77 mmHg · 心率 76 次/分 · 体温 36.6℃",
                    "prescriptions" to prescriptions.map { it.toMap() },
                    "recordType" to RecordType.OUTPATIENT.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }

                val billPayload = mapOf<String, Any>(
                    "userId" to uid,
                    "billNumber" to billNo,
                    "appointmentId" to appointment.id,
                    "recordId" to recRef.id,
                    "title" to "${appointment.departmentName}检查及处方药费",
                    "category" to BillCategory.MEDICATION.name,
                    "departmentName" to appointment.departmentName,
                    "doctorName" to appointment.doctorName,
                    "items" to listOf(
                        BillLineItem("门诊常规检查", "次", examPrice, 1L).toMap(),
                        BillLineItem("对症缓解颗粒", "5天装", 32.0, 1L).toMap(),
                        BillLineItem("常规养护维生素片", "14片/瓶", 26.0, 1L).toMap(),
                    ),
                    "totalAmount" to total,
                    "insuranceCovered" to covered,
                    "patientPayAmount" to patientPay,
                    "status" to BillStatus.UNPAID.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                batch.set(recRef, recPayload)
                batch.set(billRef, billPayload)
            }

            batch.commit().await()
            Result.success(next)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelAppointment(
        appointment: Appointment,
        linkedUnpaidBills: List<Bill>,
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            require(appointment.id.isNotBlank()) { "Appointment ID missing" }
            val apptRef = appointmentsCol(uid).document(appointment.id)
            path = apptRef.path
            val batch = db.batch()
            batch.update(
                apptRef,
                mapOf(
                    "status" to AppointmentStatus.CANCELLED.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            linkedUnpaidBills.filter { it.status == BillStatus.UNPAID.name }.forEach { bill ->
                batch.update(
                    billsCol(uid).document(bill.id),
                    mapOf(
                        "status" to BillStatus.REFUNDED.name,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addMedicalRecord(
        patientName: String,
        departmentName: String,
        doctorName: String,
        visitDate: String,
        recordType: RecordType,
        chiefComplaint: String,
        diagnosis: String,
        examinationSummary: String,
        treatmentAdvice: String,
    ): Result<String> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = recordsCol(uid).document()
            path = ref.path
            val cleanDept = departmentName.trim().take(40).ifBlank { "综合门诊" }
            val cleanDoctor = doctorName.trim().take(40).ifBlank { "主诊医师" }
            val cleanComplaint = chiefComplaint.trim().take(300)
            val cleanDiagnosis = diagnosis.trim().take(200)
            val cleanAdvice = treatmentAdvice.trim().take(500).ifBlank { "遵医嘱随访观察。" }
            require(cleanComplaint.isNotEmpty() && cleanDiagnosis.isNotEmpty()) { "请填写主诉和诊断结果" }

            val recNo = "EXT-${visitDate.replace("-", "")}-${Random.nextInt(100, 999)}"
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "recordNumber" to recNo,
                "patientName" to patientName.trim().take(40).ifBlank { "林晓明" },
                "departmentName" to cleanDept,
                "doctorName" to cleanDoctor,
                "doctorTitle" to "门诊医师",
                "visitDate" to visitDate.take(20),
                "chiefComplaint" to cleanComplaint,
                "diagnosis" to cleanDiagnosis,
                "examinationSummary" to examinationSummary.trim().take(500).ifBlank { null },
                "treatmentAdvice" to cleanAdvice,
                "prescriptions" to emptyList<Map<String, Any>>(),
                "recordType" to recordType.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun payBill(billId: String, method: PaymentMethod): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            require(billId.isNotBlank()) { "账单ID无效" }
            val ref = billsCol(uid).document(billId)
            path = ref.path
            ref.update(
                mapOf(
                    "status" to BillStatus.PAID.name,
                    "paymentMethod" to method.name,
                    "paidAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun payBillsBatch(billIds: List<String>, method: PaymentMethod): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val cleanIds = billIds.filter { it.isNotBlank() }.distinct()
            if (cleanIds.isEmpty()) return Result.success(Unit)
            path = "users/$uid/bills"
            val batch = db.batch()
            cleanIds.forEach { billId ->
                batch.update(
                    billsCol(uid).document(billId),
                    mapOf(
                        "status" to BillStatus.PAID.name,
                        "paymentMethod" to method.name,
                        "paidAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAppointmentSymptom(
        appointmentId: String,
        symptomNote: String,
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            require(appointmentId.isNotBlank()) { "Appointment ID missing" }
            val ref = appointmentsCol(uid).document(appointmentId)
            path = ref.path
            ref.update(
                mapOf(
                    "symptomNote" to symptomNote.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMedicalRecord(
        recordId: String,
        chiefComplaint: String,
        diagnosis: String,
        examinationSummary: String,
        treatmentAdvice: String,
        vitalsSummary: String,
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            require(recordId.isNotBlank()) { "Record ID missing" }
            val cleanComplaint = chiefComplaint.trim().take(300)
            val cleanDiagnosis = diagnosis.trim().take(200)
            val cleanAdvice = treatmentAdvice.trim().take(500).ifBlank { "遵医嘱随访观察。" }
            require(cleanComplaint.isNotEmpty() && cleanDiagnosis.isNotEmpty()) { "请填写主诉和诊断结果" }
            val ref = recordsCol(uid).document(recordId)
            path = ref.path
            ref.update(
                mapOf(
                    "chiefComplaint" to cleanComplaint,
                    "diagnosis" to cleanDiagnosis,
                    "examinationSummary" to examinationSummary.trim().take(500),
                    "treatmentAdvice" to cleanAdvice,
                    "vitalsSummary" to vitalsSummary.trim().take(120),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMedicalRecord(recordId: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            require(recordId.isNotBlank()) { "Record ID missing" }
            val ref = recordsCol(uid).document(recordId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun roundMoney(value: Double): Double = (value * 100.0).roundToInt() / 100.0
}
