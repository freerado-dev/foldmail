package com.foldmail.app

import com.foldmail.app.data.MorningDigest
import com.foldmail.app.data.MorningDigestText
import com.foldmail.domain.threading.PersonConversations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class MorningDigestTextTest {
    private val now = 1_800_000_000_000L
    private val zone = ZoneId.of("Europe/Bratislava")

    private fun digest(): String {
        val items = DemoData.items(now)
        val conv = PersonConversations.build(items.map { it.email })
        return MorningDigestText.build(
            conv, items.associate { it.email.localId to it.body }, nameDirectory(items.map { it.email }),
            DemoData.accounts, emptyList(), now, zone,
        )
    }

    @Test fun digestHasAllSectionsAndAccounts() {
        val d = digest()
        listOf("## Čakajú na moju odpoveď", "## Ďalšie neprečítané", "## Čakám na odpoveď od iných", "## Už vybavené", "## Automatické")
            .forEach { assertTrue(it, it in d) }
        DemoData.accounts.forEach { assertTrue(it.email in d) }
    }

    @Test fun unreadInvoiceFromAnnaWaitsForMe() {
        val section = digest().substringAfter("## Čakajú na moju odpoveď").substringBefore("## Ďalšie")
        assertTrue(section, "Faktúra 2026-114" in section)
    }

    @Test fun snippetDropsQuotedHistory() {
        assertEquals("V piatok o 7:00.", MorningDigestText.snippet("V piatok o 7:00.\n\nOn Tue, Anna wrote:\n> Rád!"))
    }

    @Test fun automaticSendersAreRecognised() {
        assertTrue(MorningDigestText.isAutomatic("no-reply@bank.sk"))
        assertTrue(MorningDigestText.isAutomatic("newsletter@shop.sk"))
        assertFalse(MorningDigestText.isAutomatic("anna@example.com"))
    }

    @Test fun nextRunIsTodayOrTomorrow() {
        val morning = ZonedDateTime.of(2026, 12, 7, 6, 0, 0, 0, zone)
        assertEquals(115 * 60_000L, MorningDigest.delayToNext(morning, 7, 55))
        val later = ZonedDateTime.of(2026, 12, 7, 9, 0, 0, 0, zone)
        assertEquals((22 * 60 + 55) * 60_000L, MorningDigest.delayToNext(later, 7, 55))
    }

    @Test fun marketingBodiesAreRecognised() {
        assertTrue(MorningDigestText.looksLikeMarketing("Za 799 Kč?" + "\u200c ".repeat(20)))
        assertTrue(MorningDigestText.looksLikeMarketing("Akcia! Ak nechcete dostávať, kliknite Odhlásiť"))
        assertFalse(MorningDigestText.looksLikeMarketing("Ahoj, pošleš mi faktúru? Odberateľ je firma Alfa."))
        assertTrue(MorningDigestText.isAutomatic("eshop@cubenest.cz"))
    }

    @Test fun mailBetweenOwnAccountsIsANoteNotAReplyRequest() {
        val a = Account(1, "A", "rado@gmail.com", 0)
        val b = Account(2, "B", "rado@firma.sk", 0)
        val m = com.foldmail.domain.model.EmailMessage(
            localId = 1, accountId = 1, messageId = "<x>", inReplyTo = null, references = emptyList(),
            subject = "dolezita sprava", sentAtMillis = now - 60_000, accountAddress = "rado@gmail.com",
            from = "rado@firma.sk", to = listOf("rado@gmail.com"), isRead = false,
        )
        val d = MorningDigestText.build(PersonConversations.build(listOf(m)), mapOf(1L to "pozri kalendar?"), emptyMap(),
            listOf(a, b), emptyList(), now, zone)
        assertTrue(d.substringAfter("## Čakajú na moju odpoveď").substringBefore("##").contains("- nič"))
        assertTrue(d.substringAfter("## Poznámky pre seba").contains("dolezita sprava"))
    }
}
