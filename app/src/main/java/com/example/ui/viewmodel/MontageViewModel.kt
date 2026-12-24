package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ai.VideoAnalysisRepository
import com.example.data.local.MontageRepository
import com.example.data.media.VideoExportEngine
import com.example.data.media.VideoFrameExtractor
import com.example.data.model.AiAnalysisState
import com.example.data.model.AspectRatioPreset
import com.example.data.model.CaptionStylePreset
import com.example.data.model.ColorGradeConfig
import com.example.data.model.ColorGradePreset
import com.example.data.model.EditSegment
import com.example.data.model.ExportState
import com.example.data.model.MontagePlan
import com.example.data.model.MontageProjectEntity
import com.example.data.model.MontageStyle
import com.example.data.model.PacingPreset
import com.example.data.model.StoryboardFrame
import com.example.data.model.TargetDurationPreset
import com.example.data.model.VideoMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "MontageViewModel"

sealed interface StudioScreen {
    data object Home : StudioScreen
    data object Configure : StudioScreen
    data object Analyzing : StudioScreen
    data object Editor : StudioScreen
}

class MontageViewModel(
    private val context: Context,
    private val montageRepository: MontageRepository,
    private val videoAnalysisRepository: VideoAnalysisRepository,
    private val frameExtractor: VideoFrameExtractor,
    private val exportEngine: VideoExportEngine
) : ViewModel() {

    private val _currentScreen = MutableStateFlow<StudioScreen>(StudioScreen.Home)
    val currentScreen: StateFlow<StudioScreen> = _currentScreen.asStateFlow()

    val savedProjects: StateFlow<List<MontageProjectEntity>> = montageRepository.allProjects
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _selectedVideo = MutableStateFlow<VideoMetadata?>(null)
    val selectedVideo: StateFlow<VideoMetadata?> = _selectedVideo.asStateFlow()

    private val _videoThumbnail = MutableStateFlow<Bitmap?>(null)
    val videoThumbnail: StateFlow<Bitmap?> = _videoThumbnail.asStateFlow()

    private val _selectedStyle = MutableStateFlow(MontageStyle.REELS_FAST)
    val selectedStyle: StateFlow<MontageStyle> = _selectedStyle.asStateFlow()

    private val _selectedAspectRatio = MutableStateFlow(AspectRatioPreset.PORTRAIT_9_16)
    val selectedAspectRatio: StateFlow<AspectRatioPreset> = _selectedAspectRatio.asStateFlow()

    private val _selectedDuration = MutableStateFlow(TargetDurationPreset.MEDIUM_30S)
    val selectedDuration: StateFlow<TargetDurationPreset> = _selectedDuration.asStateFlow()

    private val _selectedPacing = MutableStateFlow(PacingPreset.FAST)
    val selectedPacing: StateFlow<PacingPreset> = _selectedPacing.asStateFlow()

    private val _userPrompt = MutableStateFlow("")
    val userPrompt: StateFlow<String> = _userPrompt.asStateFlow()

    private val _selectedMusicUri = MutableStateFlow<String?>(null)
    val selectedMusicUri: StateFlow<String?> = _selectedMusicUri.asStateFlow()

    private val _selectedMusicName = MutableStateFlow<String?>(null)
    val selectedMusicName: StateFlow<String?> = _selectedMusicName.asStateFlow()

    private val _storyboardFrames = MutableStateFlow<List<StoryboardFrame>>(emptyList())
    val storyboardFrames: StateFlow<List<StoryboardFrame>> = _storyboardFrames.asStateFlow()

    private val _analysisState = MutableStateFlow<AiAnalysisState>(AiAnalysisState.Idle)
    val analysisState: StateFlow<AiAnalysisState> = _analysisState.asStateFlow()

    private val _activePlan = MutableStateFlow<MontagePlan?>(null)
    val activePlan: StateFlow<MontagePlan?> = _activePlan.asStateFlow()

    private val _activeProjectId = MutableStateFlow<Long?>(null)

    private val _isRefining = MutableStateFlow(false)
    val isRefining: StateFlow<Boolean> = _isRefining.asStateFlow()

    private val _refineError = MutableStateFlow<String?>(null)
    val refineError: StateFlow<String?> = _refineError.asStateFlow()

    val exportState: StateFlow<ExportState> = exportEngine.exportState

    fun selectPresetFromHome(style: MontageStyle) {
        _selectedStyle.value = style
        _selectedAspectRatio.value = style.defaultAspect
        _selectedPacing.value = style.defaultPacing
    }

    fun onVideoPicked(uri: Uri) {
        // Persist read permission safely when supported
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        viewModelScope.launch {
            val metadata = frameExtractor.extractMetadata(uri)
            _selectedVideo.value = metadata
            _videoThumbnail.value = frameExtractor.extractThumbnail(uri, (metadata.durationMs / 4).coerceAtMost(2000L))
            _storyboardFrames.value = emptyList()
            _analysisState.value = AiAnalysisState.Idle
            _activeProjectId.value = null
            _currentScreen.value = StudioScreen.Configure
        }
    }

    fun onMusicPicked(uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val name = queryAudioName(uri)
        _selectedMusicUri.value = uri.toString()
        _selectedMusicName.value = name

        _activePlan.value?.let { plan ->
            updatePlan(plan.copy(musicTrackUri = uri.toString(), musicTrackName = name))
        }
    }

    fun clearMusic() {
        _selectedMusicUri.value = null
        _selectedMusicName.value = null
        _activePlan.value?.let { plan ->
            updatePlan(plan.copy(musicTrackUri = null, musicTrackName = null))
        }
    }

    fun setStyle(style: MontageStyle) {
        _selectedStyle.value = style
        _selectedAspectRatio.value = style.defaultAspect
        _selectedPacing.value = style.defaultPacing
    }

    fun setAspectRatio(aspectRatio: AspectRatioPreset) {
        _selectedAspectRatio.value = aspectRatio
    }

    fun setTargetDuration(duration: TargetDurationPreset) {
        _selectedDuration.value = duration
    }

    fun setPacing(pacing: PacingPreset) {
        _selectedPacing.value = pacing
    }

    fun setUserPrompt(prompt: String) {
        _userPrompt.value = prompt
    }

    fun startAiMontage() {
        val metadata = _selectedVideo.value ?: return
        _currentScreen.value = StudioScreen.Analyzing
        _analysisState.value = AiAnalysisState.ExtractingFrames(0.05f, "جاري قراءة مشاهد الفيديو...")
        _storyboardFrames.value = emptyList()

        viewModelScope.launch {
            try {
                val uri = Uri.parse(metadata.uriString)
                val frames = frameExtractor.extractStoryboardFrames(
                    uri = uri,
                    durationMs = metadata.durationMs,
                    targetCount = 10
                ) { progress ->
                    _analysisState.value = AiAnalysisState.ExtractingFrames(
                        progress = progress,
                        messageAr = "جاري تحليل الإطارات (${(progress * 100).toInt()}%)..."
                    )
                }

                if (frames.isEmpty()) {
                    _analysisState.value = AiAnalysisState.Error(
                        "تعذّر استخراج إطارات الفيديو. تأكد من أن الملف فيديو صالح وحاول مرة أخرى."
                    )
                    return@launch
                }

                _storyboardFrames.value = frames
                _analysisState.value = AiAnalysisState.Thinking(
                    statusAr = "الذكاء الاصطناعي يختار أفضل اللقطات ويصمم المونتاج...",
                    streamedPreview = ""
                )

                val plan = videoAnalysisRepository.generateMontagePlan(
                    metadata = metadata,
                    frames = frames,
                    style = _selectedStyle.value,
                    aspectRatio = _selectedAspectRatio.value,
                    targetDuration = _selectedDuration.value,
                    pacing = _selectedPacing.value,
                    userPrompt = _userPrompt.value
                ) { partial ->
                    _analysisState.value = AiAnalysisState.Thinking(
                        statusAr = "تجهيز خطة القص والتلوين والعناوين...",
                        streamedPreview = partial
                    )
                }

                val enrichedPlan = plan.copy(
                    musicTrackUri = _selectedMusicUri.value,
                    musicTrackName = _selectedMusicName.value
                )
                _activePlan.value = enrichedPlan
                _analysisState.value = AiAnalysisState.Idle

                val projectId = saveCurrentProject(metadata, enrichedPlan, existingId = null)
                _activeProjectId.value = projectId
                _currentScreen.value = StudioScreen.Editor
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI montage analysis timed out", e)
                _analysisState.value = AiAnalysisState.Error("انتهت مهلة الاتصال بالذكاء الاصطناعي. حاول مرة أخرى.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI montage generation failed", e)
                _analysisState.value = AiAnalysisState.Error(
                    e.localizedMessage ?: "تعذّر إنشاء المونتاج بالذكاء الاصطناعي."
                )
            }
        }
    }

    fun refinePlanWithAi(instruction: String) {
        val current = _activePlan.value ?: return
        val metadata = _selectedVideo.value ?: return
        if (instruction.isBlank()) return

        viewModelScope.launch {
            _isRefining.value = true
            _refineError.value = null
            try {
                val refined = videoAnalysisRepository.refineMontagePlan(
                    currentPlan = current,
                    sourceDurationMs = metadata.durationMs,
                    userInstruction = instruction
                )
                updatePlan(refined)
            } catch (e: TimeoutCancellationException) {
                _refineError.value = "انتهت المهلة أثناء التعديل الذكي. حاول مجددًا."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI refine failed", e)
                _refineError.value = e.localizedMessage ?: "تعذّر تطبيق التعديل الذكي."
            } finally {
                _isRefining.value = false
            }
        }
    }

    fun clearRefineError() {
        _refineError.value = null
    }

    fun openSavedProject(project: MontageProjectEntity) {
        val decoded = montageRepository.decodePlan(project.planJson) ?: return
        _activeProjectId.value = project.id
        _selectedStyle.value = MontageStyle.fromId(project.styleId)
        _selectedAspectRatio.value = decoded.aspectRatioPreset
        _selectedMusicUri.value = decoded.musicTrackUri
        _selectedMusicName.value = decoded.musicTrackName
        _activePlan.value = decoded
        _selectedVideo.value = VideoMetadata(
            uriString = project.sourceVideoUri,
            displayName = project.sourceVideoName,
            durationMs = project.originalDurationMs,
            width = 1080,
            height = 1920,
            rotationDegrees = 0,
            fileSizeBytes = 0L
        )
        exportEngine.resetState()
        _currentScreen.value = StudioScreen.Editor

        viewModelScope.launch {
            val uri = Uri.parse(project.sourceVideoUri)
            val refreshedMeta = frameExtractor.extractMetadata(uri)
            if (refreshedMeta.durationMs > 1000L) {
                _selectedVideo.value = refreshedMeta
            }
            _videoThumbnail.value = frameExtractor.extractThumbnail(uri)
        }
    }

    fun deleteProject(id: Long) {
        viewModelScope.launch {
            montageRepository.deleteProjectById(id)
        }
    }

    fun updatePlan(updated: MontagePlan) {
        _activePlan.value = updated
        val meta = _selectedVideo.value ?: return
        viewModelScope.launch {
            val id = saveCurrentProject(meta, updated, existingId = _activeProjectId.value)
            _activeProjectId.value = id
        }
    }

    fun updateSegment(updatedSegment: EditSegment) {
        val plan = _activePlan.value ?: return
        val newList = plan.segments.map { if (it.id == updatedSegment.id) updatedSegment else it }
        updatePlan(plan.copy(segments = newList))
    }

    fun deleteSegment(segmentId: Int) {
        val plan = _activePlan.value ?: return
        if (plan.segments.size <= 1) return
        updatePlan(plan.copy(segments = plan.segments.filterNot { it.id == segmentId }))
    }

    fun applyColorPreset(preset: ColorGradePreset) {
        val plan = _activePlan.value ?: return
        updatePlan(plan.copy(colorGrade = preset.config))
    }

    fun updateColorGrade(grade: ColorGradeConfig) {
        val plan = _activePlan.value ?: return
        updatePlan(plan.copy(colorGrade = grade))
    }

    fun updateCaptionSettings(hookText: String, showCaptions: Boolean, captionStyle: CaptionStylePreset) {
        val plan = _activePlan.value ?: return
        updatePlan(
            plan.copy(
                hookText = hookText,
                showCaptions = showCaptions,
                captionStyleId = captionStyle.id
            )
        )
    }

    fun toggleMuteOriginalAudio(muted: Boolean) {
        val plan = _activePlan.value ?: return
        updatePlan(plan.copy(muteOriginalAudio = muted))
    }

    fun updateEditorAspectRatio(aspectRatio: AspectRatioPreset) {
        val plan = _activePlan.value ?: return
        _selectedAspectRatio.value = aspectRatio
        updatePlan(plan.copy(aspectRatioId = aspectRatio.id))
    }

    fun startExport() {
        val meta = _selectedVideo.value ?: return
        val plan = _activePlan.value ?: return
        exportEngine.startExport(meta, plan)
    }

    fun cancelExport() {
        exportEngine.cancelExport()
    }

    fun resetExportState() {
        exportEngine.resetState()
    }

    fun navigateBack() {
        when (_currentScreen.value) {
            StudioScreen.Home -> Unit
            StudioScreen.Configure -> _currentScreen.value = StudioScreen.Home
            StudioScreen.Analyzing -> {
                _analysisState.value = AiAnalysisState.Idle
                _currentScreen.value = StudioScreen.Configure
            }
            StudioScreen.Editor -> {
                exportEngine.resetState()
                _currentScreen.value = StudioScreen.Home
            }
        }
    }

    fun goToConfigure() {
        _analysisState.value = AiAnalysisState.Idle
        _currentScreen.value = StudioScreen.Configure
    }

    private suspend fun saveCurrentProject(
        metadata: VideoMetadata,
        plan: MontagePlan,
        existingId: Long?
    ): Long {
        val entity = MontageProjectEntity(
            id = existingId ?: 0L,
            title = plan.projectTitle,
            sourceVideoUri = metadata.uriString,
            sourceVideoName = metadata.displayName,
            styleId = _selectedStyle.value.id,
            summary = plan.summary,
            planJson = montageRepository.encodePlan(plan),
            originalDurationMs = metadata.durationMs,
            editedDurationMs = plan.totalEffectiveDurationMs,
            segmentCount = plan.segments.size,
            updatedAt = System.currentTimeMillis()
        )
        return if (existingId == null || existingId == 0L) {
            montageRepository.saveProject(entity)
        } else {
            montageRepository.updateProject(entity)
            existingId
        }
    }

    private fun queryAudioName(uri: Uri): String {
        var name = "موسيقى خلفية"
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx != -1) {
                        c.getString(idx)?.takeIf { it.isNotBlank() }?.let { name = it }
                    }
                }
            }
        }
        return name
    }

    class Factory(
        private val context: Context,
        private val montageRepository: MontageRepository,
        private val videoAnalysisRepository: VideoAnalysisRepository,
        private val frameExtractor: VideoFrameExtractor,
        private val exportEngine: VideoExportEngine
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MontageViewModel(
                context.applicationContext,
                montageRepository,
                videoAnalysisRepository,
                frameExtractor,
                exportEngine
            ) as T
        }
    }
}
