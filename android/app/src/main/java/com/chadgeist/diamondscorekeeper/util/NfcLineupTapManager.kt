package com.chadgeist.diamondscorekeeper.util

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.os.Build
import com.chadgeist.diamondscorekeeper.data.TeamEntity
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.GameSideSetup
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

sealed class DecodedTapPacket {
    data class StartingLineup(
        val team: TeamModel,
        val setup: GameSideSetup,
        val startingPitcherId: String,
    ) : DecodedTapPacket()

    data class ScorekeeperHandoff(
        val rawHandoffJson: String,
    ) : DecodedTapPacket()
}

/**
 * v22.0.0 Wave 5: NFC Tap-to-Exchange Starting Lineups & Scorekeeper Handoff.
 * - Compresses starting lineups (batting order + defensive alignment + starting pitcher + full roster)
 *   into a compact NDEF / `dsktap://v1/` envelope that works via:
 *   1. Physical NFC Tap (NDEF tag write/read & Android NDEF_DISCOVERED),
 *   2. Instant Offline Plate-Meeting QR Code, and
 *   3. 1-Tap Quick Share / Clipboard exchange.
 */
object NfcLineupTapManager {

    const val MIME_TYPE = "application/vnd.com.chadgeist.diamond.tap"
    private const val URI_PREFIX = "dsktap://v1/"

    fun encodeStartingLineupJson(
        team: TeamModel,
        setup: GameSideSetup,
        startingPitcherId: String,
    ): String {
        return JSONObject().apply {
            put("kind", "diamond_lineup_tap")
            put("version", "22.0.0")
            put("exportedAt", System.currentTimeMillis())
            put("startingPitcherId", startingPitcherId)
            put("team", TeamEntity.fromModel(team).toBackupJson())
            put("setup", setup.toJson())
        }.toString()
    }

    fun compressToTapUri(rawJson: String): String {
        val bos = ByteArrayOutputStream()
        GZIPOutputStream(bos).use { gzip ->
            gzip.write(rawJson.toByteArray(Charsets.UTF_8))
        }
        val b64 = Base64.getUrlEncoder().withoutPadding().encodeToString(bos.toByteArray())
        return "$URI_PREFIX$b64"
    }

    fun decompressTapUriOrRaw(input: String): String {
        val trimmed = input.trim()
        if (trimmed.startsWith("{")) return trimmed
        val payloadPart = when {
            trimmed.startsWith(URI_PREFIX, ignoreCase = true) -> trimmed.substring(URI_PREFIX.length)
            else -> trimmed
        }
        val compressedBytes = Base64.getUrlDecoder().decode(payloadPart)
        return GZIPInputStream(ByteArrayInputStream(compressedBytes)).bufferedReader(Charsets.UTF_8).use {
            it.readText()
        }
    }

    fun decodeTapPayload(rawOrUri: String): Result<DecodedTapPacket> = runCatching {
        val rawJson = decompressTapUriOrRaw(rawOrUri)
        val root = JSONObject(rawJson)
        when (root.optString("kind")) {
            "diamond_lineup_tap" -> {
                val teamObj = root.getJSONObject("team")
                val setupObj = root.getJSONObject("setup")
                val spId = root.optString("startingPitcherId", "")
                val teamModel = TeamEntity.fromBackupJson(teamObj).toModel()
                val setupModel = GameSideSetup.fromJson(setupObj)
                DecodedTapPacket.StartingLineup(
                    team = teamModel,
                    setup = setupModel,
                    startingPitcherId = spId.ifBlank { setupModel.defense["P"].orEmpty() },
                )
            }
            "diamond_game_handoff" -> {
                DecodedTapPacket.ScorekeeperHandoff(rawHandoffJson = rawJson)
            }
            else -> {
                if (root.has("game") || (root.has("away") && root.has("home"))) {
                    DecodedTapPacket.ScorekeeperHandoff(rawHandoffJson = rawJson)
                } else {
                    error("Unrecognized Diamond Tap packet")
                }
            }
        }
    }

    fun buildNdefMessage(tapUri: String): NdefMessage {
        val mimeRecord = NdefRecord.createMime(MIME_TYPE, tapUri.toByteArray(Charsets.UTF_8))
        return NdefMessage(arrayOf(mimeRecord))
    }

    fun extractPayloadFromIntent(intent: Intent?): String? {
        if (intent == null) return null
        val action = intent.action.orEmpty()
        if (action == NfcAdapter.ACTION_NDEF_DISCOVERED || action == NfcAdapter.ACTION_TECH_DISCOVERED) {
            val rawMsgs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES, android.os.Parcelable::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES)
            }
            val firstMsg = rawMsgs?.firstOrNull() as? NdefMessage
            val rec = firstMsg?.records?.firstOrNull()
            if (rec != null) {
                val str = runCatching { String(rec.payload, Charsets.UTF_8) }.getOrNull()
                if (!str.isNullOrBlank()) {
                    val idx = str.indexOf(URI_PREFIX)
                    return if (idx >= 0) str.substring(idx) else str
                }
            }
        }
        val dataStr = intent.dataString.orEmpty()
        if (dataStr.startsWith(URI_PREFIX, ignoreCase = true)) {
            return dataStr
        }
        return null
    }

    /**
     * Enables live NFC ReaderMode while the Plate-Meeting Lineup / Handoff sheet is open:
     * - If `outboundTapUri` is non-null and a writable dugout NFC card/tag is tapped, writes the lineup/handoff to it!
     * - Otherwise reads any incoming Diamond NDEF message from a tapped tag/card and invokes [onPayloadRead].
     */
    fun enablePlateMeetingReaderMode(
        activity: Activity,
        outboundWriteMode: Boolean,
        outboundTapUri: String,
        onPayloadRead: (String) -> Unit,
        onWriteStatus: (String) -> Unit,
    ): Boolean {
        val adapter = NfcAdapter.getDefaultAdapter(activity) ?: return false
        if (!adapter.isEnabled) return false
        val flags = NfcAdapter.FLAG_READER_NFC_A or
            NfcAdapter.FLAG_READER_NFC_B or
            NfcAdapter.FLAG_READER_NFC_F or
            NfcAdapter.FLAG_READER_NFC_V
        adapter.enableReaderMode(
            activity,
            { tag: Tag? ->
                if (tag == null) return@enableReaderMode
                if (outboundWriteMode && outboundTapUri.isNotBlank()) {
                    val msg = buildNdefMessage(outboundTapUri)
                    val written = writeTag(tag, msg)
                    activity.runOnUiThread {
                        onWriteStatus(
                            if (written) "✓ Wrote lineup/handoff to NFC card — tap opposing phone!"
                            else "NFC tap detected — hold steady for 1 second or use Quick Share / QR below."
                        )
                    }
                } else {
                    val readStr = readTag(tag)
                    if (!readStr.isNullOrBlank()) {
                        activity.runOnUiThread { onPayloadRead(readStr) }
                    }
                }
            },
            flags,
            null,
        )
        return true
    }

    fun disableReaderMode(activity: Activity) {
        runCatching {
            NfcAdapter.getDefaultAdapter(activity)?.disableReaderMode(activity)
        }
    }

    private fun readTag(tag: Tag): String? = runCatching {
        val ndef = Ndef.get(tag) ?: return null
        ndef.connect()
        try {
            val msg = ndef.ndefMessage ?: ndef.cachedNdefMessage ?: return null
            val rec = msg.records.firstOrNull() ?: return null
            val raw = String(rec.payload, Charsets.UTF_8)
            val idx = raw.indexOf(URI_PREFIX)
            if (idx >= 0) raw.substring(idx) else raw
        } finally {
            runCatching { ndef.close() }
        }
    }.getOrNull()

    private fun writeTag(tag: Tag, message: NdefMessage): Boolean = runCatching {
        val ndef = Ndef.get(tag)
        if (ndef != null) {
            ndef.connect()
            try {
                if (!ndef.isWritable || ndef.maxSize < message.toByteArray().size) return false
                ndef.writeNdefMessage(message)
                return true
            } finally {
                runCatching { ndef.close() }
            }
        }
        val formatable = NdefFormatable.get(tag) ?: return false
        formatable.connect()
        try {
            formatable.format(message)
            true
        } finally {
            runCatching { formatable.close() }
        }
    }.getOrDefault(false)

    fun shareTapPacketViaQuickShare(
        context: Context,
        tapUri: String,
        title: String,
    ) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, tapUri)
        }
        context.startActivity(Intent.createChooser(send, title))
    }

    fun buildHandoffTapUri(
        game: GameModel,
        awayTeam: TeamModel?,
        homeTeam: TeamModel?,
    ): String {
        val compactJson = GameHandoffManager.buildHandoffJson(
            game = game,
            awayTeam = awayTeam,
            homeTeam = homeTeam,
            prettyPrint = false,
        )
        return compressToTapUri(compactJson)
    }
}
