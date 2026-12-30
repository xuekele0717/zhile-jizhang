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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhile.jizhang.data.AccountStatus
import com.zhile.jizhang.data.Biz
import com.zhile.jizhang.data.CommissionPayment
import com.zhile.jizhang.data.LedgerStore
import com.zhile.jizhang.data.OrderCalc
import com.zhile.jizhang.data.calcAccount
import com.zhile.jizhang.data.calcGlobal
import com.zhile.jizhang.data.calcOrder
import com.zhile.jizhang.data.currentMonth
import com.zhile.jizhang.data.fmtMoney
import com.zhile.jizhang.data.nowStamp
import com.zhile.jizhang.data.today
import com.zhile.jizhang.ui.theme.Amber
import com.zhile.jizhang.ui.theme.AmberSoft
import com.zhile.jizhang.ui.theme.CardA
import com.zhile.jizhang.ui.theme.DarkHeroCard
import com.zhile.jizhang.ui.theme.EntityRowA
import com.zhile.jizhang.ui.theme.FinanceSplitCard
import com.zhile.jizhang.ui.theme.Green
import com.zhile.jizhang.ui.theme.GreenSoft
import com.zhile.jizhang.ui.theme.ListTintBg
import com.zhile.jizhang.ui.theme.OrderCardA
import com.zhile.jizhang.ui.theme.Primary
import com.zhile.jizhang.ui.theme.PrimarySoft
import com.zhile.jizhang.ui.theme.Red
import com.zhile.jizhang.ui.theme.RevenueSparkline
import com.zhile.jizhang.ui.theme.SectionHeaderA
import com.zhile.jizhang.ui.theme.SoftBg
import com.zhile.jizhang.ui.theme.TextPrimary
import com.zhile.jizhang.ui.theme.TextSecondary
import com.zhile.jizhang.ui.theme.TodoChip
import com.zhile.jizhang.ui.theme.TodoTone
import com.zhile.jizhang.ui.theme.profitInk
import com.zhile.jizhang.ui.theme.shortOrderCode
import java.util.Calendar
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    onOpenOrder: (String) -> Unit,
    onGoTab: (Int) -> Unit,
    onOpenOrdersFilter: (Int) -> Unit = {},
    onOpenAccount: (String) -> Unit = {},
    onAddProject: () -> Unit = {},
) {
    val accounts = LedgerStore.activeAccounts()
    val projects = LedgerStore.activeProjects()
    val orders = LedgerStore.activeOrders()
    val costs = LedgerStore.costs
    val payments = LedgerStore.payments
    val commissions = LedgerStore.commissions
    val refunds = LedgerStore.refunds
    val opCosts = LedgerStore.opCosts

    val calc = calcGlobal(projects, orders, costs, payments, commissions, accounts, opCosts, refunds)
    val curMonth = currentMonth()
    var selMonth by rememberSaveable { mutableStateOf(curMonth) }
    var viewAll by rememberSaveable { mutableStateOf(false) }
    var monthMenuOpen by remember { mutableStateOf(false) }
    val selCalc = if (viewAll || selMonth == curMonth) calc else calcGlobal(projects, orders, costs, payments, commissions, accounts, opCosts, refunds, selMonth)
    val heroTitle = when {
        viewAll -> "总净利"
        selMonth == curMonth -> "本月净利"
        else -> "${selMonth.substring(5).toInt()}月净利"
    }
    val heroPaidProfit = if (viewAll) calc.settledProfitCents else selCalc.monthOrderProfitCents
    val heroOpCost = if (viewAll) calc.operatingCostCents else selCalc.monthOperatingCostCents
    val heroProfit = heroPaidProfit - heroOpCost
    val heroPaidProfitLabel = when {
        viewAll -> "累计利润"
        selMonth == curMonth -> "本月利润"
        else -> "${selMonth.substring(5).toInt()}月利润"
    }
    val heroReceivableLabel = when {
        viewAll -> "累计待收货款"
        selMonth == curMonth -> "本月待收货款"
        else -> "${selMonth.substring(5).toInt()}月待收货款"
    }
    val heroSubtitle = "$heroPaidProfitLabel ${fmtMoney(heroPaidProfit)} − 运营 ${fmtMoney(heroOpCost)}"
    val heroEstProfit = if (viewAll) {
        orders.sumOf { calcOrder(it, costs, payments, commissions, refunds).estimatedProfitCents } - calc.operatingCostCents
    } else {
        selCalc.monthTotalProfitCents - selCalc.monthOperatingCostCents
    }
    val lastMonth = calcGlobal(projects, orders, costs, payments, commissions, accounts, opCosts, refunds, previousMonth())
    val monthDelta = calc.monthBusinessProfitCents - lastMonth.monthBusinessProfitCents
    val hasLastMonth = lastMonth.monthOrderIncomeCents > 0L || lastMonth.monthOperatingCostCents > 0L || lastMonth.monthOrderProfitCents != 0L

    // 近 6 个月真实经营净利序列（驱动主卡收益曲线）
    val monthKeys = recentMonths(6)
    val trendValues = monthKeys.map { m ->
        calcGlobal(projects, orders, costs, payments, commissions, accounts, opCosts, refunds, m).monthBusinessProfitCents
    }

    val accountCalcs = accounts.filter { it.status != AccountStatus.DISABLED }.map { a ->
        a to calcAccount(a, projects, orders, costs, payments, commissions, refunds, opCosts)
    }
    val sortedAccounts = if (LedgerStore.accountOrderIds.isNotEmpty()) {
        accountCalcs.take(3)
    } else {
        accountCalcs.sortedByDescending { it.second.businessProfitCents }.take(3)
    }
    val recent = orders
        .sortedByDescending { it.updatedAt.ifBlank { it.createdAt } }
        .take(4)

    val hasData = projects.isNotEmpty() || orders.isNotEmpty()
    val totalExpense = calc.monthOperatingCostCents
    val incomeTotal = calc.settledProfitCents.coerceAtLeast(0L)
    val barRatio: Float? = when {
        calc.contractTotalCents > 0L -> (calc.receivedCents.toFloat() / calc.contractTotalCents.toFloat()).coerceIn(0f, 1f)
        incomeTotal + totalExpense > 0L -> (incomeTotal.toFloat() / (incomeTotal + totalExpense).toFloat()).coerceIn(0f, 1f)
        else -> null
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 28.dp),
    ) {
        HomeHeader(onAvatarClick = { onGoTab(3) }, onAddClick = onAddProject)

        ProfitMonthBar(
            selMonth = if (viewAll) curMonth else selMonth,
            viewAll = viewAll,
            monthMenuOpen = monthMenuOpen,
            onMonthMenuToggle = { monthMenuOpen = it },
            onPrevMonth = {
                val base = if (viewAll) curMonth else selMonth
                selMonth = shiftMonth(base, -1)
                viewAll = false
            },
            onNextMonth = {
                val base = if (viewAll) curMonth else selMonth
                val next = shiftMonth(base, 1)
                if (next <= curMonth) {
                    selMonth = next
                    viewAll = false
                }
            },
            onSelectMonth = { m ->
                selMonth = m
                viewAll = false
                monthMenuOpen = false
            },
            onToggleAll = { viewAll = !viewAll },
        )
        HomeProfitHero(
            title = heroTitle,
            profitCents = heroProfit,
            subtitle = heroSubtitle,
            hasData = hasData,
            trendValues = trendValues,
            trendLabels = monthKeys.map { it.substring(5).toInt().toString() + "月" }.let { it.toMutableList().apply { this[lastIndex] = "本月" } },
        )

        if (LedgerStore.hasOrphanData()) {
            Spacer(Modifier.height(12.dp))
            CardA(
                modifier = Modifier.padding(horizontal = 16.dp),
                padding = 14.dp,
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "店铺和订单还在，但有效店铺不见了。到「我的」里点「修复账号数据」即可找回。",
                        color = TextSecondary,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    TodoChip(text = "去修复", tone = TodoTone.Lavender, onClick = { onGoTab(3) })
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // 方案 A：两格收支结果 + 回款占比细条 + 待办胶囊
        FinanceSplitCard(
            incomeLabel = if (viewAll) "预计利润" else "本月预计利润",
            incomeText = fmtMoney(heroEstProfit),
            expenseLabel = if (viewAll) "运营支出" else "本月运营支出",
            expenseText = fmtMoney(heroOpCost),
            barRatio = barRatio,
            barLeftText = "累计已回款 ${fmtMoney(calc.receivedCents)}",
            barRightText = barRatio?.let { "回款占比 ${(it * 100).roundToInt()}%" } ?: "暂无回款数据",
            onIncomeClick = { onOpenOrdersFilter(0) },
            onExpenseClick = { onOpenOrdersFilter(0) },
            footerStats = listOf(
                heroReceivableLabel to fmtMoney(if (viewAll) calc.receivableCents else selCalc.monthReceivableCents),
                heroPaidProfitLabel to fmtMoney(heroPaidProfit),
            ),
            chips = {
                TodoChip(
                    text = if (calc.commissionOwedCents > 0L) "待付佣金 ${fmtMoney(calc.commissionOwedCents)}" else "佣金已付清",
                    tone = if (calc.commissionOwedCents > 0L) TodoTone.Amber else TodoTone.Lavender,
                    onClick = { onOpenOrdersFilter(2) },
                )
                TodoChip(
                    text = "制作中 ${calc.todoDeliver} 笔",
                    tone = if (calc.todoDeliver > 0) TodoTone.Blue else TodoTone.Lavender,
                    onClick = { onOpenOrdersFilter(1) },
                )
            },
        )

        Spacer(Modifier.height(4.dp))

        // 我的店铺
        SectionHeaderA(
            icon = Icons.Outlined.Folder,
            title = "我的店铺",
            action = "查看全部",
            onAction = { onGoTab(2) },
        )
        CardA(
            modifier = Modifier.padding(horizontal = 16.dp),
            backgroundColor = ListTintBg,
        ) {
            if (sortedAccounts.isEmpty()) {
                EmptyRow(
                    text = "还没有绑定闲鱼店铺账号",
                    actionText = "新建账号",
                    onClick = { onGoTab(2) },
                )
            } else {
                sortedAccounts.forEachIndexed { index, (account, ac) ->
                    val ratio = if (ac.contractTotalCents > 0L) {
                        (ac.receivedCents.toFloat() / ac.contractTotalCents).coerceIn(0f, 1f)
                    } else null
                    EntityRowA(
                        shortLabel = account.name.ifBlank { "店铺" },
                        title = account.name.ifBlank { "未命名店铺" },
                        avatarText = account.avatarText,
                        avatarBgHex = account.avatarColor,
                        avatarImageB64 = account.avatarImage,
                        tag = null,
                        valueText = fmtMoney(ac.businessProfitCents),
                        valueColor = profitInk(ac.businessProfitCents),
                        metaLeft = "${ac.orderCount} 笔订单 · 已回款 ${fmtMoney(ac.settledProfitCents)}",
                        metaRight = ratio?.let { "回款 ${(it * 100).roundToInt()}%" } ?: "订单 ${ac.orderCount} 笔",
                        onClick = { onOpenAccount(account.id) },
                        showDivider = index < sortedAccounts.lastIndex,
                    )
                }
            }
        }

        // 近期订单
        SectionHeaderA(
            icon = Icons.Outlined.Assignment,
            title = "近期订单",
            action = "查看全部",
            onAction = { onOpenOrdersFilter(0) },
        )
        if (recent.isEmpty()) {
            CardA(modifier = Modifier.padding(horizontal = 16.dp)) {
                EmptyRow(
                    text = if (accounts.isEmpty()) "先创建一个店铺" else "新建第一笔订单",
                    actionText = if (accounts.isEmpty()) "去店铺页" else "新建订单",
                    onClick = { onGoTab(if (accounts.isEmpty()) 2 else 1) },
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                recent.forEach { order ->
                    val c = calcOrder(order, costs, payments, commissions, refunds)
                    HomeOrderCardA(
                        order = order,
                        calc = c,
                        modifier = Modifier.padding(horizontal = 16.dp),
                        onOpen = { onOpenOrder(order.id) },
                        onMarkCommissionPaid = {
                            LedgerStore.addCommission(
                                CommissionPayment(
                                    orderId = order.id,
                                    amountCents = c.commission.unpaidCents,
                                    payDate = today(),
                                    createdAt = nowStamp(),
                                )
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeHeader(onAvatarClick: () -> Unit, onAddClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 18.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("知乐记账", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
            Text(
                "经营有数 · 收支清晰",
                color = TextSecondary,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Box(
            Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Primary)
                .clickable(onClick = onAddClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "新建订单", tint = Color.White, modifier = Modifier.size(22.dp))
        }
    }
}

/** Mercury 深藏青金融主卡 + 真实近 6 个月经营净利曲线 */
@Composable
private fun HomeProfitHero(
    title: String,
    profitCents: Long,
    subtitle: String,
    hasData: Boolean,
    trendValues: List<Long>,
    trendLabels: List<String>,
) {
    DarkHeroCard(modifier = Modifier.padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    fmtMoney(profitCents),
                    color = Color.White,
                    fontSize = 30.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp),
                )
                Text(
                    subtitle,
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(104.dp)) {
                RevenueSparkline(
                    valuesCents = trendValues,
                    isPositiveOverall = profitCents >= 0L,
                    modifier = Modifier.size(width = 104.dp, height = 58.dp),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(trendLabels.firstOrNull().orEmpty(), color = Color.White.copy(alpha = 0.55f), fontSize = 10.sp)
                    Text("本月", color = Color.White.copy(alpha = 0.72f), fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
fun HomeOrderCardA(
    order: com.zhile.jizhang.data.Order,
    calc: OrderCalc,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
    onMarkCommissionPaid: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val unpaid = calc.commission.unpaidCents > 0L
    val needPayCommission = calc.active && order.bizStatus == Biz.COMPLETED && unpaid
    val canPayCommission = calc.active && order.bizStatus == Biz.COMPLETED && unpaid && calc.commission.paidCents > 0L

    val statusText: String
    val statusFg: Color
    val statusBg: Color
    when {
        order.bizStatus == Biz.COMPLETED && unpaid -> {
            statusText = "待付佣金"; statusFg = Primary; statusBg = PrimarySoft
        }
        order.bizStatus == Biz.COMPLETED -> {
            statusText = "已完成"; statusFg = Green; statusBg = GreenSoft
        }
        order.bizStatus == Biz.MAKING -> {
            statusText = "制作中"; statusFg = Primary; statusBg = PrimarySoft
        }
        order.bizStatus == Biz.CANCELLED -> {
            statusText = "已取消"; statusFg = TextSecondary; statusBg = SoftBg
        }
        else -> {
            statusText = Biz.label(order.bizStatus); statusFg = TextSecondary; statusBg = SoftBg
        }
    }
    val profit = if (!calc.active) 0L else if (calc.countedSettled) calc.settledProfitCents else calc.estimatedProfitCents
    val profitLabel = if (!calc.active) "不计入利润" else if (calc.countedSettled) "本月利润" else "预计利润"
    val cost = calc.cost.expectedCents
    val commissionDue = calc.commission.dueCents
    val dateShort = order.createdAt.take(10)
    val codeText = shortOrderCode(order.id)

    OrderCardA(
        title = order.name.ifBlank { "未命名订单" },
        statusText = statusText,
        statusFg = statusFg,
        statusBg = statusBg,
        subLine = listOf(codeText.ifBlank { dateShort }, dateShort).filter { it.isNotBlank() }.distinct().joinToString(" · "),
        costLine = "报价 ${fmtMoney(order.contractCents)} · 成本 ${fmtMoney(cost)} · 佣 ${fmtMoney(commissionDue)}",
        profitLabel = profitLabel,
        profitText = fmtMoney(profit),
        profitColor = if (!calc.active) TextSecondary else profitInk(profit),
        actionText = if (canPayCommission || needPayCommission) "结佣" else "详情 ›",
        actionFilled = needPayCommission && calc.commission.paidCents == 0L,
        onActionClick = if (canPayCommission || needPayCommission) onMarkCommissionPaid else null,
        onClick = onOpen,
        modifier = modifier,
        menu = {
            Box(
                Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable { menuOpen = true },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.MoreVert, contentDescription = "更多", tint = TextSecondary, modifier = Modifier.size(16.dp))
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text("查看详情", fontSize = 14.sp) },
                    onClick = { menuOpen = false; onOpen() },
                )
                if (canPayCommission || needPayCommission) {
                    DropdownMenuItem(
                        text = { Text("标记佣金已付", fontSize = 14.sp) },
                        onClick = { menuOpen = false; onMarkCommissionPaid() },
                    )
                }
            }
        },
    )
}

@Composable
private fun EmptyRow(text: String, actionText: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, color = TextSecondary, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        TodoChip(text = actionText, tone = TodoTone.Lavender, onClick = onClick)
    }
}

private fun previousMonth(): String = monthOffset(-1)

private fun recentMonths(count: Int): List<String> = (count - 1 downTo 0).map { monthOffset(-it) }

private fun monthOffset(offset: Int): String {
    val cal = Calendar.getInstance()
    cal.add(Calendar.MONTH, offset)
    return String.format("%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
}

@Composable
private fun ProfitMonthBar(
    selMonth: String,
    viewAll: Boolean,
    monthMenuOpen: Boolean,
    onMonthMenuToggle: (Boolean) -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectMonth: (String) -> Unit,
    onToggleAll: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.clip(RoundedCornerShape(20.dp)).background(SoftBg).padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(28.dp).clip(CircleShape).clickable(onClick = onPrevMonth),
                contentAlignment = Alignment.Center,
            ) { Text("‹", color = Primary, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
            Box {
                Text(
                    text = if (viewAll) "全部月份" else shiftMonthLabel(selMonth),
                    color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { onMonthMenuToggle(!monthMenuOpen) }.padding(horizontal = 8.dp, vertical = 4.dp),
                )
                DropdownMenu(expanded = monthMenuOpen, onDismissRequest = { onMonthMenuToggle(false) }) {
                    recentMonths(24).reversed().forEach { m ->
                        DropdownMenuItem(
                            text = { Text(shiftMonthLabel(m), fontSize = 13.sp) },
                            onClick = { onSelectMonth(m) },
                        )
                    }
                }
            }
            Box(
                Modifier.size(28.dp).clip(CircleShape).clickable(onClick = onNextMonth),
                contentAlignment = Alignment.Center,
            ) { Text("›", color = Primary, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
        }
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier.clip(RoundedCornerShape(20.dp)).background(if (viewAll) Primary else PrimarySoft)
                .clickable(onClick = onToggleAll).padding(horizontal = 14.dp, vertical = 6.dp),
        ) {
            Text(
                if (viewAll) "全部月份 ✓" else "看全部",
                color = if (viewAll) Color.White else Primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            )
        }
    }
}


private fun shiftMonth(ym: String, delta: Int): String {
    val parts = ym.split("-")
    val y = parts.getOrNull(0)?.toIntOrNull() ?: 2026
    val m = parts.getOrNull(1)?.toIntOrNull() ?: 1
    val cal = Calendar.getInstance()
    cal.clear()
    cal.set(y, m - 1, 1)
    cal.add(Calendar.MONTH, delta)
    return String.format("%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
}

private fun shiftMonthLabel(ym: String): String {
    val parts = ym.split("-")
    return if (parts.size == 2) "${parts[0]}年${parts[1].toInt()}月" else ym
}
