package com.reelagent.app

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.util.UnstableApi
import com.reelagent.app.ui.AppScreen
import com.reelagent.app.ui.ReelAgentViewModel
import com.reelagent.app.ui.screens.EditorScreen
import com.reelagent.app.ui.screens.HomeScreen
import com.reelagent.app.ui.screens.ResultScreen
import com.reelagent.app.ui.screens.SettingsScreen
import com.reelagent.app.ui.theme.BgObsidian
import com.reelagent.app.ui.theme.ReelAgentTheme

@UnstableApi
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val sharedVideoUri: Uri? = if (intent?.action == Intent.ACTION_SEND && intent.type?.startsWith("video/") == true) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM)
            }
        } else {
            null
        }

        setContent {
            ReelAgentTheme {
                val vm: ReelAgentViewModel = viewModel()
                val state by vm.state.collectAsState()

                // Android Photo Picker (Gallery) — zero broad storage permission needed
                val galleryPicker = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.PickVisualMedia()
                ) { uri: Uri? ->
                    if (uri != null) vm.startAgentWithVideo(uri)
                }

                // SAF Document Picker (Downloads / Files / SD card)
                val downloadsPicker = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri: Uri? ->
                    if (uri != null) {
                        runCatching {
                            contentResolver.takePersistableUriPermission(
                                uri,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION
                            )
                        }
                        vm.startAgentWithVideo(uri)
                    }
                }

                // Custom audio picker for background music
                val audioPicker = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri: Uri? ->
                    if (uri != null) {
                        runCatching {
                            contentResolver.takePersistableUriPermission(
                                uri,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION
                            )
                        }
                        vm.updatePlanMusic("custom", uri)
                    }
                }

                LaunchedEffect(sharedVideoUri) {
                    if (sharedVideoUri != null) {
                        vm.startAgentWithVideo(sharedVideoUri)
                    }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding(),
                    color = BgObsidian
                ) {
                    when (state.screen) {
                        AppScreen.HOME -> HomeScreen(
                            state = state,
                            onPickFromGallery = {
                                galleryPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            },
                            onPickFromDownloads = {
                                downloadsPicker.launch(arrayOf("video/*"))
                            },
                            onSelectStyle = vm::selectStyle,
                            onSelectFraming = vm::selectFraming,
                            onUpdateToggles = vm::updateToggles,
                            onOpenSettings = { vm.navigate(AppScreen.SETTINGS) },
                            onOpenExport = vm::openRecentExport
                        )

                        AppScreen.EDITOR -> EditorScreen(
                            state = state,
                            onBack = {
                                vm.cancelActiveTask()
                                vm.navigate(AppScreen.HOME)
                            },
                            onRerun = vm::rerunPlanner,
                            onCancel = vm::cancelActiveTask,
                            onRender = vm::renderAndSave,
                            onUpdateFraming = vm::updatePlanFraming,
                            onUpdateColorPreset = vm::updatePlanColorPreset,
                            onUpdateMusicTrack = { trackId -> vm.updatePlanMusic(trackId, null) },
                            onPickCustomAudio = { audioPicker.launch(arrayOf("audio/*")) },
                            onUpdateMusicVolume = vm::updatePlanMusicVolume,
                            onUpdateCaptions = vm::updatePlanCaptions,
                            onToggleDynamicEffects = vm::toggleDynamicEffects
                        )

                        AppScreen.RESULT -> ResultScreen(
                            record = state.latestExport,
                            onOpenInEditor = { uri -> vm.exporter.openInVideoEditorOrShare(uri) },
                            onViewInGallery = { uri -> vm.exporter.viewInGallery(uri) },
                            onDoneHome = { vm.navigate(AppScreen.HOME) }
                        )

                        AppScreen.SETTINGS -> SettingsScreen(
                            initial = state.settings,
                            onBack = { vm.navigate(AppScreen.HOME) },
                            onSave = vm::saveSettings
                        )
                    }
                }
            }
        }
    }
}
