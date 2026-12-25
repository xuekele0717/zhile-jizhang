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
    /** 扣除平台手续费后的实际到账 */
    val netReceivedCents: Long,
    /** 平台待放款 */
    val platformPendingCents: Long,
    /** 已发生（已到账平台交易）的平台手续费 */
    val platformFeeCents: Long,
    /** 客户待付款 = 合同 - 已到账 - 平台待放款 */
    val customerDueCents: Long,
    val settled: Boolean,
    val status: String,
)

data class OrderCalc(
    val active: Boolean,
    val cost: CostCalc,
    val commission: CommissionCalc,
    val fund: FundCalc,
    /** 预计利润 = 合同 - 预计总成本 - 应付佣金 - 已发生平台手续费 */
    val estimatedProfitCents: Long,
    /** 已结清利润 = 合同 - 已支付成本 - 应付佣金 - 已发生平台手续费（仅完整回款订单） */
    val settledProfitCents: Long,
    /** 是否计入已结清利润（未取消、未删除且已结清） */
    val countedSettled: Boolean,
)

fun calcOrder(
    order: Order,
    costs: List<CostRecord>,
    payments: List<PaymentRecord>,
    commissions: List<CommissionPayment>,
): OrderCalc {
    val cs = costs.filter { it.orderId == order.id && it.deletedAt.isBlank() }
    val ps = payments.filter { it.orderId == order.id && it.deletedAt.isBlank() }
    val cms = commissions.filter { it.orderId == order.id && it.deletedAt.isBlank() }

    val paidCost = cs.filter { it.paid }.sumOf { it.amountCents }
    val unpaidCost = cs.filter { !it.paid }.sumOf { it.amountCents }
    val expectedCost = if (cs.isEmpty()) order.expectedCostCents else paidCost + unpaidCost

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
    val net = received.sumOf { it.amountCents - effectiveFee(it) }
    val pending = ps.filter { !it.received && it.type == PaymentType.PLATFORM }.sumOf { it.amountCents }

    val settled = if (order.contractCents <= 0L) {
        order.bizStatus == Biz.COMPLETED
    } else {
        gross >= order.contractCents
    }
    val customerDue = max(0L, order.contractCents - gross - pending)
    val fundStatus = when {
        settled -> FundStatus.SETTLED
        pending > 0L -> FundStatus.PLATFORM_PENDING
        gross > 0L -> FundStatus.PARTIAL
        else -> FundStatus.UNPAID
    }

    val active = order.bizStatus != Biz.CANCELLED
    val estProfit = order.contractCents - expectedCost - due - fee
    val countedSettled = active && order.deletedAt.isBlank() && settled
    val settledProfit = if (countedSettled) order.contractCents - paidCost - due - fee else 0L

    return OrderCalc(
        active = active,
        cost = CostCalc(expectedCost, paidCost, unpaidCost),
        commission = CommissionCalc(due, paidComm, unpaidComm, commStatus),
        fund = FundCalc(gross, net, pending, fee, customerDue, settled, fundStatus),
        estimatedProfitCents = estProfit,
        settledProfitCents = settledProfit,
        countedSettled = countedSettled,
    )
}

data class ProjectCalc(
    /** 有效订单数（不含取消/删除） */
    val orderCount: Int = 0,
    val settledCount: Int = 0,
    /** 进行中订单数（业务状态未完成且未取消） */
    val activeCount: Int = 0,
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
    /** 待回款金额 = 有效订单（合同 - 已到账）合计 */
    val receivableCents: Long = 0L,
    /** 已到账金额（扣除平台手续费后的实际到账） */
    val receivedCents: Long = 0L,
    val platformPendingCents: Long = 0L,
    val platformFeeCents: Long = 0L,
)

fun calcProject(
    project: Project,
    orders: List<Order>,
    costs: List<CostRecord>,
    payments: List<PaymentRecord>,
    commissions: List<CommissionPayment>,
): ProjectCalc {
    var orderCount = 0
    var settledCount = 0
    var activeCount = 0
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
    for (o in orders) {
        if (o.projectId != project.id || o.deletedAt.isNotBlank()) continue
        val c = calcOrder(o, costs, payments, commissions)
        if (!c.active) continue
        orderCount++
        cost += c.cost.paidCents
        expectedCost += c.cost.expectedCents
        owed += c.commission.unpaidCents
        received += c.fund.netReceivedCents
        pending += c.fund.platformPendingCents
        fee += c.fund.platformFeeCents
        receivable += max(0L, o.contractCents - c.fund.grossReceivedCents)
        if (c.countedSettled) {
            settledCount++
            income += o.contractCents
            settled += c.settledProfitCents
        } else {
            estimated += c.estimatedProfitCents
        }
        if (o.bizStatus != Biz.COMPLETED) activeCount++
    }
    return ProjectCalc(
        orderCount = orderCount,
        settledCount = settledCount,
        activeCount = activeCount,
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
    )
}

data class GlobalCalc(
    val estimatedProfitCents: Long = 0L,
    val settledProfitCents: Long = 0L,
    val receivableCents: Long = 0L,
    val receivedCents: Long = 0L,
    val platformPendingCents: Long = 0L,
    val advancedCostCents: Long = 0L,
    val commissionOwedCents: Long = 0L,
    val activeOrderCount: Int = 0,
    val todoOrdered: Int = 0,
    val todoDeliver: Int = 0,
    val todoReceivable: Int = 0,
    val todoCommission: Int = 0,
)

fun calcGlobal(
    projects: List<Project>,
    orders: List<Order>,
    costs: List<CostRecord>,
    payments: List<PaymentRecord>,
    commissions: List<CommissionPayment>,
): GlobalCalc {
    val projectIds = projects.filter { it.deletedAt.isBlank() }.map { it.id }.toSet()
    var estimated = 0L
    var settled = 0L
    var receivable = 0L
    var received = 0L
    var pending = 0L
    var advanced = 0L
    var owed = 0L
    var activeCount = 0
    var todoOrdered = 0
    var todoDeliver = 0
    var todoReceivable = 0
    var todoCommission = 0
    for (o in orders) {
        if (o.deletedAt.isNotBlank() || o.projectId !in projectIds) continue
        val c = calcOrder(o, costs, payments, commissions)
        if (!c.active) continue
        if (c.countedSettled) settled += c.settledProfitCents else estimated += c.estimatedProfitCents
        received += c.fund.netReceivedCents
        pending += c.fund.platformPendingCents
        advanced += c.cost.paidCents
        owed += c.commission.unpaidCents
        val unreceived = o.contractCents - c.fund.grossReceivedCents
        if (unreceived > 0L) {
            receivable += unreceived
            todoReceivable++
        }
        if (o.bizStatus != Biz.COMPLETED) activeCount++
        if (o.bizStatus == Biz.ORDERED) todoOrdered++
        if (o.bizStatus == Biz.TO_DELIVER) todoDeliver++
        if (c.commission.unpaidCents > 0L) todoCommission++
    }
    return GlobalCalc(
        estimatedProfitCents = estimated,
        settledProfitCents = settled,
        receivableCents = receivable,
        receivedCents = received,
        platformPendingCents = pending,
        advancedCostCents = advanced,
        commissionOwedCents = owed,
        activeOrderCount = activeCount,
        todoOrdered = todoOrdered,
        todoDeliver = todoDeliver,
        todoReceivable = todoReceivable,
        todoCommission = todoCommission,
    )
}

/** 某订单所属项目名称（未找到时返回「未归属项目」） */
fun projectNameOf(projectId: String, projects: List<Project>): String =
    projects.firstOrNull { it.id == projectId }?.name?.ifBlank { "未命名项目" } ?: "未归属项目"
