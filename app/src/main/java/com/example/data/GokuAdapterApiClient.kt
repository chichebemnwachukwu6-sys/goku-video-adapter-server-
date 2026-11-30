package com.example.data

import com.example.model.AdapterConfig
import com.example.model.HealthCheckState
import com.example.model.JobStatus
import com.example.model.VideoGenerationRequest
import com.example.model.VideoJobRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.UUID
import java.util.concurrent.TimeUnit

class GokuAdapterApiClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val prettyJson = Json {
        prettyPrint = true
        encodeDefaults = true
        explicitNulls = false
    }

    private val compactJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    fun formatRequestPayload(request: VideoGenerationRequest): String {
        return prettyJson.encodeToString(request)
    }

    suspend fun checkHealth(config: AdapterConfig): HealthCheckState = withContext(Dispatchers.IO) {
        val url = buildEndpointUrl(config.serverBaseUrl, config.healthPath)
            ?: return@withContext HealthCheckState.Unreachable(
                message = "Invalid or empty Server Base URL. Include http:// or https://."
            )

        val requestBuilder = Request.Builder().url(url).get()
        if (config.authToken.isNotBlank()) {
            requestBuilder.addHeader("Authorization", "Bearer ${config.authToken.trim()}")
        }

        val startNs = System.nanoTime()
        try {
            client.newCall(requestBuilder.build()).execute().use { response ->
                val elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)
                val bodyText = response.body?.string().orEmpty().take(1200)
                if (response.isSuccessful) {
                    HealthCheckState.Reachable(
                        httpCode = response.code,
                        latencyMs = elapsedMs,
                        responseSnippet = bodyText.ifBlank { "HTTP ${response.code} OK" }
                    )
                } else {
                    HealthCheckState.Unreachable(
                        message = bodyText.ifBlank { "Server returned HTTP ${response.code}" },
                        httpCode = response.code,
                        latencyMs = elapsedMs
                    )
                }
            }
        } catch (e: Exception) {
            val elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)
            HealthCheckState.Unreachable(
                message = e.localizedMessage ?: "Connection failed",
                latencyMs = elapsedMs
            )
        }
    }

    suspend fun submitGeneration(
        config: AdapterConfig,
        payload: VideoGenerationRequest
    ): VideoJobRecord = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val localId = UUID.randomUUID().toString().take(8)
        val url = buildEndpointUrl(config.serverBaseUrl, config.generatePath)
            ?: return@withContext VideoJobRecord(
                localId = localId,
                prompt = payload.prompt,
                model = payload.model,
                aspectRatio = payload.aspectRatio,
                durationSeconds = payload.durationSeconds,
                fps = payload.fps,
                resolution = payload.resolution,
                status = JobStatus.FAILED,
                endpointUrl = config.serverBaseUrl,
                errorMessage = "Server Base URL is invalid or not configured.",
                createdAtMillis = now,
                updatedAtMillis = now
            )

        val jsonBody = compactJson.encodeToString(payload)
            .toRequestBody("application/json; charset=utf-8".toMediaType())

        val requestBuilder = Request.Builder()
            .url(url)
            .post(jsonBody)
            .addHeader("Accept", "application/json")

        if (config.authToken.isNotBlank()) {
            requestBuilder.addHeader("Authorization", "Bearer ${config.authToken.trim()}")
        }

        try {
            client.newCall(requestBuilder.build()).execute().use { response ->
                val rawBody = response.body?.string().orEmpty().take(4000)
                val parsed = parseAdapterResponse(rawBody)
                val mappedStatus = when {
                    !response.isSuccessful -> JobStatus.FAILED
                    parsed.status != null -> mapRemoteStatus(parsed.status)
                    parsed.videoUrl != null -> JobStatus.COMPLETED
                    else -> JobStatus.QUEUED
                }
                VideoJobRecord(
                    localId = localId,
                    remoteJobId = parsed.jobId,
                    prompt = payload.prompt,
                    model = payload.model,
                    aspectRatio = payload.aspectRatio,
                    durationSeconds = payload.durationSeconds,
                    fps = payload.fps,
                    resolution = payload.resolution,
                    status = mappedStatus,
                    httpCode = response.code,
                    endpointUrl = url,
                    responseBody = rawBody,
                    outputVideoUrl = parsed.videoUrl,
                    errorMessage = if (!response.isSuccessful) {
                        parsed.error ?: "HTTP ${response.code} ${response.message}"
                    } else {
                        parsed.error
                    },
                    createdAtMillis = now,
                    updatedAtMillis = System.currentTimeMillis()
                )
            }
        } catch (e: Exception) {
            VideoJobRecord(
                localId = localId,
                prompt = payload.prompt,
                model = payload.model,
                aspectRatio = payload.aspectRatio,
                durationSeconds = payload.durationSeconds,
                fps = payload.fps,
                resolution = payload.resolution,
                status = JobStatus.FAILED,
                endpointUrl = url,
                errorMessage = e.localizedMessage ?: "Network request failed",
                createdAtMillis = now,
                updatedAtMillis = System.currentTimeMillis()
            )
        }
    }

    suspend fun pollJobStatus(
        config: AdapterConfig,
        existingJob: VideoJobRecord
    ): VideoJobRecord = withContext(Dispatchers.IO) {
        val jobId = existingJob.remoteJobId
        if (jobId.isNullOrBlank()) {
            return@withContext existingJob.copy(
                errorMessage = "Server response did not return a remote job ID to poll.",
                updatedAtMillis = System.currentTimeMillis()
            )
        }

        val resolvedPath = config.statusPathTemplate.replace("{id}", jobId)
        val url = buildEndpointUrl(config.serverBaseUrl, resolvedPath)
            ?: return@withContext existingJob.copy(
                errorMessage = "Server Base URL is invalid or not configured.",
                updatedAtMillis = System.currentTimeMillis()
            )

        val requestBuilder = Request.Builder()
            .url(url)
            .get()
            .addHeader("Accept", "application/json")

        if (config.authToken.isNotBlank()) {
            requestBuilder.addHeader("Authorization", "Bearer ${config.authToken.trim()}")
        }

        try {
            client.newCall(requestBuilder.build()).execute().use { response ->
                val rawBody = response.body?.string().orEmpty().take(4000)
                val parsed = parseAdapterResponse(rawBody)
                val mappedStatus = when {
                    !response.isSuccessful -> JobStatus.FAILED
                    parsed.status != null -> mapRemoteStatus(parsed.status)
                    parsed.videoUrl != null -> JobStatus.COMPLETED
                    else -> existingJob.status
                }
                existingJob.copy(
                    status = mappedStatus,
                    httpCode = response.code,
                    responseBody = rawBody.ifBlank { existingJob.responseBody },
                    outputVideoUrl = parsed.videoUrl ?: existingJob.outputVideoUrl,
                    errorMessage = if (!response.isSuccessful) {
                        parsed.error ?: "HTTP ${response.code} ${response.message}"
                    } else {
                        parsed.error
                    },
                    updatedAtMillis = System.currentTimeMillis()
                )
            }
        } catch (e: Exception) {
            existingJob.copy(
                errorMessage = e.localizedMessage ?: "Status poll failed",
                updatedAtMillis = System.currentTimeMillis()
            )
        }
    }

    private fun buildEndpointUrl(baseUrl: String, path: String): String? {
        val trimmedBase = baseUrl.trim().trimEnd('/')
        if (trimmedBase.isEmpty()) return null
        if (!trimmedBase.startsWith("http://") && !trimmedBase.startsWith("https://")) {
            return null
        }
        val normalizedPath = if (path.trim().startsWith("/")) path.trim() else "/${path.trim()}"
        return "$trimmedBase$normalizedPath"
    }

    private data class ParsedResponse(
        val jobId: String? = null,
        val status: String? = null,
        val videoUrl: String? = null,
        val error: String? = null
    )

    private fun parseAdapterResponse(rawBody: String): ParsedResponse {
        if (rawBody.isBlank()) return ParsedResponse()
        return runCatching {
            val element = Json.parseToJsonElement(rawBody)
            if (element !is JsonObject) return ParsedResponse()
            val jobId = element["id"]?.jsonPrimitive?.contentOrNull
                ?: element["job_id"]?.jsonPrimitive?.contentOrNull
                ?: element["task_id"]?.jsonPrimitive?.contentOrNull
            val status = element["status"]?.jsonPrimitive?.contentOrNull
                ?: element["state"]?.jsonPrimitive?.contentOrNull
            val videoUrl = element["video_url"]?.jsonPrimitive?.contentOrNull
                ?: element["output_url"]?.jsonPrimitive?.contentOrNull
                ?: element["url"]?.jsonPrimitive?.contentOrNull
            val error = element["error"]?.let { errEl ->
                if (errEl is JsonObject) {
                    errEl["message"]?.jsonPrimitive?.contentOrNull ?: errEl.toString()
                } else {
                    errEl.jsonPrimitive.contentOrNull
                }
            } ?: element["detail"]?.jsonPrimitive?.contentOrNull
            ParsedResponse(jobId = jobId, status = status, videoUrl = videoUrl, error = error)
        }.getOrDefault(ParsedResponse())
    }

    private fun mapRemoteStatus(rawStatus: String): JobStatus {
        return when (rawStatus.lowercase()) {
            "queued", "pending", "submitted" -> JobStatus.QUEUED
            "processing", "running", "in_progress", "rendering" -> JobStatus.PROCESSING
            "completed", "succeeded", "done", "ready" -> JobStatus.COMPLETED
            "failed", "error", "cancelled", "canceled" -> JobStatus.FAILED
            else -> JobStatus.PROCESSING
        }
    }
}
