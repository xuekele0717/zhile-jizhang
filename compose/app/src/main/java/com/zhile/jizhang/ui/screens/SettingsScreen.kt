package com.zhile.jizhang.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import com.zhile.jizhang.ui.theme.AppDialog
import com.zhile.jizhang.ui.theme.Bg
import com.zhile.jizhang.ui.theme.CardA
import com.zhile.jizhang.ui.theme.ConfirmDialog
import com.zhile.jizhang.ui.theme.HyperDivider
import com.zhile.jizhang.ui.theme.PageHeader
import com.zhile.jizhang.ui.theme.Primary
import com.zhile.jizhang.ui.theme.PrimaryButton
import com.zhile.jizhang.ui.theme.PrimarySoft
import com.zhile.jizhang.ui.theme.Red
import com.zhile.jizhang.ui.theme.SecondaryButton
import com.zhile.jizhang.ui.theme.TextPrimary
import com.zhile.jizhang.ui.theme.TextSecondary
import com.zhile.jizhang.ui.theme.TextTertiary
import com.zhile.jizhang.ui.theme.THEMES
import com.zhile.jizhang.ui.theme.ZhileField
import com.zhile.jizhang.ui.theme.ZhileThemeStore

/**
 * 「我的」：外观、默认佣金比例、数据备份/恢复、导出、关于与更新。
 */
@Composable
fun SettingsScreen() {
    val ctx = LocalContext.current
    val latest = UpdateCenter.available
    var tip by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var downloadMsg by remember { mutableStateOf<String?>(null) }
    var plan by remember { mutableStateOf<ImportPlan?>(null) }
    var showClear by remember { mutableStateOf(false) }
    var showRepair by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    val orphan = LedgerStore.hasOrphanData()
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
        // 再次点击（上次失败或上一次下载没动静）时允许重新触发，避免卡死状态
        if (downloading) return
        downloading = true
        downloadMsg = "正在检测下载线路，请稍候…"
        Updater.download(
            ctx = ctx,
            avail = a,
            fileName = "zhile-${a.latestName}.apk",
            onStart = { ok ->
                downloading = false
                downloadMsg = if (ok) "已开始下载，完成后会自动打开安装界面；若没有弹出，请在通知栏查看进度"
                else "下载线路都连不上，请换个网络后重试"
                tip = downloadMsg
            },
            onFail = { msg ->
                downloading = false
                downloadMsg = msg
                tip = msg
            },
        )
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Bg)
            .verticalScroll(rememberScrollState()),
    ) {
        PageHeader(title = "我的", subtitle = "本地账本与设置")
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (tip != null) {
                CardA(padding = 14.dp) {
                    Text(
                        tip.orEmpty(),
                        color = Primary,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                    )
                }
            }

            Column {
                Text("个人资料", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary, modifier = Modifier.padding(start = 2.dp, bottom = 8.dp))
                CardA(padding = 16.dp) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(PrimarySoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("知", color = Primary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text("知乐记账", color = TextPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                "个人本地账本 · 数据只保存在这台手机",
                                color = TextSecondary,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                }
            }

            Column {
                Text("外观设置", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary, modifier = Modifier.padding(start = 2.dp, bottom = 8.dp))
                CardA {
                    Column(Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                        val curKey = ZhileThemeStore.current().key
                        THEMES.forEach { t ->
                            ThemeOptionRow(
                                theme = t,
                                selected = curKey == t.key,
                                onClick = { ZhileThemeStore.setTheme(ctx, t.key) },
                            )
                        }
                    }
                    Text(
                        "选择后立即生效；深色模式夜间使用更护眼。",
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = TextSecondary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
            }

            Column {
                Text("默认佣金比例", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary, modifier = Modifier.padding(start = 2.dp, bottom = 8.dp))
                CardA(padding = 16.dp) {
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
                    Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.End) {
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
            }

            Column {
                Text("数据备份与恢复", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary, modifier = Modifier.padding(start = 2.dp, bottom = 8.dp))
                CardA {
                    SettingRow(
                        title = "导出账本",
                        subtitle = "导出 JSON 备份：项目、订单、账号、回款、成本、佣金、运营费用与历史流水",
                        value = "导出",
                        onClick = { createDoc.launch("知乐记账-账本-${today()}.json") },
                        showDivider = true,
                    )
                    SettingRow(
                        title = "导入账本",
                        subtitle = "从备份恢复或合并数据，同一订单重复会跳过，不删除现有数据",
                        value = "导入",
                        onClick = { openDoc.launch(arrayOf("application/json", "text/*", "*/*")) },
                        showDivider = true,
                    )
                    SettingRow(
                        title = "修复账号数据",
                        subtitle = if (orphan) "发现项目/订单还在但有效账号不见了，点这里补回" else "项目与订单都有归属账号，无需修复",
                        value = if (orphan) "修复" else "正常",
                        onClick = { showRepair = orphan },
                        showDivider = true,
                    )
                    SettingRow(
                        title = "重排项目名称",
                        subtitle = "按「项目编号-日期-类别」统一项目名称，如 ZLNN-P4-2026.12.25-机械设计",
                        value = "重排",
                        onClick = { showRename = true },
                        showDivider = true,
                    )
                    SettingRow(
                        title = "清空全部数据",
                        subtitle = "清空本机账本；建议先导出备份",
                        value = "清空",
                        onClick = { showClear = true },
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("关于知乐记账", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary, modifier = Modifier.padding(start = 2.dp))
                if (latest != null) {
                    CardA(padding = 16.dp) {
                        Text(
                            "发现新版本 v${latest.latestName}",
                            color = TextPrimary,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            "当前 v$versionName · 安装包约 ${"%.1f".format(latest.sizeMb)} MB",
                            color = TextSecondary,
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
                        if (downloadMsg != null) {
                            Text(
                                downloadMsg.orEmpty(),
                                color = Primary,
                                fontSize = 12.5.sp,
                                lineHeight = 18.sp,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                        Row(
                            Modifier.fillMaxWidth().padding(top = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SecondaryButton(
                                text = "稍后",
                                onClick = { UpdateCenter.update(Updater.Result.UpToDate(versionName)) },
                                modifier = Modifier.weight(1f),
                            )
                            PrimaryButton(
                                text = if (downloading) "正在准备…" else "下载并安装",
                                onClick = { downloadUpdate(latest) },
                                modifier = Modifier.weight(1f),
                                enabled = !downloading,
                            )
                        }
                        if (downloadMsg?.startsWith("下载线路都连不上") == true || downloadMsg?.startsWith("下载失败") == true) {
                            SecondaryButton(
                                text = "用浏览器打开下载页",
                                onClick = {
                                    val page = "https://pub-a7ef12e48fc64ccca82b4da2ef957456.r2.dev/index.html"
                                    val i = Intent(Intent.ACTION_VIEW, Uri.parse(page)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    try {
                                        ctx.startActivity(i)
                                    } catch (e: Exception) {
                                        val fallback = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/xuekele0717/zhile-jizhang/releases/tag/v${latest.latestName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        try { ctx.startActivity(fallback) } catch (_: Exception) {}
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            )
                            SecondaryButton(
                                text = "用浏览器打开下载页（GitHub）",
                                onClick = {
                                    val i = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/xuekele0717/zhile-jizhang/releases/tag/v${latest.latestName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    try { ctx.startActivity(i) } catch (_: Exception) {}
                                },
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            )
                        }
                    }
                }
                CardA {
                    SettingRow(
                        title = "版本信息",
                        value = "知乐记账 v$versionName",
                        showDivider = true,
                    )
                    SettingRow(
                        title = "检查更新",
                        subtitle = if (latest != null) "当前 v$versionName，最新 v${latest.latestName}"
                        else "从 GitHub Release 检查新版本",
                        value = if (checking) "检查中…" else "检查",
                        onClick = { if (!checking) checkUpdate() },
                    )
                }
            }

            Text(
                "本地存储：所有账本数据只保存在这台手机的应用私有目录，不会自动上传到网络。卸载应用或清除应用数据会丢失账本，换机前请先导出备份。",
                color = TextTertiary,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp),
            )
        }
    }

    val pending = plan
    if (pending != null) {
        val projectCount = LedgerStore.activeProjects().size
        val orderCount = LedgerStore.activeOrders().size
        val accountCount = LedgerStore.activeAccounts().size
        AppDialog(
            title = "确认导入",
            onDismiss = { plan = null },
            confirmText = "合并导入",
            onConfirm = {
                LedgerStore.applyImport(pending)
                plan = null
                tip = "已导入：新增账号 ${pending.addAccounts.count { it.deletedAt.isBlank() }} 个、项目 ${pending.addProjects.count { it.deletedAt.isBlank() }} 个、订单 ${pending.addOrders.count { it.deletedAt.isBlank() }} 笔"
            },
            confirmEnabled = !pending.isEmpty,
        ) {
            Text(
                "解析到 ${pending.addAccounts.size} 个账号、${pending.addProjects.size} 个项目、${pending.addOrders.size} 笔订单、${pending.addCosts.size} 条成本记录、${pending.addPayments.size} 条回款记录、${pending.addCommissions.size} 条佣金支付、${pending.addOpCosts.size} 条运营费用、${pending.addRefunds.size} 条退款记录、${pending.addEntries.size} 条历史流水。",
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
                    "另有 ${pending.skippedOther} 条记录缺少归属或与现有记录重复，已跳过。",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            Text(
                "导入会与现有账本合并（当前已有 $accountCount 个账号、$projectCount 个项目、$orderCount 笔订单）；同名账号/项目会合并，不会删除现有数据。",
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
            message = "本机账本里的所有账号、项目、订单、回款、成本、佣金、运营费用与流水都会被清空，且无法撤销。建议先导出备份。确定清空吗？",
            confirmText = "确定清空",
            onDismiss = { showClear = false },
            onConfirm = {
                showClear = false
                LedgerStore.clearAll()
                tip = "已清空全部账本数据"
            },
        )
    }

    if (showRepair) {
        ConfirmDialog(
            title = "修复账号数据",
            message = "会把「有效账号已不存在、但项目和订单还在」的数据重新挂回一个账号（能找回原账号就恢复原账号，找不到就建一个「恢复账号」）。不会删除任何项目、订单或流水。要现在修复吗？",
            confirmText = "开始修复",
            danger = false,
            onDismiss = { showRepair = false },
            onConfirm = {
                showRepair = false
                val n = LedgerStore.repairOrphanAccounts()
                tip = if (n > 0) "已修复账号数据：恢复/新增 $n 个账号" else "没有需要修复的账号数据"
            },
        )
    }

    if (showRename) {
        ConfirmDialog(
            title = "重排项目名称",
            message = "按「项目编号-日期-类别」重新生成所有项目的名称（旧的 ZLNN-P4-2026.12.25机械设计 会变成 ZLNN-P4-2026.12.25-机械设计）。没有编号/日期的项目用当前编号/日期补齐。要现在重排吗？",
            confirmText = "开始重排",
            danger = false,
            onDismiss = { showRename = false },
            onConfirm = {
                showRename = false
                val n = LedgerStore.renameProjectsByRule()
                tip = if (n > 0) "已按新规则重排 $n 个项目名称" else "没有需要重排的项目"
            },
        )
    }
}

/** 主题选项行：用主题自己的背景 / 主色画小圆点预览，选中项高亮 */
@Composable
private fun ThemeOptionRow(
    theme: com.zhile.jizhang.ui.theme.ZhilePalette,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 3.dp)
            .clip(shape)
            .background(if (selected) PrimarySoft else Color.Transparent)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) Primary else Color.Transparent,
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(theme.bg)
                .border(1.dp, theme.dividerLine, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(theme.cardBg)
                    .border(0.7.dp, theme.dividerLine, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(theme.primary),
                )
            }
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(theme.name, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
            Text(
                if (theme.isDark) "深色模式" else "浅色模式",
                fontSize = 12.sp,
                color = TextSecondary,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        if (selected) {
            Text("使用中", fontSize = 12.sp, color = TextSecondary, modifier = Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
private fun SettingRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    value: String? = null,
    valueColor: Color = TextSecondary,
    onClick: (() -> Unit)? = null,
    showDivider: Boolean = false,
) {
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, color = TextPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        subtitle,
                        color = TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
            }
            if (value != null) {
                Text(
                    value,
                    color = valueColor,
                    fontSize = 12.5.sp,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
        }
        if (showDivider) HyperDivider()
    }
}
