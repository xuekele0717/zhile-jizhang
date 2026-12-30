package com.zhile.jizhang.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max

/** v2 账本数据（用于读取旧版与迁移） */
data class V2Data(
    val defaultCommissionRate: Double = DEFAULT_COMMISSION_RATE,
    val projects: List<Project> = emptyList(),
    val orders: List<Order> = emptyList(),
    val costs: List<CostRecord> = emptyList(),
    val payments: List<PaymentRecord> = emptyList(),
    val commissions: List<CommissionPayment> = emptyList(),
    val entries: List<Entry> = emptyList(),
)

/** v3 账本完整数据：账号 → 项目 → 订单，账号运营成本、退款与旧手工流水 */
data class V3Data(
    val defaultCommissionRate: Double = DEFAULT_COMMISSION_RATE,
    val accounts: List<Account> = emptyList(),
    val projects: List<Project> = emptyList(),
    val orders: List<Order> = emptyList(),
    val costs: List<CostRecord> = emptyList(),
    val payments: List<PaymentRecord> = emptyList(),
    val commissions: List<CommissionPayment> = emptyList(),
    val refunds: List<RefundRecord> = emptyList(),
    val opCosts: List<OperatingCost> = emptyList(),
    val entries: List<Entry> = emptyList(),
)

/** 导入预览计划（已将账号/项目 id 映射到现有或将新建的记录） */
data class ImportPlan(
    val addAccounts: List<Account> = emptyList(),
    val addProjects: List<Project> = emptyList(),
    val addOrders: List<Order> = emptyList(),
    val addCosts: List<CostRecord> = emptyList(),
    val addPayments: List<PaymentRecord> = emptyList(),
    val addCommissions: List<CommissionPayment> = emptyList(),
    val addRefunds: List<RefundRecord> = emptyList(),
    val addOpCosts: List<OperatingCost> = emptyList(),
    val addEntries: List<Entry> = emptyList(),
    val skippedOrders: Int = 0,
    val skippedOther: Int = 0,
) {
    val isEmpty: Boolean
        get() = addAccounts.isEmpty() && addProjects.isEmpty() && addOrders.isEmpty() &&
            addCosts.isEmpty() && addPayments.isEmpty() && addCommissions.isEmpty() &&
            addRefunds.isEmpty() && addOpCosts.isEmpty() && addEntries.isEmpty()
}

/**
 * 全局账本数据仓库。
 * 金额一律使用 Long 分存储。
 * v3（ledger_v3）为当前格式；首次启动时自动从 ledger_v2（账号迁移为「默认账号」）或
 * 更早的 ledger_v1 迁移，旧 key 原样保留、不删除历史数据。
 */
object LedgerStore {
    private const val PREFS = "zhile_projects"
    private const val KEY_V3 = "ledger_v3"
    private const val KEY_ACCOUNT_ORDER = "account_order_v1"
    private const val KEY_FLATTEN_SHOPS = "shop_flatten_v1_done"
    private const val KEY_FIX_ORPHAN_OPCOST = "orphan_opcost_fix_v1_done"
    private const val KEY_V2 = "ledger_v2"
    private const val LEGACY_KEY = "ledger_v1"
    private const val DEFAULT_ACCOUNT_ID = "acct-default"
    private const val DEFAULT_ACCOUNT_NAME = "默认账号"
    private var prefs: SharedPreferences? = null

    var accounts by mutableStateOf<List<Account>>(emptyList()); private set
    var accountOrderIds by mutableStateOf<List<String>>(emptyList()); private set
    var projects by mutableStateOf<List<Project>>(emptyList()); private set
    var orders by mutableStateOf<List<Order>>(emptyList()); private set
    var costs by mutableStateOf<List<CostRecord>>(emptyList()); private set
    var payments by mutableStateOf<List<PaymentRecord>>(emptyList()); private set
    var commissions by mutableStateOf<List<CommissionPayment>>(emptyList()); private set
    var refunds by mutableStateOf<List<RefundRecord>>(emptyList()); private set
    var opCosts by mutableStateOf<List<OperatingCost>>(emptyList()); private set
    var entries by mutableStateOf<List<Entry>>(emptyList()); private set
    var defaultCommissionRate by mutableStateOf(DEFAULT_COMMISSION_RATE); private set

    fun init(context: Context) {
        if (prefs != null) return
        val sp = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = sp
        sp.getString(KEY_ACCOUNT_ORDER, null)?.let { raw ->
            try {
                val arr = JSONArray(raw)
                accountOrderIds = (0 until arr.length()).mapNotNull { arr.optString(it, "").ifBlank { null } }
            } catch (_: Exception) {
            }
        }
        val v3 = sp.getString(KEY_V3, null)
        if (v3 != null) {
            try {
                applyData(readV3(JSONObject(v3)))
                flattenDefaultShopsIfNeeded()
                migrateLegacyBizStatuses()
                if (orders.any { syncAutoFundRecord(it) }) persist()
                return
            } catch (_: Exception) {
                // 读取失败时尝试旧版迁移
            }
        }
        val v2 = sp.getString(KEY_V2, null)
        if (v2 != null) {
            try {
                applyData(toV3(readV2(JSONObject(v2))))
                persist()
                flattenDefaultShopsIfNeeded()
                migrateLegacyBizStatuses()
                if (orders.any { syncAutoFundRecord(it) }) persist()
                return
            } catch (_: Exception) {
                // 继续尝试更早的 v1
            }
        }
        val legacy = sp.getString(LEGACY_KEY, null)
        if (legacy != null) {
            try {
                applyData(toV3(convertLegacy(JSONObject(legacy))))
                persist()
                flattenDefaultShopsIfNeeded()
                migrateLegacyBizStatuses()
                if (orders.any { syncAutoFundRecord(it) }) persist()
                return
            } catch (_: Exception) {
                // 旧数据读取失败则从空账本开始（旧 key 原样保留）
            }
        }
    }

    /** 去掉「待交付 / 已交付」两个业务状态：把旧订单归位到「制作中 / 已完成」 */
    private fun migrateLegacyBizStatuses() {
        if (orders.none { it.bizStatus == Biz.TO_DELIVER || it.bizStatus == Biz.DELIVERED }) return
        val t = nowStamp()
        orders = orders.map {
            when (it.bizStatus) {
                Biz.TO_DELIVER -> it.copy(bizStatus = Biz.MAKING, updatedAt = t)
                Biz.DELIVERED -> it.copy(bizStatus = Biz.COMPLETED, deliveredAt = it.deliveredAt.ifBlank { today() }, updatedAt = t)
                else -> it
            }
        }
        persist()
    }

    /**
     * 一次性迁移：旧版自动生成的「默认账号」名下的多个项目，实际是用户的几个闲鱼店铺。
     * 把每个项目提升为独立的店铺账号（Account），原项目保留为该店铺下的内部承接项目（订单归属与统计自动跟随 accountId 切换），
     * 原「默认账号」软删除不再展示。仅当除默认账号外没有其他有效账号挂有项目、且默认账号下有 >=2 个未删除项目时执行。
     */
    private fun flattenDefaultShopsIfNeeded() {
        val sp = prefs ?: return
        if (sp.getBoolean(KEY_FLATTEN_SHOPS, false)) return
        try {
            val def = activeAccounts().firstOrNull { it.id == DEFAULT_ACCOUNT_ID || it.name == DEFAULT_ACCOUNT_NAME }
            if (def == null) {
                sp.edit().putBoolean(KEY_FLATTEN_SHOPS, true).apply()
                return
            }
            val active = activeAccounts()
            val defProjects = projects.filter { it.accountId == def.id && it.deletedAt.isBlank() }
            val otherHasProjects = active.any { a ->
                a.id != def.id && projects.any { p -> p.accountId == a.id && p.deletedAt.isBlank() }
            }
            if (defProjects.size >= 2 && !otherHasProjects) {
                val t = nowStamp()
                val existingCodes = accounts.map { it.code }.toMutableList()
                val newAccounts = mutableListOf<Account>()
                val updatedProjects = projects.toMutableList()
                defProjects.forEach { p ->
                    val code = nextNumericCode("ZH", existingCodes, 4)
                    existingCodes.add(code)
                    val shopName = p.name.trim().ifBlank { p.code.trim() }.ifBlank { "闲鱼店铺" }
                    val acc = Account(
                        id = "acct-shop-" + p.id,
                        name = shopName,
                        code = code,
                        startDate = p.createdAt.trim().take(10).ifBlank { today() },
                        status = AccountStatus.ACTIVE,
                        defaultRepostPriceCents = def.defaultRepostPriceCents,
                        note = p.description,
                        createdAt = p.createdAt.ifBlank { t },
                        updatedAt = t,
                    )
                    newAccounts.add(acc)
                    val idx = updatedProjects.indexOfFirst { it.id == p.id }
                    if (idx >= 0) updatedProjects[idx] = p.copy(accountId = acc.id)
                }
                accounts = active.filter { it.id != def.id } + newAccounts + accounts.filter { it.deletedAt.isNotBlank() }
                projects = updatedProjects
                sp.edit().putBoolean(KEY_FLATTEN_SHOPS, true).apply()
                persist()
            } else {
                sp.edit().putBoolean(KEY_FLATTEN_SHOPS, true).apply()
            }
        } catch (_: Exception) {
            // 迁移失败不阻塞启动
        }
    }

    /** 修复店铺扁平化后原 acct-default 下遗留的孤儿运营成本：集中归到当前第一家店铺名下 */
    private fun repairOrphanOpCostsOnce() {
        val sp = prefs ?: return
        if (sp.getBoolean(KEY_FIX_ORPHAN_OPCOST, false)) return
        try {
            val orphans = opCosts.filter { it.deletedAt.isBlank() && it.accountId == DEFAULT_ACCOUNT_ID }
            if (orphans.isNotEmpty()) {
                val target = activeAccounts().firstOrNull()
                if (target != null) {
                    val ids = orphans.map { it.id }.toSet()
                    opCosts = opCosts.map { o -> if (o.id in ids) o.copy(accountId = target.id) else o }
                    persist()
                }
            }
        } catch (_: Exception) {
        }
        sp.edit().putBoolean(KEY_FIX_ORPHAN_OPCOST, true).apply()
    }

    /** 确保店铺账号下有一个可承接订单的内部项目（店铺直接建单用，不向用户暴露项目层） */
    fun ensureDefaultProjectForAccount(account: Account): Project {
        projectsOfAccount(account.id).firstOrNull()?.let { return it }
        val p = Project(
            name = account.name.ifBlank { "默认服务" },
            accountId = account.id,
            category = "",
            code = nextProjectCode(),
            createdAt = today(),
        )
        projects = projects + p
        persist()
        return p
    }

    private fun applyData(d: V3Data) {
        accounts = d.accounts
        projects = d.projects
        orders = d.orders
        costs = d.costs
        payments = d.payments
        commissions = d.commissions
        refunds = d.refunds
        opCosts = d.opCosts
        entries = d.entries
        defaultCommissionRate = d.defaultCommissionRate.coerceIn(0.0, 100.0)
    }

    private fun persist() {
        val sp = prefs ?: return
        sp.edit().putString(KEY_V3, rootJson(includeDeleted = true).toString()).apply()
    }

    private fun rootJson(includeDeleted: Boolean): JSONObject {
        fun <T> arr(list: List<T>, deleted: (T) -> String, toJson: (T) -> JSONObject): JSONArray {
            val a = JSONArray()
            list.forEach { if (includeDeleted || deleted(it).isBlank()) a.put(toJson(it)) }
            return a
        }
        val root = JSONObject()
        root.put("app", "zhile")
        root.put("schema", 3)
        root.put("defaultCommissionRate", defaultCommissionRate)
        root.put("accounts", arr(accounts, { it.deletedAt }) { it.toJson() })
        root.put("projects", arr(projects, { it.deletedAt }) { it.toJson() })
        root.put("orders", arr(orders, { it.deletedAt }) { it.toJson() })
        root.put("costs", arr(costs, { it.deletedAt }) { it.toJson() })
        root.put("payments", arr(payments, { it.deletedAt }) { it.toJson() })
        root.put("commissions", arr(commissions, { it.deletedAt }) { it.toJson() })
        root.put("refunds", arr(refunds, { it.deletedAt }) { it.toJson() })
        root.put("opCosts", arr(opCosts, { it.deletedAt }) { it.toJson() })
        root.put("entries", arr(entries, { "" }) { it.toJson() })
        return root
    }

    /** 导出账本 JSON 文本（不含已软删除记录） */
    fun exportJson(): String = rootJson(includeDeleted = false).toString(2)

    private fun objList(root: JSONObject, key: String): List<JSONObject> {
        val a = root.optJSONArray(key) ?: return emptyList()
        val out = ArrayList<JSONObject>(a.length())
        for (i in 0 until a.length()) a.optJSONObject(i)?.let { out.add(it) }
        return out
    }

    /** 读取 v2 schema 数据 */
    fun readV2(root: JSONObject): V2Data = V2Data(
        defaultCommissionRate = root.dbl("defaultCommissionRate", DEFAULT_COMMISSION_RATE).coerceIn(0.0, 100.0),
        projects = objList(root, "projects").map { Project.fromJson(it) },
        orders = objList(root, "orders").map { Order.fromJson(it) },
        costs = objList(root, "costs").map { CostRecord.fromJson(it) },
        payments = objList(root, "payments").map { PaymentRecord.fromJson(it) },
        commissions = objList(root, "commissions").map { CommissionPayment.fromJson(it) },
        entries = objList(root, "entries").map { Entry.fromJson(it) },
    )

    /** 读取 v3 schema 数据 */
    fun readV3(root: JSONObject): V3Data = V3Data(
        defaultCommissionRate = root.dbl("defaultCommissionRate", DEFAULT_COMMISSION_RATE).coerceIn(0.0, 100.0),
        accounts = objList(root, "accounts").map { Account.fromJson(it) },
        projects = objList(root, "projects").map { Project.fromJson(it) },
        orders = objList(root, "orders").map { Order.fromJson(it) },
        costs = objList(root, "costs").map { CostRecord.fromJson(it) },
        payments = objList(root, "payments").map { PaymentRecord.fromJson(it) },
        commissions = objList(root, "commissions").map { CommissionPayment.fromJson(it) },
        refunds = objList(root, "refunds").map { RefundRecord.fromJson(it) },
        opCosts = objList(root, "opCosts").map { OperatingCost.fromJson(it) },
        entries = objList(root, "entries").map { Entry.fromJson(it) },
    )

    /**
     * 旧版（v1，元为单位的 price/cost）转 v2 数据：
     * 每笔旧订单补一条已支付「成本」记录、一条直接收款记录（已收货时）与佣金支付记录（已付佣金时），
     * 使新模型下已收货订单的利润与原版一致；历史手工流水原样保留。
     */
    fun convertLegacy(root: JSONObject): V2Data {
        val outProjects = ArrayList<Project>()
        val projectIds = HashSet<String>()
        for (o in objList(root, "projects")) {
            val id = o.str("id").ifBlank { newId() }
            if (!projectIds.add(id)) continue
            val start = normDateOr(o.str("start"), "")
            val rate = o.dbl("commissionRate", DEFAULT_COMMISSION_RATE)
                .let { if (it <= 0.0) DEFAULT_COMMISSION_RATE else it.coerceAtMost(100.0) }
            outProjects.add(
                Project(
                    id = id,
                    name = o.str("name").ifBlank { "未命名项目" },
                    description = o.str("note"),
                    createdAt = start.ifBlank { today() },
                    commissionRate = rate,
                )
            )
        }
        val outOrders = ArrayList<Order>()
        val outCosts = ArrayList<CostRecord>()
        val outPayments = ArrayList<PaymentRecord>()
        val outCommissions = ArrayList<CommissionPayment>()
        val orderIds = HashSet<String>()

        for (o in objList(root, "orders")) {
            var id = o.str("id").ifBlank { newId() }
            if (!orderIds.add(id)) {
                id = newId()
                orderIds.add(id)
            }
            var pid = o.str("projectId")
            if (pid.isBlank()) pid = newId()
            if (pid !in projectIds) {
                projectIds.add(pid)
                outProjects.add(
                    Project(
                        id = pid,
                        name = "未归类项目",
                        createdAt = today(),
                        commissionRate = DEFAULT_COMMISSION_RATE,
                    )
                )
            }
            val date = normDateOr(o.str("date"), today())
            val price = yuanToCents(o.dbl("price", 0.0))
            val cost = yuanToCents(o.dbl("cost", 0.0))
            val rate = o.dbl("commissionRate", DEFAULT_COMMISSION_RATE)
                .let { if (it <= 0.0) DEFAULT_COMMISSION_RATE else it.coerceAtMost(100.0) }
            val received = o.bl("received")
            val receivedDate = normDateOr(o.str("receivedDate"), date)
            val paid = o.bl("paid")
            val paidDate = normDateOr(o.str("paidDate"), receivedDate)

            outOrders.add(
                Order(
                    id = id,
                    projectId = pid,
                    name = o.str("title").ifBlank { o.str("name").ifBlank { "订单" } },
                    createdAt = date,
                    contractCents = price,
                    expectedCostCents = cost,
                    costBaseCents = cost,
                    commissionRate = rate,
                    commissionMode = CommissionMode.RATE,
                    bizStatus = if (received) Biz.COMPLETED else Biz.ORDERED,
                    note = o.str("note"),
                    updatedAt = if (received) receivedDate else date,
                )
            )
            if (cost != 0L) {
                outCosts.add(
                    CostRecord(
                        id = newId(), orderId = id, name = "成本", amountCents = cost,
                        payDate = date, paid = true, note = "旧版数据迁移", createdAt = date,
                    )
                )
            }
            if (received && price > 0L) {
                outPayments.add(
                    PaymentRecord(
                        id = newId(), orderId = id, type = PaymentType.DIRECT, label = "货款",
                        amountCents = price, received = true, date = receivedDate,
                        receivedDate = receivedDate, note = "旧版数据迁移（确认收货）", createdAt = receivedDate,
                    )
                )
            }
            if (paid) {
                val comm = percentOfCents(max(0L, price - cost), rate)
                if (comm > 0L) {
                    outCommissions.add(
                        CommissionPayment(
                            id = newId(), orderId = id, amountCents = comm, payDate = paidDate,
                            note = "旧版数据迁移（已付佣金）", createdAt = paidDate,
                        )
                    )
                }
            }
        }
        val outEntries = objList(root, "entries").map { Entry.fromJson(it) }
        return V2Data(
            defaultCommissionRate = DEFAULT_COMMISSION_RATE,
            projects = outProjects,
            orders = outOrders,
            costs = outCosts,
            payments = outPayments,
            commissions = outCommissions,
            entries = outEntries,
        )
    }

    /**
     * v2 → v3 迁移：
     * - 若存在项目，建立「默认账号」（编号 ZH0001，启用日期取最早项目创建日期），所有旧项目归入该账号；
     * - 为没有编号的项目按顺序补项目编号（PJ001…），状态设为进行中；
     * - 订单、成本、回款、佣金、旧手工流水原样保留，金额精度不变。
     */
    fun toV3(d: V2Data): V3Data {
        val accounts = ArrayList<Account>()
        val projects = ArrayList<Project>()
        val usedAccountIds = HashSet<String>()
        val usedCodes = HashSet<String>()

        if (d.projects.isNotEmpty()) {
            val earliest = d.projects.map { it.createdAt }.filter { it.isNotBlank() }.minOrNull() ?: today()
            val def = Account(
                id = DEFAULT_ACCOUNT_ID,
                name = DEFAULT_ACCOUNT_NAME,
                code = "ZH0001",
                startDate = earliest,
                status = AccountStatus.ACTIVE,
                defaultRepostPriceCents = DEFAULT_REPOST_PRICE_CENTS,
                note = "旧版数据升级时自动创建",
                createdAt = nowStamp(),
                updatedAt = nowStamp(),
            )
            accounts.add(def)
            usedAccountIds.add(def.id)
            usedCodes.add(def.code)
            for (p in d.projects) {
                if (p.accountId.isNotBlank() && p.accountId != def.id && p.accountId !in usedAccountIds) {
                    val aid = p.accountId
                    accounts.add(
                        Account(
                            id = aid,
                            name = "账号${accounts.size + 1}",
                            code = "ZH%04d".format(accounts.size + 1),
                            startDate = p.createdAt.ifBlank { today() },
                            createdAt = nowStamp(),
                        )
                    )
                    usedAccountIds.add(aid)
                }
            }
        }
        var pjSeq = 0
        for (p in d.projects) {
            val aid = p.accountId.ifBlank { accounts.firstOrNull()?.id ?: "" }
            var code = p.code.trim()
            if (code.isNotEmpty() && code in usedCodes) code = ""
            if (code.isEmpty()) {
                while (true) {
                    pjSeq++
                    val c = "PJ%03d".format(pjSeq)
                    if (c !in usedCodes) {
                        code = c
                        break
                    }
                }
            }
            usedCodes.add(code)
            projects.add(p.copy(accountId = aid, code = code, status = p.status.ifBlank { ProjectStatus.ACTIVE }))
        }
        return V3Data(
            defaultCommissionRate = d.defaultCommissionRate,
            accounts = accounts,
            projects = projects,
            orders = d.orders,
            costs = d.costs,
            payments = d.payments,
            commissions = d.commissions,
            refunds = emptyList(),
            opCosts = emptyList(),
            entries = d.entries,
        )
    }

    /** 按 JSON 内容自动判断 v1/v2/v3 并转为 v3 数据 */
    fun parseToV3(root: JSONObject): V3Data {
        val schema = root.optInt("schema", 0)
        return when {
            schema >= 3 || root.has("accounts") -> readV3(root)
            schema >= 2 -> toV3(readV2(root))
            else -> toV3(convertLegacy(root))
        }
    }

    /** 解析导入文本（兼容 v3、v2 与旧版 v1 导出），生成合并计划 */
    fun parseImport(text: String): ImportPlan {
        val root = JSONObject(text.trim())
        return planMerge(parseToV3(root))
    }

    private fun nextNumericCode(prefix: String, codes: Collection<String>, width: Int): String {
        val re = Regex("^${Regex.escape(prefix)}(\\d+)$")
        val maxNo = codes.mapNotNull { re.find(it)?.groupValues?.get(1)?.toIntOrNull() }.maxOrNull() ?: 0
        return prefix + (maxNo + 1).toString().padStart(width, '0')
    }

    private fun planMerge(d: V3Data): ImportPlan {
        val activeExistingAccounts = accounts.filter { it.deletedAt.isBlank() }
        val accountIdMap = HashMap<String, String>()
        val usedAccountIds = accounts.map { it.id }.toMutableSet()
        val addAccounts = ArrayList<Account>()

        for (a in d.accounts) {
            if (a.deletedAt.isNotBlank()) continue
            val byId = activeExistingAccounts.firstOrNull { it.id == a.id }
            val byName = if (a.name.isNotBlank()) activeExistingAccounts.firstOrNull { it.name.trim() == a.name.trim() } else null
            val hit = byId ?: byName
            if (hit != null) {
                accountIdMap[a.id] = hit.id
            } else {
                val targetId = if (a.id.isBlank() || a.id in usedAccountIds) newId() else a.id
                val na = a.copy(id = targetId, deletedAt = "")
                usedAccountIds.add(targetId)
                addAccounts.add(na)
                accountIdMap[a.id] = targetId
            }
        }

        fun resolveAccount(oldId: String, hintDate: String): String {
            if (oldId.isNotBlank()) accountIdMap[oldId]?.let { return it }
            val activeAdded = addAccounts.filter { it.id in usedAccountIds }
            val existing = activeExistingAccounts.firstOrNull { it.id == DEFAULT_ACCOUNT_ID || it.name == DEFAULT_ACCOUNT_NAME }
                ?: addAccounts.firstOrNull { it.id == DEFAULT_ACCOUNT_ID || it.name == DEFAULT_ACCOUNT_NAME }
            if (existing != null) {
                if (oldId.isNotBlank()) accountIdMap[oldId] = existing.id
                return existing.id
            }
            val allCodes = activeExistingAccounts.map { it.code } + addAccounts.map { it.code }
            val id = if (oldId.isNotBlank() && oldId !in usedAccountIds) oldId else DEFAULT_ACCOUNT_ID.takeIf { it !in usedAccountIds } ?: newId()
            val acc = Account(
                id = id,
                name = DEFAULT_ACCOUNT_NAME,
                code = nextNumericCode("ZH", allCodes, 4),
                startDate = hintDate.ifBlank { today() },
                createdAt = nowStamp(),
            )
            usedAccountIds.add(id)
            addAccounts.add(acc)
            if (oldId.isNotBlank()) accountIdMap[oldId] = id
            if (activeAdded.isEmpty()) Unit
            return id
        }

        val activeExistingProjects = projects.filter { it.deletedAt.isBlank() }
        val projectIdMap = HashMap<String, String>()
        val usedProjectIds = projects.map { it.id }.toMutableSet()
        val usedProjectCodes = projects.mapNotNull { it.code.takeIf { c -> c.isNotBlank() } }.toMutableSet()
        val addProjects = ArrayList<Project>()

        fun nextProjectCode(): String {
            var seq = 0
            while (true) {
                seq++
                val c = "PJ%03d".format(seq)
                if (c !in usedProjectCodes) {
                    usedProjectCodes.add(c)
                    return c
                }
            }
        }

        for (p in d.projects) {
            if (p.deletedAt.isNotBlank()) continue
            if (p.archived) continue
            val byId = activeExistingProjects.firstOrNull { it.id == p.id }
            val byName = if (p.name.isNotBlank()) activeExistingProjects.firstOrNull { it.name.trim() == p.name.trim() } else null
            val hit = byId ?: byName
            if (hit != null) {
                projectIdMap[p.id] = hit.id
            } else {
                val targetId = if (p.id.isBlank() || p.id in usedProjectIds) newId() else p.id
                val aid = resolveAccount(p.accountId, p.createdAt)
                var code = p.code.trim()
                if (code.isNotEmpty() && code in usedProjectCodes) code = ""
                if (code.isEmpty()) code = nextProjectCode() else usedProjectCodes.add(code)
                val np = p.copy(
                    id = targetId, accountId = aid, code = code,
                    status = p.status.ifBlank { ProjectStatus.ACTIVE },
                    deletedAt = "", archived = false,
                )
                usedProjectIds.add(targetId)
                addProjects.add(np)
                projectIdMap[p.id] = targetId
            }
        }

        fun resolveProject(oldId: String, hintDate: String): String {
            projectIdMap[oldId]?.let { return it }
            val existing = activeExistingProjects.firstOrNull { it.name == "导入项目" }
                ?: addProjects.firstOrNull { it.name == "导入项目" }
            if (existing != null) {
                projectIdMap[oldId] = existing.id
                return existing.id
            }
            val id = if (oldId.isNotBlank() && oldId !in usedProjectIds) oldId else newId()
            usedProjectIds.add(id)
            addProjects.add(
                Project(
                    id = id,
                    name = "导入项目",
                    accountId = resolveAccount("", hintDate),
                    code = nextProjectCode(),
                    createdAt = hintDate.ifBlank { today() },
                    commissionRate = defaultCommissionRate,
                )
            )
            projectIdMap[oldId] = id
            return id
        }

        val existingOrderIds = orders.map { it.id }.toMutableSet()
        val addOrders = ArrayList<Order>()
        var skippedOrders = 0
        for (o in d.orders) {
            if (o.deletedAt.isNotBlank() || o.archived) continue
            if (o.id in existingOrderIds) {
                skippedOrders++
                continue
            }
            val pid = resolveProject(o.projectId, o.createdAt)
            val no = o.copy(projectId = pid, deletedAt = "", archived = false)
            addOrders.add(no)
            existingOrderIds.add(no.id)
        }

        var skippedOther = 0
        val costIds = costs.map { it.id }.toMutableSet()
        val addCosts = ArrayList<CostRecord>()
        for (c in d.costs) {
            if (c.deletedAt.isNotBlank()) continue
            if (c.id in costIds || c.orderId !in existingOrderIds) {
                skippedOther++
                continue
            }
            addCosts.add(c.copy(deletedAt = ""))
            costIds.add(c.id)
        }

        val paymentIds = payments.map { it.id }.toMutableSet()
        val addPayments = ArrayList<PaymentRecord>()
        for (p in d.payments) {
            if (p.deletedAt.isNotBlank()) continue
            if (p.id in paymentIds || p.orderId !in existingOrderIds) {
                skippedOther++
                continue
            }
            addPayments.add(p.copy(deletedAt = ""))
            paymentIds.add(p.id)
        }

        val commissionIds = commissions.map { it.id }.toMutableSet()
        val addCommissions = ArrayList<CommissionPayment>()
        for (c in d.commissions) {
            if (c.deletedAt.isNotBlank()) continue
            if (c.id in commissionIds || c.orderId !in existingOrderIds) {
                skippedOther++
                continue
            }
            addCommissions.add(c.copy(deletedAt = ""))
            commissionIds.add(c.id)
        }

        val refundIds = refunds.map { it.id }.toMutableSet()
        val addRefunds = ArrayList<RefundRecord>()
        for (r in d.refunds) {
            if (r.deletedAt.isNotBlank()) continue
            if (r.id in refundIds || r.orderId !in existingOrderIds) {
                skippedOther++
                continue
            }
            addRefunds.add(r.copy(deletedAt = ""))
            refundIds.add(r.id)
        }

        val opCostIds = opCosts.map { it.id }.toMutableSet()
        val addOpCosts = ArrayList<OperatingCost>()
        for (c in d.opCosts) {
            if (c.deletedAt.isNotBlank()) continue
            if (c.id in opCostIds) {
                skippedOther++
                continue
            }
            val aid = accountIdMap[c.accountId] ?: run {
                if (c.accountId.isBlank()) resolveAccount("", c.date) else null
            } ?: run { skippedOther++; null }
            if (aid == null) continue
            addOpCosts.add(c.copy(accountId = aid, deletedAt = ""))
            opCostIds.add(c.id)
        }

        val entryIds = entries.map { it.id }.toMutableSet()
        val addEntries = ArrayList<Entry>()
        for (e in d.entries) {
            if (e.id in entryIds) {
                skippedOther++
                continue
            }
            val pid = resolveProject(e.projectId, e.date)
            addEntries.add(e.copy(projectId = pid))
            entryIds.add(e.id)
        }

        return ImportPlan(
            addAccounts = addAccounts,
            addProjects = addProjects,
            addOrders = addOrders,
            addCosts = addCosts,
            addPayments = addPayments,
            addCommissions = addCommissions,
            addRefunds = addRefunds,
            addOpCosts = addOpCosts,
            addEntries = addEntries,
            skippedOrders = skippedOrders,
            skippedOther = skippedOther,
        )
    }

    /** 应用导入计划（仅追加，不覆盖现有数据） */
    fun applyImport(plan: ImportPlan) {
        if (plan.addAccounts.isNotEmpty()) accounts = accounts + plan.addAccounts
        if (plan.addProjects.isNotEmpty()) projects = projects + plan.addProjects
        if (plan.addOrders.isNotEmpty()) orders = orders + plan.addOrders
        if (plan.addCosts.isNotEmpty()) costs = costs + plan.addCosts
        if (plan.addPayments.isNotEmpty()) payments = payments + plan.addPayments
        if (plan.addCommissions.isNotEmpty()) commissions = commissions + plan.addCommissions
        if (plan.addRefunds.isNotEmpty()) refunds = refunds + plan.addRefunds
        if (plan.addOpCosts.isNotEmpty()) opCosts = opCosts + plan.addOpCosts
        if (plan.addEntries.isNotEmpty()) entries = entries + plan.addEntries
        persist()
    }

    // ---------- 查询 ----------

    fun activeAccounts(): List<Account> {
        val base = accounts.filter { it.deletedAt.isBlank() }
        if (accountOrderIds.isEmpty()) return base
        return base.sortedBy { a -> accountOrderIds.indexOf(a.id).let { if (it < 0) Int.MAX_VALUE else it } }
    }

    fun enabledAccounts(): List<Account> =
        activeAccounts().filter { it.status != AccountStatus.DISABLED }

    fun moveAccountOrder(accountId: String, delta: Int) {
        val current = activeAccounts().map { it.id }.toMutableList()
        val from = current.indexOf(accountId)
        if (from < 0 || current.isEmpty()) return
        val to = (from + delta).coerceIn(0, current.size - 1)
        if (to == from) return
        val item = current.removeAt(from)
        current.add(to, item)
        accountOrderIds = current.toList()
        prefs?.edit()?.putString(KEY_ACCOUNT_ORDER, JSONArray(accountOrderIds).toString())?.apply()
    }

    fun accountById(id: String): Account? = accounts.firstOrNull { it.id == id && it.deletedAt.isBlank() }

    fun projectsOfAccount(accountId: String): List<Project> =
        projects.filter { it.accountId == accountId && it.deletedAt.isBlank() }

    fun activeProjects(): List<Project> = projects.filter { it.deletedAt.isBlank() }

    fun activeOrders(): List<Order> = orders.filter { it.deletedAt.isBlank() }

    fun projectById(id: String): Project? = projects.firstOrNull { it.id == id && it.deletedAt.isBlank() }

    fun orderById(id: String): Order? = orders.firstOrNull { it.id == id && it.deletedAt.isBlank() }

    fun ordersOf(projectId: String): List<Order> =
        orders.filter { it.projectId == projectId && it.deletedAt.isBlank() }

    fun costsOf(orderId: String): List<CostRecord> =
        costs.filter { it.orderId == orderId && it.deletedAt.isBlank() }

    fun paymentsOf(orderId: String): List<PaymentRecord> =
        payments.filter { it.orderId == orderId && it.deletedAt.isBlank() }

    fun commissionsOf(orderId: String): List<CommissionPayment> =
        commissions.filter { it.orderId == orderId && it.deletedAt.isBlank() }

    fun refundsOf(orderId: String): List<RefundRecord> =
        refunds.filter { it.orderId == orderId && it.deletedAt.isBlank() }

    /** 手动把 fromAccountId 名下的全部运营成本/补单迁移到 toAccountId（仅迁移运营成本，不改动订单归属） */
    fun moveOpCosts(fromAccountId: String, toAccountId: String) {
        if (fromAccountId == toAccountId) return
        opCosts = opCosts.map { o ->
            if (o.accountId == fromAccountId && o.deletedAt.isBlank()) o.copy(accountId = toAccountId) else o
        }
        persist()
    }

    fun opCostsOf(accountId: String): List<OperatingCost> =
        opCosts.filter { it.accountId == accountId && it.deletedAt.isBlank() }

    fun opCostById(id: String): OperatingCost? = opCosts.firstOrNull { it.id == id && it.deletedAt.isBlank() }

    fun entriesOf(projectId: String): List<Entry> = entries.filter { it.projectId == projectId }

    // ---------- 账号 ----------

    /** 下一个账号编号：ZH0001、ZH0002… */
    fun nextAccountCode(): String = nextNumericCode("ZH", accounts.map { it.code }, 4)

    /** 下一个项目编号：取已有 ZLNN-P{n} 的最大序号 + 1，全店共用 */
    fun nextProjectCode(): String {
        var maxNo = 0
        for (p in projects) {
            val m = Regex("^ZLNN-P(\\d+)").find(p.code.trim()) ?: continue
            val n = m.groupValues[1].toIntOrNull() ?: continue
            if (n > maxNo) maxNo = n
        }
        return "ZLNN-P${maxNo + 1}"
    }

    fun addAccount(a: Account) {
        val t = nowStamp()
        accounts = accounts + a.copy(createdAt = a.createdAt.ifBlank { t }, updatedAt = t)
        persist()
    }

    fun updateAccount(a: Account) {
        accounts = accounts.map { if (it.id == a.id) a.copy(updatedAt = nowStamp()) else it }
        persist()
    }

    // ---------- 数据自检 / 修复 ----------

    /** 没有任何有效账号（未删除），但还有未删除的项目或订单 = 数据不完整 */
    fun hasOrphanData(): Boolean {
        if (activeAccounts().isNotEmpty()) return false
        return projects.any { it.deletedAt.isBlank() } || orders.any { it.deletedAt.isBlank() }
    }

    /**
     * 修复「有效账号没了、项目与订单还在」：
     * 1. 项目/订单/运营费用指向的账号若被软删除（deletedAt 非空），先恢复回来（重置状态为运营中）；
     * 2. 指向的账号已不存在（被清掉）的项目与运营费用，自动补一个「恢复账号」把它们挂回去。
     *
     * 只新增或恢复账号，不删除任何项目、订单、流水；重复调用无副作用。
     * @return 恢复/新增的账号数
     */
    fun repairOrphanAccounts(): Int {
        val t = nowStamp()
        var touched = 0

        // 1) 软删除的账号：只要还被任何未删除的项目 / 订单 / 运营费用引用，就恢复
        val referenced = HashSet<String>()
        projects.filter { it.deletedAt.isBlank() }.forEach { if (it.accountId.isNotBlank()) referenced.add(it.accountId) }
        orders.filter { it.deletedAt.isBlank() }.forEach { o ->
            projects.firstOrNull { it.id == o.projectId && it.deletedAt.isBlank() }?.let {
                if (it.accountId.isNotBlank()) referenced.add(it.accountId)
            }
        }
        opCosts.filter { it.deletedAt.isBlank() }.forEach { if (it.accountId.isNotBlank()) referenced.add(it.accountId) }
        val revived = accounts.map { a ->
            if (a.deletedAt.isNotBlank() && a.id in referenced) {
                touched++
                a.copy(deletedAt = "", status = AccountStatus.ACTIVE, updatedAt = t)
            } else a
        }
        if (revived !== accounts) accounts = revived

        // 2) 仍找不到有效账号的项目 / 运营费用：补一个「恢复账号」
        val activeIds = activeAccounts().map { it.id }.toSet()
        val orphanProjects = projects.filter { it.deletedAt.isBlank() && it.accountId !in activeIds }
        val orphanOpCosts = opCosts.filter {
            it.deletedAt.isBlank() && (it.accountId.isBlank() || it.accountId !in activeIds)
        }
        if (orphanProjects.isNotEmpty() || orphanOpCosts.isNotEmpty()) {
            val recovered = Account(
                name = "恢复账号",
                code = nextAccountCode(),
                status = AccountStatus.ACTIVE,
                createdAt = t,
                updatedAt = t,
            )
            accounts = accounts + recovered
            projects = projects.map {
                if (it.deletedAt.isBlank() && it.accountId !in activeIds) it.copy(accountId = recovered.id)
                else it
            }
            opCosts = opCosts.map {
                if (it.deletedAt.isBlank() && (it.accountId.isBlank() || it.accountId !in activeIds)) {
                    it.copy(accountId = recovered.id)
                } else it
            }
            touched++
        }
        if (touched > 0) persist()
        return touched
    }

    // ---------- 项目 ----------

    /**
     * 按统一规则重排所有项目名称：`项目编号-日期-类别`，如 ZLNN-P4-2026.12.25-机械设计。
     * 类别优先取项目自身，其次从项目下第一笔订单的类别推断。只改 name，其它字段不动。
     * @return 名称发生变化的项目数
     */
    fun renameProjectsByRule(): Int {
        var changed = 0
        val updated = projects.map { p ->
            val code = p.code.trim()
            val date = p.createdAt.trim().replace("-", ".")
            val cat = p.category.trim().ifBlank {
                orders.filter { it.projectId == p.id && it.deletedAt.isBlank() }
                    .map { it.category.trim() }
                    .firstOrNull { it.isNotEmpty() }
                    .orEmpty()
            }
            val n = when {
                code.isEmpty() && date.isEmpty() && cat.isEmpty() -> p.name
                else -> "${code.ifBlank { "未编号" }}-${date.ifBlank { "-" }}-${cat.ifBlank { "未分类" }}"
            }
            if (n != p.name) {
                changed++
                p.copy(name = n, category = p.category.ifBlank { cat })
            } else p
        }
        if (changed > 0) {
            projects = updated
            persist()
        }
        return changed
    }

    fun addProject(p: Project) {
        projects = projects + p
        persist()
    }

    fun updateProject(p: Project) {
        projects = projects.map { if (it.id == p.id) p else it }
        persist()
    }

    /** 软删除项目：项目与其订单标记 deletedAt（数据保留，可导出排查，不再参与统计） */
    fun softDeleteProject(id: String) {
        val t = nowStamp()
        projects = projects.map { if (it.id == id) it.copy(deletedAt = t) else it }
        orders = orders.map {
            if (it.projectId == id && it.deletedAt.isBlank()) it.copy(deletedAt = t, updatedAt = t) else it
        }
        persist()
    }

    /**
     * 在可见（未删除）项目列表中移动项目顺序。
     * accountFilter 非空时只在该账号的项目内排序（用于按账号筛选后的列表）。
     */
    fun moveProjectVisible(from: Int, to: Int, accountFilter: String? = null) {
        val slots = projects.indices.filter {
            projects[it].deletedAt.isBlank() && (accountFilter == null || projects[it].accountId == accountFilter)
        }
        val visible = slots.map { projects[it] }.toMutableList()
        if (from !in visible.indices || to !in visible.indices || from == to) return
        val moved = visible.removeAt(from)
        visible.add(to, moved)
        val result = projects.toMutableList()
        slots.forEachIndexed { i, slot -> result[slot] = visible[i] }
        projects = result
        persist()
    }

    // ---------- 订单 ----------

    fun addOrder(o: Order) {
        orders = orders + o.copy(updatedAt = o.updatedAt.ifBlank { nowStamp() })
        persist()
    }

    /** 交付/完成状态与回款记录自动同步：
     *  - 已交付：差额记为「平台待放款」(platform + received=false)，体现闲鱼担保交易在途资金；
     *  - 已完成：把平台待放款转为已到账，不足部分自动补一笔平台回款，使订单直接结清；
     *  - 回退到制作/待交付/取消等状态时：只回滚本功能自动生成的记录，绝不触碰手动录入的收退款。 */
    private fun syncAutoFundRecord(o: Order): Boolean {
        if (o.contractCents <= 0L || o.deletedAt.isNotBlank()) return false
        val active = payments.filter { it.orderId == o.id && it.deletedAt.isBlank() }
        val autoNote1 = "交付待放款"
        val autoNote2 = "完成自动回款"
        val refunded = refunds.any { it.orderId == o.id && it.deletedAt.isBlank() }
        if (refunded) return false

        when (o.bizStatus) {
            Biz.COMPLETED -> {
                val gross = active.filter { it.received }.sumOf { it.amountCents }
                if (gross >= o.contractCents) return false
                var changed = false
                val t = today()
                val pend = active.filter { !it.received && it.type == PaymentType.PLATFORM }
                    .sortedByDescending { it.note.startsWith(autoNote1) }
                var toReceive = o.contractCents - gross
                for (p in pend) {
                    if (toReceive <= 0L) break
                    if (p.amountCents <= toReceive) {
                        payments = payments.map { if (it.id == p.id) it.copy(received = true, receivedDate = t) else it }
                        toReceive -= p.amountCents
                    } else {
                        payments = payments.map { if (it.id == p.id) it.copy(amountCents = toReceive, received = true, receivedDate = t) else it }
                        toReceive = 0L
                    }
                    changed = true
                }
                if (toReceive > 0L) {
                    addPayment(PaymentRecord(
                        orderId = o.id, type = PaymentType.PLATFORM, label = "平台放款",
                        amountCents = toReceive, received = true, date = t, receivedDate = t, note = autoNote2,
                    ))
                    changed = true
                }
                return changed
            }
            else -> {
                val autos = active.filter { it.note == autoNote1 || it.note == autoNote2 }
                val nonAutoGross = active.filter { it.received && it.note != autoNote2 }.sumOf { it.amountCents }
                var removeIds = autos.filter { !it.received }.map { it.id }.toSet()
                if (nonAutoGross >= o.contractCents) {
                    removeIds = removeIds + autos.filter { it.received }.map { it.id }
                }
                if (removeIds.isNotEmpty()) {
                    val ts = nowStamp()
                    payments = payments.map { if (it.id in removeIds) it.copy(deletedAt = ts) else it }
                    persist()
                    return true
                }
                return false
            }
        }
    }

    fun updateOrder(o: Order, previousId: String = o.id) {
        val t = nowStamp()
        val target = o.copy(updatedAt = t)
        if (previousId != target.id) {
            // 改订单编号时同步迁移所有关联记录（含已软删的，保持引用一致）
            orders = orders.map { if (it.id == previousId) target else it }
            costs = costs.map { if (it.orderId == previousId) it.copy(orderId = target.id) else it }
            payments = payments.map { if (it.orderId == previousId) it.copy(orderId = target.id) else it }
            commissions = commissions.map { if (it.orderId == previousId) it.copy(orderId = target.id) else it }
            refunds = refunds.map { if (it.orderId == previousId) it.copy(orderId = target.id) else it }
        } else {
            orders = orders.map { if (it.id == o.id) target else it }
        }
        val merged = orders.firstOrNull { it.id == target.id }
        if (merged != null && syncAutoFundRecord(merged)) return
        persist()
    }

    /** 复制派单文案 / 课设需求单时，把内容顺手存进订单，下次可直接再复制 */
    fun saveOrderCopyFields(orderId: String, groupName: String? = null, requirement: String? = null) {
        val cur = orderById(orderId) ?: return
        val next = cur.copy(
            groupName = groupName ?: cur.groupName,
            requirement = requirement ?: cur.requirement,
        )
        if (next == cur) return
        orders = orders.map { if (it.id == orderId) next else it }
        persist()
    }

    fun softDeleteOrder(id: String) {
        val t = nowStamp()
        orders = orders.map { if (it.id == id) it.copy(deletedAt = t, updatedAt = t) else it }
        persist()
    }

    /** 在项目内可见订单列表中移动订单顺序（仅改变显示的排列，不改变财务数据） */
    fun moveOrderWithinProject(projectId: String, from: Int, to: Int) {
        val visible = orders.filter { it.projectId == projectId && it.deletedAt.isBlank() }.toMutableList()
        if (from !in visible.indices || to !in visible.indices || from == to) return
        val moved = visible.removeAt(from)
        visible.add(to, moved)
        val slots = orders.indices.filter { orders[it].projectId == projectId && orders[it].deletedAt.isBlank() }
        val result = orders.toMutableList()
        slots.forEachIndexed { i, slot -> result[slot] = visible[i] }
        orders = result
        persist()
    }

    // ---------- 订单成本记录 ----------

    fun addCost(c: CostRecord) {
        costs = costs + c.copy(createdAt = c.createdAt.ifBlank { nowStamp() })
        persist()
    }

    fun updateCost(c: CostRecord) {
        costs = costs.map { if (it.id == c.id) c else it }
        persist()
    }

    fun softDeleteCost(id: String) {
        val t = nowStamp()
        costs = costs.map { if (it.id == id) it.copy(deletedAt = t) else it }
        persist()
    }

    // ---------- 回款记录 ----------

    fun addPayment(p: PaymentRecord) {
        payments = payments + p.copy(createdAt = p.createdAt.ifBlank { nowStamp() })
        persist()
    }

    fun updatePayment(p: PaymentRecord) {
        payments = payments.map { if (it.id == p.id) p else it }
        persist()
    }

    fun softDeletePayment(id: String) {
        val t = nowStamp()
        payments = payments.map { if (it.id == id) it.copy(deletedAt = t) else it }
        persist()
    }

    // ---------- 退款记录 ----------

    fun addRefund(r: RefundRecord) {
        refunds = refunds + r.copy(createdAt = r.createdAt.ifBlank { nowStamp() })
        persist()
    }

    fun updateRefund(r: RefundRecord) {
        refunds = refunds.map { if (it.id == r.id) r else it }
        persist()
    }

    fun softDeleteRefund(id: String) {
        val t = nowStamp()
        refunds = refunds.map { if (it.id == id) it.copy(deletedAt = t) else it }
        persist()
    }

    // ---------- 佣金支付记录 ----------

    fun addCommission(c: CommissionPayment) {
        commissions = commissions + c.copy(createdAt = c.createdAt.ifBlank { nowStamp() })
        persist()
    }

    fun updateCommission(c: CommissionPayment) {
        commissions = commissions.map { if (it.id == c.id) c else it }
        persist()
    }

    fun softDeleteCommission(id: String) {
        val t = nowStamp()
        commissions = commissions.map { if (it.id == id) it.copy(deletedAt = t) else it }
        persist()
    }

    // ---------- 账号运营成本 ----------

    fun addOpCost(c: OperatingCost) {
        opCosts = opCosts + c.copy(createdAt = c.createdAt.ifBlank { nowStamp() })
        persist()
    }

    fun updateOpCost(c: OperatingCost) {
        opCosts = opCosts.map { if (it.id == c.id) c else it }
        persist()
    }

    fun softDeleteOpCost(id: String) {
        val t = nowStamp()
        opCosts = opCosts.map { if (it.id == id) it.copy(deletedAt = t) else it }
        persist()
    }

    // ---------- 历史手工流水（旧数据保留） ----------

    fun addEntry(e: Entry) {
        entries = entries + e
        persist()
    }

    fun removeEntry(id: String) {
        entries = entries.filter { it.id != id }
        persist()
    }

    // ---------- 设置 / 清空 ----------

    fun updateDefaultCommissionRate(rate: Double) {
        defaultCommissionRate = rate.coerceIn(0.0, 100.0)
        persist()
    }

    fun clearAll() {
        accounts = emptyList()
        projects = emptyList()
        orders = emptyList()
        costs = emptyList()
        payments = emptyList()
        commissions = emptyList()
        refunds = emptyList()
        opCosts = emptyList()
        entries = emptyList()
        persist()
    }

    /** 新建订单时按规则生成订单编号：ZLNN-P{第几单}-{yyyy.MM.dd}{类别} */
    fun nextOrderId(category: String = "", date: String = today()): String =
        newOrderId(orders.map { it.id }, category, date)
}
