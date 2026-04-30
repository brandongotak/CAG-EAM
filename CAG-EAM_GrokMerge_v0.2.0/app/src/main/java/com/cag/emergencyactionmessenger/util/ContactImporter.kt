package com.cag.emergencyactionmessenger.util

import android.content.Context
import android.provider.ContactsContract
import com.cag.emergencyactionmessenger.data.ContactEntity

object ContactImporter {
    fun readPhoneContacts(context: Context): List<ContactEntity> {
        val results = mutableListOf<ContactEntity>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection,
            null,
            null,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
        )?.use { cursor ->
            val nameIndex = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numberIndex = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
            val seen = mutableSetOf<String>()
            while (cursor.moveToNext()) {
                val name = cursor.getString(nameIndex).orEmpty().trim()
                val number = cursor.getString(numberIndex).orEmpty().trim()
                val key = name.lowercase() + "|" + number.filter { it.isDigit() }
                if (name.isNotBlank() && number.isNotBlank() && seen.add(key)) {
                    results += ContactEntity(displayName = name, phoneNumber = number, source = "phone")
                }
            }
        }
        return results
    }
}
