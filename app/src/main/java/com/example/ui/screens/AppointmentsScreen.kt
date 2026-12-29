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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Appointment
import com.example.data.model.AppointmentStatus
import com.example.data.model.DoctorInfo
import com.example.data.model.HospitalCatalog
import com.example.ui.components.CenteredLoadingState
import com.example.ui.components.DoctorAvatar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.MoneyText
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalClinicColors
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.viewmodel.UiState

@Composable
fun AppointmentsScreen(
    appointmentsState: UiState<List<Appointment>>,
    onBookNew: (doctorId: String?) -> Unit,
    onOpenDetail: (String) -> Unit,
    onRebook: (doctorId: String) -> Unit,
) {
    var selectedFilter by rememberSaveable { mutableIntStateOf(0) } // 0: 全部, 1: 待就诊, 2: 已完成
    val filterLabels = listOf("全部", "待就诊", "已完成")

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onBookNew(null) },
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("预约挂号") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("appointments_fab_book"),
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
                            text = "预约挂号",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "查看您的电子挂号单，或快速预约本院专家门诊",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Recommended Experts Carousel
                item {
                    Text(
                        text = "热门专家直约",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(10.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(HospitalCatalog.doctors.take(4), key = { it.id }) { doctor ->
                            ExpertQuickCard(
                                doctor = doctor,
                                onClick = { onBookNew(doctor.id) },
                            )
                        }
                    }
                }

                // Filter Chips
                item {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        filterLabels.forEachIndexed { idx, label ->
                            FilterChip(
                                selected = selectedFilter == idx,
                                onClick = { selectedFilter = idx },
                                label = { Text(label) },
                                modifier = Modifier.testTag("appt_filter_$idx"),
                            )
                        }
                    }
                }

                when (appointmentsState) {
                    is UiState.Loading -> item { CenteredLoadingState("正在加载挂号记录…") }
                    is UiState.Error -> item { ErrorBanner(appointmentsState.message) }
                    is UiState.Success -> {
                        val filtered = appointmentsState.data.filter { appt ->
                            when (selectedFilter) {
                                1 -> appt.status == AppointmentStatus.WAITING.name ||
                                    appt.status == AppointmentStatus.IN_PROGRESS.name
                                2 -> appt.status == AppointmentStatus.COMPLETED.name
                                else -> true
                            }
                        }
                        if (filtered.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.CalendarMonth,
                                    title = "暂无相关挂号记录",
                                    subtitle = "点击右下角“预约挂号”选择科室与医生",
                                    actionLabel = "立即挂号",
                                    onAction = { onBookNew(null) },
                                )
                            }
                        } else {
                            items(filtered, key = { it.id }) { appt ->
                                AppointmentListCard(
                                    appointment = appt,
                                    onClick = { onOpenDetail(appt.id) },
                                    onRebook = { onRebook(appt.doctorId) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpertQuickCard(
    doctor: DoctorInfo,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .width(164.dp)
            .clickable(onClick = onClick)
            .testTag("expert_card_${doctor.id}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            DoctorAvatar(
                avatarKey = doctor.avatarKey,
                contentDescription = "${doctor.name}医生头像",
                size = 58.dp,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = doctor.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "${doctor.departmentName} · ${doctor.title}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = null,
                    tint = LocalClinicColors.current.warning,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(2.dp))
                Text(
                    text = "${doctor.rating}  余号 ${doctor.remainingSlots}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun AppointmentListCard(
    appointment: Appointment,
    onClick: () -> Unit,
    onRebook: () -> Unit,
) {
    val clinicColors = LocalClinicColors.current
    val status = appointment.statusEnum()
    val (pillBg, pillFg) = when (status) {
        AppointmentStatus.WAITING -> clinicColors.infoContainer to clinicColors.onInfoContainer
        AppointmentStatus.IN_PROGRESS -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        AppointmentStatus.COMPLETED -> clinicColors.successContainer to clinicColors.onSuccessContainer
        AppointmentStatus.CANCELLED -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("appointment_item_${appointment.id}"),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            text = appointment.ticketNumber,
                            style = MonoCodeStyle,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    Text(
                        text = appointment.departmentName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                StatusPill(text = status.label, containerColor = pillBg, contentColor = pillFg)
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "${appointment.doctorName} · ${appointment.doctorTitle}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                MoneyText(amount = appointment.fee, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "${appointment.visitDate}  ${appointment.timeSlot}",
                    style = MonoCodeStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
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
                if (status == AppointmentStatus.COMPLETED || status == AppointmentStatus.CANCELLED) {
                    TextButton(
                        onClick = onRebook,
                        modifier = Modifier.testTag("appt_rebook_${appointment.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Replay,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("重新预约")
                    }
                }
            }
        }
    }
}
