package com.silenceunsaved

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat

object ContactLookupHelper {

    fun hasContactsPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Checks whether [phoneNumber] matches any contact saved on the device.
     * Uses Android's PhoneLookup URI which normalizes country codes and formatting.
     * Returns true on unexpected query errors so saved callers are never silenced by mistake.
     */
    fun isNumberSavedInContacts(context: Context, phoneNumber: String): Boolean {
        if (!hasContactsPermission(context)) {
            return true
        }
        val trimmed = phoneNumber.trim()
        if (trimmed.isEmpty()) {
            return false
        }

        val lookupUri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(trimmed)
        )
        val projection = arrayOf(ContactsContract.PhoneLookup._ID)

        return try {
            context.contentResolver.query(lookupUri, projection, null, null, null)?.use { cursor ->
                cursor.moveToFirst()
            } ?: false
        } catch (_: Exception) {
            true
        }
    }
}
