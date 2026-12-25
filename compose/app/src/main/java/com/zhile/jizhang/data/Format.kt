package com.zhile.jizhang.data

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** 今天日期 yyyy-MM-dd（设备时区） */
fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

/** 当前时间 yyyy-MM-dd HH:mm（设备时区） */
fun nowStamp(): String = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())

/** 元字符串转分（四舍五入到分），非法返回 null */
fun parseYuanToCents(text: String): Long? {
    val t = text.trim().replace("¥", "").replace("￥", "").replace(",", "").replace(" ", "")
    if (t.isEmpty() || t == "-" || t == ".") return null
    return try {
        BigDecimal(t).movePointRight(2).setScale(0, RoundingMode.HALF_UP).toLong()
    } catch (_: Exception) {
        null
    }
}

/** 元（Double）转分 */
fun yuanToCents(yuan: Double): Long =
    BigDecimal.valueOf(yuan).movePointRight(2).setScale(0, RoundingMode.HALF_UP).toLong()

/** 分转元字符串（无 ¥、无多余 0），用于回填输入框 */
fun centsToPlain(cents: Long): String {
    if (cents == 0L) return "0"
    return BigDecimal.valueOf(cents).movePointLeft(2).stripTrailingZeros().toPlainString()
}

/** 分转带千分位金额，如 ¥1,234.50（整数省略 .00） */
fun fmtMoney(cents: Long): String {
    val bd = BigDecimal.valueOf(cents).movePointLeft(2)
    val neg = bd.signum() < 0
    val abs = bd.abs().setScale(2, RoundingMode.HALF_UP)
    val intPart = abs.toBigInteger().toString()
    val dec = abs.subtract(BigDecimal(abs.toBigInteger())).movePointRight(2).toBigInteger().toString().padStart(2, '0')
    val sb = StringBuilder()
    intPart.reversed().forEachIndexed { i, c ->
        if (i > 0 && i % 3 == 0) sb.append(',')
        sb.append(c)
    }
    val grouped = sb.reverse().toString()
    val decPart = if (dec == "00") "" else ".$dec"
    return (if (neg) "-" else "") + "¥" + grouped + decPart
}

/** 金额数字部分（不带 ¥），用于紧凑展示 */
fun fmtMoneyPlain(cents: Long): String = fmtMoney(cents).removePrefix("¥")

/** 比例转文本，如 40% / 12.5% */
fun fmtRate(rate: Double): String =
    BigDecimal.valueOf(rate).stripTrailingZeros().toPlainString() + "%"

/** 比例回填文本（去掉百分号） */
fun rateEditText(rate: Double): String =
    BigDecimal.valueOf(rate).stripTrailingZeros().toPlainString()

/** 解析 yyyy-MM-dd 为该日期零点毫秒；utc=true 时按 UTC（Material3 DatePicker 用） */
fun dateToMillis(date: String, utc: Boolean = true): Long? {
    if (date.isBlank()) return null
    return try {
        val f = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        if (utc) f.timeZone = TimeZone.getTimeZone("UTC")
        f.isLenient = false
        f.parse(date)?.time
    } catch (_: Exception) {
        null
    }
}

/** 毫秒转 yyyy-MM-dd；utc=true 时按 UTC */
fun millisToDate(ms: Long, utc: Boolean = true): String {
    val f = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    if (utc) f.timeZone = TimeZone.getTimeZone("UTC")
    return f.format(Date(ms))
}

fun validDate(date: String): Boolean = dateToMillis(date) != null

/** 把可能不规范的日期文本规范为 yyyy-MM-dd，失败返回 fallback */
fun normDateOr(text: String, fallback: String): String {
    val t = text.trim()
    if (t.length >= 10 && validDate(t.take(10))) return t.take(10)
    return fallback
}

/** 日期加减天数（设备时区），用于展示天数差等 */
fun daysBetween(start: String, end: String): Long? {
    val s = dateToMillis(start) ?: return null
    val e = dateToMillis(end) ?: return null
    return (e - s) / (24L * 3600L * 1000L)
}

/** 取日期所在月份 yyyy-MM，非法返回空串 */
fun monthOf(date: String): String = if (date.length >= 7 && date[4] == '-') date.take(7) else ""

/** 当前月份 yyyy-MM */
fun currentMonth(): String = today().take(7)

/** date 是否在 [start, end] 内；空的边界视为不限 */
fun dateInRange(date: String, start: String, end: String): Boolean {
    if (start.isNotBlank() && date < start) return false
    if (end.isNotBlank() && date > end) return false
    return true
}
