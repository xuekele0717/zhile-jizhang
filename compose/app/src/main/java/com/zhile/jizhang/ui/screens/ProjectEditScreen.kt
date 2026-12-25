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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhile.jizhang.data.LedgerStore
import com.zhile.jizhang.data.Project
import com.zhile.jizhang.data.fmtRate
import com.zhile.jizhang.data.rateEditText
import com.zhile.jizhang.data.today
import com.zhile.jizhang.ui.theme.AppCard
import com.zhile.jizhang.ui.theme.ConfirmDialog
import com.zhile.jizhang.ui.theme.DangerButton
import com.zhile.jizhang.ui.theme.EmptyState
import com.zhile.jizhang.ui.theme.PageHeader
import com.zhile.jizhang.ui.theme.PrimaryButton
import com.zhile.jizhang.ui.theme.Red
import com.zhile.jizhang.ui.theme.SecondaryButton
import com.zhile.jizhang.ui.theme.TextSecondary
import com.zhile.jizhang.ui.theme.TextTertiary
import com.zhile.jizhang.ui.theme.ZhileDateField
import com.zhile.jizhang.ui.theme.ZhileField

/**
 * 新建 / 编辑项目。项目的默认佣金比例只影响之后新建的订单，不会改动已有订单。
 */
@Composable
fun ProjectEditScreen(
    projectId: String?,
    onClose: () -> Unit,
    onDeleted: () -> Unit,
) {
    val existing = projectId?.let { LedgerStore.projectById(it) }
    if (projectId != null && existing == null) {
        Column(Modifier.fillMaxSize()) {
            PageHeader("编辑项目", onBack = onClose)
            EmptyState(
                icon = Icons.Outlined.FolderOpen,
                title = "项目不存在",
                subtitle = "它可能已被删除，或数据尚未载入。",
                actionText = "返回",
                onAction = onClose,
            )
        }
        return
    }
    val editing = existing != null

    var name by remember { mutableStateOf(existing?.name ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var createdDate by remember { mutableStateOf(existing?.createdAt?.ifBlank { today() } ?: today()) }
    var rateText by remember {
        mutableStateOf(rateEditText(existing?.commissionRate ?: LedgerStore.defaultCommissionRate))
    }
    var tip by remember { mutableStateOf<String?>(null) }
    var showDelete by remember { mutableStateOf(false) }

    val orderCount = remember(existing?.id) {
        if (existing == null) 0 else LedgerStore.ordersOf(existing.id).size
    }

    fun save() {
        val nm = name.trim()
        val r = rateText.trim().toDoubleOrNull()
        val msg = when {
            nm.isEmpty() -> "请填写项目名称"
            r == null || r < 0.0 || r > 100.0 -> "默认佣金比例需在 0–100 之间"
            else -> null
        }
        if (msg != null) {
            tip = msg
            return
        }
        val safeDate = createdDate.ifBlank { today() }
        if (editing && existing != null) {
            LedgerStore.updateProject(
                existing.copy(
                    name = nm,
                    description = description.trim(),
                    createdAt = safeDate,
                    commissionRate = r ?: existing.commissionRate,
                )
            )
        } else {
            LedgerStore.addProject(
                Project(
                    name = nm,
                    description = description.trim(),
                    createdAt = safeDate,
                    commissionRate = r ?: LedgerStore.defaultCommissionRate,
                )
            )
        }
        onClose()
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 32.dp)
    ) {
        PageHeader(
            title = if (editing) "编辑项目" else "新建项目",
            subtitle = "项目是订单的分组，一个项目下可以有多个订单",
            onBack = onClose,
        )
        Column(
            Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            AppCard(padding = 16.dp) {
                ZhileField(
                    name, { name = it; tip = null },
                    label = "项目名称",
                    placeholder = "例如：机械设计课程设计",
                )
                Spacer(Modifier.height(12.dp))
                ZhileField(
                    description, { description = it; tip = null },
                    label = "项目描述（选填）",
                    placeholder = "客户、交付内容、对接人……",
                    singleLine = false,
                    minLines = 3,
                )
                Spacer(Modifier.height(12.dp))
                ZhileDateField(
                    label = "创建日期",
                    value = createdDate,
                    onChange = { createdDate = it; tip = null },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            AppCard(padding = 16.dp) {
                Text("默认佣金比例", color = TextSecondary, fontSize = 12.5.sp)
                Spacer(Modifier.height(5.dp))
                ZhileField(
                    value = rateText,
                    onValueChange = { rateText = it; tip = null },
                    label = "",
                    placeholder = "40",
                    keyboardType = KeyboardType.Decimal,
                    trailing = "%",
                )
                Text(
                    "只影响之后在这个项目下新建的订单；已有订单的佣金比例保持不变。订单里可以再单独修改比例或改为手动填写金额。",
                    color = TextTertiary,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            if (editing && existing != null) {
                AppCard(padding = 16.dp) {
                    Text("项目当前设有 ${fmtRate(existing.commissionRate)}% 的默认佣金比例，名下共 $orderCount 笔订单。", color = TextSecondary, fontSize = 12.5.sp, lineHeight = 18.sp)
                    if (orderCount > 0) {
                        Text(
                            "删除项目会把它名下的订单一并移入已删除（软删除），不会从账本里彻底抹掉；统计里将不再显示这些订单。",
                            color = TextTertiary,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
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
                    text = if (editing) "保存修改" else "创建项目",
                    onClick = { save() },
                    modifier = Modifier.weight(1f),
                )
            }

            if (editing && existing != null) {
                DangerButton(
                    text = "删除项目",
                    onClick = { showDelete = true },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (showDelete && existing != null) {
        ConfirmDialog(
            title = "删除项目",
            message = "删除「${existing.name}」后，它和名下 $orderCount 笔订单都不会再出现在列表与统计里；这是软删除，数据仍保留在账本导出文件中。",
            onDismiss = { showDelete = false },
            onConfirm = {
                showDelete = false
                LedgerStore.softDeleteProject(existing.id)
                onDeleted()
            },
        )
    }
}
