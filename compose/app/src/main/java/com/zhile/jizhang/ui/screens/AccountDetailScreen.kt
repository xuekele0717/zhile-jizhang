package com.zhile.jizhang.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material3.HorizontalDivider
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
import com.zhile.jizhang.data.Account
import com.zhile.jizhang.data.AccountStatus
import com.zhile.jizhang.data.LedgerStore
import com.zhile.jizhang.data.OpCostType
import com.zhile.jizhang.data.OperatingCost
import com.zhile.jizhang.data.ProjectStatus
import com.zhile.jizhang.data.calcAccount
import com.zhile.jizhang.data.calcProject
import com.zhile.jizhang.data.centsToPlain
import com.zhile.jizhang.data.currentMonth
import com.zhile.jizhang.data.fmtMoney
import com.zhile.jizhang.data.monthOf
import com.zhile.jizhang.data.newId
import com.zhile.jizhang.data.nowStamp
import com.zhile.jizhang.data.opCostAmount
import com.zhile.jizhang.data.parseYuanToCents
import com.zhile.jizhang.data.today
import com.zhile.jizhang.data.validDate
import com.zhile.jizhang.ui.theme.Amber
import com.zhile.jizhang.ui.theme.AmberSoft
import com.zhile.jizhang.ui.theme.CardBg
import com.zhile.jizhang.ui.theme.ConfirmDialog
import com.zhile.jizhang.ui.theme.DangerButton
import com.zhile.jizhang.ui.theme.DividerLine
import com.zhile.jizhang.ui.theme.EmptyState
import com.zhile.jizhang.ui.theme.Green
import com.zhile.jizhang.ui.theme.GreenSoft
import com.zhile.jizhang.ui.theme.HyperGroup
import com.zhile.jizhang.ui.theme.HyperIconButton
import com.zhile.jizhang.ui.theme.HyperRow
import com.zhile.jizhang.ui.theme.HyperSectionTitle
import com.zhile.jizhang.ui.theme.HyperTopBar
import com.zhile.jizhang.ui.theme.LinkText
import com.zhile.jizhang.ui.theme.MetricCell
import com.zhile.jizhang.ui.theme.Primary
import com.zhile.jizhang.ui.theme.PrimaryButton
import com.zhile.jizhang.ui.theme.PrimarySoft
import com.zhile.jizhang.ui.theme.QuickSheet
import com.zhile.jizhang.ui.theme.Red
import com.zhile.jizhang.ui.theme.RedSoft
import com.zhile.jizhang.ui.theme.SecondaryButton
import com.zhile.jizhang.ui.theme.Segmented
import com.zhile.jizhang.ui.theme.SoftBg
import com.zhile.jizhang.ui.theme.StatusChip
import com.zhile.jizhang.ui.theme.TextPrimary
import com.zhile.jizhang.ui.theme.TextSecondary
import com.zhile.jizhang.ui.theme.TextTertiary
import com.zhile.jizhang.ui.theme.ZhileDateField
import com.zhile.jizhang.ui.theme.ZhileField

@Composable
fun AccountDetailScreen(
    accountId: String,
    onBack: () -> Unit,
    onEditAccount: () -> Unit,
    onOpenProject: (String) -> Unit,
    onAddProject: () -> Unit,
    onOpenOrder: (String) -> Unit,
) {
    val account = LedgerStore.accountById(accountId)
    if (account == null) {
        Column(Modifier.fillMaxSize()) {
            HyperTopBar("账号", onBack = onBack)
            EmptyState(
                Icons.Outlined.ManageAccounts,
                "账号不存在",
                "可能已被删除",
                actionText = "返回",
                onAction = onBack,
            )
        }
        return
    }

    val projects = LedgerStore.projectsOfAccount(account.id).filter { it.deletedAt.isBlank() }
    val orders = LedgerStore.activeOrders()
    val costs = LedgerStore.costs
    val payments = LedgerStore.payments
    val commissions = LedgerStore.commissions
    val refunds = LedgerStore.refunds
    val opCosts = LedgerStore.opCostsOf(account.id)
    val calc = calcAccount(account, projects, orders, costs, payments, commissions, refunds, opCosts)
    val sortedCosts = opCosts.sortedWith(
        compareByDescending<OperatingCost> { it.date }.thenByDescending { it.createdAt }
    )
    val month = currentMonth()
    val todayDate = today()

    var sheetType by remember { mutableStateOf<String?>(null) }
    var editingCost by remember { mutableStateOf<OperatingCost?>(null) }
    var deletingCost by remember { mutableStateOf<OperatingCost?>(null) }
    var filterType by remember { mutableStateOf<String?>(null) }
    var filterRange by remember { mutableStateOf("") }
    var pendingStatus by remember { mutableStateOf<String?>(null) }

    val filteredCosts = sortedCosts.filter { c ->
        (filterType == null || c.type == filterType) &&
            when (filterRange) {
                "today" -> c.date == todayDate
                "month" -> monthOf(c.date) == month
                else -> true
            }
    }
    val filterLabel = buildString {
        if (filterRange == "today") append("今日")
        if (filterRange == "month") append("本月")
        filterType?.let { append(OpCostType.label(it)) }
    }.ifBlank { "全部" }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 28.dp),
    ) {
        HyperTopBar(
            account.name,
            subtitle = "${account.code} · ${AccountStatus.label(account.status)}",
            onBack = onBack,
            actions = {
                HyperIconButton(
                    Icons.Outlined.Edit,
                    "编辑账号",
                    { onEditAccount },
                    background = SoftBg,
                )
            },
        )

        // 本月经营利润
        HyperSectionTitle("本月经营利润")
        HyperGroup(Modifier.padding(horizontal = 16.dp)) {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        fmtMoney(calc.monthBusinessProfitCents),
                        color = signedColor(calc.monthBusinessProfitCents),
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    StatusChip(
                        AccountStatus.label(account.status),
                        fg = accountStatusFg(account.status),
                        bg = accountStatusBg(account.status),
                    )
                }
                Text(
                    "本月订单利润 − 本月运营成本",
                    color = TextTertiary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(thickness = 0.7.dp, color = DividerLine)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth()) {
                    MetricCell("本月订单利润", fmtMoney(calc.monthOrderProfitCents), Modifier.weight(1f))
                    MetricCell("本月运营成本", fmtMoney(calc.monthOpCostCents), Modifier.weight(1f))
                }
                Text(
                    "累计经营利润 ${fmtMoney(calc.businessProfitCents)} · 累计运营成本 ${fmtMoney(calc.totalOpCostCents)}",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }

        // 快捷记运营成本
        HyperSectionTitle("运营成本")
        HyperGroup(Modifier.padding(horizontal = 16.dp)) {
            Row(
                Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CostAddTile("+ 补单", "次数 × 单价", Modifier.weight(1f)) { sheetType = OpCostType.REPOST }
                CostAddTile("+ 推广", "记推广金额", Modifier.weight(1f)) { sheetType = OpCostType.PROMO }
                CostAddTile("+ 其他费用", "名称 + 金额", Modifier.weight(1f)) { sheetType = OpCostType.OTHER }
            }
            HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp), thickness = 0.7.dp, color = DividerLine)
            Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                MetricCell(
                    "今日运营成本",
                    fmtMoney(calc.todayOpCostCents),
                    Modifier.weight(1f),
                    onClick = { filterType = null; filterRange = "today" },
                )
                MetricCell(
                    "本月运营成本",
                    fmtMoney(calc.monthOpCostCents),
                    Modifier.weight(1f),
                    onClick = { filterType = null; filterRange = "month" },
                )
                MetricCell(
                    "累计运营成本",
                    fmtMoney(calc.totalOpCostCents),
                    Modifier.weight(1f),
                    onClick = { filterType = null; filterRange = "" },
                )
            }
            HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp), thickness = 0.7.dp, color = DividerLine)
            HyperRow(
                "本月补单费用",
                value = fmtMoney(calc.monthRepostCents),
                subtitle = "补单 × 次数",
                onClick = { filterType = OpCostType.REPOST; filterRange = "month" },
                showDivider = true,
            )
            HyperRow(
                "本月推广费用",
                value = fmtMoney(calc.monthPromoCents),
                onClick = { filterType = OpCostType.PROMO; filterRange = "month" },
                showDivider = true,
            )
            HyperRow(
                "本月其他费用",
                value = fmtMoney(calc.monthOtherCents),
                onClick = { filterType = OpCostType.OTHER; filterRange = "month" },
                showDivider = true,
            )
            HyperRow(
                "待支付运营成本",
                subtitle = "${calc.opCostUnpaidCount} 笔 · 已计入利润，付清前不算现金支出",
                value = fmtMoney(calc.opCostUnpaidCents),
                valueColor = if (calc.opCostUnpaidCents > 0) Amber else TextSecondary,
            )
        }

        // 成本明细
        HyperSectionTitle(
            "成本明细",
            actionText = if (filterType != null || filterRange.isNotEmpty()) "查看全部" else "默认补单 ${fmtMoney(account.defaultRepostPriceCents)}/次",
            onAction = if (filterType != null || filterRange.isNotEmpty()) ({ filterType = null; filterRange = "" }) else null,
        )
        HyperGroup(Modifier.padding(horizontal = 16.dp)) {
            if (filteredCosts.isEmpty()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        if (sortedCosts.isEmpty()) "暂无运营成本记录" else "「$filterLabel」下暂无记录",
                        color = TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        if (sortedCosts.isEmpty()) "点上方补单 / 推广 / 其他费用快速记一笔" else "可以点上方数字切换筛选",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            } else {
                if (filterType != null || filterRange.isNotEmpty()) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 8.dp, top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("筛选：$filterLabel · ${filteredCosts.size} 笔", color = TextSecondary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        LinkText("清除", { filterType = null; filterRange = "" })
                    }
                }
                filteredCosts.forEachIndexed { index, c ->
                    CostRow(c) { editingCost = c }
                    if (index < filteredCosts.lastIndex) {
                        HorizontalDivider(modifier = Modifier.padding(start = 16.dp), thickness = 0.7.dp, color = DividerLine)
                    }
                }
            }
        }

        // 关联项目
        HyperSectionTitle("关联项目", actionText = "新建项目", onAction = onAddProject)
        if (projects.isEmpty()) {
            HyperGroup(Modifier.padding(horizontal = 16.dp)) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("这个账号下还没有项目", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text("一个项目归属于一个账号，订单挂在项目下面", color = TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
                    PrimaryButton("新建项目", onAddProject, compact = true)
                }
            }
        } else {
            HyperGroup(Modifier.padding(horizontal = 16.dp)) {
                projects.forEachIndexed { index, p ->
                    val calcP = calcProject(
                        p,
                        orders.filter { it.projectId == p.id },
                        costs, payments, commissions, refunds,
                    )
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onOpenProject(p.id) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                p.name,
                                color = TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            StatusChip(ProjectStatus.label(p.status), fg = TextSecondary, bg = SoftBg)
                        }
                        Text(
                            "${p.code.ifBlank { "未编号" }} · 订单 ${calcP.orderCount} 笔 · 合同 ${fmtMoney(calcP.contractTotalCents)}",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(top = 3.dp),
                        )
                        Text(
                            "预计利润 ${fmtMoney(calcP.estimatedProfitCents)} · 已结清利润 ${fmtMoney(calcP.settledProfitCents)}",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    if (index < projects.lastIndex) {
                        HorizontalDivider(modifier = Modifier.padding(start = 16.dp), thickness = 0.7.dp, color = DividerLine)
                    }
                }
            }
        }

        // 账号资料
        HyperSectionTitle("账号资料")
        HyperGroup(Modifier.padding(horizontal = 16.dp)) {
            HyperRow("编号", value = account.code.ifBlank { "未编号" })
            HyperRow("启动日期", value = account.startDate.ifBlank { "未填写" }, showDivider = true)
            HyperRow("默认补单单价", value = "${fmtMoney(account.defaultRepostPriceCents)}/次", showDivider = true)
            if (account.note.isNotBlank()) HyperRow("备注", subtitle = account.note, showDivider = true)
            Row(
                Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (account.status) {
                    AccountStatus.ACTIVE -> {
                        SecondaryButton("暂停账号", { pendingStatus = AccountStatus.PAUSED }, Modifier.weight(1f))
                        DangerButton("停用账号", { pendingStatus = AccountStatus.DISABLED }, Modifier.weight(1f), compact = false)
                    }
                    AccountStatus.PAUSED -> {
                        PrimaryButton("恢复运营", { pendingStatus = AccountStatus.ACTIVE }, Modifier.weight(1f))
                        DangerButton("停用账号", { pendingStatus = AccountStatus.DISABLED }, Modifier.weight(1f), compact = false)
                    }
                    else -> {
                        PrimaryButton("重新启用", { pendingStatus = AccountStatus.ACTIVE }, Modifier.weight(1f))
                    }
                }
            }
            if (orders.isNotEmpty()) {
                Text("最近订单", color = TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(start = 16.dp, top = 6.dp, bottom = 4.dp))
                val myOrderIds = projects.map { it.id }.toSet()
                val recent = orders.filter { it.projectId in myOrderIds }
                    .sortedByDescending { it.updatedAt.ifBlank { it.createdAt } }
                    .take(3)
                recent.forEachIndexed { index, o ->
                    HyperRow(
                        o.name,
                        subtitle = o.id,
                        value = fmtMoney(o.contractCents),
                        onClick = { onOpenOrder(o.id) },
                        showDivider = index < recent.lastIndex,
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    // 各类弹层
    sheetType?.let { t ->
        CostEntrySheet(account, null, t, onDismiss = { sheetType = null })
    }
    editingCost?.let { existing ->
        CostEntrySheet(
            account, existing, existing.type,
            onDismiss = { editingCost = null },
            onDelete = { c -> deletingCost = c; editingCost = null },
        )
    }
    deletingCost?.let { c ->
        ConfirmDialog(
            title = "删除这笔${OpCostType.label(c.type)}？",
            message = "${c.date} · ${fmtMoney(opCostAmount(c))}。删除后不再计入运营成本统计。",
            onDismiss = { deletingCost = null },
            onConfirm = {
                LedgerStore.softDeleteOpCost(c.id)
                deletingCost = null
            },
        )
    }
    pendingStatus?.let { target ->
        ConfirmDialog(
            title = when (target) {
                AccountStatus.PAUSED -> "暂停该账号？"
                AccountStatus.DISABLED -> "停用该账号？"
                else -> "恢复运营？"
            },
            message = when (target) {
                AccountStatus.PAUSED -> "暂停后账号仍保留项目和订单数据，可随时恢复。"
                AccountStatus.DISABLED -> "停用后该账号不再计入整体经营统计，历史数据会保留。"
                else -> "恢复后该账号重新计入经营统计。"
            },
            onDismiss = { pendingStatus = null },
            onConfirm = {
                LedgerStore.updateAccount(account.copy(status = target, updatedAt = nowStamp()))
                pendingStatus = null
            },
            confirmText = when (target) {
                AccountStatus.PAUSED -> "暂停"
                AccountStatus.DISABLED -> "停用"
                else -> "恢复"
            },
            danger = target == AccountStatus.DISABLED,
        )
    }
}

@Composable
private fun CostAddTile(title: String, subtitle: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(PrimarySoft)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 11.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, color = Primary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text(subtitle, color = TextSecondary, fontSize = 10.5.sp, modifier = Modifier.padding(top = 3.dp))
    }
}

@Composable
private fun CostRow(c: OperatingCost, onClick: () -> Unit) {
    val title = when (c.type) {
        OpCostType.REPOST -> "补单 × ${c.count}"
        OpCostType.PROMO -> if (c.channel.isBlank()) "推广费用" else "推广 · ${c.channel}"
        else -> c.name.ifBlank { "其他费用" }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${c.date} · ${OpCostType.label(c.type)}" + if (c.type == OpCostType.REPOST) " · ${c.count} 次 × ${fmtMoney(c.unitPriceCents)}" else "",
                color = TextSecondary,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 3.dp),
            )
            if (c.note.isNotBlank()) {
                Text(c.note, color = TextTertiary, fontSize = 11.5.sp, modifier = Modifier.padding(top = 2.dp))
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(fmtMoney(opCostAmount(c)), color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            StatusChip(
                if (c.paid) "已支付" else "待支付",
                fg = if (c.paid) TextSecondary else Amber,
                bg = if (c.paid) SoftBg else AmberSoft,
            )
        }
    }
}

@Composable
private fun CostEntrySheet(
    account: Account,
    existing: OperatingCost?,
    type: String,
    onDismiss: () -> Unit,
    onDelete: (OperatingCost) -> Unit = {},
) {
    val isEdit = existing != null
    var date by remember(existing) { mutableStateOf(existing?.date?.ifBlank { today() } ?: today()) }
    var countText by remember(existing) {
        mutableStateOf(existing?.takeIf { it.type == OpCostType.REPOST && it.count > 0 }?.count?.toString() ?: "")
    }
    var amountText by remember(existing) {
        mutableStateOf(
            if (existing == null || existing.type == OpCostType.REPOST) "" else centsToPlain(existing.amountCents)
        )
    }
    var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
    var channel by remember(existing) { mutableStateOf(existing?.channel ?: "") }
    var note by remember(existing) { mutableStateOf(existing?.note ?: "") }
    var paid by remember(existing) { mutableStateOf(existing?.paid ?: true) }
    var confirmDelete by remember { mutableStateOf(false) }

    val unit = existing?.takeIf { it.type == OpCostType.REPOST }?.unitPriceCents ?: account.defaultRepostPriceCents
    val count = countText.trim().toIntOrNull() ?: 0
    val amountCents = when (type) {
        OpCostType.REPOST -> unit * count
        else -> parseYuanToCents(amountText) ?: 0L
    }
    val valid = validDate(date) && when (type) {
        OpCostType.REPOST -> count > 0
        OpCostType.PROMO -> (parseYuanToCents(amountText) ?: 0L) > 0
        else -> name.isNotBlank() && (parseYuanToCents(amountText) ?: 0L) > 0
    }

    QuickSheet(
        onDismiss = onDismiss,
        title = if (isEdit) "编辑${OpCostType.label(type)}" else when (type) {
            OpCostType.REPOST -> "记一笔补单"
            OpCostType.PROMO -> "记一笔推广"
            else -> "记一笔其他费用"
        },
        confirmText = if (isEdit) "保存修改" else "保存",
        confirmEnabled = valid,
        onConfirm = {
            val d = date.ifBlank { today() }
            if (isEdit && existing != null) {
                LedgerStore.updateOpCost(
                    existing.copy(
                        date = d,
                        count = if (type == OpCostType.REPOST) count else 0,
                        unitPriceCents = if (type == OpCostType.REPOST) unit else 0L,
                        amountCents = amountCents,
                        name = name.trim(),
                        channel = if (type == OpCostType.PROMO) channel.trim() else "",
                        note = note.trim(),
                        paid = paid,
                    )
                )
            } else {
                LedgerStore.addOpCost(
                    OperatingCost(
                        id = newId(),
                        accountId = account.id,
                        type = type,
                        date = d,
                        count = if (type == OpCostType.REPOST) count else 0,
                        unitPriceCents = if (type == OpCostType.REPOST) unit else 0L,
                        amountCents = amountCents,
                        name = name.trim(),
                        channel = if (type == OpCostType.PROMO) channel.trim() else "",
                        note = note.trim(),
                        paid = paid,
                        createdAt = nowStamp(),
                    )
                )
            }
            onDismiss()
        },
    ) {
        if (type == OpCostType.REPOST) {
            ZhileField(
                countText,
                { v -> countText = v.filter { it.isDigit() }.take(4) },
                "补单次数",
                placeholder = "输入实际补单次数",
                keyboardType = KeyboardType.Number,
            )
            QuickSummary("补单单价（账号默认）", "${fmtMoney(unit)} / 次")
            QuickSummary("自动计算金额", fmtMoney(unit * count), emphasize = true)
        } else {
            if (type == OpCostType.OTHER) {
                ZhileField(name, { name = it }, "费用名称", placeholder = "如：软件工具、设备采购")
            }
            ZhileField(
                amountText,
                { v -> amountText = v.filter { ch -> ch.isDigit() || ch == '.' } },
                "金额（元）",
                placeholder = "0.00",
                keyboardType = KeyboardType.Decimal,
                trailing = "元",
            )
            if (type == OpCostType.PROMO) {
                ZhileField(channel, { channel = it }, "推广渠道（选填）", placeholder = "如：小红书、抖音")
            }
        }
        ZhileDateField("日期", date, { date = it })
        Segmented(listOf("已支付", "待支付"), if (paid) 0 else 1, { paid = it == 0 })
        Text(
            if (paid) "已支付：计入实际现金支出" else "待支付：计入运营成本，付清前不算现金支出",
            color = TextTertiary,
            fontSize = 11.5.sp,
        )
        ZhileField(note, { note = it }, "备注（选填）", singleLine = false, minLines = 2)
        if (isEdit && existing != null) {
            Spacer(Modifier.height(4.dp))
            DangerButton("删除这笔费用", { confirmDelete = true }, Modifier.fillMaxWidth())
        }
    }

    if (confirmDelete && existing != null) {
        ConfirmDialog(
            title = "删除这笔${OpCostType.label(type)}？",
            message = "${existing.date} · ${fmtMoney(opCostAmount(existing))}。删除后不再计入运营成本统计。",
            onDismiss = { confirmDelete = false },
            onConfirm = {
                confirmDelete = false
                onDelete(existing)
            },
        )
    }
}

@Composable
private fun QuickSummary(label: String, value: String, emphasize: Boolean = false) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SoftBg)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = TextSecondary, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
        Text(
            value,
            color = if (emphasize) Primary else TextPrimary,
            fontSize = if (emphasize) 17.sp else 14.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun signedColor(v: Long): Color = when {
    v > 0 -> Green
    v < 0 -> Red
    else -> TextPrimary
}

@Composable
private fun accountStatusFg(status: String): Color = when (status) {
    AccountStatus.ACTIVE -> Green
    AccountStatus.PAUSED -> Amber
    else -> TextSecondary
}

@Composable
private fun accountStatusBg(status: String): Color = when (status) {
    AccountStatus.ACTIVE -> GreenSoft
    AccountStatus.PAUSED -> AmberSoft
    else -> SoftBg
}
