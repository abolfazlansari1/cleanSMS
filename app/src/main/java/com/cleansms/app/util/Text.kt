package com.cleansms.app.util

import java.util.Calendar

private const val FA_DIGITS = "۰۱۲۳۴۵۶۷۸۹"

/** Latin digits -> Persian digits (for UI strings only). */
fun fa(s: String): String {
    val sb = StringBuilder(s.length)
    for (c in s) sb.append(if (c in '0'..'9') FA_DIGITS[c - '0'] else c)
    return sb.toString()
}

fun fa(n: Int): String = fa(n.toString())

/** Persian/Arabic digits -> Latin, Arabic letters -> Persian, ZWNJ -> space. */
fun normalizeText(s: String): String {
    val sb = StringBuilder(s.length)
    for (c in s) {
        when (c) {
            in '۰'..'۹' -> sb.append('0' + (c - '۰'))
            in '٠'..'٩' -> sb.append('0' + (c - '٠'))
            'ي', 'ى' -> sb.append('ی')
            'ك' -> sb.append('ک')
            '‌', '‏', '‎' -> sb.append(' ')
            'ـ', 'ً', 'ٌ', 'ٍ', 'َ', 'ُ', 'ِ', 'ّ', 'ْ' -> {}
            else -> sb.append(c)
        }
    }
    return sb.toString().lowercase()
}

object Phone {
    private val iranMobile = Regex("^(0098|98|0)?9\\d{9}$")

    private fun digits(s: String): String {
        val n = normalizeText(s)
        return n.filter { it in '0'..'9' }
    }

    fun hasLetters(address: String) = address.any { it.isLetter() }

    fun isIranMobile(address: String): Boolean {
        if (hasLetters(address)) return false
        return iranMobile.matches(digits(address))
    }

    /** Stable key used to group messages of the same sender. */
    fun key(address: String): String {
        val a = address.trim()
        if (a.isEmpty()) return "unknown"
        if (hasLetters(a)) return normalizeText(a)
        val d = digits(a)
        if (isIranMobile(a)) return d.takeLast(10)
        return if (d.length >= 10) d.takeLast(10) else d
    }

    fun display(address: String): String {
        val a = address.trim()
        if (a.isEmpty()) return "ناشناس"
        if (isIranMobile(a)) return "0" + key(a)
        return a
    }

    /** True when it makes sense to reply to this sender with an SMS. */
    fun canReply(address: String): Boolean {
        val a = address.trim()
        if (a.isEmpty() || hasLetters(a)) return false
        return digits(a).length >= 3
    }
}

object Jalali {
    private fun toJalali(gy: Int, gm: Int, gd: Int): IntArray {
        val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) + ((gy2 + 399) / 400) + gd + gdm[gm - 1]
        var jy = -1595 + (33 * (days / 12053))
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm: Int
        val jd: Int
        if (days < 186) {
            jm = 1 + days / 31
            jd = 1 + days % 31
        } else {
            jm = 7 + (days - 186) / 30
            jd = 1 + (days - 186) % 30
        }
        return intArrayOf(jy, jm, jd)
    }

    private val months = arrayOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
    )

    private fun ymd(t: Long): IntArray {
        val c = Calendar.getInstance().apply { timeInMillis = t }
        return toJalali(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    fun time(t: Long): String {
        val c = Calendar.getInstance().apply { timeInMillis = t }
        return fa("%02d:%02d".format(c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE)))
    }

    private fun startOfDay(t: Long): Long {
        val c = Calendar.getInstance().apply { timeInMillis = t }
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    fun dayLabel(t: Long, now: Long = System.currentTimeMillis()): String {
        val diffDays = ((startOfDay(now) - startOfDay(t)) / 86_400_000L).toInt()
        if (diffDays == 0) return "امروز"
        if (diffDays == 1) return "دیروز"
        val a = ymd(t)
        val b = ymd(now)
        return if (a[0] == b[0]) fa("${a[2]} ${months[a[1] - 1]}") else fa("${a[2]} ${months[a[1] - 1]} ${a[0]}")
    }

    /** Short label for conversation lists. */
    fun listLabel(t: Long, now: Long = System.currentTimeMillis()): String {
        val diffDays = ((startOfDay(now) - startOfDay(t)) / 86_400_000L).toInt()
        if (diffDays == 0) return time(t)
        if (diffDays == 1) return "دیروز"
        val a = ymd(t)
        val b = ymd(now)
        return if (a[0] == b[0]) fa("${a[2]} ${months[a[1] - 1]}") else fa("%d/%02d/%02d".format(a[0], a[1], a[2]))
    }
}
