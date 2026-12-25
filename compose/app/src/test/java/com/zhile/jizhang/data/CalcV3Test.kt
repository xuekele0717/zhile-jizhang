package com.zhile.jizhang.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v3 新增口径的纯逻辑测试：新单号规则、账号运营成本、账号 / 全局经营利润不重复扣减、
 * 未支付运营成本只影响利润不影响现金、退款对资金与利润的影响。
 */
class CalcV3Test {

    private fun order(
        id: String,
        projectId: String,
        contract: Long = 20_000L,
        costBase: Long = 10_000L,
        rate: Double = 40.0,
        biz: String = Biz.ORDERED,
    ) = Order(
        id = id, projectId = projectId, name = "订单 $id", createdAt = "2026-12-01",
        contractCents = contract, expectedCostCents = costBase, costBaseCents = costBase,
        commissionRate = rate, bizStatus = biz,
    )

    private fun cost(id: String, orderId: String, cents: Long, paid: Boolean = true) =
        CostRecord(id = id, orderId = orderId, name = "成本", amountCents = cents, paid = paid)

    private fun direct(id: String, orderId: String, cents: Long, date: String = "2026-12-05") =
        PaymentRecord(
            id = id, orderId = orderId, type = PaymentType.DIRECT, label = "货款",
            amountCents = cents, received = true, date = date, receivedDate = date,
        )

    private fun refund(id: String, orderId: String, cents: Long, date: String = "2026-12-10") =
        RefundRecord(id = id, orderId = orderId, amountCents = cents, date = date)

    // ---------- 单号规则 ----------

    @Test fun order_id_follows_rule_and_increments_serial() {
        assertEquals("ZLNN-P1-2026.12.24机械设计", newOrderId(emptyList(), "机械设计", "2026-12-24"))
        assertEquals("ZLNN-P1-2026.12.24土木工程", newOrderId(emptyList(), "土木工程", "2026-12-24"))
        assertEquals("ZLNN-P1-2026.12.24", newOrderId(emptyList(), "", "2026-12-24"))

        val existing = listOf(
            "ZLNN-P1-2026.12.24机械设计",
            "ZLNN-P2-2026.12.25数媒",
            "OLD-0001",
        )
        assertEquals("ZLNN-P3-2026.12.26土木工程", newOrderId(existing, "土木工程", "2026-12-26"))
        // 相同序号已占用时跳过
        val clash = listOf("ZLNN-P1-2026.12.24机械设计", "ZLNN-P2-2026.12.24机械设计")
        // max 是 2，下一个候选为 P3，不与已有冲突
        assertEquals("ZLNN-P3-2026.12.24机械设计", newOrderId(clash, "机械设计", "2026-12-24"))

        assertEquals(1, orderSerialOf("ZLNN-P1-2026.12.24机械设计"))
        assertEquals(12, orderSerialOf("ZLNN-P12-2026.12.24"))
        assertNull(orderSerialOf("OLD-0001"))
    }

    // ---------- 账号运营成本与利润 ----------

    @Test fun operating_cost_reduces_account_and_global_profit_only_once() {
        val a = Account(id = "a1", name = "账号A")
        val projects = listOf(
            Project(id = "p1", name = "项目1", accountId = "a1"),
            Project(id = "p2", name = "项目2", accountId = "a1"),
        )
        val orders = listOf(order("o1", "p1"), order("o2", "p2"))
        val costs = listOf(cost("c1", "o1", 10_000L), cost("c2", "o2", 10_000L))
        val opCosts = listOf(
            OperatingCost(
                id = "oc1", accountId = "a1", type = OpCostType.PROMO, date = "2026-12-03",
                amountCents = 5_000L, paid = true, name = "推广",
            ),
            OperatingCost(
                id = "oc2", accountId = "a1", type = OpCostType.REPOST, date = "2026-12-04",
                count = 5, unitPriceCents = 400L, paid = false,
            ),
        )

        val ac = calcAccount(
            a, projects, orders, costs, emptyList(), emptyList(), emptyList(), opCosts, "2026-12",
        )
        assertEquals(2, ac.projectCount)
        assertEquals(2, ac.orderCount)
        assertEquals(12_000L, ac.orderProfitTotalCents) // 两单各 200-100-40=60 元
        assertEquals(7_000L, ac.monthPromoCents + ac.monthRepostCents)
        assertEquals(5_000L, ac.monthPromoCents)
        assertEquals(2_000L, ac.monthRepostCents)
        assertEquals(7_000L, ac.monthOpCostCents)
        assertEquals(7_000L, ac.totalOpCostCents)
        assertEquals(2_000L, ac.opCostUnpaidCents)
        assertEquals(1, ac.opCostUnpaidCount)
        // 账号经营利润 = 订单利润合计 - 累计运营成本（未支付也计入已发生费用）
        assertEquals(5_000L, ac.businessProfitCents)
        // 本月订单利润只算本月结清订单（这两单还没回款，为 0），再扣本月运营成本 70 元
        assertEquals(-7_000L, ac.monthBusinessProfitCents)

        // 项目页面不扣运营成本，项目利润各自独立
        val p1c = calcProject(projects[0], orders, costs, emptyList(), emptyList())
        assertEquals(6_000L, p1c.estimatedProfitCents)
        assertEquals(0L, p1c.settledProfitCents)

        val g = calcGlobal(
            projects, orders, costs, emptyList(), emptyList(), listOf(a), opCosts,
            emptyList(), "2026-12",
        )
        assertEquals(12_000L, g.orderProfitTotalCents)
        assertEquals(7_000L, g.operatingCostCents)
        assertEquals(2_000L, g.operatingCostUnpaidCents)
        assertEquals(1, g.todoOpCost)
        assertEquals(5_000L, g.businessProfitCents)
        // 同样：本月没有结清订单，本月经营利润 = 0 − 本月运营成本 70 元
        assertEquals(-7_000L, g.monthBusinessProfitCents)
        // 运营成本只在账号/整体层面扣一次
        assertEquals(g.orderProfitTotalCents - g.operatingCostCents, g.businessProfitCents)
    }

    @Test fun account_without_projects_has_zero_order_profit_and_only_its_op_costs() {
        val a1 = Account(id = "a1", name = "A1")
        val a2 = Account(id = "a2", name = "A2")
        val p2 = Project(id = "p2", name = "P2", accountId = "a2")
        val o2 = order("o2", "p2")
        val costs = listOf(cost("c2", "o2", 10_000L))
        val opCosts = listOf(
            OperatingCost(id = "oc1", accountId = "a1", type = OpCostType.OTHER, date = "2026-12-02", amountCents = 3_000L),
            OperatingCost(id = "oc2", accountId = "a2", type = OpCostType.OTHER, date = "2026-12-02", amountCents = 1_000L),
        )
        val c1 = calcAccount(a1, listOf(p2), listOf(o2), costs, emptyList(), emptyList(), emptyList(), opCosts, "2026-12")
        assertEquals(0, c1.projectCount)
        assertEquals(0L, c1.orderProfitTotalCents)
        assertEquals(3_000L, c1.totalOpCostCents)
        assertEquals(-3_000L, c1.businessProfitCents)

        val c2 = calcAccount(a2, listOf(p2), listOf(o2), costs, emptyList(), emptyList(), emptyList(), opCosts, "2026-12")
        assertEquals(6_000L, c2.orderProfitTotalCents)
        assertEquals(1_000L, c2.totalOpCostCents)
        assertEquals(5_000L, c2.businessProfitCents)

        val g = calcGlobal(
            listOf(p2), listOf(o2), costs, emptyList(), emptyList(), listOf(a1, a2), opCosts,
            emptyList(), "2026-12",
        )
        assertEquals(6_000L, g.orderProfitTotalCents)
        assertEquals(4_000L, g.operatingCostCents)
        assertEquals(2_000L, g.businessProfitCents) // 订单利润 6000 - 运营成本 4000
    }

    // ---------- 现金口径 ----------

    @Test fun unpaid_op_cost_affects_profit_but_not_cash_flow() {
        val a = Account(id = "a1", name = "账号A")
        val p = Project(id = "p1", name = "P", accountId = "a1")
        val o = order("o1", "p1")
        val costs = listOf(cost("c1", "o1", 10_000L))
        val opCosts = listOf(
            OperatingCost(id = "oc1", accountId = "a1", type = OpCostType.PROMO, date = "2026-12-03", amountCents = 5_000L, paid = true),
            OperatingCost(id = "oc2", accountId = "a1", type = OpCostType.PROMO, date = "2026-12-04", amountCents = 3_000L, paid = false),
        )
        val ac = calcAccount(a, listOf(p), listOf(o), costs, emptyList(), emptyList(), emptyList(), opCosts, "2026-12")
        assertEquals(8_000L, ac.totalOpCostCents)
        assertEquals(3_000L, ac.opCostUnpaidCents)
        assertEquals(6_000L - 8_000L, ac.businessProfitCents)

        val flows = calcCashFlows(listOf(p), listOf(o), costs, emptyList(), emptyList(), emptyList(), opCosts, listOf(a))
        assertEquals(2, flows.size) // 已付成本 -100 元、已付推广 -50 元；未付推广不进流水
        assertEquals(-15_000L, flows.sumOf { it.amountCents })
    }

    // ---------- 退款 ----------

    @Test fun refund_marks_refunded_and_excludes_settled_profit() {
        val o = order("o1", "p1")
        val costs = listOf(cost("c1", "o1", 10_000L))
        val pays = listOf(direct("pay1", "o1", 20_000L))
        val refs = listOf(refund("r1", "o1", 5_000L))

        val c = calcOrder(o, costs, pays, emptyList(), refs)
        assertEquals(FundStatus.REFUNDED, c.fund.status)
        assertEquals(5_000L, c.fund.refundCents)
        assertEquals(15_000L, c.fund.netReceivedCents) // 已到账 200 - 退款 50
        assertEquals(5_000L, c.fund.customerDueCents)  // 合同 200 - 已到账 200 + 退款 50
        assertFalse(c.fund.settled)
        assertFalse(c.countedSettled)
        assertEquals(0L, c.settledProfitCents)
        assertEquals(1_000L, c.estimatedProfitCents) // 200 - 50 - 100 - 40

        val p = Project(id = "p1", name = "P", accountId = "a1")
        val pc = calcProject(p, listOf(o), costs, pays, emptyList(), refs)
        assertEquals(0L, pc.settledProfitCents)
        assertEquals(1_000L, pc.estimatedProfitCents)
        assertEquals(5_000L, pc.refundCents)
        assertEquals(15_000L, pc.receivedCents)

        // 退款计入现金流出
        val flows = calcCashFlows(listOf(p), listOf(o), costs, pays, emptyList(), refs)
        assertEquals(-5_000L, flows.filter { it.kind == CashFlowKind.REFUND }.sumOf { it.amountCents })
        // 现金流入按实际到账记 200 元，退款单独作为 50 元流出
        assertEquals(20_000L, flows.filter { it.kind == CashFlowKind.INCOME }.sumOf { it.amountCents })
        assertEquals(-5_000L, flows.filter { it.kind == CashFlowKind.REFUND }.sumOf { it.amountCents })
    }

    @Test fun full_refund_turns_profit_negative_after_costs() {
        val o = order("o1", "p1")
        val costs = listOf(cost("c1", "o1", 10_000L))
        val pays = listOf(direct("pay1", "o1", 20_000L))
        val refs = listOf(refund("r1", "o1", 20_000L))
        val c = calcOrder(o, costs, pays, emptyList(), refs)
        assertEquals(FundStatus.REFUNDED, c.fund.status)
        assertFalse(c.fund.settled)
        // 收入 200 − 退款 200 − 成本 100 − 佣金 40 = −140 元
        assertEquals(-14_000L, c.estimatedProfitCents)
        assertTrue(c.estimatedProfitCents <= 0L)
    }
}
