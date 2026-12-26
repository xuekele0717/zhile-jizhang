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
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhile.jizhang.data.AccountCalc
import com.zhile.jizhang.data.Biz
import com.zhile.jizhang.data.LedgerStore
import com.zhile.jizhang.data.Order
import com.zhile.jizhang.data.OrderCalc
import com.zhile.jizhang.data.ProjectCalc
import com.zhile.jizhang.data.calcAccount
import com.zhile.jizhang.data.calcGlobal
import com.zhile.jizhang.data.calcOrder
import com.zhile.jizhang.data.calcProject
import com.zhile.jizhang.data.fmtMoney
import com.zhile.jizhang.data.today
import com.zhile.jizhang.ui.theme.Amber
import com.zhile.jizhang.ui.theme.BizChip
import com.zhile.jizhang.ui.theme.CardBg
import com.zhile.jizhang.ui.theme.DividerLine
import com.zhile.jizhang.ui.theme.Green
import com.zhile.jizhang.ui.theme.HyperGroup
import com.zhile.jizhang.ui.theme.HyperIconButton
import com.zhile.jizhang.ui.theme.HyperSectionTitle
import com.zhile.jizhang.ui.theme.MetricCell
import com.zhile.jizhang.ui.theme.Primary
import com.zhile.jizhang.ui.theme.PrimaryButton
import com.zhile.jizhang.ui.theme.Red
import com.zhile.jizhang.ui.theme.TextPrimary
import com.zhile.jizhang.ui.theme.TextSecondary
import com.zhile.jizhang.ui.theme.TextTertiary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val HomeFilters = 8

@Composable
fun HomeScreen(
    onOpenOrder: (String) -> Unit,
    onOpenCashFlow: () -> Unit,
    onGoTab: (Int) -> Unit,
    onOpenOrdersFilter: (Int) -> Unit = {},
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
    val projectNames = projects.associate { it.id to it.name }
    val accountNames = accounts.associate { it.id to it.name }
    val projectAccount = projects.associate { it.id to it.accountId }
    val recent = orders
        .sortedByDescending { it.updatedAt.ifBlank { it.createdAt }.ifBlank { it.createdAt } }
        .take(5)

    val now = rememberNowText()

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 28.dp),
    ) {
        // 顶部：产品名 + 日期问候 + 设置入口
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 10.dp, top = 8.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("知乐记账", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("${now.first} · ${now.second}", color = TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
            }
            HyperIconButton(Icons.Outlined.Settings, "设置", { onGoTab(4) })
        }

        // 本月经营利润（主视觉）
        HyperSectionTitle("本月经营利润")
        Column(
            Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(CardBg)
                .padding(horizontal = 18.dp, vertical = 18.dp),
        ) {
            Text(
                fmtMoney(calc.monthBusinessProfitCents),
                color = profitColor(calc.monthBusinessProfitCents),
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "本月订单利润 − 本月账号运营成本",
                color = TextTertiary,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 4.dp),
            )
            Spacer(Modifier.height(14.dp))
            HorizontalDivider(thickness = 0.7.dp, color = DividerLine)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth()) {
                MetricCell(
                    "本月订单利润",
                    fmtMoney(calc.monthOrderProfitCents),
                    Modifier.weight(1f),
                    valueColor = TextPrimary,
                )
                MetricCell(
                    "本月账号运营成本",
                    fmtMoney(calc.monthOperatingCostCents),
                    Modifier.weight(1f),
                    valueColor = if (calc.monthOperatingCostCents > 0) TextPrimary else TextPrimary,
                )
            }
            Spacer(Modifier.height(4.dp))
            HorizontalDivider(thickness = 0.7.dp, color = DividerLine)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth()) {
                MetricCell(
                    "预计利润（未结清）",
                    fmtMoney(calc.estimatedProfitCents),
                    Modifier.weight(1f),
                    valueColor = if (calc.estimatedProfitCents < 0) Red else TextPrimary,
                )
                MetricCell(
                    "已结清利润",
                    fmtMoney(calc.settledProfitCents),
                    Modifier.weight(1f),
                    valueColor = when {
                        calc.settledProfitCents > 0 -> Green
                        calc.settledProfitCents < 0 -> Red
                        else -> TextPrimary
                    },
                )
            }
        }

        // 资金概览 2×2
        HyperSectionTitle("资金概览", actionText = "现金流水", onAction = onOpenCashFlow)
        HyperGroup(Modifier.padding(horizontal = 16.dp)) {
            Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                MetricCell(
                    "已到账",
                    fmtMoney(calc.receivedCents),
                    Modifier.weight(1f),
                    valueColor = if (calc.receivedCents > 0) Green else TextPrimary,
                    hint = "点击看已结清订单",
                    onClick = { onOpenOrdersFilter(6) },
                )
                MetricCell(
                    "客户待付款",
                    fmtMoney(calc.receivableCents),
                    Modifier.weight(1f),
                    valueColor = if (calc.receivableCents > 0) Primary else TextPrimary,
                    hint = "点击看待回款订单",
                    onClick = { onOpenOrdersFilter(3) },
                )
            }
            Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                MetricCell(
                    "平台待放款",
                    fmtMoney(calc.platformPendingCents),
                    Modifier.weight(1f),
                    valueColor = if (calc.platformPendingCents > 0) Amber else TextPrimary,
                    hint = "点击看待放款订单",
                    onClick = { onOpenOrdersFilter(4) },
                )
                MetricCell(
                    "已垫付成本",
                    fmtMoney(calc.advancedCostCents),
                    Modifier.weight(1f),
                    valueColor = TextPrimary,
                    hint = "已支付的订单成本",
                )
            }
        }

        // 订单进度（可点击进入筛选列表）
        HyperSectionTitle("订单进度", actionText = "全部订单", onAction = { onOpenOrdersFilter(0) })
        HyperGroup(Modifier.padding(horizontal = 16.dp)) {
            Row(Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
                MetricCell(
                    "进行中",
                    "${calc.activeOrderCount}",
                    Modifier.weight(1f),
                    onClick = { onOpenOrdersFilter(1) },
                )
                MetricCell(
                    "待交付",
                    "${calc.todoDeliver}",
                    Modifier.weight(1f),
                    valueColor = if (calc.todoDeliver > 0) Primary else TextPrimary,
                    onClick = { onOpenOrdersFilter(2) },
                )
                MetricCell(
                    "待回款",
                    "${calc.todoReceivable}",
                    Modifier.weight(1f),
                    valueColor = if (calc.todoReceivable > 0) Primary else TextPrimary,
                    onClick = { onOpenOrdersFilter(3) },
                )
                MetricCell(
                    "待付佣金",
                    "${calc.todoCommission}",
                    Modifier.weight(1f),
                    valueColor = if (calc.todoCommission > 0) Amber else TextPrimary,
                    onClick = { onOpenOrdersFilter(5) },
                )
            }
        }

        // 首次使用引导（按当前缺哪一步给出下一步操作）
        if (accounts.isEmpty()) {
            HyperGroup(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("还没有运营账号", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "先创建一个运营账号，再把项目挂在账号下面",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 4.dp, bottom = 14.dp),
                    )
                    PrimaryButton("去创建账号", { onGoTab(3) })
                }
            }
        } else if (projects.isEmpty()) {
            HyperGroup(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("还没有项目", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "一个项目归属于一个账号，建好项目就可以录订单了",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 4.dp, bottom = 14.dp),
                    )
                    PrimaryButton("去新建项目", { onGoTab(1) })
                }
            }
        }

        // 最近订单
        HyperSectionTitle("最近订单", actionText = "全部", onAction = { onOpenOrdersFilter(0) })
        HyperGroup(Modifier.padding(horizontal = 16.dp)) {
            if (recent.isEmpty()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("暂无订单", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (projects.isEmpty()) "先创建项目和运营账号" else "点击下方订单页，新建第一笔订单",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
                    )
                    PrimaryButton(
                        if (projects.isEmpty()) "去项目页" else "去新建订单",
                        { onGoTab(if (projects.isEmpty()) 1 else 2) },
                        compact = true,
                    )
                }
            } else {
                recent.forEachIndexed { index, order ->
                    val c = calcOrder(order, costs, payments, commissions, refunds)
                    val projectId = projectAccount[order.projectId]
                    val line = listOfNotNull(
                        projectNames[order.projectId] ?: "已删除项目",
                        accountNames[projectId],
                    ).joinToString(" · ")
                    RecentOrderRow(order, c, line) { onOpenOrder(order.id) }
                    if (index < recent.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 16.dp),
                            thickness = 0.7.dp,
                            color = DividerLine,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentOrderRow(order: Order, calc: OrderCalc, projectLine: String, onClick: () -> Unit) {
    val profitText: String
    val profitColorValue: Color
    when {
        !calc.active -> {
            profitText = "不计入利润"
            profitColorValue = TextTertiary
        }
        calc.countedSettled -> {
            profitText = "已结清利润 ${fmtMoney(calc.settledProfitCents)}"
            profitColorValue = profitColor(calc.settledProfitCents)
        }
        else -> {
            profitText = "预计利润 ${fmtMoney(calc.estimatedProfitCents)}"
            profitColorValue = if (calc.estimatedProfitCents < 0) Red else TextSecondary
        }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                order.name,
                color = TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                fmtMoney(order.contractCents),
                color = TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Text(
            projectLine,
            color = TextSecondary,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 3.dp),
        )
        Row(
            Modifier.padding(top = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BizChip(order.bizStatus)
            Spacer(Modifier.weight(1f))
            Text(
                profitText,
                color = profitColorValue,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun profitColor(v: Long): Color = when {
    v > 0 -> Green
    v < 0 -> Red
    else -> TextPrimary
}

@Composable
private fun rememberNowText(): Pair<String, String> {
    val date = today()
    val label = runCatching {
        val parts = date.split("-")
        val cal = Calendar.getInstance()
        cal.set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt())
        val week = when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SUNDAY -> "周日"
            Calendar.MONDAY -> "周一"
            Calendar.TUESDAY -> "周二"
            Calendar.WEDNESDAY -> "周三"
            Calendar.THURSDAY -> "周四"
            Calendar.FRIDAY -> "周五"
            else -> "周六"
        }
        "${parts[0]}年${parts[1].toInt()}月${parts[2].toInt()}日 $week"
    }.getOrDefault(date)
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val greeting = when (hour) {
        in 5..10 -> "上午好"
        in 11..13 -> "中午好"
        in 14..17 -> "下午好"
        else -> "晚上好"
    }
    return label to greeting
}
