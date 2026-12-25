package com.zhile.jizhang.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhile.jizhang.data.LedgerStore
import com.zhile.jizhang.data.calcProject
import com.zhile.jizhang.data.fmtMoney
import com.zhile.jizhang.ui.MiniMetric
import com.zhile.jizhang.ui.SortMenuItems
import com.zhile.jizhang.ui.theme.AppCard
import com.zhile.jizhang.ui.theme.CardBg
import com.zhile.jizhang.ui.theme.DividerLine
import com.zhile.jizhang.ui.theme.EmptyState
import com.zhile.jizhang.ui.theme.Green
import com.zhile.jizhang.ui.theme.PageHeader
import com.zhile.jizhang.ui.theme.Primary
import com.zhile.jizhang.ui.theme.PrimaryButton
import com.zhile.jizhang.ui.theme.PrimarySoft
import com.zhile.jizhang.ui.theme.TextPrimary
import com.zhile.jizhang.ui.theme.TextSecondary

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
    val active = remember(projects) { projects.filter { it.deletedAt.isBlank() } }
    var menuFor by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item {
            PageHeader(
                title = "项目",
                subtitle = "按业务归集订单",
                actions = { PrimaryButton("新建项目", onAddProject, compact = true) },
            )
        }
        if (active.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Outlined.WorkOutline,
                    title = "还没有项目",
                    subtitle = "项目用于归集同一业务的订单，例如「闲鱼设计单」",
                    actionText = "新建项目",
                    onAction = onAddProject,
                )
            }
        }
        itemsIndexed(active, key = { _, p -> p.id }) { idx, p ->
            val pc = remember(p, orders, costs, payments, commissions, refunds) {
                calcProject(p, orders, costs, payments, commissions, refunds)
            }
            Box(Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) {
                AppCard(onClick = { onOpenProject(p.id) }, padding = 15.dp) {
                    Row(verticalAlignment = Alignment.Top) {
                        Box(
                            Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(PrimarySoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                p.name.trim().take(1).ifBlank { "项" },
                                color = Primary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                p.name.ifBlank { "未命名项目" },
                                color = TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (p.description.isNotBlank()) {
                                Text(
                                    p.description,
                                    color = TextSecondary,
                                    fontSize = 12.5.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 3.dp),
                                )
                            }
                        }
                        Box {
                            IconButton(onClick = { menuFor = p.id }, modifier = Modifier.size(32.dp)) {
                                Icon(
                                    Icons.Outlined.MoreVert,
                                    contentDescription = "调整项目顺序",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            DropdownMenu(
                                expanded = menuFor == p.id,
                                onDismissRequest = { menuFor = null },
                                containerColor = CardBg,
                            ) {
                                SortMenuItems(index = idx, last = active.lastIndex, onMove = { to ->
                                    menuFor = null
                                    LedgerStore.moveProjectVisible(idx, to)
                                })
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        MiniMetric("订单", "${pc.orderCount} 笔")
                        MiniMetric("预计利润", fmtMoney(pc.estimatedProfitCents))
                        MiniMetric("已结清利润", fmtMoney(pc.settledProfitCents), Green)
                    }
                    HorizontalDivider(color = DividerLine, modifier = Modifier.padding(vertical = 10.dp))
                    Text(
                        "累计收入 ${fmtMoney(pc.incomeCents)} · 累计成本 ${fmtMoney(pc.costCents)}",
                        color = TextSecondary,
                        fontSize = 12.sp,
                    )
                }
            }
        }
    }
}
