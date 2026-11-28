package com.cleansms.app

import com.cleansms.app.data.Category
import com.cleansms.app.filter.Classifier
import org.junit.Assert.assertEquals
import org.junit.Test

class ClassifierTest {
    private fun c(addr: String, body: String, known: Boolean = false) = Classifier.classify(addr, body, known)

    @Test fun otp() {
        assertEquals(Category.OTP, c("30001234", "کد تایید ورود به دیجی‌کالا: ۴۸۲۱۳"))
        assertEquals(Category.OTP, c("Bank Melli", "رمز یکبار مصرف شما: 123456"))
        assertEquals(Category.OTP, c("98100020", "رمز پویا: 5589123\nمبلغ: 1,200,000 ریال"))
        assertEquals(Category.OTP, c("Google", "G-482913 is your verification code"))
        assertEquals(Category.OTP, c("5000123", "کد ورود شما به اسنپ 7788 می‌باشد"))
    }

    @Test fun bank() {
        assertEquals(Category.BANK, c("98100020", "برداشت:1,500,000\nمانده:12,340,500\n1405/09/05-12:30"))
        assertEquals(Category.BANK, c("Bank Saman", "واریز 5,000,000 ریال به حساب شما انجام شد. مانده: 7,000,000"))
        assertEquals(Category.BANK, c("30008888", "خرید از پوز 250,000 ریال کارت 6037***1234 موفق"))
    }

    @Test fun promo() {
        assertEquals(Category.PROMO, c("30005001", "فروش ویژه جمعه سیاه! تا 70% تخفیف همین حالا کلیک کنید https://x.ir لغو11"))
        assertEquals(Category.PROMO, c("20001111", "ثبت نام دوره آموزشی برنامه نویسی مشاوره رایگان تماس بگیرید 02112345678 لغو 11"))
        assertEquals(Category.PROMO, c("50001234", "به مناسبت ولادت تخفیف ویژه در فروشگاه ما"))
        assertEquals(Category.PROMO, c("30009999", "وام 100 میلیونی بدون ضامن و بدون سود، ثبت نام کنید"))
        assertEquals(Category.PROMO, c("Bank Melli", "جشنواره خرید با کارت هدیه، فرصت محدود! https://bank.ir"))
        assertEquals(Category.PROMO, c("30001234", "کد تخفیف 12345 برای شما فعال شد"))
        assertEquals(Category.PROMO, c("09121234567", "تخفیف ویژه عید! همین حالا کلیک کنید https://shop.ir"))
    }

    @Test fun other() {
        assertEquals(Category.OTHER, c("30001234", "سفارش شما ارسال شد. کد رهگیری پست: 24501234567890123456"))
        assertEquals(Category.OTHER, c("Irancell", "مانده اعتبار شما 12,000 ریال است."))
    }

    @Test fun personal() {
        assertEquals(Category.PERSONAL, c("09123456789", "سلام کجایی؟"))
        assertEquals(Category.PERSONAL, c("+989123456789", "فردا ساعت ۵ می‌بینمت"))
        assertEquals(Category.PERSONAL, c("Alice", "hi", known = true))
    }
}
