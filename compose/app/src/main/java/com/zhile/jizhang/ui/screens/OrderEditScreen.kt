package com.zhile.jizhang.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.zhile.jizhang.data.CostRecord
import com.zhile.jizhang.data.LedgerStore
import com.zhile.jizhang.data.Order
import com.zhile.jizhang.data.centsToPlain
import com.zhile.jizhang.data.fmtMoney
import com.zhile.jizhang.data.fmtRate
import com.zhile.jizhang.data.nowStamp
import com.zhile.jizhang.data.parseYuanToCents
import com.zhile.jizhang.data.percentOfCents
import com.zhile.jizhang.data.rateEditText
import com.zhile.jizhang.data.today
import com.zhile.jizhang.ui.theme.AppCard
import com.zhile.jizhang.ui.theme.ConfirmDialog
import com.zhile.jizhang.ui.theme.DangerButton
import com.zhile.jizhang.ui.theme.EmptyState
import com.zhile.jizhang.ui.theme.PageHeader
import com.zhile.jizhang.ui.theme.Primary
import com.zhile.jizhang.ui.theme.PrimaryButton
import com.zhile.jizhang.ui.theme.PrimarySoft
import com.zhile.jizhang.ui.theme.Red
import com.zhile.jizhang.ui.theme.SecondaryButton
import com.zhile.jizhang.ui.theme.Segmented
import com.zhile.jizhang.ui.theme.TextPrimary
import com.zhile.jizhang.ui.theme.TextSecondary
import com.zhile.jizhang.ui.theme.TextTertiary
import com.zhile.jizhang.ui.theme.ZhileDateField
import com.zhile.jizhang.ui.theme.ZhileDropdown
import com.zhile.jizhang.ui.theme.ZhileField

/**
 * 新建 / 编辑订单。
 * 订单编号自动生成；预计成本只在新建时录入（作为待支付成本），之后在订单详情里维护成本记录。
 * 编辑时可以修改所属项目，即把订单转移到其他项目，原有回款/成本/佣金记录保留。
 */
@Composable
fun OrderEditScreen(
    orderId: String?,
    initialProjectId: String,
    onClose: () -> Unit,
    onSaved: (String) -> Unit,
    onDeleted: () -> Unit,
) {
    val existing = orderId?.let { LedgerStore.orderById(it) }
    if (orderId != null && existing == null) {
        Column(Modifier.fillMaxSize()) {
            PageHeader("编辑订单", onBack = onClose)
            EmptyState(
                icon = Icons.Outlined.ReceiptLong,
                title = "订单不存在",
                subtitle = "它可能已被删除，或数据尚未载入。",
                actionText = "返回",
                onAction = onClose,
            )
        }
        return
    }

    val editing = existing != null
    val projects = LedgerStore.activeProjects()

    var name by remember { mutableStateOf(existing?.name ?: "") }
    var pid by remember {
        mutableStateOf(
            existing?.projectId?.takeIf { id -> projects.any { it.id == id } }
                ?: initialProjectId.takeIf { id -> projects.any { it.id == id } }
                ?: projects.firstOrNull()?.id.orEmpty()
        )
    }
    var createdDate by remember { mutableStateOf(existing?.createdAt?.ifBlank { today() } ?: today()) }
    var contract by remember { mutableStateOf(existing?.let { centsToPlain(it.contractCents) } ?: "") }
    var expectedCost by remember { mutableStateOf("") }
    var costBase by remember { mutableStateOf(existing?.let { centsToPlain(it.costBaseCents) } ?: "") }
    var rate by remember {
        mutableStateOf(
            rateEditText(
                existing?.commissionRate
                    ?: projects.firstOrNull { it.id == pid }?.commissionRate
                    ?: LedgerStore.defaultCommissionRate
            )
        )
    }
    var modeIndex by remember { mutableIntStateOf(if (existing?.commissionMode == CommissionMode.MANUAL) 1 else 0) }
    var manual by remember { mutableStateOf(existing?.let { centsToPlain(it.manualCommissionCents) } ?: "") }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var tip by remember { mutableStateOf<String?>(null) }
    var showDelete by remember { mutableStateOf(false) }

    val currentProject = projects.firstOrNull { it.id == pid }

    val contractCents = parseYuanToCents(contract) ?: 0L
    val expectedCents = parseYuanToCents(expectedCost) ?: 0L
    val baseParsed = parseYuanToCents(costBase)
    val effectiveBase = baseParsed
        ?: if (costBase.isBlank()) {
            if (editing && existing != null) existing.costBaseCents else expectedCents
        } else 0L
    val rateVal = rate.trim().toDoubleOrNull() ?: 0.0
    val manualCents = parseYuanToCents(manual) ?: 0L
    val previewCommission = if (modeIndex == 0) {
        percentOfCents((contractCents - effectiveBase).coerceAtLeast(0L), rateVal)
    } else {
        manualCents.coerceAtLeast(0L)
    }

    fun save() {
        val nm = name.trim()
        val c = parseYuanToCents(contract.trim())
        val expectedNew = if (editing) 0L else parseYuanToCents(expectedCost.trim())
        val baseText = costBase.trim()
        val baseNow = if (baseText.isEmpty()) null else parseYuanToCents(baseText)
        val r = rate.trim().toDoubleOrNull()
        val m = parseYuanToCents(manual.trim())
        val msg = when {
            nm.isEmpty() -> "请填写订单名称"
            pid.isEmpty() || projects.none { it.id == pid } -> "请选择所属项目"
            c == null || c < 0L -> "合同金额格式不正确（最多两位小数）"
            !editing && (expectedNew == null || expectedNew < 0L) -> "预计成本格式不正确（最多两位小数）"
            baseText.isNotEmpty() && baseNow == null -> "佣金成本基数格式不正确（最多两位小数）"
            modeIndex == 0 && (r == null || r < 0.0 || r > 100.0) -> "佣金比例需在 0–100 之间"
            modeIndex == 1 && (m == null || m < 0L) -> "手动佣金金额格式不正确（最多两位小数）"
            else -> null
        }
        if (msg != null) {
            tip = msg
            return
        }
        val baseCents = baseNow ?: if (editing) existing?.costBaseCents ?: 0L else expectedNew ?: 0L
        val mode = if (modeIndex == 1) CommissionMode.MANUAL else CommissionMode.RATE
        val manualFinal = if (modeIndex == 1) m ?: 0L else 0L
        val savedRate = if (modeIndex == 0) r ?: 0.0 else (r ?: existing?.commissionRate ?: 0.0)
        val safeDate = createdDate.ifBlank { today() }
        if (editing && existing != null) {
            LedgerStore.updateOrder(
                existing.copy(
                    projectId = pid,
                    name = nm,
                    createdAt = safeDate,
                    contractCents = c ?: 0L,
                    costBaseCents = baseCents,
                    commissionRate = savedRate,
                    commissionMode = mode,
                    manualCommissionCents = manualFinal,
                    note = note.trim(),
                    updatedAt = nowStamp(),
                )
            )
            onSaved(existing.id)
        } else {
            val id = LedgerStore.nextOrderId()
            LedgerStore.addOrder(
                Order(
                    id = id,
                    projectId = pid,
                    name = nm,
                    createdAt = safeDate,
                    contractCents = c ?: 0L,
                    expectedCostCents = expectedNew ?: 0L,
                    costBaseCents = baseCents,
                    commissionRate = savedRate,
                    commissionMode = mode,
                    manualCommissionCents = manualFinal,
                    bizStatus = Biz.ORDERED,
                    note = note.trim(),
                    updatedAt = nowStamp(),
                )
            )
            if ((expectedNew ?: 0L) > 0L) {
                LedgerStore.addCost(
                    CostRecord(
                        orderId = id,
                        name = "预计成本",
                        amountCents = expectedNew ?: 0L,
                        paid = false,
                        note = "新建订单时记录的预计成本，付款后标记为已支付",
                        createdAt = nowStamp(),
                    )
                )
            }
            onSaved(id)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 32.dp)
    ) {
        PageHeader(
            title = if (editing) "编辑订单" else "新建订单",
            subtitle = "收款、成本与佣金记录可在保存后进入订单详情登记",
            onBack = onClose,
        )
        Column(
            Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            AppCard(padding = 16.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("订单编号", color = TextSecondary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Text(
                        if (editing) existing?.id.orEmpty() else "保存后自动生成",
                        color = if (editing) TextPrimary else TextTertiary,
                        fontSize = 13.sp,
                        fontWeight = if (editing) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
                Spacer(Modifier.height(14.dp))
                ZhileField(
                    name, { name = it; tip = null },
                    label = "订单名称",
                    placeholder = "例如：机械设计课程设计",
                )
                Spacer(Modifier.height(12.dp))
                ZhileDropdown(
                    label = "所属项目",
                    value = currentProject?.name.orEmpty(),
                    options = projects.map { it.id to it.name.ifBlank { "未命名项目" } },
                    onSelect = { newPid ->
                        pid = newPid
                        if (!editing) {
                            val p = projects.firstOrNull { it.id == newPid }
                            if (p != null) rate = rateEditText(p.commissionRate)
                        }
                        tip = null
                    },
                    placeholder = if (projects.isEmpty()) "请先在「项目」里新建项目" else "请选择所属项目",
                    modifier = Modifier.fillMaxWidth(),
                )
                if (editing && existing != null && existing.projectId != pid) {
                    Text(
                        "保存后订单会转移到「${currentProject?.name ?: "所选项目"}」，已有回款 / 成本 / 佣金记录原样保留。",
                        color = Primary,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                Spacer(Modifier.height(12.dp))
                ZhileDateField(
                    label = "创建日期",
                    value = createdDate,
                    onChange = { createdDate = it; tip = null },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            AppCard(padding = 16.dp) {
                Text("合同金额与成本", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                ZhileField(
                    contract, { contract = it; tip = null },
                    label = "合同金额（元）",
                    placeholder = "0.00",
                    keyboardType = KeyboardType.Decimal,
                    supporting = "按约定向客户收取的总价",
                )
                Spacer(Modifier.height(12.dp))
                if (editing && existing != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("初始预计成本", color = TextSecondary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text(
                            fmtMoney(existing.expectedCostCents),
                            color = TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        "成本金额与支付状态请到订单详情的「成本记录」里维护，已支付的才计入实际支出。",
                        color = TextTertiary,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                } else {
                    ZhileField(
                        expectedCost, { expectedCost = it; tip = null },
                        label = "预计成本（元）",
                        placeholder = "0.00",
                        keyboardType = KeyboardType.Decimal,
                        supporting = "先作为待支付成本记下，付款后在订单详情里标记为已支付",
                    )
                }
            }

            AppCard(padding = 16.dp) {
                Text("佣金设置", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "当前项目默认 ${fmtRate(currentProject?.commissionRate ?: LedgerStore.defaultCommissionRate)}%，只影响新建订单；修改本订单比例不会改动其他订单和已登记的佣金支付。",
                    color = TextTertiary,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                )
                Spacer(Modifier.height(12.dp))
                Segmented(listOf("按比例计算", "手动填写金额"), modeIndex, { modeIndex = it; tip = null })
                Spacer(Modifier.height(12.dp))
                if (modeIndex == 0) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        ZhileField(
                            value = rate,
                            onValueChange = { rate = it; tip = null },
                            label = "佣金比例（%）",
                            modifier = Modifier.weight(1f),
                            placeholder = "40",
                            keyboardType = KeyboardType.Decimal,
                        )
                        ZhileField(
                            value = costBase,
                            onValueChange = { costBase = it; tip = null },
                            label = "佣金成本基数（元）",
                            modifier = Modifier.weight(1f),
                            placeholder = if (editing) centsToPlain(existing?.costBaseCents ?: 0L) else "默认 = 预计成本",
                            keyboardType = KeyboardType.Decimal,
                        )
                    }
                    Text(
                        "留空时基数取${if (editing) "订单原成本基数" else "预计成本"}；佣金 =（合同金额 − 成本基数）× 比例，基数不会小于 0。",
                        color = TextTertiary,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                } else {
                    ZhileField(
                        manual, { manual = it; tip = null },
                        label = "手动佣金金额（元）",
                        placeholder = "0.00",
                        keyboardType = KeyboardType.Decimal,
                        supporting = "用于特殊约定佣金的订单；填写后不再按比例计算",
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PrimarySoft, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("预计应付佣金", color = TextSecondary, fontSize = 12.sp)
                        Text(
                            if (modeIndex == 0) {
                                "（${fmtMoney(contractCents)} − ${fmtMoney(effectiveBase)}）× ${fmtRate(rateVal)}"
                            } else {
                                "按手动填写金额"
                            },
                            color = TextTertiary,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    Text(
                        fmtMoney(previewCommission),
                        color = Primary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            AppCard(padding = 16.dp) {
                ZhileField(
                    note, { note = it },
                    label = "备注（选填）",
                    placeholder = "补充说明",
                    singleLine = false,
                    minLines = 2,
                )
            }

            if (tip != null) {
                Text(tip.orEmpty(), color = Red, fontSize = 12.5.sp, lineHeight = 17.sp)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton(
                    text = "取消",
                    onClick = onClose,
                    modifier = Modifier.weight(1f),
                )
                PrimaryButton(
                    text = if (editing) "保存修改" else "创建订单",
                    onClick = { save() },
                    modifier = Modifier.weight(1f),
                    enabled = projects.isNotEmpty(),
                )
            }
            if (projects.isEmpty()) {
                Text("还没有项目，请先到「项目」页新建一个项目，再回来创建订单。", color = Red, fontSize = 12.5.sp, lineHeight = 17.sp)
            }
            if (editing) {
                DangerButton(
                    text = "删除订单",
                    onClick = { showDelete = true },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Text(
                "保存后可在订单详情里登记收款、平台放款、成本与佣金支付。",
                color = TextTertiary,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
            )
        }
    }

    if (showDelete && existing != null) {
        ConfirmDialog(
            title = "删除订单",
            message = "「${existing.name}」会从列表和统计中移除；这是软删除，数据仍保留在账本里，可先导出账本备份。",
            onDismiss = { showDelete = false },
            onConfirm = {
                showDelete = false
                LedgerStore.softDeleteOrder(existing.id)
                onDeleted()
            },
        )
    }
}
