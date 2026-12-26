package com.zhile.jizhang.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhile.jizhang.data.Account
import com.zhile.jizhang.data.AccountCalc
import com.zhile.jizhang.data.AccountStatus
import com.zhile.jizhang.data.LedgerStore
import com.zhile.jizhang.data.calcAccount
import com.zhile.jizhang.data.currentMonth
import com.zhile.jizhang.data.fmtMoney
import com.zhile.jizhang.ui.theme.Amber
import com.zhile.jizhang.ui.theme.AmberSoft
import com.zhile.jizhang.ui.theme.CardA
import com.zhile.jizhang.ui.theme.EmptyState
import com.zhile.jizhang.ui.theme.EntityRowA
import com.zhile.jizhang.ui.theme.Green
import com.zhile.jizhang.ui.theme.GreenSoft
import com.zhile.jizhang.ui.theme.HyperTopBar
import com.zhile.jizhang.ui.theme.MetricHeroCard
import com.zhile.jizhang.ui.theme.PrimaryButton
import com.zhile.jizhang.ui.theme.Red
import com.zhile.jizhang.ui.theme.SectionHeaderA
import com.zhile.jizhang.ui.theme.SoftBg
import com.zhile.jizhang.ui.theme.StatusPillA
import com.zhile.jizhang.ui.theme.TextPrimary
import com.zhile.jizhang.ui.theme.TextSecondary

@Composable
private fun accountStatusFg(status: String): Color = when (status) {
    AccountStatus.ACTIVE -> Green
    AccountStatus.PAUSED -> Amber
    else -> TextSecondary
}

@Composable
private fun accountStatusBg(status: String): Color = when (status) {
    AccountStatus.ACTIVE -> GreenSoft
    AccountStatus.PAUSED -> AmberSoft
    else -> SoftBg
}

@Composable
private fun signedColor(v: Long): Color = if (v > 0) Green else if (v < 0) Red else TextPrimary

@Composable
fun AccountsScreen(
    onOpenAccount: (String) -> Unit,
    onAddAccount: () -> Unit,
) {
    val accounts = LedgerStore.accounts
    val projects = LedgerStore.projects
    val orders = LedgerStore.orders
    val costs = LedgerStore.costs
    val payments = LedgerStore.payments
    val commissions = LedgerStore.commissions
    val refunds = LedgerStore.refunds
    val opCosts = LedgerStore.opCosts
    val month = remember { currentMonth() }

    val active = remember(accounts) { accounts.filter { it.deletedAt.isBlank() } }
    val calcs = remember(active, projects, orders, costs, payments, commissions, refunds, opCosts, month) {
        active.map { a -> a to calcAccount(a, projects, orders, costs, payments, commissions, refunds, opCosts, month) }
    }
    val totalBusiness = calcs.sumOf { it.second.businessProfitCents }
    val totalMonthBusiness = calcs.sumOf { it.second.monthBusinessProfitCents }
    val totalMonthOp = calcs.sumOf { it.second.monthOpCostCents }
    val totalUnpaid = calcs.sumOf { it.second.opCostUnpaidCents }

    Column(Modifier.fillMaxSize()) {
        HyperTopBar(
            title = "账号",
            subtitle = if (active.isEmpty()) "账号 → 项目 → 订单；运营成本只记在账号下" else "共 ${active.size} 个账号",
            actions = { PrimaryButton("新建账号", onAddAccount, compact = true) },
        )
        if (active.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                EmptyState(
                    icon = Icons.Outlined.ManageAccounts,
                    title = "还没有账号",
                    subtitle = "每个账号可以管理多个项目，并单独记录补单、推广等运营成本；项目必须属于某个账号",
                    actionText = "新建账号",
                    onAction = onAddAccount,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "summary") {
                    Column {
                        MetricHeroCard(
                            title = "本月经营利润（全部账号）",
                            amountText = fmtMoney(totalMonthBusiness),
                            subtitle = "${month} · 已扣本月运营成本 · 共 ${active.size} 个账号",
                            stats = listOf(
                                Triple("本月运营成本", fmtMoney(totalMonthOp), Color.White),
                                Triple("待付运营成本", fmtMoney(totalUnpaid), if (totalUnpaid > 0) Color(0xFFFCD34D) else Color.White),
                                Triple("累计经营利润", fmtMoney(totalBusiness), if (totalBusiness >= 0) Color(0xFF6EE7B7) else Color(0xFFFDA4AF)),
                            ),
                        )
                        Text(
                            "运营成本不重复扣：各账号经营利润相加即为整体经营利润；项目与订单不扣账号运营成本。",
                            color = TextSecondary,
                            fontSize = 11.5.sp,
                            lineHeight = 17.sp,
                            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp),
                        )
                    }
                }
                item(key = "list_title") {
                    SectionHeaderA(
                        icon = Icons.Outlined.ManageAccounts,
                        title = "全部账号（${active.size}）",
                        action = null,
                        modifier = Modifier.padding(top = 0.dp, bottom = 0.dp),
                    )
                }
                itemsIndexed(calcs, key = { _, item -> item.first.id }) { _, item ->
                    AccountCard(
                        account = item.first,
                        calc = item.second,
                        onClick = { onOpenAccount(item.first.id) },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AccountCard(
    account: Account,
    calc: AccountCalc,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CardA(modifier = modifier, onClick = onClick) {
        EntityRowA(
            shortLabel = account.name.ifBlank { "账号" },
            title = account.name.ifBlank { "未命名账号" },
            tag = null,
            valueText = fmtMoney(calc.monthBusinessProfitCents),
            valueColor = signedColor(calc.monthBusinessProfitCents),
            metaLeft = "${account.code.ifBlank { "未编号" }} · 启用 ${account.startDate.ifBlank { "未填" }}",
            metaRight = "项目 ${calc.projectCount} 个",
            onClick = onClick,
            showDivider = true,
        )
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusPillA(AccountStatus.label(account.status), accountStatusFg(account.status), accountStatusBg(account.status))
            Spacer(Modifier.width(8.dp))
            Text(
                "本月单利 ${fmtMoney(calc.monthOrderProfitCents)} · 运营 ${fmtMoney(calc.monthOpCostCents)} · 累计经营 ${fmtMoney(calc.businessProfitCents)}",
                color = TextSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
