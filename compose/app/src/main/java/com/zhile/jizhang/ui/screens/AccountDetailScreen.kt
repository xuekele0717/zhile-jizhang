package com.zhile.jizhang.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import com.zhile.jizhang.data.OpCostType
import com.zhile.jizhang.data.OperatingCost
import com.zhile.jizhang.data.ProjectStatus
import com.zhile.jizhang.data.calcAccount
import com.zhile.jizhang.data.calcProject
import com.zhile.jizhang.data.currentMonth
import com.zhile.jizhang.data.fmtMoney
import com.zhile.jizhang.data.fmtRate
import com.zhile.jizhang.data.opCostAmount
import com.zhile.jizhang.ui.theme.Amber
import com.zhile.jizhang.ui.theme.AmberSoft
import com.zhile.jizhang.ui.theme.AppCard
import com.zhile.jizhang.ui.theme.ConfirmDialog
import com.zhile.jizhang.ui.theme.DangerButton
import com.zhile.jizhang.ui.theme.DividerLine
import com.zhile.jizhang.ui.theme.EmptyState
import com.zhile.jizhang.ui.theme.Green
import com.zhile.jizhang.ui.theme.GreenSoft
import com.zhile.jizhang.ui.theme.InfoRow
import com.zhile.jizhang.ui.theme.LinkText
import com.zhile.jizhang.ui.theme.PageHeader
import com.zhile.jizhang.ui.theme.Primary
import com.zhile.jizhang.ui.theme.PrimarySoft
import com.zhile.jizhang.ui.theme.Red
import com.zhile.jizhang.ui.theme.RedSoft
import com.zhile.jizhang.ui.theme.ScreenPadding
import com.zhile.jizhang.ui.theme.SecondaryButton
import com.zhile.jizhang.ui.theme.SectionHeader
import com.zhile.jizhang.ui.theme.SmallStatTile
import com.zhile.jizhang.ui.theme.SoftBg
import com.zhile.jizhang.ui.theme.StatusChip
import com.zhile.jizhang.ui.theme.TextPrimary
import com.zhile.jizhang.ui.theme.TextSecondary
import com.zhile.jizhang.ui.theme.TextTertiary
import com.zhile.jizhang.data.calcOrder

@Composable
fun AccountDetailScreen(
    accountId: String,
    onBack: () -> Unit,
    onEditAccount: () -> Unit,
    onOpenProject: (String) -> Unit,
    onAddProject: () -> Unit,
    onAddCost: (String?) -> Unit,
    onOpenOrder: (String) -> Unit,
) {
    val account = LedgerStore.accountById(accountId)
    if (account == null) {
        Column(Modifier.fillMaxSize()) {
            PageHeader("账号详情", onBack = onBack)
            EmptyState(Icons.Outlined.ManageAccounts, "账号不存在", "该账号可能已被删除。")
        }
        return
    }
    val projects = LedgerStore.activeProjects()
    val orders = LedgerStore.activeOrders()
    val costs = LedgerStore.costs
    val payments = LedgerStore.payments
    val commissions = LedgerStore.commissions
    val refunds = LedgerStore.refunds
    val opCosts = LedgerStore.opCosts
    val month = currentMonth()
    val c = calcAccount(account, projects, orders, costs, payments, commissions, refunds, opCosts, month)
    val myProjects = projects.filter { it.accountId == accountId }
    val myCosts = opCosts.filter { it.accountId == accountId && it.deletedAt.isBlank() }
    val sortedCosts = myCosts.sortedWith(compareByDescending<OperatingCost> { it.date }.thenByDescending { it.createdAt })

    var confirmDisable by remember { mutableStateOf(false) }
    var deleteCost by remember { mutableStateOf<OperatingCost?>(null) }
    var tip by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(ScreenPadding)) {
        PageHeader(
            title = account.name,
            subtitle = "${account.code} · 启用 ${account.startDate.ifBlank { "未填" }}",
            onBack = onBack,
            actions = { LinkText("编辑", onEditAccount) },
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusChip(
                AccountStatus.label(account.status),
                when (account.status) {
                    AccountStatus.ACTIVE -> Green
                    AccountStatus.PAUSED -> Amber
                    else -> TextSecondary
                },
                when (account.status) {
                    AccountStatus.ACTIVE -> GreenSoft
                    AccountStatus.PAUSED -> AmberSoft
                    else -> SoftBg
                },
            )
            Spacer(Modifier.width(10.dp))
            if (account.status == AccountStatus.ACTIVE) {
                SecondaryButton("暂停", {
                    LedgerStore.updateAccount(account.copy(status = AccountStatus.PAUSED))
                    tip = "账号已暂停"
                }, compact = true)
            } else if (account.status == AccountStatus.PAUSED) {
                SecondaryButton("恢复运营", {
                    LedgerStore.updateAccount(account.copy(status = AccountStatus.ACTIVE))
                    tip = "账号已恢复运营"
                }, compact = true)
            }
            if (account.status != AccountStatus.DISABLED) {
                Spacer(Modifier.width(8.dp))
                DangerButton("停用", { confirmDisable = true }, compact = true)
            }
        }
        if (account.status == AccountStatus.DISABLED) {
            Text("账号已停用：历史项目和订单仍可查看、统计，但不能再新增订单。", fontSize = 12.sp, color = TextSecondary, modifier = Modifier.padding(top = 6.dp))
        }
        if (account.note.isNotBlank()) {
            Text("备注：${account.note}", fontSize = 12.sp, color = TextSecondary, modifier = Modifier.padding(top = 6.dp))
        }
        tip?.let { Text(it, fontSize = 12.sp, color = Primary, modifier = Modifier.padding(top = 6.dp)) }

        SectionHeader("账号经营概览")
        AppCard {
            Text("账号经营利润（累计）", fontSize = 13.sp, color = TextSecondary, fontWeight = FontWeight.SemiBold)
            Text(
                fmtMoney(c.businessProfitCents),
                fontSize = 30.sp, fontWeight = FontWeight.Bold,
                color = when {
                    c.businessProfitCents > 0L -> Green
                    c.businessProfitCents < 0L -> Red
                    else -> TextPrimary
                },
                modifier = Modifier.padding(top = 2.dp),
            )
            Text(
                "订单利润合计 ${fmtMoney(c.orderProfitTotalCents)} − 累计运营成本 ${fmtMoney(c.totalOpCostCents)}",
                fontSize = 12.sp, color = TextSecondary, modifier = Modifier.padding(top = 2.dp),
            )
            Box(Modifier.fillMaxWidth().padding(vertical = 10.dp).height(1.dp).background(DividerLine))
            InfoRow("本月经营利润", fmtMoney(c.monthBusinessProfitCents), valueColor = if (c.monthBusinessProfitCents < 0L) Red else TextPrimary, bold = true)
            InfoRow("本月订单收入", fmtMoney(c.monthOrderIncomeCents))
            InfoRow("本月订单利润", fmtMoney(c.monthOrderProfitCents))
            InfoRow("本月运营成本合计", fmtMoney(c.monthOpCostCents))
            Box(Modifier.fillMaxWidth().padding(vertical = 10.dp).height(1.dp).background(DividerLine))
            InfoRow("预计利润（未结清）", fmtMoney(c.estimatedProfitCents))
            InfoRow("已结清利润", fmtMoney(c.settledProfitCents))
            InfoRow("已到账", fmtMoney(c.receivedCents))
            InfoRow("待回款", fmtMoney(c.receivableCents))
            InfoRow("平台待放款", fmtMoney(c.platformPendingCents))
            InfoRow("已垫付成本", fmtMoney(c.advancedCostCents))
            InfoRow("待付佣金", fmtMoney(c.commissionOwedCents))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallStatTile("项目数", c.projectCount.toString(), Modifier.weight(1f))
                SmallStatTile("订单数", c.orderCount.toString(), Modifier.weight(1f))
                SmallStatTile("进行中订单", c.activeOrderCount.toString(), Modifier.weight(1f))
            }
        }

        SectionHeader("运营成本统计")
        AppCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallStatTile("本月补单", fmtMoney(c.monthRepostCents), Modifier.weight(1f))
                SmallStatTile("本月推广", fmtMoney(c.monthPromoCents), Modifier.weight(1f))
                SmallStatTile("本月其他", fmtMoney(c.monthOtherCents), Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallStatTile("累计补单", fmtMoney(c.totalRepostCents), Modifier.weight(1f))
                SmallStatTile("累计推广", fmtMoney(c.totalPromoCents), Modifier.weight(1f))
                SmallStatTile("累计其他", fmtMoney(c.totalOtherCents), Modifier.weight(1f))
            }
            InfoRow("今日运营成本", fmtMoney(c.todayOpCostCents))
            InfoRow("本月运营成本合计", fmtMoney(c.monthOpCostCents), bold = true)
            InfoRow("累计运营成本合计", fmtMoney(c.totalOpCostCents), bold = true)
            InfoRow("已支付运营成本", fmtMoney(c.opCostPaidCents))
            InfoRow(
                "待支付运营成本",
                "${fmtMoney(c.opCostUnpaidCents)}（${c.opCostUnpaidCount} 笔）",
                valueColor = if (c.opCostUnpaidCents > 0L) Amber else TextSecondary,
            )
            Text("默认补单单价：¥${fmtRate(account.defaultRepostPriceCents / 100.0)}/次（只影响之后新增的补单记录）", fontSize = 11.sp, color = TextTertiary, modifier = Modifier.padding(top = 4.dp))
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionHeader("项目（${myProjects.size}）", Modifier.weight(1f))
            LinkText("+ 新建项目", onAddProject)
        }
        if (myProjects.isEmpty()) {
            Text("该账号下还没有项目，点右上角「+ 新建项目」添加。", fontSize = 13.sp, color = TextSecondary, modifier = Modifier.padding(bottom = 10.dp))
        } else {
            for (p in myProjects) {
                val pc = calcProject(p, LedgerStore.ordersOf(p.id), costs, payments, commissions, refunds)
                AppCard(
                    modifier = Modifier.padding(bottom = 8.dp),
                    onClick = { onOpenProject(p.id) },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(p.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                        Spacer(Modifier.weight(1f))
                        StatusChip(ProjectStatus.label(p.status), TextSecondary, SoftBg)
                    }
                    Text(
                        "${p.code.ifBlank { "未编号" }} · 订单 ${pc.orderCount} 笔 · 预计利润 ${fmtMoney(pc.estimatedProfitCents)} · 已结清利润 ${fmtMoney(pc.settledProfitCents)}",
                        fontSize = 12.sp, color = TextSecondary, modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionHeader("运营成本明细（${myCosts.size}）", Modifier.weight(1f))
            LinkText("+ 记一笔", { onAddCost(null) })
        }
        if (sortedCosts.isEmpty()) {
            Text("还没有运营成本记录。补单、推广、其他费用都记在这里，只归属本账号，不分摊到项目订单。", fontSize = 13.sp, color = TextSecondary, modifier = Modifier.padding(bottom = 10.dp))
        } else {
            for (oc in sortedCosts) {
                AppCard(
                    modifier = Modifier.padding(bottom = 8.dp),
                    onClick = { onAddCost(oc.id) },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusChip(
                            OpCostType.label(oc.type),
                            when (oc.type) {
                                OpCostType.REPOST -> Primary
                                OpCostType.PROMO -> Amber
                                else -> TextSecondary
                            },
                            when (oc.type) {
                                OpCostType.REPOST -> PrimarySoft
                                OpCostType.PROMO -> AmberSoft
                                else -> SoftBg
                            },
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            when (oc.type) {
                                OpCostType.REPOST -> "补单 ${oc.count} 次 × ¥${fmtRate(oc.unitPriceCents / 100.0)}"
                                OpCostType.PROMO -> (oc.channel.ifBlank { "推广" })
                                else -> oc.name.ifBlank { "其他费用" }
                            },
                            fontSize = 14.sp, fontWeight = FontWeight.Medium, color = TextPrimary, modifier = Modifier.weight(1f),
                        )
                        Text(
                            fmtMoney(opCostAmount(oc)),
                            fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                            color = if (oc.paid) TextPrimary else Amber,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                        Text(
                            "${oc.date} · ${if (oc.paid) "已支付" else "待支付"}${if (oc.note.isNotBlank()) " · ${oc.note}" else ""}",
                            fontSize = 12.sp, color = TextSecondary, modifier = Modifier.weight(1f),
                        )
                        LinkText("删除", { deleteCost = oc }, color = Red, fontSize = 12f)
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (confirmDisable) {
        ConfirmDialog(
            title = "停用账号",
            message = "停用后该账号下的项目和订单仍会保留并可查看、统计，但不能在该账号下新增订单。确定停用「${account.name}」吗？",
            onDismiss = { confirmDisable = false },
            onConfirm = {
                confirmDisable = false
                LedgerStore.updateAccount(account.copy(status = AccountStatus.DISABLED))
                tip = "账号已停用"
            },
            confirmText = "停用",
        )
    }
    val dc = deleteCost
    if (dc != null) {
        ConfirmDialog(
            title = "删除运营费用",
            message = "将删除 ${dc.date} 的「${OpCostType.label(dc.type)} ${fmtMoney(opCostAmount(dc))}」。删除后不再计入账号运营成本与经营利润。",
            onDismiss = { deleteCost = null },
            onConfirm = {
                LedgerStore.softDeleteOpCost(dc.id)
                deleteCost = null
                tip = "已删除该运营费用"
            },
        )
    }
}
