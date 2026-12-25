package com.zhile.jizhang.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhile.jizhang.data.LedgerStore
import com.zhile.jizhang.data.Project
import com.zhile.jizhang.data.ProjectStatus
import com.zhile.jizhang.data.fmtMoney
import com.zhile.jizhang.data.newId
import com.zhile.jizhang.data.normDateOr
import com.zhile.jizhang.data.rateEditText
import com.zhile.jizhang.data.today
import com.zhile.jizhang.ui.theme.AppCard
import com.zhile.jizhang.ui.theme.ConfirmDialog
import com.zhile.jizhang.ui.theme.DangerButton
import com.zhile.jizhang.ui.theme.PageHeader
import com.zhile.jizhang.ui.theme.PrimaryButton
import com.zhile.jizhang.ui.theme.Red
import com.zhile.jizhang.ui.theme.ScreenPadding
import com.zhile.jizhang.ui.theme.SectionHeader
import com.zhile.jizhang.ui.theme.Segmented
import com.zhile.jizhang.ui.theme.TextSecondary
import com.zhile.jizhang.ui.theme.ZhileDateField
import com.zhile.jizhang.ui.theme.ZhileDropdown
import com.zhile.jizhang.ui.theme.ZhileField

@Composable
fun ProjectEditScreen(
    projectId: String?,
    accountId: String? = null,
    onClose: () -> Unit,
    onSaved: (String) -> Unit = {},
    onDeleted: () -> Unit = {},
) {
    val existing = projectId?.let { LedgerStore.projectById(it) }
    val accounts = LedgerStore.activeAccounts()
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var code by remember { mutableStateOf(existing?.code ?: LedgerStore.nextProjectCode()) }
    var selectedAccountId by remember {
        mutableStateOf(
            existing?.accountId?.takeIf { it.isNotBlank() }
                ?: accountId?.takeIf { it.isNotBlank() }
                ?: accounts.firstOrNull()?.id
                ?: ""
        )
    }
    var createdDate by remember { mutableStateOf(existing?.createdAt?.ifBlank { today() } ?: today()) }
    var status by remember { mutableStateOf(existing?.status ?: ProjectStatus.ACTIVE) }
    var rateText by remember {
        mutableStateOf(rateEditText(existing?.commissionRate ?: LedgerStore.defaultCommissionRate))
    }
    var tip by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    val selectedAccount = accounts.firstOrNull { it.id == selectedAccountId }
    val statuses = ProjectStatus.all
    val orderCount = existing?.let { LedgerStore.ordersOf(it.id).size } ?: 0

    fun save() {
        val n = name.trim()
        if (n.isEmpty()) {
            tip = "请填写项目名称"
            return
        }
        if (selectedAccountId.isBlank() || accounts.none { it.id == selectedAccountId }) {
            tip = "请选择所属账号（项目必须且只能属于一个账号）"
            return
        }
        val c = code.trim()
        if (c.isEmpty()) {
            tip = "请填写项目编号"
            return
        }
        if (LedgerStore.projects.any { it.deletedAt.isBlank() && it.id != existing?.id && it.code.equals(c, ignoreCase = true) }) {
            tip = "项目编号「$c」已被使用，请换一个"
            return
        }
        val rate = rateText.trim().toDoubleOrNull()
        if (rate == null || rate < 0.0 || rate > 100.0) {
            tip = "请填写 0–100 之间的默认佣金比例（%）"
            return
        }
        val p = (existing ?: Project(id = newId(), name = n, createdAt = normDateOr(createdDate, today())))
            .copy(
                name = n,
                description = description.trim(),
                code = c,
                accountId = selectedAccountId,
                createdAt = normDateOr(createdDate, today()),
                status = status,
                commissionRate = rate,
            )
        if (existing == null) LedgerStore.addProject(p) else LedgerStore.updateProject(p)
        onSaved(p.id)
        onClose()
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(ScreenPadding)) {
        PageHeader(
            title = if (existing == null) "新建项目" else "编辑项目",
            subtitle = "项目必须归属一个账号；默认佣金比例只影响之后新建的订单",
            onBack = onClose,
        )
        tip?.let { Text(it, color = Red, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp)) }
        SectionHeader("基本信息")
        ZhileField(name, { name = it }, "项目名称")
        Spacer(Modifier.height(10.dp))
        ZhileDropdown(
            label = "所属账号（必选，且只能属于一个账号）",
            value = selectedAccount?.name ?: "",
            options = accounts.map { it.id to it.name },
            onSelect = { selectedAccountId = it },
            placeholder = "请选择所属账号",
        )
        if (accounts.isEmpty()) {
            Text(
                "还没有任何账号。请先到「账号」页新建账号，再回来创建项目。",
                fontSize = 12.sp, color = Red, modifier = Modifier.padding(top = 6.dp),
            )
        }
        Spacer(Modifier.height(10.dp))
        ZhileField(
            code, { code = it }, "项目编号",
            supporting = "自动生成，可修改；用于区分不同项目",
        )
        Spacer(Modifier.height(10.dp))
        ZhileDateField("创建日期", createdDate, { createdDate = it })
        Spacer(Modifier.height(12.dp))
        Text("项目状态", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary)
        Spacer(Modifier.height(6.dp))
        Segmented(
            options = statuses.map { ProjectStatus.label(it) },
            selected = statuses.indexOf(status).coerceAtLeast(0),
            onSelect = { status = statuses[it] },
        )
        Spacer(Modifier.height(10.dp))
        ZhileField(
            description, { description = it }, "项目描述（选填）",
            singleLine = false, minLines = 2,
        )

        SectionHeader("默认佣金比例")
        AppCard(padding = 14.dp) {
            ZhileField(
                rateText, { rateText = it }, "默认佣金比例（%）",
                singleLine = true, keyboardType = KeyboardType.Decimal,
                supporting = "计算基数 = 售价 − 成本基数；只带入之后新建的订单，已有订单的佣金不受影响",
                trailing = "%",
            )
            Text(
                "平台佣金 = （售价 − 成本基数）× 比例；也可在单个订单里改比例或改为手动佣金。",
                fontSize = 12.sp, color = TextSecondary, modifier = Modifier.padding(top = 8.dp),
            )
        }

        if (existing != null) {
            Text(
                "该项目的订单不会参与账号运营成本分摊；项目利润只扣订单直接成本、佣金与平台手续费。",
                fontSize = 12.sp, color = TextSecondary, modifier = Modifier.padding(top = 12.dp),
            )
            Text(
                "当前订单数：$orderCount 笔。删除项目会同时隐藏其下订单（保留数据，可导出）。",
                fontSize = 12.sp, color = TextSecondary, modifier = Modifier.padding(top = 4.dp),
            )
            DangerButton("删除项目", { confirmDelete = true }, Modifier.padding(top = 14.dp))
        }

        Row(Modifier.fillMaxWidth().padding(top = 18.dp)) {
            PrimaryButton("保存项目", { save() }, Modifier.weight(1f), enabled = accounts.isNotEmpty())
        }
        Spacer(Modifier.height(24.dp))
    }

    if (confirmDelete && existing != null) {
        ConfirmDialog(
            title = "删除项目",
            message = "将删除项目「${existing.name}」（含其下 $orderCount 笔订单，数据保留但不再计入统计）。确定删除吗？",
            onDismiss = { confirmDelete = false },
            onConfirm = {
                confirmDelete = false
                LedgerStore.softDeleteProject(existing.id)
                onDeleted()
                onClose()
            },
        )
    }
}
