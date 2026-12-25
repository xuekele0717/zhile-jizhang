package com.zhile.jizhang.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhile.jizhang.data.Biz
import com.zhile.jizhang.data.CommissionMode
import com.zhile.jizhang.data.CommissionPayment
import com.zhile.jizhang.data.CostRecord
import com.zhile.jizhang.data.FundStatus
import com.zhile.jizhang.data.LedgerStore
import com.zhile.jizhang.data.PaymentRecord
import com.zhile.jizhang.data.PaymentType
import com.zhile.jizhang.data.RefundRecord
import com.zhile.jizhang.data.accountNameOf
import com.zhile.jizhang.data.calcOrder
import com.zhile.jizhang.data.centsToPlain
import com.zhile.jizhang.data.effectiveFee
import com.zhile.jizhang.data.fmtMoney
import com.zhile.jizhang.data.fmtRate
import com.zhile.jizhang.data.normDateOr
import com.zhile.jizhang.data.nowStamp
import com.zhile.jizhang.data.parseYuanToCents
import com.zhile.jizhang.data.today
import com.zhile.jizhang.ui.theme.Amber
import com.zhile.jizhang.ui.theme.AmberSoft
import com.zhile.jizhang.ui.theme.AppCard
import com.zhile.jizhang.ui.theme.AppDialog
import com.zhile.jizhang.ui.theme.BizChip
import com.zhile.jizhang.ui.theme.ConfirmDialog
import com.zhile.jizhang.ui.theme.DangerButton
import com.zhile.jizhang.ui.theme.EmptyState
import com.zhile.jizhang.ui.theme.FundChip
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
import com.zhile.jizhang.ui.theme.Segmented
import com.zhile.jizhang.ui.theme.SmallStatTile
import com.zhile.jizhang.ui.theme.SoftBg
import com.zhile.jizhang.ui.theme.StatusChip
import com.zhile.jizhang.ui.theme.TextPrimary
import com.zhile.jizhang.ui.theme.TextSecondary
import com.zhile.jizhang.ui.theme.TextTertiary
import com.zhile.jizhang.ui.theme.ZhileDateField
import com.zhile.jizhang.ui.theme.ZhileDropdown
import com.zhile.jizhang.ui.theme.ZhileField
import com.zhile.jizhang.data.newId

@Composable
fun OrderDetailScreen(
    orderId: String,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDeleted: () -> Unit,
) {
    val order = LedgerStore.orderById(orderId)
    if (order == null) {
        Column(Modifier.fillMaxSize()) {
            PageHeader("订单详情", onBack = onBack)
            EmptyState(Icons.Outlined.ReceiptLong, "订单不存在", "该订单可能已被删除，返回订单列表看看。")
        }
        return
    }
    val costs = LedgerStore.costsOf(orderId)
    val payments = LedgerStore.paymentsOf(orderId)
    val commissions = LedgerStore.commissionsOf(orderId)
    val refunds = LedgerStore.refundsOf(orderId)
    val calc = calcOrder(order, costs, payments, commissions, refunds)
    val project = LedgerStore.projectById(order.projectId)
    val projectLabel = "${accountNameOf(project?.accountId.orEmpty(), LedgerStore.accounts)} · ${project?.name ?: "未知项目"}"

    var showAddPayment by remember { mutableStateOf(false) }
    var paymentEdit by remember { mutableStateOf<PaymentRecord?>(null) }
    var showAddCost by remember { mutableStateOf(false) }
    var costEdit by remember { mutableStateOf<CostRecord?>(null) }
    var showAddCommission by remember { mutableStateOf(false) }
    var commissionEdit by remember { mutableStateOf<CommissionPayment?>(null) }
    var showAddRefund by remember { mutableStateOf(false) }
    var refundEdit by remember { mutableStateOf<RefundRecord?>(null) }
    var deletePayment by remember { mutableStateOf<PaymentRecord?>(null) }
    var deleteCost by remember { mutableStateOf<CostRecord?>(null) }
    var deleteCommission by remember { mutableStateOf<CommissionPayment?>(null) }
    var deleteRefund by remember { mutableStateOf<RefundRecord?>(null) }
    var confirmDeleteOrder by remember { mutableStateOf(false) }
    var tip by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(ScreenPadding)) {
        PageHeader(
            title = order.name.ifBlank { "未命名订单" },
            subtitle = order.id,
            onBack = onBack,
            actions = { LinkText("编辑", onEdit) },
        )
        tip?.let { Text(it, fontSize = 12.sp, color = Primary, modifier = Modifier.padding(bottom = 6.dp)) }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            BizChip(order.bizStatus)
            FundChip(calc.fund.status)
            StatusChip("佣金 ${fmtMoney(calc.commission.dueCents)}", TextSecondary, SoftBg)
            if (calc.countedSettled) StatusChip("已计入已结清", Green, GreenSoft)
        }
        Spacer(Modifier.height(8.dp))

        AppCard {
            InfoRow("订单编号", order.id)
            InfoRow("所属项目", projectLabel)
            InfoRow("客户名称", order.customer.ifBlank { "未填写" })
            InfoRow("订单类别", order.category.ifBlank { "未分类" })
            InfoRow("创建日期", order.createdAt)
            InfoRow("交付日期", order.deliveredAt.ifBlank { "未填写" })
            InfoRow("佣金方式", if (order.commissionMode == CommissionMode.MANUAL) "手动金额" else "按比例 ${fmtRate(order.commissionRate)}（基数 ${fmtMoney(order.costBaseCents)}）")
            if (order.note.isNotBlank()) InfoRow("备注", order.note)
        }

        SectionHeader("业务进度")
        AppCard {
            ZhileDropdown(
                label = "",
                value = Biz.label(order.bizStatus),
                options = Biz.all.map { it to Biz.label(it) },
                onSelect = { st ->
                    LedgerStore.updateOrder(order.copy(bizStatus = st))
                    tip = "业务状态已更新为「${Biz.label(st)}」"
                },
            )
            Text(
                "业务进度：已下单 → 制作中 → 待交付 → 已交付 → 已完成；业务进度与资金进度、佣金状态互相独立。",
                fontSize = 11.sp, color = TextTertiary, lineHeight = 15.sp, modifier = Modifier.padding(top = 6.dp),
            )
            if (order.bizStatus == Biz.CANCELLED) {
                Text("已取消订单不计入利润、回款与待办统计，但记录全部保留；可恢复为已下单。", fontSize = 12.sp, color = Amber, modifier = Modifier.padding(top = 6.dp))
                SecondaryButton("恢复订单", {
                    LedgerStore.updateOrder(order.copy(bizStatus = Biz.ORDERED))
                    tip = "订单已恢复为已下单"
                }, Modifier.padding(top = 8.dp), compact = true)
            } else {
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (order.bizStatus != Biz.COMPLETED) {
                        SecondaryButton("标记已完成", {
                            LedgerStore.updateOrder(order.copy(bizStatus = Biz.COMPLETED))
                            tip = "订单业务已完成；利润仍按回款口径区分预计/已结清"
                        }, compact = true)
                    }
                    if (order.bizStatus != Biz.CANCELLED) {
                        DangerButton("取消订单", {
                            LedgerStore.updateOrder(order.copy(bizStatus = Biz.CANCELLED))
                            tip = "订单已取消：不再计入利润与统计，记录保留"
                        }, compact = true)
                    }
                }
            }
        }

        SectionHeader("资金与利润")
        AppCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallStatTile("合同金额", fmtMoney(order.contractCents), Modifier.weight(1f))
                SmallStatTile("已到账", fmtMoney(calc.fund.netReceivedCents), Modifier.weight(1f), hint = "扣手续费/退款")
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallStatTile("客户待付款", fmtMoney(calc.fund.customerDueCents), Modifier.weight(1f), hint = "合同−已到账−待放款+退款")
                SmallStatTile("平台待放款", fmtMoney(calc.fund.platformPendingCents), Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallStatTile("已退款", fmtMoney(calc.fund.refundCents), Modifier.weight(1f), valueColor = if (calc.fund.refundCents > 0L) Red else TextPrimary)
                SmallStatTile("待付佣金", fmtMoney(calc.commission.unpaidCents), Modifier.weight(1f))
            }
            InfoRow("预计总成本", fmtMoney(calc.cost.expectedCents) + if (costs.isEmpty()) "（订单预计）" else "（成本明细）")
            InfoRow("已支付成本", fmtMoney(calc.cost.paidCents))
            InfoRow("待支付成本", fmtMoney(calc.cost.unpaidCents))
            InfoRow("应计佣金", fmtMoney(calc.commission.dueCents))
            InfoRow("已付佣金", fmtMoney(calc.commission.paidCents))
            InfoRow("平台手续费（已到账部分）", fmtMoney(calc.fund.platformFeeCents))
            InfoRow(
                if (calc.countedSettled) "已结清利润" else "预计利润",
                fmtMoney(if (calc.countedSettled) calc.settledProfitCents else calc.estimatedProfitCents),
                valueColor = (if (calc.countedSettled) calc.settledProfitCents else calc.estimatedProfitCents).let { if (it < 0L) Red else TextPrimary },
                bold = true,
            )
            Text(
                if (calc.countedSettled) {
                    "已结清：已完整回款且无退款。已结清利润 = 合同额 − 已支付成本 − 应计佣金 − 平台手续费。"
                } else {
                    "未结清：只计入预计利润，不计入已结清利润。预计利润 = 合同额 − 退款 − 预计总成本 − 应计佣金 − 平台手续费；未收到的佣金也计入利润。"
                },
                fontSize = 11.sp, color = TextTertiary, lineHeight = 15.sp, modifier = Modifier.padding(top = 6.dp),
            )
            if (calc.fund.status == FundStatus.REFUNDED) {
                Text("该订单有退款记录，所以不计入已结清利润；实际利润已按退款金额调减。", fontSize = 12.sp, color = Red, modifier = Modifier.padding(top = 4.dp))
            }
        }

        // ---------- 回款记录 ----------
        SectionHeader("回款记录", action = { LinkText("+ 添加收款", { showAddPayment = true }) })
        if (payments.isEmpty()) {
            Text("还没有回款记录。支持一次性收款、定金+尾款多次收款，以及平台交易（客户付款 → 平台待放款 → 平台放款扣手续费 → 实际到账）。", fontSize = 12.sp, color = TextSecondary, modifier = Modifier.padding(bottom = 6.dp))
        } else {
            payments.forEach { p ->
                PaymentRow(
                    p = p,
                    releaseHint = p.type == PaymentType.PLATFORM && !p.received,
                    onRelease = { paymentEdit = p },
                    onEdit = { paymentEdit = p },
                    onDelete = { deletePayment = p },
                )
            }
        }

        // ---------- 退款记录 ----------
        SectionHeader("退款记录", action = { LinkText("+ 登记退款", { showAddRefund = true }) })
        if (refunds.isEmpty()) {
            Text("没有退款记录。", fontSize = 12.sp, color = TextSecondary, modifier = Modifier.padding(bottom = 6.dp))
        } else {
            refunds.forEach { r ->
                AppCard(modifier = Modifier.padding(bottom = 8.dp), padding = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusChip("退款", Amber, AmberSoft)
                        Spacer(Modifier.width(8.dp))
                        Text(r.channel.ifBlank { "退款" }, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = TextPrimary, modifier = Modifier.weight(1f))
                        Text("−${fmtMoney(r.amountCents)}", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Red)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                        Text("${r.date}${if (r.note.isNotBlank()) " · ${r.note}" else ""}", fontSize = 12.sp, color = TextSecondary, modifier = Modifier.weight(1f))
                        LinkText("编辑", { refundEdit = r }, fontSize = 12f)
                        Spacer(Modifier.width(10.dp))
                        LinkText("删除", { deleteRefund = r }, color = Red, fontSize = 12f)
                    }
                }
            }
        }

        // ---------- 成本记录 ----------
        SectionHeader("成本记录", action = { LinkText("+ 添加成本", { showAddCost = true }) })
        if (costs.isEmpty()) {
            Text("还没有成本明细。可追加多笔成本；已支付的计入实际支出，待支付的不计入实际支出。${if (order.expectedCostCents > 0L) "没有明细时按订单上的预计总成本 ${fmtMoney(order.expectedCostCents)} 计。" else ""}", fontSize = 12.sp, color = TextSecondary, modifier = Modifier.padding(bottom = 6.dp))
        } else {
            costs.forEach { c ->
                AppCard(modifier = Modifier.padding(bottom = 8.dp), padding = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(c.name.ifBlank { "成本" }, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = TextPrimary, modifier = Modifier.weight(1f))
                        Text(fmtMoney(c.amountCents), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                        StatusChip(if (c.paid) "已支付" else "待支付", if (c.paid) Green else Amber, if (c.paid) GreenSoft else AmberSoft)
                        Text(
                            " ${c.payDate.ifBlank { "未填日期" }}${if (c.note.isNotBlank()) " · ${c.note}" else ""}",
                            fontSize = 12.sp, color = TextSecondary, modifier = Modifier.weight(1f),
                        )
                        LinkText(if (c.paid) "标记待付" else "标记已付", {
                            LedgerStore.updateCost(
                                c.copy(paid = !c.paid, payDate = if (!c.paid) c.payDate.ifBlank { today() } else c.payDate)
                            )
                        }, fontSize = 12f)
                        Spacer(Modifier.width(10.dp))
                        LinkText("编辑", { costEdit = c }, fontSize = 12f)
                        Spacer(Modifier.width(10.dp))
                        LinkText("删除", { deleteCost = c }, color = Red, fontSize = 12f)
                    }
                }
            }
        }

        // ---------- 佣金记录 ----------
        SectionHeader("佣金支付记录", action = { LinkText("+ 登记佣金支付", { showAddCommission = true }) })
        AppCard(modifier = Modifier.padding(bottom = 8.dp), padding = 12.dp) {
            InfoRow("应计佣金", fmtMoney(calc.commission.dueCents))
            InfoRow("已付佣金", fmtMoney(calc.commission.paidCents))
            InfoRow("待付佣金", fmtMoney(calc.commission.unpaidCents))
            Text(
                if (order.commissionMode == CommissionMode.MANUAL) {
                    "手动佣金：${fmtMoney(order.manualCommissionCents)}。"
                } else {
                    "按比例：(${fmtMoney(order.contractCents)} 合同 − ${fmtMoney(order.costBaseCents)} 成本基数) × ${fmtRate(order.commissionRate)} = ${fmtMoney(calc.commission.dueCents)}（负数按 0 计）。"
                } + " 佣金未付清也计入利润；已保存的支付记录不受比例修改影响。",
                fontSize = 11.sp, color = TextTertiary, lineHeight = 15.sp, modifier = Modifier.padding(top = 4.dp),
            )
        }
        if (commissions.isEmpty()) {
            Text("还没有佣金支付记录。", fontSize = 12.sp, color = TextSecondary, modifier = Modifier.padding(bottom = 6.dp))
        } else {
            commissions.forEach { cm ->
                AppCard(modifier = Modifier.padding(bottom = 8.dp), padding = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(cm.payDate.ifBlank { "未填日期" }, fontSize = 13.sp, color = TextSecondary, modifier = Modifier.weight(1f))
                        Text("−${fmtMoney(cm.amountCents)}", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                        Text(cm.note.ifBlank { "佣金支付" }, fontSize = 12.sp, color = TextSecondary, modifier = Modifier.weight(1f))
                        LinkText("编辑", { commissionEdit = cm }, fontSize = 12f)
                        Spacer(Modifier.width(10.dp))
                        LinkText("删除", { deleteCommission = cm }, color = Red, fontSize = 12f)
                    }
                }
            }
        }

        SectionHeader("危险操作")
        DangerButton(
            text = "删除订单",
            onClick = { confirmDeleteOrder = true },
            modifier = Modifier.fillMaxWidth(),
            compact = false,
        )
        Text(
            "删除为软删除：订单及其成本、回款、佣金、退款记录不再计入统计，但数据仍保留在本机账本中。",
            fontSize = 11.sp, color = TextTertiary, lineHeight = 15.sp, modifier = Modifier.padding(top = 6.dp, bottom = 24.dp),
        )
    }

    if (confirmDeleteOrder) {
        ConfirmDialog(
            title = "删除订单",
            message = "将删除订单「${order.name}」及其 ${costs.size} 条成本、${payments.size} 条回款、${commissions.size} 条佣金、${refunds.size} 条退款记录（软删除，保留数据但不再计入统计）。确定删除吗？",
            onDismiss = { confirmDeleteOrder = false },
            onConfirm = {
                confirmDeleteOrder = false
                LedgerStore.softDeleteOrder(order.id)
                onDeleted()
            },
        )
    }

    if (showAddPayment) {
        PaymentDialog(order, null, onDismiss = { showAddPayment = false }) { p ->
            LedgerStore.addPayment(p)
            showAddPayment = false
            tip = if (p.type == PaymentType.PLATFORM && !p.received) "已记录平台收款，资金状态：平台待放款" else "已保存回款记录"
        }
    }
    val pe = paymentEdit
    if (pe != null) {
        PaymentDialog(order, pe, onDismiss = { paymentEdit = null }) { p ->
            LedgerStore.updatePayment(p)
            paymentEdit = null
            tip = "回款记录已更新"
        }
    }
    if (showAddCost) {
        CostDialog(order, null, onDismiss = { showAddCost = false }) { c ->
            LedgerStore.addCost(c)
            showAddCost = false
            tip = "已添加成本记录；预计成本以成本明细合计为准"
        }
    }
    val ce = costEdit
    if (ce != null) {
        CostDialog(order, ce, onDismiss = { costEdit = null }) { c ->
            LedgerStore.updateCost(c)
            costEdit = null
            tip = "成本记录已更新"
        }
    }
    if (showAddCommission) {
        CommissionDialog(order, null, onDismiss = { showAddCommission = false }) { c ->
            LedgerStore.addCommission(c)
            showAddCommission = false
            tip = "已登记佣金支付"
        }
    }
    val cme = commissionEdit
    if (cme != null) {
        CommissionDialog(order, cme, onDismiss = { commissionEdit = null }) { c ->
            LedgerStore.updateCommission(c)
            commissionEdit = null
            tip = "佣金支付记录已更新"
        }
    }
    if (showAddRefund) {
        RefundDialog(order, null, onDismiss = { showAddRefund = false }) { r ->
            LedgerStore.addRefund(r)
            showAddRefund = false
            tip = "已登记退款；该订单不计入已结清利润"
        }
    }
    val re = refundEdit
    if (re != null) {
        RefundDialog(order, re, onDismiss = { refundEdit = null }) { r ->
            LedgerStore.updateRefund(r)
            refundEdit = null
            tip = "退款记录已更新"
        }
    }
    deletePayment?.let { p ->
        ConfirmDialog(
            title = "删除回款记录",
            message = "将删除 ${p.date} 的${if (p.type == PaymentType.PLATFORM) "平台" else "直接"}收款 ${fmtMoney(p.amountCents)}，删除后不再计入回款与利润统计。",
            onDismiss = { deletePayment = null },
            onConfirm = {
                LedgerStore.softDeletePayment(p.id)
                deletePayment = null
                tip = "已删除回款记录"
            },
        )
    }
    deleteCost?.let { c ->
        ConfirmDialog(
            title = "删除成本记录",
            message = "将删除成本「${c.name}」${fmtMoney(c.amountCents)}，删除后不再计入成本与利润。",
            onDismiss = { deleteCost = null },
            onConfirm = {
                LedgerStore.softDeleteCost(c.id)
                deleteCost = null
                tip = "已删除成本记录"
            },
        )
    }
    deleteCommission?.let { c ->
        ConfirmDialog(
            title = "删除佣金支付记录",
            message = "将删除 ${c.payDate} 的佣金支付 ${fmtMoney(c.amountCents)}，删除后待付佣金会相应增加。",
            onDismiss = { deleteCommission = null },
            onConfirm = {
                LedgerStore.softDeleteCommission(c.id)
                deleteCommission = null
                tip = "已删除佣金支付记录"
            },
        )
    }
    deleteRefund?.let { r ->
        ConfirmDialog(
            title = "删除退款记录",
            message = "将删除 ${r.date} 的退款 ${fmtMoney(r.amountCents)}，删除后订单资金与利润会重新计算。",
            onDismiss = { deleteRefund = null },
            onConfirm = {
                LedgerStore.softDeleteRefund(r.id)
                deleteRefund = null
                tip = "已删除退款记录"
            },
        )
    }
}

@Composable
private fun PaymentRow(
    p: PaymentRecord,
    releaseHint: Boolean,
    onRelease: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    AppCard(modifier = Modifier.padding(bottom = 8.dp), padding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusChip(
                if (p.type == PaymentType.PLATFORM) "平台收款" else "直接收款",
                if (p.type == PaymentType.PLATFORM) Primary else Green,
                if (p.type == PaymentType.PLATFORM) PrimarySoft else GreenSoft,
            )
            Spacer(Modifier.width(6.dp))
            StatusChip(
                if (p.received) "已到账" else if (p.type == PaymentType.PLATFORM) "平台待放款" else "未到账",
                if (p.received) Green else Amber,
                if (p.received) GreenSoft else AmberSoft,
            )
            Spacer(Modifier.weight(1f))
            Text(fmtMoney(p.amountCents), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
        }
        Text(
            "${p.label.ifBlank { "收款" }} · ${p.date}${if (p.channel.isNotBlank()) " · ${p.channel}" else ""}" +
                (if (p.received && p.receivedDate.isNotBlank()) " · 到账 ${p.receivedDate}" else "") +
                (if (p.platformFeeCents > 0L) " · 手续费 ${fmtMoney(p.platformFeeCents)}" else "") +
                (if (p.note.isNotBlank()) " · ${p.note}" else ""),
            fontSize = 12.sp, color = TextSecondary, modifier = Modifier.padding(top = 4.dp),
        )
        if (p.received) {
            Text(
                "实际到账净额：${fmtMoney(p.amountCents - effectiveFee(p))}",
                fontSize = 11.5.sp, color = TextTertiary, modifier = Modifier.padding(top = 2.dp),
            )
        }
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (releaseHint) {
                SecondaryButton("登记放款", onRelease, modifier = Modifier, compact = true)
                Spacer(Modifier.width(10.dp))
            }
            LinkText("编辑", onEdit, fontSize = 12f)
            Spacer(Modifier.width(10.dp))
            LinkText("删除", onDelete, color = Red, fontSize = 12f)
        }
    }
}

@Composable
private fun PaymentDialog(
    order: com.zhile.jizhang.data.Order,
    existing: PaymentRecord?,
    onDismiss: () -> Unit,
    onSave: (PaymentRecord) -> Unit,
) {
    var type by remember { mutableStateOf(existing?.type ?: PaymentType.DIRECT) }
    var label by remember { mutableStateOf(existing?.label ?: "") }
    var amountText by remember { mutableStateOf(existing?.let { centsToPlain(it.amountCents) } ?: "") }
    var channel by remember { mutableStateOf(existing?.channel ?: "") }
    var date by remember { mutableStateOf(existing?.date?.ifBlank { today() } ?: today()) }
    var received by remember { mutableStateOf(existing?.received ?: (existing == null && type == PaymentType.DIRECT)) }
    var receivedDate by remember { mutableStateOf(existing?.receivedDate?.ifBlank { today() } ?: today()) }
    var feeText by remember {
        mutableStateOf(existing?.let { if (it.platformFeeCents > 0L) centsToPlain(it.platformFeeCents) else "" } ?: "")
    }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var tip by remember { mutableStateOf<String?>(null) }

    AppDialog(
        title = if (existing == null) "添加回款记录" else if (existing.type == PaymentType.PLATFORM && !existing.received) "登记平台放款 / 编辑回款" else "编辑回款记录",
        onDismiss = onDismiss,
        confirmText = "保存",
        onConfirm = {
            val cents = parseYuanToCents(amountText)
            if (cents == null || cents <= 0L) {
                tip = "请输入大于 0 的收款金额"
            } else {
                val fee = parseYuanToCents(feeText) ?: 0L
                if (type == PaymentType.PLATFORM && (fee < 0L || fee > cents)) {
                    tip = "平台手续费不能为负，也不能超过该笔收款金额"
                } else {
                    val d = normDateOr(date, today())
                    onSave(
                        PaymentRecord(
                            id = existing?.id ?: newId(),
                            orderId = order.id,
                            type = type,
                            label = label.trim().ifBlank { if (type == PaymentType.DIRECT) "货款" else "平台收款" },
                            amountCents = cents,
                            channel = channel.trim(),
                            received = received,
                            date = d,
                            receivedDate = if (received) normDateOr(receivedDate, d) else "",
                            platformFeeCents = if (type == PaymentType.PLATFORM) fee else 0L,
                            note = note.trim(),
                            createdAt = existing?.createdAt ?: nowStamp(),
                        )
                    )
                }
            }
        },
    ) {
        tip?.let { Text(it, color = Red, fontSize = 12.sp) }
        Text("收款方式", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary)
        Segmented(
            options = listOf("直接收款", "平台收款"),
            selected = if (type == PaymentType.DIRECT) 0 else 1,
            onSelect = {
                val nt = if (it == 0) PaymentType.DIRECT else PaymentType.PLATFORM
                type = nt
                if (existing == null) {
                    if (nt == PaymentType.PLATFORM) received = false else received = true
                }
            },
        )
        ZhileField(
            amountText, { amountText = it; tip = null }, "收款金额（元）",
            singleLine = true, keyboardType = KeyboardType.Decimal,
            supporting = "客户该笔实际支付的金额；平台收款在客户付款前不填收到",
        )
        ZhileField(label, { label = it }, "款项名称（选填）", placeholder = "如：定金、尾款、全款")
        ZhileDateField(if (date.isBlank()) "收款日期" else "收款日期（客户付款日期）", date, { date = it })
        ZhileField(channel, { channel = it }, "收款渠道（选填）", placeholder = "如：微信、支付宝、银行卡")
        Text("到账状态", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary, modifier = Modifier.padding(top = 6.dp))
        Segmented(
            options = listOf(
                if (type == PaymentType.PLATFORM) "平台已放款（已到账）" else "已到账",
                if (type == PaymentType.PLATFORM) "平台待放款" else "未到账",
            ),
            selected = if (received) 0 else 1,
            onSelect = { received = it == 0 },
        )
        if (received) {
            ZhileDateField("实际到账日期", receivedDate, { receivedDate = it })
        }
        if (type == PaymentType.PLATFORM) {
            ZhileField(
                feeText, { feeText = it }, "平台手续费（元，选填）",
                singleLine = true, keyboardType = KeyboardType.Decimal,
                supporting = "在平台放款时扣除；仅从该笔到账金额中扣除，与平台佣金分开统计",
            )
        }
        ZhileField(note, { note = it }, "备注（选填）", singleLine = false, minLines = 2)
        Text(
            if (type == PaymentType.PLATFORM) {
                "平台收款：客户已付款但平台未放款时计入「平台待放款」；放款后扣除手续费计入「已到账」，两者不重复计入。"
            } else {
                "直接收款：按实际到账日期与金额计入「已到账」；未到账的不计入回款。"
            },
            fontSize = 11.sp, color = TextTertiary, lineHeight = 15.sp,
        )
    }
}

@Composable
private fun RefundDialog(
    order: com.zhile.jizhang.data.Order,
    existing: RefundRecord?,
    onDismiss: () -> Unit,
    onSave: (RefundRecord) -> Unit,
) {
    var amountText by remember { mutableStateOf(existing?.let { centsToPlain(it.amountCents) } ?: "") }
    var date by remember { mutableStateOf(existing?.date?.ifBlank { today() } ?: today()) }
    var channel by remember { mutableStateOf(existing?.channel ?: "") }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var tip by remember { mutableStateOf<String?>(null) }

    AppDialog(
        title = if (existing == null) "登记退款" else "编辑退款记录",
        onDismiss = onDismiss,
        confirmText = "保存",
        onConfirm = {
            val cents = parseYuanToCents(amountText)
            if (cents == null || cents <= 0L) {
                tip = "请输入大于 0 的退款金额"
            } else {
                onSave(
                    RefundRecord(
                        id = existing?.id ?: newId(),
                        orderId = order.id,
                        amountCents = cents,
                        date = normDateOr(date, today()),
                        channel = channel.trim(),
                        note = note.trim(),
                        createdAt = existing?.createdAt ?: nowStamp(),
                    )
                )
            }
        },
    ) {
        tip?.let { Text(it, color = Red, fontSize = 12.sp) }
        Text("退款会调减订单收入与利润，货资金状态显示「已退款」，不再计入已结清利润。", fontSize = 12.sp, color = TextSecondary, lineHeight = 17.sp)
        ZhileField(amountText, { amountText = it; tip = null }, "退款金额（元）", singleLine = true, keyboardType = KeyboardType.Decimal)
        ZhileDateField("退款日期", date, { date = it })
        ZhileField(channel, { channel = it }, "退款渠道（选填）", placeholder = "如：原路退回、微信")
        ZhileField(note, { note = it }, "备注（选填）", singleLine = false, minLines = 2)
    }
}

@Composable
private fun CostDialog(
    order: com.zhile.jizhang.data.Order,
    existing: CostRecord?,
    onDismiss: () -> Unit,
    onSave: (CostRecord) -> Unit,
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var amountText by remember { mutableStateOf(existing?.let { centsToPlain(it.amountCents) } ?: "") }
    var payDate by remember { mutableStateOf(existing?.payDate?.ifBlank { today() } ?: today()) }
    var paid by remember { mutableStateOf(existing?.paid ?: true) }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var tip by remember { mutableStateOf<String?>(null) }

    AppDialog(
        title = if (existing == null) "添加成本记录" else "编辑成本记录",
        onDismiss = onDismiss,
        confirmText = "保存",
        onConfirm = {
            val cents = parseYuanToCents(amountText)
            if (cents == null || cents < 0L) {
                tip = "请输入正确的成本金额（不能为负）"
            } else {
                onSave(
                    CostRecord(
                        id = existing?.id ?: newId(),
                        orderId = order.id,
                        name = name.trim().ifBlank { "成本" },
                        amountCents = cents,
                        payDate = normDateOr(payDate, today()),
                        paid = paid,
                        note = note.trim(),
                        createdAt = existing?.createdAt ?: nowStamp(),
                    )
                )
            }
        },
    ) {
        tip?.let { Text(it, color = Red, fontSize = 12.sp) }
        ZhileField(name, { name = it }, "成本名称", placeholder = "如：素材、外包、软件、打样")
        ZhileField(amountText, { amountText = it; tip = null }, "成本金额（元）", singleLine = true, keyboardType = KeyboardType.Decimal)
        ZhileDateField("支付日期", payDate, { payDate = it })
        Text("支付状态", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary)
        Segmented(
            options = listOf("已支付（计入实际支出）", "待支付（不计入实际支出）"),
            selected = if (paid) 0 else 1,
            onSelect = { paid = it == 0 },
        )
        ZhileField(note, { note = it }, "备注（选填）", singleLine = false, minLines = 2)
        Text(
            "已支付成本计入实际支出与利润；待支付成本计入预计总成本但不计入已垫付成本。已录入成本明细后，订单的预计总成本以本明细合计为准。",
            fontSize = 11.sp, color = TextTertiary, lineHeight = 15.sp,
        )
    }
}

@Composable
private fun CommissionDialog(
    order: com.zhile.jizhang.data.Order,
    existing: CommissionPayment?,
    onDismiss: () -> Unit,
    onSave: (CommissionPayment) -> Unit,
) {
    var amountText by remember { mutableStateOf(existing?.let { centsToPlain(it.amountCents) } ?: "") }
    var payDate by remember { mutableStateOf(existing?.payDate?.ifBlank { today() } ?: today()) }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var tip by remember { mutableStateOf<String?>(null) }

    AppDialog(
        title = if (existing == null) "登记佣金支付" else "编辑佣金支付记录",
        onDismiss = onDismiss,
        confirmText = "保存",
        onConfirm = {
            val cents = parseYuanToCents(amountText)
            if (cents == null || cents <= 0L) {
                tip = "请输入大于 0 的佣金支付金额"
            } else {
                onSave(
                    CommissionPayment(
                        id = existing?.id ?: newId(),
                        orderId = order.id,
                        amountCents = cents,
                        payDate = normDateOr(payDate, today()),
                        note = note.trim(),
                        createdAt = existing?.createdAt ?: nowStamp(),
                    )
                )
            }
        },
    ) {
        tip?.let { Text(it, color = Red, fontSize = 12.sp) }
        Text("这是实际向平台/公司支付佣金的记录；可以分多次支付，剩余应付 = 应计佣金 − 已付佣金（不小于 0）。修改佣金比例不会覆盖已保存的支付记录。", fontSize = 12.sp, color = TextSecondary, lineHeight = 17.sp)
        ZhileField(amountText, { amountText = it; tip = null }, "本次支付金额（元）", singleLine = true, keyboardType = KeyboardType.Decimal)
        ZhileDateField("支付日期", payDate, { payDate = it })
        ZhileField(note, { note = it }, "备注（选填）", singleLine = false, minLines = 2)
    }
}
