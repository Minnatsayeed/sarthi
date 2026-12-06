
package com.sarthi.app

import android.content.Context
import android.content.pm.PackageManager
import android.telephony.SmsManager
import androidx.core.content.ContextCompat

object SmsHelper {

    fun hasSmsPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun sendSms(
        context: Context,
        phoneNumber: String,
        message: String
    ): Boolean {
        if (!hasSmsPermission(context)) {
            return false
        }

        if (phoneNumber.isBlank() || message.isBlank()) {
            return false
        }

        return try {
            val smsManager = context.getSystemService(SmsManager::class.java)
            val parts = smsManager.divideMessage(message)

            if (parts.size > 1) {
                smsManager.sendMultipartTextMessage(
                    phoneNumber,
                    null,
                    parts,
                    null,
                    null
                )
            } else {
                smsManager.sendTextMessage(
                    phoneNumber,
                    null,
                    message,
                    null,
                    null
                )
            }

            true
        } catch (e: Exception) {
            android.util.Log.e("SarathiSMS", "SMS sending failed", e)
            false
        }
    }
}


