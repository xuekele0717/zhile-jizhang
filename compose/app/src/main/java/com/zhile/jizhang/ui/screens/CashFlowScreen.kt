package com.zhile.jizhang.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhile.jizhang.data.CashFlowKind
import com.zhile.jizhang.data.LedgerStore
import com.zhile.jizhang.data.calcCashFlows
import com.zhile.jizhang.data.fmtMoney
import com.zhile.jizhang.ui.theme.Amber
import com.zhile.jizhang.ui.theme.AppCard
import com.zhile.jizhang.ui.theme.Green
import com.zhile.jizhang.ui.theme.PageHeader
import com.zhile.jizhang.ui.theme.Primary
import com.zhile.jizhang.ui.theme.Red
import com.zhile.jizhang.ui.theme.ScreenPadding
import com.zhile.jizhang.ui.theme.SectionHeader
import com.zhile.jizhang.ui.theme.SmallStatTile
import com.zhile.jizhang.ui.theme.SoftBg
import com.zhile.jizhang.ui.theme.StatusChip
import com.zhile.jizhang.ui.theme.TextPrimary
import com.zhile.jizhang.ui.theme.TextSecondary
import com.zhile.jizhang.ui.theme.TextTertiary
import com.zhile.jizhang.ui.theme.AmberSoft
import com.zhile.jizhang.ui.theme.GreenSoft
import com.zhile.jizhang.ui.theme.RedSoft
import com.zhile.jizhang.ui.theme.PrimarySoft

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

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(ScreenPadding)) {
        PageHeader(
            title = "现金流水",
            subtitle = "只统计实际收付的现金：已到账回款、已付成本、已付佣金、已付运营成本与退款",
            onBack = onBack,
        )
        AppCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallStatTile("现金收入", fmtMoney(cashIn), Modifier.weight(1f))
                SmallStatTile("现金支出", fmtMoney(cashOut), Modifier.weight(1f))
                SmallStatTile("净现金流", fmtMoney(cashIn - cashOut), Modifier.weight(1f), valueColor = if (cashIn - cashOut < 0L) Red else TextPrimary)
            }
            Text(
                "利润 ≠ 现金：平台待放款、客户待付款还没到账不算现金收入；未付佣金、未付成本、未付运营费用计入利润但不计入现金支出。",
                fontSize = 11.sp, color = TextTertiary, lineHeight = 15.sp, modifier = Modifier.padding(top = 8.dp),
            )
        }
        SectionHeader("流水明细（${flows.size} 条）")
        if (flows.isEmpty()) {
            Text("暂无现金流水。", fontSize = 13.sp, color = TextSecondary)
        } else {
            for (f in flows) {
                val (fg, bg) = when (f.kind) {
                    CashFlowKind.INCOME -> Green to GreenSoft
                    CashFlowKind.REFUND -> Amber to AmberSoft
                    CashFlowKind.COST -> Red to RedSoft
                    CashFlowKind.COMMISSION -> Primary to PrimarySoft
                    else -> TextSecondary to SoftBg
                }
                AppCard(modifier = Modifier.padding(bottom = 8.dp), padding = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusChip(
                            when (f.kind) {
                                CashFlowKind.INCOME -> "回款到账"
                                CashFlowKind.REFUND -> "退款"
                                CashFlowKind.COST -> "成本支出"
                                CashFlowKind.COMMISSION -> "佣金支出"
                                else -> "运营费用"
                            },
                            fg, bg,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            (if (f.amountCents > 0L) "+" else "−") + fmtMoney(kotlin.math.abs(f.amountCents)),
                            fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                            color = if (f.amountCents > 0L) Green else Red,
                        )
                    }
                    Text(f.title, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = TextPrimary, modifier = Modifier.padding(top = 4.dp))
                    Text(
                        "${f.date}${if (f.sub.isNotBlank()) " · ${f.sub}" else ""}",
                        fontSize = 12.sp, color = TextSecondary, modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
