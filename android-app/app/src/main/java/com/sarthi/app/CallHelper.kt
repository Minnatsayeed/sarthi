
package com.sarthi.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat

object CallHelper {

    fun hasCallPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun makeCall(
        context: Context,
        phoneNumber: String
    ): Boolean {
        if (!hasCallPermission(context)) {
            return false
        }

        if (phoneNumber.isBlank()) {
            return false
        }

        return try {
            val callIntent = Intent(
                Intent.ACTION_CALL,
                Uri.fromParts("tel", phoneNumber, null)
            )

            context.startActivity(callIntent)
            true
        } catch (e: Exception) {
            android.util.Log.e(
                "SarathiCall",
                "Call failed to start",
                e
            )
            false
        }
    }
}


