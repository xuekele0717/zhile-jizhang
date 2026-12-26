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
import com.zhile.jizhang.data.LedgerStore
import com.zhile.jizhang.data.ORDER_CATEGORIES
import com.zhile.jizhang.data.Project
import com.zhile.jizhang.data.ProjectStatus
import com.zhile.jizhang.data.fmtRate
import com.zhile.jizhang.data.newId
import com.zhile.jizhang.data.normDateOr
import com.zhile.jizhang.data.rateEditText
import com.zhile.jizhang.data.today
import com.zhile.jizhang.ui.theme.Bg
import com.zhile.jizhang.ui.theme.CardA
import com.zhile.jizhang.ui.theme.ConfirmDialog
import com.zhile.jizhang.ui.theme.DangerButton
import com.zhile.jizhang.ui.theme.PageHeader
import com.zhile.jizhang.ui.theme.PrimaryButton
import com.zhile.jizhang.ui.theme.Red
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
    var categoryType by remember { mutableStateOf(existing?.category?.ifBlank { null } ?: ORDER_CATEGORIES.first()) }
    var createdDate by remember { mutableStateOf(existing?.createdAt?.ifBlank { today() } ?: today()) }
    var nameEdited by remember { mutableStateOf(existing != null) }
    val genName = "${code.trim()}-${createdDate.trim().replace("-", ".")}-${categoryType.trim()}"
    LaunchedEffect(code, createdDate, categoryType, nameEdited) {
        if (!nameEdited) name = genName
    }
    var selectedAccountId by remember {
        mutableStateOf(
            existing?.accountId
                ?: accountId?.takeIf { id -> accounts.any { it.id == id } }
                ?: accounts.firstOrNull()?.id
                ?: "",
        )
    }
    var status by remember { mutableStateOf(existing?.status ?: ProjectStatus.ACTIVE) }
    var rateText by remember {
        mutableStateOf(rateEditText(existing?.commissionRate ?: LedgerStore.defaultCommissionRate))
    }
    var tip by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    val statuses = ProjectStatus.all
    val orderCount = existing?.let { LedgerStore.ordersOf(it.id).count { o -> o.deletedAt.isBlank() } } ?: 0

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
        if (LedgerStore.projects.any {
                it.id != existing?.id && it.deletedAt.isBlank() && it.code.equals(c, ignoreCase = true)
            }
        ) {
            tip = "项目编号「$c」已被使用，请换一个"
            return
        }
        val rate = rateText.trim().toDoubleOrNull()
        if (rate == null || rate < 0.0 || rate > 100.0) {
            tip = "请填写 0–100 之间的默认佣金比例（%）"
            return
        }
        val p = (existing ?: Project(id = newId(), name = n, createdAt = normDateOr(createdDate, today()))).copy(
            name = n,
            description = description.trim(),
            code = c,
            category = categoryType.trim(),
            accountId = selectedAccountId,
            createdAt = normDateOr(createdDate, today()),
            status = status,
            commissionRate = rate,
        )
        if (existing == null) LedgerStore.addProject(p) else LedgerStore.updateProject(p)
        onSaved(p.id)
        onClose()
    }

    Column(Modifier.fillMaxSize().background(Bg)) {
        PageHeader(
            title = if (existing == null) "新建项目" else "编辑项目",
            subtitle = "项目必须归属一个账号；默认佣金比例只影响之后新建的订单",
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
            if (tip != null) {
                Text(tip.orEmpty(), color = Red, fontSize = 12.5.sp)
            }
            Column {
                Text(
                    "基本信息",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 2.dp, bottom = 8.dp),
                )
                CardA(padding = 15.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ZhileField(
                            value = name,
                            onValueChange = { name = it; nameEdited = true; tip = null },
                            label = "项目名称",
                            placeholder = "如：ZLNN-P4-2026.12.25-机械设计",
                            supporting = "按「项目编号-日期-类别」自动生成，可手动修改",
                        )
                        ZhileDropdown(
                            label = "项目类别",
                            value = categoryType,
                            options = ORDER_CATEGORIES.map { it to it },
                            onSelect = { categoryType = it; tip = null },
                            placeholder = "请选择项目类别",
                        )
                        ZhileDropdown(
                            label = "所属账号（必选，且只能属于一个账号）",
                            value = accounts.firstOrNull { it.id == selectedAccountId }?.name ?: "",
                            options = accounts.map { it.id to it.name },
                            onSelect = { selectedAccountId = it; tip = null },
                            placeholder = "请选择所属账号",
                        )
                        if (accounts.isEmpty()) {
                            Text(
                                "还没有任何账号。请先到「账号」页新建账号，再回来创建项目。",
                                color = Red,
                                fontSize = 12.sp,
                            )
                        }
                        ZhileField(
                            value = code,
                            onValueChange = { code = it; tip = null },
                            label = "项目编号",
                            supporting = "自动生成，可修改；用于区分不同项目",
                        )
                        ZhileDateField(label = "创建日期", value = createdDate, onChange = { createdDate = it })
                        Column {
                            Text("项目状态", color = TextSecondary, fontSize = 12.5.sp, modifier = Modifier.padding(start = 2.dp, bottom = 5.dp))
                            Segmented(
                                options = statuses.map { ProjectStatus.label(it) },
                                selected = statuses.indexOf(status).coerceAtLeast(0),
                                onSelect = { status = statuses[it] },
                            )
                        }
                        ZhileField(
                            value = description,
                            onValueChange = { description = it },
                            label = "项目描述（选填）",
                            placeholder = "补充项目内容、交付范围等",
                            singleLine = false,
                            minLines = 2,
                        )
                    }
                }
            }

            Column {
                Text(
                    "默认佣金比例",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 2.dp, bottom = 8.dp),
                )
                CardA(padding = 15.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ZhileField(
                            value = rateText,
                            onValueChange = { rateText = it; tip = null },
                            label = "默认佣金比例（%）",
                            keyboardType = KeyboardType.Decimal,
                            trailing = "%",
                            supporting = "计算基数 = 售价 − 成本基数；只带入之后新建的订单，已有订单的佣金不受影响",
                        )
                        Text(
                            "平台佣金 = （售价 − 成本基数）× 比例；也可在单个订单里改比例或改为手动佣金。",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                        )
                        Text(
                            "当前默认值：${fmtRate(LedgerStore.defaultCommissionRate)}%（在「我的」里可修改新建项目的默认值）",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                        )
                    }
                }
            }

            if (existing != null) {
                Column {
                    Text(
                        "项目维护",
                        color = TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 2.dp, bottom = 8.dp),
                    )
                    CardA(padding = 15.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                "当前订单数：$orderCount 笔。项目的订单利润只扣订单直接成本、应计佣金与平台手续费；账号运营成本只记在账号下，不分摊到项目和订单。",
                                color = TextSecondary,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                            )
                            Text(
                                "删除项目会同时隐藏其下订单（软删除，数据保留，可导出）。",
                                color = TextSecondary,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                            )
                            DangerButton(
                                text = "删除项目",
                                onClick = { confirmDelete = true },
                                modifier = Modifier.fillMaxWidth(),
                                compact = false,
                            )
                        }
                    }
                }
            }

            PrimaryButton(
                "保存项目",
                onClick = { save() },
                modifier = Modifier.fillMaxWidth(),
                enabled = accounts.isNotEmpty(),
            )
        }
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
