package com.zhile.jizhang.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.ChevronRight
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
import com.zhile.jizhang.data.CommissionStatus
import com.zhile.jizhang.data.LedgerStore
import com.zhile.jizhang.data.Order
import com.zhile.jizhang.data.OrderCalc
import com.zhile.jizhang.data.calcOrder
import com.zhile.jizhang.data.fmtMoney
import com.zhile.jizhang.data.normDateOr
import com.zhile.jizhang.data.today
import com.zhile.jizhang.ui.theme.BizChip
import com.zhile.jizhang.ui.theme.CardBg
import com.zhile.jizhang.ui.theme.CommissionChip
import com.zhile.jizhang.ui.theme.EmptyState
import com.zhile.jizhang.ui.theme.FundChip
import com.zhile.jizhang.ui.theme.Green
import com.zhile.jizhang.ui.theme.HyperTopBar
import com.zhile.jizhang.ui.theme.Primary
import com.zhile.jizhang.ui.theme.PrimaryButton
import com.zhile.jizhang.ui.theme.PrimarySoft
import com.zhile.jizhang.ui.theme.QuickSheet
import com.zhile.jizhang.ui.theme.Red
import com.zhile.jizhang.ui.theme.TextPrimary
import com.zhile.jizhang.ui.theme.TextSecondary
import com.zhile.jizhang.ui.theme.TextTertiary
import com.zhile.jizhang.ui.theme.ZhileDateField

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

private fun profitTone(v: Long): Color = if (v >= 0L) Green else Red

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
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (sel) PrimarySoft else CardBg)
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
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(filtered, key = { it.first.id }) { (o, c) ->
                        OrderListCard(
                            order = o,
                            calc = c,
                            projectLine = projectLabels[o.projectId] ?: "未知项目",
                            onOpen = { onOpenOrder(o.id) },
                            onAdvance = if (nextBizOf(o.bizStatus) != null) ({ advance(o) }) else null,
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
            .height(42.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(CardBg)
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
) {
    val settled = calc.countedSettled
    val profit = if (settled) calc.settledProfitCents else calc.estimatedProfitCents
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CardBg)
            .clickable(onClick = onOpen)
            .padding(horizontal = 16.dp, vertical = 13.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                order.name.ifBlank { "未命名订单" },
                color = TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                fmtMoney(order.contractCents),
                color = TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                order.id,
                color = TextTertiary,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (order.customer.isNotBlank()) {
                Spacer(Modifier.width(8.dp))
                Text(order.customer, color = TextSecondary, fontSize = 12.sp, maxLines = 1)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            projectLine,
            color = TextSecondary,
            fontSize = 12.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .then(if (onAdvance != null) Modifier.clickable(onClick = onAdvance) else Modifier),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BizChip(order.bizStatus)
                if (onAdvance != null) {
                    Icon(
                        Icons.Outlined.ChevronRight,
                        contentDescription = "推进状态",
                        tint = TextSecondary,
                        modifier = Modifier
                            .padding(start = 1.dp)
                            .size(14.dp),
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            FundChip(calc.fund.status)
            if (calc.commission.status != CommissionStatus.NONE) {
                Spacer(Modifier.width(6.dp))
                CommissionChip(calc.commission.status)
            }
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    if (settled) "已结清利润" else "预计利润",
                    color = TextTertiary,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                )
                Text(
                    fmtMoney(profit),
                    color = profitTone(profit),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
}
