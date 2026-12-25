package com.zhile.jizhang.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhile.jizhang.data.ImportPlan
import com.zhile.jizhang.data.LedgerStore
import com.zhile.jizhang.data.UpdateCenter
import com.zhile.jizhang.data.Updater
import com.zhile.jizhang.data.fmtRate
import com.zhile.jizhang.data.rateEditText
import com.zhile.jizhang.data.today
import com.zhile.jizhang.ui.theme.AppCard
import com.zhile.jizhang.ui.theme.AppDialog
import com.zhile.jizhang.ui.theme.ConfirmDialog
import com.zhile.jizhang.ui.theme.DividerLine
import com.zhile.jizhang.ui.theme.LinkText
import com.zhile.jizhang.ui.theme.PageHeader
import com.zhile.jizhang.ui.theme.Primary
import com.zhile.jizhang.ui.theme.PrimaryButton
import com.zhile.jizhang.ui.theme.PrimarySoft
import com.zhile.jizhang.ui.theme.Red
import com.zhile.jizhang.ui.theme.SectionHeader
import com.zhile.jizhang.ui.theme.SecondaryButton
import com.zhile.jizhang.ui.theme.TextPrimary
import com.zhile.jizhang.ui.theme.TextSecondary
import com.zhile.jizhang.ui.theme.TextTertiary
import com.zhile.jizhang.ui.theme.THEMES
import com.zhile.jizhang.ui.theme.ZhileField
import com.zhile.jizhang.ui.theme.ZhilePalette
import com.zhile.jizhang.ui.theme.ZhileThemeStore

/**
 * 设置：默认佣金比例、账本导出 / 导入 / 清空、检查更新与版本信息。
 */
@Composable
fun SettingsScreen() {
    val ctx = LocalContext.current
    val latest = UpdateCenter.available
    var tip by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    var plan by remember { mutableStateOf<ImportPlan?>(null) }
    var showClear by remember { mutableStateOf(false) }
    var rateText by remember { mutableStateOf(rateEditText(LedgerStore.defaultCommissionRate)) }
    var rateTip by remember { mutableStateOf<String?>(null) }

    val versionName = remember { Updater.currentVersionName(ctx) }

    val createDoc = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            try {
                val json = LedgerStore.exportJson()
                ctx.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
                tip = "账本已导出：项目 ${LedgerStore.activeProjects().size} 个、订单 ${LedgerStore.activeOrders().size} 笔"
            } catch (e: Exception) {
                tip = "导出失败：${e.message ?: "无法写入文件"}"
            }
        }
    }

    val openDoc = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                val text = ctx.contentResolver.openInputStream(uri)
                    ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (text.isBlank()) {
                    tip = "这个文件是空的，没有可导入的内容"
                } else {
                    val p = LedgerStore.parseImport(text)
                    if (p.isEmpty) {
                        tip = "文件里没有可导入的项目、订单或流水"
                    } else {
                        plan = p
                    }
                }
            } catch (e: Exception) {
                tip = "无法解析这个文件：${e.message ?: "不是有效的账本 JSON"}"
            }
        }
    }

    fun checkUpdate() {
        if (checking) return
        checking = true
        Updater.check(ctx) { r ->
            checking = false
            UpdateCenter.update(r)
            tip = when (r) {
                is Updater.Result.UpToDate -> "已是最新版本（v${r.current}）"
                is Updater.Result.Available -> "发现新版本 v${r.latestName}，可下载安装"
                is Updater.Result.Failed -> "检查更新失败：${r.message}"
            }
        }
    }

    fun downloadUpdate(a: Updater.Result.Available) {
        tip = "正在测试下载线路，挑最快的一条…"
        Updater.download(ctx, a, "zhile-${a.latestName}.apk") { ok ->
            tip = if (ok) "已开始下载，完成后会自动打开安装界面" else "下载线路都连不上，请换个网络再试"
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 32.dp)
    ) {
        PageHeader(title = "设置", subtitle = "账本、更新与本地数据")
        Column(
            Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (tip != null) {
                AppCard(padding = 12.dp) {
                    Text(tip.orEmpty(), color = Primary, fontSize = 12.5.sp, lineHeight = 18.sp)
                }
            }

            SectionHeader("主题外观")
            AppCard(padding = 10.dp) {
                val curKey = ZhileThemeStore.current().key
                THEMES.forEach { t ->
                    ThemeOptionRow(
                        theme = t,
                        selected = curKey == t.key,
                        onClick = { ZhileThemeStore.setTheme(ctx, t.key) },
                    )
                }
                Text(
                    "选择后立即生效。深色模式在夜间使用更护眼。",
                    fontSize = 11.5.sp,
                    lineHeight = 17.sp,
                    color = TextTertiary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }

            SectionHeader("默认设置")
            AppCard(padding = 16.dp) {
                ZhileField(
                    value = rateText,
                    onValueChange = { rateText = it; rateTip = null },
                    label = "新建项目时的默认佣金比例（%）",
                    placeholder = "40",
                    keyboardType = KeyboardType.Decimal,
                    trailing = "%",
                    supporting = "目前默认 ${fmtRate(LedgerStore.defaultCommissionRate)}%；只带入之后新建的项目，不会改动已有项目和订单。",
                )
                if (rateTip != null) {
                    Text(rateTip.orEmpty(), color = Red, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    PrimaryButton(
                        text = "保存默认比例",
                        compact = true,
                        onClick = {
                            val r = rateText.trim().toDoubleOrNull()
                            if (r == null || r < 0.0 || r > 100.0) {
                                rateTip = "佣金比例需在 0–100 之间"
                            } else {
                                LedgerStore.updateDefaultCommissionRate(r)
                                rateText = rateEditText(r)
                                rateTip = null
                                tip = "新项目的默认佣金比例已保存为 ${fmtRate(r)}%"
                            }
                        },
                    )
                }
            }

            SectionHeader("账本数据")
            SettingActionRow(
                title = "导出账本",
                subtitle = "导出 JSON 备份，包含项目、订单、回款、成本、佣金与历史流水",
                actionText = "导出",
                onClick = { createDoc.launch("知乐记账-账本-${today()}.json") },
            )
            SettingActionRow(
                title = "导入账本",
                subtitle = "合并其他设备或备份文件里的数据，同一订单重复会跳过，不删除现有数据",
                actionText = "导入",
                onClick = { openDoc.launch(arrayOf("application/json", "text/*", "*/*")) },
            )
            SettingActionRow(
                title = "清空全部数据",
                subtitle = "清空本机的项目、订单、回款、成本、佣金与流水；建议先导出备份",
                actionText = "清空",
                danger = true,
                onClick = { showClear = true },
            )

            SectionHeader("关于与更新")
            if (latest != null) {
                AppCard(padding = 14.dp) {
                    Text(
                        "发现新版本 v${latest.latestName}",
                        color = TextPrimary,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "当前 v$versionName · 安装包约 ${"%.1f".format(latest.sizeMb)} MB",
                        color = TextTertiary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                    Text(
                        latest.notes,
                        color = TextSecondary,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SecondaryButton(
                            text = "稍后",
                            onClick = { UpdateCenter.update(Updater.Result.UpToDate(versionName)) },
                            modifier = Modifier.weight(1f),
                        )
                        PrimaryButton(
                            text = "下载并安装",
                            onClick = { downloadUpdate(latest) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            SettingActionRow(
                title = "检查更新",
                subtitle = if (latest != null) {
                    "当前 v$versionName，最新 v${latest.latestName}"
                } else {
                    "当前 v$versionName · 从 GitHub Release 检查新版本"
                },
                actionText = if (checking) "检查中…" else "检查",
                onClick = { if (!checking) checkUpdate() },
            )
            AppCard(padding = 14.dp) {
                Text("本地存储", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "所有账本数据只保存在这台手机的应用私有目录，不会自动上传到网络。卸载应用或清除应用数据会丢失账本，换机前请先导出备份。",
                    color = TextTertiary,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Text(
                "知乐记账 v$versionName",
                color = TextTertiary,
                fontSize = 11.5.sp,
                modifier = Modifier.padding(start = 2.dp, top = 6.dp),
            )
        }
    }

    val pending = plan
    if (pending != null) {
        val projectCount = LedgerStore.activeProjects().size
        val orderCount = LedgerStore.activeOrders().size
        AppDialog(
            title = "确认导入",
            onDismiss = { plan = null },
            confirmText = "合并导入",
            onConfirm = {
                LedgerStore.applyImport(pending)
                plan = null
                tip = "已导入：新增项目 ${pending.addProjects.count { it.deletedAt.isBlank() }} 个、订单 ${pending.addOrders.count { it.deletedAt.isBlank() }} 笔"
            },
            confirmEnabled = !pending.isEmpty,
        ) {
            Text(
                "解析到 ${pending.addProjects.size} 个项目、${pending.addOrders.size} 笔订单、${pending.addCosts.size} 条成本记录、${pending.addPayments.size} 条回款记录、${pending.addCommissions.size} 条佣金支付、${pending.addEntries.size} 条历史流水。",
                color = TextSecondary,
                fontSize = 13.sp,
                lineHeight = 19.sp,
            )
            if (pending.skippedOrders > 0) {
                Text(
                    "其中 ${pending.skippedOrders} 笔订单已存在（订单编号相同），会跳过不重复导入。",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            if (pending.skippedOther > 0) {
                Text(
                    "另有 ${pending.skippedOther} 条记录因缺少所属订单或项目被跳过。",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            Text(
                "导入会与现有账本合并（当前已有 $projectCount 个项目、$orderCount 笔订单）；同名项目会合并，不会删除现有数据。",
                color = TextTertiary,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(top = 10.dp),
            )
        }
    }

    if (showClear) {
        ConfirmDialog(
            title = "清空全部数据",
            message = "本机账本里的所有项目、订单、回款、成本、佣金与流水都会被清空，且无法撤销。建议先导出备份。确定清空吗？",
            confirmText = "确定清空",
            onDismiss = { showClear = false },
            onConfirm = {
                showClear = false
                LedgerStore.clearAll()
                tip = "已清空全部账本数据"
            },
        )
    }
}

@Composable
private fun SettingActionRow(
    title: String,
    subtitle: String,
    actionText: String,
    onClick: () -> Unit,
    danger: Boolean = false,
) {
    AppCard(padding = 14.dp, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = if (danger) Red else TextPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    subtitle,
                    color = TextTertiary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    modifier = Modifier.padding(top = 3.dp, end = 8.dp),
                )
            }
            LinkText(
                text = actionText,
                onClick = onClick,
                color = if (danger) Red else Primary,
            )
        }
    }
}

/** 主题选项行：用主题自己的背景 / 主色画小圆点预览，选中项高亮 */
@Composable
private fun ThemeOptionRow(
    theme: ZhilePalette,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) PrimarySoft else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(theme.bg)
                .border(1.dp, DividerLine, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(theme.primary)
            )
        }
        Column(
            Modifier
                .weight(1f)
                .padding(start = 10.dp)
        ) {
            Text(
                theme.name,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary,
            )
            Text(
                if (theme.isDark) "深色模式" else "浅色模式",
                fontSize = 11.sp,
                color = TextTertiary,
                modifier = Modifier.padding(top = 1.dp),
            )
        }
        if (selected) {
            Text(
                "使用中",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = Primary,
            )
        }
    }
}
