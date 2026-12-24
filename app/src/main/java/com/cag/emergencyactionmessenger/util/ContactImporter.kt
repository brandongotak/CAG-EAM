package com.cag.emergencyactionmessenger.util

import android.content.Context
import android.net.Uri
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
            projection, null, null,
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

    /** The name and number of a phone row chosen in the system contact picker, or null. */
    fun readPickedPhone(context: Context, uri: Uri): ContactEntity? = runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
            null, null, null
        )?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            val number = cursor.getString(1)?.trim().orEmpty()
            if (number.isEmpty()) return@use null
            val name = cursor.getString(0)?.trim().orEmpty().ifEmpty { number }
            ContactEntity(displayName = name, phoneNumber = number, source = "phone")
        }
    }.getOrNull()

    /**
     * The phone-contacts name for [number], or null if there is none, the text is not a phone
     * number, or contacts permission is not granted. Lets incoming EAMs show a name even when
     * the sender was never imported into the app's own contact list.
     */
    fun lookupName(context: Context, number: String): String? {
        if (number.count { it.isDigit() } < 3 || number.any { it.isLetter() }) return null
        return runCatching {
            val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
            context.contentResolver.query(uri, arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null)
                ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0)?.trim()?.takeIf { it.isNotEmpty() } else null }
        }.getOrNull()
    }
}
