package com.cleanguard.app.adblock

import com.cleanguard.app.adblock.core.*
import org.junit.Assert.*
import org.junit.Test

class BlocklistTest {
    private fun rules(line: String) = buildList { BlocklistParser.parseLine(line) { add(it) } }

    @Test fun hostsFormat() {
        assertEquals(listOf("ads.example.com", "b.example.com"), rules("0.0.0.0 ads.example.com b.example.com # x").map { it.domain })
        assertTrue(rules("127.0.0.1 localhost").isEmpty())
        assertTrue(rules("192.168.1.1 router.lan").isEmpty())
    }

    @Test fun adguardFormat() {
        assertEquals(Rule("ads.com", false), rules("||ADS.com^").single())
        assertEquals(Rule("ok.com", true), rules("@@||ok.com^").single())
        assertEquals("a.com", rules("||a.com^\$important").single().domain)
        for (skip in listOf("! komentar", "# komentar", "", "[Adblock Plus]", "||a.com^\$third-party", "||a.com/path", "||*.x.com^"))
            assertTrue(skip, rules(skip).isEmpty())
    }

    private val matcher = DomainMatcher.Builder().apply {
        add(sequenceOf("||doubleclick.net^", "@@||safe.doubleclick.net^"), Category.ADS)
        add(sequenceOf("evil.test"), Category.MALWARE)
        add(sequenceOf("evil.test"), Category.ADS)
    }.build()

    @Test fun matchesSubdomainOnly() {
        assertEquals(Category.ADS, matcher.match("doubleclick.net", emptySet(), emptySet()))
        assertEquals(Category.ADS, matcher.match("a.b.doubleclick.net", emptySet(), emptySet()))
        assertNull(matcher.match("notdoubleclick.net", emptySet(), emptySet()))
        assertNull(matcher.match("x.safe.doubleclick.net", emptySet(), emptySet()))
        assertEquals(Category.MALWARE, matcher.match("evil.test", emptySet(), emptySet()))
    }

    @Test fun whitelistBeatsEverything() {
        assertNull(matcher.match("a.doubleclick.net", setOf("doubleclick.net"), setOf("a.doubleclick.net")))
        assertEquals(Category.CUSTOM, matcher.match("m.foo.com", emptySet(), setOf("foo.com")))
    }
}
