package com.chadgeist.diamondscorekeeper

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chadgeist.diamondscorekeeper.ui.DiamondApp
import com.chadgeist.diamondscorekeeper.ui.DiamondViewModel
import com.chadgeist.diamondscorekeeper.ui.theme.DiamondScorekeeperTheme
import com.chadgeist.diamondscorekeeper.util.NfcLineupTapManager
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    private val pendingShortcut = MutableStateFlow<String?>(null)
    private val pendingTapPayload = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        extractShortcut(intent)
        enableEdgeToEdge()
        setContent {
            val vm: DiamondViewModel = viewModel()
            val uiState by vm.state.collectAsStateWithLifecycle()
            val shortcutCmd by pendingShortcut.collectAsStateWithLifecycle()
            val tapPayload by pendingTapPayload.collectAsStateWithLifecycle()

            LaunchedEffect(shortcutCmd, uiState.isReady) {
                val cmd = shortcutCmd
                if (!cmd.isNullOrBlank() && uiState.isReady) {
                    vm.handleLauncherShortcut(cmd)
                    pendingShortcut.value = null
                }
            }

            LaunchedEffect(tapPayload, uiState.isReady) {
                val rawTap = tapPayload
                if (!rawTap.isNullOrBlank() && uiState.isReady) {
                    vm.importIncomingTapPayload(rawTap)
                    pendingTapPayload.value = null
                }
            }

            val notifPermLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { /* optional silent lock-screen score notification */ }

            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    if (ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.POST_NOTIFICATIONS,
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }

            DiamondScorekeeperTheme(
                themeMode = uiState.themeMode,
                dynamicColor = uiState.dynamicColor,
                batterySaverMode = uiState.batterySaverMode,
            ) {
                DiamondApp(state = uiState, vm = vm)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractShortcut(intent)
    }

    private fun extractShortcut(intent: Intent?) {
        val extra = intent?.getStringExtra("extra_shortcut")?.trim().orEmpty()
        if (extra.isNotBlank()) {
            pendingShortcut.value = extra
            intent?.removeExtra("extra_shortcut")
        }
        val dataUri = intent?.data
        if (dataUri != null && dataUri.scheme.equals("diamond", ignoreCase = true)) {
            val hostCmd = dataUri.host?.trim()?.lowercase().orEmpty()
            val gameIdParam = dataUri.getQueryParameter("gameId")?.trim().orEmpty()
            if (hostCmd.isNotBlank()) {
                pendingShortcut.value = if (gameIdParam.isNotBlank()) "$hostCmd:$gameIdParam" else hostCmd
            }
        }
        val nfcPayload = NfcLineupTapManager.extractPayloadFromIntent(intent)
        if (!nfcPayload.isNullOrBlank()) {
            pendingTapPayload.value = nfcPayload
        }
    }
}
