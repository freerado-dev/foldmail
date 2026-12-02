package com.foldmail.app.data

import com.foldmail.app.Attachment
import com.foldmail.app.platform.AppDirs
import com.foldmail.app.platform.Context
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** An unfinished email kept on the Mac, including copies of its attachments. */
data class Draft(
    val id: String, val to: String, val cc: String, val bcc: String, val subject: String, val body: String,
    val accountId: Long, val replyTo: String?, val updated: Long,
    val files: List<Attachment> = emptyList(),
    /** Formatted body from the editor (HTML), when formatting was used. */
    val html: String? = null,
    /** Pictures placed in the formatted body (sent inline, not as attachments). */
    val inline: List<Attachment> = emptyList(),
)

object DraftStore {
    val drafts = MutableStateFlow<List<Draft>>(emptyList())
    private var loaded = false

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("drafts", Context.MODE_PRIVATE)

    /** Attachments of a draft are copied here, so they survive when the original file is moved or deleted. */
    private fun dirOf(id: String) = File(AppDirs.data, "drafts/${id.filter { it.isLetterOrDigit() || it == '-' }}")

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        val raw = prefs(context).getString("list", null) ?: return
        drafts.value = try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                fun filesOf(key: String): List<Attachment> {
                    val fa = o.optJSONArray(key) ?: JSONArray()
                    return (0 until fa.length()).mapNotNull { j ->
                        val f = fa.getJSONObject(j)
                        val uri = f.optString("uri").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                        // Skip copies that disappeared (e.g. the app data folder was cleaned).
                        if (com.foldmail.app.platform.Files.fromUri(uri)?.exists() != true) return@mapNotNull null
                        Attachment(f.optString("name", "príloha"), uri, f.optString("mime", "application/octet-stream"), f.optLong("size", -1L).takeIf { it >= 0 })
                    }
                }
                val files = filesOf("files")
                Draft(
                    o.getString("id"), o.optString("to"), o.optString("cc"), o.optString("bcc"), o.optString("subject"), o.optString("body"),
                    o.optLong("account", -1L), o.optString("replyTo").takeIf { it.isNotEmpty() }, o.optLong("updated"), files,
                    o.optString("html").takeIf { it.isNotEmpty() }, filesOf("inline"),
                )
            }
        } catch (_: Exception) { emptyList() }
    }

    private fun persist(context: Context) {
        val arr = JSONArray()
        drafts.value.forEach {
            fun arrOf(list: List<Attachment>) = JSONArray().also { fa ->
                list.forEach { a -> fa.put(JSONObject().put("name", a.name).put("uri", a.uri ?: "").put("mime", a.mimeType).put("size", a.sizeBytes ?: -1L)) }
            }
            val fa = arrOf(it.files)
            arr.put(JSONObject().put("id", it.id).put("to", it.to).put("cc", it.cc).put("bcc", it.bcc).put("subject", it.subject)
                .put("body", it.body).put("account", it.accountId).put("replyTo", it.replyTo ?: "").put("updated", it.updated)
                .put("files", fa).put("html", it.html ?: "").put("inline", arrOf(it.inline)))
        }
        prefs(context).edit().putString("list", arr.toString()).apply()
    }

    /** Copies the draft's local attachment files into its own folder; files already there are kept as they are. */
    private fun keepFiles(d: Draft): Draft {
        val dir = dirOf(d.id)
        fun copyAll(list: List<Attachment>) = list.mapNotNull { a ->
            val src = com.foldmail.app.platform.Files.fromUri(a.uri)?.takeIf { it.isFile } ?: return@mapNotNull null
            if (src.parentFile?.canonicalPath == dir.canonicalPath) return@mapNotNull a
            try {
                dir.mkdirs()
                var target = File(dir, src.name)
                var n = 2
                while (target.exists()) { target = File(dir, "${src.nameWithoutExtension} ($n).${src.extension}".removeSuffix(".")); n++ }
                src.copyTo(target)
                a.copy(uri = target.toURI().toString(), sizeBytes = target.length())
            } catch (_: Exception) { null }
        }
        val files = copyAll(d.files)
        val inline = copyAll(d.inline)
        // Remove copies the user took out of the draft.
        val keep = (files + inline).mapNotNull { com.foldmail.app.platform.Files.fromUri(it.uri)?.canonicalPath }.toSet()
        dir.listFiles()?.forEach { if (it.canonicalPath !in keep) it.delete() }
        return d.copy(files = files, inline = inline)
    }

    fun save(context: Context, d: Draft) {
        load(context)
        val stored = keepFiles(d)
        drafts.value = (listOf(stored) + drafts.value.filter { it.id != d.id })
        persist(context)
    }

    fun delete(context: Context, id: String?) {
        if (id == null) return
        load(context)
        drafts.value = drafts.value.filter { it.id != id }
        persist(context)
        // Deferred: an email being sent right now may still read these files.
        val dir = dirOf(id)
        Thread { Thread.sleep(120_000); dir.deleteRecursively() }.apply { isDaemon = true }.start()
    }
}
