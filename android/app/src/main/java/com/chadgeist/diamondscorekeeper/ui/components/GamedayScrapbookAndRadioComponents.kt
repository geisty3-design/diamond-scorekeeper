package com.chadgeist.diamondscorekeeper.ui.components

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.chadgeist.diamondscorekeeper.domain.DerivedGameState
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.Turf100
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import com.chadgeist.diamondscorekeeper.util.BallparkAudioController
import com.chadgeist.diamondscorekeeper.util.PlayerPhotoManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * v21.0.0 Wave 4: Spoken Post-Game Radio Box-Score Recap (`TTS` Audio Player).
 * One-tap ~45-second sportscaster audio recap narrated directly from the real play log,
 * final line score, and biggest win-probability swing.
 */
@Composable
fun SpokenRadioRecapPlayerCard(
    game: GameModel,
    st: DerivedGameState,
) {
    val context = LocalContext.current
    val recap = remember(game, st) { ScoreEngine.buildSpokenRadioRecapScript(game, st) }
    var isPlaying by remember { mutableStateOf(false) }
    var showTranscript by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            if (isPlaying) {
                BallparkAudioController.stopSpeaking()
            }
        }
    }

    BentoCard(contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Radio,
                    contentDescription = null,
                    tint = if (isPlaying) BallEmerald else Gold400,
                    modifier = Modifier.size(28.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    StatusCapsule(
                        text = if (isPlaying) "● ON THE AIR (~${recap.estimatedDurationSec}s)" else "RADIO BOOTH RECAP (~${recap.estimatedDurationSec}s)",
                        containerColor = if (isPlaying) BallEmerald else Gold400,
                        contentColor = Turf950,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = recap.headline,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }

            SmallActionPill(
                text = if (isPlaying) "Stop" else "Play Audio",
                icon = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                containerColor = if (isPlaying) OutCrimson else Gold400,
                contentColor = if (isPlaying) Color.White else Turf950,
                onClick = {
                    if (isPlaying) {
                        BallparkAudioController.stopSpeaking()
                        isPlaying = false
                    } else {
                        BallparkAudioController.speakRadioRecap(
                            context = context,
                            script = recap.fullScript,
                            onPlayingChanged = { active -> isPlaying = active },
                        )
                    }
                },
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable { showTranscript = !showTranscript }
                .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Narrated 100% from real line score, top performers & biggest win-prob swing",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = if (showTranscript) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = "Toggle Radio Script",
                tint = MaterialTheme.colorScheme.primary,
            )
        }

        AnimatedVisibility(visible = showTranscript) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                recap.segments.forEach { seg ->
                    TonalListTile {
                        Text(seg, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

/**
 * v21.0.0 Wave 4: 100% Local Gameday & Ballpark Passport Photo Scrapbook Card.
 * Persists real Pixel gallery photos locally into `filesDir/scrapbook_photos` — zero cloud accounts,
 * zero URI expiry, and zero Google Calendar writes!
 */
@Composable
fun LocalPhotoScrapbookCard(
    title: String,
    subtitle: String,
    ownerKey: String,
    photoPaths: List<String>,
    onAddPersistedPhoto: (String) -> Unit,
    onRemovePhoto: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var zoomedPhotoPath by remember { mutableStateOf<String?>(null) }

    val pickGalleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val savedPath = withContext(Dispatchers.IO) {
                    PlayerPhotoManager.persistScrapbookPhoto(context, ownerKey, uri)
                }
                if (!savedPath.isNullOrBlank()) {
                    onAddPersistedPhoto(savedPath)
                }
            }
        }
    }

    BentoCard(contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            SmallActionPill(
                text = "+ Add Photo",
                icon = Icons.Rounded.AddPhotoAlternate,
                containerColor = Gold400,
                contentColor = Turf950,
                onClick = { pickGalleryLauncher.launch("image/*") },
            )
        }

        if (photoPaths.isEmpty()) {
            TonalListTile {
                Text(
                    text = "No local photos attached yet — tap '+ Add Photo' to save real ballpark, scoreboard, or family memories offline.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                photoPaths.forEach { path ->
                    Box(
                        modifier = Modifier
                            .width(132.dp)
                            .height(104.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Turf950)
                            .border(1.dp, Gold400.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                            .clickable { zoomedPhotoPath = path },
                    ) {
                        AsyncImage(
                            model = if (path.startsWith("/")) File(path) else path,
                            contentDescription = "Scrapbook Photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp),
                        )
                    }
                }
            }
        }
    }

    zoomedPhotoPath?.let { path ->
        Dialog(onDismissRequest = { zoomedPhotoPath = null }) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Turf950,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.5.dp, Gold400.copy(alpha = 0.7f), RoundedCornerShape(24.dp)),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Gameday Scrapbook Memory",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        IconButton(onClick = { zoomedPhotoPath = null }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Turf100)
                        }
                    }
                    AsyncImage(
                        model = if (path.startsWith("/")) File(path) else path,
                        contentDescription = "Full Scrapbook Photo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                            .clip(RoundedCornerShape(16.dp)),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        SmallActionPill(
                            text = "Remove",
                            icon = Icons.Rounded.Delete,
                            containerColor = OutCrimson,
                            contentColor = Color.White,
                            onClick = {
                                onRemovePhoto(path)
                                zoomedPhotoPath = null
                            },
                        )
                        SmallActionPill(
                            text = "Share Photo",
                            icon = Icons.Rounded.Share,
                            containerColor = Gold400,
                            contentColor = Turf950,
                            onClick = {
                                val file = File(path)
                                if (file.exists()) {
                                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "image/jpeg"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(share, "Share Scrapbook Photo"))
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}
