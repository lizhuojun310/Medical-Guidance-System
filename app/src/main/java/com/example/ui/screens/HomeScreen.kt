package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MedicalInformation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.Appointment
import com.example.data.model.AppointmentStatus
import com.example.data.model.MedicalRecord
import com.example.data.model.PatientProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.VisitWorkflowStepper
import com.example.ui.components.formatCny
import com.example.ui.theme.LocalClinicColors
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.MonoNumberLarge
import com.example.ui.viewmodel.UiState

@Composable
fun HomeScreen(
    profileState: UiState<PatientProfile?>,
    activeAppointment: Appointment?,
    recordsState: UiState<List<MedicalRecord>>,
    unpaidBillCount: Int,
    totalUnpaidAmount: Double,
    onOpenProfile: () -> Unit,
    onOpenFloorGuide: () -> Unit,
    onNavigateAiTriage: () -> Unit,
    onNavigateBooking: () -> Unit,
    onNavigateAppointments: () -> Unit,
    onNavigateRecords: () -> Unit,
    onNavigateBilling: () -> Unit,
    onOpenAppointmentDetail: (String) -> Unit,
    onOpenRecordDetail: (String) -> Unit,
    isGuest: Boolean = false,
    onBindAccount: () -> Unit = {},
) {
    val profile = (profileState as? UiState.Success)?.data
    val latestRecord = (recordsState as? UiState.Success)?.data?.firstOrNull()
    val clinicColors = LocalClinicColors.current

    val activeStep = when {
        isGuest -> 0
        activeAppointment == null && unpaidBillCount > 0 -> 3
        activeAppointment?.status == AppointmentStatus.IN_PROGRESS.name -> 2
        activeAppointment?.status == AppointmentStatus.WAITING.name && unpaidBillCount == 0 -> 1
        activeAppointment?.status == AppointmentStatus.WAITING.name -> 0
        else -> 3
    }

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_hospital_banner_1798562837567)
    } else null

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Top greeting bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isGuest) "欢迎使用智慧就医" else "您好，${profile?.patientName ?: "患者"}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (isGuest) {
                                "未登录模式 · 可先使用 AI 导诊与科室浏览"
                            } else {
                                "医保卡：${profile?.medicareCardNo?.ifBlank { "未绑定" } ?: "未绑定"}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onOpenFloorGuide,
                            modifier = Modifier.testTag("home_floor_guide_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Map,
                                contentDescription = "楼层导诊",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                        IconButton(
                            onClick = onOpenProfile,
                            modifier = Modifier.testTag("home_profile_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = "患者档案与账号",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    }
                }
            }

            // Sunlit Hospital Hero Banner Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 7.2f)
                        .clip(RoundedCornerShape(24.dp))
                        .clickable { onNavigateBooking() }
                        .testTag("home_hero_banner"),
                ) {
                    AsyncImage(
                        model = R.drawable.img_hospital_banner_1798562837567,
                        contentDescription = stringResource(R.string.desc_hospital_banner),
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.88f),
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.42f),
                                        Color.Transparent,
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(20.dp)
                            .fillMaxWidth(0.75f),
                    ) {
                        Text(
                            text = "智慧门诊 · 一站式就医",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "线上挂号免排队，诊后自动同步电子病历与缴费单",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.92f),
                        )
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(999.dp),
                        ) {
                            Text(
                                text = "立即挂号 →",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }

            // Signature 4-Step Visit Workflow Stepper Card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "当前就诊流程",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            StatusPill(
                                text = when {
                                    activeAppointment?.status == AppointmentStatus.IN_PROGRESS.name -> "就诊中"
                                    activeAppointment != null -> "进行中"
                                    unpaidBillCount > 0 -> "待缴费"
                                    else -> "暂无进行中"
                                },
                                containerColor = if (unpaidBillCount > 0 && activeAppointment == null) {
                                    clinicColors.warningContainer
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                },
                                contentColor = if (unpaidBillCount > 0 && activeAppointment == null) {
                                    clinicColors.onWarningContainer
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                },
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        VisitWorkflowStepper(activeStepIndex = activeStep)
                    }
                }
            }

            // Guest Bind Account Banner
            if (isGuest) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onBindAccount)
                            .testTag("guest_bind_account_banner"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "绑定账号，查看个人就诊记录",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Text(
                                    text = "同步您的预约挂号、电子病历与缴费账单",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                )
                            }
                            Button(
                                onClick = onBindAccount,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("guest_bind_account_button"),
                            ) {
                                Text("去绑定", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            // Pending Payment Alert Banner (when unpaid bills exist)
            if (!isGuest && unpaidBillCount > 0) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = clinicColors.warningContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigateBilling() }
                            .testTag("home_unpaid_banner"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(clinicColors.warning.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = clinicColors.onWarningContainer,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "您有 $unpaidBillCount 笔待缴费账单",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = clinicColors.onWarningContainer,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "待自付合计 ${formatCny(totalUnpaidAmount)}（医保已自动测算）",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = clinicColors.onWarningContainer.copy(alpha = 0.85f),
                                )
                            }
                            Button(
                                onClick = onNavigateBilling,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = clinicColors.warning,
                                    contentColor = Color.White,
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            ) {
                                Text("去缴费", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            // Quick Action Clean 2x2 Bento Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        QuickActionTile(
                            title = "AI 导诊",
                            subtitle = "智能匹配科室",
                            icon = Icons.Rounded.AutoAwesome,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            iconTint = MaterialTheme.colorScheme.primary,
                            badgeCount = 0,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_action_ai_triage"),
                            onClick = onNavigateAiTriage,
                        )
                        QuickActionTile(
                            title = "预约挂号",
                            subtitle = "8 大热门科室",
                            icon = Icons.Rounded.CalendarMonth,
                            containerColor = clinicColors.infoContainer,
                            iconTint = clinicColors.info,
                            badgeCount = 0,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_action_book"),
                            onClick = onNavigateBooking,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        QuickActionTile(
                            title = "电子病历",
                            subtitle = "报告与处方",
                            icon = Icons.Rounded.MedicalInformation,
                            containerColor = clinicColors.successContainer,
                            iconTint = clinicColors.success,
                            badgeCount = 0,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_action_records"),
                            onClick = onNavigateRecords,
                        )
                        QuickActionTile(
                            title = "门诊缴费",
                            subtitle = "医保直付",
                            icon = Icons.Rounded.Payments,
                            containerColor = clinicColors.warningContainer,
                            iconTint = clinicColors.warning,
                            badgeCount = unpaidBillCount,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_action_billing"),
                            onClick = onNavigateBilling,
                        )
                    }
                }
            }

            // Upcoming Appointment Queue Ticket Card
            item {
                SectionHeader(
                    title = "待就诊安排",
                    actionText = "全部挂号",
                    onAction = onNavigateAppointments,
                )
                Spacer(Modifier.height(10.dp))
                if (activeAppointment != null) {
                    QueueTicketCard(
                        appointment = activeAppointment,
                        onClick = { onOpenAppointmentDetail(activeAppointment.id) },
                    )
                } else if (isGuest) {
                    EmptyStateCard(
                        icon = Icons.Rounded.CalendarMonth,
                        title = "绑定账号后可查看待就诊预约",
                        subtitle = "您也可以先使用 AI 导诊或浏览科室与医生信息",
                        actionLabel = "绑定账号",
                        onAction = onBindAccount,
                    )
                } else {
                    EmptyStateCard(
                        icon = Icons.Rounded.CalendarMonth,
                        title = "当前没有待就诊预约",
                        subtitle = "选择科室与医生，快速完成在线预约挂号",
                        actionLabel = "立即预约挂号",
                        onAction = onNavigateBooking,
                    )
                }
            }

            // Latest Electronic Medical Record Preview
            item {
                SectionHeader(
                    title = "最近电子病历",
                    actionText = "查看全部",
                    onAction = onNavigateRecords,
                )
                Spacer(Modifier.height(10.dp))
                if (isGuest) {
                    EmptyStateCard(
                        icon = Icons.Rounded.MedicalInformation,
                        title = "绑定账号后查阅您的电子病历",
                        subtitle = "绑定后自动安全加密同步门诊病历、检验摘要与处方",
                        actionLabel = "绑定账号",
                        onAction = onBindAccount,
                    )
                } else if (latestRecord != null) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenRecordDetail(latestRecord.id) }
                            .testTag("home_latest_record_card"),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.secondaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MedicalInformation,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = latestRecord.diagnosis,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = "${latestRecord.departmentName} · ${latestRecord.doctorName} · ${latestRecord.visitDate}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForwardIos,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                } else {
                    EmptyStateCard(
                        icon = Icons.Rounded.MedicalInformation,
                        title = "暂无电子病历",
                        subtitle = "完成门诊就诊后病历将自动归档在此处",
                    )
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    containerColor: Color,
    iconTint: Color,
    badgeCount: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BadgedBox(
                badge = {
                    if (badgeCount > 0) {
                        Badge(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = Color.White,
                        ) {
                            Text("$badgeCount")
                        }
                    }
                }
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(containerColor),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = iconTint,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun QueueTicketCard(
    appointment: Appointment,
    onClick: () -> Unit,
) {
    val clinicColors = LocalClinicColors.current
    val status = appointment.statusEnum()

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("home_queue_ticket_card"),
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Left Monospace Ticket Block
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.width(100.dp),
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "就诊号码",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = appointment.ticketNumber,
                        style = MonoNumberLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(2.dp))
                    Icon(
                        imageVector = Icons.Rounded.QrCode2,
                        contentDescription = "电子候诊码",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = appointment.departmentName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                    )
                    StatusPill(
                        text = status.label,
                        containerColor = if (status == AppointmentStatus.IN_PROGRESS) {
                            clinicColors.successContainer
                        } else {
                            clinicColors.infoContainer
                        },
                        contentColor = if (status == AppointmentStatus.IN_PROGRESS) {
                            clinicColors.onSuccessContainer
                        } else {
                            clinicColors.onInfoContainer
                        },
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${appointment.doctorName} · ${appointment.doctorTitle}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "${appointment.visitDate}  ${appointment.timeSlot}",
                        style = MonoCodeStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = appointment.roomLocation,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    actionText: String,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold,
        )
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onAction)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "$actionText ›",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
