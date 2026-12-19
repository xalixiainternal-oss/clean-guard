package com.cleanguard.app.adblock

import android.os.ParcelFileDescriptor
import android.system.Os
import android.system.OsConstants
import android.system.StructPollfd
import com.cleanguard.app.adblock.core.IpPacket
import com.cleanguard.app.adblock.core.UdpDatagram
import java.io.FileInputStream
import java.io.FileOutputStream

/** Thread khusus pembaca TUN. Buffer baca dipakai ulang; poll() memungkinkan berhenti bersih. */
class TunLoop(
    private val tun: ParcelFileDescriptor,
    private val onQuery: (TunLoop, UdpDatagram, ByteArray) -> Unit,
) {
    private val stopPipe = Os.pipe()
    private val output = FileOutputStream(tun.fileDescriptor)
    @Volatile private var closed = false

    private val thread = Thread({ run() }, "cleanguard-tun").also { it.start() }

    fun write(packet: ByteArray) {
        synchronized(output) { if (!closed) runCatching { output.write(packet) } }
    }

    private fun run() {
        val input = FileInputStream(tun.fileDescriptor)
        val buf = ByteArray(32767)
        val fds = arrayOf(
            StructPollfd().apply { fd = tun.fileDescriptor; events = OsConstants.POLLIN.toShort() },
            StructPollfd().apply { fd = stopPipe[0]; events = OsConstants.POLLIN.toShort() },
        )
        try {
            while (!closed) {
                Os.poll(fds, -1)
                if (fds[1].revents.toInt() != 0) break
                if (fds[0].revents.toInt() and (OsConstants.POLLERR or OsConstants.POLLHUP) != 0) break
                val len = input.read(buf)
                if (len <= 0) continue
                // Satu paket rusak tidak boleh mematikan filter.
                runCatching {
                    val d = IpPacket.parseUdp(buf, len)
                    if (d == null) IpPacket.buildTcpReset(buf, len)?.let(::write)
                    else if (d.dstPort == 53) {
                        onQuery(this, d, buf.copyOfRange(d.payloadOffset, d.payloadOffset + d.payloadLength))
                    }
                }
            }
        } catch (_: Exception) {
            // fd ditutup saat berhenti
        }
    }

    fun close() {
        if (closed) return
        runCatching { Os.write(stopPipe[1], byteArrayOf(1), 0, 1) }
        runCatching { thread.join(1000) }
        synchronized(output) { closed = true }
        runCatching { tun.close() }
        stopPipe.forEach { runCatching { Os.close(it) } }
    }
}
