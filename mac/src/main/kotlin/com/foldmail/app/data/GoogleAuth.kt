package com.foldmail.app.data

import com.foldmail.app.platform.Context
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap

class NeedsConsentException : Exception("Google vyžaduje znova udeliť povolenie. Pridajte účet znova.")
class GoogleNotConfiguredException : Exception("Najprv vložte Google Client ID a Client Secret v Nastaveniach (sekcia Gmail).")

/**
 * Gmail sign-in on the Mac: the system browser opens Google's consent page and the answer comes back to a
 * short-lived server on 127.0.0.1 (OAuth "installed app" flow with PKCE). A refresh token is kept encrypted.
 */
object GoogleAuth {
    const val GMAIL_SCOPE = "https://www.googleapis.com/auth/gmail.modify"
    private class Tok(val access: String, val expiresAt: Long)
    private val cache = ConcurrentHashMap<String, Tok>()

    private fun prefs(c: Context) = c.getSharedPreferences("google_tokens", Context.MODE_PRIVATE)
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun b64url(b: ByteArray) = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(b)

    private fun post(url: String, form: Map<String, String>): JSONObject {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 15_000; c.readTimeout = 30_000
            c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            c.outputStream.use { it.write(form.entries.joinToString("&") { (k, v) -> "${enc(k)}=${enc(v)}" }.toByteArray()) }
            val text = (if (c.responseCode in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            val o = try { JSONObject(text) } catch (_: Exception) { JSONObject().put("error", "HTTP ${c.responseCode}").put("error_description", text.take(200)) }
            return o
        } finally { c.disconnect() }
    }

    /** Opens the browser, waits for the consent and returns (email, accessToken) of the new account. */
    suspend fun signIn(context: Context): Pair<String, String> {
        val settings = AppSettings.get(context)
        val clientId = settings.googleClientId.value
        val secret = settings.googleClientSecret.value
        if (clientId.isBlank() || secret.isBlank()) throw GoogleNotConfiguredException()

        val verifier = b64url(ByteArray(48).also { SecureRandom().nextBytes(it) })
        val challenge = b64url(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray()))
        val state = b64url(ByteArray(16).also { SecureRandom().nextBytes(it) })
        val code = CompletableDeferred<String>()

        val server = com.sun.net.httpserver.HttpServer.create(InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0)
        server.createContext("/") { ex ->
            val q = ex.requestURI.rawQuery.orEmpty().split('&').mapNotNull { it.split('=', limit = 2).takeIf { p -> p.size == 2 } }
                .associate { java.net.URLDecoder.decode(it[0], "UTF-8") to java.net.URLDecoder.decode(it[1], "UTF-8") }
            val ok = q["code"] != null && q["state"] == state
            val page = "<html><head><meta charset=utf-8><title>FoldMail</title></head><body style='font-family:-apple-system,sans-serif;text-align:center;margin-top:20vh'>" +
                (if (ok) "<h2>Prihlásenie dokončené</h2><p>Môžete zavrieť toto okno a vrátiť sa do FoldMail.</p>" else "<h2>Prihlásenie zlyhalo</h2><p>${q["error"] ?: ""}</p>") + "</body></html>"
            val bytes = page.toByteArray()
            ex.responseHeaders.add("Content-Type", "text/html; charset=utf-8")
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
            if (q["favicon"] == null && ex.requestURI.path == "/") {
                if (ok) code.complete(q["code"]!!) else if (q.containsKey("error") || q.containsKey("code")) code.completeExceptionally(IllegalStateException("Prihlásenie zlyhalo: ${q["error"] ?: "neplatná odpoveď"}"))
            }
        }
        server.start()
        try {
            val redirect = "http://127.0.0.1:${server.address.port}"
            val url = "https://accounts.google.com/o/oauth2/v2/auth?client_id=${enc(clientId)}&redirect_uri=${enc(redirect)}&response_type=code" +
                "&scope=${enc(GMAIL_SCOPE)}&code_challenge=$challenge&code_challenge_method=S256&access_type=offline&prompt=consent&state=$state"
            openBrowser(url)
            val authCode = withTimeout(180_000) { code.await() }
            return withContext(Dispatchers.IO) {
                val t = post("https://oauth2.googleapis.com/token", mapOf(
                    "code" to authCode, "client_id" to clientId, "client_secret" to secret,
                    "redirect_uri" to redirect, "grant_type" to "authorization_code", "code_verifier" to verifier,
                ))
                val access = t.optString("access_token")
                if (access.isEmpty()) throw IllegalStateException("Google: ${t.optString("error_description", t.optString("error", "neznáma chyba"))}")
                val refresh = t.optString("refresh_token")
                val email = GmailApi.profileEmail(access).lowercase()
                if (refresh.isNotEmpty()) prefs(context).edit().putString("rt_$email", SecretBox.encrypt(refresh)).apply()
                cache[email] = Tok(access, System.currentTimeMillis() + t.optLong("expires_in", 3600) * 1000)
                email to access
            }
        } finally {
            server.stop(0)
        }
    }

    private fun openBrowser(url: String) {
        try {
            if (java.awt.Desktop.isDesktopSupported() && java.awt.Desktop.getDesktop().isSupported(java.awt.Desktop.Action.BROWSE)) {
                java.awt.Desktop.getDesktop().browse(java.net.URI(url)); return
            }
        } catch (_: Throwable) {}
        try { ProcessBuilder("open", url).start() } catch (_: Exception) {}
    }

    /** Silent token for an already authorised account (refreshes it when needed). */
    suspend fun accessToken(context: Context, email: String): String = withContext(Dispatchers.IO) {
        val key = email.lowercase()
        cache[key]?.takeIf { it.expiresAt - 60_000 > System.currentTimeMillis() }?.let { return@withContext it.access }
        val stored = prefs(context).getString("rt_$key", null) ?: throw NeedsConsentException()
        val refresh = try { SecretBox.decrypt(stored) } catch (_: Exception) { throw NeedsConsentException() }
        val settings = AppSettings.get(context)
        if (settings.googleClientId.value.isBlank()) throw GoogleNotConfiguredException()
        val t = post("https://oauth2.googleapis.com/token", mapOf(
            "client_id" to settings.googleClientId.value, "client_secret" to settings.googleClientSecret.value,
            "refresh_token" to refresh, "grant_type" to "refresh_token",
        ))
        val access = t.optString("access_token")
        if (access.isEmpty()) {
            if (t.optString("error") == "invalid_grant") throw NeedsConsentException()
            throw IllegalStateException("Google: ${t.optString("error_description", t.optString("error", "neznáma chyba"))}")
        }
        cache[key] = Tok(access, System.currentTimeMillis() + t.optLong("expires_in", 3600) * 1000)
        access
    }
}
