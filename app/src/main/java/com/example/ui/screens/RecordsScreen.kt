package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Biotech
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.MedicalRecord
import com.example.data.model.RecordType
import com.example.ui.components.CenteredLoadingState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalClinicColors
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.viewmodel.UiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RecordsScreen(
    recordsState: UiState<List<MedicalRecord>>,
    onOpenRecordDetail: (String) -> Unit,
    onAddExternalRecord: (
        dept: String,
        doctor: String,
        date: String,
        type: RecordType,
        complaint: String,
        diagnosis: String,
        exam: String,
        advice: String,
    ) -> Unit,
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedType by rememberSaveable { mutableStateOf<String?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddDialog = true },
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("新增病历") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("records_fab_add"),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    Column {
                        Text(
                            text = "电子病历",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "集中管理门诊病历、检查检验报告与用药处方单",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("搜索科室、诊断或医生姓名…") },
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = null)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("records_search_input"),
                    )
                }

                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedType == null,
                                onClick = { selectedType = null },
                                label = { Text("全部") },
                                modifier = Modifier.testTag("record_filter_all"),
                            )
                        }
                        items(RecordType.entries) { type ->
                            FilterChip(
                                selected = selectedType == type.name,
                                onClick = { selectedType = type.name },
                                label = { Text(type.label) },
                                modifier = Modifier.testTag("record_filter_${type.name.lowercase()}"),
                            )
                        }
                    }
                }

                when (recordsState) {
                    is UiState.Loading -> item { CenteredLoadingState("正在加载电子病历…") }
                    is UiState.Error -> item { ErrorBanner(recordsState.message) }
                    is UiState.Success -> {
                        val query = searchQuery.trim().lowercase()
                        val filtered = recordsState.data.filter { rec ->
                            val matchesType = selectedType == null || rec.recordType == selectedType
                            val matchesQuery = query.isEmpty() ||
                                rec.diagnosis.lowercase().contains(query) ||
                                rec.departmentName.lowercase().contains(query) ||
                                rec.doctorName.lowercase().contains(query) ||
                                rec.chiefComplaint.lowercase().contains(query)
                            matchesType && matchesQuery
                        }
                        if (filtered.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.Description,
                                    title = "没有匹配的电子病历",
                                    subtitle = "尝试调整筛选条件，或手动录入外院病历",
                                    actionLabel = "新增外院病历",
                                    onAction = { showAddDialog = true },
                                )
                            }
                        } else {
                            items(filtered, key = { it.id }) { rec ->
                                RecordTimelineCard(
                                    record = rec,
                                    onClick = { onOpenRecordDetail(rec.id) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddExternalRecordDialog(
            onDismiss = { showAddDialog = false },
            onSubmit = { dept, doctor, date, type, complaint, diagnosis, exam, advice ->
                onAddExternalRecord(dept, doctor, date, type, complaint, diagnosis, exam, advice)
                showAddDialog = false
            },
        )
    }
}

@Composable
private fun RecordTimelineCard(
    record: MedicalRecord,
    onClick: () -> Unit,
) {
    val clinicColors = LocalClinicColors.current
    val type = record.typeEnum()
    val (icon, bgColor, tintColor) = when (type) {
        RecordType.OUTPATIENT -> Triple(
            Icons.Rounded.Description,
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.primary,
        )
        RecordType.LAB -> Triple(
            Icons.Rounded.Biotech,
            clinicColors.infoContainer,
            clinicColors.info,
        )
        RecordType.PRESCRIPTION -> Triple(
            Icons.Rounded.Medication,
            clinicColors.successContainer,
            clinicColors.success,
        )
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("record_item_${record.id}"),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(bgColor),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = tintColor,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column {
                        StatusPill(
                            text = type.label,
                            containerColor = bgColor,
                            contentColor = tintColor,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = record.recordNumber,
                            style = MonoCodeStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = record.visitDate,
                    style = MonoCodeStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = record.diagnosis,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "主诉：${record.chiefComplaint}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "${record.departmentName} · ${record.doctorName} ${record.doctorTitle}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (record.prescriptions.isNotEmpty()) {
                        StatusPill(
                            text = "${record.prescriptions.size}种处方药",
                            containerColor = clinicColors.successContainer,
                            contentColor = clinicColors.onSuccessContainer,
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForwardIos,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AddExternalRecordDialog(
    onDismiss: () -> Unit,
    onSubmit: (
        dept: String,
        doctor: String,
        date: String,
        type: RecordType,
        complaint: String,
        diagnosis: String,
        exam: String,
        advice: String,
    ) -> Unit,
) {
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()) }
    var department by remember { mutableStateOf("") }
    var doctor by remember { mutableStateOf("") }
    var visitDate by remember { mutableStateOf(today) }
    var recordType by remember { mutableStateOf(RecordType.OUTPATIENT) }
    var complaint by remember { mutableStateOf("") }
    var diagnosis by remember { mutableStateOf("") }
    var exam by remember { mutableStateOf("") }
    var advice by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新增电子病历") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    RecordType.entries.forEach { t ->
                        val selected = recordType == t
                        if (selected) {
                            Button(
                                onClick = { recordType = t },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f),
                            ) { Text(t.label, style = MaterialTheme.typography.labelSmall) }
                        } else {
                            OutlinedButton(
                                onClick = { recordType = t },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f),
                            ) { Text(t.label, style = MaterialTheme.typography.labelSmall) }
                        }
                    }
                }
                OutlinedTextField(
                    value = department,
                    onValueChange = { department = it.take(40) },
                    label = { Text("就诊科室") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = doctor,
                        onValueChange = { doctor = it.take(40) },
                        label = { Text("医生姓名") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = visitDate,
                        onValueChange = { visitDate = it.take(20) },
                        label = { Text("就诊日期") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = complaint,
                    onValueChange = { complaint = it.take(300) },
                    label = { Text("主诉（必填）") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = diagnosis,
                    onValueChange = { diagnosis = it.take(200) },
                    label = { Text("诊断结果（必填）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = exam,
                    onValueChange = { exam = it.take(500) },
                    label = { Text("检查摘要（选填）") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = advice,
                    onValueChange = { advice = it.take(500) },
                    label = { Text("医嘱建议（选填）") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (validationError != null) {
                    Text(
                        text = validationError ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (complaint.isBlank() || diagnosis.isBlank()) {
                        validationError = "请填写主诉和诊断结果"
                    } else {
                        onSubmit(department, doctor, visitDate, recordType, complaint, diagnosis, exam, advice)
                    }
                },
                modifier = Modifier.testTag("add_record_confirm_button"),
            ) {
                Text("保存病历")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}
