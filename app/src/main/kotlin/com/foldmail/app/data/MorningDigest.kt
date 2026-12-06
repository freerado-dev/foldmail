package com.foldmail.app.data

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.foldmail.app.nameDirectory
import com.foldmail.domain.threading.PersonConversations
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * Every morning (default 7:55) summarises all mailboxes into one Google Doc on the user's Drive,
 * so Claude's morning brief can read it. Only the drive.file scope is used: the app sees
 * nothing on Drive except the file it created itself.
 */
object MorningDigest {
    const val FILE_NAME = "FoldMail – ranný súhrn"
    private const val WORK = "morning-digest"
    private const val WORK_NOW = "morning-digest-now"

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("digest", Context.MODE_PRIVATE)

    /** Google account whose Drive receives the digest; null = feature off. */
    val account = MutableStateFlow<String?>(null)
    val status = MutableStateFlow("")
    val hour = MutableStateFlow(7)
    val minute = MutableStateFlow(55)

    fun load(c: Context) {
        val p = prefs(c)
        account.value = p.getString("account", null)
        status.value = p.getString("status", "").orEmpty()
        hour.value = p.getInt("hour", 7)
        minute.value = p.getInt("minute", 55)
    }

    fun setAccount(c: Context, email: String?) {
        prefs(c).edit().putString("account", email).remove("fileId").apply()
        account.value = email
        schedule(c, ExistingWorkPolicy.REPLACE)
    }

    fun setTime(c: Context, h: Int, m: Int) {
        prefs(c).edit().putInt("hour", h).putInt("minute", m).apply()
        hour.value = h; minute.value = m
        schedule(c, ExistingWorkPolicy.REPLACE)
    }

    private fun setStatus(c: Context, s: String) { prefs(c).edit().putString("status", s).apply(); status.value = s }

    fun delayToNext(now: ZonedDateTime, h: Int, m: Int): Long {
        var next = now.withHour(h).withMinute(m).withSecond(0).withNano(0)
        if (!next.isAfter(now)) next = next.plusDays(1)
        return java.time.Duration.between(now, next).toMillis()
    }

    /** KEEP on app start (self-healing), REPLACE after a settings change, APPEND_OR_REPLACE from inside a run. */
    fun schedule(c: Context, policy: ExistingWorkPolicy = ExistingWorkPolicy.KEEP) {
        load(c)
        val wm = WorkManager.getInstance(c)
        if (account.value == null) { wm.cancelUniqueWork(WORK); return }
        val req = OneTimeWorkRequestBuilder<DigestWorker>()
            .setInitialDelay(delayToNext(ZonedDateTime.now(), hour.value, minute.value), TimeUnit.MILLISECONDS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .addTag("scheduled")
            .build()
        wm.enqueueUniqueWork(WORK, policy, req)
    }

    fun runNow(c: Context) {
        val req = OneTimeWorkRequestBuilder<DigestWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(c).enqueueUniqueWork(WORK_NOW, ExistingWorkPolicy.REPLACE, req)
        setStatus(c, "Odosielam…")
    }

    /** Syncs all accounts, writes the digest, uploads it. Returns a short status line. */
    suspend fun run(c: Context): String {
        load(c)
        val email = account.value ?: return "Vypnuté"
        val gmail = GmailRepository.get(c)
        val imap = ImapRepository.get(c)
        val errors = ArrayList<String>()
        if (gmail.accounts.value.isNotEmpty()) try { gmail.syncNow() } catch (e: Exception) { errors += "Gmail: ${e.message ?: e.javaClass.simpleName}" }
        if (imap.accounts.value.isNotEmpty()) try { imap.syncNow() } catch (e: Exception) { errors += "IMAP: ${e.message ?: e.javaClass.simpleName}" }
        listOfNotNull(gmail.status.value.error, imap.status.value.error).forEach { errors += it }

        val items = gmail.items.value + imap.items.value
        val flags = c.getSharedPreferences("foldmail_flags", Context.MODE_PRIVATE)
        val trashed = flags.getStringSet("trashed", emptySet()).orEmpty().mapNotNull { it.toLongOrNull() }.toSet()
        val archived = flags.getStringSet("archived", emptySet()).orEmpty().mapNotNull {
            val i = it.lastIndexOf('|'); if (i < 0) null else it.substring(0, i) to (it.substring(i + 1).toLongOrNull() ?: 0L)
        }.toMap()
        val conversations = MorningDigestText.visible(items, trashed, archived) { PersonConversations.build(it, mergeAccounts = true) }
        val text = MorningDigestText.build(
            conversations, items.associate { it.email.localId to it.body }, nameDirectory(items.map { it.email }),
            gmail.accounts.value + imap.accounts.value, errors.distinct(), System.currentTimeMillis(), ZoneId.systemDefault(),
        )
        val token = GoogleAuth.accessToken(c, email, GoogleAuth.DRIVE_FILE_SCOPE)
        val id = withContext(Dispatchers.IO) { upload(c, token, text) }
        val time = java.time.LocalTime.now().withSecond(0).withNano(0)
        return "Naposledy odoslané ${java.time.LocalDate.now()} o $time".also { prefs(c).edit().putString("fileId", id).apply() }
    }

    /** Overwrites the same Google Doc every day; creates it again when the user deleted it. */
    private fun upload(c: Context, token: String, text: String): String {
        val known = prefs(c).getString("fileId", null)
        if (known != null) {
            val code = send("POST", "https://www.googleapis.com/upload/drive/v3/files/$known?uploadType=media", token,
                "text/plain; charset=utf-8", text.toByteArray(Charsets.UTF_8), patch = true).first
            if (code in 200..299) return known
            if (code != 404) throw IllegalStateException("Google Drive odmietol zápis ($code)")
        }
        val boundary = "foldmail" + System.nanoTime()
        val meta = JSONObject().put("name", FILE_NAME).put("mimeType", "application/vnd.google-apps.document")
            .put("description", "Automatický súhrn pošty z FoldMail pre ranný prehľad Claude.").toString()
        val body = ("--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n" +
            "--$boundary\r\nContent-Type: text/plain; charset=UTF-8\r\n\r\n$text\r\n--$boundary--\r\n").toByteArray(Charsets.UTF_8)
        val (code, resp) = send("POST", "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id", token,
            "multipart/related; boundary=$boundary", body)
        if (code !in 200..299) throw IllegalStateException(
            if (code == 403 && ("accessNotConfigured" in resp || "SERVICE_DISABLED" in resp)) "V Google Cloud projekte nie je zapnuté Google Drive API"
            else "Google Drive odmietol zápis ($code)",
        )
        return JSONObject(resp).getString("id")
    }

    private fun send(method: String, url: String, token: String, type: String, body: ByteArray, patch: Boolean = false): Pair<Int, String> {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.connectTimeout = 15_000
            conn.readTimeout = 45_000
            conn.doOutput = true
            conn.setRequestProperty("Authorization", "Bearer $token")
            conn.setRequestProperty("Content-Type", type)
            if (patch) conn.setRequestProperty("X-HTTP-Method-Override", "PATCH")
            conn.outputStream.use { it.write(body) }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            return code to text
        } finally {
            conn.disconnect()
        }
    }

    internal fun record(c: Context, s: String) = setStatus(c, s)
}

class DigestWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val c = applicationContext
        val scheduled = "scheduled" in tags
        val result = try {
            MorningDigest.record(c, MorningDigest.run(c)); Result.success()
        } catch (e: NeedsConsentException) {
            MorningDigest.record(c, "Chyba: treba znova pripojiť Google Drive v nastaveniach"); Result.success()
        } catch (e: Exception) {
            MorningDigest.record(c, "Chyba: ${e.message ?: e.javaClass.simpleName}")
            if (runAttemptCount < 3) Result.retry() else Result.success()
        }
        // Chain tomorrow's run behind this one (REPLACE would cancel the run that is executing right now).
        if (scheduled && result !is Result.Retry) MorningDigest.schedule(c, ExistingWorkPolicy.APPEND_OR_REPLACE)
        return result
    }
}
