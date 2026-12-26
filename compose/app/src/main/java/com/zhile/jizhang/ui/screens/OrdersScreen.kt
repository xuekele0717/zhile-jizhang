package com.zhile.jizhang.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhile.jizhang.data.Biz
import com.zhile.jizhang.data.LedgerStore
import com.zhile.jizhang.data.Order
import com.zhile.jizhang.data.OrderCalc
import com.zhile.jizhang.data.calcOrder
import com.zhile.jizhang.data.fmtMoney
import com.zhile.jizhang.data.normDateOr
import com.zhile.jizhang.data.today
import com.zhile.jizhang.ui.theme.Amber
import com.zhile.jizhang.ui.theme.AmberSoft
import com.zhile.jizhang.ui.theme.CardBg
import com.zhile.jizhang.ui.theme.DividerLine
import com.zhile.jizhang.ui.theme.EmptyState
import com.zhile.jizhang.ui.theme.Green
import com.zhile.jizhang.ui.theme.GreenSoft
import com.zhile.jizhang.ui.theme.HyperTopBar
import com.zhile.jizhang.ui.theme.MetricHeroCard
import com.zhile.jizhang.ui.theme.OrderCardA
import com.zhile.jizhang.ui.theme.Primary
import com.zhile.jizhang.ui.theme.PrimaryButton
import com.zhile.jizhang.ui.theme.PrimarySoft
import com.zhile.jizhang.ui.theme.QuickSheet
import com.zhile.jizhang.ui.theme.SoftBg
import com.zhile.jizhang.ui.theme.TextPrimary
import com.zhile.jizhang.ui.theme.TextSecondary
import com.zhile.jizhang.ui.theme.TextTertiary
import com.zhile.jizhang.ui.theme.ZhileDateField
import com.zhile.jizhang.ui.theme.profitInk
import com.zhile.jizhang.ui.theme.shortOrderCode

private val ORDER_FILTERS = listOf("全部", "进行中", "待交付", "待回款", "平台待放款", "待付佣金", "已结清", "已完成")

private fun matchesFilter(order: Order, c: OrderCalc, filter: Int): Boolean = when (filter) {
    1 -> order.bizStatus != Biz.COMPLETED && order.bizStatus != Biz.CANCELLED
    2 -> order.bizStatus == Biz.TO_DELIVER
    3 -> order.bizStatus != Biz.CANCELLED && c.fund.customerDueCents > 0L
    4 -> order.bizStatus != Biz.CANCELLED && c.fund.platformPendingCents > 0L
    5 -> order.bizStatus != Biz.CANCELLED && c.commission.unpaidCents > 0L
    6 -> c.countedSettled
    7 -> order.bizStatus == Biz.COMPLETED
    else -> true
}

private fun nextBizOf(status: String): String? = when (status) {
    Biz.ORDERED -> Biz.MAKING
    Biz.MAKING -> Biz.TO_DELIVER
    Biz.TO_DELIVER -> Biz.DELIVERED
    Biz.DELIVERED -> Biz.COMPLETED
    else -> null
}

@Composable
fun OrdersScreen(
    onOpenOrder: (String) -> Unit,
    onAddOrder: () -> Unit,
    onGoProjects: () -> Unit,
    initialFilter: Int = 0,
    filterNonce: Int = 0,
) {
    val ctx = LocalContext.current
    val projects = LedgerStore.projects
    val orders = LedgerStore.orders
    val costs = LedgerStore.costs
    val payments = LedgerStore.payments
    val commissions = LedgerStore.commissions
    val refunds = LedgerStore.refunds
    val accounts = LedgerStore.accounts
    val activeProjects = remember(projects) { projects.filter { it.deletedAt.isBlank() } }
    val pIds = remember(activeProjects) { activeProjects.map { it.id }.toSet() }
    val projectLabels = remember(activeProjects, accounts) {
        val am = accounts.associateBy { it.id }
        activeProjects.associate { p ->
            p.id to ((am[p.accountId]?.name ?: "未归属账号") + " · " + p.name)
        }
    }
    val all = remember(orders, pIds) {
        orders.filter { it.deletedAt.isBlank() && it.projectId in pIds }
            .sortedByDescending { it.updatedAt.ifBlank { it.createdAt } }
    }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableIntStateOf(initialFilter.coerceIn(0, ORDER_FILTERS.lastIndex)) }
    LaunchedEffect(filterNonce) {
        filter = initialFilter.coerceIn(0, ORDER_FILTERS.lastIndex)
    }
    var deliverOrderId by remember { mutableStateOf<String?>(null) }
    var deliverDate by remember { mutableStateOf(today()) }

    val withCalc = all.map { o -> o to calcOrder(o, costs, payments, commissions, refunds) }
    val q = query.trim().lowercase()
    val filtered = withCalc.filter { (o, c) ->
        if (!matchesFilter(o, c, filter)) return@filter false
        if (q.isEmpty()) return@filter true
        val line = projectLabels[o.projectId].orEmpty()
        listOf(o.name, o.id, o.customer, line).any { it.lowercase().contains(q) }
    }

    fun advance(o: Order) {
        val next = nextBizOf(o.bizStatus) ?: return
        if (next == Biz.DELIVERED) {
            deliverDate = today()
            deliverOrderId = o.id
            return
        }
        val deliveredAt = if (next == Biz.COMPLETED && o.deliveredAt.isBlank()) today() else o.deliveredAt
        LedgerStore.updateOrder(o.copy(bizStatus = next, deliveredAt = deliveredAt))
        Toast.makeText(ctx, "已更新为「${Biz.label(next)}」", Toast.LENGTH_SHORT).show()
    }

    Column(Modifier.fillMaxSize()) {
        HyperTopBar(
            title = "订单",
            subtitle = if (all.isEmpty()) "记录每一笔接单生意" else "共 ${all.size} 笔订单",
            actions = {
                PrimaryButton(
                    "新建订单",
                    onClick = { if (activeProjects.isEmpty()) onGoProjects() else onAddOrder() },
                    compact = true,
                )
            },
        )
        OrderSearchBox(
            query = query,
            onQueryChange = { query = it },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ORDER_FILTERS.forEachIndexed { i, f ->
                val sel = filter == i
                val shape = RoundedCornerShape(50)
                Box(
                    Modifier
                        .clip(shape)
                        .background(if (sel) PrimarySoft else CardBg)
                        .border(1.dp, if (sel) Primary.copy(alpha = 0.25f) else DividerLine, shape)
                        .clickable { filter = i }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                ) {
                    Text(
                        f,
                        color = if (sel) Primary else TextSecondary,
                        fontSize = 12.5.sp,
                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }

        when {
            activeProjects.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    EmptyState(
                        icon = Icons.Outlined.WorkOutline,
                        title = "先创建一个项目",
                        subtitle = "订单必须归属于某个项目；项目建好后即可添加订单",
                        actionText = "去项目页",
                        onAction = onGoProjects,
                    )
                }
            }
            all.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    EmptyState(
                        icon = Icons.Outlined.ReceiptLong,
                        title = "还没有订单",
                        subtitle = "分享商品后添加订单，记录每一笔生意",
                        actionText = "新建订单",
                        onAction = onAddOrder,
                    )
                }
            }
            filtered.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    EmptyState(
                        icon = Icons.Outlined.Search,
                        title = if (q.isNotEmpty()) "没有找到匹配的订单" else "这个分类下暂无订单",
                        subtitle = if (q.isNotEmpty()) "换个关键词试试，或清空搜索查看全部" else "切换到其他筛选条件看看",
                        actionText = if (q.isNotEmpty()) "清空搜索" else "查看全部订单",
                        onAction = if (q.isNotEmpty()) {
                            { query = "" }
                        } else {
                            { filter = 0 }
                        },
                    )
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item(key = "summary") {
                        val totalProfit = filtered.sumOf { (_, c) -> if (c.countedSettled) c.settledProfitCents else c.estimatedProfitCents }
                        val totalReceivable = filtered.sumOf { it.second.fund.customerDueCents }
                        val totalCommissionUnpaid = filtered.sumOf { it.second.commission.unpaidCents }
                        MetricHeroCard(
                            title = "${ORDER_FILTERS[filter]}订单 · 利润合计",
                            amountText = fmtMoney(totalProfit),
                            subtitle = "${filtered.size} 笔订单 · 含预计与已结清利润",
                            stats = listOf(
                                Triple("合同总额", fmtMoney(filtered.sumOf { it.first.contractCents }), Color.White),
                                Triple("待回款", fmtMoney(totalReceivable), Color(0xFFFCD34D)),
                                Triple("待付佣金", fmtMoney(totalCommissionUnpaid), Color(0xFFFCD34D)),
                            ),
                        )
                    }
                    items(filtered, key = { it.first.id }) { (o, c) ->
                        OrderListCard(
                            order = o,
                            calc = c,
                            projectLine = projectLabels[o.projectId] ?: "未知项目",
                            onOpen = { onOpenOrder(o.id) },
                            onAdvance = if (nextBizOf(o.bizStatus) != null) ({ advance(o) }) else null,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }
            }
        }
    }

    val deliverTarget = deliverOrderId?.let { id -> all.firstOrNull { it.id == id } }
    if (deliverTarget != null) {
        QuickSheet(
            onDismiss = { deliverOrderId = null },
            title = "确认交付",
            confirmText = "确认已交付",
            onConfirm = {
                LedgerStore.updateOrder(
                    deliverTarget.copy(
                        bizStatus = Biz.DELIVERED,
                        deliveredAt = normDateOr(deliverDate, today()),
                    ),
                )
                Toast.makeText(ctx, "已更新为「已交付」", Toast.LENGTH_SHORT).show()
                deliverOrderId = null
            },
        ) {
            Text(
                "${deliverTarget.name.ifBlank { "未命名订单" }} · ${deliverTarget.id}",
                color = TextSecondary,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            ZhileDateField(label = "交付日期", value = deliverDate, onChange = { deliverDate = it })
        }
    }
}

@Composable
private fun OrderSearchBox(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(CardBg)
            .border(1.dp, DividerLine, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Outlined.Search,
            contentDescription = null,
            tint = TextTertiary,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = TextStyle(fontSize = 14.sp, color = TextPrimary),
            cursorBrush = SolidColor(Primary),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            "搜索订单名称、编号、项目或客户",
                            color = TextTertiary,
                            fontSize = 14.sp,
                            maxLines = 1,
                        )
                    }
                    inner()
                }
            },
        )
        if (query.isNotEmpty()) {
            Icon(
                Icons.Outlined.Close,
                contentDescription = "清空搜索",
                tint = TextSecondary,
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .clickable { onQueryChange("") },
            )
        }
    }
}

@Composable
private fun OrderListCard(
    order: Order,
    calc: OrderCalc,
    projectLine: String,
    onOpen: () -> Unit,
    onAdvance: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val settled = calc.countedSettled
    val profit = if (settled) calc.settledProfitCents else calc.estimatedProfitCents
    val (statusText, statusFg, statusBg) = when {
        order.bizStatus == Biz.CANCELLED -> Triple("已取消", TextSecondary, SoftBg)
        settled -> Triple("已结清", Green, GreenSoft)
        order.bizStatus == Biz.TO_DELIVER -> Triple("待交付", Amber, AmberSoft)
        calc.commission.unpaidCents > 0L && order.bizStatus == Biz.DELIVERED -> Triple("待付佣金", Amber, AmberSoft)
        order.bizStatus == Biz.DELIVERED -> Triple(Biz.label(order.bizStatus), Primary, PrimarySoft)
        else -> Triple(Biz.label(order.bizStatus), TextSecondary, SoftBg)
    }
    val subLine = listOfNotNull(
        shortOrderCode(order.id).ifBlank { order.id },
        order.customer.takeIf { it.isNotBlank() },
        projectLine,
    ).joinToString(" · ")
    val nextBiz = nextBizOf(order.bizStatus)
    val actionLabel = when (nextBiz) {
        Biz.MAKING -> "开始制作"
        Biz.TO_DELIVER -> "转待交付"
        Biz.DELIVERED -> "确认交付"
        Biz.COMPLETED -> "标记完成"
        else -> "详情"
    }
    OrderCardA(
        title = order.name.ifBlank { "未命名订单" },
        statusText = statusText,
        statusFg = statusFg,
        statusBg = statusBg,
        subLine = subLine,
        costLine = "合同 ${fmtMoney(order.contractCents)} · 成本 ${fmtMoney(calc.cost.expectedCents)} · 佣 ${fmtMoney(calc.commission.dueCents)}",
        profitLabel = if (settled) "已结清利润" else "预计利润",
        profitText = fmtMoney(profit),
        profitColor = profitInk(profit),
        actionText = actionLabel,
        actionFilled = nextBiz == Biz.DELIVERED,
        onActionClick = if (nextBiz != null) onAdvance else onOpen,
        onClick = onOpen,
        modifier = modifier,
    )
}
