package com.cleansms.app.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.cleansms.app.util.Phone

data class ContactEntry(val name: String, val number: String)

object ContactsRepo {
    fun hasPermission(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    /** key -> display name */
    fun loadNames(context: Context): Map<String, String> {
        val out = HashMap<String, String>()
        for (c in loadAll(context)) {
            val k = Phone.key(c.number)
            if (k.isNotEmpty() && !out.containsKey(k)) out[k] = c.name
        }
        return out
    }

    fun loadAll(context: Context): List<ContactEntry> {
        if (!hasPermission(context)) return emptyList()
        val list = ArrayList<ContactEntry>()
        try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                null, null,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
            )?.use { c ->
                while (c.moveToNext()) {
                    val name = c.getString(0) ?: continue
                    val number = c.getString(1) ?: continue
                    list.add(ContactEntry(name, number))
                }
            }
        } catch (_: Exception) {
        }
        return list
    }
}
