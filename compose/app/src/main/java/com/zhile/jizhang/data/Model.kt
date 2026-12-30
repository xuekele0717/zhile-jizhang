package com.zhile.jizhang.data

import org.json.JSONObject
import java.util.UUID

const val DEFAULT_COMMISSION_RATE = 40.0
const val DEFAULT_REPOST_PRICE_CENTS = 400L

/** 生成新的记录 id */
fun newId(): String = UUID.randomUUID().toString()

/** 单号内置专业类别 */
val ORDER_CATEGORIES = listOf("机械设计", "土木工程", "数媒")

/**
 * 生成订单编号（默认规则）：ZLNN-P{第几单}-{yyyy.MM.dd}-{类别}
 * 例：ZLNN-P4-2026.12.25-机械设计。序号取已有同规则单号的最大序号 + 1（所有店铺共用）；类别可自定义（可留空）。
 */
fun newOrderId(existing: Collection<String>, category: String = "", date: String = today()): String {
    val prefix = "ZLNN-P"
    val regex = Regex("^ZLNN-P(\\d+)-")
    var maxNo = 0
    for (id in existing) {
        val m = regex.find(id) ?: continue
        val n = m.groupValues[1].toIntOrNull() ?: continue
        if (n > maxNo) maxNo = n
    }
    val d = date.trim().replace("-", ".").ifBlank { today().replace("-", ".") }
    val cat = category.trim()
    // 类别前加短横线，与「第几单-日期」保持同一层级：ZLNN-P4-2026.12.25-机械设计
    val catPart = if (cat.isEmpty()) "" else "-$cat"
    var serial = maxNo + 1
    while (true) {
        val id = "$prefix$serial-$d$catPart"
        if (existing.none { it == id }) return id
        serial++
    }
}

/** 从订单编号中提取 {第几单} 序号，非新规则单号返回 null */
fun orderSerialOf(id: String): Int? = Regex("^ZLNN-P(\\d+)-").find(id)?.groupValues?.get(1)?.toIntOrNull()

/** 从订单编号中提取类别（最后一个短横线之后的部分，兼容旧版无分隔的格式） */
fun orderCategoryOf(id: String): String = Regex("^ZLNN-P\\d+-[0-9.]+-?(.*)$").find(id)?.groupValues?.get(1).orEmpty()

/** 按所属账号（店铺）名称推断默认订单类别：土木 → 土木工程，机械 → 机械设计，其它 → 默认第一项 */
fun defaultCategoryForAccountName(accountName: String): String {
    val n = accountName.trim()
    return when {
        "机械" in n -> "机械设计"
        "土木" in n -> "土木工程"
        else -> ORDER_CATEGORIES.first()
    }
}

/** 改类别时重建标准订单编号：保留原 P 序号与原日期，只替换尾部类别；非标准编号返回 null */
fun orderIdWithCategory(oldId: String, category: String): String? {
    val m = Regex("^(ZLNN-P\\d+)-(\\d{4})[.-](\\d{1,2})[.-](\\d{1,2})(.*)$").find(oldId.trim()) ?: return null
    val g = m.groupValues
    val ymd = "${g[2]}.${g[3].padStart(2, '0')}.${g[4].padStart(2, '0')}"
    val cat = category.trim()
    val catPart = if (cat.isEmpty()) "" else "-$cat"
    return "${g[1]}-$ymd$catPart"
}

/** 业务状态（订单处于哪个阶段） */
object Biz {
    const val ORDERED = "ordered"
    const val MAKING = "making"
    const val TO_DELIVER = "to_deliver"
    const val DELIVERED = "delivered"
    const val COMPLETED = "completed"
    const val CANCELLED = "cancelled"
    val progress = listOf(ORDERED, MAKING, COMPLETED)
    val all = progress + CANCELLED

    fun label(status: String): String = when (status) {
        MAKING -> "制作中"
        TO_DELIVER -> "制作中"
        DELIVERED -> "已完成"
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
    const val REFUNDED = "refunded"

    fun label(status: String): String = when (status) {
        PARTIAL -> "部分到账"
        PLATFORM_PENDING -> "平台待放款"
        SETTLED -> "已回款"
        REFUNDED -> "已退款"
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
        PAID -> "佣金已付"
        PARTIAL -> "佣金部分付"
        UNPAID -> "佣金待付"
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

/** 运营账号状态 */
object AccountStatus {
    const val ACTIVE = "active"
    const val PAUSED = "paused"
    const val DISABLED = "disabled"
    val all = listOf(ACTIVE, PAUSED, DISABLED)

    fun label(status: String): String = when (status) {
        PAUSED -> "已暂停"
        DISABLED -> "已停用"
        else -> "运营中"
    }
}

/** 项目状态 */
object ProjectStatus {
    const val ACTIVE = "active"
    const val COMPLETED = "completed"
    const val ARCHIVED = "archived"
    val all = listOf(ACTIVE, COMPLETED, ARCHIVED)

    fun label(status: String): String = when (status) {
        COMPLETED -> "已完成"
        ARCHIVED -> "已归档"
        else -> "进行中"
    }
}

/** 账号运营成本类型 */
object OpCostType {
    const val REPOST = "repost"
    const val PROMO = "promo"
    const val OTHER = "other"
    val all = listOf(REPOST, PROMO, OTHER)

    fun label(type: String): String = when (type) {
        REPOST -> "补单费用"
        PROMO -> "推广费用"
        else -> "其他费用"
    }
}

/** 运营账号（账号 → 项目 → 订单层级的最上层） */
data class Account(
    val id: String = newId(),
    val name: String = "",
    val code: String = "",
    val startDate: String = "",
    val status: String = AccountStatus.ACTIVE,
    /** 默认补单单价（分/次），初始 4 元，修改只影响之后新建的记录 */
    val defaultRepostPriceCents: Long = DEFAULT_REPOST_PRICE_CENTS,
    val note: String = "",
    val avatarText: String = "",
    val avatarColor: String = "",
    val avatarImage: String = "",
    val createdAt: String = "",
    val updatedAt: String = "",
    val deletedAt: String = "",
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("code", code)
        put("startDate", startDate)
        put("status", status)
        put("defaultRepostPriceCents", defaultRepostPriceCents)
        put("note", note)
        put("avatarText", avatarText)
        put("avatarColor", avatarColor)
        put("avatarImage", avatarImage)
        put("createdAt", createdAt)
        put("updatedAt", updatedAt)
        put("deletedAt", deletedAt)
    }

    companion object {
        fun fromJson(o: JSONObject) = Account(
            id = o.str("id").ifBlank { newId() },
            name = o.str("name"),
            code = o.str("code"),
            startDate = o.str("startDate"),
            status = o.str("status").ifBlank { AccountStatus.ACTIVE },
            defaultRepostPriceCents = o.lng("defaultRepostPriceCents", DEFAULT_REPOST_PRICE_CENTS).coerceAtLeast(0L),
            note = o.str("note"),
            avatarText = o.str("avatarText"),
            avatarColor = o.str("avatarColor"),
            avatarImage = o.str("avatarImage"),
            createdAt = o.str("createdAt"),
            updatedAt = o.str("updatedAt"),
            deletedAt = o.str("deletedAt"),
        )
    }
}

/** 账号运营成本（补单 / 推广 / 其他），只归属于账号，不分摊到项目或订单 */
data class OperatingCost(
    val id: String = newId(),
    val accountId: String = "",
    /** OpCostType */
    val type: String = OpCostType.PROMO,
    /** 发生日期 yyyy-MM-dd */
    val date: String = "",
    /** 补单次数（仅补单） */
    val count: Int = 0,
    /** 补单单价快照（分/次，仅补单），之后修改账号默认单价不影响历史 */
    val unitPriceCents: Long = 0L,
    /** 金额（分）：补单时等于 次数 × 单价快照；推广/其他直接填写 */
    val amountCents: Long = 0L,
    /** 费用名称（其他费用使用；推广可留空） */
    val name: String = "",
    /** 推广渠道（可选） */
    val channel: String = "",
    val note: String = "",
    /** 是否已支付：已支付计入实际现金支出；未支付为待支付（仍计入已发生运营费用） */
    val paid: Boolean = true,
    val createdAt: String = "",
    val deletedAt: String = "",
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("accountId", accountId)
        put("type", type)
        put("date", date)
        put("count", count)
        put("unitPriceCents", unitPriceCents)
        put("amountCents", amountCents)
        put("name", name)
        put("channel", channel)
        put("note", note)
        put("paid", paid)
        put("createdAt", createdAt)
        put("deletedAt", deletedAt)
    }

    companion object {
        fun fromJson(o: JSONObject) = OperatingCost(
            id = o.str("id").ifBlank { newId() },
            accountId = o.str("accountId"),
            type = o.str("type").ifBlank { OpCostType.PROMO },
            date = o.str("date"),
            count = o.optInt("count", 0).coerceAtLeast(0),
            unitPriceCents = o.lng("unitPriceCents").coerceAtLeast(0L),
            amountCents = o.lng("amountCents").coerceAtLeast(0L),
            name = o.str("name"),
            channel = o.str("channel"),
            note = o.str("note"),
            paid = o.bl("paid", true),
            createdAt = o.str("createdAt"),
            deletedAt = o.str("deletedAt"),
        )
    }
}

/** 运营成本实际金额（分）：补单按 次数 × 单价快照，其余按填写金额 */
fun opCostAmount(c: OperatingCost): Long =
    if (c.type == OpCostType.REPOST) c.count.coerceAtLeast(0).toLong() * c.unitPriceCents.coerceAtLeast(0L)
    else c.amountCents.coerceAtLeast(0L)

data class Project(
    val id: String = newId(),
    val name: String = "",
    /** 所属账号（必填；一个项目只能归属一个账号） */
    val accountId: String = "",
    /** 项目类别：机械设计 / 土木工程 / 数媒（可留空） */
    val category: String = "",
    /** 项目编号（自动生成，可修改） */
    val code: String = "",
    val description: String = "",
    val createdAt: String = "",
    val commissionRate: Double = DEFAULT_COMMISSION_RATE,
    /** ProjectStatus */
    val status: String = ProjectStatus.ACTIVE,
    val archived: Boolean = false,
    val deletedAt: String = "",
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("accountId", accountId)
        put("category", category)
        put("code", code)
        put("description", description)
        put("createdAt", createdAt)
        put("commissionRate", commissionRate)
        put("status", status)
        put("archived", archived)
        put("deletedAt", deletedAt)
    }

    companion object {
        fun fromJson(o: JSONObject) = Project(
            id = o.str("id").ifBlank { newId() },
            name = o.str("name"),
            accountId = o.str("accountId"),
            category = o.str("category"),
            code = o.str("code"),
            description = o.str("description"),
            createdAt = o.str("createdAt"),
            commissionRate = o.dbl("commissionRate", DEFAULT_COMMISSION_RATE).coerceIn(0.0, 100.0),
            status = o.str("status").ifBlank { ProjectStatus.ACTIVE },
            archived = o.bl("archived"),
            deletedAt = o.str("deletedAt"),
        )
    }
}

data class Order(
    val id: String = newId(),
    val projectId: String = "",
    val name: String = "",
    /** 客户名称或备注（可选） */
    val customer: String = "",
    /** 单号类别（用于新单号末尾，如 机械设计 / 土木工程 / 数媒，可自定义） */
    val category: String = "",
    val createdAt: String = "",
    /** 交付日期（可选） */
    val deliveredAt: String = "",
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
    /** 订单截图列表（JSON 数组，见 Shot.kt） */
    val shotsJson: String = "",
    /** 派单群名（兼容旧数据，用于复制派单文案兜底） */
    val groupName: String = "",
    /** 派单序号（群里的第几单） */
    val seqText: String = "",
    /** 派单类型：课设 / 毕设 */
    val orderType: String = "课设",
    /** 派单文案里的交付时间原文（留空则按订单交付日期自动生成） */
    val dispatchDeadline: String = "",
    /** 课设确认需求单（按行保存，用于复制） */
    val requirement: String = "",
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("projectId", projectId)
        put("name", name)
        put("customer", customer)
        put("category", category)
        put("createdAt", createdAt)
        put("deliveredAt", deliveredAt)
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
        put("shotsJson", shotsJson)
        put("groupName", groupName)
        put("seqText", seqText)
        put("orderType", orderType)
        put("dispatchDeadline", dispatchDeadline)
        put("requirement", requirement)
    }

    companion object {
        fun fromJson(o: JSONObject) = Order(
            id = o.str("id").ifBlank { newId() },
            projectId = o.str("projectId"),
            name = o.str("name").ifBlank { "订单" },
            customer = o.str("customer"),
            category = o.str("category"),
            createdAt = o.str("createdAt"),
            deliveredAt = o.str("deliveredAt"),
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
            shotsJson = o.str("shotsJson"),
            groupName = o.str("groupName"),
            seqText = o.str("seqText"),
            orderType = o.str("orderType").ifBlank { "课设" },
            dispatchDeadline = o.str("dispatchDeadline"),
            requirement = o.str("requirement"),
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

/** 退款记录（实际退还给客户的金额，冲减已到账与收入） */
data class RefundRecord(
    val id: String = newId(),
    val orderId: String = "",
    val amountCents: Long = 0L,
    val date: String = "",
    val channel: String = "",
    val note: String = "",
    val createdAt: String = "",
    val deletedAt: String = "",
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("orderId", orderId)
        put("amountCents", amountCents)
        put("date", date)
        put("channel", channel)
        put("note", note)
        put("createdAt", createdAt)
        put("deletedAt", deletedAt)
    }

    companion object {
        fun fromJson(o: JSONObject) = RefundRecord(
            id = o.str("id").ifBlank { newId() },
            orderId = o.str("orderId"),
            amountCents = o.lng("amountCents").coerceAtLeast(0L),
            date = o.str("date"),
            channel = o.str("channel"),
            note = o.str("note"),
            createdAt = o.str("createdAt"),
            deletedAt = o.str("deletedAt"),
        )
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
