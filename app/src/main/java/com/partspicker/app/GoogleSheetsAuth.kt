package com.partspicker.app

import android.app.Activity
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope

/** Native OAuth scopes and request construction for private Google Sheets access. */
object GoogleSheetsAuth {
    const val REQUEST_CODE = 7314
    const val SPREADSHEETS_SCOPE = "https://www.googleapis.com/auth/spreadsheets"

    fun request(activity: Activity) = Identity.getAuthorizationClient(activity).authorize(
        AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope(SPREADSHEETS_SCOPE)))
            .build()
    )

    fun parseResult(activity: Activity, data: android.content.Intent?): AuthorizationResult =
        Identity.getAuthorizationClient(activity).getAuthorizationResultFromIntent(data)
}
