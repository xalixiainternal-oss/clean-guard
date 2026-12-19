package com.cleanguard.app.tools.core

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * AES-GCM per blok 1 MB agar file besar tidak ditampung di RAM.
 * AAD = id file + nomor blok + penanda blok terakhir, sehingga pemotongan atau penukaran blok terdeteksi.
 */
object VaultCrypto {
    private const val MAGIC = 0x43475631 // "CGV1"
    private const val CHUNK = 1 shl 20
    private const val TRANSFORM = "AES/GCM/NoPadding"

    private fun aad(id: ByteArray, index: Int, last: Boolean): ByteArray =
        ByteBuffer.allocate(id.size + 5).put(id).putInt(index).put(if (last) 1 else 0).array()

    private fun fill(input: InputStream, buf: ByteArray): Int {
        var n = 0
        while (n < buf.size) {
            val r = input.read(buf, n, buf.size - n)
            if (r < 0) break
            n += r
        }
        return n
    }

    /** Mengembalikan jumlah byte asli. Stream tidak ditutup. */
    fun encrypt(key: SecretKey, input: InputStream, output: OutputStream): Long {
        val out = DataOutputStream(output)
        val id = ByteArray(16).also { SecureRandom().nextBytes(it) }
        out.writeInt(MAGIC)
        out.write(id)
        var current = ByteArray(CHUNK)
        var next = ByteArray(CHUNK)
        var length = fill(input, current)
        var index = 0
        var total = 0L
        while (true) {
            val nextLength = if (length == CHUNK) fill(input, next) else 0
            val last = nextLength == 0
            val cipher = Cipher.getInstance(TRANSFORM)
            cipher.init(Cipher.ENCRYPT_MODE, key) // IV acak dari penyedia (wajib untuk Keystore)
            cipher.updateAAD(aad(id, index, last))
            val sealed = cipher.doFinal(current, 0, length)
            out.writeByte(cipher.iv.size)
            out.write(cipher.iv)
            out.writeByte(if (last) 1 else 0)
            out.writeInt(sealed.size)
            out.write(sealed)
            total += length
            if (last) break
            current = next.also { next = current }
            length = nextLength
            index++
        }
        out.flush()
        return total
    }

    /** Melempar exception bila data rusak, terpotong, atau kuncinya salah. */
    fun decrypt(key: SecretKey, input: InputStream, output: OutputStream): Long {
        val data = DataInputStream(input)
        require(data.readInt() == MAGIC) { "bukan file brankas" }
        val id = ByteArray(16).also { data.readFully(it) }
        var index = 0
        var total = 0L
        while (true) {
            val iv = ByteArray(data.readUnsignedByte()).also { data.readFully(it) }
            val last = data.readUnsignedByte() == 1
            val size = data.readInt()
            require(size in 16..CHUNK + 16) { "blok rusak" }
            val sealed = ByteArray(size).also { data.readFully(it) }
            val cipher = Cipher.getInstance(TRANSFORM)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            cipher.updateAAD(aad(id, index, last))
            val plain = cipher.doFinal(sealed)
            output.write(plain)
            total += plain.size
            if (last) return total
            index++
        }
    }
}
