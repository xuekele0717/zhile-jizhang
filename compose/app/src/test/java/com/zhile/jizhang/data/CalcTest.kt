package com.zhile.jizhang.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 纯 Kotlin 计算逻辑单元测试（不依赖 Android / org.json）：
 * 佣金比例与舍入、成本记录、回款状态、平台手续费、预计利润 / 已结清利润、
 * 项目汇总与全局汇总、取消与软删除的排除规则。
 */
class CalcTest {

    private fun order(
        id: String = "o1",
        projectId: String = "p1",
        contract: Long = 20_000L,
        expectedCost: Long = 0L,
        costBase: Long = 10_000L,
        rate: Double = 40.0,
        mode: String = CommissionMode.RATE,
        manual: Long = 0L,
        biz: String = Biz.ORDERED,
    ) = Order(
        id = id, projectId = projectId, name = "订单 $id", createdAt = "2026-12-01",
        contractCents = contract, expectedCostCents = expectedCost, costBaseCents = costBase,
        commissionRate = rate, commissionMode = mode, manualCommissionCents = manual, bizStatus = biz,
    )

    private fun cost(id: String, orderId: String, cents: Long, paid: Boolean = true) =
        CostRecord(id = id, orderId = orderId, name = "成本", amountCents = cents, paid = paid)

    private fun direct(id: String, orderId: String, cents: Long) = PaymentRecord(
        id = id, orderId = orderId, type = PaymentType.DIRECT, amountCents = cents, received = true,
    )

    private fun platform(id: String, orderId: String, cents: Long, received: Boolean, fee: Long = 0L) =
        PaymentRecord(
            id = id, orderId = orderId, type = PaymentType.PLATFORM, amountCents = cents,
            received = received, platformFeeCents = fee,
        )

    // ---------- 比例与舍入 ----------

    @Test fun percent_rounds_half_up_to_fen() {
        assertEquals(4000L, percentOfCents(10_000L, 40.0))
        assertEquals(133L, percentOfCents(333L, 40.0))   // 133.2
        assertEquals(167L, percentOfCents(333L, 50.0))   // 166.5 → 167
        assertEquals(0L, percentOfCents(10_000L, 0.0))
        assertEquals(0L, percentOfCents(0L, 40.0))
        assertEquals(0L, percentOfCents(-100L, 40.0))
    }

    @Test fun money_format_and_parse() {
        assertEquals(20_000L, parseYuanToCents("200"))
        assertEquals(1_250L, parseYuanToCents("12.5"))
        assertEquals(1_235L, parseYuanToCents("12.345"))
        assertEquals(123_450L, parseYuanToCents("¥1,234.50"))
        assertNull(parseYuanToCents(""))
        assertNull(parseYuanToCents("abc"))
        assertEquals("200", centsToPlain(20_000L))
        assertEquals("12.5", centsToPlain(1_250L))
        assertEquals("¥200", fmtMoney(20_000L))
        assertEquals("¥1,234.50", fmtMoney(123_450L))
        assertEquals("-¥5", fmtMoney(-500L))
        assertEquals("40%", fmtRate(40.0))
        assertEquals("12.5%", fmtRate(12.5))
        assertEquals("40", rateEditText(40.0))
    }

    // ---------- 订单级：预计利润 / 已结清利润 ----------

    @Test fun estimated_profit_counts_unpaid_commission() {
        val o = order()
        val calc = calcOrder(o, listOf(cost("c1", "o1", 10_000L)), emptyList(), emptyList())
        assertEquals(10_000L, calc.cost.expectedCents)
        assertEquals(10_000L, calc.cost.paidCents)
        assertEquals(0L, calc.cost.unpaidCents)
        assertEquals(4_000L, calc.commission.dueCents)
        assertEquals(0L, calc.commission.paidCents)
        assertEquals(4_000L, calc.commission.unpaidCents)
        assertEquals(CommissionStatus.UNPAID, calc.commission.status)
        assertEquals(FundStatus.UNPAID, calc.fund.status)
        assertFalse(calc.fund.settled)
        assertEquals(6_000L, calc.estimatedProfitCents)
        assertEquals(0L, calc.settledProfitCents)
        assertFalse(calc.countedSettled)
    }

    @Test fun deposit_then_platform_pending_then_settled_with_fee() {
        val o = order()
        val costs = listOf(cost("c1", "o1", 10_000L))
        val deposit = direct("pay1", "o1", 8_000L)

        var c = calcOrder(o, costs, listOf(deposit), emptyList())
        assertEquals(8_000L, c.fund.grossReceivedCents)
        assertEquals(8_000L, c.fund.netReceivedCents)
        assertEquals(12_000L, c.fund.customerDueCents)
        assertEquals(FundStatus.PARTIAL, c.fund.status)
        assertFalse(c.fund.settled)

        // 客户已付给平台 12,000，平台还未放款 → 平台待放款，不算已到账，不结清
        val pending = platform("pay2", "o1", 12_000L, received = false, fee = 600L)
        c = calcOrder(o, costs, listOf(deposit, pending), emptyList())
        assertEquals(8_000L, c.fund.grossReceivedCents)
        assertEquals(12_000L, c.fund.platformPendingCents)
        assertEquals(0L, c.fund.platformFeeCents)
        assertEquals(0L, c.fund.customerDueCents)
        assertEquals(FundStatus.PLATFORM_PENDING, c.fund.status)
        assertFalse(c.fund.settled)
        assertEquals(6_000L, c.estimatedProfitCents) // 未到账的平台手续费暂不计入利润

        // 平台放款：12,000 - 600 手续费实际到账 11,400 → 总额 20,000 结清
        val released = pending.copy(received = true, receivedDate = "2026-12-20")
        c = calcOrder(o, costs, listOf(deposit, released), emptyList())
        assertEquals(20_000L, c.fund.grossReceivedCents)
        assertEquals(600L, c.fund.platformFeeCents)
        assertEquals(19_400L, c.fund.netReceivedCents)
        assertEquals(0L, c.fund.platformPendingCents)
        assertEquals(FundStatus.SETTLED, c.fund.status)
        assertTrue(c.fund.settled)
        assertTrue(c.countedSettled)
        // 已结清利润 = 合同 200 - 已付成本 100 - 佣金 40 - 平台手续费 6 = 54
        assertEquals(5_400L, c.settledProfitCents)
    }

    @Test fun platform_fee_is_capped_at_payment_amount() {
        val p = platform("p1", "o1", 1_000L, received = true, fee = 2_000L)
        assertEquals(1_000L, effectiveFee(p))
        val d = direct("d1", "o1", 1_000L)
        assertEquals(0L, effectiveFee(d))
    }

    @Test fun manual_commission_overrides_rate_and_partial_payments() {
        val o = order(mode = CommissionMode.MANUAL, manual = 2_500L)
        val costs = listOf(cost("c1", "o1", 10_000L))

        var c = calcOrder(o, costs, emptyList(), emptyList())
        assertEquals(2_500L, c.commission.dueCents)
        assertEquals(CommissionStatus.UNPAID, c.commission.status)
        // 手动佣金 25：200 - 100 - 25 = 75
        assertEquals(7_500L, c.estimatedProfitCents)

        c = calcOrder(o, costs, emptyList(), listOf(CommissionPayment(id = "cm1", orderId = "o1", amountCents = 1_000L)))
        assertEquals(1_000L, c.commission.paidCents)
        assertEquals(1_500L, c.commission.unpaidCents)
        assertEquals(CommissionStatus.PARTIAL, c.commission.status)
        // 佣金未付清也全部计入利润
        assertEquals(7_500L, c.estimatedProfitCents)

        c = calcOrder(
            o, costs, emptyList(),
            listOf(
                CommissionPayment(id = "cm1", orderId = "o1", amountCents = 1_000L),
                CommissionPayment(id = "cm2", orderId = "o1", amountCents = 1_500L),
            ),
        )
        assertEquals(0L, c.commission.unpaidCents)
        assertEquals(CommissionStatus.PAID, c.commission.status)
    }

    @Test fun cost_fallback_uses_order_expected_cost_and_only_paid_counts_as_actual() {
        val o = order(expectedCost = 5_000L)
        var c = calcOrder(o, emptyList(), emptyList(), emptyList())
        assertEquals(5_000L, c.cost.expectedCents)
        assertEquals(0L, c.cost.paidCents)
        assertEquals(0L, c.cost.unpaidCents)
        assertEquals(11_000L, c.estimatedProfitCents) // 200 - 50 - 40 = 110

        val costs = listOf(
            cost("c1", "o1", 3_000L, paid = true),
            cost("c2", "o1", 2_000L, paid = false),
            CostRecord(id = "c3", orderId = "o1", amountCents = 9_999L, paid = true, deletedAt = "x"),
        )
        c = calcOrder(o, costs, emptyList(), emptyList())
        assertEquals(5_000L, c.cost.expectedCents)
        assertEquals(3_000L, c.cost.paidCents)
        assertEquals(2_000L, c.cost.unpaidCents)

        // 全部付清且结清：已结清利润用已支付成本 5,000 → 200 - 50 - 40 = 110
        val settled = o.copy(bizStatus = Biz.COMPLETED)
        val fullPay = listOf(direct("p1", "o1", 20_000L))
        val paidCosts = listOf(cost("c1", "o1", 3_000L), cost("c2", "o1", 2_000L))
        c = calcOrder(settled, paidCosts, fullPay, emptyList())
        assertTrue(c.fund.settled)
        assertEquals(11_000L, c.settledProfitCents)
    }

    @Test fun zero_contract_needs_completed_status_and_negative_profit_allowed() {
        val o = order(contract = 0L, expectedCost = 0L, costBase = 0L)
        assertFalse(calcOrder(o, emptyList(), emptyList(), emptyList()).fund.settled)
        val done = o.copy(bizStatus = Biz.COMPLETED)
        assertTrue(calcOrder(done, emptyList(), emptyList(), emptyList()).fund.settled)

        val loss = order(contract = 10_000L, costBase = 10_000L, rate = 40.0)
        val c = calcOrder(loss, listOf(cost("c1", "o1", 15_000L)), emptyList(), emptyList())
        assertEquals(-5_000L, c.estimatedProfitCents)
        assertEquals(0L, c.commission.dueCents) // 合同 - 成本基数 为负时按 0 计
    }

    @Test fun cancelled_order_is_inactive_and_not_counted() {
        val o = order(biz = Biz.CANCELLED)
        val c = calcOrder(o, listOf(cost("c1", "o1", 10_000L)), listOf(direct("p1", "o1", 20_000L)), emptyList())
        assertFalse(c.active)
        assertFalse(c.countedSettled)
        assertEquals(0L, c.settledProfitCents)
    }

    // ---------- 项目汇总与全局汇总 ----------

    private fun sample(): Triple<List<Order>, List<CostRecord>, List<PaymentRecord>> {
        // o1：已结清（合同 200、成本 100 已付、佣金 40 未付、直接收款 200）→ 结清利润 60（佣金未付也计入）
        val o1 = order(id = "o1", biz = Biz.COMPLETED)
        // o2：进行中（合同 300、待支付成本 120、成本基数 100、比例 40 → 佣金 80）
        // 预计利润 = 300 - 120 - 80 = 100
        val o2 = order(id = "o2", contract = 30_000L, costBase = 10_000L)
        // o3：已取消，不应计入任何汇总
        val o3 = order(id = "o3", contract = 99_000L, biz = Biz.CANCELLED)
        val orders = listOf(o1, o2, o3)
        val costs = listOf(
            cost("c1", "o1", 10_000L),
            cost("c2", "o2", 12_000L, paid = false),
        )
        val pays = listOf(direct("p1", "o1", 20_000L))
        return Triple(orders, costs, pays)
    }

    @Test fun project_summary_separates_estimated_and_settled_profit() {
        val (orders, costs, pays) = sample()
        val p = Project(id = "p1", name = "项目一")
        val c = calcProject(p, orders, costs, pays, emptyList())
        assertEquals(2, c.orderCount)
        assertEquals(1, c.settledCount)
        assertEquals(1, c.activeCount)
        assertEquals(20_000L, c.incomeCents)
        assertEquals(10_000L, c.costCents)
        assertEquals(22_000L, c.expectedCostCents)
        assertEquals(10_000L, c.estimatedProfitCents)
        assertEquals(6_000L, c.settledProfitCents)
        assertEquals(12_000L, c.commissionOwedCents) // o1 未付 40 + o2 未付 80
        assertEquals(30_000L, c.receivableCents)
        assertEquals(20_000L, c.receivedCents)
        assertEquals(0L, c.platformPendingCents)
    }

    @Test fun global_summary_counts_only_live_projects_and_orders() {
        val (orders, costs, pays) = sample()
        val live = Project(id = "p1", name = "项目一")
        val dead = Project(id = "p2", name = "已删除项目", deletedAt = "x")
        val orphan = order(id = "o4", projectId = "p2", contract = 50_000L)
        val g = calcGlobal(listOf(live, dead), orders + orphan, costs, pays, emptyList())
        assertEquals(10_000L, g.estimatedProfitCents)
        assertEquals(6_000L, g.settledProfitCents)
        assertEquals(30_000L, g.receivableCents)
        assertEquals(20_000L, g.receivedCents)
        assertEquals(0L, g.platformPendingCents)
        assertEquals(10_000L, g.advancedCostCents)
        assertEquals(12_000L, g.commissionOwedCents)
        assertEquals(1, g.activeOrderCount)
        assertEquals(1, g.todoOrdered)
        assertEquals(0, g.todoDeliver)
        assertEquals(1, g.todoReceivable)
        assertEquals(2, g.todoCommission) // o1 与 o2 佣金均未付
    }

    @Test fun project_orders_are_scoped_by_project() {
        val (orders, costs, pays) = sample()
        val p2 = Project(id = "p2", name = "项目二")
        val moved = order(id = "o9", projectId = "p2", contract = 10_000L, costBase = 0L)
        val c = calcProject(p2, orders + moved, costs, pays, emptyList())
        assertEquals(1, c.orderCount)
        assertEquals(6_000L, c.estimatedProfitCents) // 100 - 0 - 40
        assertEquals(0, c.settledCount)
        assertEquals(10_000L, c.receivableCents)
    }
}
