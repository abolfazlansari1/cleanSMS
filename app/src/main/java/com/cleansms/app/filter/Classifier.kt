package com.cleansms.app.filter

import com.cleansms.app.data.Category
import com.cleansms.app.data.Group
import com.cleansms.app.util.Phone
import com.cleansms.app.util.normalizeText

object Classifier {

    // Keywords are matched against the text with all spaces removed, so write them without spaces.
    private val promoWords: List<Pair<String, Int>> = listOf(
        "کدتخفیف" to 4, "تخفیف" to 3, "جشنواره" to 3, "قرعهکشی" to 3, "برندهشدید" to 3, "برندهی" to 2,
        "فروشویژه" to 3, "پیشنهادویژه" to 3, "همینحالا" to 3, "همینامروز" to 2, "رایگان" to 2, "هدیه" to 2,
        "ثبتنام" to 2, "ثبتنامکنید" to 2, "عضوشوید" to 3, "عضویت" to 2, "فرصت" to 2, "جایزه" to 2, "کمپین" to 2,
        "مسابقه" to 2, "فقطتا" to 2, "مهلت" to 2, "محدود" to 1, "ویژه" to 1, "بستهاینترنت" to 2, "اینترنتهدیه" to 3,
        "شارژهدیه" to 3, "کشبک" to 2, "cashback" to 2, "کلیککنید" to 3, "کلیک" to 1, "نصباپلیکیشن" to 3,
        "دانلودکنید" to 3, "دانلود" to 1, "اپلیکیشن" to 1, "جهتلغو" to 3, "برایلغو" to 3, "پیامکتبلیغاتی" to 4,
        "تبلیغ" to 2, "حراج" to 3, "کوپن" to 2, "گارانتی" to 1,
        "مشاوره" to 2, "تماسبگیرید" to 2, "جهتاطلاعاتبیشتر" to 2, "اطلاعاتبیشتر" to 2, "دورهآموزشی" to 2,
        "دورهی" to 1, "کارگاه" to 2, "همایش" to 2, "وبینار" to 2, "افتتاح" to 2, "شعبهجدید" to 2,
        "بهمناسبت" to 2, "عیدسعید" to 2, "کانال" to 2, "اینستاگرام" to 3, "تلگرام" to 2, "پیجما" to 3,
        "شانس" to 2, "آگهی" to 2, "بدونضامن" to 3, "بدونسود" to 3, "تسهیلات" to 2, "قسطی" to 2, "اقساط" to 1,
        "درصدی" to 1, "هزارتومان" to 1, "میلیونتومان" to 1, "ارزانتر" to 2, "پرفروش" to 2, "جدیدترین" to 2,
        "discount" to 3, "sale" to 2, "promo" to 3, "unsubscribe" to 3, "offer" to 2, "free" to 2,
        "bonus" to 2, "clickhere" to 3
    )

    private val cancelRegex = Regex("لغو\\s*11")
    private val linkRegex = Regex("(https?://|www\\.|bit\\.ly|t\\.me/|\\b[a-z0-9-]+\\.(ir|com|net|org|me|co|app)\\b)")
    private val emojiRegex = Regex("[\\x{1F300}-\\x{1FAFF}\\u2600-\\u27BF]")
    private val amountRegex = Regex("[0-9]{1,3}(,[0-9]{3})+")

    private val bankCore = listOf(
        "برداشت", "واریز", "مانده", "موجودی", "تراکنش", "خریدازپوز", "خریداز", "انتقالوجه",
        "پایا", "ساتنا", "شبا", "کارمزد", "withdraw", "deposit", "balance", "debit"
    )

    private val bankWords: List<Pair<String, Int>> = listOf(
        "مانده" to 2, "موجودی" to 2, "برداشت" to 2, "واریز" to 2, "انتقال" to 1, "تراکنش" to 2,
        "کارت" to 1, "حساب" to 1, "پرداخت" to 1, "خرید" to 1, "بانک" to 1, "ریال" to 2, "مبلغ" to 1,
        "شبا" to 2, "پایا" to 2, "ساتنا" to 2, "قسط" to 1, "کارمزد" to 1, "بدهکار" to 1,
        "بستانکار" to 1, "شاپرک" to 1, "پوز" to 1, "سپرده" to 1, "تومان" to 1,
        "balance" to 2, "debit" to 2, "withdraw" to 2, "deposit" to 2, "transaction" to 2
    )

    private val operatorWords = listOf(
        "ایرانسل", "همراهاول", "رایتل", "مانداعتبار", "اعتبارشما", "اعتبارسیمکارت", "بستهاینترنت", "شارژ"
    )

    private val bankSenders = listOf(
        "melli", "mellat", "saman", "pasargad", "parsian", "tejarat", "sepah", "refah", "keshavarzi",
        "maskan", "sina", "ayandeh", "blu", "bank", "sadad", "shaparak", "bsi", "ansar",
        "eghtesad", "novin", "resalat", "iranzamin", "karafarin", "ghavamin",
        "بانک", "ملی", "ملت", "سامان", "پاسارگاد", "پارسیان", "تجارت", "سپه", "رفاه", "کشاورزی",
        "مسکن", "سینا", "آینده", "بلو", "سداد", "صادرات", "انصار"
    )

    private val otpStrong = listOf(
        "رمزیکبار", "رمزپویا", "رمزدوم", "رمزورود", "رمزموقت", "رمزتایید", "رمزتأیید",
        "کدتایید", "کدتأیید", "کدورود", "کدفعالسازی", "کدامنیتی", "کداحراز", "کدیکبار", "کداعتبارسنجی",
        "کدبازیابی", "verification", "otp", "one-time", "onetime", "passcode", "securitycode", "logincode",
        "codeis", "yourcode", "confirmationcode", "authcode"
    )

    private val codeRegex = Regex("(?<![0-9,.])[0-9]{4,8}(?![0-9,])")
    private val rahRegex = Regex("رمز[^0-9\\n]{0,6}[0-9]{4,8}")

    fun promoScore(compact: String, original: String): Int {
        var s = 0
        for ((w, v) in promoWords) if (compact.contains(w)) s += v
        if (linkRegex.containsMatchIn(original)) s += 2
        if (emojiRegex.containsMatchIn(original)) s += 2
        if (original.length > 250) s += 1
        if (original.count { it == '!' || it == '❗' } >= 2) s += 1
        return s
    }

    private fun bankScore(compact: String, original: String): Int {
        var s = 0
        for ((w, v) in bankWords) if (compact.contains(w)) s += v
        if (amountRegex.containsMatchIn(original)) s += 1
        return s
    }

    fun otpCode(body: String): String? {
        val n = normalizeText(body)
        val compact = n.replace(" ", "")
        if (!isOtpText(n, compact)) return null
        return codeRegex.find(n)?.value
    }

    private fun isOtpText(n: String, compact: String): Boolean {
        if (n.length > 400) return false
        if (!codeRegex.containsMatchIn(n)) return false
        if (otpStrong.any { compact.contains(it) }) return true
        if (rahRegex.containsMatchIn(n)) return true
        return false
    }

    private fun keywordsHit(compact: String, csv: String): Boolean {
        if (csv.isBlank()) return false
        return csv.split(',', '،', '\n')
            .map { normalizeText(it).replace(" ", "") }
            .filter { it.isNotEmpty() }
            .any { compact.contains(it) }
    }

    /** [known] = saved contact, or someone the user has already written to. */
    fun classify(
        address: String,
        body: String,
        known: Boolean,
        spamKeywords: String = "",
        importantKeywords: String = ""
    ): Category {
        if (known) return Category.PERSONAL
        val n = normalizeText(body)
        val compact = n.replace(" ", "")
        if (keywordsHit(compact, importantKeywords)) return Category.PERSONAL
        if (keywordsHit(compact, spamKeywords)) return Category.PROMO

        if (cancelRegex.containsMatchIn(n)) return Category.PROMO
        val promo = promoScore(compact, n)
        if (isOtpText(n, compact) && promo < 3) return Category.OTP

        if (Phone.isIranMobile(address)) {
            return if (promo >= 4) Category.PROMO else Category.PERSONAL
        }

        if (promo >= 3) return Category.PROMO

        var bank = bankScore(compact, n)
        val sender = normalizeText(address).replace(" ", "")
        if (Phone.hasLetters(address) && bankSenders.any { sender.contains(it) }) bank += 2
        val core = bankCore.any { compact.contains(it) }
        val operator = operatorWords.any { compact.contains(it) }
        if (core && !operator && bank >= 3) return Category.BANK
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
