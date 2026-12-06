
package com.sarthi.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.core.content.ContextCompat

data class ContactInfo(
    val name: String,
    val phoneNumber: String
)

object ContactHelper {

    fun hasContactPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun getContacts(context: Context): List<ContactInfo> {

        if (!hasContactPermission(context)) {
            return emptyList()
        }

        val contacts = mutableListOf<ContactInfo>()

        val cursor = context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            ),
            null,
            null,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
        )

        cursor?.use {
            val nameIndex = it.getColumnIndex(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME
            )

            val numberIndex = it.getColumnIndex(
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )

            while (it.moveToNext()) {
                val name = it.getString(nameIndex) ?: continue
                val number = it.getString(numberIndex) ?: continue

                contacts.add(
                    ContactInfo(
                        name = name,
                        phoneNumber = number
                    )
                )
            }
        }

        return contacts
    }
    fun findMatchingContacts(
        contacts: List<ContactInfo>,
        recipientName: String
    ): List<ContactInfo> {

        val searchName = recipientName.trim()

        if (searchName.isBlank()) {
            return emptyList()
        }

        return contacts.filter { contact ->
            val contactName = contact.name.trim()

            contactName.equals(searchName, ignoreCase = true) ||
                    contactName.startsWith("$searchName ", ignoreCase = true) ||
                    contactName.contains(searchName, ignoreCase = true)
        }
    }
}


