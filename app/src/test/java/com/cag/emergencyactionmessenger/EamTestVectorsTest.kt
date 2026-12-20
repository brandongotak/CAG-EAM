package com.cag.emergencyactionmessenger

import com.cag.emergencyactionmessenger.data.AppDao
import com.cag.emergencyactionmessenger.data.ReceivedMessageEntity
import com.cag.emergencyactionmessenger.data.Repository
import com.cag.emergencyactionmessenger.mesh.EamCompactCodec
import com.cag.emergencyactionmessenger.mesh.MeshtasticHelper
import com.cag.emergencyactionmessenger.ui.screens.CommsEntry
import com.cag.emergencyactionmessenger.ui.screens.CommsType
import com.cag.emergencyactionmessenger.ui.screens.buildEamBody
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.lang.reflect.Proxy

/**
 * Checks the EAM text formats against docs/eam-test-vectors.json, the file the iOS app
 * tests against too. If this test fails after an intentional format change, regenerate
 * the file and make the matching change in the iOS app:
 *
 *   PowerShell:  $env:EAM_REGENERATE_VECTORS = "1"; .\gradlew.bat testDebugUnitTest --tests "*EamTestVectorsTest*"
 *   macOS/Linux: EAM_REGENERATE_VECTORS=1 ./gradlew testDebugUnitTest --tests "*EamTestVectorsTest*"
 *
 * Every expected value is produced by the app's own code (buildEamBody, EamCompactCodec,
 * MeshtasticHelper's truncation, Repository's parser), never written by hand.
 */
class EamTestVectorsTest {

    // ───────────────────────── Inputs ─────────────────────────

    private class Case(
        val name: String,
        val description: String,
        val verbose: String
    )

    /** Builds the verbose text exactly as the Send screen and AppViewModel.sendEam() do. */
    private fun form(
        number: Long?, callsign: String, location: String, people: String, defense: String,
        statuses: List<String>, comms: List<CommsEntry>
    ): String {
        val body = buildEamBody(
            callsign, location, people, defense,
            statuses[0], statuses[1], statuses[2], statuses[3], statuses[4], statuses[5], comms
        )
        return if (number != null) body.replaceFirst("CAG-EAM", "CAG-EAM #$number") else body
    }

    private val allGreen = List(6) { "Green" }

    private fun cases(): List<Case> {
        val list = mutableListOf(
            Case(
                "all-green-numbered",
                "Typical EAM: numbered, decimal coordinates, every status Green, one comms method.",
                form(12, "ALPHA 1", "38.8977, -77.0365", "4", "2", allGreen, listOf(CommsEntry(CommsType.GMRS, "15")))
            ),
            Case(
                "mixed-statuses-multiple-comms",
                "Red, Yellow, Green and Green+ statuses; MGRS location (no coordinates to extract); three comms methods in priority order.",
                form(
                    7, "BRAVO", "18S UJ 23371 06519", "6", "3",
                    listOf("Red", "Yellow", "Green+", "Green", "Yellow", "Red"),
                    listOf(CommsEntry(CommsType.FRS, "3"), CommsEntry(CommsType.HAM_SIMPLEX, "146.520"), CommsEntry(CommsType.SIGNAL))
                )
            ),
            Case(
                "unnumbered",
                "EAM text before a number is assigned, as produced by the form preview and Copy EAM.",
                form(null, "CHARLIE", "39.7392, -104.9903", "2", "1", allGreen, listOf(CommsEntry(CommsType.PHONE, "555-0100")))
            ),
            Case(
                "empty-line-2",
                "Group size left blank. Line 2 is empty in the compact form and comes back without numbers.",
                form(3, "DELTA", "34.0522, -118.2437", "", "", allGreen, listOf(CommsEntry(CommsType.MURS, "2")))
            ),
            Case(
                "blank-form",
                "Form sent with nothing filled in: default statuses, no callsign, location, group size or comms method.",
                form(1, "", "", "", "", listOf("Green", "Green", "Green", "Green", "Green", "Yellow"), emptyList())
            ),
            Case(
                "southern-eastern-coordinates",
                "Negative latitude and positive longitude.",
                form(20, "ECHO", "-33.8688, 151.2093", "3", "1", allGreen, listOf(CommsEntry(CommsType.INREACH)))
            ),
            Case(
                "address-location",
                "Location is a street address containing a comma; no coordinates are extracted.",
                form(21, "FOXTROT", "123 Main St, Springfield", "5", "2", allGreen, listOf(CommsEntry(CommsType.HAM_REPEATER, "147.120 PL 123.0")))
            ),
            Case(
                "hand-typed-lowercase-statuses",
                "Verbose text typed by hand with lowercase and uppercase status words. The parser normalises them; the compact encoder passes unrecognised spellings through unchanged.",
                "CAG-EAM #30\nCallsign: GOLF\n1. Location: 40.7128, -74.0060\n2. Group #: 2 / 2 defense capable\n" +
                    "3. Security Status: green\n4. Security Capability: RED\n5. Preparedness Status: yellow\n" +
                    "6. Medical Status: Green+\n7. Mobility Status: green+\n8. Comms Status: purple\n9. Comms Method: GMRS 7"
            ),
            Case(
                "long-truncated",
                "Compact form exceeds the mesh size limit and is cut. The receiver loses the end of line 9.",
                form(
                    45, "HOTEL ACTUAL", "Rally point bravo, north side of the reservoir access road", "12", "7",
                    listOf("Yellow", "Yellow", "Green", "Red", "Yellow", "Green"),
                    listOf(
                        CommsEntry(CommsType.GMRS, "15"), CommsEntry(CommsType.HAM_SIMPLEX, "146.520"),
                        CommsEntry(CommsType.HF_VOICE, "7.185"), CommsEntry(CommsType.WINLINK),
                        CommsEntry(CommsType.OTHER, "runner to the fire station")
                    )
                )
            ),
        )
        list += truncatedMidCharacterCase()
        list += Case(
            "not-an-eam",
            "Text that does not start with CAG-EAM. It must not be stored as a received EAM (parsed is null). The encoder does not validate its input, so encoding it still yields an empty compact EAM; apps must only encode real EAM text.",
            "Running late, be there at 5"
        )
        return list
    }

    /**
     * A case whose compact form is cut exactly where a two-byte character (the degree sign in
     * the comms priority list) straddles the limit, so the cut has to back off by one byte.
     * The padding length is searched for so the case stays valid if the format changes.
     */
    private fun truncatedMidCharacterCase(): Case {
        val comms = listOf(
            CommsEntry(CommsType.FRS, "3"), CommsEntry(CommsType.GMRS, "15"),
            CommsEntry(CommsType.MURS, "2"), CommsEntry(CommsType.HAM_SIMPLEX, "146.520"),
            CommsEntry(CommsType.HF_VOICE, "7.185"), CommsEntry(CommsType.HF_DIGITAL, "14.080 JS8Call"),
            CommsEntry(CommsType.TELEGRAM), CommsEntry(CommsType.WINLINK)
        )
        for (pad in 0..120) {
            val verbose = form(46, "INDIA", "Grid " + "X".repeat(pad), "8", "4", allGreen, comms)
            val bytes = EamCompactCodec.encode(verbose).toByteArray(Charsets.UTF_8)
            if (bytes.size > maxMeshBytes && (bytes[maxMeshBytes].toInt() and 0xC0) == 0x80) {
                return Case(
                    "truncated-mid-character",
                    "The size limit falls in the middle of a two-byte character (a degree sign), so the cut backs off to the previous whole character and the payload is one byte under the limit.",
                    verbose
                )
            }
        }
        error("could not construct a mid-character truncation case")
    }

    // ───────────────── The app's real behaviour ─────────────────

    private val maxMeshBytes: Int = MeshtasticHelper::class.java.getDeclaredField("MAX_MESH_BYTES")
        .apply { isAccessible = true }.getInt(null)

    private val truncateMethod = MeshtasticHelper::class.java
        .getDeclaredMethod("truncateUtf8", ByteArray::class.java, Int::class.javaPrimitiveType)
        .apply { isAccessible = true }

    /** What MeshtasticHelper.send() puts on the radio for a given compact text. */
    private fun meshPayload(compact: String): String {
        val bytes = compact.toByteArray(Charsets.UTF_8)
        if (bytes.size <= maxMeshBytes) return compact
        return String(truncateMethod.invoke(MeshtasticHelper, bytes, maxMeshBytes) as ByteArray, Charsets.UTF_8)
    }

    /** Runs the app's receive path and returns what it would store, or null if it stores nothing. */
    private fun parse(body: String): ReceivedMessageEntity? {
        var stored: ReceivedMessageEntity? = null
        val dao = Proxy.newProxyInstance(AppDao::class.java.classLoader, arrayOf(AppDao::class.java)) { _, method, args ->
            when {
                method.name == "insertReceivedMessage" -> { stored = args!![0] as ReceivedMessageEntity; 1L }
                Flow::class.java.isAssignableFrom(method.returnType) -> emptyFlow<Any>()
                else -> throw UnsupportedOperationException(method.name)
            }
        } as AppDao
        runBlocking { Repository(dao).recordIncomingNet(1, "tester", body, 0) }
        return stored
    }

    private class Vector(
        val name: String, val description: String, val verbose: String,
        val compact: String, val meshPayload: String, val decoded: String,
        val parsed: ReceivedMessageEntity?, val parsedFromDecoded: ReceivedMessageEntity?
    ) {
        val compactBytes get() = compact.toByteArray(Charsets.UTF_8).size
        val meshPayloadBytes get() = meshPayload.toByteArray(Charsets.UTF_8).size
        val truncated get() = meshPayload != compact
    }

    private fun compute(case: Case): Vector {
        val compact = EamCompactCodec.encode(case.verbose)
        val payload = meshPayload(compact)
        val decoded = EamCompactCodec.decode(payload)
        return Vector(case.name, case.description, case.verbose, compact, payload, decoded, parse(case.verbose), parse(decoded))
    }

    // ───────────────────────── JSON ─────────────────────────

    private fun q(s: String?): String {
        if (s == null) return "null"
        val sb = StringBuilder("\"")
        for (c in s) when (c) {
            '\\' -> sb.append("\\\\"); '"' -> sb.append("\\\""); '\n' -> sb.append("\\n")
            '\r' -> sb.append("\\r"); '\t' -> sb.append("\\t")
            else -> if (c < ' ') sb.append("\\u%04x".format(c.code)) else sb.append(c)
        }
        return sb.append('"').toString()
    }

    private fun parsedJson(e: ReceivedMessageEntity?, indent: String): String {
        if (e == null) return "null"
        val i = "$indent  "
        return "{\n" +
            "$i\"eamNumber\": ${e.eamNumber ?: "null"},\n" +
            "$i\"callsign\": ${q(e.callsign)},\n" +
            "$i\"latitude\": ${e.latitude ?: "null"},\n" +
            "$i\"longitude\": ${e.longitude ?: "null"},\n" +
            "$i\"securityStatus\": ${q(e.securityStatus)},\n" +
            "$i\"securityCapability\": ${q(e.securityCapability)},\n" +
            "$i\"preparedness\": ${q(e.preparedness)},\n" +
            "$i\"medicalStatus\": ${q(e.medicalStatus)},\n" +
            "$i\"mobilityStatus\": ${q(e.mobilityStatus)},\n" +
            "$i\"commsStatus\": ${q(e.commsStatus)}\n" +
            "$indent}"
    }

    private fun render(vectors: List<Vector>): String {
        val sb = StringBuilder()
        sb.append("{\n")
        sb.append("  \"formatVersion\": 1,\n")
        sb.append("  \"generatedBy\": \"CAG-EAM Android EamTestVectorsTest; do not edit by hand\",\n")
        sb.append("  \"maxMeshBytes\": $maxMeshBytes,\n")
        sb.append("  \"fields\": {\n")
        sb.append("    \"verbose\": \"The full EAM text, as sent over SMS and the internet channel.\",\n")
        sb.append("    \"compact\": \"encode(verbose): the compact form built for mesh.\",\n")
        sb.append("    \"meshPayload\": \"compact cut to maxMeshBytes of UTF-8 without splitting a character; this is what goes on the radio.\",\n")
        sb.append("    \"decoded\": \"decode(meshPayload): the verbose text a mesh receiver reconstructs.\",\n")
        sb.append("    \"isCompact\": \"isCompact(verbose) is always false; isCompact(compact) and isCompact(meshPayload) are always true.\",\n")
        sb.append("    \"parsed\": \"What the receive path stores for verbose, or null if the text is not an EAM and nothing is stored. Within it, a text field that is null and one that is an empty string both mean the field is missing; treat them as equal.\",\n")
        sb.append("    \"parsedFromDecoded\": \"The same, for decoded: what a mesh receiver stores.\"\n")
        sb.append("  },\n")
        sb.append("  \"vectors\": [\n")
        vectors.forEachIndexed { index, v ->
            sb.append("    {\n")
            sb.append("      \"name\": ${q(v.name)},\n")
            sb.append("      \"description\": ${q(v.description)},\n")
            sb.append("      \"verbose\": ${q(v.verbose)},\n")
            sb.append("      \"compact\": ${q(v.compact)},\n")
            sb.append("      \"compactBytes\": ${v.compactBytes},\n")
            sb.append("      \"truncated\": ${v.truncated},\n")
            sb.append("      \"meshPayload\": ${q(v.meshPayload)},\n")
            sb.append("      \"meshPayloadBytes\": ${v.meshPayloadBytes},\n")
            sb.append("      \"decoded\": ${q(v.decoded)},\n")
            sb.append("      \"parsed\": ${parsedJson(v.parsed, "      ")},\n")
            sb.append("      \"parsedFromDecoded\": ${parsedJson(v.parsedFromDecoded, "      ")}\n")
            sb.append(if (index < vectors.lastIndex) "    },\n" else "    }\n")
        }
        sb.append("  ]\n}\n")
        return sb.toString()
    }

    private fun vectorsFile(): File {
        // Unit tests run with the app module as the working directory.
        val fromModule = File("../docs/eam-test-vectors.json")
        return if (fromModule.parentFile?.isDirectory == true) fromModule else File("docs/eam-test-vectors.json")
    }

    // ───────────────────────── Tests ─────────────────────────

    private fun assertParsed(label: String, expected: JSONObject?, actual: ReceivedMessageEntity?) {
        if (expected == null) { assertEquals("$label should not be stored", null, actual); return }
        requireNotNull(actual) { "$label should be stored as an EAM" }
        fun s(key: String) = if (expected.isNull(key)) null else expected.getString(key)
        assertEquals("$label eamNumber", if (expected.isNull("eamNumber")) null else expected.getLong("eamNumber"), actual.eamNumber)
        assertEquals("$label callsign", s("callsign"), actual.callsign)
        assertEquals("$label latitude", if (expected.isNull("latitude")) null else expected.getDouble("latitude"), actual.latitude)
        assertEquals("$label longitude", if (expected.isNull("longitude")) null else expected.getDouble("longitude"), actual.longitude)
        assertEquals("$label securityStatus", s("securityStatus"), actual.securityStatus)
        assertEquals("$label securityCapability", s("securityCapability"), actual.securityCapability)
        assertEquals("$label preparedness", s("preparedness"), actual.preparedness)
        assertEquals("$label medicalStatus", s("medicalStatus"), actual.medicalStatus)
        assertEquals("$label mobilityStatus", s("mobilityStatus"), actual.mobilityStatus)
        assertEquals("$label commsStatus", s("commsStatus"), actual.commsStatus)
    }

    @Test
    fun appMatchesSharedTestVectors() {
        val generated = render(cases().map(::compute))
        val file = vectorsFile()

        if (System.getenv("EAM_REGENERATE_VECTORS") == "1") {
            file.writeText(generated, Charsets.UTF_8)
            println("Wrote ${file.canonicalPath}")
        }
        assertTrue("Missing ${file.path}; run with EAM_REGENERATE_VECTORS=1 to create it", file.isFile)

        val root = JSONObject(file.readText(Charsets.UTF_8))
        assertEquals("maxMeshBytes", root.getInt("maxMeshBytes"), maxMeshBytes)

        // 1. Every vector in the file holds for the app's real code. This is the check the iOS app mirrors.
        val vectors: JSONArray = root.getJSONArray("vectors")
        for (n in 0 until vectors.length()) {
            val v = vectors.getJSONObject(n)
            val name = v.getString("name")
            val verbose = v.getString("verbose")
            val compact = EamCompactCodec.encode(verbose)
            assertEquals("$name: encode(verbose)", v.getString("compact"), compact)
            assertEquals("$name: compactBytes", v.getInt("compactBytes"), compact.toByteArray(Charsets.UTF_8).size)
            val payload = meshPayload(compact)
            assertEquals("$name: meshPayload", v.getString("meshPayload"), payload)
            assertEquals("$name: meshPayloadBytes", v.getInt("meshPayloadBytes"), payload.toByteArray(Charsets.UTF_8).size)
            assertTrue("$name: payload within limit", payload.toByteArray(Charsets.UTF_8).size <= maxMeshBytes)
            assertEquals("$name: truncated", v.getBoolean("truncated"), payload != compact)
            val decoded = EamCompactCodec.decode(payload)
            assertEquals("$name: decode(meshPayload)", v.getString("decoded"), decoded)
            assertFalse("$name: verbose is not compact", EamCompactCodec.isCompact(verbose))
            assertTrue("$name: compact is compact", EamCompactCodec.isCompact(compact))
            assertTrue("$name: meshPayload is compact", EamCompactCodec.isCompact(payload))
            assertParsed("$name: parsed", v.optJSONObject("parsed"), parse(verbose))
            assertParsed("$name: parsedFromDecoded", v.optJSONObject("parsedFromDecoded"), parse(decoded))
        }

        // 2. The file is current: it is exactly what the cases above generate today.
        assertTrue(
            "docs/eam-test-vectors.json is out of date; regenerate it with EAM_REGENERATE_VECTORS=1",
            JSONObject(generated).similar(root)
        )
    }
}
