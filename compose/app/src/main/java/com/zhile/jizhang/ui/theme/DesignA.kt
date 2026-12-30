package com.zhile.jizhang.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.remember
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max
import kotlin.math.min

/**
 * 方案 A 共享视觉组件库（Mercury 金融风格 + 方案 A 排布）。
 * 所有颜色均走 ZhileThemeStore 当前调色板，深浅色模式自动适配。
 */

val HeroCardShape = RoundedCornerShape(18.dp)
val CardRadius = RoundedCornerShape(16.dp)

fun profitInk(cents: Long): Color = when {
    cents > 0L -> Green
    cents < 0L -> Red
    else -> TextPrimary
}

/** 深藏青金融主卡容器（浅色深色模式均保持深藏青，深色系下加极淡描边） */
@Composable
fun DarkHeroCard(
    modifier: Modifier = Modifier,
    paddingH: Dp = 18.dp,
    paddingV: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val dark = ZhileThemeStore.current().isDark
    val shape = HeroCardShape
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xFF181B28), Color(0xFF252C40))))
            .then(if (dark) Modifier.border(1.dp, Color.White.copy(alpha = 0.08f), shape) else Modifier)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = paddingH, vertical = paddingV),
        content = content,
    )
}

/**
 * 收益折线 + 渐变面积 + 末端圆点（用于深色主卡右侧），数据真实来自各月经营净利。
 * valuesCents: 从左到右的各月净利（单位：分），最后一个通常是本月。
 */
@Composable
fun RevenueSparkline(
    valuesCents: List<Long>,
    modifier: Modifier = Modifier,
    isPositiveOverall: Boolean = true,
) {
    val lineColor = if (isPositiveOverall) Color(0xFFA5B4FC) else Color(0xFFFF8B94)
    val dotColor = lineColor
    Canvas(modifier) {
        if (valuesCents.isEmpty()) return@Canvas
        val w = size.width
        val h = size.height
        val padTop = 8.dp.toPx()
        val padBottom = 8.dp.toPx()
        val usableH = (h - padTop - padBottom).coerceAtLeast(1f)
        val minV = min(0L, valuesCents.minOrNull() ?: 0L).toFloat()
        val maxV = max(0L, valuesCents.maxOrNull() ?: 0L).toFloat()
        val span = (maxV - minV).takeIf { it > 0f } ?: 1f
        fun yOf(v: Long): Float = padTop + ((maxV - v.toFloat()) / span) * usableH
        val count = valuesCents.size
        val xs = FloatArray(count) { i -> if (count == 1) w * 0.5f else i * (w / (count - 1)) }

        // 零轴基准线（若有负值，画一条淡虚线感的实线）
        if (minV < 0f) {
            val y0 = yOf(0L)
            drawLine(
                color = Color.White.copy(alpha = 0.16f),
                start = Offset(0f, y0),
                end = Offset(w, y0),
                strokeWidth = 1.dp.toPx(),
            )
        }

        val linePath = Path()
        valuesCents.forEachIndexed { i, v ->
            val x = xs[i]
            val y = yOf(v)
            if (i == 0) linePath.moveTo(x, y) else linePath.lineTo(x, y)
        }
        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(xs.last(), h - padBottom)
            lineTo(xs.first(), h - padBottom)
            close()
        }
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.28f), Color.Transparent),
                startY = padTop,
                endY = h - padBottom,
            ),
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
        )
        val lastX = xs.last()
        val lastY = yOf(valuesCents.last())
        drawCircle(color = dotColor.copy(alpha = 0.25f), radius = 7.dp.toPx(), center = Offset(lastX - 1.dp.toPx(), lastY))
        drawCircle(color = dotColor, radius = 3.6.dp.toPx(), center = Offset(lastX - 1.dp.toPx(), lastY))
    }
}

enum class TodoTone { Amber, Blue, Lavender }

/** 方案 A 待办胶囊（浅琥珀 / 浅蓝 / 浅紫） */
@Composable
fun TodoChip(
    text: String,
    tone: TodoTone = TodoTone.Amber,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val dark = ZhileThemeStore.current().isDark
    val bg: Color
    val fg: Color
    when (tone) {
        TodoTone.Amber -> {
            bg = if (dark) Color(0xFF3A2D16) else Color(0xFFFBF0D9)
            fg = if (dark) Color(0xFFF2C15C) else Color(0xFF94600D)
        }
        TodoTone.Blue -> {
            bg = if (dark) Color(0xFF1F2D44) else Color(0xFFE7F0FF)
            fg = if (dark) Color(0xFF8AB8FF) else Color(0xFF2B6CB0)
        }
        TodoTone.Lavender -> {
            bg = PrimarySoft
            fg = Primary
        }
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = fg, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

/** 方案 A 模块标题：浅紫小图标方块 + 粗体标题 + 右侧操作 */
@Composable
fun SectionHeaderA(
    icon: ImageVector,
    title: String,
    action: String? = "查看全部",
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(PrimarySoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = Primary, modifier = Modifier.size(13.dp))
        }
        Spacer(Modifier.width(8.dp))
        Text(title, color = TextPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (action != null && onAction != null) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(action, color = TextSecondary, fontSize = 12.5.sp)
                Icon(
                    Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

/** 方案 A 通用卡片容器（浅色白卡，深色带极淡描边） */
@Composable
fun CardA(
    modifier: Modifier = Modifier,
    padding: Dp = 0.dp,
    backgroundColor: Color = CardBg,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val dark = ZhileThemeStore.current().isDark
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(CardRadius)
            .background(backgroundColor)
            .then(if (dark) Modifier.border(0.8.dp, DividerLine, CardRadius) else Modifier)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(padding),
        content = content,
    )
}

/**
 * 方案 A 顶部两格收支汇总卡 + 占比细条 + 待办胶囊行
 */
@Composable
fun FinanceSplitCard(
    incomeLabel: String,
    incomeText: String,
    expenseLabel: String,
    expenseText: String,
    barRatio: Float?,
    barLeftText: String,
    barRightText: String,
    onIncomeClick: (() -> Unit)? = null,
    onExpenseClick: (() -> Unit)? = null,
    footerStats: List<Pair<String, String>> = emptyList(),
    chips: @Composable RowScope.() -> Unit = {},
    modifier: Modifier = Modifier,
) {
    CardA(modifier = modifier.padding(horizontal = 16.dp), padding = 14.dp) {
        Row(Modifier.fillMaxWidth()) {
            Column(
                Modifier
                    .weight(1f)
                    .then(if (onIncomeClick != null) Modifier.clickable(onClick = onIncomeClick) else Modifier),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(Green))
                    Spacer(Modifier.width(5.dp))
                    Text(incomeLabel, color = TextSecondary, fontSize = 12.sp, maxLines = 1)
                }
                Text(
                    incomeText, color = TextPrimary, fontSize = 21.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp),
                )
            }
            Box(Modifier.width(0.8.dp).height(46.dp).background(DividerLine).align(Alignment.CenterVertically))
            Column(
                Modifier
                    .weight(1f)
                    .padding(start = 16.dp)
                    .then(if (onExpenseClick != null) Modifier.clickable(onClick = onExpenseClick) else Modifier),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(TextTertiary))
                    Spacer(Modifier.width(5.dp))
                    Text(expenseLabel, color = TextSecondary, fontSize = 12.sp, maxLines = 1)
                }
                Text(
                    expenseText, color = TextPrimary, fontSize = 21.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
        if (barRatio != null) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(SoftBg),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(barRatio.coerceIn(0.02f, 1f))
                        .fillMaxHeight()
                        .background(TextSecondary.copy(alpha = 0.55f)),
                )
            }
            if (footerStats.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                    footerStats.forEachIndexed { idx, (label, value) ->
                        Column(
                            Modifier.weight(1f),
                            horizontalAlignment = Alignment.Start,
                        ) {
                            Text(label, color = TextSecondary, fontSize = 11.sp, maxLines = 1)
                            Text(
                                value, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp),
                            )
                        }
                    }
                }
            } else {
                Row(
                    Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(barLeftText, color = TextSecondary, fontSize = 11.sp, maxLines = 1)
                    Text(barRightText, color = TextSecondary, fontSize = 11.sp, maxLines = 1)
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = if (barRatio != null) 11.dp else 0.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            chips()
        }
    }
}

/** 方案 A 店铺/账号/项目两行式：单行缩略图 + 标题与右侧标签 + 利润值，副行统计与回款率 */
@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun EntityRowA(
    shortLabel: String,
    title: String,
    tag: String?,
    valueText: String,
    valueColor: Color,
    metaLeft: String,
    metaRight: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showDivider: Boolean = false,
    avatarText: String = "",
    avatarBgHex: String = "",
    avatarImageB64: String = "",
    onLongClick: (() -> Unit)? = null,
) {
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .then(
                    if (onLongClick != null) {
                        Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
                    } else {
                        Modifier.clickable(onClick = onClick)
                    }
                )
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val avBmp = remember(avatarImageB64) { decodeAvatarBitmap(avatarImageB64) }
            val avBg = remember(avatarBgHex) {
                if (avatarBgHex.isBlank()) null else try { Color(android.graphics.Color.parseColor(avatarBgHex)) } catch (e: Exception) { null }
            }
            if (avBmp != null) {
                Image(
                    bitmap = avBmp,
                    contentDescription = title,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(11.dp)),
                    contentScale = ContentScale.Crop,
                )
            } else {
                val label = avatarText.trim().ifEmpty { shortLabel.take(2) }.take(3)
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(avBg ?: PrimarySoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        color = if (avBg != null) Color.White else Primary,
                        fontSize = if (label.length >= 3) 10.sp else 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        title,
                        color = TextPrimary,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (!tag.isNullOrBlank()) {
                        Spacer(Modifier.width(6.dp))
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(SoftBg)
                                .padding(horizontal = 4.dp, vertical = 1.dp),
                        ) {
                            Text(tag, color = TextSecondary, fontSize = 10.sp, maxLines = 1)
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(valueText, color = valueColor, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    Icon(
                        Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = TextTertiary,
                        modifier = Modifier.size(17.dp),
                    )
                }
                Spacer(Modifier.height(5.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        metaLeft,
                        color = TextSecondary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (!metaRight.isNullOrBlank()) {
                        Spacer(Modifier.width(6.dp))
                        Spacer(Modifier.weight(1f))
                        Text(metaRight, color = TextSecondary, fontSize = 11.5.sp, maxLines = 1)
                    }
                }
            }
        }
        if (showDivider) {
            Box(Modifier.fillMaxWidth().padding(start = 65.dp).height(0.7.dp).background(DividerLine))
        }
    }
}

/** 方案 A 状态胶囊（小尺寸圆角胶囊） */
@Composable
fun StatusPillA(text: String, fg: Color, bg: Color) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = fg, fontSize = 10.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
    }
}

/**
 * 方案 A 左文右数订单卡：左栏品名+状态胶囊 / 编号·日期 / 合同成本佣金，右栏利润大数 + 结佣/详情。
 */
@Composable
fun OrderCardA(
    title: String,
    statusText: String,
    statusFg: Color,
    statusBg: Color,
    subLine: String,
    costLine: String,
    profitLabel: String,
    profitText: String,
    profitColor: Color,
    actionText: String?,
    actionFilled: Boolean = false,
    onActionClick: (() -> Unit)? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    menu: (@Composable BoxScope.() -> Unit)? = null,
) {
    CardA(modifier = modifier, onClick = onClick) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        title,
                        color = TextPrimary,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(6.dp))
                    StatusPillA(statusText, statusFg, statusBg)
                    if (menu != null) {
                        Spacer(Modifier.width(2.dp))
                        Box { menu() }
                    }
                }
                Text(
                    subLine,
                    color = TextSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp),
                )
                Text(
                    costLine,
                    color = TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(
                Modifier.widthIn(min = 76.dp),
                horizontalAlignment = Alignment.End,
            ) {
                Text(profitLabel, color = TextSecondary, fontSize = 10.5.sp, maxLines = 1)
                Text(
                    profitText,
                    color = profitColor,
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(top = 2.dp),
                )
                if (actionText != null) {
                    Spacer(Modifier.height(6.dp))
                    if (onActionClick != null) {
                        val shape = RoundedCornerShape(50)
                        Box(
                            Modifier
                                .height(27.dp)
                                .clip(shape)
                                .then(
                                    if (actionFilled) Modifier.background(Primary)
                                    else Modifier.border(1.dp, Primary.copy(alpha = 0.55f), shape)
                                )
                                .clickable(onClick = onActionClick)
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                actionText,
                                color = if (actionFilled) (if (ZhileThemeStore.current().isDark) Color(0xFF191927) else Color.White) else Primary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    } else {
                        Text(actionText, color = TextSecondary, fontSize = 11.5.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}

/** 把订单编号里的日期段去掉，提取简短展示编号或品类（用于副行紧凑展示） */
fun shortOrderCode(raw: String): String {
    if (raw.isBlank()) return ""
    // ZLNN-P1-2026.12.24机械设计 -> P1 · 机械设计
    val m = Regex("""ZLNN-(P\d+)-(\d{4})\.(\d{2})\.(\d{2})(.*)""").find(raw)
    if (m != null) {
        val g = m.groupValues
        val cat = g.getOrElse(5) { "" }.removePrefix("-").trim()
        return listOfNotNull(g[1], "${g[3]}-${g[4]}", cat.takeIf { it.isNotBlank() }).joinToString(" · ")
    }
    return raw
}

/** 详情页通用深色主卡：标题 + 大金额 + 说明/徽章 + 下方 2~4 格白字指标 */
@Composable
fun MetricHeroCard(
    title: String,
    amountText: String,
    subtitle: String?,
    stats: List<Triple<String, String, Color>>,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    DarkHeroCard(modifier = modifier.padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Text(
                    amountText,
                    color = Color.White,
                    fontSize = 30.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 8.dp),
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        subtitle,
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
            if (trailing != null) {
                Spacer(Modifier.width(10.dp))
                trailing()
            }
        }
        if (stats.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth()) {
                stats.forEachIndexed { i, (label, value, color) ->
                    if (i > 0) {
                        Box(
                            Modifier
                                .width(0.7.dp)
                                .height(34.dp)
                                .background(Color.White.copy(alpha = 0.12f))
                                .align(Alignment.CenterVertically),
                        )
                    }
                    Column(
                        Modifier
                            .weight(1f)
                            .padding(start = if (i > 0) 12.dp else 0.dp),
                    ) {
                        Text(label, color = Color.White.copy(alpha = 0.68f), fontSize = 11.sp, maxLines = 1)
                        Text(
                            value, color = color, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
        }
    }
}
