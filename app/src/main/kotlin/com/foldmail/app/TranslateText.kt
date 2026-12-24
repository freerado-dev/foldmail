package com.foldmail.app

/*
 * Pure text side of the email translation: finds the readable text in a plain or HTML body, hands it
 * piece by piece to a translator and puts the result back, leaving tags, links and images untouched.
 */

private val Untouchable = Regex("""(?:https?://|www\.)[^\s<>"]+|[\w.+-]+@[\w-]+(?:\.[\w-]+)+""")
private val SentenceEnd = Regex("""(?<=[.!?…。！？])\s+""")
private const val MAX_PIECE = 600

private fun String.hasWords() = any { it.isLetter() }

/** Translates one paragraph; web and email addresses in it stay exactly as they are. */
internal suspend fun translateParagraph(text: String, translate: suspend (String) -> String): String {
    val out = StringBuilder()
    suspend fun piece(s: String) {
        if (!s.hasWords()) { out.append(s); return }
        val core = s.trim()
        out.append(s.takeWhile { it.isWhitespace() })
        val parts = if (core.length <= MAX_PIECE) listOf(core) else {
            val groups = mutableListOf<String>()
            for (sentence in core.split(SentenceEnd)) {
                val last = groups.lastOrNull()
                if (last != null && last.length + sentence.length < MAX_PIECE) groups[groups.size - 1] = "$last $sentence" else groups += sentence
            }
            groups
        }
        parts.forEachIndexed { i, p -> if (i > 0) out.append(' '); out.append(translate(p)) }
        out.append(s.takeLastWhile { it.isWhitespace() })
    }
    var pos = 0
    for (m in Untouchable.findAll(text)) {
        piece(text.substring(pos, m.range.first))
        out.append(m.value)
        pos = m.range.last + 1
    }
    piece(text.substring(pos))
    return out.toString()
}

private val ListOrQuote = Regex("""^\s*(?:[>•*\-–—]|\d+[.)])""")

/** Plain text: keeps the line structure, but joins lines that were only hard-wrapped at about 70 characters. */
suspend fun translatePlain(text: String, translate: suspend (String) -> String): String {
    val lines = mutableListOf<String>()
    var lastRaw = ""
    for (line in text.replace("\r\n", "\n").split('\n')) {
        val wrapped = lines.isNotEmpty() && lastRaw.trimEnd().length in 60..80 && line.isNotBlank() &&
            !line.first().isWhitespace() && !ListOrQuote.containsMatchIn(line) && !lastRaw.startsWith(">")
        if (wrapped) lines[lines.size - 1] = lines.last().trimEnd() + " " + line else lines += line
        lastRaw = line
    }
    return lines.map { translateParagraph(it, translate) }.joinToString("\n")
}

private sealed interface Tok
private data class Tag(val raw: String, val name: String, val closing: Boolean) : Tok
private data class Txt(val raw: String) : Tok

/** Everything inside these is not readable text. */
private val Hidden = setOf("script", "style", "head", "title", "noscript")
/** Tags that can stand in the middle of a sentence. */
private val Inline = setOf("a", "b", "strong", "i", "em", "u", "span", "font", "small", "big", "sup", "sub", "wbr", "mark", "s", "o:p")
/** Of those, the ones that only change the look: may be dropped so that the sentence is translated whole. */
private val Look = Inline - "a"

private fun tokenize(html: String): List<Tok> {
    val out = mutableListOf<Tok>()
    var i = 0
    while (i < html.length) {
        val lt = html.indexOf('<', i)
        if (lt < 0) { out += Txt(html.substring(i)); break }
        val next = html.getOrNull(lt + 1)
        if (next == null || !(next.isLetter() || next == '/' || next == '!' || next == '?')) {
            out += Txt(html.substring(i, lt + 1)); i = lt + 1; continue
        }
        if (lt > i) out += Txt(html.substring(i, lt))
        if (html.startsWith("<!--", lt)) {
            val e = html.indexOf("-->", lt + 4).let { if (it < 0) html.length else it + 3 }
            out += Tag(html.substring(lt, e), "!", false); i = e; continue
        }
        val gt = html.indexOf('>', lt).let { if (it < 0) html.length else it + 1 }
        val closing = next == '/'
        var e = lt + if (closing) 2 else 1
        val start = e
        while (e < gt && !html[e].isWhitespace() && html[e] != '>' && html[e] != '/') e++
        val name = html.substring(start, e).lowercase()
        out += Tag(html.substring(lt, gt), name, closing)
        i = gt
        if (!closing && name in Hidden) {
            val end = html.indexOf("</$name", i, ignoreCase = true)
            if (end < 0) { if (name == "style" || name == "script") { out += Tag(html.substring(i), "!", false); i = html.length } }
            else { out += Tag(html.substring(i, end), "!", false); i = end }
        }
    }
    return out
}

private fun escape(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

private val NamedEntities = mapOf(
    "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "nbsp" to " ",
    "ndash" to "–", "mdash" to "—", "hellip" to "…", "lsquo" to "‘", "rsquo" to "’", "ldquo" to "“", "rdquo" to "”",
    "bdquo" to "„", "laquo" to "«", "raquo" to "»", "bull" to "•", "middot" to "·", "euro" to "€", "pound" to "£",
    "copy" to "©", "reg" to "®", "trade" to "™", "deg" to "°", "times" to "×", "zwnj" to "", "zwj" to "", "shy" to "",
    "auml" to "ä", "ouml" to "ö", "uuml" to "ü", "Auml" to "Ä", "Ouml" to "Ö", "Uuml" to "Ü", "szlig" to "ß",
    "aacute" to "á", "eacute" to "é", "iacute" to "í", "oacute" to "ó", "uacute" to "ú", "yacute" to "ý",
    "Aacute" to "Á", "Eacute" to "É", "Iacute" to "Í", "Oacute" to "Ó", "Uacute" to "Ú", "Yacute" to "Ý",
    "agrave" to "à", "egrave" to "è", "igrave" to "ì", "ograve" to "ò", "ugrave" to "ù", "Agrave" to "À", "Egrave" to "È",
    "acirc" to "â", "ecirc" to "ê", "icirc" to "î", "ocirc" to "ô", "ucirc" to "û", "ccedil" to "ç", "Ccedil" to "Ç",
    "ntilde" to "ñ", "Ntilde" to "Ñ", "atilde" to "ã", "otilde" to "õ", "aring" to "å", "Aring" to "Å",
    "aelig" to "æ", "AElig" to "Æ", "oslash" to "ø", "Oslash" to "Ø", "oelig" to "œ", "euml" to "ë", "iuml" to "ï",
    "scaron" to "š", "Scaron" to "Š", "iexcl" to "¡", "iquest" to "¿",
)
private val Entity = Regex("&(#[xX][0-9a-fA-F]{1,6}|#[0-9]{1,7}|[A-Za-z][A-Za-z0-9]{1,30});")

internal fun decodeEntities(s: String): String = if ('&' !in s) s else Entity.replace(s) { m ->
    val e = m.groupValues[1]
    if (e.startsWith("#")) {
        val code = if (e[1] == 'x' || e[1] == 'X') e.drop(2).toInt(16) else e.drop(1).toInt()
        if (Character.isValidCodePoint(code) && code != 0) String(Character.toChars(code)) else ""
    } else NamedEntities[e] ?: m.value
}

/** Text as it is read on the screen; used for recognising the language. */
fun visibleText(html: String): String =
    tokenize(html).filterIsInstance<Txt>().joinToString(" ") { decodeEntities(it.raw) }.replace(Regex("\\s+"), " ").trim()

suspend fun translateHtml(html: String, translate: suspend (String) -> String): String {
    val tokens = tokenize(html)
    val out = StringBuilder(html.length + html.length / 8)
    var pre = 0

    suspend fun text(raw: String) {
        val plain = decodeEntities(raw)
        if (!plain.hasWords()) { out.append(raw); return }
        if (pre > 0) { out.append(escape(translatePlain(plain, translate))); return }
        val flat = plain.replace(Regex("[\\s\\u00A0]+"), " ")
        out.append(escape(translateParagraph(flat, translate)))
    }

    /** One run of text and inline tags between two block tags, i.e. usually a paragraph. */
    suspend fun run(part: List<Tok>) {
        val first = part.indexOfFirst { it is Txt && it.raw.isNotBlank() }
        val last = part.indexOfLast { it is Txt && it.raw.isNotBlank() }
        val inner = if (first in 0 until last) part.subList(first, last + 1) else emptyList()
        var depth = 0
        var whole = inner.isNotEmpty() && pre == 0
        for (t in inner) if (t is Tag) {
            if (t.name !in Look) whole = false
            if (t.name != "wbr") depth += if (t.closing) -1 else 1
            if (depth < 0) whole = false
        }
        if (whole && depth == 0) {
            part.subList(0, first).forEach { out.append(if (it is Tag) it.raw else (it as Txt).raw) }
            text(inner.filterIsInstance<Txt>().joinToString("") { it.raw })
            part.subList(last + 1, part.size).forEach { out.append(if (it is Tag) it.raw else (it as Txt).raw) }
        } else part.forEach { if (it is Tag) out.append(it.raw) else text((it as Txt).raw) }
    }

    val pending = mutableListOf<Tok>()
    for (t in tokens) {
        if (t is Tag && t.name !in Inline) {
            run(pending); pending.clear()
            if (t.name == "pre") pre = (pre + if (t.closing) -1 else 1).coerceAtLeast(0)
            out.append(t.raw)
        } else pending += t
    }
    run(pending)
    return out.toString()
}
