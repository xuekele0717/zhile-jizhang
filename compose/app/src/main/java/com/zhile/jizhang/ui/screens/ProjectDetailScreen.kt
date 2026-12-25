package com.zhile.jizhang.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.DropdownMenu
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
import com.zhile.jizhang.data.Entry
import com.zhile.jizhang.data.LedgerStore
import com.zhile.jizhang.data.ProjectStatus
import com.zhile.jizhang.data.accountNameOf
import com.zhile.jizhang.data.calcOrder
import com.zhile.jizhang.data.calcProject
import com.zhile.jizhang.data.fmtMoney
import com.zhile.jizhang.data.fmtRate
import com.zhile.jizhang.data.nowStamp
import com.zhile.jizhang.data.parseYuanToCents
import com.zhile.jizhang.data.today
import com.zhile.jizhang.data.yuanToCents
import com.zhile.jizhang.ui.OrderSummaryCard
import com.zhile.jizhang.ui.SortMenuItems
import com.zhile.jizhang.ui.theme.AppCard
import com.zhile.jizhang.ui.theme.AppDialog
import com.zhile.jizhang.ui.theme.CardBg
import com.zhile.jizhang.ui.theme.ConfirmDialog
import com.zhile.jizhang.ui.theme.DangerButton
import com.zhile.jizhang.ui.theme.DividerLine
import com.zhile.jizhang.ui.theme.EmptyState
import com.zhile.jizhang.ui.theme.Green
import com.zhile.jizhang.ui.theme.InfoRow
import com.zhile.jizhang.ui.theme.LinkText
import com.zhile.jizhang.ui.theme.PageHeader
import com.zhile.jizhang.ui.theme.Red
import com.zhile.jizhang.ui.theme.SectionHeader
import com.zhile.jizhang.ui.theme.Segmented
import com.zhile.jizhang.ui.theme.TextPrimary
import com.zhile.jizhang.ui.theme.TextSecondary
import com.zhile.jizhang.ui.theme.TextTertiary
import com.zhile.jizhang.ui.theme.ZhileDateField
import com.zhile.jizhang.ui.theme.ZhileField
import com.zhile.jizhang.ui.theme.ZhileTheme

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
            PageHeader("项目详情", onBack = onBack)
            EmptyState(
                icon = Icons.Outlined.WorkOutline,
                title = "项目不存在",
                subtitle = "它可能已被删除，返回项目列表看看",
            )
        }
        return
    }

    val allOrders = LedgerStore.orders
    val costs = LedgerStore.costs
    val payments = LedgerStore.payments
    val commissions = LedgerStore.commissions
    val refunds = LedgerStore.refunds
    val orders = remember(allOrders, projectId) {
        allOrders.filter { it.projectId == projectId && it.deletedAt.isBlank() }
    }
    val calc = remember(project, allOrders, costs, payments, commissions, refunds) {
        calcProject(project, allOrders, costs, payments, commissions, refunds)
    }
    val entries = remember(LedgerStore.entries, projectId) {
        LedgerStore.entries.filter { it.projectId == projectId }
    }
    var menuFor by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showAddEntry by remember { mutableStateOf(false) }
    var entryToDelete by remember { mutableStateOf<Entry?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp)
    ) {
        PageHeader(
            title = project.name.ifBlank { "未命名项目" },
            subtitle = "账号：${accountNameOf(project.accountId, LedgerStore.accounts)} · 编号 ${project.code.ifBlank { "未编号" }} · 创建于 ${project.createdAt}",
            onBack = onBack,
            actions = {
                IconButton(onClick = onEditProject) {
                    Icon(Icons.Outlined.Edit, contentDescription = "编辑项目", tint = TextPrimary)
                }
            },
        )
        Column(Modifier.padding(horizontal = 16.dp)) {
            // 统计卡
            AppCard(padding = 16.dp) {
                if (project.description.isNotBlank()) {
                    Text(project.description, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                    Spacer(Modifier.height(12.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("预计利润", color = TextSecondary, fontSize = 12.sp)
                        Text(
                            fmtMoney(calc.estimatedProfitCents),
                            color = TextPrimary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text("未结清订单", color = TextTertiary, fontSize = 10.5.sp, modifier = Modifier.padding(top = 2.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text("已结清利润", color = TextSecondary, fontSize = 12.sp)
                        Text(
                            fmtMoney(calc.settledProfitCents),
                            color = Green,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text("已回款订单", color = TextTertiary, fontSize = 10.5.sp, modifier = Modifier.padding(top = 2.dp))
                    }
                }
                HorizontalDivider(color = DividerLine, modifier = Modifier.padding(vertical = 12.dp))
                InfoRow("项目状态", ProjectStatus.label(project.status))
                InfoRow("默认佣金比例", fmtRate(project.commissionRate))
                InfoRow("订单数量", "${calc.orderCount} 笔（进行中 ${calc.activeCount} 笔 · 已完成 ${calc.completedCount} 笔 · 已结清 ${calc.settledCount} 笔）")
                InfoRow("合同总金额", fmtMoney(calc.contractTotalCents))
                InfoRow("已到账", fmtMoney(calc.receivedCents))
                InfoRow("平台待放款", fmtMoney(calc.platformPendingCents))
                InfoRow("客户待付款", fmtMoney(calc.receivableCents))
                InfoRow("订单直接成本（已支付）", fmtMoney(calc.costCents))
                InfoRow("已退款", fmtMoney(calc.refundCents))
                InfoRow("待付佣金", fmtMoney(calc.commissionOwedCents))
                InfoRow("累计收入（已结清合同额）", fmtMoney(calc.incomeCents))
                Text(
                    "项目利润只扣订单直接成本、应计佣金与平台手续费，不扣账号运营成本（运营成本只记在账号下，不重复扣）。",
                    fontSize = 11.sp, color = TextTertiary, lineHeight = 15.sp, modifier = Modifier.padding(top = 6.dp),
                )
            }

            // 订单列表
            SectionHeader("订单（${orders.size}）", action = { LinkText("新建订单", onAddOrder) })
            if (orders.isEmpty()) {
                AppCard(padding = 18.dp) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("这个项目还没有订单", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text(
                            "订单会继承项目的默认佣金比例，之后可单独修改",
                            color = TextTertiary,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        LinkText("新建订单", onAddOrder, Modifier.padding(top = 4.dp))
                    }
                }
            } else {
                orders.forEachIndexed { idx, o ->
                    val oc = remember(o, costs, payments, commissions, refunds) {
                        calcOrder(o, costs, payments, commissions, refunds)
                    }
                    Box(Modifier.padding(bottom = 10.dp)) {
                        OrderSummaryCard(
                            order = o,
                            calc = oc,
                            projectName = project.name,
                            onClick = { onOpenOrder(o.id) },
                            showProject = false,
                            trailing = {
                                Box {
                                    IconButton(onClick = { menuFor = o.id }, modifier = Modifier.size(32.dp)) {
                                        Icon(
                                            Icons.Outlined.MoreVert,
                                            contentDescription = "调整订单顺序",
                                            tint = TextSecondary,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = menuFor == o.id,
                                        onDismissRequest = { menuFor = null },
                                        containerColor = CardBg,
                                    ) {
                                        SortMenuItems(index = idx, last = orders.lastIndex, onMove = { to ->
                                            menuFor = null
                                            LedgerStore.moveOrderWithinProject(projectId, idx, to)
                                        })
                                    }
                                }
                            },
                        )
                    }
                }
            }

            // 历史手工流水
            SectionHeader("历史手工流水", action = { LinkText("记一笔", { showAddEntry = true }) })
            if (entries.isEmpty()) {
                Text(
                    "旧版手工流水（如有）会保留在这里，不参与新订单利润统计。",
                    color = TextTertiary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 4.dp),
                )
            } else {
                AppCard(padding = 6.dp) {
                    entries.forEachIndexed { i, e ->
                        if (i > 0) HorizontalDivider(color = DividerLine, modifier = Modifier.padding(horizontal = 10.dp))
                        EntryRow(e, onDelete = { entryToDelete = e })
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            DangerButton(
                text = "删除项目",
                onClick = { confirmDelete = true },
                modifier = Modifier.fillMaxWidth(),
                compact = false,
            )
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
            onSave = { e ->
                LedgerStore.addEntry(e)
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
private fun EntryRow(e: Entry, onDelete: () -> Unit) {
    val income = e.type == "income"
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                e.category.ifBlank { if (income) "收入" else "支出" },
                color = TextPrimary,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val sub = listOfNotNull(
                e.date.takeIf { it.isNotBlank() },
                e.platform.takeIf { it.isNotBlank() },
                e.note.takeIf { it.isNotBlank() },
            ).joinToString(" · ")
            if (sub.isNotBlank()) {
                Text(sub, color = TextSecondary, fontSize = 11.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
            }
        }
        Text(
            (if (income) "+" else "-") + fmtMoney(yuanToCents(e.amount)),
            color = if (income) Green else Red,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 8.dp),
        )
        IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Outlined.Delete, contentDescription = "删除手工流水", tint = TextTertiary, modifier = Modifier.size(17.dp))
        }
    }
}

@Composable
private fun EntryDialog(projectId: String, onDismiss: () -> Unit, onSave: (Entry) -> Unit) {
    var typeIndex by remember { mutableIntStateOf(0) }
    var amount by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(today()) }
    var category by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var tip by remember { mutableStateOf<String?>(null) }

    AppDialog(
        title = "记一笔手工流水",
        onDismiss = onDismiss,
        confirmText = "保存",
        onConfirm = {
            val cents = parseYuanToCents(amount)
            if (cents == null || cents <= 0L) {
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
                    )
                )
            }
        },
    ) {
        Text("用于保留旧版手工流水，不计入订单利润统计。", color = TextTertiary, fontSize = 12.sp)
        Segmented(options = listOf("支出", "收入"), selected = typeIndex, onSelect = { typeIndex = it })
        ZhileField(amount, { amount = it; tip = null }, "金额（元）", keyboardType = KeyboardType.Decimal, placeholder = "0.00")
        ZhileDateField("日期", date, { date = it })
        ZhileField(category, { category = it }, "分类（选填）", placeholder = "如：材料、快递、其他收入")
        ZhileField(note, { note = it }, "备注（选填）", singleLine = false, minLines = 2)
        if (tip != null) Text(tip.orEmpty(), color = Red, fontSize = 12.sp)
    }
}
