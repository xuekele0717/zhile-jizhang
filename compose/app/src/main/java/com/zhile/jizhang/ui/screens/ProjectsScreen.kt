package com.zhile.jizhang.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhile.jizhang.data.LedgerStore
import com.zhile.jizhang.data.Project
import com.zhile.jizhang.data.ProjectCalc
import com.zhile.jizhang.data.ProjectStatus
import com.zhile.jizhang.data.calcProject
import com.zhile.jizhang.data.fmtMoney
import com.zhile.jizhang.ui.SortMenuItems
import com.zhile.jizhang.ui.theme.Amber
import com.zhile.jizhang.ui.theme.AmberSoft
import com.zhile.jizhang.ui.theme.CardBg
import com.zhile.jizhang.ui.theme.EmptyState
import com.zhile.jizhang.ui.theme.Green
import com.zhile.jizhang.ui.theme.GreenSoft
import com.zhile.jizhang.ui.theme.HyperTopBar
import com.zhile.jizhang.ui.theme.MetricCell
import com.zhile.jizhang.ui.theme.Primary
import com.zhile.jizhang.ui.theme.PrimaryButton
import com.zhile.jizhang.ui.theme.PrimarySoft
import com.zhile.jizhang.ui.theme.Red
import com.zhile.jizhang.ui.theme.StatusChip
import com.zhile.jizhang.ui.theme.TextPrimary
import com.zhile.jizhang.ui.theme.TextSecondary
import com.zhile.jizhang.ui.theme.TextTertiary

/** 项目状态配色（列表与详情共用） */
@Composable
internal fun projectStatusFg(status: String): Color = when (status) {
    ProjectStatus.ACTIVE -> Primary
    ProjectStatus.COMPLETED -> Green
    else -> TextSecondary
}

@Composable
internal fun projectStatusBg(status: String): Color = when (status) {
    ProjectStatus.ACTIVE -> PrimarySoft
    ProjectStatus.COMPLETED -> GreenSoft
    else -> com.zhile.jizhang.ui.theme.SoftBg
}

@Composable
fun ProjectsScreen(
    onOpenProject: (String) -> Unit,
    onAddProject: () -> Unit,
) {
    val projects = LedgerStore.projects
    val orders = LedgerStore.orders
    val costs = LedgerStore.costs
    val payments = LedgerStore.payments
    val commissions = LedgerStore.commissions
    val refunds = LedgerStore.refunds
    val accounts = LedgerStore.accounts

    val active = remember(projects) { projects.filter { it.deletedAt.isBlank() } }
    val accountOptions = remember(accounts) { accounts.filter { it.deletedAt.isBlank() } }
    val accountNames = remember(accounts) { accounts.associate { it.id to it.name } }

    var query by rememberSaveable { mutableStateOf("") }
    var accountFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var menuFor by remember { mutableStateOf<String?>(null) }

    val q = query.trim().lowercase()
    val shown = active.filter { p ->
        val matchAccount = accountFilter == null || p.accountId == accountFilter
        val matchQuery = q.isEmpty() ||
            p.name.lowercase().contains(q) ||
            p.code.lowercase().contains(q) ||
            (accountNames[p.accountId] ?: "").lowercase().contains(q)
        matchAccount && matchQuery
    }
    // 搜索时列表是子集，禁止拖动重排（避免下标错位）
    val canReorder = q.isEmpty()

    Column(Modifier.fillMaxSize()) {
        HyperTopBar(
            title = "项目",
            subtitle = if (active.isEmpty()) "按业务归集订单" else "共 ${active.size} 个项目",
            actions = { PrimaryButton("新建项目", onAddProject, compact = true) },
        )
        Row(
            Modifier
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .fillMaxWidth()
                .height(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(CardBg)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Search, contentDescription = null, tint = TextTertiary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = TextStyle(fontSize = 14.sp, color = TextPrimary),
                cursorBrush = SolidColor(Primary),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text("搜索项目名称、编号或账号", color = TextTertiary, fontSize = 14.sp, maxLines = 1)
                        }
                        inner()
                    }
                },
            )
            if (query.isNotEmpty()) {
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = "清空搜索",
                    tint = TextSecondary,
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .clickable { query = "" },
                )
            }
        }
        if (accountOptions.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PillChip("全部 ${active.size}", accountFilter == null) { accountFilter = null }
                accountOptions.forEach { a ->
                    val n = active.count { it.accountId == a.id }
                    PillChip("${a.name} $n", accountFilter == a.id) { accountFilter = a.id }
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        when {
            active.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    EmptyState(
                        icon = Icons.Outlined.WorkOutline,
                        title = "还没有项目",
                        subtitle = "项目归属于账号；先建一个项目，再在里面记订单、回款与成本",
                        actionText = "新建项目",
                        onAction = onAddProject,
                    )
                }
            }

            shown.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    EmptyState(
                        icon = Icons.Outlined.Search,
                        title = if (q.isNotEmpty()) "没有找到匹配的项目" else "这个账号下还没有项目",
                        subtitle = if (q.isNotEmpty()) "换个关键词试试，或清空搜索查看全部" else "切换到其他账号，或为这个账号新建项目",
                        actionText = if (q.isNotEmpty()) "清空搜索" else "查看全部项目",
                        onAction = {
                            query = ""
                            accountFilter = null
                        },
                    )
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    itemsIndexed(shown, key = { _, p -> p.id }) { idx, p ->
                        val pc = remember(p, orders, costs, payments, commissions, refunds) {
                            calcProject(p, orders, costs, payments, commissions, refunds)
                        }
                        ProjectCard(
                            project = p,
                            calc = pc,
                            accountName = accountNames[p.accountId] ?: "未归属账号",
                            index = idx,
                            last = shown.lastIndex,
                            accountFilter = accountFilter,
                            canReorder = canReorder,
                            menuOpen = menuFor == p.id,
                            onMenuOpen = { menuFor = p.id },
                            onMenuDismiss = { menuFor = null },
                            onOpen = { onOpenProject(p.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PillChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) PrimarySoft else CardBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Text(
            text,
            color = if (selected) Primary else TextSecondary,
            fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
        )
    }
}

@Composable
private fun ProjectCard(
    project: Project,
    calc: ProjectCalc,
    accountName: String,
    index: Int,
    last: Int,
    accountFilter: String?,
    canReorder: Boolean,
    menuOpen: Boolean,
    onMenuOpen: () -> Unit,
    onMenuDismiss: () -> Unit,
    onOpen: () -> Unit,
) {
    val totalProfit = calc.estimatedProfitCents + calc.settledProfitCents
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CardBg)
            .clickable(onClick = onOpen)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        project.name.ifBlank { "未命名项目" },
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(6.dp))
                    StatusChip(ProjectStatus.label(project.status), projectStatusFg(project.status), projectStatusBg(project.status))
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    "$accountName · ${project.code.ifBlank { "未编号" }}",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (canReorder) {
                Box {
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onMenuOpen),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "调整项目顺序", tint = TextTertiary, modifier = Modifier.size(20.dp))
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = onMenuDismiss, containerColor = CardBg) {
                        SortMenuItems(index = index, last = last) { to ->
                            onMenuDismiss()
                            LedgerStore.moveProjectVisible(index, to, accountFilter)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricCell(
                label = "订单数",
                value = "${calc.orderCount} 笔",
                modifier = Modifier.weight(1f),
                hint = if (calc.activeCount > 0) "进行中 ${calc.activeCount} 笔" else null,
            )
            MetricCell(
                label = "项目收入",
                value = fmtMoney(calc.incomeCents),
                modifier = Modifier.weight(1f),
                hint = "已结清合同额",
            )
            MetricCell(
                label = "订单利润",
                value = fmtMoney(totalProfit),
                modifier = Modifier.weight(1f),
                valueColor = if (totalProfit >= 0) TextPrimary else Red,
                hint = "已结清 ${fmtMoney(calc.settledProfitCents)}",
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "已到账 ${fmtMoney(calc.receivedCents)} · 待回款 ${fmtMoney(calc.receivableCents)} · 待付佣金 ${fmtMoney(calc.commissionOwedCents)}",
            color = TextTertiary,
            fontSize = 11.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
