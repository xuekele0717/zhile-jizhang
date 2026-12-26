package com.zhile.jizhang.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhile.jizhang.data.CashFlowKind
import com.zhile.jizhang.data.LedgerStore
import com.zhile.jizhang.data.calcCashFlows
import com.zhile.jizhang.data.fmtMoney
import com.zhile.jizhang.ui.theme.Amber
import com.zhile.jizhang.ui.theme.AmberSoft
import com.zhile.jizhang.ui.theme.CardBg
import com.zhile.jizhang.ui.theme.Green
import com.zhile.jizhang.ui.theme.GreenSoft
import com.zhile.jizhang.ui.theme.HyperDivider
import com.zhile.jizhang.ui.theme.HyperGroup
import com.zhile.jizhang.ui.theme.HyperSectionTitle
import com.zhile.jizhang.ui.theme.HyperTopBar
import com.zhile.jizhang.ui.theme.MetricCell
import com.zhile.jizhang.ui.theme.Primary
import com.zhile.jizhang.ui.theme.PrimarySoft
import com.zhile.jizhang.ui.theme.Red
import com.zhile.jizhang.ui.theme.RedSoft
import com.zhile.jizhang.ui.theme.SoftBg
import com.zhile.jizhang.ui.theme.StatusChip
import com.zhile.jizhang.ui.theme.TextPrimary
import com.zhile.jizhang.ui.theme.TextSecondary
import com.zhile.jizhang.ui.theme.TextTertiary

@Composable
fun CashFlowScreen(onBack: () -> Unit) {
    val accounts = LedgerStore.activeAccounts()
    val projects = LedgerStore.activeProjects()
    val orders = LedgerStore.activeOrders()
    val flows = calcCashFlows(
        projects, orders, LedgerStore.costs, LedgerStore.payments, LedgerStore.commissions,
        LedgerStore.refunds, LedgerStore.opCosts, accounts,
    )
    val cashIn = flows.filter { it.amountCents > 0L }.sumOf { it.amountCents }
    val cashOut = flows.filter { it.amountCents < 0L }.sumOf { -it.amountCents }
    val net = cashIn - cashOut

    Column(Modifier.fillMaxSize()) {
        HyperTopBar(
            title = "现金流水",
            subtitle = "只统计实际收付的现金",
            onBack = onBack,
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp),
        ) {
            item(key = "summary") {
                HyperGroup(Modifier.padding(horizontal = 16.dp)) {
                    Row(
                        Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        MetricCell("现金收入", fmtMoney(cashIn), Modifier.weight(1f), hint = "已到账的实际收款")
                        MetricCell("现金支出", fmtMoney(cashOut), Modifier.weight(1f), hint = "已支付的各类支出")
                        MetricCell(
                            "净现金流",
                            fmtMoney(net),
                            Modifier.weight(1f),
                            valueColor = if (net < 0) Red else TextPrimary,
                            hint = "收入 − 支出",
                        )
                    }
                    HyperDivider()
                    Text(
                        "利润 ≠ 现金：平台待放款、客户待付款还没到账不算现金收入；未付佣金、未付成本、未付运营费用计入利润但不计入现金支出。",
                        fontSize = 12.sp, color = TextSecondary, lineHeight = 17.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
            }
            item(key = "title") { HyperSectionTitle("流水明细（${flows.size} 条）") }
            if (flows.isEmpty()) {
                item(key = "empty") {
                    Text(
                        "暂无现金流水。",
                        fontSize = 13.sp, color = TextSecondary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
            } else {
                itemsIndexed(flows) { _, f ->
                    val (fg, bg) = when (f.kind) {
                        CashFlowKind.INCOME -> Green to GreenSoft
                        CashFlowKind.REFUND -> Amber to AmberSoft
                        CashFlowKind.COST -> Red to RedSoft
                        CashFlowKind.COMMISSION -> Primary to PrimarySoft
                        else -> TextSecondary to SoftBg
                    }
                    val tag = when (f.kind) {
                        CashFlowKind.INCOME -> "回款到账"
                        CashFlowKind.REFUND -> "退款"
                        CashFlowKind.COST -> "成本支出"
                        CashFlowKind.COMMISSION -> "佣金支出"
                        else -> "运营费用"
                    }
                    Column(
                        Modifier
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 10.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(CardBg)
                    ) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            StatusChip(tag, fg, bg)
                            Spacer(Modifier.weight(1f))
                            Text(
                                (if (f.amountCents > 0L) "+" else "−") + fmtMoney(kotlin.math.abs(f.amountCents)),
                                fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                                color = if (f.amountCents > 0L) Green else Red,
                            )
                        }
                        Text(
                            f.title,
                            fontSize = 14.sp, fontWeight = FontWeight.Medium, color = TextPrimary,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        Text(
                            "${f.date}${if (f.sub.isNotBlank()) " · ${f.sub}" else ""}",
                            fontSize = 12.sp, color = TextSecondary,
                            modifier = Modifier.padding(horizontal = 16.dp).padding(top = 2.dp, bottom = 12.dp),
                        )
                    }
                }
            }
            item(key = "footnote") {
                Text(
                    "说明：已付成本日期、佣金支付日期、运营费用发生日期分别归属各自流水；取消订单不产生新流水。",
                    fontSize = 11.5.sp, color = TextTertiary, lineHeight = 16.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }
    }
}
