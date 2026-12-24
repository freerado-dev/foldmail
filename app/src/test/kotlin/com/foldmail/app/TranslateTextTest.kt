package com.foldmail.app

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class TranslateTextTest {
    private fun html(s: String) = runBlocking { translateHtml(s) { "[$it]" } }
    private fun plain(s: String) = runBlocking { translatePlain(s) { "[$it]" } }

    @Test fun keepsTagsAndSkipsStyles() = assertEquals(
        "<style>p{color:red}</style><p class=\"x\">[Hello]</p><img src=\"a.png\"><ul><li>[One &amp; two]</li></ul>",
        html("<style>p{color:red}</style><p class=\"x\">Hello</p><img src=\"a.png\"><ul><li>One &amp; two</li></ul>"),
    )

    @Test fun sentenceWithFormattingIsTranslatedWhole() =
        assertEquals("<p><span>[Our big offer today]</span></p>", html("<p><span>Our <b>big</b> offer\n today</span></p>"))

    @Test fun linksSurvive() = assertEquals(
        "<p>[See] <a href=\"https://x.y/z\">[our site]</a> [now]</p>",
        html("<p>See <a href=\"https://x.y/z\">our site</a> now</p>"),
    )

    @Test fun unbalancedFormattingIsKept() =
        assertEquals("<p><b>[Note:]</b> [read this]</p>", html("<p><b>Note:</b> read this</p>"))

    @Test fun addressesAndNumbersStay() {
        assertEquals("[Write to] a@b.sk [or] https://b.sk/x", plain("Write to a@b.sk or https://b.sk/x"))
        assertEquals("<td>&nbsp;</td><td>100 €</td>", html("<td>&nbsp;</td><td>100 €</td>"))
    }

    @Test fun plainTextJoinsHardWrappedLinesOnly() {
        val long = "This line was wrapped by the mail program at about seventy characters"
        assertEquals("[Hi]\n\n[$long and goes on]\n[- item]", plain("Hi\n\n$long\nand goes on\n- item"))
    }

    @Test fun strayAngleBracketAndComment() =
        assertEquals("[a &lt; 3 b]<!-- <p>x</p> --><br>[c]", html("a < 3 b<!-- <p>x</p> --><br>c"))

    @Test fun visibleTextForLanguage() =
        assertEquals("Größe one two", visibleText("<head><title>t</title></head><p>Gr&ouml;&szlig;e</p><p>one\n two</p>"))
}
