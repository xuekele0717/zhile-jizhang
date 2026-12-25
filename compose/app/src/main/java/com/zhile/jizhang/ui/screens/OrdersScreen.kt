package com.zhile.jizhang.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhile.jizhang.data.Biz
import com.zhile.jizhang.data.LedgerStore
import com.zhile.jizhang.data.calcOrder
import com.zhile.jizhang.data.projectNameOf
import com.zhile.jizhang.ui.OrderSummaryCard
import com.zhile.jizhang.ui.theme.CardBg
import com.zhile.jizhang.ui.theme.DividerLine
import com.zhile.jizhang.ui.theme.EmptyState
import com.zhile.jizhang.ui.theme.PageHeader
import com.zhile.jizhang.ui.theme.Primary
import com.zhile.jizhang.ui.theme.PrimaryButton
import com.zhile.jizhang.ui.theme.TextSecondary

@Composable
fun OrdersScreen(
    onOpenOrder: (String) -> Unit,
    onAddOrder: () -> Unit,
    onGoProjects: () -> Unit,
) {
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
        activeProjects.associate { p -> p.id to ((am[p.accountId]?.name ?: "未归属账号") + " · " + p.name) }
    }
    val all = remember(orders, pIds) {
        orders.filter { it.deletedAt.isBlank() && it.projectId in pIds }
            .sortedByDescending { it.updatedAt.ifBlank { it.createdAt } }
    }
    var filter by remember { mutableIntStateOf(0) }
    val filters = listOf("全部", "进行中", "待回款", "待付佣金", "已结清")
    val filtered = remember(all, filter, costs, payments, commissions, refunds) {
        all.filter { o ->
            val c = calcOrder(o, costs, payments, commissions, refunds)
            when (filter) {
                1 -> o.bizStatus != Biz.COMPLETED && o.bizStatus != Biz.CANCELLED
                2 -> o.bizStatus != Biz.CANCELLED && c.fund.customerDueCents > 0L
                3 -> o.bizStatus != Biz.CANCELLED && c.commission.unpaidCents > 0L
                4 -> c.countedSettled
                else -> true
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        PageHeader(
            title = "订单",
            subtitle = "全部项目的订单",
            actions = {
                PrimaryButton(
                    "新建订单",
                    onClick = { if (activeProjects.isEmpty()) onGoProjects() else onAddOrder() },
                    compact = true,
                )
            },
        )
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            filters.forEachIndexed { i, f ->
                val sel = filter == i
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (sel) Primary else CardBg)
                        .border(1.dp, if (sel) Primary else DividerLine, RoundedCornerShape(50))
                        .clickable { filter = i }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                ) {
                    Text(
                        f,
                        color = if (sel) Color.White else TextSecondary,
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
            filtered.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    EmptyState(
                        icon = Icons.Outlined.ReceiptLong,
                        title = if (all.isEmpty()) "还没有订单" else "没有符合条件的订单",
                        subtitle = if (all.isEmpty()) "点击右上角「新建订单」记下第一笔生意" else "换个筛选条件看看",
                        actionText = if (all.isEmpty()) "新建订单" else null,
                        onAction = if (all.isEmpty()) onAddOrder else null,
                    )
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(filtered, key = { it.id }) { o ->
                        val c = calcOrder(o, costs, payments, commissions, refunds)
                        OrderSummaryCard(
                            order = o,
                            calc = c,
                            projectName = projectLabels[o.projectId] ?: "未知项目",
                            onClick = { onOpenOrder(o.id) },
                        )
                    }
                }
            }
        }
    }
}
