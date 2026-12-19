package com.cleanguard.app.adblock

import com.cleanguard.app.adblock.core.*
import org.junit.Assert.*
import org.junit.Test

class DnsPacketTest {
    private fun query(name: String, type: Int = 1, id: Int = 0x1234): ByteArray {
        val labels = name.split('.').flatMap { l -> listOf(l.length.toByte()) + l.toByteArray().toList() }
        return byteArrayOf((id shr 8).toByte(), id.toByte(), 1, 0, 0, 1, 0, 0, 0, 0, 0, 0) +
            labels.toByteArray() + byteArrayOf(0, 0, type.toByte(), 0, 1)
    }

    private fun request(v6: Boolean, payload: ByteArray): ByteArray {
        val n = if (v6) 16 else 4
        val fake = UdpDatagram(v6, ByteArray(n) { 2 }, ByteArray(n) { 1 }, 53, 40000, 0, 0)
        return IpPacket.buildUdpReply(fake, payload) // hasil: src=1, dst=2, port 40000 -> 53
    }

    private fun sum16(b: ByteArray): Long {
        var s = 0L
        for (i in b.indices step 2) s += ((b[i].toInt() and 0xFF) shl 8) or (if (i + 1 < b.size) b[i + 1].toInt() and 0xFF else 0)
        return s
    }

    @Test fun parsesQuery() {
        val q = query("Ads.Example.com", Dns.TYPE_AAAA)
        val p = Dns.parseQuestion(q, 0, q.size)!!
        assertEquals("Ads.Example.com", p.name)
        assertEquals(Dns.TYPE_AAAA, p.type)
        assertEquals(0x1234, p.id)
    }

    @Test fun rejectsBrokenInput() {
        assertNull(Dns.parseQuestion(ByteArray(5), 0, 5))
        val q = query("a.com")
        assertNull(Dns.parseQuestion(q, 0, q.size - 3))
        val loop = q.copyOf().also { it[12] = 0xC0.toByte(); it[13] = 12 }
        assertNull(Dns.parseQuestion(loop, 0, loop.size))
    }

    @Test fun followsCompressionPointer() {
        val base = query("example.com")
        val withPtr = base + byteArrayOf(3, 'w'.code.toByte(), 'w'.code.toByte(), 'w'.code.toByte(), 0xC0.toByte(), 12)
        assertEquals("www.example.com", Dns.readName(withPtr, 0, base.size, withPtr.size)!!.first)
    }

    @Test fun zeroIpAndNxdomain() {
        val raw = query("x.com")
        val q = Dns.parseQuestion(raw, 0, raw.size)!!
        val a = Dns.blocked(q, BlockMode.ZERO_IP)
        assertTrue(Dns.matches(q, a, a.size))
        assertEquals(1, IpPacket.u16(a, 6))
        assertArrayEquals(ByteArray(4), a.copyOfRange(a.size - 4, a.size))
        val nx = Dns.blocked(q, BlockMode.NXDOMAIN)
        assertEquals(3, nx[3].toInt() and 0x0F)
        assertEquals(0, IpPacket.u16(nx, 6))
    }

    @Test fun aaaaGetsSixteenZeroBytesAndOtherTypesEmpty() {
        val raw = query("x.com", Dns.TYPE_AAAA)
        val a = Dns.blocked(Dns.parseQuestion(raw, 0, raw.size)!!, BlockMode.ZERO_IP)
        assertEquals(16, IpPacket.u16(a, a.size - 18))
        val https = query("x.com", 65)
        val e = Dns.blocked(Dns.parseQuestion(https, 0, https.size)!!, BlockMode.ZERO_IP)
        assertEquals(0, IpPacket.u16(e, 6))
    }

    @Test fun udpRoundTripHasValidChecksums() {
        for (v6 in listOf(false, true)) {
            val payload = query("abc.example.org")
            val pkt = request(v6, payload)
            val d = IpPacket.parseUdp(pkt, pkt.size)!!
            assertEquals(53, d.dstPort)
            assertEquals(40000, d.srcPort)
            assertArrayEquals(payload, pkt.copyOfRange(d.payloadOffset, d.payloadOffset + d.payloadLength))
            val udp = pkt.copyOfRange(if (v6) 40 else 20, pkt.size)
            val s = sum16(d.src) + sum16(d.dst) + 17 + udp.size + sum16(udp)
            assertEquals(0, IpPacket.checksum(s))
            if (!v6) assertEquals(0, IpPacket.checksum(sum16(pkt.copyOfRange(0, 20))))
        }
    }

    @Test fun tcpSynToDnsIsReset() {
        val syn = ByteArray(40)
        syn[0] = 0x45; syn[9] = 6
        IpPacket.put16(syn, 20, 5000); IpPacket.put16(syn, 22, 853); IpPacket.put16(syn, 26, 9); syn[33] = 2
        val rst = IpPacket.buildTcpReset(syn, syn.size)!!
        assertEquals(0x14, rst[33].toInt())
        assertEquals(10, IpPacket.u16(rst, 30))
        IpPacket.put16(syn, 22, 443)
        assertNull(IpPacket.buildTcpReset(syn, syn.size))
    }
}
