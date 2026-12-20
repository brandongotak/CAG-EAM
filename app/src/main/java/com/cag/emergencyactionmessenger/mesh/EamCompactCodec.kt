package com.cag.emergencyactionmessenger.mesh

/**
 * Compact wire format for EAMs sent over Meshtastic LoRa, which only carries a single
 * ~200-byte packet per send (no multipart like SMS). The verbose label format used for
 * SMS/display ("3. Security Status: Green") is too large to fit a full 9-line EAM, so this
 * shrinks labels to "L3:" tags and status words to single-letter codes on the wire, then
 * expands back to the exact verbose template on receive so existing parsing/display code
 * doesn't need to know the difference.
 */
object EamCompactCodec {
    private val STATUS_TO_CODE = mapOf("Green+" to "G+", "Green" to "G", "Yellow" to "Y", "Red" to "R")
    private val CODE_TO_STATUS = STATUS_TO_CODE.entries.associate { (k, v) -> v to k }

    private fun encodeStatus(word: String) = STATUS_TO_CODE[word.trim()] ?: word.trim()
    private fun decodeStatus(code: String) = CODE_TO_STATUS[code.trim()] ?: code.trim()

    /** True if [body] is the compact mesh wire format rather than the verbose SMS/display format. */
    fun isCompact(body: String): Boolean = body.lines().getOrNull(1)?.startsWith("CS:") == true

    /** Verbose `buildEamBody()` output -> compact wire format for a single Meshtastic packet. */
    fun encode(verboseBody: String): String {
        fun field(pattern: String) = Regex(pattern, RegexOption.IGNORE_CASE)
            .find(verboseBody)?.groupValues?.getOrNull(1)?.trim().orEmpty()

        val number = Regex("""CAG-EAM\s*#(\d+)""", RegexOption.IGNORE_CASE)
            .find(verboseBody)?.groupValues?.getOrNull(1)?.let { " #$it" }.orEmpty()
        val callsign = field("""Callsign:[ \t]*(.+)""")
        val location = field("""1\.\s*Location:[ \t]*(.+)""")
        val group = Regex("""2\.\s*Group #:\s*(\d+)\s*/\s*(\d+)\s*defense capable""", RegexOption.IGNORE_CASE)
            .find(verboseBody)?.let { "${it.groupValues[1]}/${it.groupValues[2]}" } ?: ""
        val sec = encodeStatus(field("""3\.\s*Security Status:[ \t]*(.+)"""))
        val secCap = encodeStatus(field("""4\.\s*Security Capability:[ \t]*(.+)"""))
        val prep = encodeStatus(field("""5\.\s*Preparedness Status:[ \t]*(.+)"""))
        val med = encodeStatus(field("""6\.\s*Medical Status:[ \t]*(.+)"""))
        val mob = encodeStatus(field("""7\.\s*Mobility Status:[ \t]*(.+)"""))
        val commsStatus = encodeStatus(field("""8\.\s*Comms Status:[ \t]*(.+)"""))
        val commsMethod = field("""9\.\s*Comms Method:[ \t]*(.+)""")

        return "CAG-EAM$number\nCS:$callsign\nL1:$location\nL2:$group\n" +
            "L3:$sec L4:$secCap L5:$prep L6:$med L7:$mob L8:$commsStatus\nL9:$commsMethod"
    }

    /** Compact wire format -> verbose `buildEamBody()`-equivalent text, for storage/display/parsing. */
    fun decode(compactBody: String): String {
        fun field(pattern: String) = Regex(pattern, RegexOption.IGNORE_CASE)
            .find(compactBody)?.groupValues?.getOrNull(1)?.trim().orEmpty()

        val number = Regex("""CAG-EAM\s*#(\d+)""", RegexOption.IGNORE_CASE)
            .find(compactBody)?.groupValues?.getOrNull(1)?.let { " #$it" }.orEmpty()
        val callsign = field("""CS:(.+)""")
        val location = field("""L1:(.+)""")
        val group = Regex("""L2:(\d+)/(\d+)""").find(compactBody)
            ?.let { "${it.groupValues[1]} / ${it.groupValues[2]} defense capable" } ?: ""
        val statuses = Regex("""L3:(\S+)\s+L4:(\S+)\s+L5:(\S+)\s+L6:(\S+)\s+L7:(\S+)\s+L8:(\S+)""")
            .find(compactBody)?.groupValues
        val (sec, secCap, prep, med, mob, commsStatus) = if (statuses != null) {
            listOf(1, 2, 3, 4, 5, 6).map { decodeStatus(statuses[it]) }
        } else listOf("", "", "", "", "", "")
        val commsMethod = field("""L9:(.+)""")

        return """
CAG-EAM$number
Callsign: $callsign
1. Location: $location
2. Group #: $group
3. Security Status: $sec
4. Security Capability: $secCap
5. Preparedness Status: $prep
6. Medical Status: $med
7. Mobility Status: $mob
8. Comms Status: $commsStatus
9. Comms Method: $commsMethod
""".trimIndent()
    }
}

private operator fun <T> List<T>.component6(): T = this[5]
