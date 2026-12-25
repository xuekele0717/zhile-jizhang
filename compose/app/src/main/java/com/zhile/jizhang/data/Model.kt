package com.zhile.jizhang.data

import org.json.JSONObject
import java.util.UUID

const val DEFAULT_COMMISSION_RATE = 40.0

/** 生成新的记录 id */
fun newId(): String = UUID.randomUUID().toString()

/** 生成订单编号：ZL + 日期 + 4 位随机数（避免与已有编号重复） */
fun newOrderId(existing: Collection<String>): String {
    val day = today().replace("-", "")
    var guard = 0
    while (guard++ < 500) {
        val id = "ZL$day-" + (1000 + kotlin.random.Random.nextInt(9000))
        if (existing.none { it == id }) return id
    }
    return "ZL$day-" + System.currentTimeMillis().toString().takeLast(4)
}

/** 业务状态（订单处于哪个阶段） */
object Biz {
    const val ORDERED = "ordered"
    const val MAKING = "making"
    const val TO_DELIVER = "to_deliver"
    const val DELIVERED = "delivered"
    const val COMPLETED = "completed"
    const val CANCELLED = "cancelled"
    val progress = listOf(ORDERED, MAKING, TO_DELIVER, DELIVERED, COMPLETED)

    fun label(status: String): String = when (status) {
        MAKING -> "制作中"
        TO_DELIVER -> "待交付"
        DELIVERED -> "已交付"
        COMPLETED -> "已完成"
        CANCELLED -> "已取消"
        else -> "已下单"
    }
}

/** 资金状态（与业务状态独立） */
object FundStatus {
    const val UNPAID = "unpaid"
    const val PARTIAL = "partial"
    const val PLATFORM_PENDING = "platform_pending"
    const val SETTLED = "settled"

    fun label(status: String): String = when (status) {
        PARTIAL -> "部分到账"
        PLATFORM_PENDING -> "平台待放款"
        SETTLED -> "已结清"
        else -> "未收款"
    }
}

/** 佣金支付状态 */
object CommissionStatus {
    const val NONE = "none"
    const val UNPAID = "unpaid"
    const val PARTIAL = "partial"
    const val PAID = "paid"

    fun label(status: String): String = when (status) {
        PAID -> "已支付"
        PARTIAL -> "部分支付"
        UNPAID -> "待支付"
        else -> "无需支付"
    }
}

object CommissionMode {
    const val RATE = "rate"
    const val MANUAL = "manual"
}

object PaymentType {
    const val DIRECT = "direct"
    const val PLATFORM = "platform"

    fun label(type: String): String = if (type == PLATFORM) "平台交易" else "直接收款"
}

data class Project(
    val id: String = newId(),
    val name: String = "",
    val description: String = "",
    val createdAt: String = "",
    val commissionRate: Double = DEFAULT_COMMISSION_RATE,
    val archived: Boolean = false,
    val deletedAt: String = "",
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("description", description)
        put("createdAt", createdAt)
        put("commissionRate", commissionRate)
        put("archived", archived)
        put("deletedAt", deletedAt)
    }

    companion object {
        fun fromJson(o: JSONObject) = Project(
            id = o.str("id").ifBlank { newId() },
            name = o.str("name"),
            description = o.str("description"),
            createdAt = o.str("createdAt"),
            commissionRate = o.dbl("commissionRate", DEFAULT_COMMISSION_RATE).coerceIn(0.0, 100.0),
            archived = o.bl("archived"),
            deletedAt = o.str("deletedAt"),
        )
    }
}

data class Order(
    val id: String = newId(),
    val projectId: String = "",
    val name: String = "",
    val createdAt: String = "",
    val contractCents: Long = 0L,
    val expectedCostCents: Long = 0L,
    /** 佣金计算成本基数，新建时默认等于预计成本，历史订单不随成本修改而自动变化 */
    val costBaseCents: Long = 0L,
    val commissionRate: Double = DEFAULT_COMMISSION_RATE,
    val commissionMode: String = CommissionMode.RATE,
    val manualCommissionCents: Long = 0L,
    val bizStatus: String = Biz.ORDERED,
    val note: String = "",
    val updatedAt: String = "",
    val archived: Boolean = false,
    val deletedAt: String = "",
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("projectId", projectId)
        put("name", name)
        put("createdAt", createdAt)
        put("contractCents", contractCents)
        put("expectedCostCents", expectedCostCents)
        put("costBaseCents", costBaseCents)
        put("commissionRate", commissionRate)
        put("commissionMode", commissionMode)
        put("manualCommissionCents", manualCommissionCents)
        put("bizStatus", bizStatus)
        put("note", note)
        put("updatedAt", updatedAt)
        put("archived", archived)
        put("deletedAt", deletedAt)
    }

    companion object {
        fun fromJson(o: JSONObject) = Order(
            id = o.str("id").ifBlank { newId() },
            projectId = o.str("projectId"),
            name = o.str("name").ifBlank { "订单" },
            createdAt = o.str("createdAt"),
            contractCents = o.lng("contractCents"),
            expectedCostCents = o.lng("expectedCostCents"),
            costBaseCents = o.lng("costBaseCents"),
            commissionRate = o.dbl("commissionRate", DEFAULT_COMMISSION_RATE).coerceIn(0.0, 100.0),
            commissionMode = if (o.str("commissionMode") == CommissionMode.MANUAL) CommissionMode.MANUAL else CommissionMode.RATE,
            manualCommissionCents = o.lng("manualCommissionCents"),
            bizStatus = o.str("bizStatus").ifBlank { Biz.ORDERED },
            note = o.str("note"),
            updatedAt = o.str("updatedAt"),
            archived = o.bl("archived"),
            deletedAt = o.str("deletedAt"),
        )
    }
}

data class CostRecord(
    val id: String = newId(),
    val orderId: String = "",
    val name: String = "",
    val amountCents: Long = 0L,
    val payDate: String = "",
    val paid: Boolean = false,
    val note: String = "",
    val createdAt: String = "",
    val deletedAt: String = "",
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("orderId", orderId)
        put("name", name)
        put("amountCents", amountCents)
        put("payDate", payDate)
        put("paid", paid)
        put("note", note)
        put("createdAt", createdAt)
        put("deletedAt", deletedAt)
    }

    companion object {
        fun fromJson(o: JSONObject) = CostRecord(
            id = o.str("id").ifBlank { newId() },
            orderId = o.str("orderId"),
            name = o.str("name"),
            amountCents = o.lng("amountCents"),
            payDate = o.str("payDate"),
            paid = o.bl("paid"),
            note = o.str("note"),
            createdAt = o.str("createdAt"),
            deletedAt = o.str("deletedAt"),
        )
    }
}

data class PaymentRecord(
    val id: String = newId(),
    val orderId: String = "",
    /** direct = 直接收款；platform = 平台交易 */
    val type: String = PaymentType.DIRECT,
    /** 收款类型标签：一次性 / 定金 / 尾款 / 平台放款 等 */
    val label: String = "",
    /** 客户支付金额（分）；平台交易时 = 客户已付给平台的金额 */
    val amountCents: Long = 0L,
    val channel: String = "",
    /** 是否已实际到账。直接收款恒为 true；平台交易 false = 平台待放款 */
    val received: Boolean = true,
    /** 收款日期 / 客户付款日期 */
    val date: String = "",
    /** 实际到账日期 */
    val receivedDate: String = "",
    /** 平台手续费（分，只对已到账的平台交易生效） */
    val platformFeeCents: Long = 0L,
    val note: String = "",
    val createdAt: String = "",
    val deletedAt: String = "",
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("orderId", orderId)
        put("type", type)
        put("label", label)
        put("amountCents", amountCents)
        put("channel", channel)
        put("received", received)
        put("date", date)
        put("receivedDate", receivedDate)
        put("platformFeeCents", platformFeeCents)
        put("note", note)
        put("createdAt", createdAt)
        put("deletedAt", deletedAt)
    }

    companion object {
        fun fromJson(o: JSONObject): PaymentRecord {
            val type = if (o.str("type") == PaymentType.PLATFORM) PaymentType.PLATFORM else PaymentType.DIRECT
            val received = if (type == PaymentType.DIRECT) true else o.bl("received")
            return PaymentRecord(
                id = o.str("id").ifBlank { newId() },
                orderId = o.str("orderId"),
                type = type,
                label = o.str("label"),
                amountCents = o.lng("amountCents"),
                channel = o.str("channel"),
                received = received,
                date = o.str("date"),
                receivedDate = o.str("receivedDate"),
                platformFeeCents = o.lng("platformFeeCents").coerceAtLeast(0L),
                note = o.str("note"),
                createdAt = o.str("createdAt"),
                deletedAt = o.str("deletedAt"),
            )
        }
    }
}

data class CommissionPayment(
    val id: String = newId(),
    val orderId: String = "",
    val amountCents: Long = 0L,
    val payDate: String = "",
    val note: String = "",
    val createdAt: String = "",
    val deletedAt: String = "",
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("orderId", orderId)
        put("amountCents", amountCents)
        put("payDate", payDate)
        put("note", note)
        put("createdAt", createdAt)
        put("deletedAt", deletedAt)
    }

    companion object {
        fun fromJson(o: JSONObject) = CommissionPayment(
            id = o.str("id").ifBlank { newId() },
            orderId = o.str("orderId"),
            amountCents = o.lng("amountCents"),
            payDate = o.str("payDate"),
            note = o.str("note"),
            createdAt = o.str("createdAt"),
            deletedAt = o.str("deletedAt"),
        )
    }
}

/** 旧版手工流水（保留不做丢失，不参与新利润计算） */
data class Entry(
    val id: String = newId(),
    val projectId: String = "",
    /** income / expense */
    val type: String = "expense",
    val amount: Double = 0.0,
    val date: String = "",
    val time: String = "",
    val category: String = "",
    val platform: String = "",
    val orderNo: String = "",
    val note: String = "",
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("projectId", projectId)
        put("type", type)
        put("amount", amount)
        put("date", date)
        put("time", time)
        put("category", category)
        put("platform", platform)
        put("orderNo", orderNo)
        put("note", note)
    }

    companion object {
        fun fromJson(o: JSONObject) = Entry(
            id = o.str("id").ifBlank { newId() },
            projectId = o.str("projectId"),
            type = if (o.str("type") == "income") "income" else "expense",
            amount = o.dbl("amount", 0.0),
            date = o.str("date"),
            time = o.str("time"),
            category = o.str("category"),
            platform = o.str("platform"),
            orderNo = o.str("orderNo"),
            note = o.str("note"),
        )
    }
}

// ---------- JSON 读取小工具 ----------

internal fun JSONObject.str(key: String, def: String = ""): String =
    if (has(key) && !isNull(key)) optString(key, def) else def

internal fun JSONObject.lng(key: String, def: Long = 0L): Long =
    if (has(key) && !isNull(key)) optLong(key, def) else def

internal fun JSONObject.dbl(key: String, def: Double = 0.0): Double {
    if (!has(key) || isNull(key)) return def
    val v = optDouble(key, def)
    return if (v.isNaN()) def else v
}

internal fun JSONObject.bl(key: String, def: Boolean = false): Boolean =
    if (has(key) && !isNull(key)) optBoolean(key, def) else def
