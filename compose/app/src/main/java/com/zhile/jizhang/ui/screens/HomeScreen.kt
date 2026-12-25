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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhile.jizhang.data.Biz
import com.zhile.jizhang.data.LedgerStore
import com.zhile.jizhang.data.calcGlobal
import com.zhile.jizhang.data.calcOrder
import com.zhile.jizhang.data.fmtMoney
import com.zhile.jizhang.data.projectNameOf
import com.zhile.jizhang.ui.OrderSummaryCard
import com.zhile.jizhang.ui.theme.AppCard
import com.zhile.jizhang.ui.theme.Amber
import com.zhile.jizhang.ui.theme.DividerLine
import com.zhile.jizhang.ui.theme.Green
import com.zhile.jizhang.ui.theme.LinkText
import com.zhile.jizhang.ui.theme.PageHeader
import com.zhile.jizhang.ui.theme.Primary
import com.zhile.jizhang.ui.theme.SectionHeader
import com.zhile.jizhang.ui.theme.SmallStatTile
import com.zhile.jizhang.ui.theme.TextPrimary
import com.zhile.jizhang.ui.theme.TextSecondary
import com.zhile.jizhang.ui.theme.TextTertiary

@Composable
fun HomeScreen(
    onOpenOrder: (String) -> Unit,
    onGoTab: (Int) -> Unit,
) {
    val projects = LedgerStore.projects
    val orders = LedgerStore.orders
    val costs = LedgerStore.costs
    val payments = LedgerStore.payments
    val commissions = LedgerStore.commissions

    val g = remember(projects, orders, costs, payments, commissions) {
        calcGlobal(projects, orders, costs, payments, commissions)
    }
    val activeProjects = remember(projects) { projects.filter { it.deletedAt.isBlank() } }
    val projectIds = remember(activeProjects) { activeProjects.map { it.id }.toSet() }
    val validOrders = remember(orders, projectIds) {
        orders.filter { it.deletedAt.isBlank() && it.projectId in projectIds && it.bizStatus != Biz.CANCELLED }
    }
    val recent = remember(validOrders) {
        validOrders.sortedByDescending { it.updatedAt.ifBlank { it.createdAt } }.take(5)
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp)
    ) {
        PageHeader("首页", subtitle = "个人接单经营概览")
        Column(Modifier.padding(horizontal = 16.dp)) {
            // 核心利润
            AppCard(padding = 18.dp) {
                Text("核心利润", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("预计总利润", color = TextSecondary, fontSize = 12.5.sp)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            fmtMoney(g.estimatedProfitCents),
                            color = TextPrimary,
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text("未结清订单预计合计", color = TextTertiary, fontSize = 11.sp)
                    }
                    Box(
                        Modifier
                            .padding(horizontal = 12.dp)
                            .width(1.dp)
                            .height(54.dp)
                            .background(DividerLine)
                    )
                    Column(Modifier.weight(1f)) {
                        Text("已结清利润", color = TextSecondary, fontSize = 12.5.sp)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            fmtMoney(g.settledProfitCents),
                            color = Green,
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text("已完成回款订单确认", color = TextTertiary, fontSize = 11.sp)
                    }
                }
            }

            // 经营数据
            SectionHeader("经营数据")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SmallStatTile("待回款金额", fmtMoney(g.receivableCents), Modifier.weight(1f))
                SmallStatTile("已到账金额", fmtMoney(g.receivedCents), Modifier.weight(1f), valueColor = Green)
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SmallStatTile(
                    "平台待放款",
                    fmtMoney(g.platformPendingCents),
                    Modifier.weight(1f),
                    valueColor = if (g.platformPendingCents > 0L) Amber else TextPrimary,
                )
                SmallStatTile("已垫付成本", fmtMoney(g.advancedCostCents), Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SmallStatTile(
                    "待付佣金",
                    fmtMoney(g.commissionOwedCents),
                    Modifier.weight(1f),
                    valueColor = if (g.commissionOwedCents > 0L) Amber else TextPrimary,
                )
                SmallStatTile("进行中订单", "${g.activeOrderCount} 笔", Modifier.weight(1f))
            }

            // 待处理事项
            SectionHeader("待处理事项")
            AppCard(padding = 4.dp) {
                TodoRow("待制作订单", g.todoOrdered, "张") { onGoTab(2) }
                HorizontalDivider(color = DividerLine, modifier = Modifier.padding(horizontal = 12.dp))
                TodoRow("待交付订单", g.todoDeliver, "张") { onGoTab(2) }
                HorizontalDivider(color = DividerLine, modifier = Modifier.padding(horizontal = 12.dp))
                TodoRow("待回款订单", g.todoReceivable, "笔") { onGoTab(2) }
                HorizontalDivider(color = DividerLine, modifier = Modifier.padding(horizontal = 12.dp))
                TodoRow("待付佣金订单", g.todoCommission, "笔") { onGoTab(2) }
            }

            // 最近订单
            SectionHeader(
                "最近订单",
                action = {
                    if (validOrders.isNotEmpty()) LinkText("全部订单", onClick = { onGoTab(2) })
                },
            )
            if (recent.isEmpty()) {
                AppCard {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("还没有订单", color = TextPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                        Text(
                            "在项目里新建订单后会显示在这里",
                            color = TextTertiary,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            } else {
                recent.forEachIndexed { i, o ->
                    val c = calcOrder(o, costs, payments, commissions)
                    OrderSummaryCard(
                        order = o,
                        calc = c,
                        projectName = projectNameOf(o.projectId, activeProjects),
                        onClick = { onOpenOrder(o.id) },
                        modifier = if (i > 0) Modifier.padding(top = 10.dp) else Modifier,
                    )
                }
            }
        }
    }
}

@Composable
private fun TodoRow(title: String, count: Int, unit: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(if (count > 0) Primary else TextTertiary.copy(alpha = 0.5f))
        )
        Spacer(Modifier.width(10.dp))
        Text(title, color = TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(
            "$count $unit",
            color = if (count > 0) Primary else TextTertiary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Icon(
            Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = TextTertiary,
            modifier = Modifier.size(18.dp),
        )
    }
}
