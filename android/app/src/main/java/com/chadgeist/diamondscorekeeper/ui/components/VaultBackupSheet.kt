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
import androidx.compose.material.icons.rounded.Lock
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
 * v18.0.0 → v28.0.0 (Major Wave 5):
 * - 1-Tap Full-Vault Backup & Restore Sheet (`.dskbackup`)
 * - Optional Hardware-Backed `AES-256-GCM` Passphrase Encryption (`PBKDF2-HMAC-SHA256`, 120k rounds)
 * - `<50 KB` Incremental Post-Game Delta Snapshot (`.dskdelta`) Exporter!
 */
@Composable
fun VaultBackupSheet(
    teamsCount: Int,
    gamesCount: Int,
    hasActiveGame: Boolean = false,
    lastCompactionNote: String = "",
    onExportToUri: (android.net.Uri, String) -> Unit,
    onShareVaultFile: (String) -> Unit,
    onShareActiveGameDelta: (String) -> Unit = {},
    onRestoreVault: (bundle: DecodedVaultBundle, replaceEntireVault: Boolean) -> Unit,
    onCompactArchive: () -> Unit = {},
    onToast: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var restoreMode by remember { mutableStateOf("merge") } // "merge" | "replace"
    var vaultPassphrase by remember { mutableStateOf("") }

    val saveDocLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) onExportToUri(uri, vaultPassphrase.trim())
    }

    val openDocLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            VaultBackupManager.readVaultFromUri(context, uri, vaultPassphrase.trim())
                .onSuccess { bundle ->
                    onRestoreVault(bundle, restoreMode == "replace" && !bundle.isDeltaSnapshot)
                }
                .onFailure { onToast("Restore failed: ${it.message}") }
        }
    }

    ProBottomSheet(
        title = "Encrypted Vault & <50 KB Delta Backups",
        subtitle = "All Clubs ($teamsCount), Scored Games ($gamesCount), Passport Stamps & Ledger • Optional AES-256-GCM Lock",
        onDismiss = onDismiss,
    ) {
        // Optional AES-256-GCM Passphrase Field (applies to Export, Delta & Encrypted Restore)
        TonalListTile {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Optional AES-256-GCM Passphrase Lock",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    StatusCapsule(
                        text = if (vaultPassphrase.isNotBlank()) "🔒 AES-256-GCM ON" else "PLAIN .DSKBACKUP",
                        containerColor = if (vaultPassphrase.isNotBlank()) BallEmerald else Gold400,
                        contentColor = Turf950,
                    )
                }
                Text(
                    text = "Leave blank for standard plain JSON backups (compatible with Web Companion drag-and-drop), or enter a passphrase to encrypt/decrypt with PBKDF2-HMAC-SHA256 + AES-256-GCM.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ModernTextField(
                    value = vaultPassphrase,
                    onValueChange = { vaultPassphrase = it },
                    label = "Passphrase (optional for export; required to unlock encrypted files)",
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        TonalListTile {
            Text(
                text = "1. Export Full SQLite Vault (.dskbackup)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = "Saves every club, roster, play-by-play game, Pitch Smart tier, Ballpark Passport visit, expense entry, and skill log into one portable .dskbackup file (private CCMA First-Aid notes stay on-device by default).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ExpressivePrimaryButton(
                    text = if (vaultPassphrase.isNotBlank()) "Save AES-256 Vault" else "Save to Files / Drive",
                    icon = if (vaultPassphrase.isNotBlank()) Icons.Rounded.Lock else Icons.Rounded.CloudDownload,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val encTag = if (vaultPassphrase.isNotBlank()) "_AES256" else ""
                        saveDocLauncher.launch("DiamondScorekeeper_Vault${encTag}_${ScoreEngine.todayIso()}.dskbackup")
                    },
                )
                SmallActionPill(
                    text = "Share",
                    icon = Icons.Rounded.Share,
                    containerColor = Gold400,
                    contentColor = Turf950,
                    onClick = { onShareVaultFile(vaultPassphrase.trim()) },
                )
            }
            if (hasActiveGame) {
                ExpressivePrimaryButton(
                    text = "Share <50 KB Active-Game Delta (.dskdelta)",
                    icon = Icons.Rounded.Bolt,
                    containerColor = BallEmerald,
                    contentColor = Turf950,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onShareActiveGameDelta(vaultPassphrase.trim()) },
                )
            }
        }

        TonalListTile {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "2. Restore or Merge (.dskbackup or .dskdelta)",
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
                        "Smart Merge keeps all current clubs & games on this Pixel and merges plain, AES-256-GCM encrypted, or <50 KB .dskdelta snapshots."
                    } else {
                        "Full Vault Replace wipes current local clubs & games and restores an exact mirror of the selected .dskbackup file (.dskdelta files always merge safely)."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ExpressivePrimaryButton(
                    text = "Choose .dskbackup or .dskdelta File",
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
                    text = "Prunes dead undo/redo branches on finalized games, strips redundant default JSON keys with 100% lossless play-by-play fidelity, and runs SQLite B-Tree index & WAL optimization.",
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
