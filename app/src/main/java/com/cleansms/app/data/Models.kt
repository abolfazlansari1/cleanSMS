package com.cleansms.app.data

enum class Group { IMPORTANT, OTHER, SPAM, BLOCKED }

enum class Category(val group: Group) {
    PERSONAL(Group.IMPORTANT),
    BANK(Group.IMPORTANT),
    OTP(Group.IMPORTANT),
    OTHER(Group.OTHER),
    PROMO(Group.SPAM),
    BLOCKED(Group.BLOCKED)
}

object SmsType {
    const val INBOX = 1
    const val SENT = 2
    const val DRAFT = 3
    const val OUTBOX = 4
    const val FAILED = 5
    const val QUEUED = 6
    fun isInbound(t: Int) = t == INBOX
}

data class Sms(
    val id: Long,
    val threadId: Long,
    val address: String,
    val body: String,
    val date: Long,
    val type: Int,
    val read: Boolean,
    val status: Int
) {
    val inbound get() = type == SmsType.INBOX
}

data class Conversation(
    val key: String,
    val address: String,
    val title: String,
    val group: Group,
    val last: Sms,
    val lastCategory: Category,
    val unread: Int,
    val isContact: Boolean
)

data class Settings(
    val notifyOther: Boolean = true,
    val notifySpam: Boolean = false,
    val spamKeywords: String = "",
    val importantKeywords: String = "",
    val simSubId: Int = -1
)
