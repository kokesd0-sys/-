package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ai.VideoAnalysisRepository
import com.example.data.local.AppDatabase
import com.example.data.local.MontageRepository
import com.example.data.media.VideoExportEngine
import com.example.data.media.VideoFrameExtractor
import com.example.ui.screens.AnalyzingScreen
import com.example.ui.screens.ConfigureScreen
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.FrameAiTheme
import com.example.ui.theme.ObsidianBg
import com.example.ui.viewmodel.MontageViewModel
import com.example.ui.viewmodel.StudioScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Step 1: Configure Firebase App Check with launch intent BEFORE any UI or Firebase calls.
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(ObsidianBg.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(ObsidianBg.toArgb())
        )

        val database = AppDatabase.getInstance(applicationContext)
        val montageRepository = MontageRepository(database.montageDao())
        val videoAnalysisRepository = VideoAnalysisRepository()
        val frameExtractor = VideoFrameExtractor(applicationContext)
        val exportEngine = VideoExportEngine(applicationContext)

        val viewModelFactory = MontageViewModel.Factory(
            context = applicationContext,
            montageRepository = montageRepository,
            videoAnalysisRepository = videoAnalysisRepository,
            frameExtractor = frameExtractor,
            exportEngine = exportEngine
        )

        setContent {
            FrameAiTheme {
                val vm: MontageViewModel = viewModel(factory = viewModelFactory)
                FrameAiApp(viewModel = vm)
            }
        }
    }
}

@Composable
private fun FrameAiApp(viewModel: MontageViewModel) {
    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val savedProjects by viewModel.savedProjects.collectAsStateWithLifecycle()
    val selectedVideo by viewModel.selectedVideo.collectAsStateWithLifecycle()
    val videoThumbnail by viewModel.videoThumbnail.collectAsStateWithLifecycle()
    val selectedStyle by viewModel.selectedStyle.collectAsStateWithLifecycle()
    val selectedAspectRatio by viewModel.selectedAspectRatio.collectAsStateWithLifecycle()
    val selectedDuration by viewModel.selectedDuration.collectAsStateWithLifecycle()
    val selectedPacing by viewModel.selectedPacing.collectAsStateWithLifecycle()
    val userPrompt by viewModel.userPrompt.collectAsStateWithLifecycle()
    val selectedMusicName by viewModel.selectedMusicName.collectAsStateWithLifecycle()
    val storyboardFrames by viewModel.storyboardFrames.collectAsStateWithLifecycle()
    val analysisState by viewModel.analysisState.collectAsStateWithLifecycle()
    val activePlan by viewModel.activePlan.collectAsStateWithLifecycle()
    val exportState by viewModel.exportState.collectAsStateWithLifecycle()
    val isRefining by viewModel.isRefining.collectAsStateWithLifecycle()
    val refineError by viewModel.refineError.collectAsStateWithLifecycle()

    // Zero-permission Android Photo Picker for videos
    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.onVideoPicked(uri)
        }
    }

    // Zero-permission SAF document picker for optional background music
    val musicPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.onMusicPicked(uri)
        }
    }

    val openVideoPicker = {
        videoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
        )
    }

    val openMusicPicker = {
        musicPickerLauncher.launch(arrayOf("audio/*"))
    }

    Scaffold(
        containerColor = ObsidianBg,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBg)
                .padding(innerPadding)
        ) {
            AnimatedContent(
                targetState = currentScreen,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "studio_screen_transition"
            ) { screen ->
                when (screen) {
                    StudioScreen.Home -> HomeScreen(
                        selectedStyle = selectedStyle,
                        savedProjects = savedProjects,
                        onPickVideo = openVideoPicker,
                        onSelectStyle = viewModel::selectPresetFromHome,
                        onOpenProject = viewModel::openSavedProject,
                        onDeleteProject = viewModel::deleteProject
                    )

                    StudioScreen.Configure -> {
                        val metadata = selectedVideo
                        if (metadata != null) {
                            ConfigureScreen(
                                videoMetadata = metadata,
                                thumbnail = videoThumbnail,
                                selectedStyle = selectedStyle,
                                selectedAspectRatio = selectedAspectRatio,
                                selectedDuration = selectedDuration,
                                selectedPacing = selectedPacing,
                                selectedMusicName = selectedMusicName,
                                userPrompt = userPrompt,
                                onBack = viewModel::navigateBack,
                                onStyleSelected = viewModel::setStyle,
                                onAspectRatioSelected = viewModel::setAspectRatio,
                                onDurationSelected = viewModel::setTargetDuration,
                                onPacingSelected = viewModel::setPacing,
                                onPickMusic = openMusicPicker,
                                onClearMusic = viewModel::clearMusic,
                                onUserPromptChanged = viewModel::setUserPrompt,
                                onStartMontage = viewModel::startAiMontage
                            )
                        } else {
                            HomeScreen(
                                selectedStyle = selectedStyle,
                                savedProjects = savedProjects,
                                onPickVideo = openVideoPicker,
                                onSelectStyle = viewModel::selectPresetFromHome,
                                onOpenProject = viewModel::openSavedProject,
                                onDeleteProject = viewModel::deleteProject
                            )
                        }
                    }

                    StudioScreen.Analyzing -> AnalyzingScreen(
                        state = analysisState,
                        frames = storyboardFrames,
                        onRetry = viewModel::startAiMontage,
                        onBack = viewModel::goToConfigure
                    )

                    StudioScreen.Editor -> {
                        val metadata = selectedVideo
                        val plan = activePlan
                        if (metadata != null && plan != null) {
                            EditorScreen(
                                sourceMetadata = metadata,
                                plan = plan,
                                exportState = exportState,
                                isRefining = isRefining,
                                refineError = refineError,
                                onBack = viewModel::navigateBack,
                                onUpdateSegment = viewModel::updateSegment,
                                onDeleteSegment = viewModel::deleteSegment,
                                onSelectColorPreset = viewModel::applyColorPreset,
                                onUpdateColorGrade = viewModel::updateColorGrade,
                                onSelectAspectRatio = viewModel::updateEditorAspectRatio,
                                onUpdateCaptionSettings = viewModel::updateCaptionSettings,
                                onToggleMuteOriginal = viewModel::toggleMuteOriginalAudio,
                                onPickMusic = openMusicPicker,
                                onClearMusic = viewModel::clearMusic,
                                onRefineWithAi = viewModel::refinePlanWithAi,
                                onDismissRefineError = viewModel::clearRefineError,
                                onStartExport = viewModel::startExport,
                                onCancelExport = viewModel::cancelExport,
                                onDismissExport = viewModel::resetExportState
                            )
                        } else {
                            HomeScreen(
                                selectedStyle = selectedStyle,
                                savedProjects = savedProjects,
                                onPickVideo = openVideoPicker,
                                onSelectStyle = viewModel::selectPresetFromHome,
                                onOpenProject = viewModel::openSavedProject,
                                onDeleteProject = viewModel::deleteProject
                            )
                        }
                    }
                }
            }
        }
    }
}
