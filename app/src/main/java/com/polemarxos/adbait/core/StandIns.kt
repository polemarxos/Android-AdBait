package com.polemarxos.adbait.core

import java.security.MessageDigest

/**
 * Tells a real answer from what an ad blocker sends instead of it: a stand-in (redirect) file of uBlock Origin
 * or AdGuard, an empty answer, or a refusal. Blockers that filter HTTPS (with their own certificate) can answer
 * for the server, so an HTTP answer alone doesn't prove the ad got through.
 */
class StandIns(private val known: Map<String, String>) {

    data class Verdict(val outcome: Outcome, val detail: String)

    /**
     * [viaBlocker]: the answer came through the blocker's own certificate (HTTPS filtering) or over plain HTTP,
     * so the blocker could have written it. [body] may be cut at the read limit ([complete] = false).
     */
    fun judge(target: Target, code: Int, body: ByteArray, complete: Boolean, viaBlocker: Boolean, ip: String): Verdict {
        val got = Verdict(Outcome.GOT_THROUGH, "HTTP $code · $ip")
        val ok = code in 200..299
        if (complete && body.isNotEmpty()) {
            known[sha256(body)]?.let { return Verdict(Outcome.BLOCKED, "replaced by a stand-in (${it.substringAfter('/')})") }
        }
        target.img?.let { (w, h) ->
            if (!ok) return if (viaBlocker) Verdict(Outcome.BLOCKED, "refused by the blocker (HTTP $code)") else got
            val size = imageSize(body) ?: return Verdict(Outcome.BLOCKED, "replaced by a stand-in (not the real picture)")
            return if (size == w to h) Verdict(Outcome.GOT_THROUGH, "real ${w}×$h picture · $ip")
            else Verdict(Outcome.BLOCKED, "replaced by a stand-in (${size.first}×${size.second} picture)")
        }
        if (!viaBlocker) return got
        val script = target.check != null
        if (script && !ok && code !in 300..399) return Verdict(Outcome.BLOCKED, "refused by the blocker (HTTP $code)")
        if (script && ok && body.size < MIN_SCRIPT && complete) {
            return Verdict(Outcome.BLOCKED, if (body.isEmpty()) "empty answer from the blocker" else "replaced by a stand-in (${body.size} bytes)")
        }
        return got
    }

    companion object {
        /** Every real ad script in the list is at least 4 KB; stand-ins like noop.js are a few bytes. */
        const val MIN_SCRIPT = 2048

        fun parse(text: String): StandIns = StandIns(
            text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
                .mapNotNull { l -> l.split(' ', limit = 2).takeIf { it.size == 2 && it[0].length == 64 }?.let { it[0] to it[1] } }
                .toMap()
        )

        fun sha256(b: ByteArray): String =
            MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

        /** Width × height of a PNG, GIF or ICO picture (largest icon in an ICO), or null when it isn't one. */
        fun imageSize(b: ByteArray): Pair<Int, Int>? {
            fun u8(i: Int) = b[i].toInt() and 0xFF
            fun be32(i: Int) = (u8(i) shl 24) or (u8(i + 1) shl 16) or (u8(i + 2) shl 8) or u8(i + 3)
            fun le16(i: Int) = u8(i) or (u8(i + 1) shl 8)
            return runCatching {
                when {
                    b.size >= 24 && u8(0) == 0x89 && b[1] == 'P'.code.toByte() && b[2] == 'N'.code.toByte() ->
                        be32(16) to be32(20)
                    b.size >= 10 && b[0] == 'G'.code.toByte() && b[1] == 'I'.code.toByte() && b[2] == 'F'.code.toByte() ->
                        le16(6) to le16(8)
                    b.size >= 22 && le16(0) == 0 && le16(2) == 1 && le16(4) in 1..64 -> {
                        val n = le16(4)
                        (0 until n).map { i ->
                            val e = 6 + i * 16
                            (if (u8(e) == 0) 256 else u8(e)) to (if (u8(e + 1) == 0) 256 else u8(e + 1))
                        }.maxBy { it.first * it.second }
                    }
                    else -> null
                }
            }.getOrNull()
        }
    }
}
