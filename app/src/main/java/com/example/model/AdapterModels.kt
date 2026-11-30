package com.example.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AdapterConfig(
    val serverBaseUrl: String = "",
    val authToken: String = "",
    val healthPath: String = "/health",
    val generatePath: String = "/v1/videos/generations",
    val statusPathTemplate: String = "/v1/videos/generations/{id}"
) {
    val isConfigured: Boolean
        get() = serverBaseUrl.trim().isNotEmpty()
}

@Serializable
data class VideoGenerationRequest(
    val prompt: String,
    @SerialName("negative_prompt")
    val negativePrompt: String? = null,
    val model: String = "goku-video-v1",
    @SerialName("aspect_ratio")
    val aspectRatio: String = "16:9",
    @SerialName("duration_seconds")
    val durationSeconds: Int = 4,
    val fps: Int = 24,
    val resolution: String = "1080p",
    val seed: Long? = null
)

@Serializable
enum class JobStatus {
    QUEUED,
    PROCESSING,
    COMPLETED,
    FAILED
}

@Serializable
data class VideoJobRecord(
    val localId: String,
    val remoteJobId: String? = null,
    val prompt: String,
    val model: String,
    val aspectRatio: String,
    val durationSeconds: Int,
    val fps: Int,
    val resolution: String,
    val status: JobStatus,
    val httpCode: Int? = null,
    val endpointUrl: String,
    val responseBody: String = "",
    val outputVideoUrl: String? = null,
    val errorMessage: String? = null,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

sealed interface HealthCheckState {
    data object Idle : HealthCheckState
    data object Checking : HealthCheckState
    data class Reachable(
        val httpCode: Int,
        val latencyMs: Long,
        val responseSnippet: String
    ) : HealthCheckState

    data class Unreachable(
        val message: String,
        val httpCode: Int? = null,
        val latencyMs: Long? = null
    ) : HealthCheckState
}

object StudioPresets {
    val models = listOf("goku-video-v1", "goku-cinema-xl", "goku-fast-preview")
    val aspectRatios = listOf("16:9", "9:16", "1:1", "21:9")
    val durationsSeconds = listOf(4, 8, 12)
    val frameRates = listOf(24, 30)
    val resolutions = listOf("720p", "1080p")
}
