package com.foldmail.app.data

import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class NeedsConsentException : Exception("Google vyžaduje znova udeliť povolenie. Pridajte účet znova.")

/** Gets Gmail access tokens through Google Play services (no client secret needed on Android). */
object GoogleAuth {
    const val GMAIL_SCOPE = "https://www.googleapis.com/auth/gmail.modify"
    /** Only files FoldMail itself creates on Drive (the morning digest); nothing else on Drive is visible to the app. */
    const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"

    private fun request(email: String?, scope: String): AuthorizationRequest {
        val b = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(scope)))
        if (email != null) b.setAccount(android.accounts.Account(email, "com.google"))
        return b.build()
    }

    /** May return a result that [AuthorizationResult.hasResolution] – the caller then shows the consent screen. */
    suspend fun authorize(context: Context, email: String?, scope: String = GMAIL_SCOPE): AuthorizationResult =
        Identity.getAuthorizationClient(context).authorize(request(email, scope)).await()

    fun tokenFromIntent(context: Context, data: Intent?): String =
        Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data).accessToken
            ?: throw IllegalStateException("Google nevrátil prístupový token")

    /** Silent token for an already authorised account. */
    suspend fun accessToken(context: Context, email: String, scope: String = GMAIL_SCOPE): String {
        val r = authorize(context, email, scope)
        if (r.hasResolution()) throw NeedsConsentException()
        return r.accessToken ?: throw IllegalStateException("Google nevrátil prístupový token")
    }
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { c ->
    addOnSuccessListener { c.resume(it) }
    addOnFailureListener { c.resumeWithException(it) }
    addOnCanceledListener { c.cancel() }
}
