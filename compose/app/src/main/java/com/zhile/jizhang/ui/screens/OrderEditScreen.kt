package com.zhile.jizhang.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhile.jizhang.data.AccountStatus
import com.zhile.jizhang.data.Biz
import com.zhile.jizhang.data.CommissionMode
import com.zhile.jizhang.data.LedgerStore
import com.zhile.jizhang.data.ORDER_CATEGORIES
import com.zhile.jizhang.data.Order
import com.zhile.jizhang.data.accountNameOf
import com.zhile.jizhang.data.centsToPlain
import com.zhile.jizhang.data.defaultCategoryForAccountName
import com.zhile.jizhang.data.fmtMoney
import com.zhile.jizhang.data.normDateOr
import com.zhile.jizhang.data.normalizeRequirementText
import com.zhile.jizhang.data.orderIdWithCategory
import com.zhile.jizhang.data.parseYuanToCents
import com.zhile.jizhang.data.percentOfCents
import com.zhile.jizhang.data.rateEditText
import com.zhile.jizhang.data.today
import com.zhile.jizhang.ui.theme.Bg
import com.zhile.jizhang.ui.theme.CardA
import com.zhile.jizhang.ui.theme.HyperDivider
import com.zhile.jizhang.ui.theme.LinkText
import com.zhile.jizhang.ui.theme.MetricCell
import com.zhile.jizhang.ui.theme.PageHeader
import com.zhile.jizhang.ui.theme.PrimaryButton
import com.zhile.jizhang.ui.theme.Red
import com.zhile.jizhang.ui.theme.Segmented
import com.zhile.jizhang.ui.theme.TextPrimary
import com.zhile.jizhang.ui.theme.TextSecondary
import com.zhile.jizhang.ui.theme.TextTertiary
import com.zhile.jizhang.ui.theme.ZhileDateField
import com.zhile.jizhang.ui.theme.ZhileDropdown
import com.zhile.jizhang.ui.theme.ZhileField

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

    var customer by remember { mutableStateOf(existing?.customer ?: "") }
    var date by remember { mutableStateOf(existing?.createdAt?.ifBlank { today() } ?: today()) }
    var deliveredAt by remember { mutableStateOf(existing?.deliveredAt ?: "") }

    val baseCat = existing?.category.orEmpty()
    val initAccountCat = run {
        val accId = projects.firstOrNull { it.id == pid }?.accountId
        val accName = accounts.firstOrNull { it.id == accId }?.name.orEmpty()
        defaultCategoryForAccountName(accName)
    }
    var categoryChoice by remember {
        mutableStateOf(
            when {
                baseCat.isBlank() && existing == null -> initAccountCat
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
        mutableStateOf(
            existing?.id ?: LedgerStore.nextOrderId(initAccountCat, date)
        )
    }
    var orderNoEdited by remember { mutableStateOf(false) }
    var lastAutoCategory by remember { mutableStateOf(effectiveCategory) }
    LaunchedEffect(date, effectiveCategory) {
        val catChanged = effectiveCategory != lastAutoCategory
        lastAutoCategory = effectiveCategory
        if (!orderNoEdited) {
            if (existing == null) {
                orderNo = LedgerStore.nextOrderId(effectiveCategory, normDateOr(date, today()))
            } else if (catChanged) {
                val candidate = orderIdWithCategory(orderNo, effectiveCategory)
                orderNo = if (candidate != null && LedgerStore.orders.none { it.id == candidate && it.id != existing.id }) {
                    candidate
                } else {
                    LedgerStore.nextOrderId(effectiveCategory, normDateOr(date, today()))
                }
            }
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
    var groupName by remember { mutableStateOf(existing?.groupName ?: "") }
    var seqText by remember { mutableStateOf(existing?.seqText ?: "") }
    var orderType by remember { mutableStateOf(existing?.orderType?.ifBlank { "课设" } ?: "课设") }
    var dispatchDeadline by remember { mutableStateOf(existing?.dispatchDeadline ?: "") }
    var requirement by remember { mutableStateOf(existing?.requirement ?: "") }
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
            tip = "请选择所属店铺（还没有店铺时，请先到「店铺」页新建）"
            return
        }
        val no = orderNo.trim()
        if (no.isEmpty()) {
            tip = "请填写订单编号"
            return
        }
        if (LedgerStore.orders.any { it.id != existing?.id && it.deletedAt.isBlank() && it.id == no }) {
            tip = "订单编号「$no」已存在，请修改或点「重新生成」"
            return
        }
        val contract = parseYuanToCents(contractText)
        if (contract == null || contract < 0L) {
            tip = "请填写正确的报价（元）"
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
        val o = (existing ?: Order(id = no, projectId = pid, name = no, createdAt = d))
            .copy(
                id = no,
                projectId = pid,
                name = no,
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
                groupName = existing?.groupName ?: "",
                seqText = seqText.trim(),
                orderType = orderType,
                dispatchDeadline = dispatchDeadline.trim(),
                requirement = if (requirement.isBlank()) "" else normalizeRequirementText(requirement),
            )
        if (existing == null) LedgerStore.addOrder(o) else LedgerStore.updateOrder(o, previousId = existing.id)
        onSaved(o.id)
        onClose()
    }

    Column(Modifier.fillMaxSize().background(Bg)) {
        PageHeader(
            title = if (existing == null) "新建订单" else "编辑订单",
            subtitle = if (existing == null) "佣金默认按比例自动计算，可单独修改" else "成本、回款、佣金各有独立记录，互不覆盖",
            onBack = onClose,
        )
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            tip?.let {
                Text(it, color = Red, fontSize = 13.sp)
            }

            Column {
                Text("基本信息", color = TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 2.dp, bottom = 8.dp))
                CardA(padding = 15.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ZhileField(customer, { customer = it }, "客户名称（选填）", placeholder = "如：张三 / 某平台用户")
                        ZhileDropdown(
                            label = "所属店铺",
                            value = project?.let { accountNameOf(it.accountId, accounts) } ?: "",
                            options = accounts.filter { it.deletedAt.isBlank() && (it.status != AccountStatus.DISABLED || it.id == project?.accountId) }.map { a -> a.id to (if (a.status == AccountStatus.DISABLED) "${a.name}（已停用）" else a.name) },
                            onSelect = { storeId ->
                                val targetStore = accounts.firstOrNull { it.id == storeId }
                                val targetP = targetStore?.let { LedgerStore.ensureDefaultProjectForAccount(it) }
                                val newPid = targetP?.id ?: pid
                                pid = newPid
                                if (existing == null) {
                                    categoryChoice = defaultCategoryForAccountName(targetStore?.name.orEmpty())
                                }
                                if (existing == null && !rateEdited) {
                                    if (targetP != null) rateText = rateEditText(targetP.commissionRate)
                                }
                            },
                            placeholder = "请选择所属店铺",
                        )
                        if (transferred) {
                            Text(
                                "已更换所属店铺：原店铺的关联记录会随订单一并转移，历史统计口径不变。",
                                fontSize = 12.sp, color = TextSecondary,
                            )
                        }
                        ZhileDropdown(
                            label = "订单类别（用于生成订单编号）",
                            value = categoryChoice,
                            options = (ORDER_CATEGORIES + "自定义…").map { it to it },
                            onSelect = { categoryChoice = it },
                        )
                        if (categoryChoice == "自定义…") {
                            ZhileField(customCategory, { customCategory = it }, "自定义类别", placeholder = "如：视频剪辑")
                        }
                        ZhileField(
                            orderNo,
                            { orderNo = it; orderNoEdited = true },
                            "订单编号（即订单名称）",
                            enabled = true,
                            supporting = if (existing == null) {
                                "格式随日期/类别自动生成，可手动修改；成本、回款等记录按编号关联"
                            } else {
                                "改类别会自动同步编号尾部的类别；若手动改过编号或序号冲突，可点下方「重新生成编号」"
                            },
                        )
                        LinkText(
                            if (existing == null) "重新生成编号" else "按当前类别/日期更新编号",
                            {
                                orderNoEdited = false
                                orderNo = LedgerStore.nextOrderId(effectiveCategory, normDateOr(date, today()))
                            },
                        )
                        ZhileDateField("创建日期", date, { date = it })
                        Column {
                            ZhileDateField("交付日期（选填）", deliveredAt, { deliveredAt = it }, placeholder = "未填写")
                            if (deliveredAt.isNotBlank()) {
                                LinkText("清除交付日期", { deliveredAt = "" }, fontSize = 12f)
                            }
                        }
                        ZhileDropdown(
                            label = "业务状态",
                            value = Biz.label(bizStatus),
                            options = Biz.all.map { it to Biz.label(it) },
                            onSelect = { bizStatus = it },
                        )
                    }
                }
            }

            Column {
                Text("报价与成本", color = TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 2.dp, bottom = 8.dp))
                CardA(padding = 15.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ZhileField(
                            contractText, { contractText = it }, "报价（元）",
                            singleLine = true, keyboardType = KeyboardType.Decimal,
                        )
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
                        ZhileField(
                            baseText, { baseText = it; baseEdited = true }, "佣金成本基数（元）",
                            singleLine = true, keyboardType = KeyboardType.Decimal,
                            supporting = "默认等于预计成本，可单独修改；佣金 = （报价 − 成本基数）× 比例",
                        )
                    }
                }
            }

            Column {
                Text("佣金", color = TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 2.dp, bottom = 8.dp))
                CardA(padding = 15.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Segmented(
                            options = listOf("按比例", "手动金额"),
                            selected = if (mode == CommissionMode.RATE) 0 else 1,
                            onSelect = { mode = if (it == 0) CommissionMode.RATE else CommissionMode.MANUAL },
                        )
                        if (mode == CommissionMode.RATE) {
                            ZhileField(
                                rateText, { rateText = it; rateEdited = true }, "佣金比例（%）",
                                singleLine = true, keyboardType = KeyboardType.Decimal, trailing = "%",
                                supporting = "默认比例只影响新订单；本订单可单独调整，不影响其他订单",
                            )
                        } else {
                            ZhileField(
                                manualText, { manualText = it }, "手动佣金金额（元）",
                                singleLine = true, keyboardType = KeyboardType.Decimal,
                                supporting = "按实际约定金额计算；已保存的佣金支付记录不受修改影响",
                            )
                        }
                    }
                }
            }

            CardA(padding = 15.dp) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    MetricCell("预计佣金", fmtMoney(commissionPreview), Modifier.weight(1f))
                    MetricCell(
                        "预计利润",
                        fmtMoney(profitPreview),
                        Modifier.weight(1f),
                        valueColor = if (profitPreview < 0L) Red else TextPrimary,
                        hint = "报价 − 成本 − 佣金",
                    )
                }
                HyperDivider(Modifier.padding(vertical = 6.dp), startIndent = 0.dp)
                Text(
                    "预计利润 = 报价 − 预计总成本 − 应计佣金（平台手续费在实际收款时单独扣减）",
                    fontSize = 12.sp, color = TextSecondary, lineHeight = 17.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            Column {
                Text("派单信息", color = TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 2.dp, bottom = 8.dp))
                CardA(padding = 15.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ZhileField(
                            seqText, { v -> seqText = v.filter { it.isDigit() }.take(6) }, "序号",
                            singleLine = true, keyboardType = KeyboardType.Number,
                            placeholder = "如：1（派单群里的序号）",
                        )
                        ZhileField(
                            dispatchDeadline, { dispatchDeadline = it }, "交付时间",
                            singleLine = true,
                            placeholder = "如：12月28号前（留空按上方交付日期自动生成）",
                        )
                        Column {
                            Text("类型", color = TextSecondary, fontSize = 12.5.sp, modifier = Modifier.padding(start = 2.dp, bottom = 5.dp))
                            Segmented(
                                options = listOf("课设", "毕设"),
                                selected = if (orderType == "毕设") 1 else 0,
                                onSelect = { orderType = if (it == 1) "毕设" else "课设" },
                            )
                        }
                        Text(
                            "群名、专业、交付时间、成本、总款价格、归属会在「复制派单文案」时自动带出",
                            fontSize = 11.5.sp, color = TextTertiary,
                        )
                        ZhileField(
                            requirement, { requirement = it }, "课设确认需求单（选填）",
                            singleLine = false, minLines = 4,
                            placeholder = "【课设确认需求单】\n1.学校+专业：\n2.题目：\n3.什么时候交：\n4.要做什么：\n5.软件+版本：\n6.老师特别要求：\n7.任务书和格式模板（附件）\n8.交付内容：\n①②③",
                            supporting = "可直接粘贴顾客发来的整段需求单（含【课设确认需求单】标题），保存后会按 1~8 条整理",
                        )
                    }
                }
            }

            Column {
                Text("备注", color = TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 2.dp, bottom = 8.dp))
                CardA(padding = 15.dp) {
                    ZhileField(note, { note = it }, "备注（选填）", singleLine = false, minLines = 2)
                }
            }

            Column {
                PrimaryButton("保存订单", { save() }, Modifier.fillMaxWidth())
                if (transferred) {
                    Text(
                        "保存后订单将归入新的店铺，原店铺的统计会同步调整。",
                        fontSize = 12.sp, color = TextTertiary,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                } else if (existing != null) {
                    Text(
                        "修改保存不会自动修改已录入的成本、回款、佣金记录。",
                        fontSize = 12.sp, color = TextTertiary,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }
    }
}
