package com.zhile.jizhang.data

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.max

/** 平台交易实际生效的手续费（不超过该笔金额） */
fun effectiveFee(p: PaymentRecord): Long =
    if (p.type == PaymentType.PLATFORM) p.platformFeeCents.coerceIn(0L, p.amountCents) else 0L

/** baseCents 的 ratePercent% 四舍五入到分 */
fun percentOfCents(baseCents: Long, ratePercent: Double): Long {
    if (baseCents <= 0L || ratePercent <= 0.0) return 0L
    return BigDecimal.valueOf(baseCents).multiply(BigDecimal.valueOf(ratePercent))
        .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP).toLong()
}

data class CostCalc(
    /** 预计总成本：有成本记录时为全部记录合计，否则取订单预计成本 */
    val expectedCents: Long,
    /** 已支付成本（实际成本） */
    val paidCents: Long,
    /** 待支付成本 */
    val unpaidCents: Long,
)

data class CommissionCalc(
    val dueCents: Long,
    val paidCents: Long,
    val unpaidCents: Long,
    val status: String,
)

data class FundCalc(
    /** 已到账口径的客户回款总额（平台放款前不计） */
    val grossReceivedCents: Long,
    /** 扣除平台手续费与退款后的实际到账（可为负，表示退款超过已到账） */
    val netReceivedCents: Long,
    /** 平台待放款 */
    val platformPendingCents: Long,
    /** 已发生（已到账平台交易）的平台手续费 */
    val platformFeeCents: Long,
    /** 已退款金额 */
    val refundCents: Long,
    /** 客户待付款 = 合同 - 已到账(毛) - 平台待放款 + 已退款 */
    val customerDueCents: Long,
    val settled: Boolean,
    val status: String,
)

data class OrderCalc(
    val active: Boolean,
    val cost: CostCalc,
    val commission: CommissionCalc,
    val fund: FundCalc,
    /** 预计利润 = 合同 - 退款 - 预计总成本 - 应付佣金 - 已发生平台手续费 */
    val estimatedProfitCents: Long,
    /** 已结清利润 = 合同 - 已支付成本 - 应付佣金 - 已发生平台手续费（仅完整回款且无退款的订单） */
    val settledProfitCents: Long,
    /** 是否计入已结清利润（未取消、未删除且已结清） */
    val countedSettled: Boolean,
)

fun calcOrder(
    order: Order,
    costs: List<CostRecord>,
    payments: List<PaymentRecord>,
    commissions: List<CommissionPayment>,
    refunds: List<RefundRecord> = emptyList(),
): OrderCalc {
    val cs = costs.filter { it.orderId == order.id && it.deletedAt.isBlank() }
    val ps = payments.filter { it.orderId == order.id && it.deletedAt.isBlank() }
    val cms = commissions.filter { it.orderId == order.id && it.deletedAt.isBlank() }
    val rfs = refunds.filter { it.orderId == order.id && it.deletedAt.isBlank() }

    val paidCost = cs.filter { it.paid }.sumOf { it.amountCents }
    val unpaidCost = cs.filter { !it.paid }.sumOf { it.amountCents }
    val expectedCost = if (cs.isEmpty()) order.expectedCostCents else paidCost + unpaidCost
    // 业务规则：一旦开始制作（非已下单/已取消），订单成本即视为已付出
    val costStarted = order.bizStatus != Biz.ORDERED && order.bizStatus != Biz.CANCELLED
    val effPaidCost = if (costStarted) expectedCost else paidCost
    val effUnpaidCost = if (costStarted) 0L else unpaidCost

    val due = when (order.commissionMode) {
        CommissionMode.MANUAL -> max(0L, order.manualCommissionCents)
        else -> percentOfCents(max(0L, order.contractCents - order.costBaseCents), order.commissionRate)
    }
    val paidComm = cms.sumOf { it.amountCents }
    val unpaidComm = max(0L, due - paidComm)
    val commStatus = when {
        due <= 0L -> CommissionStatus.NONE
        paidComm <= 0L -> CommissionStatus.UNPAID
        paidComm >= due -> CommissionStatus.PAID
        else -> CommissionStatus.PARTIAL
    }

    val received = ps.filter { it.received }
    val gross = received.sumOf { it.amountCents }
    val fee = received.sumOf { effectiveFee(it) }
    val refundTotal = rfs.sumOf { it.amountCents.coerceAtLeast(0L) }
    val net = gross - fee - refundTotal
    val pending = ps.filter { !it.received && it.type == PaymentType.PLATFORM }.sumOf { it.amountCents }

    val settled = if (order.contractCents <= 0L) {
        order.bizStatus == Biz.COMPLETED && refundTotal <= 0L
    } else {
        refundTotal <= 0L && gross >= order.contractCents
    }
    val customerDue = max(0L, order.contractCents - gross - pending + refundTotal)
    val fundStatus = when {
        refundTotal > 0L -> FundStatus.REFUNDED
        settled -> FundStatus.SETTLED
        pending > 0L -> FundStatus.PLATFORM_PENDING
        gross > 0L -> FundStatus.PARTIAL
        else -> FundStatus.UNPAID
    }

    val active = order.bizStatus != Biz.CANCELLED
    val revenue = order.contractCents - refundTotal
    val estProfit = revenue - expectedCost - due - fee
    val countedSettled = active && order.deletedAt.isBlank() && settled
    val settledProfit = if (countedSettled) order.contractCents - expectedCost - due - fee else 0L

    return OrderCalc(
        active = active,
        cost = CostCalc(expectedCost, effPaidCost, effUnpaidCost),
        commission = CommissionCalc(due, paidComm, unpaidComm, commStatus),
        fund = FundCalc(gross, net, pending, fee, refundTotal, customerDue, settled, fundStatus),
        estimatedProfitCents = estProfit,
        settledProfitCents = settledProfit,
        countedSettled = countedSettled,
    )
}

/** 已结清订单的结清日期：该订单已到账收款的最后到账日期（无则回退订单创建日） */
fun settleDateOf(payments: List<PaymentRecord>, order: Order): String {
    val last = payments.filter { it.orderId == order.id && it.deletedAt.isBlank() && it.received }
        .maxOfOrNull { it.receivedDate.ifBlank { it.date } }
    return last?.ifBlank { order.createdAt } ?: order.createdAt
}

data class ProjectCalc(
    /** 有效订单数（不含取消/删除） */
    val orderCount: Int = 0,
    val settledCount: Int = 0,
    /** 已完成订单数（业务状态已完成且未取消） */
    val completedCount: Int = 0,
    /** 进行中订单数（业务状态未完成且未取消） */
    val activeCount: Int = 0,
    /** 合同总金额（有效订单合同额合计） */
    val contractTotalCents: Long = 0L,
    /** 累计收入 = 已结清订单的合同金额合计 */
    val incomeCents: Long = 0L,
    /** 累计成本 = 已支付成本合计 */
    val costCents: Long = 0L,
    val expectedCostCents: Long = 0L,
    /** 预计利润 = 未结清有效订单预计利润合计 */
    val estimatedProfitCents: Long = 0L,
    /** 已结清利润 = 已完整回款订单确认利润合计 */
    val settledProfitCents: Long = 0L,
    val commissionOwedCents: Long = 0L,
    /** 待回款金额 = 客户待付款合计（合同 - 已到账 - 平台待放款 + 退款） */
    val receivableCents: Long = 0L,
    /** 已到账金额（扣除平台手续费与退款后的实际到账） */
    val receivedCents: Long = 0L,
    val platformPendingCents: Long = 0L,
    val platformFeeCents: Long = 0L,
    val refundCents: Long = 0L,
)

fun calcProject(
    project: Project,
    orders: List<Order>,
    costs: List<CostRecord>,
    payments: List<PaymentRecord>,
    commissions: List<CommissionPayment>,
    refunds: List<RefundRecord> = emptyList(),
): ProjectCalc {
    var orderCount = 0
    var settledCount = 0
    var completedCount = 0
    var activeCount = 0
    var contractTotal = 0L
    var income = 0L
    var cost = 0L
    var expectedCost = 0L
    var estimated = 0L
    var settled = 0L
    var owed = 0L
    var receivable = 0L
    var received = 0L
    var pending = 0L
    var fee = 0L
    var refunded = 0L
    for (o in orders) {
        if (o.projectId != project.id || o.deletedAt.isNotBlank()) continue
        val c = calcOrder(o, costs, payments, commissions, refunds)
        if (!c.active) continue
        orderCount++
        contractTotal += o.contractCents
        cost += c.cost.paidCents
        expectedCost += c.cost.expectedCents
        if (o.bizStatus == Biz.COMPLETED) owed += c.commission.unpaidCents
        received += c.fund.netReceivedCents
        pending += c.fund.platformPendingCents
        fee += c.fund.platformFeeCents
        refunded += c.fund.refundCents
        receivable += c.fund.customerDueCents
        if (c.countedSettled) {
            settledCount++
            income += o.contractCents
            settled += c.settledProfitCents
        } else {
            estimated += c.estimatedProfitCents
        }
        if (o.bizStatus == Biz.COMPLETED) completedCount++
        if (o.bizStatus != Biz.COMPLETED) activeCount++
    }
    return ProjectCalc(
        orderCount = orderCount,
        settledCount = settledCount,
        completedCount = completedCount,
        activeCount = activeCount,
        contractTotalCents = contractTotal,
        incomeCents = income,
        costCents = cost,
        expectedCostCents = expectedCost,
        estimatedProfitCents = estimated,
        settledProfitCents = settled,
        commissionOwedCents = owed,
        receivableCents = receivable,
        receivedCents = received,
        platformPendingCents = pending,
        platformFeeCents = fee,
        refundCents = refunded,
    )
}

// ---------- 账号运营成本汇总 ----------

data class OpCostSummary(
    val repostCents: Long = 0L,
    val promoCents: Long = 0L,
    val otherCents: Long = 0L,
    val totalCents: Long = 0L,
    val paidCents: Long = 0L,
    val unpaidCents: Long = 0L,
    val count: Int = 0,
    val unpaidCount: Int = 0,
)

/** 汇总一组成交/筛选后的账号运营成本（已支付 + 待支付都计入 total，用于利润口径） */
fun summarizeOpCosts(list: List<OperatingCost>): OpCostSummary {
    var repost = 0L
    var promo = 0L
    var other = 0L
    var paid = 0L
    var count = 0
    var unpaidCount = 0
    for (c in list) {
        if (c.deletedAt.isNotBlank()) continue
        val amt = opCostAmount(c)
        count++
        when (c.type) {
            OpCostType.REPOST -> repost += amt
            OpCostType.PROMO -> promo += amt
            else -> other += amt
        }
        if (c.paid) paid += amt else unpaidCount++
    }
    val total = repost + promo + other
    return OpCostSummary(
        repostCents = repost,
        promoCents = promo,
        otherCents = other,
        totalCents = total,
        paidCents = paid,
        unpaidCents = total - paid,
        count = count,
        unpaidCount = unpaidCount,
    )
}

/** 某账号的运营成本统计 */
data class AccountCalc(
    val accountId: String = "",
    val projectCount: Int = 0,
    val orderCount: Int = 0,
    val activeOrderCount: Int = 0,
    val settledCount: Int = 0,
    /** 本月结清订单收入（合同额） */
    val monthOrderIncomeCents: Long = 0L,
    /** 本月结清订单利润 */
    val monthOrderProfitCents: Long = 0L,
    val monthTotalProfitCents: Long = 0L,
    /** 未结清有效订单的预计利润合计（全部期间） */
    val estimatedProfitCents: Long = 0L,
    /** 已结清订单利润合计（全部期间） */
    val settledProfitCents: Long = 0L,
    /** 订单利润合计 = 只累计已回款结清的订单利润（不含在途预计） */
    val orderProfitTotalCents: Long = 0L,
    val contractTotalCents: Long = 0L,
    val receivedCents: Long = 0L,
    val receivableCents: Long = 0L,
    val platformPendingCents: Long = 0L,
    val advancedCostCents: Long = 0L,
    val commissionOwedCents: Long = 0L,
    // 运营成本（按发生日期口径计入利润；paid 仅影响现金口径）
    val todayOpCostCents: Long = 0L,
    val monthRepostCents: Long = 0L,
    val monthPromoCents: Long = 0L,
    val monthOtherCents: Long = 0L,
    val monthOpCostCents: Long = 0L,
    val totalRepostCents: Long = 0L,
    val totalPromoCents: Long = 0L,
    val totalOtherCents: Long = 0L,
    val totalOpCostCents: Long = 0L,
    val opCostPaidCents: Long = 0L,
    val opCostUnpaidCents: Long = 0L,
    val opCostUnpaidCount: Int = 0,
    /** 本月经营利润 = 本月结清订单利润 - 本月运营成本 */
    val monthBusinessProfitCents: Long = 0L,
    /** 账号经营利润（累计）= 已结清订单利润合计 - 累计运营成本 */
    val businessProfitCents: Long = 0L,
)

fun calcAccount(
    account: Account,
    projects: List<Project>,
    orders: List<Order>,
    costs: List<CostRecord>,
    payments: List<PaymentRecord>,
    commissions: List<CommissionPayment>,
    refunds: List<RefundRecord> = emptyList(),
    opCosts: List<OperatingCost> = emptyList(),
    month: String = currentMonth(),
): AccountCalc {
    val myProjects = projects.filter { it.accountId == account.id && it.deletedAt.isBlank() }
    val pids = myProjects.map { it.id }.toSet()
    val myOrders = orders.filter { it.projectId in pids && it.deletedAt.isBlank() }

    var orderCount = 0
    var activeCount = 0
    var settledCount = 0
    var monthIncome = 0L
    var monthProfit = 0L
    var estimated = 0L
    var settled = 0L
    var contractTotal = 0L
    var received = 0L
    var receivable = 0L
    var pending = 0L
    var advanced = 0L
    var owed = 0L
    for (o in myOrders) {
        val c = calcOrder(o, costs, payments, commissions, refunds)
        if (!c.active) continue
        orderCount++
        contractTotal += o.contractCents
        received += c.fund.netReceivedCents
        receivable += c.fund.customerDueCents
        pending += c.fund.platformPendingCents
        advanced += c.cost.paidCents
        if (o.bizStatus == Biz.COMPLETED) owed += c.commission.unpaidCents
        if (o.bizStatus != Biz.COMPLETED) activeCount++
        if (c.countedSettled) {
            settledCount++
            settled += c.settledProfitCents
            if (monthOf(settleDateOf(payments, o)) == month) {
                monthProfit += c.settledProfitCents
                monthIncome += o.contractCents
            }
        } else {
            estimated += c.estimatedProfitCents
        }
    }

    val myOpCosts = opCosts.filter { it.accountId == account.id && it.deletedAt.isBlank() }
    val today = today()
    var todayOp = 0L
    for (c in myOpCosts) if (c.date == today) todayOp += opCostAmount(c)
    val monthOps = myOpCosts.filter { monthOf(it.date) == month }
    val monthSum = summarizeOpCosts(monthOps)
    val totalSum = summarizeOpCosts(myOpCosts)

    val orderProfit = settled
    return AccountCalc(
        accountId = account.id,
        projectCount = myProjects.size,
        orderCount = orderCount,
        activeOrderCount = activeCount,
        settledCount = settledCount,
        monthOrderIncomeCents = monthIncome,
        monthOrderProfitCents = monthProfit,
        estimatedProfitCents = estimated,
        settledProfitCents = settled,
        orderProfitTotalCents = orderProfit,
        contractTotalCents = contractTotal,
        receivedCents = received,
        receivableCents = receivable,
        platformPendingCents = pending,
        advancedCostCents = advanced,
        commissionOwedCents = owed,
        todayOpCostCents = todayOp,
        monthRepostCents = monthSum.repostCents,
        monthPromoCents = monthSum.promoCents,
        monthOtherCents = monthSum.otherCents,
        monthOpCostCents = monthSum.totalCents,
        totalRepostCents = totalSum.repostCents,
        totalPromoCents = totalSum.promoCents,
        totalOtherCents = totalSum.otherCents,
        totalOpCostCents = totalSum.totalCents,
        opCostPaidCents = totalSum.paidCents,
        opCostUnpaidCents = totalSum.unpaidCents,
        opCostUnpaidCount = totalSum.unpaidCount,
        monthBusinessProfitCents = monthProfit - monthSum.totalCents,
        businessProfitCents = settled - totalSum.totalCents,
    )
}

// ---------- 全局汇总 ----------

data class GlobalCalc(
    // 订单口径（预计 = 未结清有效订单；已结清 = 已完整回款订单；两者不重复）
    val estimatedProfitCents: Long = 0L,
    val settledProfitCents: Long = 0L,
    val orderProfitTotalCents: Long = 0L,
    // 资金口径
    val receivableCents: Long = 0L,
    val receivedCents: Long = 0L,
    val platformPendingCents: Long = 0L,
    val platformFeeCents: Long = 0L,
    val refundCents: Long = 0L,
    val advancedCostCents: Long = 0L,
    val expectedCostCents: Long = 0L,
    val commissionOwedCents: Long = 0L,
    val commissionPaidCents: Long = 0L,
    val contractTotalCents: Long = 0L,
    // 账号运营成本（不分摊到项目/订单）
    val operatingCostCents: Long = 0L,
    val operatingCostPaidCents: Long = 0L,
    val operatingCostUnpaidCents: Long = 0L,
    val monthOperatingCostCents: Long = 0L,
    val monthPaidCostCents: Long = 0L,
    val monthPaidCommissionCents: Long = 0L,
    val monthIncomeCents: Long = 0L,
    val monthExpenseCents: Long = 0L,
    // 经营利润
    val monthOrderIncomeCents: Long = 0L,
    val monthOrderProfitCents: Long = 0L,
    val monthTotalProfitCents: Long = 0L,
    val monthReceivableCents: Long = 0L,
    val monthBusinessProfitCents: Long = 0L,
    val businessProfitCents: Long = 0L,
    // 数量
    val accountCount: Int = 0,
    val projectCount: Int = 0,
    val orderCount: Int = 0,
    val activeOrderCount: Int = 0,
    // 待处理事项
    val todoOrdered: Int = 0,
    val todoDeliver: Int = 0,
    val todoReceivable: Int = 0,
    val todoCommission: Int = 0,
    val todoOpCost: Int = 0,
    val todoOpCostCents: Long = 0L,
)

fun calcGlobal(
    projects: List<Project>,
    orders: List<Order>,
    costs: List<CostRecord>,
    payments: List<PaymentRecord>,
    commissions: List<CommissionPayment>,
    accounts: List<Account> = emptyList(),
    opCosts: List<OperatingCost> = emptyList(),
    refunds: List<RefundRecord> = emptyList(),
    month: String = currentMonth(),
): GlobalCalc {
    val activeAccounts = accounts.filter { it.deletedAt.isBlank() }
    val accountIds = activeAccounts.map { it.id }.toSet()
    val eligibleProjects = projects.filter { p ->
        p.deletedAt.isBlank() && (accounts.isEmpty() || p.accountId in accountIds)
    }
    val projectIds = eligibleProjects.map { it.id }.toSet()

    var estimated = 0L
    var settled = 0L
    var receivable = 0L
    var received = 0L
    var pending = 0L
    var fee = 0L
    var refunded = 0L
    var advanced = 0L
    var expected = 0L
    var owed = 0L
    var commPaid = 0L
    var contractTotal = 0L
    var orderCount = 0
    var activeCount = 0
    var monthIncome = 0L
    var monthProfit = 0L
    var monthTotalProfit = 0L
    var monthReceivable = 0L
    var todoOrdered = 0
    var todoDeliver = 0
    var todoReceivable = 0
    var todoCommission = 0
    for (o in orders) {
        if (o.deletedAt.isNotBlank() || o.projectId !in projectIds) continue
        val c = calcOrder(o, costs, payments, commissions, refunds)
        if (!c.active) continue
        orderCount++
        contractTotal += o.contractCents
        expected += c.cost.expectedCents
        advanced += c.cost.paidCents
        if (o.bizStatus == Biz.COMPLETED) owed += c.commission.unpaidCents
        commPaid += c.commission.paidCents
        received += c.fund.netReceivedCents
        pending += c.fund.platformPendingCents
        fee += c.fund.platformFeeCents
        refunded += c.fund.refundCents
        receivable += c.fund.customerDueCents
        if (monthOf(o.createdAt) == month) {
            monthTotalProfit += c.estimatedProfitCents
            monthReceivable += c.fund.customerDueCents
        }
        if (c.countedSettled) {
            settled += c.settledProfitCents
            if (monthOf(settleDateOf(payments, o)) == month) {
                monthProfit += c.settledProfitCents
                monthIncome += o.contractCents
            }
        } else {
            estimated += c.estimatedProfitCents
        }
        if (o.bizStatus != Biz.COMPLETED) activeCount++
        if (o.bizStatus == Biz.ORDERED || o.bizStatus == Biz.MAKING) todoOrdered++
        if (o.bizStatus == Biz.MAKING || o.bizStatus == Biz.TO_DELIVER) todoDeliver++
        if (c.fund.customerDueCents > 0L) todoReceivable++
        if (o.bizStatus == Biz.COMPLETED && c.commission.unpaidCents > 0L) todoCommission++
    }

    val validOpCosts = opCosts.filter { it.deletedAt.isBlank() && (accounts.isEmpty() || it.accountId in accountIds) }
    val monthOps = validOpCosts.filter { monthOf(it.date) == month }
    val monthSum = summarizeOpCosts(monthOps)
    val totalSum = summarizeOpCosts(validOpCosts)
    val orderProfit = settled
    val validOrderIds = orders.filter { it.deletedAt.isBlank() && it.projectId in projectIds }.map { it.id }.toSet()
    val monthPaidCost = costs.filter { it.deletedAt.isBlank() && it.paid && it.orderId in validOrderIds && monthOf(it.payDate.ifBlank { it.createdAt }) == month }.sumOf { it.amountCents }
    val monthCommPaid = commissions.filter { it.deletedAt.isBlank() && it.orderId in validOrderIds && monthOf(it.payDate.ifBlank { it.createdAt }) == month }.sumOf { it.amountCents }
    val monthIncomeCash = payments.filter { it.deletedAt.isBlank() && it.received && it.orderId in validOrderIds && monthOf(it.receivedDate.ifBlank { it.date }) == month }.sumOf { (it.amountCents - effectiveFee(it)).coerceAtLeast(0L) } -
        refunds.filter { it.deletedAt.isBlank() && it.orderId in validOrderIds && monthOf(it.date) == month }.sumOf { it.amountCents.coerceAtLeast(0L) }
    val monthExpenseCash = monthPaidCost + monthCommPaid + monthSum.totalCents

    return GlobalCalc(
        estimatedProfitCents = estimated,
        settledProfitCents = settled,
        orderProfitTotalCents = orderProfit,
        receivableCents = receivable,
        receivedCents = received,
        platformPendingCents = pending,
        platformFeeCents = fee,
        refundCents = refunded,
        advancedCostCents = advanced,
        expectedCostCents = expected,
        commissionOwedCents = owed,
        commissionPaidCents = commPaid,
        contractTotalCents = contractTotal,
        operatingCostCents = totalSum.totalCents,
        operatingCostPaidCents = totalSum.paidCents,
        operatingCostUnpaidCents = totalSum.unpaidCents,
        monthOperatingCostCents = monthSum.totalCents,
        monthPaidCostCents = monthPaidCost,
        monthPaidCommissionCents = monthCommPaid,
        monthOrderIncomeCents = monthIncomeCash,
        monthIncomeCents = monthIncomeCash,
        monthExpenseCents = monthExpenseCash,
        monthOrderProfitCents = monthProfit,
        monthTotalProfitCents = monthTotalProfit,
        monthReceivableCents = monthReceivable,
        monthBusinessProfitCents = monthProfit - monthSum.totalCents,
        businessProfitCents = settled - totalSum.totalCents,
        accountCount = activeAccounts.size,
        projectCount = eligibleProjects.size,
        orderCount = orderCount,
        activeOrderCount = activeCount,
        todoOrdered = todoOrdered,
        todoDeliver = todoDeliver,
        todoReceivable = todoReceivable,
        todoCommission = todoCommission,
        todoOpCost = totalSum.unpaidCount,
        todoOpCostCents = totalSum.unpaidCents,
    )
}

/** 某订单所属项目名称（未找到时返回「未归属项目」） */
fun projectNameOf(projectId: String, projects: List<Project>): String =
    projects.firstOrNull { it.id == projectId }?.name?.ifBlank { "未命名项目" } ?: "未归属项目"

/** 某项目的所属账号名称（未找到时返回「未绑定账号」） */
fun accountNameOf(accountId: String, accounts: List<Account>): String =
    accounts.firstOrNull { it.id == accountId }?.name?.ifBlank { "未命名账号" } ?: "未绑定账号"

// ---------- 实际资金流水（派生，不单独存储） ----------

object CashFlowKind {
    const val INCOME = "income"
    const val REFUND = "refund"
    const val COST = "cost"
    const val COMMISSION = "commission"
    const val OP_COST = "op_cost"
}

data class CashFlowItem(
    /** 实际发生日期 yyyy-MM-dd */
    val date: String,
    val title: String,
    val sub: String,
    /** 正数=流入，负数=流出（分） */
    val amountCents: Long,
    val kind: String,
)

/**
 * 实际资金流水：只统计真实发生的现金进出。
 * 回款按实际到账日期与到账净额（扣平台手续费）；退款、已支付成本、已支付佣金、已支付运营成本为流出；
 * 待支付成本/佣金/运营成本、平台待放款未到账部分都不计入。
 */
fun calcCashFlows(
    projects: List<Project>,
    orders: List<Order>,
    costs: List<CostRecord>,
    payments: List<PaymentRecord>,
    commissions: List<CommissionPayment>,
    refunds: List<RefundRecord> = emptyList(),
    opCosts: List<OperatingCost> = emptyList(),
    accounts: List<Account> = emptyList(),
): List<CashFlowItem> {
    val projectIds = projects.filter { it.deletedAt.isBlank() }.map { it.id }.toSet()
    val validOrders = orders.filter { it.deletedAt.isBlank() && it.projectId in projectIds }
    val orderMap = validOrders.associateBy { it.id }
    val accountMap = accounts.associateBy { it.id }
    val out = ArrayList<CashFlowItem>()

    for (p in payments) {
        if (p.deletedAt.isNotBlank() || !p.received) continue
        val o = orderMap[p.orderId] ?: continue
        val amt = p.amountCents - effectiveFee(p)
        if (amt == 0L) continue
        val d = p.receivedDate.ifBlank { p.date }
        val sub = listOf(PaymentType.label(p.type), p.label, p.channel).filter { it.isNotBlank() }.joinToString(" · ")
        out.add(CashFlowItem(d.ifBlank { o.createdAt }, "回款到账 · ${o.name}", sub, amt, CashFlowKind.INCOME))
    }
    for (r in refunds) {
        if (r.deletedAt.isNotBlank()) continue
        val o = orderMap[r.orderId] ?: continue
        if (r.amountCents <= 0L) continue
        out.add(CashFlowItem(r.date.ifBlank { o.createdAt }, "退款 · ${o.name}", r.channel, -r.amountCents, CashFlowKind.REFUND))
    }
    for (c in costs) {
        if (c.deletedAt.isNotBlank() || !c.paid) continue
        val o = orderMap[c.orderId] ?: continue
        if (c.amountCents <= 0L) continue
        val d = c.payDate.ifBlank { c.createdAt.take(10) }.ifBlank { o.createdAt }
        out.add(CashFlowItem(d, "成本支出 · ${o.name}", c.name, -c.amountCents, CashFlowKind.COST))
    }
    for (c in commissions) {
        if (c.deletedAt.isNotBlank()) continue
        val o = orderMap[c.orderId] ?: continue
        if (c.amountCents <= 0L) continue
        out.add(CashFlowItem(c.payDate.ifBlank { c.createdAt.take(10) }.ifBlank { o.createdAt }, "佣金支出 · ${o.name}", c.note, -c.amountCents, CashFlowKind.COMMISSION))
    }
    for (c in opCosts) {
        if (c.deletedAt.isNotBlank() || !c.paid) continue
        val amt = opCostAmount(c)
        if (amt <= 0L) continue
        val acc = accountMap[c.accountId]
        val sub = listOfNotNull(
            acc?.name?.ifBlank { null },
            c.name.ifBlank { null },
            c.channel.ifBlank { null },
        ).joinToString(" · ")
        out.add(CashFlowItem(c.date, OpCostType.label(c.type), sub, -amt, CashFlowKind.OP_COST))
    }
    return out.sortedWith(compareByDescending<CashFlowItem> { it.date })
}
