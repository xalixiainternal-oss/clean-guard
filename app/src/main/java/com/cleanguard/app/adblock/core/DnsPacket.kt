package com.cleanguard.app.adblock.core

/** Logika paket murni (tanpa Android): IPv4/IPv6 + UDP + DNS. */

class UdpDatagram(
    val ipv6: Boolean,
    val src: ByteArray,
    val dst: ByteArray,
    val srcPort: Int,
    val dstPort: Int,
    val payloadOffset: Int,
    val payloadLength: Int,
)

object IpPacket {
    private const val TCP = 6
    private const val UDP = 17

    private fun u8(b: ByteArray, i: Int) = b[i].toInt() and 0xFF
    fun u16(b: ByteArray, i: Int) = (u8(b, i) shl 8) or u8(b, i + 1)
    fun put16(b: ByteArray, i: Int, v: Int) { b[i] = (v ushr 8).toByte(); b[i + 1] = v.toByte() }

    /** null bila bukan datagram UDP utuh. Header ekstensi IPv6 dan fragmen tidak didukung. */
    fun parseUdp(buf: ByteArray, len: Int): UdpDatagram? {
        if (len < 28) return null
        val version = u8(buf, 0) ushr 4
        val ipLen: Int
        val v6: Boolean
        if (version == 4) {
            ipLen = (u8(buf, 0) and 0x0F) * 4
            if (ipLen < 20 || u8(buf, 9) != UDP || (u16(buf, 6) and 0x3FFF) != 0) return null
            v6 = false
        } else if (version == 6) {
            ipLen = 40
            if (len < 48 || u8(buf, 6) != UDP) return null
            v6 = true
        } else return null
        if (len < ipLen + 8) return null
        val udpLen = u16(buf, ipLen + 4)
        if (udpLen < 8 || ipLen + udpLen > len) return null
        val src = if (v6) buf.copyOfRange(8, 24) else buf.copyOfRange(12, 16)
        val dst = if (v6) buf.copyOfRange(24, 40) else buf.copyOfRange(16, 20)
        return UdpDatagram(v6, src, dst, u16(buf, ipLen), u16(buf, ipLen + 2), ipLen + 8, udpLen - 8)
    }

    /** Jumlah komplemen satu (belum dilipat). */
    private fun sum(b: ByteArray, off: Int, len: Int, start: Long = 0): Long {
        var s = start
        var i = off
        while (i + 1 < off + len) { s += u16(b, i).toLong(); i += 2 }
        if (i < off + len) s += (u8(b, i) shl 8).toLong()
        return s
    }

    fun checksum(sum: Long): Int {
        var s = sum
        while (s ushr 16 != 0L) s = (s and 0xFFFF) + (s ushr 16)
        return (s.inv() and 0xFFFF).toInt()
    }

    private fun ipHeader(out: ByteArray, v6: Boolean, src: ByteArray, dst: ByteArray, proto: Int, l4Len: Int) {
        if (v6) {
            out[0] = 0x60
            put16(out, 4, l4Len)
            out[6] = proto.toByte()
            out[7] = 64
            src.copyInto(out, 8)
            dst.copyInto(out, 24)
        } else {
            out[0] = 0x45
            put16(out, 2, 20 + l4Len)
            out[8] = 64
            out[9] = proto.toByte()
            src.copyInto(out, 12)
            dst.copyInto(out, 16)
            put16(out, 10, checksum(sum(out, 0, 20)))
        }
    }

    private fun pseudo(src: ByteArray, dst: ByteArray, proto: Int, len: Int): Long =
        sum(dst, 0, dst.size, sum(src, 0, src.size)) + proto + len

    /** Balasan UDP untuk [req]: alamat dan port ditukar. */
    fun buildUdpReply(req: UdpDatagram, payload: ByteArray, length: Int = payload.size): ByteArray {
        val ip = if (req.ipv6) 40 else 20
        val udpLen = 8 + length
        val out = ByteArray(ip + udpLen)
        ipHeader(out, req.ipv6, req.dst, req.src, UDP, udpLen)
        put16(out, ip, req.dstPort)
        put16(out, ip + 2, req.srcPort)
        put16(out, ip + 4, udpLen)
        payload.copyInto(out, ip + 8, 0, length)
        val c = checksum(sum(out, ip, udpLen, pseudo(req.dst, req.src, UDP, udpLen)))
        put16(out, ip + 6, if (c == 0) 0xFFFF else c)
        return out
    }

    /**
     * RST untuk SYN TCP (port 53 atau 853) supaya klien gagal cepat dan kembali ke UDP biasa.
     * null bila paket bukan SYN TCP ke port tersebut.
     */
    fun buildTcpReset(buf: ByteArray, len: Int): ByteArray? {
        if (len < 40) return null
        val v6 = (u8(buf, 0) ushr 4) == 6
        val ip = if (v6) 40 else (u8(buf, 0) and 0x0F) * 4
        val proto = if (v6) u8(buf, 6) else u8(buf, 9)
        if (proto != TCP || len < ip + 20) return null
        val dstPort = u16(buf, ip + 2)
        if ((dstPort != 53 && dstPort != 853) || (u8(buf, ip + 13) and 0x02) == 0) return null
        val src = if (v6) buf.copyOfRange(8, 24) else buf.copyOfRange(12, 16)
        val dst = if (v6) buf.copyOfRange(24, 40) else buf.copyOfRange(16, 20)
        val h = if (v6) 40 else 20
        val out = ByteArray(h + 20)
        ipHeader(out, v6, dst, src, TCP, 20)
        put16(out, h, dstPort)
        put16(out, h + 2, u16(buf, ip))
        val ack = ((u16(buf, ip + 4).toLong() shl 16) or u16(buf, ip + 6).toLong()) + 1
        put16(out, h + 8, (ack ushr 16).toInt() and 0xFFFF)
        put16(out, h + 10, ack.toInt() and 0xFFFF)
        out[h + 12] = 0x50
        out[h + 13] = 0x14 // RST + ACK
        put16(out, h + 16, checksum(sum(out, h, 20, pseudo(dst, src, TCP, 20))))
        return out
    }
}

class DnsQuestion(val id: Int, val name: String, val type: Int, val qclass: Int)

enum class BlockMode { ZERO_IP, NXDOMAIN }

object Dns {
    const val TYPE_A = 1
    const val TYPE_AAAA = 28
    private const val TTL = 60

    private fun u8(b: ByteArray, i: Int) = b[i].toInt() and 0xFF

    /** Membaca nama (mendukung pointer kompresi). Mengembalikan nama dan posisi setelahnya. */
    fun readName(b: ByteArray, off: Int, start: Int, end: Int): Pair<String, Int>? {
        val sb = StringBuilder()
        var i = start
        var next = -1
        var jumps = 0
        while (true) {
            if (i >= end) return null
            val l = u8(b, i)
            if (l == 0) { if (next < 0) next = i + 1; break }
            if (l and 0xC0 == 0xC0) {
                if (i + 1 >= end || ++jumps > 16) return null
                if (next < 0) next = i + 2
                i = off + (((l and 0x3F) shl 8) or u8(b, i + 1))
                continue
            }
            if (l > 63 || i + 1 + l > end) return null
            if (sb.isNotEmpty()) sb.append('.')
            for (k in 1..l) sb.append(u8(b, i + k).toChar())
            if (sb.length > 253) return null
            i += 1 + l
        }
        return sb.toString() to next
    }

    /** Hanya query standar dengan tepat satu pertanyaan. */
    fun parseQuestion(b: ByteArray, off: Int, len: Int): DnsQuestion? {
        if (len < 17 || (u8(b, off + 2) and 0xF8) != 0 || IpPacket.u16(b, off + 4) != 1) return null
        val end = off + len
        val (name, next) = readName(b, off, off + 12, end) ?: return null
        if (next + 4 > end) return null
        return DnsQuestion(IpPacket.u16(b, off), name, IpPacket.u16(b, next), IpPacket.u16(b, next + 2))
    }

    private fun encodeName(name: String): ByteArray {
        if (name.isEmpty()) return byteArrayOf(0)
        val out = ByteArray(name.length + 2)
        var p = 0
        for (label in name.split('.')) {
            out[p++] = label.length.toByte()
            for (ch in label) out[p++] = ch.code.toByte()
        }
        return out
    }

    private fun response(q: DnsQuestion, rcode: Int, rdata: ByteArray?): ByteArray {
        val name = encodeName(q.name)
        val answer = if (rdata != null) 12 + rdata.size else 0
        val out = ByteArray(12 + name.size + 4 + answer)
        IpPacket.put16(out, 0, q.id)
        out[2] = 0x81.toByte() // QR + RD
        out[3] = (0x80 or rcode).toByte() // RA + rcode
        IpPacket.put16(out, 4, 1)
        IpPacket.put16(out, 6, if (rdata != null) 1 else 0)
        name.copyInto(out, 12)
        var p = 12 + name.size
        IpPacket.put16(out, p, q.type)
        IpPacket.put16(out, p + 2, q.qclass)
        p += 4
        if (rdata != null) {
            IpPacket.put16(out, p, 0xC00C)
            IpPacket.put16(out, p + 2, q.type)
            IpPacket.put16(out, p + 4, q.qclass)
            IpPacket.put16(out, p + 8, TTL)
            IpPacket.put16(out, p + 10, rdata.size)
            rdata.copyInto(out, p + 12)
        }
        return out
    }

    /** ZERO_IP: A -> 0.0.0.0, AAAA -> ::, tipe lain -> jawaban kosong. */
    fun blocked(q: DnsQuestion, mode: BlockMode): ByteArray = when {
        mode == BlockMode.NXDOMAIN -> response(q, 3, null)
        q.type == TYPE_A -> response(q, 0, ByteArray(4))
        q.type == TYPE_AAAA -> response(q, 0, ByteArray(16))
        else -> response(q, 0, null)
    }

    fun servfail(q: DnsQuestion): ByteArray = response(q, 2, null)

    fun isTruncated(b: ByteArray, len: Int) = len > 2 && (u8(b, 2) and 0x02) != 0

    /** Balasan upstream harus cocok dengan ID, nama, dan tipe pertanyaan. */
    fun matches(q: DnsQuestion, b: ByteArray, len: Int): Boolean {
        if (len < 12 || (u8(b, 2) and 0x80) == 0 || IpPacket.u16(b, 0) != q.id) return false
        if (IpPacket.u16(b, 4) == 0) return true
        val (name, next) = readName(b, 0, 12, len) ?: return false
        return next + 4 <= len && name.equals(q.name, ignoreCase = true) && IpPacket.u16(b, next) == q.type
    }
}
