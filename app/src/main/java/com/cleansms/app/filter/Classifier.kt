package com.cleansms.app.filter

import com.cleansms.app.data.Category
import com.cleansms.app.data.Group
import com.cleansms.app.util.Phone
import com.cleansms.app.util.normalizeText

object Classifier {

    // Keywords are matched against the text with all spaces removed, so write them without spaces.
    private val promoWords: List<Pair<String, Int>> = listOf(
        "لغو11" to 4, "لغو۱۱" to 4,
        "کدتخفیف" to 4, "تخفیف" to 3, "جشنواره" to 3, "قرعهکشی" to 3, "برندهشدید" to 3, "برندهی" to 2,
        "فروشویژه" to 3, "پیشنهادویژه" to 3, "همینحالا" to 3, "همینامروز" to 2, "رایگان" to 2, "هدیه" to 2,
        "ثبتنامکنید" to 3, "عضوشوید" to 3, "عضویتدر" to 2, "فرصت" to 2, "جایزه" to 2, "کمپین" to 2,
        "مسابقه" to 2, "فقطتا" to 2, "محدود" to 1, "ویژه" to 1, "بستهاینترنت" to 2, "اینترنتهدیه" to 3,
        "شارژهدیه" to 3, "کشبک" to 2, "cashback" to 2, "کلیککنید" to 3, "نصباپلیکیشن" to 3, "دانلودکنید" to 3,
        "اپلیکیشن" to 1, "جهتلغو" to 3, "برایلغو" to 3, "پیامکتبلیغاتی" to 4, "تبلیغ" to 2,
        "اعطایوام" to 2, "فروشاقساطی" to 2, "حراج" to 3, "کوپن" to 2, "گارانتی" to 1,
        "discount" to 3, "sale" to 2, "promo" to 3, "unsubscribe" to 3, "offer" to 2, "win" to 1, "free" to 2,
        "bonus" to 2, "clickhere" to 3
    )

    private val linkRegex = Regex("(https?://|www\\.|bit\\.ly|t\\.me/|\\b[a-z0-9-]+\\.(ir|com|net|org|me|co|app)\\b)")

    private val bankWords: List<Pair<String, Int>> = listOf(
        "مانده" to 2, "موجودی" to 2, "برداشت" to 2, "واریز" to 2, "انتقال" to 1, "تراکنش" to 2,
        "کارت" to 1, "حساب" to 1, "پرداخت" to 1, "خرید" to 1, "بانک" to 1, "ریال" to 2, "مبلغ" to 1,
        "شبا" to 2, "پایا" to 2, "ساتنا" to 2, "قسط" to 1, "چک" to 1, "کارمزد" to 1, "بدهکار" to 1,
        "بستانکار" to 1, "مسدود" to 1, "شاپرک" to 1, "پوز" to 1, "کدشعبه" to 1, "سپرده" to 1, "وام" to 1,
        "balance" to 2, "debit" to 2, "credit" to 1, "withdraw" to 2, "deposit" to 2, "transaction" to 2
    )

    private val bankSenders = listOf(
        "melli", "mellat", "saman", "pasargad", "parsian", "tejarat", "sepah", "refah", "keshavarzi",
        "maskan", "shahr", "sina", "ayandeh", "dey", "blu", "bank", "sadad", "shaparak", "bsi", "ansar",
        "gardeshgari", "eghtesad", "novin", "mehr", "resalat", "iranzamin", "karafarin", "ghavamin",
        "بانک", "ملی", "ملت", "سامان", "پاسارگاد", "پارسیان", "تجارت", "سپه", "رفاه", "کشاورزی",
        "مسکن", "شهر", "سینا", "آینده", "بلو", "سداد", "صادرات", "انصار"
    )

    private val otpStrong = listOf(
        "رمزیکبار", "رمزپویا", "رمزدوم", "رمزورود", "رمزعبور", "رمزموقت", "رمزتایید", "رمزتأیید",
        "کدتایید", "کدتأیید", "کدورود", "کدفعالسازی", "کدامنیتی", "کداحراز", "کدیکبار", "کداعتبارسنجی",
        "کدبازیابی", "verification", "otp", "one-time", "onetime", "passcode", "securitycode", "logincode",
        "codeis", "yourcode", "confirmationcode", "authcode"
    )

    private val otpNeg = listOf("رهگیری", "پیگیری", "پستی", "کدملی", "تخفیف", "سفارش", "مرسوله", "کدشعبه", "کدکالا")

    private val codeRegex = Regex("(?<![0-9,.])[0-9]{4,8}(?![0-9,])")
    private val weakCodeRegex = Regex("(کد|code)[^0-9\\n]{0,20}[0-9]{4,8}")
    private val rahRegex = Regex("رمز[^0-9\\n]{0,6}[0-9]{4,8}")

    fun promoScore(compact: String, original: String): Int {
        var s = 0
        for ((w, v) in promoWords) if (compact.contains(w)) s += v
        if (linkRegex.containsMatchIn(original)) s += 2
        return s
    }

    private fun bankScore(compact: String, original: String): Int {
        var s = 0
        for ((w, v) in bankWords) if (compact.contains(w)) s += v
        if (Regex("[0-9]{1,3}(,[0-9]{3})+").containsMatchIn(original)) s += 1
        return s
    }

    fun otpCode(body: String): String? {
        val n = normalizeText(body)
        val compact = n.replace(" ", "")
        if (!isOtpText(n, compact)) return null
        return codeRegex.find(n)?.value
    }

    private fun isOtpText(n: String, compact: String): Boolean {
        if (!codeRegex.containsMatchIn(n)) return false
        if (otpStrong.any { compact.contains(it) }) return true
        if (rahRegex.containsMatchIn(n)) return true
        if (weakCodeRegex.containsMatchIn(n) && otpNeg.none { compact.contains(it) }) return true
        return false
    }

    private fun keywordsHit(compact: String, csv: String): Boolean {
        if (csv.isBlank()) return false
        return csv.split(',', '،', '\n')
            .map { normalizeText(it).replace(" ", "") }
            .filter { it.isNotEmpty() }
            .any { compact.contains(it) }
    }

    fun classify(
        address: String,
        body: String,
        isContact: Boolean,
        spamKeywords: String = "",
        importantKeywords: String = ""
    ): Category {
        if (isContact) return Category.PERSONAL
        val n = normalizeText(body)
        val compact = n.replace(" ", "")
        if (keywordsHit(compact, importantKeywords)) return Category.PERSONAL
        if (keywordsHit(compact, spamKeywords)) return Category.PROMO

        val promo = promoScore(compact, n)
        if (isOtpText(n, compact) && promo < 3) return Category.OTP

        if (Phone.isIranMobile(address)) {
            return if (promo >= 5) Category.PROMO else Category.PERSONAL
        }

        var bank = bankScore(compact, n)
        val sender = normalizeText(address).replace(" ", "")
        if (Phone.hasLetters(address) && bankSenders.any { sender.contains(it) }) bank += 2
        if (promo >= 3) return Category.PROMO
        if (bank >= 3) return Category.BANK
        return Category.OTHER
    }

    /** Applies a user's per-sender rule on top of the automatic category. */
    fun applyRule(auto: Category, rule: Group?): Category {
        if (rule == null) return auto
        if (rule == Group.BLOCKED) return Category.BLOCKED
        if (auto.group == rule) return auto
        return when (rule) {
            Group.IMPORTANT -> Category.PERSONAL
            Group.OTHER -> Category.OTHER
            Group.SPAM -> Category.PROMO
            Group.BLOCKED -> Category.BLOCKED
        }
    }
}
