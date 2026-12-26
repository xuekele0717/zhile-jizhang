package com.zhile.jizhang.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ManageAccounts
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
import com.zhile.jizhang.data.Account
import com.zhile.jizhang.data.AccountCalc
import com.zhile.jizhang.data.AccountStatus
import com.zhile.jizhang.data.LedgerStore
import com.zhile.jizhang.data.calcAccount
import com.zhile.jizhang.data.currentMonth
import com.zhile.jizhang.data.fmtMoney
import com.zhile.jizhang.ui.theme.Amber
import com.zhile.jizhang.ui.theme.AmberSoft
import com.zhile.jizhang.ui.theme.CardBg
import com.zhile.jizhang.ui.theme.EmptyState
import com.zhile.jizhang.ui.theme.Green
import com.zhile.jizhang.ui.theme.GreenSoft
import com.zhile.jizhang.ui.theme.HyperDivider
import com.zhile.jizhang.ui.theme.HyperGroup
import com.zhile.jizhang.ui.theme.HyperSectionTitle
import com.zhile.jizhang.ui.theme.HyperTopBar
import com.zhile.jizhang.ui.theme.MetricCell
import com.zhile.jizhang.ui.theme.PrimaryButton
import com.zhile.jizhang.ui.theme.Red
import com.zhile.jizhang.ui.theme.SoftBg
import com.zhile.jizhang.ui.theme.StatusChip
import com.zhile.jizhang.ui.theme.TextPrimary
import com.zhile.jizhang.ui.theme.TextSecondary
import com.zhile.jizhang.ui.theme.TextTertiary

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
            ) {
                item(key = "summary") {
                    HyperSectionTitle("全部账号汇总")
                    HyperGroup(Modifier.padding(horizontal = 16.dp)) {
                        Row(
                            Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            MetricCell(
                                "本月经营利润",
                                fmtMoney(totalMonthBusiness),
                                Modifier.weight(1f),
                                valueColor = signedColor(totalMonthBusiness),
                                hint = if (totalUnpaid > 0) null else "已扣除本月运营成本",
                            )
                            MetricCell(
                                "账号经营利润合计",
                                fmtMoney(totalBusiness),
                                Modifier.weight(1f),
                                valueColor = signedColor(totalBusiness),
                                hint = "累计（已扣累计运营成本）",
                            )
                        }
                        HyperDivider()
                        Row(
                            Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            MetricCell("本月运营成本", fmtMoney(totalMonthOp), Modifier.weight(1f))
                            MetricCell(
                                "待付运营成本",
                                fmtMoney(totalUnpaid),
                                Modifier.weight(1f),
                                valueColor = if (totalUnpaid > 0) Amber else TextPrimary,
                                hint = if (totalUnpaid > 0) "计入利润，未计入现金支出" else null,
                            )
                        }
                        HyperDivider()
                        Text(
                            "运营成本不重复扣：各账号经营利润相加即为整体经营利润；项目与订单不扣账号运营成本。",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        )
                    }
                }
                item(key = "list_title") { HyperSectionTitle("全部账号（${active.size}）") }
                itemsIndexed(calcs, key = { _, item -> item.first.id }) { _, item ->
                    AccountCard(
                        account = item.first,
                        calc = item.second,
                        onClick = { onOpenAccount(item.first.id) },
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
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
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CardBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                account.name.ifBlank { "未命名账号" },
                color = TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            StatusChip(AccountStatus.label(account.status), accountStatusFg(account.status), accountStatusBg(account.status))
        }
        Spacer(Modifier.height(3.dp))
        Text(
            "${account.code} · 启用 ${account.startDate.ifBlank { "未填" }} · 项目 ${calc.projectCount} 个",
            color = TextSecondary,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricCell("本月订单利润", fmtMoney(calc.monthOrderProfitCents), Modifier.weight(1f))
            MetricCell("本月运营成本", fmtMoney(calc.monthOpCostCents), Modifier.weight(1f))
            MetricCell(
                "本月经营利润",
                fmtMoney(calc.monthBusinessProfitCents),
                Modifier.weight(1f),
                valueColor = signedColor(calc.monthBusinessProfitCents),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "订单利润合计 ${fmtMoney(calc.orderProfitTotalCents)} · 累计运营成本 ${fmtMoney(calc.totalOpCostCents)} · 累计经营利润 ${fmtMoney(calc.businessProfitCents)}",
            color = TextTertiary,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
        )
    }
}
