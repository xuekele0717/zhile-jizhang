package com.zhile.jizhang.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhile.jizhang.data.Biz
import com.zhile.jizhang.data.Order
import com.zhile.jizhang.data.OrderCalc
import com.zhile.jizhang.data.fmtMoney
import com.zhile.jizhang.ui.theme.AppCard
import com.zhile.jizhang.ui.theme.BizChip
import com.zhile.jizhang.ui.theme.FundChip
import com.zhile.jizhang.ui.theme.Green
import com.zhile.jizhang.ui.theme.Red
import com.zhile.jizhang.ui.theme.TextPrimary
import com.zhile.jizhang.ui.theme.TextSecondary
import com.zhile.jizhang.ui.theme.TextTertiary

/** 置顶 / 上移 / 下移 / 置底 菜单项（项目、订单排序共用） */
@Composable
fun SortMenuItems(index: Int, last: Int, onMove: (Int) -> Unit) {
    val canUp = index > 0
    val canDown = index < last
    DropdownMenuItem(
        text = { Text("置顶", color = if (canUp) TextPrimary else TextTertiary, fontSize = 14.sp) },
        onClick = { if (canUp) onMove(0) },
        enabled = canUp,
    )
    DropdownMenuItem(
        text = { Text("上移", color = if (canUp) TextPrimary else TextTertiary, fontSize = 14.sp) },
        onClick = { if (canUp) onMove(index - 1) },
        enabled = canUp,
    )
    DropdownMenuItem(
        text = { Text("下移", color = if (canDown) TextPrimary else TextTertiary, fontSize = 14.sp) },
        onClick = { if (canDown) onMove(index + 1) },
        enabled = canDown,
    )
    DropdownMenuItem(
        text = { Text("置底", color = if (canDown) TextPrimary else TextTertiary, fontSize = 14.sp) },
        onClick = { if (canDown) onMove(last) },
        enabled = canDown,
    )
}

/** 小指标：标签 + 数值 */
@Composable
fun MiniMetric(label: String, value: String, valueColor: Color = TextPrimary) {
    Column {
        Text(label, color = TextSecondary, fontSize = 11.5.sp)
        Spacer(Modifier.height(2.dp))
        Text(value, color = valueColor, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** 订单摘要卡片（首页 / 订单列表 / 项目详情共用） */
@Composable
fun OrderSummaryCard(
    order: Order,
    calc: OrderCalc,
    projectName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showProject: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
) {
    AppCard(modifier = modifier, padding = 14.dp, onClick = onClick) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                if (showProject) {
                    Text(
                        projectName,
                        color = TextTertiary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                }
                Text(
                    order.name.ifBlank { "未命名订单" },
                    color = TextPrimary,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (trailing != null) trailing()
        }
        Row(
            Modifier.padding(top = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BizChip(order.bizStatus)
            FundChip(calc.fund.status)
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text("合同金额", color = TextSecondary, fontSize = 11.5.sp)
                Text(
                    fmtMoney(order.contractCents),
                    color = TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                when {
                    order.bizStatus == Biz.CANCELLED -> {
                        Text("已取消订单", color = Red, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Text("不计入利润", color = TextTertiary, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
                    }
                    calc.countedSettled -> {
                        Text("已结清利润", color = TextSecondary, fontSize = 11.5.sp)
                        Text(
                            fmtMoney(calc.settledProfitCents),
                            color = if (calc.settledProfitCents >= 0) Green else Red,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    else -> {
                        Text("预计利润", color = TextSecondary, fontSize = 11.5.sp)
                        Text(
                            fmtMoney(calc.estimatedProfitCents),
                            color = if (calc.estimatedProfitCents >= 0) TextPrimary else Red,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}
