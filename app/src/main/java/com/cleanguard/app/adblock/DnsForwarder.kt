package com.cleanguard.app.adblock

import android.net.Network
import android.net.VpnService
import com.cleanguard.app.adblock.core.Dns
import com.cleanguard.app.adblock.core.DnsQuestion
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

data class Upstream(val network: Network?, val servers: List<InetAddress>)

/** Meneruskan query ke DNS upstream lewat socket yang di-protect(); tiap thread memakai ulang socket dan buffernya. */
class DnsForwarder(private val vpn: VpnService, private val upstream: () -> Upstream) {
    private class Worker {
        var socket: DatagramSocket? = null
        var network: Network? = null
        val buffer = ByteArray(4096)
    }

    private val local = ThreadLocal<Worker>()
    private val workers = java.util.Collections.synchronizedList(mutableListOf<Worker>())
    private val pool = ThreadPoolExecutor(
        8, 8, 30, TimeUnit.SECONDS, ArrayBlockingQueue(128), ThreadPoolExecutor.DiscardOldestPolicy(),
    ).apply { allowCoreThreadTimeOut(false) }

    fun submit(query: ByteArray, q: DnsQuestion, reply: (ByteArray, Int) -> Unit) {
        pool.execute {
            val w = local.get() ?: Worker().also { local.set(it); workers.add(it) }
            val up = upstream()
            for (server in up.servers.take(2)) {
                val n = runCatching { udp(w, up.network, server, query, q) }.getOrNull() ?: continue
                if (Dns.isTruncated(w.buffer, n)) {
                    val full = runCatching { tcp(up.network, server, query) }.getOrNull()
                    if (full != null && full.size <= MAX_REPLY && Dns.matches(q, full, full.size)) {
                        reply(full, full.size)
                        return@execute
                    }
                }
                reply(w.buffer, n)
                return@execute
            }
            val fail = Dns.servfail(q)
            reply(fail, fail.size)
        }
    }

    private fun socket(w: Worker, network: Network?): DatagramSocket {
        w.socket?.let { if (w.network == network && !it.isClosed) return it else it.close() }
        val s = DatagramSocket()
        check(vpn.protect(s)) { "protect gagal" }
        network?.bindSocket(s)
        s.soTimeout = 2500
        w.socket = s
        w.network = network
        return s
    }

    private fun udp(w: Worker, network: Network?, server: InetAddress, query: ByteArray, q: DnsQuestion): Int {
        val s = socket(w, network)
        try {
            s.send(DatagramPacket(query, query.size, InetSocketAddress(server, 53)))
            val p = DatagramPacket(w.buffer, w.buffer.size)
            val deadline = System.nanoTime() + 2_500_000_000L
            while (System.nanoTime() < deadline) {
                p.length = w.buffer.size
                s.receive(p)
                // Abaikan balasan basi dari query sebelumnya atau dari alamat lain.
                if (p.address == server && Dns.matches(q, w.buffer, p.length)) return p.length
            }
            error("timeout")
        } catch (e: Exception) {
            s.close()
            throw e
        }
    }

    private fun tcp(network: Network?, server: InetAddress, query: ByteArray): ByteArray = Socket().use { s ->
        s.bind(null)
        check(vpn.protect(s)) { "protect gagal" }
        network?.bindSocket(s)
        s.soTimeout = 3000
        s.connect(InetSocketAddress(server, 53), 3000)
        DataOutputStream(s.getOutputStream()).apply { writeShort(query.size); write(query); flush() }
        val input = DataInputStream(s.getInputStream())
        ByteArray(input.readUnsignedShort()).also { input.readFully(it) }
    }

    fun close() {
        pool.shutdownNow()
        synchronized(workers) { workers.forEach { it.socket?.close() } }
    }

    private companion object { const val MAX_REPLY = 4000 }
}
