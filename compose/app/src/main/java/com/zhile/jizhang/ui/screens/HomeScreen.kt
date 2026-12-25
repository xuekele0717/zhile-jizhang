package com.zhile.jizhang.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.ShowChart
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhile.jizhang.data.LedgerStore
import com.zhile.jizhang.data.calcCashFlows
import com.zhile.jizhang.data.calcGlobal
import com.zhile.jizhang.data.calcOrder
import com.zhile.jizhang.data.currentMonth
import com.zhile.jizhang.data.fmtMoney
import com.zhile.jizhang.data.projectNameOf
import com.zhile.jizhang.ui.OrderSummaryCard
import com.zhile.jizhang.ui.theme.Amber
import com.zhile.jizhang.ui.theme.AppCard
import com.zhile.jizhang.ui.theme.DividerLine
import com.zhile.jizhang.ui.theme.EmptyState
import com.zhile.jizhang.ui.theme.Green
import com.zhile.jizhang.ui.theme.InfoRow
import com.zhile.jizhang.ui.theme.LinkText
import com.zhile.jizhang.ui.theme.PageHeader
import com.zhile.jizhang.ui.theme.Primary
import com.zhile.jizhang.ui.theme.PrimaryDark
import com.zhile.jizhang.ui.theme.Red
import com.zhile.jizhang.ui.theme.ScreenPadding
import com.zhile.jizhang.ui.theme.SectionHeader
import com.zhile.jizhang.ui.theme.SmallStatTile
import com.zhile.jizhang.ui.theme.TextPrimary
import com.zhile.jizhang.ui.theme.TextSecondary
import com.zhile.jizhang.ui.theme.TextTertiary

@Composable
fun HomeScreen(
    onOpenOrder: (String) -> Unit,
    onOpenCashFlow: () -> Unit,
    onGoTab: (Int) -> Unit,
) {
    val accounts = LedgerStore.activeAccounts()
    val projects = LedgerStore.activeProjects()
    val orders = LedgerStore.activeOrders()
    val costs = LedgerStore.costs
    val payments = LedgerStore.payments
    val commissions = LedgerStore.commissions
    val refunds = LedgerStore.refunds
    val opCosts = LedgerStore.opCosts
    val month = currentMonth()
    val g = calcGlobal(projects, orders, costs, payments, commissions, accounts, opCosts, refunds, month)
    val flows = calcCashFlows(projects, orders, costs, payments, commissions, refunds, opCosts, accounts)
    val cashIn = flows.filter { it.amountCents > 0L }.sumOf { it.amountCents }
    val cashOut = flows.filter { it.amountCents < 0L }.sumOf { -it.amountCents }
    val recent = orders.sortedByDescending { it.updatedAt.ifBlank { it.createdAt } }.take(5)

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item {
            PageHeader(
                title = "知乐记账",
                subtitle = "${month} · 个人接单经营管理",
            )
        }
        item {
            Box(
                Modifier
                    .padding(horizontal = 16.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(listOf(Primary, PrimaryDark)))
                    .padding(18.dp)
            ) {
                Column {
                    Text(
                        "整体经营利润（累计）",
                        fontSize = 13.sp,
                        color = Color.White.copy(alpha = 0.88f),
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        fmtMoney(g.businessProfitCents),
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    Text(
                        "所有账号订单利润合计 ${fmtMoney(g.orderProfitTotalCents)} − 所有账号运营成本 ${fmtMoney(g.operatingCostCents)}",
                        fontSize = 11.5.sp,
                        color = Color.White.copy(alpha = 0.82f),
                        lineHeight = 16.sp,
                        modifier = Modifier.padding(top = 2.dp, end = 44.dp),
                    )
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                            .height(1.dp)
                            .background(Color.White.copy(alpha = 0.18f))
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HeroStat("预计总利润", fmtMoney(g.estimatedProfitCents), Modifier.weight(1f), "未结清订单")
                        HeroStat("已结清利润", fmtMoney(g.settledProfitCents), Modifier.weight(1f), "已完整回款")
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HeroStat("本月经营利润", fmtMoney(g.monthBusinessProfitCents), Modifier.weight(1f), "订单利润 − 运营成本")
                        HeroStat("本月订单利润", fmtMoney(g.monthOrderProfitCents), Modifier.weight(1f), "本月结清订单")
                    }
                    Text(
                        "口径：预计利润与已结清利润分别统计、互不重复；已结清利润 = 合同 − 已付成本 − 应计佣金（佣金未付也计入利润）。",
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.78f),
                        lineHeight = 15.sp,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
                Icon(
                    Icons.Outlined.ShowChart,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.18f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 8.dp, y = (-6).dp)
                        .size(72.dp),
                )
            }
        }

        item { SectionHeader("经营数据") }
        item {
            AppCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallStatTile("已到账", fmtMoney(g.receivedCents), Modifier.weight(1f), hint = "扣手续费/退款后")
                    SmallStatTile("待回款", fmtMoney(g.receivableCents), Modifier.weight(1f), hint = "客户待付款")
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallStatTile("平台待放款", fmtMoney(g.platformPendingCents), Modifier.weight(1f), hint = "不重复计入已到账")
                    SmallStatTile("已垫付成本", fmtMoney(g.advancedCostCents), Modifier.weight(1f), hint = "实际已支付")
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallStatTile("待付佣金", fmtMoney(g.commissionOwedCents), Modifier.weight(1f), hint = "未付佣金也计利润")
                    SmallStatTile("账号运营成本", fmtMoney(g.operatingCostCents), Modifier.weight(1f), hint = "含待支付")
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallStatTile(
                        "待付运营成本", fmtMoney(g.operatingCostUnpaidCents), Modifier.weight(1f),
                        valueColor = if (g.operatingCostUnpaidCents > 0L) Amber else TextPrimary,
                        hint = "${g.todoOpCost} 笔未付",
                    )
                    SmallStatTile("进行中订单", "${g.activeOrderCount} 笔", Modifier.weight(1f), hint = "共 ${g.orderCount} 笔")
                }
                Text(
                    "账号数 ${g.accountCount} · 项目数 ${g.projectCount}；已到账 + 平台待放款 + 待回款 − 退款 = 合同金额（已到账与待放款不重复计算）",
                    fontSize = 11.sp, color = TextTertiary, lineHeight = 15.sp,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }

        item { SectionHeader("待处理事项") }
        item {
            AppCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                val anyTodo = g.todoOrdered > 0 || g.todoDeliver > 0 || g.todoReceivable > 0 ||
                    g.todoCommission > 0 || g.todoOpCost > 0
                if (!anyTodo) {
                    Text("暂无待处理事项。", fontSize = 13.sp, color = TextSecondary)
                } else {
                    InfoRow("待制作订单", "${g.todoOrdered} 笔", valueColor = if (g.todoOrdered > 0) Amber else TextPrimary)
                    InfoRow("待交付订单", "${g.todoDeliver} 笔", valueColor = if (g.todoDeliver > 0) Amber else TextPrimary)
                    InfoRow("待回款订单", "${g.todoReceivable} 笔", valueColor = if (g.todoReceivable > 0) Amber else TextPrimary)
                    InfoRow("待付佣金订单", "${g.todoCommission} 笔", valueColor = if (g.todoCommission > 0) Amber else TextPrimary)
                    InfoRow(
                        "待支付运营费用",
                        "${g.todoOpCost} 笔 · ${fmtMoney(g.operatingCostUnpaidCents)}",
                        valueColor = if (g.todoOpCost > 0) Amber else TextPrimary,
                    )
                    Text("「待制作」含已下单与制作中订单。运营费用请到对应账号详情里处理。", fontSize = 11.sp, color = TextTertiary, modifier = Modifier.padding(top = 4.dp))
                    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        LinkText("查看订单", { onGoTab(2) })
                        Spacer(Modifier.width(14.dp))
                        LinkText("查看账号", { onGoTab(3) })
                    }
                }
            }
        }

        item { SectionHeader("现金流水") }
        item {
            AppCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallStatTile("现金收入", fmtMoney(cashIn), Modifier.weight(1f))
                    SmallStatTile("现金支出", fmtMoney(cashOut), Modifier.weight(1f))
                    SmallStatTile("净现金流", fmtMoney(cashIn - cashOut), Modifier.weight(1f), valueColor = if (cashIn - cashOut < 0L) Red else TextPrimary)
                }
                Row(Modifier.padding(top = 6.dp)) {
                    Text("现金流只算实际收付的现金，与利润口径不同。", fontSize = 11.sp, color = TextTertiary, modifier = Modifier.weight(1f))
                    LinkText("查看明细", onOpenCashFlow)
                }
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionHeader("最近订单", Modifier.weight(1f))
                LinkText("全部订单", { onGoTab(2) }, modifier = Modifier.padding(end = 18.dp, top = 14.dp))
            }
        }
        if (recent.isEmpty()) {
            item {
                Box(Modifier.padding(horizontal = 16.dp)) {
                    AppCard(modifier = Modifier.fillMaxWidth()) {
                        Text("还没有订单。先创建账号与项目，再到「订单」页新建订单。", fontSize = 13.sp, color = TextSecondary)
                        Row(Modifier.padding(top = 6.dp)) {
                            LinkText("去项目页", { onGoTab(1) })
                            Spacer(Modifier.width(14.dp))
                            LinkText("去账号页", { onGoTab(3) })
                        }
                    }
                }
            }
        } else {
            items(recent.size) { idx ->
                val o = recent[idx]
                val oc = calcOrder(o, costs, payments, commissions, refunds)
                OrderSummaryCard(
                    order = o,
                    calc = oc,
                    projectName = projectNameOf(o.projectId, projects),
                    onClick = { onOpenOrder(o.id) },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp),
                )
            }
        }
        if (accounts.isEmpty() && projects.isEmpty() && orders.isEmpty()) {
            item {
                Box(Modifier.padding(top = 8.dp)) {
                    EmptyState(
                        icon = Icons.Outlined.ReceiptLong,
                        title = "开始记账",
                        subtitle = "先新建账号，再在账号下创建项目、录入订单；首页会自动汇总利润、回款与运营成本。",
                    )
                }
            }
        }
    }
}

/** 首页主视觉卡内部的小指标格（半透明白底、白字） */
@Composable
private fun HeroStat(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    hint: String? = null,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.14f))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(title, fontSize = 11.5.sp, color = Color.White.copy(alpha = 0.84f))
        Text(
            value,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.padding(top = 2.dp),
        )
        if (hint != null) {
            Text(
                hint,
                fontSize = 10.sp,
                lineHeight = 13.sp,
                color = Color.White.copy(alpha = 0.72f),
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}
