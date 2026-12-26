package com.zhile.jizhang.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import com.zhile.jizhang.ui.theme.SecondaryButton
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.outlined.Close
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.Surface
import com.zhile.jizhang.ui.theme.AppDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.ReceiptLong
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhile.jizhang.data.Biz
import com.zhile.jizhang.data.CommissionMode
import com.zhile.jizhang.data.CommissionPayment
import com.zhile.jizhang.data.CommissionStatus
import com.zhile.jizhang.data.CostRecord
import com.zhile.jizhang.data.FundStatus
import com.zhile.jizhang.data.LedgerStore
import com.zhile.jizhang.data.Order
import com.zhile.jizhang.data.PaymentRecord
import com.zhile.jizhang.data.PaymentType
import com.zhile.jizhang.data.RefundRecord
import com.zhile.jizhang.data.Shot
import com.zhile.jizhang.data.ShotStore
import com.zhile.jizhang.data.buildDispatchText
import com.zhile.jizhang.data.buildAutoRequirementText
import com.zhile.jizhang.data.buildRequirementText
import com.zhile.jizhang.data.REQUIREMENT_TEMPLATE_BODY
import com.zhile.jizhang.data.REQUIREMENT_TEMPLATE_HEADER
import com.zhile.jizhang.data.REQUIREMENT_TEMPLATE_TEXT
import com.zhile.jizhang.data.loadShotBitmap
import com.zhile.jizhang.data.normalizeRequirementText
import com.zhile.jizhang.data.calcOrder
import com.zhile.jizhang.data.centsToPlain
import com.zhile.jizhang.data.effectiveFee
import com.zhile.jizhang.data.fmtMoney
import com.zhile.jizhang.data.fmtRate
import com.zhile.jizhang.data.newId
import com.zhile.jizhang.data.nowStamp
import com.zhile.jizhang.data.parseYuanToCents
import com.zhile.jizhang.data.today
import com.zhile.jizhang.data.validDate
import com.zhile.jizhang.ui.theme.ActionSheet
import com.zhile.jizhang.ui.theme.Amber
import com.zhile.jizhang.ui.theme.AmberSoft
import com.zhile.jizhang.ui.theme.CardA
import com.zhile.jizhang.ui.theme.CardBg
import com.zhile.jizhang.ui.theme.CommissionChip
import com.zhile.jizhang.ui.theme.ConfirmDialog
import com.zhile.jizhang.ui.theme.DangerButton
import com.zhile.jizhang.ui.theme.DividerLine
import com.zhile.jizhang.ui.theme.EmptyState
import com.zhile.jizhang.ui.theme.FundChip
import com.zhile.jizhang.ui.theme.Green
import com.zhile.jizhang.ui.theme.GreenSoft
import com.zhile.jizhang.ui.theme.HyperDivider
import com.zhile.jizhang.ui.theme.HyperIconButton
import com.zhile.jizhang.ui.theme.HyperTopBar
import com.zhile.jizhang.ui.theme.LinkText
import com.zhile.jizhang.ui.theme.MetricHeroCard
import com.zhile.jizhang.ui.theme.OnPrimaryColor
import com.zhile.jizhang.ui.theme.Primary
import com.zhile.jizhang.ui.theme.PrimaryButton
import com.zhile.jizhang.ui.theme.PrimarySoft
import com.zhile.jizhang.ui.theme.QuickSheet
import com.zhile.jizhang.ui.theme.Red
import com.zhile.jizhang.ui.theme.RedSoft
import com.zhile.jizhang.ui.theme.Segmented
import com.zhile.jizhang.ui.theme.SoftBg
import com.zhile.jizhang.ui.theme.StatusChip
import com.zhile.jizhang.ui.theme.TextPrimary
import com.zhile.jizhang.ui.theme.TextSecondary
import com.zhile.jizhang.ui.theme.TextTertiary
import com.zhile.jizhang.ui.theme.ZhileDateField
import com.zhile.jizhang.ui.theme.ZhileField

/**
 * 订单详情：状态直接推进 + 分区可折叠。
 * 资金状态、佣金状态全部由真实收付款记录计算，不提供手动选择。
 */
@Composable
fun OrderDetailScreen(
    orderId: String,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDeleted: () -> Unit,
    onOpenProject: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val order = LedgerStore.orderById(orderId)
    if (order == null) {
        Column(Modifier.fillMaxSize()) {
            HyperTopBar("订单详情", onBack = onBack)
            EmptyState(
                icon = Icons.Outlined.ReceiptLong,
                title = "订单不存在",
                subtitle = "它可能已被删除，请返回订单列表查看。",
                actionText = "返回",
                onAction = onBack,
            )
        }
        return
    }

    val projects = LedgerStore.activeProjects()
    val accounts = LedgerStore.activeAccounts()
    val costs = LedgerStore.costsOf(order.id)
    val payments = LedgerStore.paymentsOf(order.id)
    val commissions = LedgerStore.commissionsOf(order.id)
    val refunds = LedgerStore.refundsOf(order.id)
    val calc = calcOrder(order, costs, payments, commissions, refunds)
    val project = projects.firstOrNull { it.id == order.projectId }
    val account = accounts.firstOrNull { it.id == project?.accountId }
    val projectLine = when {
        project == null -> "项目已删除"
        account != null -> "${account.name} · ${project.name}"
        else -> project.name
    }

    var showMore by remember { mutableStateOf(false) }
    var deliverDate by remember { mutableStateOf<String?>(null) }
    var confirmCancel by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    var paymentSheet by remember { mutableStateOf(false) }
    var editingPayment by remember { mutableStateOf<PaymentRecord?>(null) }
    var costSheet by remember { mutableStateOf(false) }
    var editingCost by remember { mutableStateOf<CostRecord?>(null) }
    var commissionSheet by remember { mutableStateOf(false) }
    var editingCommission by remember { mutableStateOf<CommissionPayment?>(null) }
    var refundSheet by remember { mutableStateOf(false) }
    var editingRefund by remember { mutableStateOf<RefundRecord?>(null) }

    var infoOpen by rememberSaveable(order.id) { mutableStateOf(false) }
    var shootOpen by rememberSaveable(order.id) { mutableStateOf(false) }
    var copyOpen by rememberSaveable(order.id) { mutableStateOf(true) }
    var fundsOpen by rememberSaveable(order.id) { mutableStateOf(true) }
    var costsOpen by rememberSaveable(order.id) { mutableStateOf(true) }
    var commOpen by rememberSaveable(order.id) { mutableStateOf(true) }
    var profitOpen by rememberSaveable(order.id) { mutableStateOf(true) }

    fun toast(msg: String) {
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

    // 需求单模板 / 空白确认单：点名标题可修改文案，按订单记住；未改过时用默认模板
    val prefs = remember { context.getSharedPreferences("zhile_copy_text", Context.MODE_PRIVATE) }
    var templateText by remember {
        mutableStateOf(prefs.getString("tpl_${order.id}", null) ?: REQUIREMENT_TEMPLATE_TEXT)
    }
    var blankConfirmText by remember {
        mutableStateOf(
            prefs.getString("confirm_${order.id}", null)
                ?: (REQUIREMENT_TEMPLATE_HEADER + "\n" + REQUIREMENT_TEMPLATE_BODY),
        )
    }
    var editingName by remember { mutableStateOf<String?>(null) }
    var editingText by remember { mutableStateOf("") }

    fun copyToClipboard(text: String, okMsg: String) {
        try {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("知乐记账", text))
            toast(okMsg)
        } catch (_: Throwable) {
            toast("复制失败，请重试")
        }
    }

    val shots = Shot.listOf(order.shotsJson)
    fun updateShots(list: List<Shot>) {
        val cur = LedgerStore.orderById(orderId) ?: return
        LedgerStore.updateOrder(cur.copy(shotsJson = if (list.isEmpty()) "" else Shot.toListJson(list)))
    }
    fun addShot(uri: Uri) {
        val cur = LedgerStore.orderById(orderId) ?: return
        val meta = ShotStore.importImage(context, orderId, uri)
        if (meta == null) {
            toast("图片读取失败，请换一张试试")
            return
        }
        val shot = Shot.fromJson(meta)
        val next = Shot.listOf(cur.shotsJson) + shot
        LedgerStore.updateOrder(cur.copy(shotsJson = Shot.toListJson(next)))
        toast("截图已保存")
    }
    val pickShot = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (!uris.isNullOrEmpty()) uris.forEach { addShot(it) }
    }
    var previewShot by remember { mutableStateOf<Shot?>(null) }
    var copyDialog by remember { mutableStateOf<String?>(null) }
    var editRequirement by remember { mutableStateOf(false) }
    var reqSheet by remember { mutableStateOf(false) }

    fun dispatchText() = buildDispatchText(LedgerStore.orderById(orderId) ?: order, project, account)
    fun requirementText(): String {
        val cur = LedgerStore.orderById(orderId) ?: order
        return if (cur.requirement.isNotBlank()) buildRequirementText(cur) else buildAutoRequirementText(cur, project)
    }
    fun requirementSaved(): Boolean = (LedgerStore.orderById(orderId) ?: order).requirement.isNotBlank()

    fun copyDispatch() {
        val cur = LedgerStore.orderById(orderId) ?: return
        val p = LedgerStore.activeProjects().firstOrNull { it.id == cur.projectId }
        val a = LedgerStore.activeAccounts().firstOrNull { it.id == p?.accountId }
        val text = buildDispatchText(cur, p, a)
        if (cur.groupName.isBlank()) LedgerStore.saveOrderCopyFields(orderId, groupName = cur.id)
        copyToClipboard(text, "已复制派单文案")
        copyDialog = text
    }

    fun copyRequirement() {
        val cur = LedgerStore.orderById(orderId) ?: return
        val saved = cur.requirement.isNotBlank()
        val text = if (saved) buildRequirementText(cur) else buildAutoRequirementText(cur, project)
        copyToClipboard(text, "已复制课设需求单")
        reqSheet = true
    }

    fun advance() {
        val cur = LedgerStore.orderById(orderId) ?: return
        if (cur.bizStatus == Biz.CANCELLED) return
        val idx = Biz.progress.indexOf(cur.bizStatus)
        val next = Biz.progress.getOrNull(idx + 1) ?: return
        LedgerStore.updateOrder(
            cur.copy(
                bizStatus = next,
                deliveredAt = if ((next == Biz.DELIVERED || next == Biz.COMPLETED) && cur.deliveredAt.isBlank()) today() else cur.deliveredAt,
                updatedAt = nowStamp(),
            ),
        )
        toast("已更新为「${Biz.label(next)}」")
    }

    /** 点到「已交付」前先补交付日期，其余状态直接推进 */
    fun proceed() {
        val cur = LedgerStore.orderById(orderId) ?: return
        if (cur.bizStatus == Biz.CANCELLED) return
        val next = Biz.progress.getOrNull(Biz.progress.indexOf(cur.bizStatus) + 1) ?: return
        if (next == Biz.DELIVERED) {
            deliverDate = cur.deliveredAt.ifBlank { today() }
        } else {
            advance()
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 28.dp),
    ) {
        HyperTopBar(
            title = order.name,
            subtitle = projectLine,
            onBack = onBack,
            actions = {
                HyperIconButton(Icons.Outlined.Edit, "编辑订单", onEdit, background = SoftBg)
                Spacer(Modifier.width(6.dp))
                HyperIconButton(Icons.Outlined.MoreVert, "更多操作", { showMore = true }, background = SoftBg)
            },
        )

        val heroSettled = calc.countedSettled
        val pendingDue = calc.fund.customerDueCents + calc.fund.platformPendingCents
        MetricHeroCard(
            title = when {
                heroSettled -> "已结清利润"
                order.bizStatus == Biz.CANCELLED -> "订单利润（已取消）"
                else -> "预计利润"
            },
            amountText = fmtMoney(if (heroSettled) calc.settledProfitCents else calc.estimatedProfitCents),
            subtitle = "编号 ${order.id} · 合同 ${fmtMoney(order.contractCents)}",
            stats = listOf(
                Triple("合同额", fmtMoney(order.contractCents), Color.White),
                Triple("已回款", fmtMoney(calc.fund.netReceivedCents), Color(0xFF6EE7B7)),
                if (pendingDue > 0L) {
                    Triple("待回款", fmtMoney(pendingDue), Color(0xFFFCD34D))
                } else {
                    Triple("成本合计", fmtMoney(calc.cost.expectedCents), Color(0xFFFCD34D))
                },
            ),
            modifier = Modifier.padding(top = 4.dp),
            trailing = {
                val canAdvance = order.bizStatus != Biz.CANCELLED &&
                    Biz.progress.indexOf(order.bizStatus) < Biz.progress.lastIndex
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.14f))
                        .then(if (canAdvance) Modifier.clickable { proceed() } else Modifier)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        Biz.label(order.bizStatus),
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            },
        )

        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FundChip(calc.fund.status)
            if (calc.commission.status != CommissionStatus.NONE) CommissionChip(calc.commission.status)
            if (order.category.isNotBlank()) {
                StatusChip(order.category, TextSecondary, SoftBg)
            }
        }

        CardA(
            modifier = Modifier.padding(horizontal = 16.dp),
            padding = 16.dp,
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(PrimarySoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.Check,
                        contentDescription = null,
                        tint = Primary,
                        modifier = Modifier.size(15.dp),
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    "业务进度",
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                val curIdx = Biz.progress.indexOf(order.bizStatus)
                if (curIdx >= 0) {
                    Text(
                        "第 ${curIdx + 1} / ${Biz.progress.size} 步",
                        color = TextSecondary,
                        fontSize = 12.sp,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            if (order.bizStatus == Biz.CANCELLED) {
                Text(
                    "订单已取消，不再计入利润与待办，可在右上角「更多」里恢复。",
                    color = Red,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
            } else {
                BizProgressRow(order.bizStatus)
                Spacer(Modifier.height(14.dp))
                val idx = Biz.progress.indexOf(order.bizStatus)
                val next = Biz.progress.getOrNull(idx + 1)
                if (next != null) {
                    PrimaryButton(
                        text = "推进到「${Biz.label(next)}」",
                        onClick = { proceed() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        "点击即可推进并自动保存；回退、直接完成、退款、取消等操作在右上角「更多」里。",
                        color = TextTertiary,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                } else {
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Check, contentDescription = null, tint = Green, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("订单已完成", color = Green, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        DetailSection(
            title = "基本信息",
            icon = Icons.Outlined.Assignment,
            tag = if (order.category.isNotBlank()) order.category else null,
            expanded = infoOpen,
            onToggle = { infoOpen = !infoOpen },
        ) {
            KV("订单编号", order.id)
            KV(
                "所属项目",
                projectLine,
                valueColor = if (project != null) Primary else TextSecondary,
                onClick = if (project != null) ({ onOpenProject(order.projectId) }) else null,
            )
            KV("客户", order.customer.ifBlank { "未填写" })
            KV("订单类别", order.category.ifBlank { "未分类" })
            KV("创建日期", order.createdAt.ifBlank { "—" })
            KV("交付日期", order.deliveredAt.ifBlank { "未交付" })
            if (order.note.isNotBlank()) KV("备注", order.note)
        }

        DetailSection(
            title = "一键复制",
            icon = Icons.Outlined.ReceiptLong,
            tag = "模板 · 确认单 · 派单",
            expanded = copyOpen,
            onToggle = { copyOpen = !copyOpen },
        ) {
            CopyTemplateRow("需求单模板", templateText) {
                editingName = "需求单模板"; editingText = templateText
            }
            CopyTemplateRow("复制空白确认单", blankConfirmText) {
                editingName = "复制空白确认单"; editingText = blankConfirmText
            }
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SecondaryButton("复制派单文案", { copyDispatch() }, Modifier.weight(1f), compact = true)
                SecondaryButton("复制课设需求单", { copyRequirement() }, Modifier.weight(1f), compact = true)
            }
            Spacer(Modifier.height(4.dp))
        }

        DetailSection(
            title = "订单截图",
            icon = Icons.Outlined.Assignment,
            tag = if (shots.isEmpty()) "未上传" else "${shots.size} 张",
            expanded = shootOpen,
            onToggle = { shootOpen = !shootOpen },
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SecondaryButton("上传截图", { pickShot.launch("image/*") }, Modifier.weight(1f), compact = true)
                if (shots.isNotEmpty()) {
                    SecondaryButton(
                        "清空",
                        {
                            shots.forEach { ShotStore.deleteFile(context, orderId, it) }
                            updateShots(emptyList())
                            toast("已清空截图")
                        },
                        Modifier.weight(0.5f),
                        compact = true,
                    )
                }
            }
            if (shots.isEmpty()) {
                HintRow("还没有截图，点「上传截图」从相册选单张或多张，记录派单、聊天、交付凭证。")
            } else {
                shots.chunked(3).forEach { rowShots ->
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowShots.forEach { s ->
                            ShotThumb(orderId, s, Modifier.weight(1f)) { previewShot = s }
                        }
                        repeat(3 - rowShots.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                Text(
                    "点缩略图可放大预览，预览里可删除；截图存本机应用目录，删除订单时会一并清理。",
                    color = TextTertiary,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
                )
            }
        }

        DetailSection(
            title = "收入与回款",
            icon = Icons.Outlined.Payments,
            tag = "已到账 ${fmtMoney(calc.fund.netReceivedCents)}",
            expanded = fundsOpen,
            onToggle = { fundsOpen = !fundsOpen },
        ) {
            KV("合同金额", fmtMoney(order.contractCents))
            KV("已到账", fmtMoney(calc.fund.netReceivedCents), valueColor = if (calc.fund.netReceivedCents > 0) Green else TextSecondary)
            KV("平台待放款", fmtMoney(calc.fund.platformPendingCents), valueColor = if (calc.fund.platformPendingCents > 0) Amber else TextSecondary)
            KV("客户待付款", fmtMoney(calc.fund.customerDueCents), valueColor = if (calc.fund.customerDueCents > 0) TextPrimary else TextSecondary)
            if (calc.fund.refundCents > 0) KV("已退款", fmtMoney(calc.fund.refundCents), valueColor = Red)
            if (calc.fund.platformFeeCents > 0) KV("平台手续费", fmtMoney(calc.fund.platformFeeCents))
            KV("资金状态", "${FundStatus.label(calc.fund.status)}（按收款记录自动计算）")

            SubHeader("收款记录", "添加收款", { paymentSheet = true })
            if (payments.isEmpty()) {
                HintRow("还没有收款记录，点击右上「添加收款」登记定金、尾款或平台收款。")
            } else {
                val sortedPayments = payments.sortedWith(compareBy({ it.date }, { it.createdAt }))
                sortedPayments.forEachIndexed { index, p ->
                    val canRelease = p.type == PaymentType.PLATFORM && !p.received
                    PaymentRow(
                        p = p,
                        onClick = { editingPayment = p },
                        onRelease = if (canRelease) ({
                            LedgerStore.updatePayment(p.copy(received = true, receivedDate = today()))
                            toast("已登记放款，款项计入已到账")
                        }) else null,
                    )
                    if (index < sortedPayments.lastIndex) HyperDivider(startIndent = 16.dp)
                }
            }

            SubHeader("退款记录", "登记退款", { refundSheet = true })
            if (refunds.isNotEmpty()) {
                val sortedRefunds = refunds.sortedByDescending { it.date }
                sortedRefunds.forEachIndexed { index, r ->
                    RefundRow(r, onClick = { editingRefund = r })
                    if (index < sortedRefunds.lastIndex) HyperDivider(startIndent = 16.dp)
                }
            } else {
                HintRow("暂无退款记录，如需退款可点右上「登记退款」。")
            }
        }

        DetailSection(
            title = "订单成本",
            icon = Icons.Outlined.AccountBalanceWallet,
            tag = "已支付 ${fmtMoney(calc.cost.paidCents)}",
            expanded = costsOpen,
            onToggle = { costsOpen = !costsOpen },
        ) {
            KV("预计总成本", fmtMoney(calc.cost.expectedCents))
            KV("已支付成本", fmtMoney(calc.cost.paidCents), valueColor = if (calc.cost.paidCents > 0) TextPrimary else TextSecondary)
            KV("待支付成本", fmtMoney(calc.cost.unpaidCents), valueColor = if (calc.cost.unpaidCents > 0) Amber else TextSecondary)

            SubHeader("成本记录", "添加成本", { costSheet = true })
            if (costs.isEmpty()) {
                HintRow("还没有成本记录，按订单预计成本计算；添加记录后按记录合计。")
            } else {
                val sortedCosts = costs.sortedBy { it.payDate.ifBlank { it.createdAt } }
                sortedCosts.forEachIndexed { index, c ->
                    CostRow(
                        c = c,
                        onClick = { editingCost = c },
                        onTogglePaid = {
                            val nowPaid = !c.paid
                            LedgerStore.updateCost(
                                c.copy(
                                    paid = nowPaid,
                                    payDate = if (nowPaid && c.payDate.isBlank()) today() else c.payDate,
                                ),
                            )
                            toast(if (nowPaid) "已标记为已支付" else "已标记为待支付")
                        },
                    )
                    if (index < sortedCosts.lastIndex) HyperDivider(startIndent = 16.dp)
                }
            }
        }

        DetailSection(
            title = "佣金记录",
            icon = Icons.Outlined.AccountBalanceWallet,
            tag = if (calc.commission.unpaidCents > 0) "待付 ${fmtMoney(calc.commission.unpaidCents)}" else if (calc.commission.dueCents > 0) "已付清" else "无需支付",
            expanded = commOpen,
            onToggle = { commOpen = !commOpen },
        ) {
            KV("应付佣金", fmtMoney(calc.commission.dueCents))
            if (order.commissionMode == CommissionMode.MANUAL) {
                KV("计费方式", "手动设定")
            } else {
                KV("计费方式", "（售价 − 成本基数）× ${fmtRate(order.commissionRate)}")
                KV("成本基数", fmtMoney(order.costBaseCents))
            }
            KV("已付佣金", fmtMoney(calc.commission.paidCents), valueColor = if (calc.commission.paidCents > 0) Green else TextSecondary)
            KV("未付佣金", fmtMoney(calc.commission.unpaidCents), valueColor = if (calc.commission.unpaidCents > 0) Amber else TextSecondary)

            if (calc.commission.unpaidCents > 0) {
                PrimaryButton(
                    text = "支付佣金",
                    onClick = { commissionSheet = true },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }

            SubHeader("佣金支付记录", "记佣金", { commissionSheet = true })
            if (commissions.isEmpty()) {
                HintRow(if (calc.commission.dueCents > 0) "还没有佣金支付记录" else "本单无需支付佣金")
            } else {
                val sortedComm = commissions.sortedByDescending { it.payDate }
                sortedComm.forEachIndexed { index, c ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { editingCommission = c }
                            .padding(horizontal = 16.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("佣金支付", color = TextPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                            val sub = listOf(c.payDate, c.note).filter { it.isNotBlank() }.joinToString(" · ")
                            if (sub.isNotBlank()) {
                                Text(
                                    sub,
                                    color = TextSecondary,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    modifier = Modifier.padding(top = 3.dp),
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            fmtMoney(c.amountCents),
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    if (index < sortedComm.lastIndex) HyperDivider(startIndent = 16.dp)
                }
            }
        }

        DetailSection(
            title = "利润统计",
            icon = Icons.Outlined.ReceiptLong,
            tag = when {
                calc.countedSettled -> "已计入已结清"
                calc.active -> "未结清"
                else -> "已取消"
            },
            expanded = profitOpen,
            onToggle = { profitOpen = !profitOpen },
        ) {
            KV("预计利润", fmtMoney(calc.estimatedProfitCents), valueColor = profitColor(calc.estimatedProfitCents))
            KV(
                "已结清利润",
                fmtMoney(if (calc.countedSettled) calc.settledProfitCents else 0L),
                valueColor = if (calc.countedSettled) profitColor(calc.settledProfitCents) else TextSecondary,
            )
            Text(
                "预计利润 = 合同金额 − 已退款 − 预计总成本 − 应付佣金 − 已发生平台手续费。\n已结清利润 = 合同金额 − 已支付成本 − 应付佣金 − 已发生平台手续费；仅在订单完整回款且无退款时计入（佣金未付也已计入利润）。取消订单不计入利润。",
                color = TextTertiary,
                fontSize = 11.5.sp,
                lineHeight = 17.sp,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 14.dp),
            )
        }
    }

    if (showMore) {
        val actions = mutableListOf<Pair<String, () -> Unit>>()
        val idx = Biz.progress.indexOf(order.bizStatus)
        if (order.bizStatus != Biz.CANCELLED) {
            if (idx > 0) {
                actions += "回退到「${Biz.label(Biz.progress[idx - 1])}」" to {
                    val cur = LedgerStore.orderById(orderId)
                    if (cur != null) {
                        LedgerStore.updateOrder(cur.copy(bizStatus = Biz.progress[idx - 1], updatedAt = nowStamp()))
                        toast("已回退为「${Biz.label(Biz.progress[idx - 1])}」")
                    }
                }
            }
            if (order.bizStatus != Biz.COMPLETED) {
                actions += "直接标记为已完成" to {
                    val cur = LedgerStore.orderById(orderId)
                    if (cur != null) {
                        LedgerStore.updateOrder(
                            cur.copy(
                                bizStatus = Biz.COMPLETED,
                                deliveredAt = cur.deliveredAt.ifBlank { today() },
                                updatedAt = nowStamp(),
                            ),
                        )
                        toast("已标记为已完成")
                    }
                }
            }
            actions += "复制派单文案" to { copyDispatch() }
            actions += "复制课设需求单" to { copyRequirement() }
            actions += "上传截图" to { pickShot.launch("image/*") }
            actions += "登记退款" to { refundSheet = true }
            actions += "取消订单" to { confirmCancel = true }
        } else {
            actions += "恢复订单（重新进行）" to {
                val cur = LedgerStore.orderById(orderId)
                if (cur != null) {
                    LedgerStore.updateOrder(cur.copy(bizStatus = Biz.ORDERED, updatedAt = nowStamp()))
                    toast("订单已恢复为「已下单」")
                }
            }
            actions += "复制派单文案" to { copyDispatch() }
            actions += "复制课设需求单" to { copyRequirement() }
        }
        actions += "删除订单" to { confirmDelete = true }
        ActionSheet(
            title = "更多操作",
            actions = actions,
            onDismiss = { showMore = false },
            dangerLabels = setOf("取消订单", "删除订单"),
        )
    }

    deliverDate?.let { initial ->
        DeliverSheet(
            initialDate = initial,
            onDismiss = { deliverDate = null },
            onConfirm = { d ->
                val cur = LedgerStore.orderById(orderId)
                if (cur != null) {
                    LedgerStore.updateOrder(
                        cur.copy(bizStatus = Biz.DELIVERED, deliveredAt = d, updatedAt = nowStamp()),
                    )
                    toast("已标记为已交付")
                }
                deliverDate = null
            },
        )
    }

    if (confirmCancel) {
        ConfirmDialog(
            title = "取消该订单？",
            message = "取消后不再计入利润、回款与待办；已录入的收款、成本、退款和佣金记录会保留。之后可在「更多」里恢复。",
            onDismiss = { confirmCancel = false },
            confirmText = "取消订单",
            onConfirm = {
                confirmCancel = false
                val cur = LedgerStore.orderById(orderId)
                if (cur != null) {
                    LedgerStore.updateOrder(cur.copy(bizStatus = Biz.CANCELLED, updatedAt = nowStamp()))
                    toast("订单已取消")
                }
            },
        )
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "删除订单？",
            message = "将同时删除该订单下的成本、回款、退款和佣金记录，删除后不可恢复。",
            onDismiss = { confirmDelete = false },
            confirmText = "删除",
            onConfirm = {
                confirmDelete = false
                LedgerStore.softDeleteOrder(orderId)
                ShotStore.deleteAll(context, orderId)
                onDeleted()
            },
        )
    }

    if (paymentSheet) {
        PaymentSheet(order, null, onDismiss = { paymentSheet = false }, onToast = { toast(it) })
    }
    editingPayment?.let { p ->
        PaymentSheet(order, p, onDismiss = { editingPayment = null }, onToast = { toast(it) })
    }
    if (costSheet) {
        CostSheet(order, null, onDismiss = { costSheet = false }, onToast = { toast(it) })
    }
    editingCost?.let { c ->
        CostSheet(order, c, onDismiss = { editingCost = null }, onToast = { toast(it) })
    }
    if (commissionSheet) {
        CommissionSheet(
            order,
            null,
            defaultPayable = calc.commission.unpaidCents,
            onDismiss = { commissionSheet = false },
            onToast = { toast(it) },
        )
    }
    editingCommission?.let { c ->
        CommissionSheet(order, c, defaultPayable = 0L, onDismiss = { editingCommission = null }, onToast = { toast(it) })
    }
    if (refundSheet) {
        RefundSheet(order, null, onDismiss = { refundSheet = false }, onToast = { toast(it) })
    }
    editingRefund?.let { r ->
        RefundSheet(order, r, onDismiss = { editingRefund = null }, onToast = { toast(it) })
    }
    previewShot?.let { s ->
        ShotPreviewDialog(
            orderId = orderId,
            shot = s,
            total = shots.size,
            onDismiss = { previewShot = null },
            onDelete = {
                ShotStore.deleteFile(context, orderId, s)
                updateShots(Shot.listOf(LedgerStore.orderById(orderId)?.shotsJson.orEmpty()).filter { it.id != s.id })
                previewShot = null
                toast("已删除截图")
            },
        )
    }
    copyDialog?.let { text ->
        CopyDialog(
            title = if (text.startsWith("【课设确认需求单】")) "课设确认需求单" else "派单文案",
            text = text,
            onDismiss = { copyDialog = null },
            onCopy = { copyToClipboard(text, "已复制到剪贴板") },
            onEdit = null,
        )
    }
    if (reqSheet) {
        RequirementChoiceDialog(
            saved = requirementSaved(),
            text = buildAutoRequirementText(LedgerStore.orderById(orderId) ?: order, project),
            onDismiss = { reqSheet = false },
            onAuto = {
                val cur = LedgerStore.orderById(orderId) ?: return@RequirementChoiceDialog
                val full = buildAutoRequirementText(cur, project)
                copyToClipboard(full, "已自动生成并复制")
                reqSheet = false
            },
            onSaved = {
                val cur = LedgerStore.orderById(orderId) ?: return@RequirementChoiceDialog
                if (cur.requirement.isBlank()) return@RequirementChoiceDialog
                val full = buildRequirementText(cur)
                copyToClipboard(full, "已复制已保存的需求单")
                reqSheet = false
            },
            onEdit = { reqSheet = false; editRequirement = true },
        )
    }
    if (editRequirement) {
        RequirementDialog(
            initial = (LedgerStore.orderById(orderId) ?: order).requirement,
            onDismiss = { editRequirement = false },
            onSave = { raw ->
                val norm = normalizeRequirementText(raw)
                LedgerStore.saveOrderCopyFields(orderId, requirement = norm)
                editRequirement = false
                val full = buildRequirementText((LedgerStore.orderById(orderId) ?: order).copy(requirement = norm))
                copyToClipboard(full, "需求单已保存并复制")
                copyDialog = full
            },
        )
    }
    val editKind = editingName
    if (editKind != null) {
        AppDialog(
            title = editKind,
            onDismiss = { editingName = null },
            confirmText = "保存",
            confirmEnabled = editingText.isNotBlank(),
            onConfirm = {
                if (editKind == "需求单模板") {
                    templateText = editingText
                    prefs.edit().putString("tpl_${order.id}", editingText).apply()
                } else {
                    blankConfirmText = editingText
                    prefs.edit().putString("confirm_${order.id}", editingText).apply()
                }
                editingName = null
                toast("已保存")
            },
        ) {
            ZhileField(
                editingText, { editingText = it }, "文案内容",
                singleLine = false, minLines = 10,
            )
        }
    }
}

@Composable
private fun ShotThumb(orderId: String, shot: Shot, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val context = LocalContext.current
    val bmp = remember(shot.file) { loadShotBitmap(context, orderId, shot, 360) }
    Box(
        modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(SoftBg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = "订单截图",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text("图片丢失", color = TextTertiary, fontSize = 11.sp)
        }
    }
}

@Composable
private fun ShotPreviewDialog(
    orderId: String,
    shot: Shot,
    total: Int,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val bmp = remember(shot.file) { loadShotBitmap(context, orderId, shot, 1600) }
    var confirm by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.86f))
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "截图预览" + if (shot.addedAt.isNotBlank()) " · ${shot.addedAt}" else "",
                    color = Color.White,
                    fontSize = 14.sp,
                    modifier = Modifier.weight(1f),
                )
                HyperIconButton(Icons.Outlined.Close, "关闭", onDismiss, background = Color.White.copy(alpha = 0.16f), tint = Color.White)
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = "订单截图",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp),
                    )
                } else {
                    Text("图片文件已丢失", color = Color.White, fontSize = 14.sp)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton("返回", onDismiss, Modifier.weight(1f))
                DangerButton("删除截图", { confirm = true }, Modifier.weight(1f))
            }
        }
    }
    if (confirm) {
        ConfirmDialog(
            title = "删除这张截图？",
            message = "删除后不可恢复，订单其他内容不受影响。",
            onDismiss = { confirm = false },
            confirmText = "删除",
            onConfirm = {
                confirm = false
                onDelete()
            },
        )
    }
}

@Composable
private fun CopyDialog(
    title: String,
    text: String,
    onDismiss: () -> Unit,
    onCopy: () -> Unit,
    onEdit: (() -> Unit)? = null,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier.fillMaxSize().imePadding().padding(horizontal = 20.dp, vertical = 32.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(shape = RoundedCornerShape(20.dp), color = CardBg) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    Text(title, color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(12.dp))
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(SoftBg)
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp),
                    ) {
                        Text(text, color = TextPrimary, fontSize = 13.5.sp, lineHeight = 21.sp)
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SecondaryButton("关闭", onDismiss, Modifier.weight(1f))
                        if (onEdit != null) {
                            SecondaryButton("编辑需求单", onEdit, Modifier.weight(1f))
                        }
                        PrimaryButton("再复制一次", onCopy, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun RequirementChoiceDialog(
    saved: Boolean,
    text: String,
    onDismiss: () -> Unit,
    onAuto: () -> Unit,
    onSaved: () -> Unit,
    onEdit: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier.fillMaxSize().imePadding().padding(horizontal = 20.dp, vertical = 32.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(shape = RoundedCornerShape(20.dp), color = CardBg) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    Text("复制课设需求单", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(10.dp))
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(SoftBg)
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp),
                    ) {
                        Text(text, color = TextPrimary, fontSize = 13.sp, lineHeight = 20.sp)
                    }
                    Spacer(Modifier.height(14.dp))
                    PrimaryButton("自动生成（按订单信息）", onAuto, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    if (saved) {
                        SecondaryButton("用已保存的需求单", onSaved, Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                    }
                    SecondaryButton("自己编辑需求单", onEdit, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    SecondaryButton("关闭", onDismiss, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun RequirementDialog(
    initial: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initial.ifBlank { "1.学校+专业：\n2.题目：\n3.什么时候交：\n4.要做什么：\n5.软件+版本：\n6.老师特别要求：\n7.任务书和格式模板：\n8.交付内容：" }) }
    AppDialog(
        title = "课设确认需求单",
        onDismiss = onDismiss,
        confirmText = "保存并复制",
        onConfirm = { onSave(text) },
        confirmEnabled = text.isNotBlank(),
    ) {
        ZhileField(
            text, { text = it }, "需求单内容",
            singleLine = false, minLines = 8,
            supporting = "每行「序号.项目：内容」，保存时自动按 1~8 条整理并复制",
        )
    }
}

@Composable
private fun profitColor(v: Long): Color = when {
    v > 0 -> Green
    v < 0 -> Red
    else -> TextPrimary
}

/** 五步业务流程：当前步骤高亮，已走过的步骤打勾 */
@Composable
private fun BizProgressRow(current: String) {
    val idx = Biz.progress.indexOf(current).coerceAtLeast(0)
    Row(Modifier.fillMaxWidth()) {
        Biz.progress.forEachIndexed { i, st ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(if (i <= idx) Primary else SoftBg),
                    contentAlignment = Alignment.Center,
                ) {
                    if (i < idx) {
                        Icon(Icons.Outlined.Check, contentDescription = null, tint = OnPrimaryColor, modifier = Modifier.size(13.dp))
                    } else {
                        Text(
                            "${i + 1}",
                            color = if (i == idx) OnPrimaryColor else TextTertiary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    Biz.label(st),
                    color = if (i == idx) TextPrimary else TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = if (i == idx) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** 可折叠分区：CardA 卡片容器 + 图标小方块标题行 + 展开/收起 */
@Composable
private fun DetailSection(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    tag: String? = null,
    icon: ImageVector? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    CardA(modifier = Modifier.padding(horizontal = 16.dp).padding(top = 12.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onToggle)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Box(
                    Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(PrimarySoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = Primary, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(10.dp))
            }
            Text(
                title,
                color = TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            if (!tag.isNullOrBlank()) {
                Text(tag, color = TextSecondary, fontSize = 12.sp, maxLines = 1)
                Spacer(Modifier.width(6.dp))
            }
            Icon(
                if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = if (expanded) "收起" else "展开",
                tint = TextSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
        if (expanded) {
            HyperDivider(startIndent = if (icon != null) 54.dp else 16.dp)
            Column(Modifier.padding(bottom = 8.dp), content = content)
        }
    }
}

/** 键值行：左侧标签 + 右侧值，可点击 */
@Composable
private fun CopyTemplateRow(
    title: String,
    text: String,
    onEdit: () -> Unit,
) {
    val ctx = LocalContext.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onEdit)
                .padding(vertical = 4.dp),
        ) {
            Text(title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.width(10.dp))
        SecondaryButton("复制", {
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("zhile_copy", text))
            Toast.makeText(ctx, "已复制$title", Toast.LENGTH_SHORT).show()
        }, Modifier.width(72.dp))
    }
}

@Composable
private fun KV(
    key: String,
    value: String,
    valueColor: Color = TextPrimary,
    onClick: (() -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(key, color = TextSecondary, fontSize = 13.sp, modifier = Modifier.width(86.dp))
        Text(
            value.ifBlank { "—" },
            color = if (onClick != null) Primary else valueColor,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SubHeader(title: String, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            color = TextSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        if (action != null && onAction != null) {
            Text(
                action,
                color = Primary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun HintRow(text: String) {
    Text(
        text,
        color = TextTertiary,
        fontSize = 12.5.sp,
        lineHeight = 17.sp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

/** 一条收款记录：点击编辑；平台未到账可在行内登记放款 */
@Composable
private fun PaymentRow(p: PaymentRecord, onClick: () -> Unit, onRelease: (() -> Unit)?) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                p.label.ifBlank { if (p.type == PaymentType.PLATFORM) "平台收款" else "直接收款" },
                color = TextPrimary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            Text(
                fmtMoney(p.amountCents),
                color = if (p.type == PaymentType.DIRECT || p.received) Green else TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Row(
            Modifier.padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            StatusChip(if (p.type == PaymentType.PLATFORM) "平台交易" else "直接收款", Primary, PrimarySoft)
            if (p.type == PaymentType.PLATFORM) {
                if (p.received) StatusChip("已到账", Green, GreenSoft)
                else StatusChip("平台待放款", Amber, AmberSoft)
            }
        }
        val sub = buildString {
            append("客户付款 ${p.date}")
            if (p.channel.isNotBlank()) append(" · ${p.channel}")
            if (p.type == PaymentType.PLATFORM && p.received) {
                append(" · 到账 ${p.receivedDate.ifBlank { p.date }}")
                val fee = effectiveFee(p)
                if (fee > 0) append(" · 手续费 ${fmtMoney(fee)}")
            }
        }
        Text(sub, color = TextSecondary, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 3.dp))
        if (p.type == PaymentType.PLATFORM && p.received) {
            Text(
                "实际到账 ${fmtMoney((p.amountCents - effectiveFee(p)).coerceAtLeast(0L))}",
                color = TextSecondary,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        if (p.note.isNotBlank()) {
            Text(p.note, color = TextTertiary, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
        }
        if (onRelease != null) {
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.End) {
                LinkText("登记已放款", onRelease)
            }
        }
    }
}

@Composable
private fun RefundRow(r: RefundRecord, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("退款", color = Red, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Text("−${fmtMoney(r.amountCents)}", color = Red, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
        Text(
            listOf(r.date, r.channel, r.note).filter { it.isNotBlank() }.joinToString(" · "),
            color = TextSecondary,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            modifier = Modifier.padding(top = 3.dp),
        )
    }
}

/** 一条成本记录：点击编辑，点击状态标签切换已付/待付 */
@Composable
private fun CostRow(c: CostRecord, onClick: () -> Unit, onTogglePaid: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(c.name, color = TextPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
            val sub = buildString {
                if (c.payDate.isNotBlank()) append((if (c.paid) "支付 " else "预计支付 ") + c.payDate)
                if (c.note.isNotBlank()) append((if (isNotEmpty()) " · " else "") + c.note)
            }
            if (sub.isNotBlank()) {
                Text(sub, color = TextSecondary, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 3.dp))
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(fmtMoney(c.amountCents), color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(5.dp))
            Box(Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onTogglePaid)) {
                StatusChip(if (c.paid) "已支付" else "待支付", if (c.paid) Green else Amber, if (c.paid) GreenSoft else AmberSoft)
            }
        }
    }
}

/** 标记交付时补录交付日期 */
@Composable
private fun DeliverSheet(initialDate: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var date by remember(initialDate) { mutableStateOf(initialDate) }
    QuickSheet(
        onDismiss = onDismiss,
        title = "标记为已交付",
        confirmText = "确认交付",
        confirmEnabled = validDate(date),
        onConfirm = { onConfirm(date) },
    ) {
        Text(
            "填写实际交付日期，保存后业务状态变为「已交付」，之后可继续推进到「已完成」。",
            color = TextSecondary,
            fontSize = 13.sp,
            lineHeight = 19.sp,
        )
        ZhileDateField("交付日期", date, { date = it })
    }
}

@Composable
private fun PaymentSheet(
    order: Order,
    existing: PaymentRecord?,
    onDismiss: () -> Unit,
    onToast: (String) -> Unit,
) {
    val isEdit = existing != null
    var type by remember(existing) { mutableStateOf(existing?.type ?: PaymentType.DIRECT) }
    var received by remember(existing) { mutableStateOf(existing?.received ?: true) }
    var amountText by remember(existing) { mutableStateOf(existing?.let { centsToPlain(it.amountCents) } ?: "") }
    var label by remember(existing) { mutableStateOf(existing?.label ?: "") }
    var date by remember(existing) { mutableStateOf(existing?.date?.ifBlank { today() } ?: today()) }
    var channel by remember(existing) { mutableStateOf(existing?.channel ?: "") }
    var receivedDate by remember(existing) { mutableStateOf(existing?.receivedDate?.ifBlank { today() } ?: today()) }
    var feeText by remember(existing) {
        mutableStateOf(existing?.platformFeeCents?.takeIf { it > 0 }?.let { centsToPlain(it) } ?: "")
    }
    var note by remember(existing) { mutableStateOf(existing?.note ?: "") }
    var confirmDelete by remember { mutableStateOf(false) }

    val isPlatform = type == PaymentType.PLATFORM
    val amountCents = parseYuanToCents(amountText) ?: 0L
    val feeCents = parseYuanToCents(feeText) ?: 0L
    val valid = amountCents > 0 && validDate(date) &&
        (!isPlatform || feeCents in 0..amountCents) &&
        (!isPlatform || !received || validDate(receivedDate))

    QuickSheet(
        onDismiss = onDismiss,
        title = when {
            isEdit -> "编辑收款记录"
            isPlatform -> "记录平台收款"
            else -> "记录直接收款"
        },
        confirmText = if (isEdit) "保存修改" else "保存",
        confirmEnabled = valid,
        onConfirm = {
            val rec = (existing ?: PaymentRecord(id = newId(), orderId = order.id, createdAt = nowStamp())).copy(
                type = type,
                label = label.trim(),
                amountCents = amountCents,
                channel = channel.trim(),
                received = if (isPlatform) received else true,
                date = date,
                receivedDate = when {
                    !isPlatform -> date
                    !received -> ""
                    else -> receivedDate.ifBlank { date }
                },
                platformFeeCents = if (isPlatform) feeCents else 0L,
                note = note.trim(),
            )
            if (isEdit) LedgerStore.updatePayment(rec) else LedgerStore.addPayment(rec)
            onToast(if (isEdit) "收款记录已更新" else "收款记录已添加")
            onDismiss()
        },
    ) {
        Segmented(
            options = listOf("直接收款", "平台交易"),
            selected = if (isPlatform) 1 else 0,
            onSelect = { type = if (it == 0) PaymentType.DIRECT else PaymentType.PLATFORM },
        )
        if (isPlatform) {
            Segmented(
                options = listOf("已到账", "平台待放款"),
                selected = if (received) 0 else 1,
                onSelect = { received = it == 0 },
            )
        }
        ZhileField(
            value = amountText,
            onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' } },
            label = if (isPlatform) "客户支付金额（元）" else "收款金额（元）",
            placeholder = "0.00",
            keyboardType = KeyboardType.Decimal,
            trailing = "元",
        )
        if (isPlatform && received) {
            ZhileField(
                value = feeText,
                onValueChange = { feeText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                label = "平台手续费（元，选填）",
                placeholder = "0.00",
                keyboardType = KeyboardType.Decimal,
                trailing = "元",
            )
            ZhileDateField("到账日期", receivedDate, { receivedDate = it })
            Text(
                "已到账 = 客户支付金额 − 平台手续费；平台待放款的款项要等到账后才计入已到账。",
                color = TextTertiary,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
            )
        }
        ZhileField(label, { label = it }, "收款说明（选填）", placeholder = "如：定金、尾款、一次性")
        ZhileDateField("收款日期", date, { date = it })
        ZhileField(channel, { channel = it }, "收款渠道（选填）", placeholder = "如：微信、支付宝、银行卡")
        ZhileField(note, { note = it }, "备注（选填）", singleLine = false, minLines = 2)
        if (isEdit && existing != null) {
            DangerButton("删除这条收款记录", { confirmDelete = true }, Modifier.fillMaxWidth())
        }
    }

    if (confirmDelete && existing != null) {
        ConfirmDialog(
            title = "删除这条收款记录？",
            message = "删除后资金状态会按剩余记录重新计算。",
            onDismiss = { confirmDelete = false },
            onConfirm = {
                confirmDelete = false
                LedgerStore.softDeletePayment(existing.id)
                onToast("收款记录已删除")
                onDismiss()
            },
        )
    }
}

@Composable
private fun CostSheet(
    order: Order,
    existing: CostRecord?,
    onDismiss: () -> Unit,
    onToast: (String) -> Unit,
) {
    val isEdit = existing != null
    var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
    var amountText by remember(existing) { mutableStateOf(existing?.let { centsToPlain(it.amountCents) } ?: "") }
    var payDate by remember(existing) { mutableStateOf(existing?.payDate?.ifBlank { today() } ?: today()) }
    var paid by remember(existing) { mutableStateOf(existing?.paid ?: true) }
    var note by remember(existing) { mutableStateOf(existing?.note ?: "") }
    var confirmDelete by remember { mutableStateOf(false) }

    val amountCents = parseYuanToCents(amountText) ?: 0L
    val valid = amountCents > 0 && validDate(payDate)

    QuickSheet(
        onDismiss = onDismiss,
        title = if (isEdit) "编辑成本记录" else "添加成本记录",
        confirmText = if (isEdit) "保存修改" else "保存",
        confirmEnabled = valid,
        onConfirm = {
            val rec = (existing ?: CostRecord(id = newId(), orderId = order.id, createdAt = nowStamp())).copy(
                name = name.trim().ifBlank { "成本" },
                amountCents = amountCents,
                payDate = payDate,
                paid = paid,
                note = note.trim(),
            )
            if (isEdit) LedgerStore.updateCost(rec) else LedgerStore.addCost(rec)
            onToast(if (isEdit) "成本记录已更新" else "成本记录已添加")
            onDismiss()
        },
    ) {
        ZhileField(name, { name = it }, "成本名称", placeholder = "如：人工、材料、打样")
        ZhileField(
            value = amountText,
            onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' } },
            label = "成本金额（元）",
            placeholder = "0.00",
            keyboardType = KeyboardType.Decimal,
            trailing = "元",
        )
        ZhileDateField(if (paid) "支付日期" else "预计支付日期", payDate, { payDate = it })
        Segmented(
            options = listOf("已支付", "待支付"),
            selected = if (paid) 0 else 1,
            onSelect = { paid = it == 0 },
        )
        Text(
            "已支付计入实际成本与现金支出；待支付只计入预计利润，不算实际支出。",
            color = TextTertiary,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
        )
        ZhileField(note, { note = it }, "备注（选填）", singleLine = false, minLines = 2)
        if (isEdit && existing != null) {
            DangerButton("删除这条成本记录", { confirmDelete = true }, Modifier.fillMaxWidth())
        }
    }

    if (confirmDelete && existing != null) {
        ConfirmDialog(
            title = "删除这条成本记录？",
            message = "删除后订单成本按剩余记录重新计算。",
            onDismiss = { confirmDelete = false },
            onConfirm = {
                confirmDelete = false
                LedgerStore.softDeleteCost(existing.id)
                onToast("成本记录已删除")
                onDismiss()
            },
        )
    }
}

@Composable
private fun CommissionSheet(
    order: Order,
    existing: CommissionPayment?,
    defaultPayable: Long,
    onDismiss: () -> Unit,
    onToast: (String) -> Unit,
) {
    val isEdit = existing != null
    var amountText by remember(existing) {
        mutableStateOf(
            existing?.let { centsToPlain(it.amountCents) }
                ?: if (defaultPayable > 0) centsToPlain(defaultPayable) else "",
        )
    }
    var payDate by remember(existing) { mutableStateOf(existing?.payDate?.ifBlank { today() } ?: today()) }
    var note by remember(existing) { mutableStateOf(existing?.note ?: "") }
    var confirmDelete by remember { mutableStateOf(false) }

    val amountCents = parseYuanToCents(amountText) ?: 0L
    val valid = amountCents > 0 && validDate(payDate)

    QuickSheet(
        onDismiss = onDismiss,
        title = if (isEdit) "编辑佣金支付" else "支付佣金",
        confirmText = if (isEdit) "保存修改" else "确认支付",
        confirmEnabled = valid,
        onConfirm = {
            val rec = (existing ?: CommissionPayment(id = newId(), orderId = order.id, createdAt = nowStamp())).copy(
                amountCents = amountCents,
                payDate = payDate,
                note = note.trim(),
            )
            if (isEdit) LedgerStore.updateCommission(rec) else LedgerStore.addCommission(rec)
            onToast(if (isEdit) "佣金记录已更新" else "佣金支付已记录")
            onDismiss()
        },
    ) {
        if (!isEdit && defaultPayable > 0) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "剩余应付 ${fmtMoney(defaultPayable)}",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "填入全部",
                    color = Primary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { amountText = centsToPlain(defaultPayable) }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }
        }
        ZhileField(
            value = amountText,
            onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' } },
            label = "支付金额（元）",
            placeholder = "0.00",
            keyboardType = KeyboardType.Decimal,
            trailing = "元",
        )
        ZhileDateField("支付日期", payDate, { payDate = it })
        ZhileField(note, { note = it }, "备注（选填）", singleLine = false, minLines = 2)
        Text(
            "佣金按支付记录累计；未付清之前只在利润里计入应付佣金，不计入已付支出。",
            color = TextTertiary,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
        )
        if (isEdit && existing != null) {
            DangerButton("删除这条佣金记录", { confirmDelete = true }, Modifier.fillMaxWidth())
        }
    }

    if (confirmDelete && existing != null) {
        ConfirmDialog(
            title = "删除这条佣金记录？",
            message = "删除后佣金状态按剩余支付记录重新计算。",
            onDismiss = { confirmDelete = false },
            onConfirm = {
                confirmDelete = false
                LedgerStore.softDeleteCommission(existing.id)
                onToast("佣金记录已删除")
                onDismiss()
            },
        )
    }
}

@Composable
private fun RefundSheet(
    order: Order,
    existing: RefundRecord?,
    onDismiss: () -> Unit,
    onToast: (String) -> Unit,
) {
    val isEdit = existing != null
    var amountText by remember(existing) { mutableStateOf(existing?.let { centsToPlain(it.amountCents) } ?: "") }
    var date by remember(existing) { mutableStateOf(existing?.date?.ifBlank { today() } ?: today()) }
    var channel by remember(existing) { mutableStateOf(existing?.channel ?: "") }
    var note by remember(existing) { mutableStateOf(existing?.note ?: "") }
    var confirmDelete by remember { mutableStateOf(false) }

    val amountCents = parseYuanToCents(amountText) ?: 0L
    val valid = amountCents > 0 && validDate(date)

    QuickSheet(
        onDismiss = onDismiss,
        title = if (isEdit) "编辑退款记录" else "登记退款",
        confirmText = if (isEdit) "保存修改" else "确认退款",
        confirmEnabled = valid,
        onConfirm = {
            val rec = (existing ?: RefundRecord(id = newId(), orderId = order.id, createdAt = nowStamp())).copy(
                amountCents = amountCents,
                date = date,
                channel = channel.trim(),
                note = note.trim(),
            )
            if (isEdit) LedgerStore.updateRefund(rec) else LedgerStore.addRefund(rec)
            onToast(if (isEdit) "退款记录已更新" else "退款已登记")
            onDismiss()
        },
    ) {
        ZhileField(
            value = amountText,
            onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' } },
            label = "退款金额（元）",
            placeholder = "0.00",
            keyboardType = KeyboardType.Decimal,
            trailing = "元",
        )
        ZhileDateField("退款日期", date, { date = it })
        ZhileField(channel, { channel = it }, "退款渠道（选填）", placeholder = "如：微信、支付宝")
        ZhileField(note, { note = it }, "备注（选填）", singleLine = false, minLines = 2)
        Text(
            "登记退款后，订单资金状态变为「已退款」，不再计入已结清利润。",
            color = TextTertiary,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
        )
        if (isEdit && existing != null) {
            DangerButton("删除这条退款记录", { confirmDelete = true }, Modifier.fillMaxWidth())
        }
    }

    if (confirmDelete && existing != null) {
        ConfirmDialog(
            title = "删除这条退款记录？",
            message = "删除后资金状态将按剩余收款记录重新计算。",
            onDismiss = { confirmDelete = false },
            onConfirm = {
                confirmDelete = false
                LedgerStore.softDeleteRefund(existing.id)
                onToast("退款记录已删除")
                onDismiss()
            },
        )
    }
}
