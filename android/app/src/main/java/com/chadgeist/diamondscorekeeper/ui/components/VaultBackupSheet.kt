package com.chadgeist.diamondscorekeeper.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import com.chadgeist.diamondscorekeeper.util.DecodedVaultBundle
import com.chadgeist.diamondscorekeeper.util.VaultBackupManager

/**
 * v18.0.0 (Wave 1): 1-Tap Full-Vault Backup & Restore Sheet (`.dskbackup`).
 */
@Composable
fun VaultBackupSheet(
    teamsCount: Int,
    gamesCount: Int,
    lastCompactionNote: String = "",
    onExportToUri: (android.net.Uri) -> Unit,
    onShareVaultFile: () -> Unit,
    onRestoreVault: (bundle: DecodedVaultBundle, replaceEntireVault: Boolean) -> Unit,
    onCompactArchive: () -> Unit = {},
    onToast: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var restoreMode by remember { mutableStateOf("merge") } // "merge" | "replace"

    val saveDocLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) onExportToUri(uri)
    }

    val openDocLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            VaultBackupManager.readVaultFromUri(context, uri)
                .onSuccess { bundle ->
                    onRestoreVault(bundle, restoreMode == "replace")
                }
                .onFailure { onToast("Restore failed: ${it.message}") }
        }
    }

    ProBottomSheet(
        title = "Full-Vault Backup & Restore (.dskbackup)",
        subtitle = "1-tap snapshot of all Clubs ($teamsCount), Scored Games ($gamesCount), Passport Stamps, Ledger & Clinic Logs.",
        onDismiss = onDismiss,
    ) {
        TonalListTile {
            Text(
                text = "1. Export Full SQLite Vault",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = "Saves every organization, roster, headshot link, play-by-play game, Pitch Smart tier, Ballpark Passport visit, expense entry, and skill log into one portable .dskbackup file.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ExpressivePrimaryButton(
                    text = "Save to Files / Drive",
                    icon = Icons.Rounded.CloudDownload,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        saveDocLauncher.launch("DiamondScorekeeper_Vault_${ScoreEngine.todayIso()}.dskbackup")
                    },
                )
                SmallActionPill(
                    text = "Share File",
                    icon = Icons.Rounded.Share,
                    containerColor = Gold400,
                    contentColor = Turf950,
                    onClick = onShareVaultFile,
                )
            }
        }

        TonalListTile {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "2. Restore or Merge from .dskbackup",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
                SegmentedPillRow(
                    options = listOf(
                        "merge" to "Smart Merge (Safe)",
                        "replace" to "Full Vault Replace",
                    ),
                    selected = restoreMode,
                    onSelect = { restoreMode = it },
                )
                Text(
                    text = if (restoreMode == "merge") {
                        "Smart Merge keeps all current clubs & games on this Pixel and adds/updates records from the backup file."
                    } else {
                        "Full Vault Replace wipes current local clubs & games and restores an exact mirror of the selected .dskbackup file."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ExpressivePrimaryButton(
                    text = "Choose .dskbackup File to Restore",
                    icon = Icons.Rounded.CloudUpload,
                    containerColor = BallEmerald,
                    contentColor = Turf950,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        openDocLauncher.launch(arrayOf("application/octet-stream", "application/json", "*/*"))
                    },
                )
            }
        }

        TonalListTile {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "3. 500-Game Lossless Archive Compactor & Sub-5ms Indexer",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "Prunes dead undo/redo branches on finalized games, strips redundant default JSON keys with 100% lossless play-by-play fidelity, and runs SQLite B-Tree index & WAL optimization. Tip: Drop any .dskbackup file onto the Desktop Web Companion (github.io) to browse multi-year archives & print wide-format scorebooks!",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (lastCompactionNote.isNotBlank()) {
                    StatusCapsule(
                        text = lastCompactionNote,
                        containerColor = Gold400,
                        contentColor = Turf950,
                    )
                }
                ExpressivePrimaryButton(
                    text = "Compact & Optimize SQLite Vault Now",
                    icon = Icons.Rounded.Bolt,
                    containerColor = Gold400,
                    contentColor = Turf950,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onCompactArchive,
                )
            }
        }
    }
}
