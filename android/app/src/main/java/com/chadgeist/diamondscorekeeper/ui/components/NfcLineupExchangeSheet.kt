package com.chadgeist.diamondscorekeeper.ui.components

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.nfc.NfcAdapter
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.GameSideSetup
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import com.chadgeist.diamondscorekeeper.util.DecodedTapPacket
import com.chadgeist.diamondscorekeeper.util.GamedayCastPublisher
import com.chadgeist.diamondscorekeeper.util.NfcLineupTapManager

/**
 * v22.0.0 Wave 5: Plate-Meeting NFC Tap-to-Exchange Starting Lineups & Scorekeeper Handoff Sheet.
 * Supports hardware NFC Tap (read/write NDEF dugout lineup card or peer tap), instant offline QR code,
 * Quick Share / Nearby Share, and 1-tap clipboard paste so starting lineups swap in 2 seconds.
 */
@Composable
fun NfcLineupExchangeSheet(
    title: String = "NFC Plate-Meeting Lineup Tap",
    outboundTeam: TeamModel? = null,
    outboundSetup: GameSideSetup? = null,
    outboundSpId: String = "",
    outboundHandoffGame: GameModel? = null,
    awayTeamForHandoff: TeamModel? = null,
    homeTeamForHandoff: TeamModel? = null,
    allowTargetSidePick: Boolean = true,
    initialTargetSide: String = "away",
    onLineupReceived: (DecodedTapPacket.StartingLineup, String) -> Unit = { _, _ -> },
    onHandoffReceived: (String) -> Unit = {},
    onToast: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    var mode by remember { mutableStateOf("receive") } // "receive" | "beam"
    var targetSide by remember { mutableStateOf(initialTargetSide) } // "away" | "home"
    var manualPasteInput by remember { mutableStateOf("") }
    var nfcStatusNote by remember {
        val adapter = NfcAdapter.getDefaultAdapter(context)
        val msg = when {
            adapter == null -> "Hardware NFC unavailable on this device — use Offline QR or Quick Share below."
            !adapter.isEnabled -> "NFC is turned off in Android Settings — use Offline QR or Quick Share below."
            else -> "NFC Active — hold back of Pixel near dugout NFC lineup card or tapped phone."
        }
        mutableStateOf(msg)
    }

    val outboundTapUri = remember(outboundTeam, outboundSetup, outboundSpId, outboundHandoffGame) {
        when {
            outboundHandoffGame != null -> NfcLineupTapManager.buildHandoffTapUri(
                game = outboundHandoffGame,
                awayTeam = awayTeamForHandoff,
                homeTeam = homeTeamForHandoff,
            )
            outboundTeam != null && outboundSetup != null -> {
                val json = NfcLineupTapManager.encodeStartingLineupJson(
                    team = outboundTeam,
                    setup = outboundSetup,
                    startingPitcherId = outboundSpId,
                )
                NfcLineupTapManager.compressToTapUri(json)
            }
            else -> ""
        }
    }

    val qrBitmap = remember(outboundTapUri) {
        if (outboundTapUri.isNotBlank() && outboundTapUri.length <= 2600) {
            runCatching { GamedayCastPublisher.generateQrBitmap(outboundTapUri, 480) }.getOrNull()
        } else null
    }

    fun handleRawIncoming(raw: String) {
        NfcLineupTapManager.decodeTapPayload(raw)
            .onSuccess { packet ->
                when (packet) {
                    is DecodedTapPacket.StartingLineup -> {
                        onLineupReceived(packet, targetSide)
                        onDismiss()
                    }
                    is DecodedTapPacket.ScorekeeperHandoff -> {
                        onHandoffReceived(packet.rawHandoffJson)
                        onDismiss()
                    }
                }
            }
            .onFailure { err ->
                onToast("Could not read lineup packet: ${err.message}")
            }
    }

    DisposableEffect(activity, mode, outboundTapUri, targetSide) {
        if (activity != null) {
            NfcLineupTapManager.enablePlateMeetingReaderMode(
                activity = activity,
                outboundWriteMode = mode == "beam",
                outboundTapUri = outboundTapUri,
                onPayloadRead = { raw -> handleRawIncoming(raw) },
                onWriteStatus = { note -> nfcStatusNote = note },
            )
        }
        onDispose {
            if (activity != null) {
                NfcLineupTapManager.disableReaderMode(activity)
            }
        }
    }

    val outboundLabel = when {
        outboundHandoffGame != null -> "${outboundHandoffGame.away.shortName} @ ${outboundHandoffGame.home.shortName} Handoff"
        outboundTeam != null -> "${outboundTeam.name} Starting Lineup (${outboundSetup?.lineup?.size ?: outboundTeam.players.size} Batters)"
        else -> "Lineup Packet"
    }

    ProBottomSheet(
        title = title,
        subtitle = "Swap starting lineups or live scorebook handoffs in 2 seconds at the plate meeting.",
        onDismiss = onDismiss,
    ) {
        SegmentedPillRow(
            options = listOf(
                "receive" to "📲 Receive Tap",
                "beam" to "📡 Beam / Share Mine",
            ),
            selected = mode,
            onSelect = { mode = it },
        )

        TonalListTile {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Rounded.Nfc, contentDescription = null, tint = Gold400)
                Text(
                    text = nfcStatusNote,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        if (mode == "receive") {
            if (allowTargetSidePick) {
                Text("Assign Incoming Starting Lineup To:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                SegmentedPillRow(
                    options = listOf(
                        "away" to "Visitor (Away)",
                        "home" to "Home Team",
                    ),
                    selected = targetSide,
                    onSelect = { targetSide = it },
                )
            }

            ModernTextField(
                value = manualPasteInput,
                onValueChange = { manualPasteInput = it },
                label = "Or Paste Quick-Shared `dsktap://v1/...` Packet",
                modifier = Modifier.fillMaxWidth(),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                SmallActionPill(
                    text = "Paste Clipboard",
                    icon = Icons.Rounded.ContentPaste,
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clipTxt = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                        if (clipTxt.isNotBlank()) {
                            manualPasteInput = clipTxt
                            handleRawIncoming(clipTxt)
                        } else {
                            onToast("Clipboard is empty")
                        }
                    },
                )
                ExpressivePrimaryButton(
                    text = "Apply Packet",
                    enabled = manualPasteInput.isNotBlank(),
                    containerColor = BallEmerald,
                    contentColor = Turf950,
                    modifier = Modifier.weight(1f),
                    onClick = { handleRawIncoming(manualPasteInput) },
                )
            }
        } else {
            TonalListTile {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Ready to Beam: $outboundLabel",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "Tap an NFC dugout lineup card to write it, let the opposing scorekeeper scan the offline QR, or tap Quick Share.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (qrBitmap != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White,
                        shadowElevation = 4.dp,
                    ) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "Offline Plate Meeting Lineup QR",
                            modifier = Modifier
                                .size(216.dp)
                                .padding(10.dp),
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ExpressivePrimaryButton(
                    text = "Quick Share Packet",
                    icon = Icons.Rounded.Share,
                    containerColor = Gold400,
                    contentColor = Turf950,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (outboundTapUri.isNotBlank()) {
                            NfcLineupTapManager.shareTapPacketViaQuickShare(context, outboundTapUri, outboundLabel)
                        }
                    },
                )
                SmallActionPill(
                    text = "Copy",
                    icon = Icons.Rounded.ContentCopy,
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText(outboundLabel, outboundTapUri))
                        onToast("Copied $outboundLabel packet!")
                    },
                )
            }
        }
    }
}
