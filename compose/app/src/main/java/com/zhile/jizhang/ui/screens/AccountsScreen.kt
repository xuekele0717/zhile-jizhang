package com.zhile.jizhang.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhile.jizhang.data.AccountStatus
import com.zhile.jizhang.data.LedgerStore
import com.zhile.jizhang.data.calcAccount
import com.zhile.jizhang.data.currentMonth
import com.zhile.jizhang.data.fmtMoney
import com.zhile.jizhang.ui.theme.Amber
import com.zhile.jizhang.ui.theme.AmberSoft
import com.zhile.jizhang.ui.theme.AppCard
import com.zhile.jizhang.ui.theme.EmptyState
import com.zhile.jizhang.ui.theme.Green
import com.zhile.jizhang.ui.theme.GreenSoft
import com.zhile.jizhang.ui.theme.PageHeader
import com.zhile.jizhang.ui.theme.PrimaryButton
import com.zhile.jizhang.ui.theme.Red
import com.zhile.jizhang.ui.theme.SmallStatTile
import com.zhile.jizhang.ui.theme.SoftBg
import com.zhile.jizhang.ui.theme.StatusChip
import com.zhile.jizhang.ui.theme.TextPrimary
import com.zhile.jizhang.ui.theme.TextSecondary
import com.zhile.jizhang.ui.theme.TextTertiary

@Composable
private fun incomeColor(v: Long) = when {
    v > 0L -> Green
    v < 0L -> Red
    else -> TextPrimary
}

@Composable
fun AccountsScreen(onOpenAccount: (String) -> Unit, onAddAccount: () -> Unit) {
    val accounts = LedgerStore.activeAccounts()
    val projects = LedgerStore.activeProjects()
    val orders = LedgerStore.activeOrders()
    val costs = LedgerStore.costs
    val payments = LedgerStore.payments
    val commissions = LedgerStore.commissions
    val refunds = LedgerStore.refunds
    val opCosts = LedgerStore.opCosts
    val month = currentMonth()
    var expanded by remember { mutableStateOf<String?>(null) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            PageHeader(
                title = "账号",
                subtitle = "账号 → 项目 → 订单；运营成本只记在账号下",
                actions = { PrimaryButton("新建账号", onAddAccount, compact = true) },
            )
        }
        if (accounts.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Outlined.ManageAccounts,
                    title = "还没有账号",
                    subtitle = "每个账号可以管理多个项目，并单独记录补单、推广等运营成本；项目必须属于某个账号。",
                    actionText = "新建账号",
                    onAction = onAddAccount,
                )
            }
        } else {
            val calcs = accounts.map {
                calcAccount(it, projects, orders, costs, payments, commissions, refunds, opCosts, month)
            }
            val totalBusiness = calcs.sumOf { it.businessProfitCents }
            val monthBusiness = calcs.sumOf { it.monthBusinessProfitCents }
            val totalOp = calcs.sumOf { it.totalOpCostCents }
            val monthOp = calcs.sumOf { it.monthOpCostCents }
            val unpaidOp = calcs.sumOf { it.opCostUnpaidCents }
            item {
                AppCard(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Text("全部账号汇总", fontSize = 13.sp, color = TextSecondary, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallStatTile("本月经营利润", fmtMoney(monthBusiness), Modifier.weight(1f), incomeColor(monthBusiness))
                        SmallStatTile("账号经营利润合计", fmtMoney(totalBusiness), Modifier.weight(1f), incomeColor(totalBusiness))
                    }
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallStatTile("账号数", accounts.size.toString(), Modifier.weight(1f))
                        SmallStatTile("本月运营成本", fmtMoney(monthOp), Modifier.weight(1f))
                        SmallStatTile("待付运营成本", fmtMoney(unpaidOp), Modifier.weight(1f), if (unpaidOp > 0L) Amber else TextSecondary)
                    }
                    Text(
                        "累计运营成本 ${fmtMoney(totalOp)}；运营成本不重复扣：各账号经营利润相加即为整体经营利润。",
                        fontSize = 11.sp, color = TextSecondary, modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
            itemsIndexed(accounts, key = { _, a -> a.id }) { _, a ->
                val c = calcAccount(a, projects, orders, costs, payments, commissions, refunds, opCosts, month)
                AppCard(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    onClick = { onOpenAccount(a.id) },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(a.name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                        Spacer(Modifier.weight(1f))
                        StatusChip(
                            AccountStatus.label(a.status),
                            when (a.status) {
                                AccountStatus.ACTIVE -> Green
                                AccountStatus.PAUSED -> Amber
                                else -> TextSecondary
                            },
                            when (a.status) {
                                AccountStatus.ACTIVE -> GreenSoft
                                AccountStatus.PAUSED -> AmberSoft
                                else -> SoftBg
                            },
                        )
                    }
                    Text(
                        "${a.code} · 启用 ${a.startDate.ifBlank { "未填" }} · 项目 ${c.projectCount} 个",
                        fontSize = 12.sp, color = TextSecondary, modifier = Modifier.padding(top = 4.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallStatTile("本月经营利润", fmtMoney(c.monthBusinessProfitCents), Modifier.weight(1f), incomeColor(c.monthBusinessProfitCents))
                        SmallStatTile("账号经营利润（累计）", fmtMoney(c.businessProfitCents), Modifier.weight(1f), incomeColor(c.businessProfitCents))
                    }
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallStatTile("订单数", c.orderCount.toString(), Modifier.weight(1f))
                        SmallStatTile("本月运营成本", fmtMoney(c.monthOpCostCents), Modifier.weight(1f))
                        SmallStatTile("待付运营成本", fmtMoney(c.opCostUnpaidCents), Modifier.weight(1f), if (c.opCostUnpaidCents > 0L) Amber else TextSecondary)
                    }
                    Text(
                        "订单利润合计 ${fmtMoney(c.orderProfitTotalCents)} − 累计运营成本 ${fmtMoney(c.totalOpCostCents)}",
                        fontSize = 11.sp, color = TextTertiary, modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }
    }
}
