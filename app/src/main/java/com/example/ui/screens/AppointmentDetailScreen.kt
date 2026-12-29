package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Appointment
import com.example.data.model.AppointmentStatus
import com.example.data.model.Bill
import com.example.data.model.BillStatus
import com.example.data.model.HospitalCatalog
import com.example.data.model.MedicalRecord
import com.example.ui.components.DoctorAvatar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.VisitWorkflowStepper
import com.example.ui.components.formatCny
import com.example.ui.theme.LocalClinicColors
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.MonoNumberLarge

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppointmentDetailScreen(
    appointment: Appointment?,
    linkedBills: List<Bill>,
    linkedRecords: List<MedicalRecord>,
    isBusy: Boolean,
    onBack: () -> Unit,
    onAdvanceStatus: (Appointment) -> Unit,
    onUpdateSymptom: (appointmentId: String, symptomNote: String) -> Unit,
    onCancelAppointment: (Appointment) -> Unit,
    onOpenBill: (String) -> Unit,
    onOpenRecord: (String) -> Unit,
) {
    var showCancelConfirm by remember { mutableStateOf(false) }
    var showSymptomDialog by remember { mutableStateOf(false) }
    val clinicColors = LocalClinicColors.current

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("挂号详情与叫号进度") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("appt_detail_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (appointment == null) {
                Box(modifier = Modifier.padding(24.dp)) {
                    EmptyStateCard(
                        icon = Icons.Rounded.QrCode2,
                        title = "未找到该挂号记录",
                        subtitle = "可能已被删除或正在同步数据",
                        actionLabel = "返回上一页",
                        onAction = onBack,
                    )
                }
                return@Box
            }

            val status = appointment.statusEnum()
            val stepIndex = when (status) {
                AppointmentStatus.WAITING -> 1
                AppointmentStatus.IN_PROGRESS -> 2
                AppointmentStatus.COMPLETED -> 3
                AppointmentStatus.CANCELLED -> 0
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Digital Queue Ticket
                item {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            StatusPill(
                                text = status.label,
                                containerColor = when (status) {
                                    AppointmentStatus.WAITING -> clinicColors.infoContainer
                                    AppointmentStatus.IN_PROGRESS -> MaterialTheme.colorScheme.primaryContainer
                                    AppointmentStatus.COMPLETED -> clinicColors.successContainer
                                    AppointmentStatus.CANCELLED -> MaterialTheme.colorScheme.surfaceVariant
                                },
                                contentColor = when (status) {
                                    AppointmentStatus.WAITING -> clinicColors.onInfoContainer
                                    AppointmentStatus.IN_PROGRESS -> MaterialTheme.colorScheme.onPrimaryContainer
                                    AppointmentStatus.COMPLETED -> clinicColors.onSuccessContainer
                                    AppointmentStatus.CANCELLED -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = appointment.ticketNumber,
                                style = MonoNumberLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.height(6.dp))
                            val avatarKey = remember(appointment.doctorId) {
                                HospitalCatalog.doctors.firstOrNull { it.id == appointment.doctorId }?.avatarKey ?: "wang"
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                DoctorAvatar(
                                    avatarKey = avatarKey,
                                    contentDescription = "${appointment.doctorName}医生头像",
                                    size = 38.dp,
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "${appointment.departmentName} · ${appointment.doctorName} ${appointment.doctorTitle}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Spacer(Modifier.height(14.dp))
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.QrCode2,
                                    contentDescription = "电子签到码",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .padding(16.dp)
                                        .size(86.dp),
                                )
                            }
                            Spacer(Modifier.height(16.dp))
                            if (status != AppointmentStatus.CANCELLED) {
                                VisitWorkflowStepper(activeStepIndex = stepIndex)
                            }
                        }
                    }
                }

                // Visit Details Card
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("就诊信息", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                if (status == AppointmentStatus.WAITING || status == AppointmentStatus.IN_PROGRESS) {
                                    IconButton(
                                        onClick = { showSymptomDialog = true },
                                        modifier = Modifier.testTag("appt_edit_symptom_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = "编辑症状描述",
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                            HorizontalDivider()
                            DetailRow("就诊人", appointment.patientName)
                            DetailRow("就诊日期", appointment.visitDate, mono = true)
                            DetailRow("预约时段", appointment.timeSlot, mono = true)
                            DetailRow("就诊地点", appointment.roomLocation)
                            DetailRow("挂号费用", formatCny(appointment.fee), mono = true)
                            DetailRow("症状描述", appointment.symptomNote.ifBlank { "暂未填写，可点击右上角补充" })
                        }
                    }
                }

                // Workflow Simulation Controls
                if (status == AppointmentStatus.WAITING || status == AppointmentStatus.IN_PROGRESS) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onAdvanceStatus(appointment) },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("appt_advance_button"),
                            ) {
                                Icon(
                                    imageVector = if (status == AppointmentStatus.WAITING) Icons.Rounded.PlayArrow else Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (status == AppointmentStatus.WAITING) "模拟叫号 · 开始就诊"
                                    else "完成就诊 · 自动生成电子病历与处方账单"
                                )
                            }
                            OutlinedButton(
                                onClick = { showCancelConfirm = true },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("appt_cancel_button"),
                            ) {
                                Text(stringResource(R.string.action_cancel_appointment))
                            }
                        }
                    }
                }

                // Linked Bills
                if (linkedBills.isNotEmpty()) {
                    item {
                        Text("关联缴费账单", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            linkedBills.forEach { bill ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 1.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenBill(bill.id) },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            Icons.Rounded.Payments,
                                            contentDescription = null,
                                            tint = if (bill.status == BillStatus.UNPAID.name) clinicColors.warning else clinicColors.success,
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(bill.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                            Text("自付 ${formatCny(bill.patientPayAmount)}", style = MonoCodeStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        StatusPill(
                                            text = bill.statusEnum().label,
                                            containerColor = if (bill.status == BillStatus.UNPAID.name) clinicColors.warningContainer else clinicColors.successContainer,
                                            contentColor = if (bill.status == BillStatus.UNPAID.name) clinicColors.onWarningContainer else clinicColors.onSuccessContainer,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Linked Records
                if (linkedRecords.isNotEmpty()) {
                    item {
                        Text("关联电子病历", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            linkedRecords.forEach { rec ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 1.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenRecord(rec.id) },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            Icons.Rounded.Description,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(rec.diagnosis, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                            Text(rec.recordNumber, style = MonoCodeStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Text("查看 ›", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCancelConfirm && appointment != null) {
        AlertDialog(
            onDismissRequest = { showCancelConfirm = false },
            title = { Text("确认取消挂号？") },
            text = { Text("取消后该就诊号（${appointment.ticketNumber}）将释放，关联的待缴挂号费账单将自动关闭。") },
            confirmButton = {
                Button(
                    onClick = {
                        showCancelConfirm = false
                        onCancelAppointment(appointment)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("确认取消") }
            },
            dismissButton = {
                TextButton(onClick = { showCancelConfirm = false }) { Text("暂不取消") }
            },
        )
    }

    if (showSymptomDialog && appointment != null) {
        var noteDraft by remember(appointment.id, appointment.symptomNote) {
            mutableStateOf(appointment.symptomNote)
        }
        AlertDialog(
            onDismissRequest = { showSymptomDialog = false },
            title = { Text("更新症状描述") },
            text = {
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it.take(300) },
                    label = { Text("症状简述（方便医生提前了解）") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSymptomDialog = false
                        onUpdateSymptom(appointment.id, noteDraft)
                    },
                    modifier = Modifier.testTag("appt_save_symptom_button"),
                ) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { showSymptomDialog = false }) { Text("取消") }
            },
        )
    }
}

@Composable
fun DetailRow(
    label: String,
    value: String,
    mono: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(88.dp),
        )
        Text(
            text = value,
            style = if (mono) MonoCodeStyle else MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}
