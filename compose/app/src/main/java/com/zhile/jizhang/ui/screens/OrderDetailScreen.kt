package com.zhile.jizhang.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhile.jizhang.data.*
import com.zhile.jizhang.ui.theme.*

@Composable
fun OrderDetailScreen(
    orderId: String,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDeleted: () -> Unit,
) {
    val order = LedgerStore.orderById(orderId)
    if (order == null) {
        Column(Modifier.fillMaxSize()) {
            PageHeader("订单详情", onBack = onBack)
            EmptyState(
                icon = Icons.Outlined.ReceiptLong,
                title = "订单不存在",
                subtitle = "它可能已被删除，返回上一页看看",
            )
        }
        return
    }

    val allCosts = LedgerStore.costs
    val allPayments = LedgerStore.payments
    val allCommissions = LedgerStore.commissions
    val calc = remember(order, allCosts, allPayments, allCommissions) {
        calcOrder(order, allCosts, allPayments, allCommissions)
    }
    val costList = remember(allCosts, orderId) {
        allCosts.filter { it.orderId == orderId && it.deletedAt.isBlank() }
    }
    val payList = remember(allPayments, orderId) {
        allPayments.filter { it.orderId == orderId && it.deletedAt.isBlank() }
    }
    val commList = remember(allCommissions, orderId) {
        allCommissions.filter { it.orderId == orderId && it.deletedAt.isBlank() }
    }
    val project = LedgerStore.projectById(order.projectId)

    var showBiz by remember { mutableStateOf(false) }
    var showAddCost by remember { mutableStateOf(false) }
    var editCost by remember { mutableStateOf<CostRecord?>(null) }
    var deleteCost by remember { mutableStateOf<CostRecord?>(null) }
    var showAddPayment by remember { mutableStateOf(false) }
    var editPayment by remember { mutableStateOf<PaymentRecord?>(null) }
    var releasePayment by remember { mutableStateOf<PaymentRecord?>(null) }
    var deletePayment by remember { mutableStateOf<PaymentRecord?>(null) }
    var showAddCommission by remember { mutableStateOf(false) }
    var deleteCommission by remember { mutableStateOf<CommissionPayment?>(null) }
    var confirmDeleteOrder by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 28.dp)
    ) {
        PageHeader(
            title = "订单详情",
            subtitle = "订单编号 ${order.id}",
            onBack = onBack,
            actions = {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Outlined.Edit, contentDescription = "编辑订单", tint = TextPrimary)
                }
            },
        )
        Column(Modifier.padding(horizontal = 16.dp)) {
            // ---------- 概览 ----------
            AppCard(padding = 16.dp) {
                Text(
                    order.name.ifBlank { "未命名订单" },
                    color = TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "项目：${project?.name?.ifBlank { "未命名项目" } ?: "未归属项目"}",
                        color = TextSecondary,
                        fontSize = 12.5.sp,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text("创建于 ${order.createdAt}", color = TextTertiary, fontSize = 11.5.sp)
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BizChip(order.bizStatus)
                    FundChip(calc.fund.status)
                    CommissionChip(calc.commission.status)
                }
                HorizontalDivider(color = DividerLine, modifier = Modifier.padding(vertical = 12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("预计利润", color = TextSecondary, fontSize = 12.sp)
                        Text(
                            fmtMoney(calc.estimatedProfitCents),
                            color = if (order.bizStatus == Biz.CANCELLED) TextTertiary else if (calc.estimatedProfitCents >= 0) TextPrimary else Red,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            if (order.bizStatus == Biz.CANCELLED) "已取消，不计入利润" else "未结清订单预计合计",
                            color = TextTertiary,
                            fontSize = 10.5.sp,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text("已结清利润", color = TextSecondary, fontSize = 12.sp)
                        Text(
                            fmtMoney(calc.settledProfitCents),
                            color = if (calc.countedSettled) Green else TextTertiary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            if (calc.countedSettled) "订单已完整回款" else "回款完成后确认",
                            color = TextTertiary,
                            fontSize = 10.5.sp,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }

            // ---------- 业务进度 ----------
            SectionHeader("业务进度")
            AppCard(padding = 16.dp) {
                val curIdx = Biz.progress.indexOf(order.bizStatus)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Biz.progress.forEachIndexed { i, st ->
                        val done = order.bizStatus != Biz.CANCELLED && curIdx >= i
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(if (done) Primary else SoftBg),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (done) {
                                    Icon(Icons.Outlined.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                } else {
                                    Text("${i + 1}", color = TextTertiary, fontSize = 10.sp)
                                }
                            }
                            Text(
                                Biz.label(st),
                                color = if (done) TextPrimary else TextTertiary,
                                fontSize = 10.5.sp,
                                modifier = Modifier.padding(top = 4.dp),
                                maxLines = 1,
                            )
                        }
                    }
                }
                if (order.bizStatus == Biz.CANCELLED) {
                    Text(
                        "订单已取消：不计入预计利润与已结清利润；已记录的成本、回款与佣金支付仍保留。",
                        color = Red,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
                Spacer(Modifier.height(12.dp))
                SecondaryButton(
                    "更新业务状态",
                    onClick = { showBiz = true },
                    modifier = Modifier.fillMaxWidth(),
                    compact = true,
                )
            }

            // ---------- 资金进度 ----------
            SectionHeader("资金进度")
            AppCard(padding = 16.dp) {
                InfoRow("合同金额", fmtMoney(order.contractCents), bold = true)
                InfoRow("已到账", fmtMoney(calc.fund.netReceivedCents), valueColor = if (calc.fund.netReceivedCents > 0L) Green else TextPrimary)
                InfoRow("平台待放款", fmtMoney(calc.fund.platformPendingCents), valueColor = if (calc.fund.platformPendingCents > 0L) Amber else TextPrimary)
                InfoRow("客户待付款", fmtMoney(calc.fund.customerDueCents), valueColor = if (calc.fund.customerDueCents > 0L) Amber else TextPrimary)
                if (calc.fund.platformFeeCents > 0L) {
                    InfoRow("平台手续费（已发生）", fmtMoney(calc.fund.platformFeeCents))
                }
                if (calc.fund.grossReceivedCents > calc.fund.netReceivedCents || calc.fund.platformPendingCents > 0L) {
                    InfoRow("客户已支付合计", fmtMoney(calc.fund.grossReceivedCents + calc.fund.platformPendingCents))
                }
                HorizontalDivider(color = DividerLine, modifier = Modifier.padding(vertical = 10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "回款记录（${payList.size}）",
                        color = TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    PrimaryButton("添加收款", onClick = { showAddPayment = true }, compact = true)
                }
                if (payList.isEmpty()) {
                    Text(
                        "还没有回款记录。支持一次性付款、定金 + 尾款分多次收款、平台交易（待放款 / 已放款）。",
                        color = TextTertiary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
                payList.forEach { p ->
                    PaymentRow(
                        p = p,
                        onEdit = { editPayment = p },
                        onRelease = { releasePayment = p },
                        onDelete = { deletePayment = p },
                    )
                }
            }

            // ---------- 成本与佣金 ----------
            SectionHeader("成本与佣金")
            AppCard(padding = 16.dp) {
                InfoRow("预计成本", fmtMoney(calc.cost.expectedCents))
                InfoRow("实际成本（已支付）", fmtMoney(calc.cost.paidCents))
                InfoRow(
                    "待支付成本",
                    fmtMoney(calc.cost.unpaidCents),
                    valueColor = if (calc.cost.unpaidCents > 0L) Amber else TextPrimary,
                )
                HorizontalDivider(color = DividerLine, modifier = Modifier.padding(vertical = 8.dp))
                if (order.commissionMode == CommissionMode.MANUAL) {
                    InfoRow("佣金方式", "手动指定金额")
                    InfoRow("应付佣金", fmtMoney(calc.commission.dueCents), bold = true)
                } else {
                    InfoRow("佣金规则", "${fmtRate(order.commissionRate)} ×（合同 − 基数）")
                    InfoRow("佣金计算成本基数", fmtMoney(order.costBaseCents))
                    InfoRow("应付佣金", fmtMoney(calc.commission.dueCents), bold = true)
                }
                InfoRow("已付佣金", fmtMoney(calc.commission.paidCents), valueColor = if (calc.commission.paidCents > 0L) Green else TextPrimary)
                InfoRow(
                    "待付佣金",
                    fmtMoney(calc.commission.unpaidCents),
                    valueColor = if (calc.commission.unpaidCents > 0L) Amber else TextPrimary,
                )
                Text(
                    "佣金即使还没付也计入利润；佣金付清后只更新「已付 / 待付」，不会虚增利润。",
                    color = TextTertiary,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(top = 6.dp),
                )

                HorizontalDivider(color = DividerLine, modifier = Modifier.padding(vertical = 10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "成本记录（${costList.size}）",
                        color = TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    PrimaryButton("添加成本", onClick = { showAddCost = true }, compact = true)
                }
                if (costList.isEmpty()) {
                    Text(
                        "还没有成本记录。可记录多条成本，并分别标记是否已支付。",
                        color = TextTertiary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
                costList.forEach { c ->
                    CostRow(
                        c = c,
                        onTogglePaid = {
                            val nowPaid = !c.paid
                            LedgerStore.updateCost(
                                c.copy(
                                    paid = nowPaid,
                                    payDate = if (nowPaid) c.payDate.ifBlank { today() } else c.payDate,
                                )
                            )
                        },
                        onEdit = { editCost = c },
                        onDelete = { deleteCost = c },
                    )
                }

                HorizontalDivider(color = DividerLine, modifier = Modifier.padding(vertical = 10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "佣金支付记录（${commList.size}）",
                        color = TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    SecondaryButton("登记佣金支付", onClick = { showAddCommission = true }, compact = true)
                }
                if (commList.isEmpty()) {
                    Text(
                        "还没有佣金支付记录。付款后在这里登记实际支付金额与日期。",
                        color = TextTertiary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
                commList.forEach { c ->
                    CommissionRow(c = c, onDelete = { deleteCommission = c })
                }
            }

            Spacer(Modifier.height(20.dp))
            DangerButton(
                text = "删除订单",
                onClick = { confirmDeleteOrder = true },
                modifier = Modifier.fillMaxWidth(),
                compact = false,
            )
        }
    }

    // ---------- 弹窗 ----------
    if (showBiz) {
        BizDialog(
            current = order.bizStatus,
            onDismiss = { showBiz = false },
            onPick = { st ->
                LedgerStore.updateOrder(order.copy(bizStatus = st))
                showBiz = false
            },
        )
    }
    if (showAddCost) {
        CostDialog(
            orderId = orderId,
            initial = null,
            onDismiss = { showAddCost = false },
            onSave = { c ->
                LedgerStore.addCost(c)
                showAddCost = false
            },
        )
    }
    editCost?.let { c ->
        CostDialog(
            orderId = orderId,
            initial = c,
            onDismiss = { editCost = null },
            onSave = { nc ->
                LedgerStore.updateCost(nc)
                editCost = null
            },
        )
    }
    deleteCost?.let { c ->
        ConfirmDialog(
            title = "删除成本记录",
            message = "确定删除「${c.name.ifBlank { "成本" }}」${fmtMoney(c.amountCents)} 吗？",
            onDismiss = { deleteCost = null },
            onConfirm = {
                LedgerStore.softDeleteCost(c.id)
                deleteCost = null
            },
        )
    }
    if (showAddPayment) {
        PaymentDialog(
            orderId = orderId,
            initial = null,
            onDismiss = { showAddPayment = false },
            onSave = { p ->
                LedgerStore.addPayment(p)
                showAddPayment = false
            },
        )
    }
    editPayment?.let { p ->
        PaymentDialog(
            orderId = orderId,
            initial = p,
            onDismiss = { editPayment = null },
            onSave = { np ->
                LedgerStore.updatePayment(np)
                editPayment = null
            },
        )
    }
    releasePayment?.let { p ->
        ReleasePaymentDialog(
            record = p,
            onDismiss = { releasePayment = null },
            onConfirm = { np ->
                LedgerStore.updatePayment(np)
                releasePayment = null
            },
        )
    }
    deletePayment?.let { p ->
        ConfirmDialog(
            title = "删除回款记录",
            message = "确定删除这笔 ${fmtMoney(p.amountCents)} 的回款记录吗？",
            onDismiss = { deletePayment = null },
            onConfirm = {
                LedgerStore.softDeletePayment(p.id)
                deletePayment = null
            },
        )
    }
    if (showAddCommission) {
        CommissionDialog(
            orderId = orderId,
            defaultCents = calc.commission.unpaidCents,
            onDismiss = { showAddCommission = false },
            onSave = { c ->
                LedgerStore.addCommission(c)
                showAddCommission = false
            },
        )
    }
    deleteCommission?.let { c ->
        ConfirmDialog(
            title = "删除佣金支付记录",
            message = "确定删除 ${c.payDate} 这笔 ${fmtMoney(c.amountCents)} 的佣金支付记录吗？",
            onDismiss = { deleteCommission = null },
            onConfirm = {
                LedgerStore.softDeleteCommission(c.id)
                deleteCommission = null
            },
        )
    }
    if (confirmDeleteOrder) {
        ConfirmDialog(
            title = "删除订单",
            message = "订单将被软删除（数据仍保留在本机账本中，不再显示和参与统计），其成本、回款、佣金记录也会一并隐藏。",
            onDismiss = { confirmDeleteOrder = false },
            onConfirm = {
                confirmDeleteOrder = false
                LedgerStore.softDeleteOrder(orderId)
                onDeleted()
            },
        )
    }
}

// ---------- 列表行 ----------

@Composable
private fun PaymentRow(
    p: PaymentRecord,
    onEdit: () -> Unit,
    onRelease: () -> Unit,
    onDelete: () -> Unit,
) {
    val fee = effectiveFee(p)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(SoftBg)
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    PaymentType.label(p.type) + (if (p.label.isNotBlank()) " · ${p.label}" else ""),
                    color = TextPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val sub = buildString {
                    if (p.received) append("到账 ${p.receivedDate.ifBlank { p.date }}")
                    else append("客户付款 ${p.date}")
                    if (p.channel.isNotBlank()) append(" · ${p.channel}")
                }
                Text(
                    sub,
                    color = TextSecondary,
                    fontSize = 11.5.sp,
                    modifier = Modifier.padding(top = 2.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(start = 8.dp)) {
                Text(
                    fmtMoney(if (p.received) p.amountCents - fee else p.amountCents),
                    color = TextPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
                Spacer(Modifier.height(3.dp))
                if (p.received) StatusChip("已到账", Green, GreenSoft)
                else StatusChip("平台待放款", Amber, AmberSoft)
            }
        }
        if (p.type == PaymentType.PLATFORM && p.received) {
            Text(
                "客户支付 ${fmtMoney(p.amountCents)} · 平台手续费 ${fmtMoney(fee)}",
                color = TextTertiary,
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        if (p.note.isNotBlank()) {
            Text(p.note, color = TextTertiary, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (p.type == PaymentType.PLATFORM && !p.received) {
                LinkText("登记平台放款", onRelease, fontSize = 12.5f)
            }
            LinkText("编辑", onEdit, fontSize = 12.5f)
            Spacer(Modifier.weight(1f))
            LinkText("删除", onDelete, color = Red, fontSize = 12.5f)
        }
    }
}

@Composable
private fun CostRow(
    c: CostRecord,
    onTogglePaid: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(SoftBg)
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    c.name.ifBlank { "成本" },
                    color = TextPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val sub = buildString {
                    if (c.paid) append("已支付") else append("待支付")
                    if (c.payDate.isNotBlank()) append(" · ${c.payDate}")
                }
                Text(sub, color = TextSecondary, fontSize = 11.5.sp, modifier = Modifier.padding(top = 2.dp))
            }
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(start = 8.dp)) {
                Text(fmtMoney(c.amountCents), color = TextPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Spacer(Modifier.height(3.dp))
                if (c.paid) StatusChip("已支付", Green, GreenSoft) else StatusChip("待支付", Amber, AmberSoft)
            }
        }
        if (c.note.isNotBlank()) {
            Text(c.note, color = TextTertiary, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            LinkText(if (c.paid) "改为待支付" else "标记已支付", onTogglePaid, fontSize = 12.5f)
            LinkText("编辑", onEdit, fontSize = 12.5f)
            Spacer(Modifier.weight(1f))
            LinkText("删除", onDelete, color = Red, fontSize = 12.5f)
        }
    }
}

@Composable
private fun CommissionRow(c: CommissionPayment, onDelete: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(SoftBg)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("佣金支付", color = TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
            val sub = listOfNotNull(
                c.payDate.takeIf { it.isNotBlank() },
                c.note.takeIf { it.isNotBlank() },
            ).joinToString(" · ").ifBlank { "已支付" }
            Text(sub, color = TextSecondary, fontSize = 11.5.sp, modifier = Modifier.padding(top = 2.dp), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Text(
            fmtMoney(c.amountCents),
            color = TextPrimary,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 8.dp),
        )
        LinkText("删除", onDelete, color = Red, fontSize = 12.5f)
    }
}

// ---------- 弹窗 ----------

@Composable
private fun BizDialog(current: String, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val options = Biz.progress + Biz.CANCELLED
    AppDialog(
        title = "更新业务状态",
        onDismiss = onDismiss,
        confirmText = "关闭",
        onConfirm = onDismiss,
    ) {
        options.forEach { st ->
            val sel = st == current
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (sel) PrimarySoft else SoftBg)
                    .clickable { onPick(st) }
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    Biz.label(st),
                    color = if (st == Biz.CANCELLED) Red else if (sel) Primary else TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.weight(1f),
                )
                if (sel) Icon(Icons.Outlined.Check, contentDescription = null, tint = Primary, modifier = Modifier.size(18.dp))
            }
        }
        Text(
            "业务状态与资金状态相互独立，更新业务状态不会改变回款记录；取消除外，取消后订单不再计入利润统计。",
            color = TextTertiary,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
        )
    }
}

@Composable
private fun PaymentDialog(
    orderId: String,
    initial: PaymentRecord?,
    onDismiss: () -> Unit,
    onSave: (PaymentRecord) -> Unit,
) {
    var typeIndex by remember { mutableIntStateOf(if (initial?.type == PaymentType.PLATFORM) 1 else 0) }
    var label by remember { mutableStateOf(initial?.label ?: "") }
    var amount by remember { mutableStateOf(initial?.amountCents?.let { centsToPlain(it) } ?: "") }
    var channel by remember { mutableStateOf(initial?.channel ?: "") }
    var date by remember { mutableStateOf(initial?.date?.ifBlank { today() } ?: today()) }
    var released by remember { mutableStateOf(initial?.received ?: false) }
    var releaseDate by remember { mutableStateOf(initial?.receivedDate?.ifBlank { today() } ?: today()) }
    var fee by remember { mutableStateOf(initial?.platformFeeCents?.let { centsToPlain(it) } ?: "") }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var tip by remember { mutableStateOf<String?>(null) }
    val isPlatform = typeIndex == 1
    val amountCents = parseYuanToCents(amount) ?: 0L
    val feeCents = parseYuanToCents(fee.ifBlank { "0" }) ?: 0L

    AppDialog(
        title = if (initial == null) "添加收款" else "编辑收款",
        onDismiss = onDismiss,
        confirmText = "保存",
        onConfirm = {
            val c = parseYuanToCents(amount)
            val f = parseYuanToCents(fee.ifBlank { "0" })
            val receivedFinal = if (isPlatform) released else true
            when {
                c == null || c <= 0L -> tip = "请输入大于 0 的收款金额"
                isPlatform && released && f == null -> tip = "手续费格式不正确"
                isPlatform && released && (f ?: 0L) > c -> tip = "平台手续费不能超过客户支付金额"
                isPlatform && released && releaseDate.isBlank() -> tip = "请选择实际到账日期"
                else -> onSave(
                    PaymentRecord(
                        id = initial?.id ?: newId(),
                        orderId = orderId,
                        type = if (isPlatform) PaymentType.PLATFORM else PaymentType.DIRECT,
                        label = label.trim(),
                        amountCents = c ?: 0L,
                        channel = channel.trim(),
                        received = receivedFinal,
                        date = date.ifBlank { today() },
                        receivedDate = if (receivedFinal) {
                            (if (isPlatform) releaseDate else date).ifBlank { today() }
                        } else "",
                        platformFeeCents = if (isPlatform && receivedFinal) (f ?: 0L) else 0L,
                        note = note.trim(),
                        createdAt = initial?.createdAt ?: nowStamp(),
                        deletedAt = initial?.deletedAt ?: "",
                    )
                )
            }
        },
    ) {
        Segmented(
            options = listOf("直接收款", "平台交易"),
            selected = typeIndex,
            onSelect = { typeIndex = it; tip = null },
        )
        Text(
            if (!isPlatform) {
                "直接收款（客户直接付给你）保存后即视为已到账；定金与尾款可以分开添加多条记录。"
            } else {
                "平台交易：客户付款后由平台放款。客户已付款但平台尚未打款时选择「平台待放款」，到账后再登记放款。"
            },
            color = TextTertiary,
            fontSize = 12.sp,
            lineHeight = 17.sp,
        )
        ZhileField(
            value = label,
            onValueChange = { label = it },
            label = "收款类型（选填）",
            placeholder = if (isPlatform) "如：平台货款" else "如：一次性 / 定金 / 尾款",
        )
        ZhileField(
            value = amount,
            onValueChange = { amount = it; tip = null },
            label = if (isPlatform) "客户支付金额（元）" else "收款金额（元）",
            keyboardType = KeyboardType.Decimal,
            placeholder = "0.00",
        )
        ZhileField(
            value = channel,
            onValueChange = { channel = it },
            label = "收款渠道 / 平台（选填）",
            placeholder = "如：微信、支付宝、闲鱼",
        )
        ZhileDateField(
            label = if (isPlatform) "客户付款日期" else "收款日期",
            value = date,
            onChange = { date = it },
        )
        if (isPlatform) {
            Segmented(
                options = listOf("平台待放款", "已放款"),
                selected = if (released) 1 else 0,
                onSelect = { released = it == 1; tip = null },
            )
            if (released) {
                ZhileDateField(label = "实际到账日期", value = releaseDate, onChange = { releaseDate = it })
                ZhileField(
                    value = fee,
                    onValueChange = { fee = it; tip = null },
                    label = "平台手续费（元）",
                    keyboardType = KeyboardType.Decimal,
                    placeholder = "0",
                    supporting = "手续费不超过客户支付金额；实际到账 = 客户支付 − 手续费",
                )
                if (amountCents > 0L) {
                    Text(
                        "实际到账 ${fmtMoney((amountCents - feeCents).coerceAtLeast(0L))}",
                        color = Green,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
        ZhileField(
            value = note,
            onValueChange = { note = it },
            label = "备注（选填）",
            singleLine = false,
            minLines = 2,
        )
        if (tip != null) Text(tip.orEmpty(), color = Red, fontSize = 12.sp)
    }
}

@Composable
private fun ReleasePaymentDialog(
    record: PaymentRecord,
    onDismiss: () -> Unit,
    onConfirm: (PaymentRecord) -> Unit,
) {
    var date by remember { mutableStateOf(today()) }
    var fee by remember { mutableStateOf("0") }
    var tip by remember { mutableStateOf<String?>(null) }
    val feeCents = parseYuanToCents(fee.ifBlank { "0" }) ?: 0L
    val net = (record.amountCents - feeCents).coerceAtLeast(0L)

    AppDialog(
        title = "登记平台放款",
        onDismiss = onDismiss,
        confirmText = "确认到账",
        onConfirm = {
            val f = parseYuanToCents(fee.ifBlank { "0" })
            when {
                f == null -> tip = "手续费格式不正确"
                f > record.amountCents -> tip = "平台手续费不能超过客户支付金额"
                date.isBlank() -> tip = "请选择实际到账日期"
                else -> onConfirm(
                    record.copy(
                        received = true,
                        receivedDate = date,
                        platformFeeCents = f ?: 0L,
                    )
                )
            }
        },
    ) {
        Text(
            "平台待放款 ${fmtMoney(record.amountCents)}，平台打款后这笔钱才计入「已到账」。",
            color = TextSecondary,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        )
        ZhileDateField(label = "实际到账日期", value = date, onChange = { date = it })
        ZhileField(
            value = fee,
            onValueChange = { fee = it; tip = null },
            label = "平台手续费（元）",
            keyboardType = KeyboardType.Decimal,
            placeholder = "0",
            supporting = "实际到账 = 客户支付 − 手续费",
        )
        Text("实际到账 ${fmtMoney(net)}", color = Green, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        if (tip != null) Text(tip.orEmpty(), color = Red, fontSize = 12.sp)
    }
}

@Composable
private fun CostDialog(
    orderId: String,
    initial: CostRecord?,
    onDismiss: () -> Unit,
    onSave: (CostRecord) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var amount by remember { mutableStateOf(initial?.amountCents?.let { centsToPlain(it) } ?: "") }
    var paidIndex by remember { mutableIntStateOf(if (initial?.paid == true) 1 else 0) }
    var payDate by remember { mutableStateOf(initial?.payDate ?: "") }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var tip by remember { mutableStateOf<String?>(null) }

    AppDialog(
        title = if (initial == null) "添加成本" else "编辑成本",
        onDismiss = onDismiss,
        confirmText = "保存",
        onConfirm = {
            val c = parseYuanToCents(amount)
            if (c == null || c <= 0L) {
                tip = "请输入大于 0 的成本金额"
            } else {
                onSave(
                    CostRecord(
                        id = initial?.id ?: newId(),
                        orderId = orderId,
                        name = name.trim().ifBlank { "成本" },
                        amountCents = c,
                        payDate = if (paidIndex == 1) payDate.ifBlank { today() } else payDate,
                        paid = paidIndex == 1,
                        note = note.trim(),
                        createdAt = initial?.createdAt ?: nowStamp(),
                        deletedAt = initial?.deletedAt ?: "",
                    )
                )
            }
        },
    ) {
        Text(
            "已支付成本进入实际支出统计；待支付成本不计入实际支出，付款后请标记「已支付」。",
            color = TextTertiary,
            fontSize = 12.sp,
            lineHeight = 17.sp,
        )
        ZhileField(
            value = name,
            onValueChange = { name = it },
            label = "成本名称",
            placeholder = "如：材料费、设计工具、外包",
        )
        ZhileField(
            value = amount,
            onValueChange = { amount = it; tip = null },
            label = "成本金额（元）",
            keyboardType = KeyboardType.Decimal,
            placeholder = "0.00",
        )
        Text("支付状态", color = TextSecondary, fontSize = 12.5.sp)
        Segmented(
            options = listOf("待支付", "已支付"),
            selected = paidIndex,
            onSelect = { paidIndex = it },
        )
        ZhileDateField(
            label = if (paidIndex == 1) "支付日期" else "预计支付日期（选填）",
            value = payDate,
            onChange = { payDate = it },
            placeholder = "选填",
        )
        ZhileField(
            value = note,
            onValueChange = { note = it },
            label = "备注（选填）",
            singleLine = false,
            minLines = 2,
        )
        if (tip != null) Text(tip.orEmpty(), color = Red, fontSize = 12.sp)
    }
}

@Composable
private fun CommissionDialog(
    orderId: String,
    defaultCents: Long,
    onDismiss: () -> Unit,
    onSave: (CommissionPayment) -> Unit,
) {
    var amount by remember { mutableStateOf(if (defaultCents > 0L) centsToPlain(defaultCents) else "") }
    var payDate by remember { mutableStateOf(today()) }
    var note by remember { mutableStateOf("") }
    var tip by remember { mutableStateOf<String?>(null) }

    AppDialog(
        title = "登记佣金支付",
        onDismiss = onDismiss,
        confirmText = "保存",
        onConfirm = {
            val c = parseYuanToCents(amount)
            if (c == null || c <= 0L) {
                tip = "请输入大于 0 的支付金额"
            } else {
                onSave(
                    CommissionPayment(
                        orderId = orderId,
                        amountCents = c,
                        payDate = payDate.ifBlank { today() },
                        note = note.trim(),
                        createdAt = nowStamp(),
                    )
                )
            }
        },
    ) {
        Text(
            "记录实际支付给平台的佣金，可分多次登记；支付记录不会因修改佣金比例而被覆盖。",
            color = TextTertiary,
            fontSize = 12.sp,
            lineHeight = 17.sp,
        )
        ZhileField(
            value = amount,
            onValueChange = { amount = it; tip = null },
            label = "支付金额（元）",
            keyboardType = KeyboardType.Decimal,
            placeholder = "0.00",
        )
        ZhileDateField(label = "支付日期", value = payDate, onChange = { payDate = it })
        ZhileField(
            value = note,
            onValueChange = { note = it },
            label = "备注（选填）",
            singleLine = false,
            minLines = 2,
        )
        if (tip != null) Text(tip.orEmpty(), color = Red, fontSize = 12.sp)
    }
}
