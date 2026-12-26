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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhile.jizhang.data.Biz
import com.zhile.jizhang.data.CommissionPayment
import com.zhile.jizhang.data.LedgerStore
import com.zhile.jizhang.data.OrderCalc
import com.zhile.jizhang.data.calcAccount
import com.zhile.jizhang.data.calcGlobal
import com.zhile.jizhang.data.calcOrder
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
    val lastMonth = calcGlobal(projects, orders, costs, payments, commissions, accounts, opCosts, refunds, previousMonth())
    val monthDelta = calc.monthBusinessProfitCents - lastMonth.monthBusinessProfitCents
    val hasLastMonth = lastMonth.monthOrderIncomeCents > 0L || lastMonth.monthOperatingCostCents > 0L || lastMonth.monthOrderProfitCents != 0L

    // 近 6 个月真实经营净利序列（驱动主卡收益曲线）
    val monthKeys = recentMonths(6)
    val trendValues = monthKeys.map { m ->
        calcGlobal(projects, orders, costs, payments, commissions, accounts, opCosts, refunds, m).monthBusinessProfitCents
    }

    val accountCalcs = accounts.map { a ->
        a to calcAccount(a, projects, orders, costs, payments, commissions, refunds, opCosts)
    }
    val sortedAccounts = accountCalcs
        .sortedByDescending { it.second.businessProfitCents }
        .take(3)
    val recent = orders
        .sortedByDescending { it.updatedAt.ifBlank { it.createdAt } }
        .take(4)

    val hasData = projects.isNotEmpty() || orders.isNotEmpty()
    val totalExpense = calc.expectedCostCents + calc.commissionPaidCents + calc.operatingCostCents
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
        HomeHeader(onAvatarClick = { onGoTab(4) }, onAddClick = onAddProject)

        HomeProfitHero(
            profitCents = calc.monthBusinessProfitCents,
            monthDelta = monthDelta,
            hasLastMonth = hasLastMonth,
            hasData = hasData,
            trendValues = trendValues,
            trendLabels = monthKeys.map { "${it.substring(5).toInt()}月" },
        )

        if (LedgerStore.hasOrphanData()) {
            Spacer(Modifier.height(12.dp))
            CardA(
                modifier = Modifier.padding(horizontal = 16.dp),
                padding = 14.dp,
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "项目和订单还在，但有效账号不见了。到「我的」里点「修复账号数据」即可找回。",
                        color = TextSecondary,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    TodoChip(text = "去修复", tone = TodoTone.Lavender, onClick = { onGoTab(4) })
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // 方案 A：两格收支结果 + 回款占比细条 + 待办胶囊
        FinanceSplitCard(
            incomeLabel = "本月收入",
            incomeText = fmtMoney(calc.monthOrderIncomeCents),
            expenseLabel = "总支出",
            expenseText = fmtMoney(totalExpense),
            barRatio = barRatio,
            barLeftText = if (calc.contractTotalCents > 0L) "已回款 ${fmtMoney(calc.receivedCents)}" else "已结清利润 ${fmtMoney(incomeTotal)}",
            barRightText = barRatio?.let { "回款占比 ${(it * 100).roundToInt()}%" } ?: "暂无回款数据",
            onIncomeClick = { onOpenOrdersFilter(0) },
            onExpenseClick = { onOpenOrdersFilter(0) },
            chips = {
                TodoChip(
                    text = if (calc.commissionOwedCents > 0L) "待付佣金 ${fmtMoney(calc.commissionOwedCents)}" else "佣金已结清",
                    tone = if (calc.commissionOwedCents > 0L) TodoTone.Amber else TodoTone.Lavender,
                    onClick = { onOpenOrdersFilter(5) },
                )
                TodoChip(
                    text = "待交付 ${calc.todoDeliver} 笔",
                    tone = if (calc.todoDeliver > 0) TodoTone.Blue else TodoTone.Lavender,
                    onClick = { onOpenOrdersFilter(2) },
                )
            },
        )

        Spacer(Modifier.height(4.dp))

        // 我的店铺
        SectionHeaderA(
            icon = Icons.Outlined.Folder,
            title = "我的店铺",
            action = "查看全部",
            onAction = { onGoTab(3) },
        )
        CardA(
            modifier = Modifier.padding(horizontal = 16.dp),
            backgroundColor = ListTintBg,
        ) {
            if (sortedAccounts.isEmpty()) {
                EmptyRow(
                    text = "还没有绑定闲鱼店铺账号",
                    actionText = "新建账号",
                    onClick = { onGoTab(3) },
                )
            } else {
                sortedAccounts.forEachIndexed { index, (account, ac) ->
                    val ratio = if (ac.contractTotalCents > 0L) {
                        (ac.receivedCents.toFloat() / ac.contractTotalCents).coerceIn(0f, 1f)
                    } else null
                    EntityRowA(
                        shortLabel = account.name.ifBlank { "店铺" },
                        title = account.name.ifBlank { "未命名店铺" },
                        tag = null,
                        valueText = fmtMoney(ac.businessProfitCents),
                        valueColor = profitInk(ac.businessProfitCents),
                        metaLeft = "${ac.orderCount} 笔订单 · 已结清 ${fmtMoney(ac.settledProfitCents)}",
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
                    text = if (projects.isEmpty()) "先创建项目和运营账号" else "新建第一笔订单",
                    actionText = if (projects.isEmpty()) "去项目页" else "新建订单",
                    onClick = { onGoTab(if (projects.isEmpty()) 1 else 2) },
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
            Text("项目管理", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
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
                .clip(CircleShape)
                .background(PrimarySoft)
                .clickable(onClick = onAvatarClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Person, contentDescription = "我的", tint = Primary, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Primary)
                .clickable(onClick = onAddClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "新建项目", tint = Color.White, modifier = Modifier.size(22.dp))
        }
    }
}

/** Mercury 深藏青金融主卡 + 真实近 6 个月经营净利曲线 */
@Composable
private fun HomeProfitHero(
    profitCents: Long,
    monthDelta: Long,
    hasLastMonth: Boolean,
    hasData: Boolean,
    trendValues: List<Long>,
    trendLabels: List<String>,
) {
    DarkHeroCard(modifier = Modifier.padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(
                    "本月经营净利",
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
                val deltaText = when {
                    !hasData || !hasLastMonth -> "较上月 ——"
                    monthDelta > 0 -> "较上月 +${fmtMoney(monthDelta)}"
                    monthDelta < 0 -> "较上月 -${fmtMoney(-monthDelta)}"
                    else -> "较上月 持平"
                }
                val deltaColor = when {
                    !hasData || !hasLastMonth || monthDelta == 0L -> Color.White.copy(alpha = 0.72f)
                    monthDelta > 0 -> Color(0xFF6EE7B7)
                    else -> Color(0xFFFDA4AF)
                }
                Text(
                    deltaText,
                    color = deltaColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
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
private fun HomeOrderCardA(
    order: com.zhile.jizhang.data.Order,
    calc: OrderCalc,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
    onMarkCommissionPaid: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val unpaid = calc.commission.unpaidCents > 0L
    val needPayCommission = calc.active && unpaid && order.bizStatus == Biz.DELIVERED
    val canPayCommission = calc.active && unpaid && calc.commission.paidCents > 0L

    val statusText: String
    val statusFg: Color
    val statusBg: Color
    when {
        order.bizStatus == Biz.DELIVERED && unpaid -> {
            statusText = "待付佣金"; statusFg = Primary; statusBg = PrimarySoft
        }
        order.bizStatus == Biz.COMPLETED || calc.countedSettled -> {
            statusText = "已收货"; statusFg = Green; statusBg = GreenSoft
        }
        order.bizStatus == Biz.TO_DELIVER -> {
            statusText = "待交付"; statusFg = Amber; statusBg = AmberSoft
        }
        order.bizStatus == Biz.DELIVERED -> {
            statusText = "已交付"; statusFg = Primary; statusBg = PrimarySoft
        }
        order.bizStatus == Biz.CANCELLED -> {
            statusText = "已取消"; statusFg = TextSecondary; statusBg = SoftBg
        }
        else -> {
            statusText = Biz.label(order.bizStatus); statusFg = TextSecondary; statusBg = SoftBg
        }
    }
    val profit = if (!calc.active) 0L else if (calc.countedSettled) calc.settledProfitCents else calc.estimatedProfitCents
    val profitLabel = if (!calc.active) "不计入利润" else if (calc.countedSettled) "已结清利润" else "预计利润"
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
        costLine = "合同 ${fmtMoney(order.contractCents)} · 成本 ${fmtMoney(cost)} · 佣 ${fmtMoney(commissionDue)}",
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
