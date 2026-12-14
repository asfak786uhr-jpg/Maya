package com.example.maya.contacts

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ContactEntry(
    val id: String,
    val name: String,
    val phoneNumber: String
)

class ContactsController(private val context: Context) {

    fun hasReadContactsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasCallPhonePermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun searchContacts(query: String, limit: Int = 15): Result<List<ContactEntry>> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!hasReadContactsPermission()) {
                    error("READ_CONTACTS permission is required to search contacts.")
                }
                val results = mutableListOf<ContactEntry>()
                val projection = arrayOf(
                    ContactsContract.CommonDataKinds.Phone._ID,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                )
                val selection = if (query.isNotBlank()) {
                    "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ? OR ${ContactsContract.CommonDataKinds.Phone.NUMBER} LIKE ?"
                } else null
                val selectionArgs = if (query.isNotBlank()) {
                    arrayOf("%$query%", "%$query%")
                } else null

                context.contentResolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    projection,
                    selection,
                    selectionArgs,
                    "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
                )?.use { cursor ->
                    val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone._ID)
                    val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                    val numIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                    val seen = HashSet<String>()
                    while (cursor.moveToNext() && results.size < limit) {
                        val name = cursor.getString(nameIdx).orEmpty().trim()
                        val number = cursor.getString(numIdx).orEmpty().trim()
                        val dedupKey = "$name|$number"
                        if (name.isNotBlank() && number.isNotBlank() && seen.add(dedupKey)) {
                            results.add(ContactEntry(cursor.getString(idIdx), name, number))
                        }
                    }
                }
                results
            }
        }

    /** Opens dialer pre-filled or places a direct call only after explicit user confirmation. */
    fun initiateCall(phoneNumber: String, directCallAfterConfirmation: Boolean = false): Boolean {
        val sanitized = phoneNumber.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        if (sanitized.isBlank()) return false
        return try {
            val action = if (directCallAfterConfirmation && hasCallPhonePermission()) {
                Intent.ACTION_CALL
            } else {
                Intent.ACTION_DIAL
            }
            val intent = Intent(action, Uri.parse("tel:$sanitized")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    /** Safely opens user's SMS app with pre-filled recipient and body for explicit final send. */
    fun draftSms(phoneNumber: String, messageBody: String): Boolean {
        val sanitized = phoneNumber.filter { it.isDigit() || it == '+' }
        return try {
            val uri = Uri.parse("smsto:$sanitized")
            val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
                putExtra("sms_body", messageBody)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
