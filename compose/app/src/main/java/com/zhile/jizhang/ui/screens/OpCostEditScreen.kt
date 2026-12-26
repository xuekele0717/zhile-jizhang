package com.zhile.jizhang.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhile.jizhang.data.DEFAULT_REPOST_PRICE_CENTS
import com.zhile.jizhang.data.LedgerStore
import com.zhile.jizhang.data.OpCostType
import com.zhile.jizhang.data.OperatingCost
import com.zhile.jizhang.data.centsToPlain
import com.zhile.jizhang.data.fmtMoney
import com.zhile.jizhang.data.newId
import com.zhile.jizhang.data.normDateOr
import com.zhile.jizhang.data.nowStamp
import com.zhile.jizhang.data.rateEditText
import com.zhile.jizhang.data.today
import com.zhile.jizhang.data.yuanToCents
import com.zhile.jizhang.ui.theme.Bg
import com.zhile.jizhang.ui.theme.CardA
import com.zhile.jizhang.ui.theme.PageHeader
import com.zhile.jizhang.ui.theme.Primary
import com.zhile.jizhang.ui.theme.PrimaryButton
import com.zhile.jizhang.ui.theme.Red
import com.zhile.jizhang.ui.theme.Segmented
import com.zhile.jizhang.ui.theme.TextSecondary
import com.zhile.jizhang.ui.theme.ZhileDateField
import com.zhile.jizhang.ui.theme.ZhileField

@Composable
fun OpCostEditScreen(accountId: String, costId: String?, onClose: () -> Unit, onSaved: () -> Unit = {}) {
    val account = LedgerStore.accountById(accountId)
    val existing = costId?.let { LedgerStore.opCostById(it) }
    var type by remember { mutableStateOf(existing?.type ?: OpCostType.PROMO) }
    var date by remember { mutableStateOf(existing?.date?.ifBlank { today() } ?: today()) }
    var countText by remember { mutableStateOf((existing?.count ?: 0).let { if (it > 0) it.toString() else "" }) }
    var unitText by remember {
        mutableStateOf(
            rateEditText((existing?.unitPriceCents ?: account?.defaultRepostPriceCents ?: DEFAULT_REPOST_PRICE_CENTS) / 100.0)
        )
    }
    var amountText by remember {
        mutableStateOf(
            if (existing != null && existing.type != OpCostType.REPOST && existing.amountCents > 0) {
                centsToPlain(existing.amountCents)
            } else ""
        )
    }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var channel by remember { mutableStateOf(existing?.channel ?: "") }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var paid by remember { mutableStateOf(existing?.paid ?: true) }
    var tip by remember { mutableStateOf<String?>(null) }

    val countV = countText.trim().toIntOrNull() ?: 0
    val unitYuan = unitText.trim().toDoubleOrNull() ?: 0.0
    val previewAmount = if (type == OpCostType.REPOST) yuanToCents(countV * unitYuan) else 0L

    fun save() {
        val d = normDateOr(date, today())
        val c: OperatingCost
        when (type) {
            OpCostType.REPOST -> {
                if (countV < 1) {
                    tip = "请填写补单次数（正整数）"
                    return
                }
                if (unitYuan <= 0.0) {
                    tip = "请填写大于 0 的补单单价"
                    return
                }
                c = OperatingCost(
                    id = existing?.id ?: newId(), accountId = accountId, type = OpCostType.REPOST,
                    date = d, count = countV, unitPriceCents = yuanToCents(unitYuan), amountCents = 0L,
                    name = "", channel = "", note = note.trim(), paid = paid,
                    createdAt = existing?.createdAt ?: nowStamp(),
                )
            }
            OpCostType.PROMO -> {
                val a = amountText.trim().toDoubleOrNull()
                if (a == null || a <= 0.0) {
                    tip = "请填写大于 0 的推广费用金额"
                    return
                }
                c = OperatingCost(
                    id = existing?.id ?: newId(), accountId = accountId, type = OpCostType.PROMO,
                    date = d, amountCents = yuanToCents(a), name = "", channel = channel.trim(),
                    note = note.trim(), paid = paid, createdAt = existing?.createdAt ?: nowStamp(),
                )
            }
            else -> {
                if (name.trim().isEmpty()) {
                    tip = "请填写费用名称"
                    return
                }
                val a = amountText.trim().toDoubleOrNull()
                if (a == null || a <= 0.0) {
                    tip = "请填写大于 0 的费用金额"
                    return
                }
                c = OperatingCost(
                    id = existing?.id ?: newId(), accountId = accountId, type = OpCostType.OTHER,
                    date = d, amountCents = yuanToCents(a), name = name.trim(), channel = "",
                    note = note.trim(), paid = paid, createdAt = existing?.createdAt ?: nowStamp(),
                )
            }
        }
        if (existing == null) LedgerStore.addOpCost(c) else LedgerStore.updateOpCost(c)
        onSaved()
        onClose()
    }

    Column(Modifier.fillMaxSize().background(Bg)) {
        PageHeader(
            title = if (existing == null) "记一笔运营费用" else "编辑运营费用",
            subtitle = "账号：${account?.name ?: "未知账号"} · 只记在账号下，不分摊到项目和订单",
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
            Column {
                Text(
                    "费用类型",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextSecondary,
                    modifier = Modifier.padding(start = 2.dp, bottom = 8.dp),
                )
                CardA(padding = 15.dp) {
                    if (existing == null) {
                        Segmented(
                            options = OpCostType.all.map { OpCostType.label(it) },
                            selected = OpCostType.all.indexOf(type).coerceAtLeast(0),
                            onSelect = { type = OpCostType.all[it] },
                        )
                    } else {
                        Text(
                            "费用类型：${OpCostType.label(type)}（类型不可修改，可修改金额与备注）",
                            fontSize = 12.sp, color = TextSecondary,
                        )
                    }
                }
            }
            tip?.let {
                Text(it, color = Red, fontSize = 13.sp)
            }
            Column {
                Text(
                    "费用明细",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextSecondary,
                    modifier = Modifier.padding(start = 2.dp, bottom = 8.dp),
                )
                CardA(padding = 15.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ZhileDateField("实际发生日期", date, { date = it })
                        when (type) {
                            OpCostType.REPOST -> {
                                ZhileField(
                                    countText, { countText = it }, "补单次数",
                                    singleLine = true, keyboardType = KeyboardType.Number,
                                )
                                ZhileField(
                                    unitText, { unitText = it }, "补单单价（元/次）",
                                    singleLine = true, keyboardType = KeyboardType.Decimal,
                                    supporting = "默认取自账号设置，可修改；已保存记录保留当时单价",
                                )
                                Text(
                                    "本次费用 ${fmtMoney(previewAmount)}（$countV 次 × ¥${rateEditText(unitYuan)}）",
                                    fontSize = 15.sp,
                                    color = Primary,
                                )
                            }
                            OpCostType.PROMO -> {
                                ZhileField(
                                    amountText, { amountText = it }, "推广费用金额（元）",
                                    singleLine = true, keyboardType = KeyboardType.Decimal,
                                )
                                ZhileField(channel, { channel = it }, "渠道（选填）", placeholder = "如：小红书、抖音、闲鱼")
                            }
                            else -> {
                                ZhileField(name, { name = it }, "费用名称", placeholder = "如：软件订阅、设备、交通")
                                ZhileField(
                                    amountText, { amountText = it }, "金额（元）",
                                    singleLine = true, keyboardType = KeyboardType.Decimal,
                                )
                            }
                        }
                        ZhileField(note, { note = it }, "备注（选填）", singleLine = false, minLines = 2)
                    }
                }
            }
            Column {
                Text(
                    "支付状态",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextSecondary,
                    modifier = Modifier.padding(start = 2.dp, bottom = 8.dp),
                )
                CardA(padding = 15.dp) {
                    Segmented(
                        options = listOf("已支付", "待支付"),
                        selected = if (paid) 0 else 1,
                        onSelect = { paid = it == 0 },
                    )
                    Text(
                        if (paid) "已支付：计入账号经营利润，也计入实际现金支出。"
                        else "待支付：仍计入账号经营利润，但不计入实际现金支出。",
                        fontSize = 12.sp, color = TextSecondary, modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
            PrimaryButton("保存费用", { save() }, Modifier.fillMaxWidth())
            Column {
                Text(
                    "说明",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextSecondary,
                    modifier = Modifier.padding(start = 2.dp, bottom = 8.dp),
                )
                CardA(padding = 15.dp) {
                    Text(
                        "运营成本只记在账号下，不分摊到项目和订单；补单按「次数 × 当时单价」计算，修改账号默认单价不会改变历史记录。",
                        fontSize = 12.sp, color = TextSecondary, lineHeight = 17.sp,
                    )
                }
            }
        }
    }
}
