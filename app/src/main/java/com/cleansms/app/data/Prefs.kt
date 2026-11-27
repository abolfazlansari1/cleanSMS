package com.cleansms.app.data

import android.content.Context

class Prefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("cleansms", Context.MODE_PRIVATE)
    private val rulesSp = context.applicationContext.getSharedPreferences("sender_rules", Context.MODE_PRIVATE)

    fun settings() = Settings(
        notifyOther = sp.getBoolean("notifyOther", true),
        notifySpam = sp.getBoolean("notifySpam", false),
        spamKeywords = sp.getString("spamKeywords", "") ?: "",
        importantKeywords = sp.getString("importantKeywords", "") ?: "",
        simSubId = sp.getInt("simSubId", -1)
    )

    fun save(s: Settings) {
        sp.edit()
            .putBoolean("notifyOther", s.notifyOther)
            .putBoolean("notifySpam", s.notifySpam)
            .putString("spamKeywords", s.spamKeywords)
            .putString("importantKeywords", s.importantKeywords)
            .putInt("simSubId", s.simSubId)
            .apply()
    }

    fun rules(): Map<String, Group> {
        val out = HashMap<String, Group>()
        for ((k, v) in rulesSp.all) {
            val g = runCatching { Group.valueOf(v as String) }.getOrNull() ?: continue
            out[k] = g
        }
        return out
    }

    fun setRule(key: String, group: Group?) {
        val e = rulesSp.edit()
        if (group == null) e.remove(key) else e.putString(key, group.name)
        e.apply()
    }
}
