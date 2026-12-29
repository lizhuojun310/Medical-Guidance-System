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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.data.model.PaymentMethod
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MoneyText
import com.example.ui.components.StatusPill
import com.example.ui.components.formatCny
import com.example.ui.theme.LocalClinicColors
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.MonoNumberLarge
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillDetailScreen(
    bill: Bill?,
    isBusy: Boolean,
    onBack: () -> Unit,
    onPay: (billId: String, method: PaymentMethod) -> Unit,
) {
    var selectedMethod by remember { mutableStateOf(PaymentMethod.MEDICARE) }
    val clinicColors = LocalClinicColors.current
    val context = LocalContext.current

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(if (bill?.status == BillStatus.PAID.name) "电子缴费票据" else "账单结算") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("bill_detail_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    if (bill != null && bill.status == BillStatus.PAID.name) {
                        IconButton(
                            onClick = {
                                val receiptText = buildReceiptShareText(bill)
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "电子缴费票据 - ${bill.billNumber}")
                                    putExtra(Intent.EXTRA_TEXT, receiptText)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "分享电子票据"))
                            },
                            modifier = Modifier.testTag("bill_share_receipt_button"),
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = "分享电子票据")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        bottomBar = {
            if (bill != null && bill.status == BillStatus.UNPAID.name) {
                Surface(
                    tonalElevation = 6.dp,
                    shadowElevation = 8.dp,
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text("个人自付金额", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            MoneyText(
                                amount = bill.patientPayAmount,
                                color = MaterialTheme.colorScheme.primary,
                                large = true,
                            )
                        }
                        Button(
                            onClick = { onPay(bill.id, selectedMethod) },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("bill_detail_pay_button"),
                        ) {
                            Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isBusy) "支付中…" else "确认支付")
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (bill == null) {
                Box(modifier = Modifier.padding(24.dp)) {
                    EmptyStateCard(
                        icon = Icons.Rounded.ReceiptLong,
                        title = "未找到账单信息",
                        subtitle = "请返回缴费列表重试",
                        actionLabel = "返回",
                        onAction = onBack,
                    )
                }
                return@Box
            }

            val status = bill.statusEnum()
            val paidTimeStr = remember(bill.paidAt) {
                bill.paidAt?.toDate()?.let {
                    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(it)
                } ?: ""
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Status Hero Card
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            if (status == BillStatus.PAID) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = clinicColors.success,
                                    modifier = Modifier.size(44.dp),
                                )
                                Spacer(Modifier.height(8.dp))
                            }
                            StatusPill(
                                text = status.label,
                                containerColor = when (status) {
                                    BillStatus.UNPAID -> clinicColors.warningContainer
                                    BillStatus.PAID -> clinicColors.successContainer
                                    BillStatus.REFUNDED -> MaterialTheme.colorScheme.surfaceVariant
                                },
                                contentColor = when (status) {
                                    BillStatus.UNPAID -> clinicColors.onWarningContainer
                                    BillStatus.PAID -> clinicColors.onSuccessContainer
                                    BillStatus.REFUNDED -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = formatCny(bill.patientPayAmount),
                                style = MonoNumberLarge,
                                color = if (status == BillStatus.UNPAID) clinicColors.warning else MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = bill.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${bill.departmentName} · ${bill.doctorName} · ${bill.billNumber}",
                                style = MonoCodeStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Itemized Charges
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
                            Text("费用明细清单", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            bill.items.forEachIndexed { idx, line ->
                                if (idx > 0) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(line.name, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = "${formatCny(line.unitPrice)} × ${line.quantity}（${line.spec}）",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        text = formatCny(line.lineTotal()),
                                        style = MonoCodeStyle,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            HorizontalDivider()
                            AmountSummaryRow("费用总计", formatCny(bill.totalAmount), MaterialTheme.colorScheme.onSurface)
                            AmountSummaryRow("医保统筹报销", "- ${formatCny(bill.insuranceCovered)}", clinicColors.info)
                            AmountSummaryRow(
                                if (status == BillStatus.PAID) "个人实付" else "个人待自付",
                                formatCny(bill.patientPayAmount),
                                MaterialTheme.colorScheme.primary,
                                bold = true,
                            )
                        }
                    }
                }

                // Payment Method Picker (if unpaid) or Receipt Info (if paid)
                if (status == BillStatus.UNPAID) {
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
                                Text("选择支付方式", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                PaymentMethod.entries.forEach { method ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (selectedMethod == method) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { selectedMethod = method }
                                            .testTag("pay_method_${method.name.lowercase()}"),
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
                                                Text(method.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                                Text(method.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else if (status == BillStatus.PAID) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text("支付凭证信息", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                HorizontalDivider()
                                DetailRow("支付渠道", bill.paymentMethodEnum()?.label ?: "医保电子凭证")
                                if (paidTimeStr.isNotBlank()) {
                                    DetailRow("支付时间", paidTimeStr, mono = true)
                                }
                                DetailRow("电子票号", bill.billNumber, mono = true)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AmountSummaryRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    bold: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MonoCodeStyle,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            color = valueColor,
        )
    }
}

private fun buildReceiptShareText(bill: Bill): String = buildString {
    val paidTimeStr = bill.paidAt?.toDate()?.let {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(it)
    } ?: ""
    appendLine("【智慧就医 · 电子缴费票据】")
    appendLine("电子票号：${bill.billNumber}")
    appendLine("账单标题：${bill.title}")
    appendLine("科室医生：${bill.departmentName} · ${bill.doctorName}")
    appendLine("费用明细：")
    bill.items.forEachIndexed { index, line ->
        appendLine("  ${index + 1}. ${line.name} ${formatCny(line.unitPrice)} × ${line.quantity}（${line.spec}）= ${formatCny(line.lineTotal())}")
    }
    appendLine("费用总计：${formatCny(bill.totalAmount)}")
    appendLine("医保报销：- ${formatCny(bill.insuranceCovered)}")
    appendLine("个人实付：${formatCny(bill.patientPayAmount)}")
    appendLine("支付渠道：${bill.paymentMethodEnum()?.label ?: "医保电子凭证"}")
    if (paidTimeStr.isNotBlank()) {
        appendLine("支付时间：$paidTimeStr")
    }
}

