package com.cleanguard.app.adblock.core

enum class Category(val label: String) {
    ADS("Iklan"), TRACKER("Pelacak"), MALWARE("Malware/Phishing"), ADULT("Dewasa"), CUSTOM("Aturan sendiri")
}

data class Rule(val domain: String, val allow: Boolean)

/** Format hosts, daftar domain polos, dan AdGuard sederhana (||domain^, @@||domain^). */
object BlocklistParser {
    private val localNames = setOf(
        "localhost", "localhost.localdomain", "local", "broadcasthost", "ip6-localhost", "ip6-loopback",
        "ip6-localnet", "ip6-mcastprefix", "ip6-allnodes", "ip6-allrouters", "ip6-allhosts", "0.0.0.0",
    )
    private val hostsIps = setOf("0.0.0.0", "127.0.0.1", "::", "::1")
    private val whitespace = Regex("\\s+")

    /** Huruf kecil, tanpa titik akhir; null bila bukan nama domain yang sah. */
    fun normalize(raw: String): String? {
        val d = raw.trim().trimEnd('.').lowercase()
        if (d.length !in 3..253 || '.' !in d || d.startsWith('.') || ".." in d || d in localNames) return null
        if (d.any { !(it in 'a'..'z' || it in '0'..'9' || it == '-' || it == '.' || it == '_') }) return null
        if (d.all { it.isDigit() || it == '.' }) return null
        return d
    }

    fun parseLine(line: String, out: (Rule) -> Unit) {
        var s = line.trim()
        if (s.isEmpty() || s[0] == '#' || s[0] == '!' || s[0] == '[') return
        val allow = s.startsWith("@@")
        if (allow) s = s.substring(2)
        if (s.startsWith("||")) {
            val caret = s.indexOf('^')
            if (caret < 0) return
            // Aturan dengan opsi ($...) atau path tidak bisa diterapkan di level DNS, kecuali $important.
            val rest = s.substring(caret + 1)
            if (rest.isNotEmpty() && rest != "|" && rest != "\$important") return
            normalize(s.substring(2, caret))?.let { out(Rule(it, allow)) }
            return
        }
        if (allow) return
        val parts = s.substringBefore('#').trim().split(whitespace)
        if (parts.size == 1) normalize(parts[0])?.let { out(Rule(it, false)) }
        else if (parts[0] in hostsIps) {
            for (i in 1 until parts.size) normalize(parts[i])?.let { out(Rule(it, false)) }
        }
    }
}

/** Domain induk ikut mencocokkan subdomain. */
fun Set<String>.containsDomainOrParent(domain: String): Boolean {
    var d = domain
    while (true) {
        if (d in this) return true
        val dot = d.indexOf('.')
        if (dot < 0) return false
        d = d.substring(dot + 1)
    }
}

/** Daftar blokir gabungan. Nilai map = bit kategori. */
class DomainMatcher(
    private val blocked: Map<String, Int> = emptyMap(),
    private val exceptions: Set<String> = emptySet(),
) {
    val size: Int get() = blocked.size

    /**
     * Kategori pemblokir, atau null bila diizinkan.
     * Urutan: whitelist pengguna (menang) -> aturan sendiri -> pengecualian daftar -> daftar.
     * [name] harus huruf kecil.
     */
    fun match(name: String, whitelist: Set<String>, custom: Set<String>): Category? {
        if (whitelist.containsDomainOrParent(name)) return null
        if (custom.containsDomainOrParent(name)) return Category.CUSTOM
        if (exceptions.containsDomainOrParent(name)) return null
        var d = name
        var mask = 0
        while (true) {
            mask = mask or (blocked[d] ?: 0)
            val dot = d.indexOf('.')
            if (dot < 0) break
            d = d.substring(dot + 1)
        }
        if (mask == 0) return null
        return priority.first { mask and (1 shl it.ordinal) != 0 }
    }

    class Builder {
        private val blocked = HashMap<String, Int>(1 shl 16)
        private val exceptions = HashSet<String>()

        /** Mengembalikan jumlah aturan blokir yang terbaca. */
        fun add(lines: Sequence<String>, category: Category): Int {
            var n = 0
            val bit = 1 shl category.ordinal
            for (line in lines) BlocklistParser.parseLine(line) { r ->
                if (r.allow) exceptions.add(r.domain)
                else { blocked[r.domain] = (blocked[r.domain] ?: 0) or bit; n++ }
            }
            return n
        }

        fun build() = DomainMatcher(blocked, exceptions)
    }

    private companion object {
        val priority = listOf(Category.MALWARE, Category.ADULT, Category.TRACKER, Category.ADS, Category.CUSTOM)
    }
}
