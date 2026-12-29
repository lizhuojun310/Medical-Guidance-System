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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Bill
import com.example.data.model.BillStatus
import com.example.data.model.PaymentMethod
import com.example.ui.components.CenteredLoadingState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.MoneyText
import com.example.ui.components.StatusPill
import com.example.ui.components.formatCny
import com.example.ui.theme.LocalClinicColors
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.MonoNumberLarge
import com.example.ui.viewmodel.UiState

@Composable
fun BillingScreen(
    billsState: UiState<List<Bill>>,
    totalUnpaidAmount: Double,
    totalPaidAmount: Double,
    totalInsuranceSaved: Double,
    onOpenBillDetail: (String) -> Unit,
    onPayBatch: (List<String>, PaymentMethod) -> Unit,
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0: 待缴费, 1: 已缴费, 2: 全部
    var selectedBillIds by remember { mutableStateOf(setOf<String>()) }
    var showBatchPayDialog by remember { mutableStateOf(false) }

    val bills = (billsState as? UiState.Success)?.data.orEmpty()
    val unpaidBills = bills.filter { it.status == BillStatus.UNPAID.name }
    val selectedBills = unpaidBills.filter { it.id in selectedBillIds }
    val selectedTotal = selectedBills.sumOf { it.patientPayAmount }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
        ) {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    Column {
                        Text(
                            text = "门诊缴费",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "自动核算医保统筹报销，支持单笔或合并结算",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Hero Summary Gradient Card
                item {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = Color.Transparent,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            MaterialTheme.colorScheme.primary,
                                            MaterialTheme.colorScheme.secondary,
                                        )
                                    )
                                )
                                .padding(20.dp)
                        ) {
                            Column {
                                Text(
                                    text = "待缴个人自付合计",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.85f),
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = formatCny(totalUnpaidAmount),
                                    style = MonoNumberLarge,
                                    color = Color.White,
                                )
                                Spacer(Modifier.height(16.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    SummaryMetric(
                                        label = "已缴总额",
                                        value = formatCny(totalPaidAmount),
                                        modifier = Modifier.weight(1f),
                                    )
                                    SummaryMetric(
                                        label = "医保累计报销",
                                        value = formatCny(totalInsuranceSaved),
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }

                // Filter Tabs
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("待缴费", "已缴费", "全部").forEachIndexed { idx, label ->
                                FilterChip(
                                    selected = selectedTab == idx,
                                    onClick = { selectedTab = idx },
                                    label = {
                                        Text(
                                            if (idx == 0 && unpaidBills.isNotEmpty()) "$label (${unpaidBills.size})"
                                            else label
                                        )
                                    },
                                    modifier = Modifier.testTag("bill_filter_$idx"),
                                )
                            }
                        }
                        if (selectedTab == 0 && unpaidBills.size > 1) {
                            TextButton(
                                onClick = {
                                    selectedBillIds = if (selectedBillIds.size == unpaidBills.size) {
                                        emptySet()
                                    } else {
                                        unpaidBills.map { it.id }.toSet()
                                    }
                                },
                                modifier = Modifier.testTag("bill_select_all_button"),
                            ) {
                                Text(if (selectedBillIds.size == unpaidBills.size) "取消全选" else "全选")
                            }
                        }
                    }
                }

                when (billsState) {
                    is UiState.Loading -> item { CenteredLoadingState("正在加载缴费账单…") }
                    is UiState.Error -> item { ErrorBanner(billsState.message) }
                    is UiState.Success -> {
                        val filtered = bills.filter { bill ->
                            when (selectedTab) {
                                0 -> bill.status == BillStatus.UNPAID.name
                                1 -> bill.status == BillStatus.PAID.name
                                else -> true
                            }
                        }
                        if (filtered.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = if (selectedTab == 0) Icons.Rounded.CheckCircle else Icons.Rounded.ReceiptLong,
                                    title = if (selectedTab == 0) "所有费用已结清" else "暂无相关账单记录",
                                    subtitle = if (selectedTab == 0) "当前没有待缴费项目，祝您早日康复" else "完成挂号或就诊后账单将自动同步至此",
                                )
                            }
                        } else {
                            items(filtered, key = { it.id }) { bill ->
                                val selectable = bill.status == BillStatus.UNPAID.name
                                BillListCard(
                                    bill = bill,
                                    showCheckbox = selectable && selectedTab == 0,
                                    checked = bill.id in selectedBillIds,
                                    onCheckedChange = { isChecked ->
                                        selectedBillIds = if (isChecked) {
                                            selectedBillIds + bill.id
                                        } else {
                                            selectedBillIds - bill.id
                                        }
                                    },
                                    onClick = { onOpenBillDetail(bill.id) },
                                )
                            }
                        }
                    }
                }
            }

            // Sticky Batch Pay Bar
            if (selectedTab == 0 && selectedBills.isNotEmpty()) {
                Surface(
                    tonalElevation = 6.dp,
                    shadowElevation = 8.dp,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = "已选 ${selectedBills.size} 笔账单",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            MoneyText(
                                amount = selectedTotal,
                                color = MaterialTheme.colorScheme.primary,
                                large = true,
                            )
                        }
                        Button(
                            onClick = { showBatchPayDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("bill_batch_pay_button"),
                        ) {
                            Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("合并支付")
                        }
                    }
                }
            }
        }
    }

    if (showBatchPayDialog) {
        PaymentMethodDialog(
            title = "合并支付 ${selectedBills.size} 笔账单",
            amount = selectedTotal,
            onDismiss = { showBatchPayDialog = false },
            onConfirm = { method ->
                onPayBatch(selectedBills.map { it.id }, method)
                selectedBillIds = emptySet()
                showBatchPayDialog = false
            },
        )
    }
}

@Composable
private fun SummaryMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = Color.White.copy(alpha = 0.16f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.82f),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = MonoNumberLarge.fontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = Color.White,
            )
        }
    }
}

@Composable
private fun BillListCard(
    bill: Bill,
    showCheckbox: Boolean,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onClick: () -> Unit,
) {
    val clinicColors = LocalClinicColors.current
    val status = bill.statusEnum()
    val (pillBg, pillFg) = when (status) {
        BillStatus.UNPAID -> clinicColors.warningContainer to clinicColors.onWarningContainer
        BillStatus.PAID -> clinicColors.successContainer to clinicColors.onSuccessContainer
        BillStatus.REFUNDED -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("bill_item_${bill.id}"),
    ) {
        Row(
            modifier = Modifier.padding(start = if (showCheckbox) 4.dp else 16.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showCheckbox) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    modifier = Modifier.testTag("bill_checkbox_${bill.id}"),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = bill.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    StatusPill(text = status.label, containerColor = pillBg, contentColor = pillFg)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${bill.categoryEnum().label} · ${bill.departmentName} · ${bill.doctorName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = bill.billNumber,
                    style = MonoCodeStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                )
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        StatusPill(
                            text = "医保抵扣 ${formatCny(bill.insuranceCovered)}",
                            containerColor = clinicColors.infoContainer,
                            contentColor = clinicColors.onInfoContainer,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = if (status == BillStatus.PAID) "实付" else "自付",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        MoneyText(
                            amount = bill.patientPayAmount,
                            color = if (status == BillStatus.UNPAID) clinicColors.warning else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PaymentMethodDialog(
    title: String,
    amount: Double,
    onDismiss: () -> Unit,
    onConfirm: (PaymentMethod) -> Unit,
) {
    var selectedMethod by remember { mutableStateOf(PaymentMethod.MEDICARE) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.AccountBalanceWallet,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "需支付自付金额：${formatCny(amount)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(4.dp))
                PaymentMethod.entries.forEach { method ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selectedMethod == method) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedMethod = method },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = selectedMethod == method,
                                onClick = { selectedMethod = method },
                            )
                            Spacer(Modifier.width(4.dp))
                            Column {
                                Text(
                                    text = method.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = method.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedMethod) },
                modifier = Modifier.testTag("confirm_payment_dialog_button"),
            ) {
                Text("确认支付 ${formatCny(amount)}")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}
