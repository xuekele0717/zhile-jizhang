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
import com.zhile.jizhang.data.Account
import com.zhile.jizhang.data.AccountStatus
import com.zhile.jizhang.data.DEFAULT_REPOST_PRICE_CENTS
import com.zhile.jizhang.data.LedgerStore
import com.zhile.jizhang.data.normDateOr
import com.zhile.jizhang.data.nowStamp
import com.zhile.jizhang.data.rateEditText
import com.zhile.jizhang.data.today
import com.zhile.jizhang.data.yuanToCents
import com.zhile.jizhang.ui.theme.Bg
import com.zhile.jizhang.ui.theme.CardA
import com.zhile.jizhang.ui.theme.DangerButton
import com.zhile.jizhang.ui.theme.PageHeader
import com.zhile.jizhang.ui.theme.PrimaryButton
import com.zhile.jizhang.ui.theme.Red
import com.zhile.jizhang.ui.theme.Segmented
import com.zhile.jizhang.ui.theme.TextSecondary
import com.zhile.jizhang.ui.theme.ZhileDateField
import com.zhile.jizhang.ui.theme.ZhileField

@Composable
fun AccountEditScreen(accountId: String?, onClose: () -> Unit, onSaved: (String) -> Unit = {}) {
    val existing = accountId?.let { LedgerStore.accountById(it) }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var code by remember { mutableStateOf(existing?.code ?: LedgerStore.nextAccountCode()) }
    var startDate by remember { mutableStateOf(existing?.startDate?.ifBlank { today() } ?: today()) }
    var status by remember { mutableStateOf(existing?.status ?: AccountStatus.ACTIVE) }
    var priceText by remember {
        mutableStateOf(
            rateEditText((existing?.defaultRepostPriceCents ?: DEFAULT_REPOST_PRICE_CENTS) / 100.0)
        )
    }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var tip by remember { mutableStateOf<String?>(null) }
    val statuses = AccountStatus.all

    fun save() {
        val n = name.trim()
        if (n.isEmpty()) {
            tip = "请填写账号名称"
            return
        }
        val c = code.trim()
        if (c.isEmpty()) {
            tip = "请填写账号编号"
            return
        }
        if (LedgerStore.accounts.any { it.deletedAt.isBlank() && it.code.equals(c, ignoreCase = true) && it.id != existing?.id }) {
            tip = "账号编号「$c」已被使用，请换一个"
            return
        }
        val priceYuan = priceText.trim().toDoubleOrNull()
        if (priceYuan == null || priceYuan < 0.0) {
            tip = "请填写正确的默认补单单价（元）"
            return
        }
        val a = (existing ?: Account(id = com.zhile.jizhang.data.newId(), name = n, code = c, createdAt = nowStamp()))
            .copy(
                name = n,
                code = c,
                startDate = normDateOr(startDate, today()),
                status = status,
                defaultRepostPriceCents = yuanToCents(priceYuan),
                note = note.trim(),
            )
        if (existing == null) LedgerStore.addAccount(a) else LedgerStore.updateAccount(a)
        onSaved(a.id)
        onClose()
    }

    Column(Modifier.fillMaxSize().background(Bg)) {
        PageHeader(
            title = if (existing == null) "新建账号" else "编辑账号",
            subtitle = "账号是项目与运营成本的归属；停用后保留全部历史",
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
                Text(
                    "基本信息",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextSecondary,
                    modifier = Modifier.padding(start = 2.dp, bottom = 8.dp),
                )
                CardA(padding = 15.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ZhileField(name, { name = it }, "账号名称")
                        ZhileField(code, { code = it }, "账号编号", supporting = "自动生成，可修改；用于区分不同运营账号")
                        ZhileDateField("启用日期", startDate, { startDate = it })
                    }
                }
            }
            Column {
                Text(
                    "账号状态",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextSecondary,
                    modifier = Modifier.padding(start = 2.dp, bottom = 8.dp),
                )
                CardA(padding = 15.dp) {
                    Segmented(
                        options = statuses.map { AccountStatus.label(it) },
                        selected = statuses.indexOf(status).coerceAtLeast(0),
                        onSelect = { status = statuses[it] },
                    )
                }
            }
            Column {
                Text(
                    "补单与备注",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextSecondary,
                    modifier = Modifier.padding(start = 2.dp, bottom = 8.dp),
                )
                CardA(padding = 15.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ZhileField(
                            priceText, { priceText = it }, "默认补单单价（元/次）",
                            singleLine = true, keyboardType = KeyboardType.Decimal,
                            supporting = "只影响之后新建的补单记录；已保存的记录保留当时单价",
                        )
                        ZhileField(note, { note = it }, "备注", singleLine = false, minLines = 2)
                    }
                }
            }
            PrimaryButton("保存账号", { save() }, Modifier.fillMaxWidth())
            if (existing != null) {
                Column {
                    Text(
                        "说明",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextSecondary,
                        modifier = Modifier.padding(start = 2.dp, bottom = 8.dp),
                    )
                    CardA(padding = 15.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            DangerButton("停用账号", {
                                LedgerStore.updateAccount(existing.copy(status = AccountStatus.DISABLED))
                                onClose()
                            }, Modifier.fillMaxWidth(), compact = false)
                            Text(
                                "停用账号后历史项目、订单与运营成本仍会保留在账本里；需要再次使用时可在账号详情里恢复为运营中。",
                                color = TextSecondary,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}
