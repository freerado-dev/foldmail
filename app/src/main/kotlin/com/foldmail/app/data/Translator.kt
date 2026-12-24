package com.foldmail.app.data

import com.foldmail.app.translateHtml
import com.foldmail.app.translateParagraph
import com.foldmail.app.translatePlain
import com.foldmail.app.visibleText
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** A translated email; [html] is null when the original has only plain text. */
data class TranslatedMail(val subject: String, val html: String?, val plain: String)

/** A problem with a message that can be shown to the user as it is. */
class TranslateException(message: String) : Exception(message)

/**
 * Translates emails into Slovak with ML Kit. It runs on the phone: the text of the email is not sent
 * anywhere, only the language files are downloaded the first time a language is needed.
 */
object MailTranslator {
    private suspend fun <T> Task<T>.result(): T = suspendCancellableCoroutine { c ->
        addOnSuccessListener { if (c.isActive) c.resume(it) }
        addOnFailureListener { if (c.isActive) c.resumeWithException(it) }
        addOnCanceledListener { c.cancel() }
    }

    private suspend fun languageOf(text: String): String? {
        val client = LanguageIdentification.getClient()
        return try {
            client.identifyLanguage(text.take(3000)).result().takeIf { it != "und" }
        } finally { client.close() }
    }

    /** [onDownload] is called when language files have to be downloaded first. */
    suspend fun toSlovak(subject: String, html: String?, plain: String, onDownload: () -> Unit): TranslatedMail {
        val body = html?.takeIf { it.isNotBlank() }
        val readable = withContext(Dispatchers.Default) { (body?.let { visibleText(it) } ?: plain).trim() }
        if (readable.none { it.isLetter() }) throw TranslateException("V emaile nie je text na preklad")
        val tag = languageOf(readable) ?: throw TranslateException("Jazyk emailu sa nepodarilo rozpoznať")
        val source = TranslateLanguage.fromLanguageTag(tag) ?: TranslateLanguage.fromLanguageTag(tag.substringBefore('-'))
            ?: throw TranslateException("Tento jazyk ($tag) preklad nepodporuje")
        if (source == TranslateLanguage.SLOVAK) throw TranslateException("Email je už po slovensky")

        val models = RemoteModelManager.getInstance()
        val missing = listOf(source, TranslateLanguage.SLOVAK).filter { it != TranslateLanguage.ENGLISH }
            .any { !models.isModelDownloaded(TranslateRemoteModel.Builder(it).build()).result() }
        if (missing) onDownload()

        val client = Translation.getClient(
            TranslatorOptions.Builder().setSourceLanguage(source).setTargetLanguage(TranslateLanguage.SLOVAK).build(),
        )
        try {
            try { client.downloadModelIfNeeded().result() } catch (e: com.google.mlkit.common.MlKitException) {
                throw TranslateException("Jazyk sa nepodarilo stiahnuť. Skontroluj internet a skús znova.")
            }
            val done = HashMap<String, String>()
            val translate: suspend (String) -> String = { s -> done[s] ?: client.translate(s).result().also { done[s] = it } }
            return withContext(Dispatchers.Default) {
                TranslatedMail(
                    subject = translateParagraph(subject, translate),
                    html = body?.let { translateHtml(it, translate) },
                    plain = if (body == null) translatePlain(plain, translate) else plain,
                )
            }
        } finally { client.close() }
    }
}
