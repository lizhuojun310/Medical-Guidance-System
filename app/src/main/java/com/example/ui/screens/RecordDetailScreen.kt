package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Bill
import com.example.data.model.BillStatus
import com.example.data.model.MedicalRecord
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatCny
import com.example.ui.theme.LocalClinicColors
import com.example.ui.theme.MonoCodeStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordDetailScreen(
    record: MedicalRecord?,
    linkedBill: Bill?,
    onBack: () -> Unit,
    onOpenBill: (String) -> Unit,
    onUpdateRecord: (
        recordId: String,
        chiefComplaint: String,
        diagnosis: String,
        examinationSummary: String,
        treatmentAdvice: String,
        vitalsSummary: String,
    ) -> Unit,
    onDeleteRecord: (recordId: String) -> Unit,
) {
    val clinicColors = LocalClinicColors.current
    val context = LocalContext.current
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("电子病历详情") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("record_detail_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    if (record != null) {
                        IconButton(
                            onClick = {
                                val summary = buildRecordShareText(record)
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "电子病历摘要 - ${record.diagnosis}")
                                    putExtra(Intent.EXTRA_TEXT, summary)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "分享电子病历"))
                            },
                            modifier = Modifier.testTag("record_share_button"),
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = "分享病历")
                        }
                        IconButton(
                            onClick = { showEditDialog = true },
                            modifier = Modifier.testTag("record_edit_button"),
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = "编辑病历")
                        }
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.testTag("record_delete_button"),
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "删除病历",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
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
            if (record == null) {
                Box(modifier = Modifier.padding(24.dp)) {
                    EmptyStateCard(
                        icon = Icons.Rounded.Description,
                        title = "未找到病历记录",
                        subtitle = "请返回列表重新选择",
                        actionLabel = "返回",
                        onAction = onBack,
                    )
                }
                return@Box
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Header Summary Card
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                StatusPill(
                                    text = record.typeEnum().label,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Text(
                                    text = record.recordNumber,
                                    style = MonoCodeStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = record.diagnosis,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "${record.departmentName} · ${record.doctorName} ${record.doctorTitle}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "就诊人：${record.patientName}   日期：${record.visitDate}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Vitals Card
                if (record.vitalsSummary.isNotBlank()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = clinicColors.infoContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Rounded.MonitorHeart,
                                    contentDescription = null,
                                    tint = clinicColors.info,
                                )
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "生命体征记录",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = clinicColors.onInfoContainer.copy(alpha = 0.8f),
                                    )
                                    Text(
                                        text = record.vitalsSummary,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = clinicColors.onInfoContainer,
                                    )
                                }
                            }
                        }
                    }
                }

                // Clinical Findings
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            ClinicalBlock("患者主诉", record.chiefComplaint)
                            if (record.examinationSummary.isNotBlank()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                ClinicalBlock("体格检查与检验摘要", record.examinationSummary)
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            ClinicalBlock("医嘱与随访建议", record.treatmentAdvice)
                        }
                    }
                }

                // Prescriptions
                if (record.prescriptions.isNotEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.Medication,
                                        contentDescription = null,
                                        tint = clinicColors.success,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "电子处方清单（${record.prescriptions.size}种）",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                record.prescriptions.forEachIndexed { idx, item ->
                                    if (idx > 0) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = "每次 ${item.dosage} · ${item.frequency} · 共 ${item.duration}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Text(
                                            text = formatCny(item.price),
                                            style = MonoCodeStyle,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Linked Bill Card
                if (linkedBill != null) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (linkedBill.status == BillStatus.UNPAID.name) {
                                clinicColors.warningContainer
                            } else {
                                clinicColors.successContainer
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenBill(linkedBill.id) }
                                .testTag("record_linked_bill_card"),
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Rounded.Payments,
                                    contentDescription = null,
                                    tint = if (linkedBill.status == BillStatus.UNPAID.name) {
                                        clinicColors.onWarningContainer
                                    } else {
                                        clinicColors.onSuccessContainer
                                    },
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = linkedBill.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "自付 ${formatCny(linkedBill.patientPayAmount)} · ${linkedBill.statusEnum().label}",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                Text(
                                    text = if (linkedBill.status == BillStatus.UNPAID.name) "去缴费 ›" else "看票据 ›",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditDialog && record != null) {
        var complaint by remember(record) { mutableStateOf(record.chiefComplaint) }
        var diagnosis by remember(record) { mutableStateOf(record.diagnosis) }
        var exam by remember(record) { mutableStateOf(record.examinationSummary) }
        var advice by remember(record) { mutableStateOf(record.treatmentAdvice) }
        var vitals by remember(record) { mutableStateOf(record.vitalsSummary) }
        var error by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("编辑电子病历") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = diagnosis,
                        onValueChange = { diagnosis = it.take(200) },
                        label = { Text("诊断结果（必填）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = complaint,
                        onValueChange = { complaint = it.take(300) },
                        label = { Text("患者主诉（必填）") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = vitals,
                        onValueChange = { vitals = it.take(120) },
                        label = { Text("生命体征摘要") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = exam,
                        onValueChange = { exam = it.take(500) },
                        label = { Text("检查摘要") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = advice,
                        onValueChange = { advice = it.take(500) },
                        label = { Text("医嘱与随访建议") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (error != null) {
                        Text(error ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (complaint.isBlank() || diagnosis.isBlank()) {
                            error = "请填写主诉和诊断结果"
                        } else {
                            showEditDialog = false
                            onUpdateRecord(record.id, complaint, diagnosis, exam, advice, vitals)
                        }
                    },
                    modifier = Modifier.testTag("record_save_edit_button"),
                ) { Text("保存修改") }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("取消") }
            },
        )
    }

    if (showDeleteConfirm && record != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("确认删除病历？") },
            text = { Text("删除后病历编号 ${record.recordNumber} 将无法恢复。") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteRecord(record.id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("确认删除") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun ClinicalBlock(title: String, body: String) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

private fun buildRecordShareText(record: MedicalRecord): String = buildString {
    appendLine("【智慧就医 · 电子病历摘要】")
    appendLine("病历编号：${record.recordNumber}")
    appendLine("病历类型：${record.typeEnum().label}")
    appendLine("就诊人：${record.patientName}")
    appendLine("就诊日期：${record.visitDate}")
    appendLine("就诊科室：${record.departmentName} · ${record.doctorName} ${record.doctorTitle}")
    appendLine("诊断结果：${record.diagnosis}")
    if (record.vitalsSummary.isNotBlank()) {
        appendLine("生命体征：${record.vitalsSummary}")
    }
    appendLine("患者主诉：${record.chiefComplaint}")
    if (record.examinationSummary.isNotBlank()) {
        appendLine("检查摘要：${record.examinationSummary}")
    }
    appendLine("医嘱建议：${record.treatmentAdvice}")
    if (record.prescriptions.isNotEmpty()) {
        appendLine("电子处方：")
        record.prescriptions.forEachIndexed { index, rx ->
            appendLine("  ${index + 1}. ${rx.name}（${rx.dosage}，${rx.frequency}，共${rx.duration}） ${formatCny(rx.price)}")
        }
    }
}

