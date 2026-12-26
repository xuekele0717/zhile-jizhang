package com.zhile.jizhang.data

/**
 * 生成「派单文案」：与用户群里常用格式保持一致（中文冒号，不带空格）。
 * 价格/成本/交付日期/类型/归属/群名/序号均取自订单与所属项目。
 */
fun buildDispatchText(order: Order, project: Project?, account: Account?): String {
    val group = order.groupName.ifBlank { order.id }.trim()
    val category = order.category.ifBlank { project?.category.orEmpty() }.trim().ifBlank { "其它" }
    val deliver = formatDispatchDeadline(order.deliveredAt)
    val cost = fmtMoneyNoGroup(order.expectedCostCents)
    val price = fmtMoneyNoGroup(order.contractCents)
    val type = when (category) {
        "机械设计", "土木工程", "数媒" -> "课设"
        else -> category
    }
    val owner = account?.name?.trim().orEmpty()
    return buildString {
        appendLine("（派单文案）")
        appendLine("序号：${orderSeqOf(order, project)}")
        appendLine("群名：$group")
        appendLine("专业：$category")
        appendLine("交付时间：$deliver")
        appendLine("成本：$cost")
        appendLine("总款价格：$price")
        appendLine("类型：$type")
        appendLine("归属：$owner")
    }
}

/** 序号：优先取订单编号 ZLNN-P7-... 中的 P 数字；其次项目编号；最后订单编号 */
private fun orderSeqOf(order: Order, project: Project?): String {
    val fromOrder = Regex("P(\\d+)", RegexOption.IGNORE_CASE).find(order.id)?.groupValues?.get(1)
    if (!fromOrder.isNullOrBlank()) return fromOrder
    val fromProject = Regex("P(\\d+)", RegexOption.IGNORE_CASE).find(project?.code.orEmpty())?.groupValues?.get(1)
    if (!fromProject.isNullOrBlank()) return fromProject
    return order.id
}

/**
 * 交付时间：把订单交付日期写成「12月28日22点前」。
 * 日期格式 yyyy-MM-dd；也兼容已写成「12月28号22点前」的文字。
 */
fun formatDispatchDeadline(raw: String): String {
    val s = raw.trim()
    if (s.isBlank()) return "待定"
    val m = Regex("(\\d{4})-(\\d{1,2})-(\\d{1,2})").find(s)
    if (m != null) {
        val month = m.groupValues[2].toInt()
        val day = m.groupValues[3].toInt()
        val rest = s.substring(m.range.last + 1).trim().trimStart(' ', 'T')
        val t = Regex("(\\d{1,2}):(\\d{2})").find(rest)
        if (t != null) {
            val hh = t.groupValues[1].toInt()
            val mm = t.groupValues[2]
            if (hh > 0 || mm != "00") return "${month}月${day}日${hh}点${if (mm == "00") "" else mm + "分"}前"
            return "${month}月${day}日22点前"
        }
        val direct = Regex("(\\d{1,2})点(\\d{1,2})?分?").find(rest)
        if (direct != null) {
            val minute = direct.groupValues[2]
            return "${month}月${day}日${direct.groupValues[1]}点${if (minute.isBlank() || minute == "00") "" else minute + "分"}前"
        }
        // 没有具体时间：按惯例写 22 点前
        return "${month}月${day}日22点前"
    }
    // 已经是「12月28号22点前」之类的写法，原样返回
    return s
}

private fun fmtMoneyNoGroup(cents: Long): String {
    val yuan = cents / 100.0
    return if (yuan == yuan.toLong().toDouble()) yuan.toLong().toString() else String.format("%.2f", yuan)
}

/** 课设确认需求单：按 1~8 的固定条目生成，空项写「无」 */
fun buildRequirementText(order: Order): String {
    val map = HashMap<Int, String>()
    order.requirement.lines().forEach { line ->
        val m = Regex("^\\s*(\\d+)[.、：:]\\s*(.*)$").find(line) ?: return@forEach
        map[m.groupValues[1].toInt()] = m.groupValues[2].trim()
    }
    val labels = listOf(
        1 to "学校+专业",
        2 to "题目",
        3 to "什么时候交",
        4 to "要做什么",
        5 to "软件+版本",
        6 to "老师特别要求",
        7 to "任务书和格式模板",
        8 to "交付内容",
    )
    return buildString {
        append("【课设确认需求单】")
        labels.forEach { (i, label) ->
            append("\n$i.$label：${map[i].orEmpty().ifBlank { "无" }}")
        }
    }
}

/** 课设确认需求单模板（带说明）——先发给顾客，里面是填写说明 */
const val REQUIREMENT_TEMPLATE_TEXT = """【课设确认需求单模板】
1.学校+专业：
2.题目（照任务书原文抄）：
3.什么时候交：（常规3天/加急）
4.要做什么：任务书 / 论文 / 图纸 / 仿真 / 代码 / PPT（要的打√）
5.软件+版本:（机械写SolidWorks、UG，土木写CAD、天正、Revit，数媒写PR、AE、C4D，其他要求自行补充）：
6.老师特别要求（字数、查重、格式都写这）：
7.任务书和格式模板作为附件所有文件重发一次
8.交付内容：
①装配图A0一张，dwg
②零件图A3一张，dwg
③设计计算说明书一份，Word"""

/** 课设确认需求单（空白，顾客按上面的模板填完发回） */
const val REQUIREMENT_TEMPLATE_HEADER = "【课设确认需求单】"
const val REQUIREMENT_TEMPLATE_BODY = """1.学校+专业：
2.题目：
3.什么时候交：
4.要做什么：
5.软件+版本：
6.老师特别要求：
7.任务书和格式模板（附件）
8.交付内容：
①②③"""

/** 复制需求单模板：模板 + 确认单两段一起（先模板，后确认单） */
fun buildTemplateRequirementText(): String =
    REQUIREMENT_TEMPLATE_TEXT + "\n" + REQUIREMENT_TEMPLATE_HEADER + "\n" + REQUIREMENT_TEMPLATE_BODY

/** 自动生成的课设确认需求单：只从这一单自己的信息按固定规律拼出来 */
fun buildAutoRequirementText(order: Order, project: Project?): String {
    val raw = listOf(project?.name, project?.category, order.name, order.category, order.id).joinToString(" ")
    val school = Regex("[\\u4e00-\\u9fa5]{2,12}(?:大学|学院)").find(raw)?.value.orEmpty()
    val major = Regex("[\\u4e00-\\u9fa5]{2,10}(?:工程|设计|学|专业)").find(raw)?.value.orEmpty()
    val schoolMajor = listOf(school, major).filter { it.isNotBlank() }.joinToString(" ")
    val category = order.category.ifBlank { project?.category.orEmpty() }.trim()
    val title = order.name.trim().ifBlank { project?.name.orEmpty().trim() }.ifBlank {
        val code = project?.code.orEmpty()
        if (code.isNotBlank()) project?.name.orEmpty().removePrefix(code).trim() else ""
    }.ifBlank { category }
    val deadline = formatDispatchDeadline(order.deliveredAt).replace("前", "")
    val software = when {
        Regex("solidworks|sw|catia|ug|creo|proe", RegexOption.IGNORE_CASE).containsMatchIn(raw) -> "SolidWorks 等三维软件"
        category.contains("机械") -> "SolidWorks 建模 + PPT 说明"
        category.contains("土木") || category.contains("结构") -> "AutoCAD / PKPM 出图 + 计算书"
        category.contains("数媒") -> "按题目要求出成品 + 说明"
        else -> "无"
    }
    val content = when {
        category.isNotBlank() -> "$category 图纸/建模文件 + 说明文档 + 源文件"
        else -> "无"
    }
    return buildString {
        append(REQUIREMENT_TEMPLATE_HEADER)
        append("\n1.学校+专业：${schoolMajor.ifBlank { "无" }}")
        append("\n2.题目：${title.ifBlank { "无" }}")
        append("\n3.什么时候交：${deadline.ifBlank { "无" }}")
        append("\n4.要做什么：${if (category.isNotBlank()) "${category}课程设计" else "无"}")
        append("\n5.软件+版本：$software")
        append("\n6.老师特别要求：无")
        append("\n7.任务书和格式模板：无")
        append("\n8.交付内容：$content")
    }
}

/** 空白课设确认需求单（模板），直接复制给顾客填写 */

/** 把用户粘贴的需求单文本规范成 1~8 行（方便再次复制与编辑） */
fun normalizeRequirementText(text: String): String {
    val map = HashMap<Int, String>()
    text.lines().forEach { line ->
        val m = Regex("^\\s*(\\d+)[.、：:]\\s*(.*)$").find(line) ?: return@forEach
        map[m.groupValues[1].toInt()] = m.groupValues[2].trim()
    }
    val labels = listOf(
        1 to "学校+专业",
        2 to "题目",
        3 to "什么时候交",
        4 to "要做什么",
        5 to "软件+版本",
        6 to "老师特别要求",
        7 to "任务书和格式模板",
        8 to "交付内容",
    )
    return labels.joinToString("\n") { (i, label) -> "$i.$label：${map[i].orEmpty()}" }
}
