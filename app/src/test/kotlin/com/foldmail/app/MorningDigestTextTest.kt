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
}
