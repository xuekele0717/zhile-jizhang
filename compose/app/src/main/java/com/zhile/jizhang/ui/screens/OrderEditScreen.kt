package com.zhile.jizhang.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.zhile.jizhang.data.LedgerStore
import com.zhile.jizhang.data.ORDER_CATEGORIES
import com.zhile.jizhang.data.Order
import com.zhile.jizhang.data.accountNameOf
import com.zhile.jizhang.data.centsToPlain
import com.zhile.jizhang.data.fmtMoney
import com.zhile.jizhang.data.normDateOr
import com.zhile.jizhang.data.parseYuanToCents
import com.zhile.jizhang.data.percentOfCents
import com.zhile.jizhang.data.rateEditText
import com.zhile.jizhang.data.today
import com.zhile.jizhang.ui.theme.AppCard
import com.zhile.jizhang.ui.theme.LinkText
import com.zhile.jizhang.ui.theme.PageHeader
import com.zhile.jizhang.ui.theme.PrimaryButton
import com.zhile.jizhang.ui.theme.Red
import com.zhile.jizhang.ui.theme.ScreenPadding
import com.zhile.jizhang.ui.theme.SecondaryButton
import com.zhile.jizhang.ui.theme.SectionHeader
import com.zhile.jizhang.ui.theme.Segmented
import com.zhile.jizhang.ui.theme.TextPrimary
import com.zhile.jizhang.ui.theme.TextSecondary
import com.zhile.jizhang.ui.theme.TextTertiary
import com.zhile.jizhang.ui.theme.ZhileDateField
import com.zhile.jizhang.ui.theme.ZhileDropdown
import com.zhile.jizhang.ui.theme.ZhileField
import java.time.LocalDate

@Composable
fun OrderEditScreen(
    orderId: String?,
    initialProjectId: String,
    onClose: () -> Unit,
    onSaved: (String) -> Unit = {},
    onDeleted: () -> Unit = {},
) {
    val existing = orderId?.let { LedgerStore.orderById(it) }
    val projects = LedgerStore.activeProjects()
    val accounts = LedgerStore.accounts
    var pid by remember {
        mutableStateOf(
            existing?.projectId?.takeIf { p -> projects.any { it.id == p } }
                ?: initialProjectId.takeIf { id -> projects.any { it.id == id } }
                ?: projects.firstOrNull()?.id
                ?: ""
        )
    }
    val project = projects.firstOrNull { it.id == pid }
    val existingCosts = existing?.let { LedgerStore.costsOf(it.id) } ?: emptyList()
    val costsOverridden = existingCosts.isNotEmpty()

    var name by remember { mutableStateOf(existing?.name ?: "") }
    var customer by remember { mutableStateOf(existing?.customer ?: "") }
    var date by remember { mutableStateOf(existing?.createdAt?.ifBlank { today() } ?: today()) }
    var deliveredAt by remember { mutableStateOf(existing?.deliveredAt ?: "") }

    val baseCat = existing?.category.orEmpty()
    var categoryChoice by remember {
        mutableStateOf(
            when {
                baseCat.isBlank() -> ORDER_CATEGORIES.first()
                baseCat in ORDER_CATEGORIES -> baseCat
                else -> "自定义…"
            }
        )
    }
    var customCategory by remember {
        mutableStateOf(if (baseCat.isNotBlank() && baseCat !in ORDER_CATEGORIES) baseCat else "")
    }
    val effectiveCategory = if (categoryChoice == "自定义…") customCategory.trim() else categoryChoice

    var orderNo by remember {
        mutableStateOf(existing?.id ?: LedgerStore.nextOrderId(if (baseCat in ORDER_CATEGORIES) baseCat else "", date))
    }
    var orderNoEdited by remember { mutableStateOf(false) }
    LaunchedEffect(date, effectiveCategory) {
        if (existing == null && !orderNoEdited) {
            orderNo = LedgerStore.nextOrderId(effectiveCategory, normDateOr(date, today()))
        }
    }

    var contractText by remember { mutableStateOf(existing?.let { centsToPlain(it.contractCents) } ?: "") }
    val initialExpected = existing?.let { o ->
        if (costsOverridden) existingCosts.sumOf { it.amountCents } else o.expectedCostCents
    } ?: 0L
    var costText by remember { mutableStateOf(if (initialExpected > 0L) centsToPlain(initialExpected) else "") }
    var baseText by remember {
        mutableStateOf(
            existing?.let { centsToPlain(it.costBaseCents) }
                ?: if (initialExpected > 0L) centsToPlain(initialExpected) else ""
        )
    }
    var baseEdited by remember { mutableStateOf(false) }

    var mode by remember { mutableStateOf(existing?.commissionMode ?: CommissionMode.RATE) }
    var rateText by remember {
        mutableStateOf(
            rateEditText(
                existing?.commissionRate
                    ?: project?.commissionRate
                    ?: LedgerStore.defaultCommissionRate
            )
        )
    }
    var rateEdited by remember { mutableStateOf(false) }
    var manualText by remember {
        mutableStateOf(
            existing?.let { if (it.manualCommissionCents > 0L) centsToPlain(it.manualCommissionCents) else "" } ?: ""
        )
    }
    var bizStatus by remember { mutableStateOf(existing?.bizStatus ?: Biz.ORDERED) }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var tip by remember { mutableStateOf<String?>(null) }

    val contractCents = parseYuanToCents(contractText) ?: 0L
    val costCents = parseYuanToCents(costText) ?: 0L
    val baseCents = parseYuanToCents(baseText) ?: 0L
    val rateV = rateText.trim().toDoubleOrNull() ?: 0.0
    val manualCents = parseYuanToCents(manualText) ?: 0L
    val commissionPreview = if (mode == CommissionMode.MANUAL) {
        manualCents
    } else {
        percentOfCents(maxOf(0L, contractCents - baseCents), rateV)
    }
    val profitPreview = contractCents - costCents - commissionPreview
    val transferred = existing != null && existing.projectId != pid

    fun save() {
        if (project == null) {
            tip = "请选择所属项目（还没有项目时，请先到「项目」页新建）"
            return
        }
        if (name.trim().isEmpty()) {
            tip = "请填写订单名称"
            return
        }
        val no = orderNo.trim()
        if (no.isEmpty()) {
            tip = "请填写订单编号"
            return
        }
        if (existing == null && LedgerStore.orders.any { it.deletedAt.isBlank() && it.id == no }) {
            tip = "订单编号「$no」已存在，请修改或点「重新生成」"
            return
        }
        val contract = parseYuanToCents(contractText)
        if (contract == null || contract < 0L) {
            tip = "请填写正确的合同金额（元）"
            return
        }
        val cost = parseYuanToCents(costText) ?: 0L
        val base = parseYuanToCents(baseText) ?: 0L
        val manual = parseYuanToCents(manualText) ?: 0L
        if (cost < 0L || base < 0L || manual < 0L) {
            tip = "成本、成本基数与佣金金额不能为负数"
            return
        }
        if (mode == CommissionMode.RATE && (rateV < 0.0 || rateV > 100.0)) {
            tip = "请填写 0–100 之间的佣金比例（%）"
            return
        }
        val d = normDateOr(date, today())
        val o = (existing ?: Order(id = no, projectId = pid, name = name.trim(), createdAt = d))
            .copy(
                projectId = pid,
                name = name.trim(),
                customer = customer.trim(),
                category = effectiveCategory,
                createdAt = d,
                deliveredAt = normDateOr(deliveredAt, ""),
                contractCents = contract,
                expectedCostCents = if (costsOverridden) existing!!.expectedCostCents else cost,
                costBaseCents = base,
                commissionRate = rateV.coerceIn(0.0, 100.0),
                commissionMode = mode,
                manualCommissionCents = if (mode == CommissionMode.MANUAL) manual else 0L,
                bizStatus = bizStatus,
                note = note.trim(),
            )
        if (existing == null) LedgerStore.addOrder(o) else LedgerStore.updateOrder(o)
        onSaved(o.id)
        onClose()
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(ScreenPadding)) {
        PageHeader(
            title = if (existing == null) "新建订单" else "编辑订单",
            subtitle = if (existing == null) "佣金默认继承项目比例，可单独修改" else "成本、回款、佣金各有独立记录，互不覆盖",
            onBack = onClose,
        )
        tip?.let { Text(it, color = Red, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp)) }
        SectionHeader("基本信息")
        ZhileField(name, { name = it }, "订单名称", placeholder = "如：机械设计课程设计")
        Spacer(Modifier.height(10.dp))
        ZhileField(customer, { customer = it }, "客户名称（选填）", placeholder = "如：张三 / 某平台用户")
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            ZhileDropdown(
                label = "所属项目（账号 · 项目）",
                value = project?.let { "${accountNameOf(it.accountId, accounts)} · ${it.name}" } ?: "",
                options = projects.map { p -> p.id to "${accountNameOf(p.accountId, accounts)} · ${p.name}" },
                onSelect = { newPid ->
                    pid = newPid
                    if (existing == null && !rateEdited) {
                        val np = projects.firstOrNull { it.id == newPid }
                        if (np != null) rateText = rateEditText(np.commissionRate)
                    }
                },
                placeholder = "请选择所属项目",
                modifier = Modifier.weight(1f),
            )
        }
        if (transferred) {
            Text(
                "已更换所属项目：原项目的成本、回款、佣金记录会随订单一并转移，历史统计口径不变。",
                fontSize = 12.sp, color = TextPrimary, modifier = Modifier.padding(top = 6.dp),
            )
        }
        Spacer(Modifier.height(10.dp))

        Text("订单类别（用于生成订单编号）", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary)
        Spacer(Modifier.height(6.dp))
        ZhileDropdown(
            label = "",
            value = categoryChoice,
            options = (ORDER_CATEGORIES + "自定义…").map { it to it },
            onSelect = { categoryChoice = it },
        )
        if (categoryChoice == "自定义…") {
            Spacer(Modifier.height(8.dp))
            ZhileField(customCategory, { customCategory = it }, "自定义类别", placeholder = "如：视频剪辑")
        }
        Spacer(Modifier.height(10.dp))
        ZhileField(
            orderNo,
            { orderNo = it; orderNoEdited = true },
            "订单编号",
            enabled = existing == null,
            supporting = if (existing == null) {
                "格式：ZLNN-P{第几单}-{yyyy.MM.dd}{类别}，随日期/类别自动生成，可手动修改"
            } else {
                "订单编号创建后不可修改（用于关联成本、回款与佣金记录）"
            },
        )
        if (existing == null) {
            Row(Modifier.padding(top = 2.dp)) {
                LinkText("重新生成编号", {
                    orderNoEdited = false
                    orderNo = LedgerStore.nextOrderId(effectiveCategory, normDateOr(date, today()))
                })
            }
        }
        Spacer(Modifier.height(10.dp))
        ZhileDateField("创建日期", date, { date = it })
        Spacer(Modifier.height(10.dp))
        ZhileDateField("交付日期（选填）", deliveredAt, { deliveredAt = it }, placeholder = "未填写")
        if (deliveredAt.isNotBlank()) {
            Row(Modifier.padding(top = 2.dp)) {
                LinkText("清除交付日期", { deliveredAt = "" }, fontSize = 12f)
            }
        }
        Spacer(Modifier.height(10.dp))
        ZhileDropdown(
            label = "业务状态",
            value = Biz.label(bizStatus),
            options = Biz.all.map { it to Biz.label(it) },
            onSelect = { bizStatus = it },
        )

        SectionHeader("合同与成本")
        ZhileField(
            contractText, { contractText = it }, "合同金额（元）",
            singleLine = true, keyboardType = KeyboardType.Decimal,
        )
        Spacer(Modifier.height(10.dp))
        ZhileField(
            costText,
            {
                costText = it
                if (!baseEdited) baseText = it
            },
            "预计总成本（元）",
            singleLine = true, keyboardType = KeyboardType.Decimal, enabled = !costsOverridden,
            supporting = if (costsOverridden) {
                "已有成本明细，预计成本以成本明细合计为准；请在订单详情中管理成本"
            } else {
                "没有录入成本明细时按此金额作为预计成本；录入明细后以明细为准"
            },
        )
        Spacer(Modifier.height(10.dp))
        ZhileField(
            baseText, { baseText = it; baseEdited = true }, "佣金成本基数（元）",
            singleLine = true, keyboardType = KeyboardType.Decimal,
            supporting = "默认等于预计成本，可单独修改；佣金 = （合同 − 成本基数）× 比例",
        )

        SectionHeader("佣金")
        Segmented(
            options = listOf("按比例", "手动金额"),
            selected = if (mode == CommissionMode.RATE) 0 else 1,
            onSelect = { mode = if (it == 0) CommissionMode.RATE else CommissionMode.MANUAL },
        )
        if (mode == CommissionMode.RATE) {
            ZhileField(
                rateText, { rateText = it; rateEdited = true }, "佣金比例（%）",
                singleLine = true, keyboardType = KeyboardType.Decimal, trailing = "%",
                supporting = "项目默认比例只影响新订单；本订单可单独调整，不影响其他订单",
            )
        } else {
            ZhileField(
                manualText, { manualText = it }, "手动佣金金额（元）",
                singleLine = true, keyboardType = KeyboardType.Decimal,
                supporting = "按实际约定金额计算；已保存的佣金支付记录不受修改影响",
            )
        }
        AppCard(modifier = Modifier.padding(top = 12.dp), padding = 14.dp) {
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("预计佣金", fontSize = 12.sp, color = TextSecondary)
                    Text(fmtMoney(commissionPreview), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                }
                Column(Modifier.weight(1f)) {
                    Text("预计利润", fontSize = 12.sp, color = TextSecondary)
                    Text(
                        fmtMoney(profitPreview),
                        fontSize = 18.sp, fontWeight = FontWeight.Bold,
                        color = if (profitPreview < 0L) Red else TextPrimary,
                    )
                }
            }
            Text(
                "预计利润 = 合同金额 − 预计总成本 − 应计佣金（平台手续费在实际收款时单独扣减）",
                fontSize = 11.sp, color = TextTertiary, modifier = Modifier.padding(top = 4.dp),
            )
        }

        SectionHeader("备注")
        ZhileField(note, { note = it }, "备注（选填）", singleLine = false, minLines = 2)

        Row(Modifier.fillMaxWidth().padding(top = 18.dp)) {
            PrimaryButton("保存订单", { save() }, Modifier.weight(1f))
        }
        if (!transferred && existing != null) {
            Row(Modifier.padding(top = 8.dp)) {
                Spacer(Modifier.weight(1f))
                Text("修改保存不会自动修改已录入的成本、回款、佣金记录。", fontSize = 11.sp, color = TextTertiary)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
