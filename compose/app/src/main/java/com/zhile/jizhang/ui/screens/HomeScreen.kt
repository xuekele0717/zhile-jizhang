package com.zhile.jizhang.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhile.jizhang.data.Biz
import com.zhile.jizhang.data.CommissionPayment
import com.zhile.jizhang.data.CommissionStatus
import com.zhile.jizhang.data.LedgerStore
import com.zhile.jizhang.data.Order
import com.zhile.jizhang.data.OrderCalc
import com.zhile.jizhang.data.calcAccount
import com.zhile.jizhang.data.calcGlobal
import com.zhile.jizhang.data.calcOrder
import com.zhile.jizhang.data.calcProject
import com.zhile.jizhang.data.fmtMoney
import com.zhile.jizhang.data.nowStamp
import com.zhile.jizhang.data.today
import com.zhile.jizhang.ui.theme.Amber
import com.zhile.jizhang.ui.theme.AmberSoft
import com.zhile.jizhang.ui.theme.CardBg
import com.zhile.jizhang.ui.theme.DividerLine
import com.zhile.jizhang.ui.theme.Green
import com.zhile.jizhang.ui.theme.GreenSoft
import com.zhile.jizhang.ui.theme.HyperGroup
import com.zhile.jizhang.ui.theme.Primary
import com.zhile.jizhang.ui.theme.PrimaryDark
import com.zhile.jizhang.ui.theme.PrimarySoft
import com.zhile.jizhang.ui.theme.Red
import com.zhile.jizhang.ui.theme.RedSoft
import com.zhile.jizhang.ui.theme.SoftBg
import com.zhile.jizhang.ui.theme.TextPrimary
import com.zhile.jizhang.ui.theme.TextSecondary
import com.zhile.jizhang.ui.theme.TextTertiary
import com.zhile.jizhang.ui.theme.ZhileThemeStore
import androidx.compose.ui.graphics.vector.ImageVector

import java.util.Calendar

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
    val hasLastMonth = lastMonth.monthOrderIncomeCents > 0L || lastMonth.monthOperatingCostCents > 0L

    // 我的店铺：一个账号 = 一家闲鱼店铺，店铺下再挂不同项目的订单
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

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
    ) {
        HomeHeader(
            onAvatarClick = { onGoTab(4) },
            onAddClick = onAddProject,
        )

        ProfitCard(
            profitCents = calc.monthBusinessProfitCents,
            monthDelta = monthDelta,
            hasLastMonth = hasLastMonth,
            hasData = hasData,
        )

        if (LedgerStore.hasOrphanData()) {
            HyperGroup(Modifier.padding(horizontal = 16.dp)) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "项目和订单还在，但有效账号不见了。到「我的」里点「修复账号数据」即可找回。",
                        color = TextSecondary,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    PillButton(text = "去修复", filled = true, onClick = { onGoTab(4) })
                }
            }
        }

        SummaryGrid(
            income = fmtMoney(calc.settledProfitCents.coerceAtLeast(0L)),
            expense = fmtMoney(totalExpense),
            commission = fmtMoney(calc.commissionOwedCents),
            todoDeliver = "${calc.todoDeliver} 笔",
            onIncome = { onGoTab(2) },
            onExpense = { onGoTab(2) },
            onCommission = { onOpenOrdersFilter(5) },
            onDeliver = { onOpenOrdersFilter(2) },
        )

        Spacer(Modifier.height(14.dp))

        // 我的店铺（按闲鱼账号聚合，店铺下面才是各项目的订单）
        SectionCardHeader(
            icon = Icons.Outlined.Folder,
            title = "我的店铺",
            action = "查看全部",
            onAction = { onGoTab(3) },
        )
        HyperGroup(Modifier.padding(horizontal = 16.dp)) {
            if (sortedAccounts.isEmpty()) {
                EmptyHint(
                    text = "还没有绑定闲鱼店铺账号，先创建一个账号再新建项目",
                    actionText = "新建账号",
                    onClick = { onGoTab(3) },
                )
            } else {
                sortedAccounts.forEachIndexed { index, (account, ac) ->
                    if (index > 0) {
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 0.7.dp, color = DividerLine)
                    }
                    ProjectHomeRow(
                        name = account.name.ifBlank { "未命名店铺" },
                        profit = ac.businessProfitCents,
                        orderCount = ac.orderCount,
                        income = ac.settledProfitCents,
                        expense = ac.advancedCostCents + ac.totalOpCostCents,
                        ratio = if (ac.contractTotalCents > 0L) {
                            (ac.receivedCents.toFloat() / ac.contractTotalCents).coerceIn(0f, 1f)
                        } else 0f,
                    ) { onOpenAccount(account.id) }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // 近期订单
        SectionCardHeader(
            icon = Icons.AutoMirrored.Outlined.Assignment,
            title = "近期订单",
            action = "查看全部",
            onAction = { onOpenOrdersFilter(0) },
        )
        if (recent.isEmpty()) {
            HyperGroup(Modifier.padding(horizontal = 16.dp)) {
                EmptyHint(
                    text = if (projects.isEmpty()) "先创建项目和运营账号" else "点击下方订单页，新建第一笔订单",
                    actionText = if (projects.isEmpty()) "去项目页" else "去新建订单",
                    onClick = { onGoTab(if (projects.isEmpty()) 1 else 2) },
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                recent.forEach { order ->
                    val c = calcOrder(order, costs, payments, commissions, refunds)
                    OrderHomeCard(
                        order = order,
                        calc = c,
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
                        onGoPaid = { onOpenOrdersFilter(5) },
                    )
                }
            }
        }
    }
}

// ---------- 顶部标题 ----------

@Composable
private fun HomeHeader(onAvatarClick: () -> Unit, onAddClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Outlined.BarChart,
            contentDescription = null,
            tint = PrimaryDark,
            modifier = Modifier.size(30.dp),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("项目管理", color = TextPrimary, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
            Text(
                "经营有数 · 收支清晰",
                color = TextSecondary,
                fontSize = 12.5.sp,
                letterSpacing = 0.4.sp,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(PrimarySoft)
                    .clickable(onClick = onAvatarClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Person, contentDescription = "我的", tint = Primary, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Primary)
                    .clickable(onClick = onAddClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "新建项目", tint = Color.White, modifier = Modifier.size(22.dp))
            }
        }
    }
}

// ---------- 蓝色利润主卡 ----------

@Composable
private fun ProfitCard(profitCents: Long, monthDelta: Long, hasLastMonth: Boolean, hasData: Boolean) {
    val dark = (0.299f * CardBg.red + 0.587f * CardBg.green + 0.114f * CardBg.blue) < 0.3f
    val start = if (dark) Color(0xFF2C5FC4) else Color(0xFF2F6FE0)
    val end = if (dark) Color(0xFF3D8BDD) else Color(0xFF5BA6F2)
    Box(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .height(146.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(start, end))),
    ) {
        // 装饰：半透明大圆 + 柱状图 + 上升箭头
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawCircle(Color.White.copy(alpha = 0.07f), radius = w * 0.42f, center = Offset(w * 0.78f, h * 0.9f))
            drawCircle(Color.White.copy(alpha = 0.05f), radius = w * 0.26f, center = Offset(w * 0.1f, h * 0.05f))
            val barW = w * 0.045f
            val gap = w * 0.028f
            val ratios = listOf(0.28f, 0.52f, 0.40f, 0.70f, 0.86f)
            val baseY = h * 0.93f
            val right = w - 16.dp.toPx()
            var x = right - ratios.size * barW - (ratios.size - 1) * gap
            ratios.forEach { r ->
                val bh = h * 0.62f * r
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.28f),
                    topLeft = Offset(x, baseY - bh),
                    size = Size(barW, bh),
                    cornerRadius = CornerRadius(barW / 2.6f, barW / 2.6f),
                )
                x += barW + gap
            }
            // 上升箭头
            val arrow = Path().apply {
                moveTo(w * 0.72f, h * 0.50f)
                lineTo(w * 0.93f, h * 0.16f)
                moveTo(w * 0.845f, h * 0.15f)
                lineTo(w * 0.93f, h * 0.16f)
                lineTo(w * 0.915f, h * 0.245f)
            }
            drawPath(arrow, Color.White.copy(alpha = 0.38f), style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
        }

        Column(Modifier.padding(start = 20.dp, top = 16.dp, end = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("累计净利润", color = Color.White.copy(alpha = 0.92f), fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.width(6.dp))
                Icon(
                    Icons.AutoMirrored.Outlined.TrendingUp,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.65f),
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                fmtMoney(profitCents),
                color = Color.White,
                fontSize = 32.sp,
                lineHeight = 38.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp),
            )
            Text(
                when {
                    !hasData -> "较上月 ——"
                    !hasLastMonth -> "较上月 ——（上月无数据）"
                    monthDelta > 0 -> "较上月 上升 ${fmtMoney(monthDelta)}"
                    monthDelta < 0 -> "较上月 下降 ${fmtMoney(-monthDelta)}"
                    else -> "较上月 持平"
                },
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 12.5.sp,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

// ---------- 四宫格汇总 ----------

@Composable
private fun SummaryGrid(
    income: String,
    expense: String,
    commission: String,
    todoDeliver: String,
    onIncome: () -> Unit,
    onExpense: () -> Unit,
    onCommission: () -> Unit,
    onDeliver: () -> Unit,
) {
    HyperGroup(Modifier.padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
            SummaryCell("总收入", income, Modifier.weight(1f), onClick = onIncome)
            VerticalRule()
            SummaryCell("总支出", expense, Modifier.weight(1f), onClick = onExpense)
            VerticalRule()
            SummaryCell("待付佣金", commission, Modifier.weight(1f), onClick = onCommission)
            VerticalRule()
            SummaryCell("待收货订单", todoDeliver, Modifier.weight(1f), onClick = onDeliver)
        }
    }
}

@Composable
private fun VerticalRule() {
    Box(
        Modifier
            .padding(top = 4.dp)
            .width(0.7.dp)
            .height(34.dp)
            .background(DividerLine),
    )
}

@Composable
private fun SummaryCell(label: String, value: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        Text(
            label,
            color = TextSecondary,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 6.dp),
        )
        Text(
            value,
            color = TextPrimary,
            fontSize = 16.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 6.dp, top = 4.dp),
        )
    }
}

// ---------- 卡片标题 ----------

@Composable
private fun SectionCardHeader(
    icon: ImageVector,
    title: String,
    action: String,
    onAction: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(Primary),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
        }
        Spacer(Modifier.width(8.dp))
        Text(title, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Row(
            Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onAction)
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(action, color = TextSecondary, fontSize = 12.5.sp)
            Icon(
                Icons.AutoMirrored.Outlined.ArrowForward,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.padding(start = 2.dp).size(14.dp),
            )
        }
    }
}

// ---------- 我的项目行 ----------

@Composable
private fun ProjectHomeRow(
    name: String,
    profit: Long,
    orderCount: Int,
    income: Long,
    expense: Long,
    ratio: Float,
    onClick: () -> Unit,
) {
    val ink = if (profit < 0) Red else if (profit > 0) Green else TextPrimary
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 项目缩略图
        Box(
            Modifier
                .size(58.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF3D7BE0), Color(0xFF5A9EF0)))),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    name.take(4),
                    color = Color.White,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    name,
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    fmtMoney(profit),
                    color = ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                )
                Icon(
                    Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = TextTertiary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                "${orderCount} 笔订单  |  收入 ${fmtMoney(income)}  |  支出 ${fmtMoney(expense)}",
                color = TextSecondary,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp),
            )
            Spacer(Modifier.height(7.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(SoftBg),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(ratio)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Primary),
                )
            }
        }
    }
}

// ---------- 近期订单卡 ----------

@Composable
private fun OrderHomeCard(
    order: Order,
    calc: OrderCalc,
    onOpen: () -> Unit,
    onMarkCommissionPaid: () -> Unit,
    onGoPaid: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val statusText: String
    val statusFg: Color
    val statusBg: Color
    when {
        order.bizStatus == Biz.DELIVERED && calc.commission.unpaidCents > 0 ->
            "待付佣金".also { statusText = it; statusFg = Primary; statusBg = PrimarySoft }
        order.bizStatus == Biz.COMPLETED || calc.countedSettled ->
            "已收货".also { statusText = it; statusFg = Green; statusBg = GreenSoft }
        order.bizStatus == Biz.TO_DELIVER ->
            "待交付".also { statusText = it; statusFg = Amber; statusBg = AmberSoft }
        order.bizStatus == Biz.DELIVERED ->
            "已交付".also { statusText = it; statusFg = Primary; statusBg = PrimarySoft }
        order.bizStatus == Biz.CANCELLED ->
            "已取消".also { statusText = it; statusFg = TextSecondary; statusBg = SoftBg }
        else ->
            Biz.label(order.bizStatus).also { statusText = it; statusFg = TextSecondary; statusBg = SoftBg }
    }
    val profit = if (!calc.active) 0L else if (calc.countedSettled) calc.settledProfitCents else calc.estimatedProfitCents
    val profitLabel = if (!calc.active) "不计入利润" else if (calc.countedSettled) "已结清利润" else "预计利润"
    val paidCostOrExpected = calc.cost.expectedCents
    val commissionDue = calc.commission.dueCents
    val canPayCommission = calc.active && calc.commission.unpaidCents > 0L && calc.commission.paidCents > 0L
    val needPayCommission = calc.active && calc.commission.unpaidCents > 0L && order.bizStatus == Biz.DELIVERED

    Column(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CardBg)
            .clickable(onClick = onOpen)
            .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                order.name.ifBlank { "未命名订单" },
                color = TextPrimary,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(statusBg)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(statusText, color = statusFg, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            }
            Box {
                Box(
                    Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .clickable { menuOpen = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.MoreVert, contentDescription = "更多", tint = TextSecondary, modifier = Modifier.size(20.dp))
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
            }
        }
        Row(
            Modifier.padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.CalendarToday, contentDescription = null, tint = TextTertiary, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(4.dp))
            Text(order.createdAt, color = TextSecondary, fontSize = 12.sp)
            Text("  |  ", color = DividerLine, fontSize = 12.sp)
            Text(
                "$profitLabel ${fmtMoney(profit)}",
                color = when {
                    !calc.active -> TextTertiary
                    profit > 0 -> Primary
                    profit < 0 -> Red
                    else -> Primary
                },
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
        Row(
            Modifier.padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Text(fmtMoney(order.contractCents), color = TextPrimary, fontSize = 16.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(
                    " · 成本 ${fmtMoney(paidCostOrExpected)} · 佣金 ${fmtMoney(commissionDue)}",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(6.dp))
            when {
                needPayCommission && calc.commission.paidCents == 0L -> {
                    PillButton(
                        text = "标记佣金已付",
                        filled = false,
                        onClick = onMarkCommissionPaid,
                    )
                }
                canPayCommission -> {
                    PillButton(text = "标记佣金已付", filled = false, onClick = onMarkCommissionPaid)
                }
                else -> {
                    PillButton(text = "详情", filled = false, onClick = onOpen)
                }
            }
        }
    }
}

@Composable
private fun PillButton(
    text: String,
    filled: Boolean,
    onClick: () -> Unit,
    borderColor: Color = Primary.copy(alpha = 0.45f),
) {
    val shape = RoundedCornerShape(50)
    Box(
        Modifier
            .height(32.dp)
            .clip(shape)
            .then(if (filled) Modifier.background(Primary) else Modifier.border(1.dp, Primary.copy(alpha = 0.55f), shape))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = if (filled) Color.White else PrimaryDark,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
        )
    }
}

// ---------- 空状态 ----------

@Composable
private fun EmptyHint(text: String, actionText: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            color = TextSecondary,
            fontSize = 13.sp,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        PillButton(text = actionText, filled = true, onClick = onClick)
    }
}

// ---------- 逻辑辅助 ----------

private fun previousMonth(): String {
    val cal = Calendar.getInstance()
    cal.add(Calendar.MONTH, -1)
    return String.format("%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
}


