package com.example.cropscan.ui.screens.result

import android.net.Uri
import android.text.format.DateFormat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cropscan.data.local.ScanRecord
import com.example.cropscan.data.remote.GeminiDiagnosisReport
import com.example.cropscan.data.remote.GeminiDiseaseAnalyzer
import com.example.cropscan.data.repository.EncyclopediaRepository
import com.example.cropscan.data.repository.ScanRepository
import com.example.cropscan.ml.DetectionResult
import com.example.cropscan.ml.DiseaseDetector
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Date

sealed interface GeminiUiState {
    val remainingQuota: Int

    data class Idle(override val remainingQuota: Int = GeminiDiseaseAnalyzer.MAX_DAILY_SCANS) : GeminiUiState
    data class Loading(override val remainingQuota: Int) : GeminiUiState
    data class Success(
        val report: GeminiDiagnosisReport,
        override val remainingQuota: Int
    ) : GeminiUiState

    data class Error(
        val message: String,
        override val remainingQuota: Int,
        val limitReached: Boolean = false
    ) : GeminiUiState
}

sealed interface ResultUiState {
    val imageUri: String

    data class Loading(override val imageUri: String) : ResultUiState

    data class Success(
        override val imageUri: String,
        val result: DetectionResult,
        val isLowConfidence: Boolean,
        val fromHistory: Boolean,
        val isSaving: Boolean = false,
        val isSaved: Boolean = false,
        val isGeminiScan: Boolean = false,
        val savedGeminiReport: GeminiDiagnosisReport? = null,
        val geminiState: GeminiUiState = GeminiUiState.Idle()
    ) : ResultUiState

    data class Error(
        override val imageUri: String,
        val message: String
    ) : ResultUiState
}

sealed interface ResultEvent {
    data object NavigateToHistory : ResultEvent
    data class ShowMessage(val message: String) : ResultEvent
}

class ResultViewModel(
    private val diseaseDetector: DiseaseDetector,
    private val scanRepository: ScanRepository,
    private val encyclopediaRepository: EncyclopediaRepository,
    private val geminiAnalyzer: GeminiDiseaseAnalyzer
) : ViewModel() {

    private val _uiState = MutableStateFlow<ResultUiState>(ResultUiState.Loading(""))
    val uiState: StateFlow<ResultUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<ResultEvent>()
    val events: SharedFlow<ResultEvent> = _events.asSharedFlow()

    private var loadedKey: String? = null

    fun analyze(imageUri: String, fromHistory: Boolean, scanId: Long = -1L) {
        val key = "$imageUri|$fromHistory|$scanId"
        if (loadedKey == key && _uiState.value is ResultUiState.Success) return
        loadedKey = key

        val isRestoredThumbnail = fromHistory && scanId > 0L &&
            (imageUri.isBlank() || imageUri.contains("/scan_thumbs/"))

        if (imageUri.isBlank() && !isRestoredThumbnail) {
            _uiState.value = ResultUiState.Error("", "Image missing")
            return
        }

        _uiState.value = ResultUiState.Loading(imageUri)
        viewModelScope.launch {
            if (fromHistory && scanId > 0L) {
                val saved = scanRepository.getScanById(scanId)
                if (saved != null &&
                    (isRestoredThumbnail || saved.source == ScanRecord.SOURCE_GEMINI)
                ) {
                    emitSavedRecordResult(saved)
                    return@launch
                }
            }

            if (isRestoredThumbnail) {
                _uiState.value = ResultUiState.Error("", "Image missing")
                return@launch
            }

            try {
                val detection = diseaseDetector.detect(Uri.parse(imageUri))
                val lowConfidence = detection.lowConfidence ||
                    detection.confidencePercent < LOW_CONFIDENCE_THRESHOLD
                _uiState.value = ResultUiState.Success(
                    imageUri = imageUri,
                    result = detection,
                    isLowConfidence = lowConfidence,
                    fromHistory = fromHistory,
                    isSaved = fromHistory,
                    geminiState = GeminiUiState.Idle(geminiAnalyzer.getRemainingDailyQuota())
                )
            } catch (e: Throwable) {
                if (fromHistory && scanId > 0L) {
                    val saved = scanRepository.getScanById(scanId)
                    if (saved != null) {
                        emitSavedRecordResult(saved)
                        return@launch
                    }
                }
                _uiState.value = ResultUiState.Error(
                    imageUri = imageUri,
                    message = e.message ?: "Unknown Error"
                )
            }
        }
    }

    private fun emitSavedRecordResult(saved: ScanRecord) {
        val parsedReport = saved.geminiReportJson
            .takeIf { it.isNotBlank() }
            ?.let { GeminiDiseaseAnalyzer.parseReportJsonOrNull(it) }
        val info = encyclopediaRepository.getDiseases().firstOrNull {
            it.name.equals(saved.diseaseName, ignoreCase = true)
        }
        val isHealthySaved = parsedReport?.isHealthy() == true ||
            saved.diseaseName.contains("healthy", ignoreCase = true) ||
            saved.diseaseName.contains("no disease", ignoreCase = true)
        val fallbackResult = DetectionResult(
            diseaseName = saved.diseaseName,
            confidencePercent = saved.confidence,
            severity = when {
                isHealthySaved -> "Low"
                saved.confidence > 75f -> "High"
                else -> "Medium"
            },
            description = parsedReport?.explanation?.takeIf { it.isNotBlank() }
                ?: info?.description
                ?: "Saved scan record from ${saved.date}.",
            treatment = parsedReport?.immediateActions?.takeIf { it.isNotEmpty() }?.joinToString("\n• ", prefix = "• ")
                ?: info?.treatment
                ?: "Consult the CropScan Encyclopedia or retake a fresh photo for updated guidance.",
            cropType = saved.cropType,
            topPredictions = emptyList(),
            lowConfidence = saved.confidence < LOW_CONFIDENCE_THRESHOLD
        )
        _uiState.value = ResultUiState.Success(
            imageUri = saved.imagePath,
            result = fallbackResult,
            isLowConfidence = fallbackResult.lowConfidence,
            fromHistory = true,
            isSaved = true,
            isGeminiScan = saved.source == ScanRecord.SOURCE_GEMINI,
            savedGeminiReport = parsedReport,
            geminiState = GeminiUiState.Idle(geminiAnalyzer.getRemainingDailyQuota())
        )
    }

    fun saveToHistory() {
        val current = _uiState.value as? ResultUiState.Success ?: run {
            viewModelScope.launch {
                _events.emit(ResultEvent.ShowMessage("Could not analyze this image right now."))
            }
            return
        }
        if (current.isSaving || current.isSaved) return

        viewModelScope.launch {
            _uiState.update { (it as? ResultUiState.Success)?.copy(isSaving = true) ?: it }
            val date = DateFormat.format("dd MMM yyyy, hh:mm a", Date()).toString()
            val geminiSuccess = (current.geminiState as? GeminiUiState.Success)?.takeIf { it.report.imageValid }
            val geminiReport = geminiSuccess?.report
            val resolvedDiseaseName = when {
                geminiReport?.isHealthy() == true -> {
                    val crop = geminiReport.crop.ifBlank { current.result.cropType }.trim()
                    if (geminiReport.diseaseName.contains("healthy", ignoreCase = true)) {
                        geminiReport.diseaseName
                    } else if (crop.isNotBlank()) {
                        "$crop Healthy"
                    } else {
                        "Healthy Crop"
                    }
                }
                else -> geminiReport?.diseaseName?.ifBlank { current.result.diseaseName }
                    ?: current.result.diseaseName
            }
            val record = ScanRecord(
                imagePath = current.imageUri,
                diseaseName = resolvedDiseaseName,
                confidence = current.result.confidencePercent,
                date = date,
                cropType = geminiSuccess?.report?.crop?.ifBlank { current.result.cropType }
                    ?: current.result.cropType.ifBlank { "Unknown" },
                source = if (geminiSuccess != null) ScanRecord.SOURCE_GEMINI else ScanRecord.SOURCE_LOCAL,
                geminiReportJson = geminiSuccess?.report?.rawJson.orEmpty(),
                isSynced = false
            )
            scanRepository.insertScan(record)
            launch { scanRepository.syncUnsyncedScans() }
            _uiState.update {
                (it as? ResultUiState.Success)?.copy(isSaving = false, isSaved = true) ?: it
            }
            _events.emit(ResultEvent.ShowMessage("Saved to history."))
            _events.emit(ResultEvent.NavigateToHistory)
        }
    }

    fun analyzeWithGemini() {
        val current = _uiState.value as? ResultUiState.Success ?: return
        if (current.fromHistory || current.geminiState is GeminiUiState.Loading) return

        val remainingBefore = geminiAnalyzer.getRemainingDailyQuota()
        if (remainingBefore <= 0) {
            _uiState.update {
                (it as? ResultUiState.Success)?.copy(
                    geminiState = GeminiUiState.Error(
                        message = "Daily limit reached (${GeminiDiseaseAnalyzer.MAX_DAILY_SCANS}/${GeminiDiseaseAnalyzer.MAX_DAILY_SCANS} detailed AI scans used today). Try again tomorrow.",
                        remainingQuota = 0,
                        limitReached = true
                    )
                ) ?: it
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                (it as? ResultUiState.Success)?.copy(
                    geminiState = GeminiUiState.Loading(remainingBefore)
                ) ?: it
            }
            geminiAnalyzer.analyzeLeaf(
                imageUri = current.imageUri,
                detectedDisease = current.result.diseaseName,
                cropType = current.result.cropType
            ).fold(
                onSuccess = { report ->
                    val remainingAfter = geminiAnalyzer.getRemainingDailyQuota()
                    _uiState.update {
                        (it as? ResultUiState.Success)?.copy(
                            geminiState = GeminiUiState.Success(report, remainingAfter)
                        ) ?: it
                    }
                },
                onFailure = { error ->
                    val remainingAfter = geminiAnalyzer.getRemainingDailyQuota()
                    _uiState.update {
                        (it as? ResultUiState.Success)?.copy(
                            geminiState = GeminiUiState.Error(
                                message = error.message ?: "Could not complete Gemini analysis.",
                                remainingQuota = remainingAfter,
                                limitReached = error is GeminiDiseaseAnalyzer.DailyLimitReachedException || remainingAfter <= 0
                            )
                        ) ?: it
                    }
                }
            )
        }
    }

    companion object {
        const val LOW_CONFIDENCE_THRESHOLD = 40f
    }
}
