package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AdapterConfigRepository
import com.example.data.GokuAdapterApiClient
import com.example.model.AdapterConfig
import com.example.model.HealthCheckState
import com.example.model.StudioPresets
import com.example.model.VideoGenerationRequest
import com.example.model.VideoJobRecord
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StudioUiState(
    val prompt: String = "",
    val negativePrompt: String = "",
    val selectedModel: String = StudioPresets.models.first(),
    val selectedAspectRatio: String = StudioPresets.aspectRatios.first(),
    val selectedDurationSeconds: Int = StudioPresets.durationsSeconds.first(),
    val selectedFps: Int = StudioPresets.frameRates.first(),
    val selectedResolution: String = StudioPresets.resolutions.last(),
    val seedInput: String = "",
    val payloadPreview: String = "",
    val isDispatching: Boolean = false,
    val pollingJobIds: Set<String> = emptySet(),
    val savedConfig: AdapterConfig = AdapterConfig(),
    val draftConfig: AdapterConfig = AdapterConfig(),
    val hasEditedDraftConfig: Boolean = false,
    val healthCheckState: HealthCheckState = HealthCheckState.Idle,
    val jobs: List<VideoJobRecord> = emptyList()
)

class StudioViewModel(
    private val repository: AdapterConfigRepository,
    private val apiClient: GokuAdapterApiClient
) : ViewModel() {

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<String>()
    val events: SharedFlow<String> = _events.asSharedFlow()

    init {
        updatePayloadPreview()
        viewModelScope.launch {
            repository.adapterConfigFlow.collect { config ->
                _uiState.update { current ->
                    current.copy(
                        savedConfig = config,
                        draftConfig = if (current.hasEditedDraftConfig) current.draftConfig else config
                    )
                }
            }
        }
        viewModelScope.launch {
            repository.jobsFlow.collect { storedJobs ->
                _uiState.update { it.copy(jobs = storedJobs) }
            }
        }
    }

    fun onPromptChanged(value: String) {
        _uiState.update { it.copy(prompt = value) }
        updatePayloadPreview()
    }

    fun onNegativePromptChanged(value: String) {
        _uiState.update { it.copy(negativePrompt = value) }
        updatePayloadPreview()
    }

    fun onModelSelected(model: String) {
        _uiState.update { it.copy(selectedModel = model) }
        updatePayloadPreview()
    }

    fun onAspectRatioSelected(ratio: String) {
        _uiState.update { it.copy(selectedAspectRatio = ratio) }
        updatePayloadPreview()
    }

    fun onDurationSelected(seconds: Int) {
        _uiState.update { it.copy(selectedDurationSeconds = seconds) }
        updatePayloadPreview()
    }

    fun onFpsSelected(fps: Int) {
        _uiState.update { it.copy(selectedFps = fps) }
        updatePayloadPreview()
    }

    fun onResolutionSelected(resolution: String) {
        _uiState.update { it.copy(selectedResolution = resolution) }
        updatePayloadPreview()
    }

    fun onSeedChanged(seed: String) {
        val digitsOnly = seed.filter { it.isDigit() }.take(12)
        _uiState.update { it.copy(seedInput = digitsOnly) }
        updatePayloadPreview()
    }

    fun onDraftServerUrlChanged(url: String) {
        _uiState.update {
            it.copy(
                draftConfig = it.draftConfig.copy(serverBaseUrl = url),
                hasEditedDraftConfig = true
            )
        }
    }

    fun onDraftTokenChanged(token: String) {
        _uiState.update {
            it.copy(
                draftConfig = it.draftConfig.copy(authToken = token),
                hasEditedDraftConfig = true
            )
        }
    }

    fun onDraftHealthPathChanged(path: String) {
        _uiState.update {
            it.copy(
                draftConfig = it.draftConfig.copy(healthPath = path),
                hasEditedDraftConfig = true
            )
        }
    }

    fun onDraftGeneratePathChanged(path: String) {
        _uiState.update {
            it.copy(
                draftConfig = it.draftConfig.copy(generatePath = path),
                hasEditedDraftConfig = true
            )
        }
    }

    fun onDraftStatusPathChanged(path: String) {
        _uiState.update {
            it.copy(
                draftConfig = it.draftConfig.copy(statusPathTemplate = path),
                hasEditedDraftConfig = true
            )
        }
    }

    fun saveServerConfig() {
        val draft = _uiState.value.draftConfig
        viewModelScope.launch {
            repository.saveConfig(draft)
            _uiState.update { it.copy(hasEditedDraftConfig = false) }
            _events.emit("Server configuration saved")
        }
    }

    fun runHealthCheck() {
        val configToTest = _uiState.value.draftConfig
        viewModelScope.launch {
            repository.saveConfig(configToTest)
            _uiState.update {
                it.copy(
                    hasEditedDraftConfig = false,
                    healthCheckState = HealthCheckState.Checking
                )
            }
            val result = apiClient.checkHealth(configToTest)
            _uiState.update { it.copy(healthCheckState = result) }
        }
    }

    fun dispatchGenerationJob(onSuccessNavigateToJobs: () -> Unit) {
        val state = _uiState.value
        val trimmedPrompt = state.prompt.trim()
        if (trimmedPrompt.isEmpty()) {
            viewModelScope.launch { _events.emit("Enter a scene prompt before dispatching") }
            return
        }
        if (!state.savedConfig.isConfigured) {
            viewModelScope.launch {
                _events.emit("Configure your GOKU adapter server URL in the Server tab first")
            }
            return
        }

        val request = buildRequest(state)
        viewModelScope.launch {
            _uiState.update { it.copy(isDispatching = true) }
            val record = apiClient.submitGeneration(state.savedConfig, request)
            val updatedList = listOf(record) + _uiState.value.jobs
            repository.saveJobs(updatedList)
            _uiState.update { it.copy(isDispatching = false) }
            if (record.errorMessage != null) {
                _events.emit("Adapter error: ${record.errorMessage}")
            } else {
                _events.emit("Dispatched job ${record.remoteJobId ?: record.localId}")
            }
            onSuccessNavigateToJobs()
        }
    }

    fun pollJob(localId: String) {
        val state = _uiState.value
        val job = state.jobs.find { it.localId == localId } ?: return
        if (!state.savedConfig.isConfigured) {
            viewModelScope.launch { _events.emit("Server URL is not configured") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(pollingJobIds = it.pollingJobIds + localId) }
            val updatedJob = apiClient.pollJobStatus(state.savedConfig, job)
            val updatedList = _uiState.value.jobs.map {
                if (it.localId == localId) updatedJob else it
            }
            repository.saveJobs(updatedList)
            _uiState.update { it.copy(pollingJobIds = it.pollingJobIds - localId) }
        }
    }

    fun removeJob(localId: String) {
        viewModelScope.launch {
            val updated = _uiState.value.jobs.filterNot { it.localId == localId }
            repository.saveJobs(updated)
        }
    }

    fun clearAllJobs() {
        viewModelScope.launch {
            repository.saveJobs(emptyList())
            _events.emit("Render queue cleared")
        }
    }

    private fun buildRequest(state: StudioUiState): VideoGenerationRequest {
        return VideoGenerationRequest(
            prompt = state.prompt.trim(),
            negativePrompt = state.negativePrompt.trim().ifEmpty { null },
            model = state.selectedModel,
            aspectRatio = state.selectedAspectRatio,
            durationSeconds = state.selectedDurationSeconds,
            fps = state.selectedFps,
            resolution = state.selectedResolution,
            seed = state.seedInput.toLongOrNull()
        )
    }

    private fun updatePayloadPreview() {
        _uiState.update { current ->
            val previewReq = buildRequest(current).let {
                if (it.prompt.isEmpty()) it.copy(prompt = "<scene prompt>") else it
            }
            current.copy(payloadPreview = apiClient.formatRequestPayload(previewReq))
        }
    }

    class Factory(
        private val repository: AdapterConfigRepository,
        private val apiClient: GokuAdapterApiClient
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return StudioViewModel(repository, apiClient) as T
        }
    }
}
