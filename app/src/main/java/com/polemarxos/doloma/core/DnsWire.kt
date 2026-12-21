package com.polemarxos.doloma.core

import java.io.ByteArrayOutputStream

/** Minimal DNS message encoder/decoder for the plain-DNS (UDP 53) bypass test. */
object DnsWire {
    const val A = 1
    const val AAAA = 28

    fun query(id: Int, name: String, type: Int = A): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(id shr 8 and 0xFF); out.write(id and 0xFF)
        out.write(0x01); out.write(0x00) // RD
        out.write(0); out.write(1) // QDCOUNT
        repeat(6) { out.write(0) }
        for (label in name.trimEnd('.').split('.')) {
            val b = label.toByteArray(Charsets.US_ASCII)
            require(b.size in 1..63) { "bad label" }
            out.write(b.size); out.write(b)
        }
        out.write(0)
        out.write(type shr 8); out.write(type and 0xFF)
        out.write(0); out.write(1) // IN
        return out.toByteArray()
    }

    data class Answer(val id: Int, val rcode: Int, val addresses: List<String>)

    /** Addresses (A and AAAA) in the answer section; null when the message can't be read. */
    fun parse(msg: ByteArray, len: Int = msg.size): Answer? = runCatching {
        fun u8(i: Int): Int { require(i < len); return msg[i].toInt() and 0xFF }
        fun u16(i: Int) = (u8(i) shl 8) or u8(i + 1)
        fun skipName(start: Int): Int {
            var i = start
            while (true) {
                val l = u8(i)
                when {
                    l == 0 -> return i + 1
                    l and 0xC0 == 0xC0 -> return i + 2
                    else -> i += l + 1
                }
            }
        }
        val id = u16(0)
        val rcode = u8(3) and 0x0F
        val qd = u16(4)
        val an = u16(6)
        var p = 12
        repeat(qd) { p = skipName(p) + 4 }
        val out = mutableListOf<String>()
        repeat(an) {
            p = skipName(p)
            val type = u16(p)
            val rdLen = u16(p + 8)
            val rd = p + 10
            if (type == A && rdLen == 4) out += (0 until 4).joinToString(".") { u8(rd + it).toString() }
            if (type == AAAA && rdLen == 16) {
                out += (0 until 8).joinToString(":") { Integer.toHexString(u16(rd + it * 2)) }
            }
            p = rd + rdLen
        }
        Answer(id, rcode, out)
    }.getOrNull()

    /** Answers that DNS ad blockers give instead of the real address. */
    fun isSinkhole(ip: String): Boolean {
        val v = ip.lowercase().removePrefix("/")
        if (v == "0.0.0.0" || v == "::" || v == "0:0:0:0:0:0:0:0" || v == "::1" || v == "0:0:0:0:0:0:0:1") return true
        if (v.startsWith("127.")) return true
        if (v.startsWith("0.")) return true
        return false
    }

    /** Private/local addresses: a public ad server never has one, so it is the blocker's own address. */
    fun isLocal(ip: String): Boolean {
        val v = ip.lowercase().removePrefix("/")
        if (v.startsWith("10.") || v.startsWith("192.168.") || v.startsWith("169.254.")) return true
        if (v.startsWith("172.")) {
            val second = v.split('.').getOrNull(1)?.toIntOrNull() ?: return false
            if (second in 16..31) return true
        }
        if (v.startsWith("100.")) {
            val second = v.split('.').getOrNull(1)?.toIntOrNull() ?: return false
            if (second in 64..127) return true
        }
        if (v.startsWith("fc") || v.startsWith("fd") || v.startsWith("fe80")) return true
        return false
    }
}

/** QUIC version-negotiation probe: any QUIC server answers an unknown version with a VN packet. */
object Quic {
    fun probe(random: java.util.Random): ByteArray {
        val p = ByteArray(1200)
        p[0] = (0xC0 or (random.nextInt() and 0x0F)).toByte()
        // Reserved "greasing" version 0x?a?a?a?a: never supported, so the server must answer.
        p[1] = 0x1a; p[2] = 0x2a; p[3] = 0x3a; p[4] = 0x4a
        p[5] = 8
        for (i in 6 until 14) p[i] = random.nextInt().toByte()
        p[14] = 8
        for (i in 15 until 23) p[i] = random.nextInt().toByte()
        return p
    }

    /** Long header with version 0 = version negotiation. */
    fun isVersionNegotiation(b: ByteArray, len: Int): Boolean =
        len >= 7 && (b[0].toInt() and 0x80) != 0 && b[1].toInt() == 0 && b[2].toInt() == 0 && b[3].toInt() == 0 && b[4].toInt() == 0
}
