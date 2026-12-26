package com.zhile.jizhang.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.zhile.jizhang.data.CommissionStatus
import com.zhile.jizhang.data.Entry
import com.zhile.jizhang.data.LedgerStore
import com.zhile.jizhang.data.PaymentType
import com.zhile.jizhang.data.ProjectStatus
import com.zhile.jizhang.data.accountNameOf
import com.zhile.jizhang.data.calcOrder
import com.zhile.jizhang.data.calcProject
import com.zhile.jizhang.data.effectiveFee
import com.zhile.jizhang.data.fmtMoney
import com.zhile.jizhang.data.fmtRate
import com.zhile.jizhang.data.nowStamp
import com.zhile.jizhang.data.parseYuanToCents
import com.zhile.jizhang.data.today
import com.zhile.jizhang.data.yuanToCents
import com.zhile.jizhang.ui.SortMenuItems
import com.zhile.jizhang.ui.theme.Amber
import com.zhile.jizhang.ui.theme.BizChip
import com.zhile.jizhang.ui.theme.CardBg
import com.zhile.jizhang.ui.theme.CommissionChip
import com.zhile.jizhang.ui.theme.ConfirmDialog
import com.zhile.jizhang.ui.theme.EmptyState
import com.zhile.jizhang.ui.theme.FundChip
import com.zhile.jizhang.ui.theme.Green
import com.zhile.jizhang.ui.theme.HyperDivider
import com.zhile.jizhang.ui.theme.HyperGroup
import com.zhile.jizhang.ui.theme.HyperIconButton
import com.zhile.jizhang.ui.theme.HyperRow
import com.zhile.jizhang.ui.theme.HyperSectionTitle
import com.zhile.jizhang.ui.theme.HyperTopBar
import com.zhile.jizhang.ui.theme.MetricCell
import com.zhile.jizhang.ui.theme.QuickSheet
import com.zhile.jizhang.ui.theme.Red
import com.zhile.jizhang.ui.theme.Segmented
import com.zhile.jizhang.ui.theme.TextPrimary
import com.zhile.jizhang.ui.theme.TextSecondary
import com.zhile.jizhang.ui.theme.TextTertiary
import com.zhile.jizhang.ui.theme.ZhileDateField
import com.zhile.jizhang.ui.theme.ZhileField

@Composable
fun ProjectDetailScreen(
    projectId: String,
    onBack: () -> Unit,
    onEditProject: () -> Unit,
    onOpenOrder: (String) -> Unit,
    onAddOrder: () -> Unit,
    onDeleted: () -> Unit,
) {
    val project = LedgerStore.projectById(projectId)
    if (project == null) {
        Column(Modifier.fillMaxSize()) {
            HyperTopBar(title = "项目详情", onBack = onBack)
            EmptyState(
                icon = Icons.Outlined.WorkOutline,
                title = "项目不存在",
                subtitle = "它可能已被删除，返回项目列表看看",
                modifier = Modifier.padding(top = 24.dp),
                actionText = "返回",
                onAction = onBack,
            )
        }
        return
    }

    val accounts = LedgerStore.accounts
    val allOrders = LedgerStore.orders
    val costs = LedgerStore.costs
    val payments = LedgerStore.payments
    val commissions = LedgerStore.commissions
    val refunds = LedgerStore.refunds
    val entries = remember(LedgerStore.entries) { LedgerStore.entries.filter { it.projectId == projectId } }

    val orders = remember(allOrders, projectId) {
        allOrders.filter { it.projectId == projectId && it.deletedAt.isBlank() }
    }
    val calc = remember(project, allOrders, costs, payments, commissions, refunds) {
        calcProject(project, allOrders, costs, payments, commissions, refunds)
    }
    val orderNames = remember(allOrders) { allOrders.associate { it.id to it.name.ifBlank { it.id } } }
    val orderIds = remember(orders) { orders.map { it.id }.toSet() }

    var menuFor by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showAddEntry by remember { mutableStateOf(false) }
    var entryToDelete by remember { mutableStateOf<Entry?>(null) }

    val projectPayments = remember(payments, orderIds) {
        payments.filter { it.orderId in orderIds && it.deletedAt.isBlank() }
            .sortedByDescending { it.receivedDate.ifBlank { it.date } }
    }
    val commissionRows = remember(orders, costs, payments, commissions, refunds) {
        orders.mapNotNull { o ->
            val oc = calcOrder(o, costs, payments, commissions, refunds)
            if (oc.active && (oc.commission.dueCents > 0L || oc.commission.paidCents > 0L)) o to oc else null
        }
    }
    val totalProfit = calc.estimatedProfitCents + calc.settledProfitCents

    Column(Modifier.fillMaxSize()) {
        HyperTopBar(
            title = project.name.ifBlank { "未命名项目" },
            subtitle = "账号：${accountNameOf(project.accountId, accounts)} · 编号 ${project.code.ifBlank { "未编号" }}",
            onBack = onBack,
            actions = { HyperIconButton(Icons.Outlined.Edit, "编辑项目", onEditProject) },
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp),
        ) {
            item(key = "hero") {
                HyperGroup(Modifier.padding(horizontal = 16.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("预计总利润", color = TextSecondary, fontSize = 12.sp)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            fmtMoney(totalProfit),
                            color = if (totalProfit >= 0) TextPrimary else Red,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "未结清预计 ${fmtMoney(calc.estimatedProfitCents)} · 已结清 ${fmtMoney(calc.settledProfitCents)}",
                            color = TextSecondary,
                            fontSize = 12.sp,
                        )
                    }
                    HyperDivider()
                    Row(
                        Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MetricCell("合同总额", fmtMoney(calc.contractTotalCents), Modifier.weight(1f))
                        MetricCell("已到账", fmtMoney(calc.receivedCents), Modifier.weight(1f))
                        MetricCell(
                            "待付佣金",
                            fmtMoney(calc.commissionOwedCents),
                            Modifier.weight(1f),
                            valueColor = if (calc.commissionOwedCents > 0) Amber else TextPrimary,
                        )
                    }
                }
            }

            item(key = "stats_title") { HyperSectionTitle("经营数据") }
            item(key = "stats") {
                HyperGroup(Modifier.padding(horizontal = 16.dp)) {
                    HyperRow("合同总金额", value = fmtMoney(calc.contractTotalCents), valueBold = true, showDivider = true)
                    HyperRow("已到账", value = fmtMoney(calc.receivedCents), showDivider = true)
                    HyperRow(
                        "平台待放款",
                        value = fmtMoney(calc.platformPendingCents),
                        valueColor = if (calc.platformPendingCents > 0) Amber else TextPrimary,
                        showDivider = true,
                    )
                    HyperRow("客户待付款", value = fmtMoney(calc.receivableCents), showDivider = true)
                    HyperRow("订单直接成本（已支付）", value = fmtMoney(calc.costCents), showDivider = true)
                    HyperRow(
                        "已退款",
                        value = fmtMoney(calc.refundCents),
                        valueColor = if (calc.refundCents > 0) Red else TextPrimary,
                        showDivider = true,
                    )
                    HyperRow(
                        "已结清利润",
                        value = fmtMoney(calc.settledProfitCents),
                        valueColor = if (calc.settledProfitCents >= 0) Green else Red,
                        valueBold = true,
                        showDivider = true,
                    )
                    HyperRow(
                        "待付佣金",
                        value = fmtMoney(calc.commissionOwedCents),
                        valueColor = if (calc.commissionOwedCents > 0) Amber else TextPrimary,
                        showDivider = true,
                    )
                    HyperRow(
                        "订单数量",
                        value = "${calc.orderCount} 笔",
                        subtitle = "进行中 ${calc.activeCount} 笔 · 已完成 ${calc.completedCount} 笔 · 已结清 ${calc.settledCount} 笔",
                        showDivider = true,
                    )
                    HyperRow("项目状态", value = ProjectStatus.label(project.status))
                }
            }

            item(key = "info_title") { HyperSectionTitle("项目信息") }
            item(key = "info") {
                HyperGroup(Modifier.padding(horizontal = 16.dp)) {
                    HyperRow("所属账号", value = accountNameOf(project.accountId, accounts), showDivider = true)
                    HyperRow("项目编号", value = project.code.ifBlank { "未编号" }, showDivider = true)
                    HyperRow("创建日期", value = project.createdAt.ifBlank { "未填写" }, showDivider = true)
                    HyperRow(
                        "默认佣金比例",
                        value = fmtRate(project.commissionRate),
                        valueBold = true,
                        showDivider = project.description.isNotBlank(),
                    )
                    if (project.description.isNotBlank()) {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 13.dp)) {
                            Text("项目描述", color = TextSecondary, fontSize = 12.sp)
                            Spacer(Modifier.height(4.dp))
                            Text(project.description, color = TextPrimary, fontSize = 14.sp, lineHeight = 20.sp)
                        }
                    }
                }
            }

            item(key = "orders_title") {
                HyperSectionTitle(
                    "订单（${orders.size}）",
                    actionText = "新建订单",
                    onAction = onAddOrder,
                )
            }
            if (orders.isEmpty()) {
                item(key = "orders_empty") {
                    HyperGroup(Modifier.padding(horizontal = 16.dp)) {
                        HyperRow(
                            title = "还没有订单",
                            subtitle = "点击右上角「新建订单」记录第一笔生意",
                            onClick = onAddOrder,
                        )
                    }
                }
            } else {
                itemsIndexed(orders, key = { _, o -> o.id }) { idx, o ->
                    val oc = remember(o, costs, payments, commissions, refunds) {
                        calcOrder(o, costs, payments, commissions, refunds)
                    }
                    Row(
                        Modifier
                            .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(CardBg)
                            .clickable { onOpenOrder(o.id) }
                            .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f).padding(end = 6.dp)) {
                            Text(
                                o.name.ifBlank { "未命名订单" },
                                color = TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                o.id,
                                color = TextTertiary,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(7.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                BizChip(o.bizStatus)
                                FundChip(oc.fund.status)
                                if (oc.commission.status != CommissionStatus.NONE) {
                                    CommissionChip(oc.commission.status)
                                }
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                fmtMoney(o.contractCents),
                                color = TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                            Spacer(Modifier.height(2.dp))
                            val p = if (oc.countedSettled) oc.settledProfitCents else oc.estimatedProfitCents
                            Text(
                                (if (oc.countedSettled) "已结清 " else "预计 ") + fmtMoney(p),
                                color = if (p >= 0) Green else Red,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                            )
                        }
                        Box {
                            Box(
                                Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        menuFor = o.id
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Outlined.MoreVert,
                                    contentDescription = "调整订单顺序",
                                    tint = TextTertiary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            DropdownMenu(
                                expanded = menuFor == o.id,
                                onDismissRequest = { menuFor = null },
                                containerColor = CardBg,
                            ) {
                                SortMenuItems(index = idx, last = orders.lastIndex) { to ->
                                    menuFor = null
                                    LedgerStore.moveOrderWithinProject(projectId, idx, to)
                                }
                            }
                        }
                    }
                }
            }

            item(key = "payments_title") { HyperSectionTitle("回款情况") }
            item(key = "payments") {
                HyperGroup(Modifier.padding(horizontal = 16.dp)) {
                    if (projectPayments.isEmpty()) {
                        HyperRow(title = "暂无回款记录", subtitle = "在订单详情里登记收款或平台放款")
                    } else {
                        projectPayments.forEachIndexed { i, p ->
                            val net = if (p.received) p.amountCents - effectiveFee(p) else p.amountCents
                            val orderName = orderNames[p.orderId] ?: "未知订单"
                            val sub = buildString {
                                append(p.date)
                                if (p.received) {
                                    append(" · 已到账 ")
                                    append(p.receivedDate.ifBlank { p.date })
                                    if (p.platformFeeCents > 0L) {
                                        append(" · 手续费 ")
                                        append(fmtMoney(effectiveFee(p)))
                                    }
                                } else {
                                    append(" · 平台待放款")
                                }
                            }
                            HyperRow(
                                title = "$orderName · ${p.label.ifBlank { if (p.type == PaymentType.PLATFORM) "平台收款" else "货款" }}",
                                subtitle = sub,
                                value = fmtMoney(net),
                                valueColor = if (p.received) TextPrimary else Amber,
                                onClick = { onOpenOrder(p.orderId) },
                                showDivider = i != projectPayments.lastIndex,
                            )
                        }
                    }
                }
            }

            item(key = "commission_title") { HyperSectionTitle("佣金情况") }
            item(key = "commission") {
                HyperGroup(Modifier.padding(horizontal = 16.dp)) {
                    if (commissionRows.isEmpty()) {
                        HyperRow(title = "暂无佣金记录", subtitle = "订单产生佣金或登记支付后显示在这里")
                    } else {
                        commissionRows.forEachIndexed { i, (o, oc) ->
                            HyperRow(
                                title = o.name.ifBlank { "未命名订单" },
                                subtitle = "应计 ${fmtMoney(oc.commission.dueCents)} · 已付 ${fmtMoney(oc.commission.paidCents)}",
                                value = "待付 ${fmtMoney(oc.commission.unpaidCents)}",
                                valueColor = if (oc.commission.unpaidCents > 0) Amber else TextSecondary,
                                onClick = { onOpenOrder(o.id) },
                                showDivider = i != commissionRows.lastIndex,
                            )
                        }
                    }
                }
            }

            item(key = "entry_title") {
                HyperSectionTitle(
                    "历史手工流水",
                    actionText = "记一笔",
                    onAction = { showAddEntry = true },
                )
            }
            item(key = "entry") {
                HyperGroup(Modifier.padding(horizontal = 16.dp)) {
                    if (entries.isEmpty()) {
                        HyperRow(
                            title = "暂无手工流水",
                            subtitle = "旧版手工流水（如有）会保留在这里，不参与新订单利润统计",
                        )
                    } else {
                        entries.forEachIndexed { i, e ->
                            val income = e.type == "income"
                            HyperRow(
                                title = e.category.ifBlank { if (income) "收入" else "支出" },
                                subtitle = listOf(e.date, e.platform, e.note).filter { it.isNotBlank() }
                                    .joinToString(" · "),
                                value = (if (income) "+" else "-") + fmtMoney(yuanToCents(e.amount)),
                                valueColor = if (income) Green else Red,
                                showDivider = i != entries.lastIndex,
                                trailing = {
                                    HyperIconButton(
                                        Icons.Outlined.Delete,
                                        "删除手工流水",
                                        { entryToDelete = e },
                                        tint = TextTertiary,
                                        background = Color.Transparent,
                                    )
                                },
                            )
                        }
                    }
                }
            }

            item(key = "delete") {
                Box(
                    Modifier
                        .padding(start = 16.dp, end = 16.dp, top = 14.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(CardBg)
                        .clickable { confirmDelete = true }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("删除项目", color = Red, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "删除项目",
            message = "将同时把该项目下的 ${orders.size} 个订单及其成本、回款、佣金记录标记为已删除（软删除，数据仍保留在本机账本中，但不再显示和参与统计）。",
            onDismiss = { confirmDelete = false },
            onConfirm = {
                confirmDelete = false
                LedgerStore.softDeleteProject(projectId)
                onDeleted()
            },
        )
    }
    if (showAddEntry) {
        EntryDialog(
            projectId = projectId,
            onDismiss = { showAddEntry = false },
            onSave = {
                LedgerStore.addEntry(it)
                showAddEntry = false
            },
        )
    }
    entryToDelete?.let { e ->
        ConfirmDialog(
            title = "删除手工流水",
            message = "确定删除这条 ${e.date} 的手工流水吗？",
            onDismiss = { entryToDelete = null },
            onConfirm = {
                LedgerStore.removeEntry(e.id)
                entryToDelete = null
            },
        )
    }
}

@Composable
private fun EntryDialog(projectId: String, onDismiss: () -> Unit, onSave: (Entry) -> Unit) {
    var typeIndex by remember { mutableStateOf(0) }
    var amount by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(today()) }
    var category by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var tip by remember { mutableStateOf<String?>(null) }

    QuickSheet(
        onDismiss = onDismiss,
        title = "记一笔手工流水",
        confirmText = "保存",
        onConfirm = {
            val cents = parseYuanToCents(amount)
            if (cents == null || cents <= 0) {
                tip = "请输入大于 0 的金额"
            } else {
                onSave(
                    Entry(
                        projectId = projectId,
                        type = if (typeIndex == 0) "expense" else "income",
                        amount = cents / 100.0,
                        date = date.ifBlank { today() },
                        time = nowStamp(),
                        category = category.trim(),
                        note = note.trim(),
                    ),
                )
            }
        },
    ) {
        Text("手工流水仅作历史记录保留，不参与新订单的利润统计。", color = TextSecondary, fontSize = 12.sp)
        Segmented(listOf("支出", "收入"), typeIndex, { typeIndex = it })
        ZhileField(
            value = amount,
            onValueChange = { amount = it; tip = null },
            label = "金额（元）",
            placeholder = "0.00",
            keyboardType = KeyboardType.Decimal,
        )
        ZhileDateField(label = "日期", value = date, onChange = { date = it })
        ZhileField(value = category, onValueChange = { category = it }, label = "分类（选填）", placeholder = "如：材料、人工、其他")
        ZhileField(value = note, onValueChange = { note = it }, label = "备注（选填）", placeholder = "补充说明")
        if (tip != null) Text(tip!!, color = Red, fontSize = 12.sp)
    }
}
