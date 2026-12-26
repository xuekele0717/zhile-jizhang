package com.zhile.jizhang.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.zhile.jizhang.data.Biz
import com.zhile.jizhang.data.CommissionStatus
import com.zhile.jizhang.data.FundStatus
import com.zhile.jizhang.data.dateToMillis
import com.zhile.jizhang.data.millisToDate
import com.zhile.jizhang.data.today

// ---------- 主题配色：多套浅色主题 + 深色模式，切换后全部界面即时生效 ----------
data class ZhilePalette(
    val key: String,
    val name: String,
    val isDark: Boolean,
    val bgTop: Color,
    val bg: Color,
    val cardBg: Color,
    val primary: Color,
    val primaryDark: Color,
    val primarySoft: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val dividerLine: Color,
    val softBg: Color,
    val green: Color,
    val greenSoft: Color,
    val red: Color,
    val redSoft: Color,
    val amber: Color,
    val amberSoft: Color,
    val onPrimary: Color = Color.White,
)

// Mercury 金融工具风格配色：靛蓝主色 + 深藏青主卡 + 干净分组，浅色与深色即时切换
val THEMES: List<ZhilePalette> = listOf(
    ZhilePalette(
        key = "light", name = "浅色", isDark = false,
        bgTop = Color(0xFFF7F8FB), bg = Color(0xFFF7F8FB), cardBg = Color(0xFFFFFFFF),
        primary = Color(0xFF4F46E5), primaryDark = Color(0xFF4338CA), primarySoft = Color(0xFFE8E7FB),
        textPrimary = Color(0xFF191927), textSecondary = Color(0xFF6E6D85), textTertiary = Color(0xFF85839A),
        dividerLine = Color(0xFFEBEAF3), softBg = Color(0xFFF1F1F8),
        green = Color(0xFF147A52), greenSoft = Color(0xFFE2F4EB),
        red = Color(0xFFC33D4B), redSoft = Color(0xFFFCE8EA),
        amber = Color(0xFF94600D), amberSoft = Color(0xFFFAF0D8),
    ),
    ZhilePalette(
        key = "dark", name = "深色", isDark = true,
        bgTop = Color(0xFF0D0D13), bg = Color(0xFF0D0D13), cardBg = Color(0xFF171720),
        primary = Color(0xFF9EA6FF), primaryDark = Color(0xFFB9BFFF), primarySoft = Color(0xFF292A47),
        textPrimary = Color(0xFFF2F1F8), textSecondary = Color(0xFFA09EB5), textTertiary = Color(0xFF807E95),
        dividerLine = Color(0xFF252532), softBg = Color(0xFF20202C),
        green = Color(0xFF4ADE9C), greenSoft = Color(0xFF173327),
        red = Color(0xFFFF8B94), redSoft = Color(0xFF3A2024),
        amber = Color(0xFFF2C15C), amberSoft = Color(0xFF382D17),
    ),
)

private var paletteState by mutableStateOf(THEMES[0])

val BgTop: Color get() = paletteState.bgTop
val Bg: Color get() = paletteState.bg
val CardBg: Color get() = paletteState.cardBg
val Primary: Color get() = paletteState.primary
val PrimaryDark: Color get() = paletteState.primaryDark
val PrimarySoft: Color get() = paletteState.primarySoft
val TextPrimary: Color get() = paletteState.textPrimary
val TextSecondary: Color get() = paletteState.textSecondary
val TextTertiary: Color get() = paletteState.textTertiary
val DividerLine: Color get() = paletteState.dividerLine
val SoftBg: Color get() = paletteState.softBg
val Green: Color get() = paletteState.green
val GreenSoft: Color get() = paletteState.greenSoft
val Red: Color get() = paletteState.red
val RedSoft: Color get() = paletteState.redSoft
val Amber: Color get() = paletteState.amber
val AmberSoft: Color get() = paletteState.amberSoft
val OnPrimaryColor: Color get() = paletteState.onPrimary
/** Mercury 店铺/分组浅紫灰底（浅色微紫灰，深色略亮于页面底） */
val ListTintBg: Color get() = if (paletteState.isDark) Color(0xFF1A1A25) else Color(0xFFEEEDF6)

/** 全局主题仓库：当前主题、切换与持久化 */
object ZhileThemeStore {
    private const val PREFS = "zhile_theme"
    private const val KEY = "theme_key"

    fun current(): ZhilePalette = paletteState

    fun setTheme(context: android.content.Context, key: String) {
        paletteState = THEMES.firstOrNull { it.key == key } ?: THEMES[0]
        context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
            .edit().putString(KEY, paletteState.key).apply()
    }

    fun init(context: android.content.Context) {
        val saved = context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
            .getString(KEY, THEMES[0].key)
        val legacyDark = saved == "night"
        paletteState = THEMES.firstOrNull { it.key == saved } ?: if (legacyDark) THEMES[1] else THEMES[0]
    }
}

@Composable
fun ZhileTheme(content: @Composable () -> Unit) {
    val scheme = if (paletteState.isDark) {
        darkColorScheme(
            primary = Primary,
            onPrimary = OnPrimaryColor,
            primaryContainer = PrimarySoft,
            onPrimaryContainer = TextPrimary,
            secondary = Primary,
            onSecondary = OnPrimaryColor,
            background = Bg,
            onBackground = TextPrimary,
            surface = CardBg,
            onSurface = TextPrimary,
            surfaceVariant = SoftBg,
            onSurfaceVariant = TextSecondary,
            surfaceTint = Color.Transparent,
            surfaceContainer = CardBg,
            surfaceContainerHigh = CardBg,
            surfaceContainerHighest = SoftBg,
            surfaceContainerLow = SoftBg,
            surfaceContainerLowest = Bg,
            surfaceBright = CardBg,
            surfaceDim = Bg,
            outline = DividerLine,
            outlineVariant = DividerLine,
            error = Red,
            onError = OnPrimaryColor,
        )
    } else {
        lightColorScheme(
            primary = Primary,
            onPrimary = OnPrimaryColor,
            primaryContainer = PrimarySoft,
            onPrimaryContainer = TextPrimary,
            secondary = Primary,
            onSecondary = OnPrimaryColor,
            background = Bg,
            onBackground = TextPrimary,
            surface = CardBg,
            onSurface = TextPrimary,
            surfaceVariant = SoftBg,
            onSurfaceVariant = TextSecondary,
            surfaceTint = Color.Transparent,
            surfaceContainer = CardBg,
            surfaceContainerHigh = CardBg,
            surfaceContainerHighest = SoftBg,
            surfaceContainerLow = CardBg,
            surfaceContainerLowest = Bg,
            surfaceBright = CardBg,
            surfaceDim = Bg,
            outline = DividerLine,
            outlineVariant = DividerLine,
            error = Red,
            onError = OnPrimaryColor,
        )
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

// ---------- 基础组件 ----------

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    padding: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CardBg)
            .border(1.dp, DividerLine, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(padding),
        content = content,
    )
}

@Composable
fun PageHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack, modifier = Modifier.size(38.dp)) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回", tint = TextPrimary, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(2.dp))
        } else {
            Spacer(Modifier.width(2.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = TextPrimary,
                fontSize = if (onBack != null) 19.sp else 24.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, color = TextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = actions,
        )
    }
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 18.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, color = TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        if (action != null) action()
    }
}

@Composable
fun LinkText(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = Primary, fontSize: Float = 13f) {
    Text(
        text,
        color = color,
        fontSize = fontSize.sp,
        fontWeight = FontWeight.Medium,
        modifier = modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 4.dp),
    )
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    compact: Boolean = false,
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(if (compact) 38.dp else 48.dp),
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = if (compact) 14.dp else 18.dp, vertical = 0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Primary,
            contentColor = Color.White,
            disabledContainerColor = Primary.copy(alpha = 0.4f),
            disabledContentColor = Color.White,
        ),
    ) {
        Text(text, fontSize = if (compact) 13.sp else 15.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    compact: Boolean = false,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(if (compact) 38.dp else 48.dp),
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, DividerLine),
        contentPadding = PaddingValues(horizontal = if (compact) 12.dp else 16.dp, vertical = 0.dp),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = CardBg, contentColor = TextPrimary, disabledContentColor = TextTertiary),
    ) {
        Text(text, fontSize = if (compact) 13.sp else 14.5.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
fun DangerButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = true,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(if (compact) 36.dp else 46.dp),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, Red.copy(alpha = 0.35f)),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = CardBg, contentColor = Red),
    ) {
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
fun ZhileField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    trailing: String? = null,
    enabled: Boolean = true,
    supporting: String? = null,
    minLines: Int = 1,
) {
    Column(modifier) {
        if (label.isNotBlank()) {
            Text(label, color = TextSecondary, fontSize = 12.5.sp, modifier = Modifier.padding(start = 2.dp, bottom = 5.dp))
        }
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
            singleLine = singleLine,
            minLines = minLines,
            placeholder = if (placeholder.isNotBlank()) ({ Text(placeholder, color = TextTertiary, fontSize = 14.5.sp) }) else null,
            textStyle = TextStyle(fontSize = 15.sp, color = TextPrimary),
            shape = RoundedCornerShape(12.dp),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            trailingIcon = trailing?.let {
                { Text(it, color = TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(end = 12.dp)) }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Primary,
                unfocusedBorderColor = DividerLine,
                disabledBorderColor = DividerLine,
                focusedContainerColor = CardBg,
                unfocusedContainerColor = CardBg,
                disabledContainerColor = SoftBg,
                cursorColor = Primary,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
                disabledTextColor = TextSecondary,
            ),
            supportingText = supporting?.let { { Text(it, color = TextTertiary, fontSize = 11.5.sp) } },
        )
    }
}

@Composable
fun Segmented(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SoftBg)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEachIndexed { i, label ->
            val sel = i == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (sel) CardBg else Color.Transparent)
                    .clickable(enabled = enabled) { onSelect(i) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = if (sel) Primary else TextSecondary,
                    fontSize = 13.sp,
                    fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun StatusChip(text: String, fg: Color, bg: Color) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = fg, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
fun BizChip(status: String) {
    val (fg, bg) = when (status) {
        Biz.COMPLETED -> Green to GreenSoft
        Biz.CANCELLED -> Red to RedSoft
        Biz.DELIVERED -> Primary to PrimarySoft
        Biz.TO_DELIVER -> Amber to AmberSoft
        else -> TextSecondary to SoftBg
    }
    StatusChip(Biz.label(status), fg, bg)
}

@Composable
fun FundChip(status: String) {
    val (fg, bg) = when (status) {
        FundStatus.SETTLED -> Green to GreenSoft
        FundStatus.PARTIAL -> Primary to PrimarySoft
        FundStatus.PLATFORM_PENDING -> Amber to AmberSoft
        FundStatus.REFUNDED -> Red to RedSoft
        else -> TextSecondary to SoftBg
    }
    StatusChip(FundStatus.label(status), fg, bg)
}

@Composable
fun CommissionChip(status: String) {
    val (fg, bg) = when (status) {
        CommissionStatus.PAID -> Green to GreenSoft
        CommissionStatus.PARTIAL -> Primary to PrimarySoft
        CommissionStatus.UNPAID -> Amber to AmberSoft
        else -> TextSecondary to SoftBg
    }
    StatusChip(CommissionStatus.label(status), fg, bg)
}

@Composable
fun InfoRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = TextPrimary,
    bold: Boolean = false,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = TextSecondary, fontSize = 13.5.sp)
        Spacer(Modifier.weight(1f))
        Text(value, color = valueColor, fontSize = 14.sp, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
fun SmallStatTile(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = TextPrimary,
    hint: String? = null,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(CardBg)
            .border(1.dp, DividerLine, RoundedCornerShape(14.dp))
            .padding(horizontal = 13.dp, vertical = 11.dp),
    ) {
        Text(title, color = TextSecondary, fontSize = 12.sp, maxLines = 1)
        Spacer(Modifier.height(3.dp))
        Text(value, color = valueColor, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (!hint.isNullOrBlank()) {
            Text(hint, color = TextTertiary, fontSize = 10.5.sp, modifier = Modifier.padding(top = 2.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(PrimarySoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = Primary, modifier = Modifier.size(30.dp))
        }
        Text(title, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 14.dp))
        Text(subtitle, color = TextSecondary, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
        if (actionText != null && onAction != null) {
            PrimaryButton(actionText, onAction, Modifier.padding(top = 18.dp), compact = true)
        }
    }
}

@Composable
fun AppDialog(
    title: String,
    onDismiss: () -> Unit,
    confirmText: String = "保存",
    onConfirm: () -> Unit,
    confirmEnabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 32.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = CardBg,
                tonalElevation = 0.dp,
                shadowElevation = 12.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(20.dp)) {
                    Text(title, color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(14.dp))
                    Column(
                        modifier = Modifier
                            .heightIn(max = 440.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        content = content,
                    )
                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SecondaryButton("取消", onDismiss, Modifier.weight(1f))
                        PrimaryButton(confirmText, onConfirm, Modifier.weight(1f), enabled = confirmEnabled)
                    }
                }
            }
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    confirmText: String = "删除",
    danger: Boolean = true,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardBg,
        shape = RoundedCornerShape(20.dp),
        title = { Text(title, color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold) },
        text = { Text(message, color = TextSecondary, fontSize = 13.5.sp, lineHeight = 20.sp) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirmText, color = if (danger) Red else Primary, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = TextSecondary) }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZhileDateField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "请选择日期",
) {
    var open by remember { mutableStateOf(false) }
    Column(modifier) {
        if (label.isNotBlank()) {
            Text(label, color = TextSecondary, fontSize = 12.5.sp, modifier = Modifier.padding(start = 2.dp, bottom = 5.dp))
        }
        Row(
            Modifier
                .fillMaxWidth()
                .height(54.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, DividerLine, RoundedCornerShape(12.dp))
                .background(CardBg)
                .clickable { open = true }
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (value.isBlank()) placeholder else value,
                color = if (value.isBlank()) TextTertiary else TextPrimary,
                fontSize = 15.sp,
                modifier = Modifier.weight(1f),
            )
            Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(19.dp))
        }
    }
    if (open) {
        val initial = dateToMillis(value) ?: dateToMillis(today())
        val state = rememberDatePickerState(initialSelectedDateMillis = initial)
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onChange(millisToDate(it)) }
                    open = false
                }) { Text("确定", color = Primary, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { open = false }) { Text("取消", color = TextSecondary) }
            },
        ) {
            DatePicker(
                state = state,
                showModeToggle = false,
                colors = DatePickerDefaults.colors(
                    containerColor = CardBg,
                    selectedDayContainerColor = Primary,
                    selectedDayContentColor = Color.White,
                    todayDateBorderColor = Primary,
                    todayContentColor = Primary,
                ),
            )
        }
    }
}

@Composable
fun ZhileDropdown(
    label: String,
    value: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "请选择",
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        Column {
            if (label.isNotBlank()) {
                Text(label, color = TextSecondary, fontSize = 12.5.sp, modifier = Modifier.padding(start = 2.dp, bottom = 5.dp))
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, DividerLine, RoundedCornerShape(12.dp))
                    .background(CardBg)
                    .clickable { open = true }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (value.isBlank()) placeholder else value,
                    color = if (value.isBlank()) TextTertiary else TextPrimary,
                    fontSize = 15.sp,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(Icons.Outlined.ExpandMore, contentDescription = null, tint = TextSecondary)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = CardBg) {
            if (options.isEmpty()) {
                DropdownMenuItem(
                    text = { Text("暂无可选项", color = TextSecondary, fontSize = 14.sp) },
                    onClick = { open = false },
                )
            }
            options.forEach { (id, text) ->
                DropdownMenuItem(
                    text = { Text(text, color = TextPrimary, fontSize = 14.5.sp) },
                    onClick = {
                        open = false
                        onSelect(id)
                    },
                )
            }
        }
    }
}

@Composable
fun ZhileBottomBar(current: Int, onSelect: (Int) -> Unit, badgeOnSettings: Boolean = false) {
    val items = listOf(
        Triple("首页", Icons.Outlined.Home, 0),
        Triple("项目", Icons.Outlined.WorkOutline, 1),
        Triple("订单", Icons.Outlined.ReceiptLong, 2),
        Triple("账号", Icons.Outlined.ManageAccounts, 3),
        Triple("我的", Icons.Outlined.Person, 4),
    )
    Column(
        Modifier
            .fillMaxWidth()
            .background(CardBg),
    ) {
        HorizontalDivider(thickness = 0.7.dp, color = DividerLine)
        Row(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(58.dp)
                .padding(horizontal = 4.dp),
        ) {
            items.forEach { (label, icon, index) ->
                val sel = current == index
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { onSelect(index) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        Modifier
                            .width(48.dp)
                            .height(30.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (sel) PrimarySoft else Color.Transparent),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            icon,
                            contentDescription = label,
                            tint = if (sel) Primary else TextTertiary,
                            modifier = Modifier.size(22.dp),
                        )
                        if (index == 4 && badgeOnSettings && !sel) {
                            Box(
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 4.dp, y = (-2).dp)
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(Red),
                            )
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        label,
                        color = if (sel) Primary else TextTertiary,
                        fontSize = 10.5.sp,
                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}

/** 页面内容标准水平边距 */
val ScreenPadding = PaddingValues(horizontal = 16.dp)
