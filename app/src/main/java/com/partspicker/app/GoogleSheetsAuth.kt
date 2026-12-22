package com.partspicker.app

import android.app.Activity
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope

/**
 * Native Google authorization for private spreadsheet access.
 * The Android OAuth client is verified by the app's package name and signing certificate.
 */
object GoogleSheetsAuth {
    const val REQUEST_CODE = 7314
    const val SPREADSHEETS_SCOPE = "https://www.googleapis.com/auth/spreadsheets"

    fun authorize(activity: Activity) {
        val request = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope(SPREADSHEETS_SCOPE)))
            .build()
        Identity.getAuthorizationClient(activity).authorize(request)
            .addOnSuccessListener { result ->
                if (result.hasResolution()) {
                    activity.startIntentSenderForResult(
                        result.pendingIntent!!.intentSender,
                        REQUEST_CODE, null, 0, 0, 0
                    )
                } else {
                    activity.onGoogleSheetsAuthorized(result)
                }
            }
            .addOnFailureListener { error ->
                activity.onGoogleSheetsAuthorizationFailed(error)
            }
    }

    fun resultFromIntent(data: Intent?): AuthorizationResult =
        Identity.getAuthorizationClientResult(data)
}
