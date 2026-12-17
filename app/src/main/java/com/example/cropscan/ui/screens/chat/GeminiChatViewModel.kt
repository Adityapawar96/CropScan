package com.example.cropscan.ui.screens.chat

import android.net.Uri
import android.text.format.DateFormat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cropscan.data.local.ScanRecord
import com.example.cropscan.data.remote.GeminiChatTurn
import com.example.cropscan.data.remote.GeminiDiagnosisReport
import com.example.cropscan.data.remote.GeminiDiseaseAnalyzer
import com.example.cropscan.data.repository.ScanRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Date

data class ChatMessage(
    val id: Long,
    val isUser: Boolean,
    val text: String = "",
    val imageUri: String? = null,
    val report: GeminiDiagnosisReport? = null,
    val isError: Boolean = false
)

data class GeminiChatUiState(
    val messages: List<ChatMessage> = emptyList(),
    val inputText: String = "",
    val attachedImageUri: String? = null,
    val isSending: Boolean = false,
    val remainingDailyScans: Int = GeminiDiseaseAnalyzer.MAX_DAILY_SCANS
)

class GeminiChatViewModel(
    private val geminiAnalyzer: GeminiDiseaseAnalyzer,
    private val scanRepository: ScanRepository
) : ViewModel() {

    private var nextId = 1L
    private var appliedInitialPrompt: String? = null
    private val _uiState = MutableStateFlow(
        GeminiChatUiState(remainingDailyScans = geminiAnalyzer.getRemainingDailyQuota())
    )
    val uiState: StateFlow<GeminiChatUiState> = _uiState.asStateFlow()

    fun applyInitialPrompt(prompt: String?) {
        val clean = prompt?.trim().orEmpty()
        if (clean.isNotEmpty() && clean != appliedInitialPrompt) {
            appliedInitialPrompt = clean
            if (_uiState.value.inputText.isBlank()) {
                _uiState.update { it.copy(inputText = clean) }
            }
        }
    }

    fun refreshQuota() {
        _uiState.update {
            it.copy(remainingDailyScans = geminiAnalyzer.getRemainingDailyQuota())
        }
    }

    fun onInputChange(value: String) {
        _uiState.update { it.copy(inputText = value) }
    }

    fun onAttachImage(uri: Uri) {
        _uiState.update { it.copy(attachedImageUri = uri.toString()) }
    }

    fun clearAttachment() {
        _uiState.update { it.copy(attachedImageUri = null) }
    }

    fun sendQuickPrompt(prompt: String) {
        _uiState.update { it.copy(inputText = prompt) }
        sendMessage()
    }

    fun sendMessage() {
        val current = _uiState.value
        if (current.isSending) return
        val trimmedText = current.inputText.trim()
        val imageUri = current.attachedImageUri
        if (trimmedText.isEmpty() && imageUri.isNullOrBlank()) return

        if (!imageUri.isNullOrBlank() && geminiAnalyzer.getRemainingDailyQuota() <= 0) {
            val limitMsg = ChatMessage(
                id = nextId++,
                isUser = false,
                text = "Daily limit reached (${GeminiDiseaseAnalyzer.MAX_DAILY_SCANS}/${GeminiDiseaseAnalyzer.MAX_DAILY_SCANS} photo scans used today). Try again tomorrow or ask a text question.",
                isError = true
            )
            _uiState.update {
                it.copy(
                    messages = it.messages + limitMsg,
                    remainingDailyScans = 0
                )
            }
            return
        }

        val userMsg = ChatMessage(
            id = nextId++,
            isUser = true,
            text = trimmedText,
            imageUri = imageUri
        )

        val priorHistory = current.messages
            .filter { !it.isError }
            .map { msg ->
                GeminiChatTurn(
                    isUser = msg.isUser,
                    text = msg.report?.toPlainSummary() ?: msg.text
                )
            }

        _uiState.update {
            it.copy(
                messages = it.messages + userMsg,
                inputText = "",
                attachedImageUri = null,
                isSending = true
            )
        }

        viewModelScope.launch {
            if (!imageUri.isNullOrBlank()) {
                geminiAnalyzer.analyzeLeaf(
                    imageUri = imageUri,
                    detectedDisease = "",
                    cropType = "",
                    farmerQuestion = trimmedText
                ).fold(
                    onSuccess = { report ->
                        if (report.imageValid) {
                            saveGeminiScanToHistory(imageUri = imageUri, report = report)
                        }
                        val reply = ChatMessage(
                            id = nextId++,
                            isUser = false,
                            report = report
                        )
                        _uiState.update {
                            it.copy(
                                messages = it.messages + reply,
                                isSending = false,
                                remainingDailyScans = geminiAnalyzer.getRemainingDailyQuota()
                            )
                        }
                    },
                    onFailure = { err ->
                        val errorMsg = ChatMessage(
                            id = nextId++,
                            isUser = false,
                            text = err.message ?: "Could not analyze this crop photo.",
                            isError = true
                        )
                        _uiState.update {
                            it.copy(
                                messages = it.messages + errorMsg,
                                isSending = false,
                                remainingDailyScans = geminiAnalyzer.getRemainingDailyQuota()
                            )
                        }
                    }
                )
            } else {
                geminiAnalyzer.chatWithAssistant(
                    history = priorHistory,
                    userMessage = trimmedText
                ).fold(
                    onSuccess = { textReply ->
                        val reply = ChatMessage(
                            id = nextId++,
                            isUser = false,
                            text = textReply
                        )
                        _uiState.update {
                            it.copy(
                                messages = it.messages + reply,
                                isSending = false
                            )
                        }
                    },
                    onFailure = { err ->
                        val errorMsg = ChatMessage(
                            id = nextId++,
                            isUser = false,
                            text = err.message ?: "Could not reach Gemini right now.",
                            isError = true
                        )
                        _uiState.update {
                            it.copy(
                                messages = it.messages + errorMsg,
                                isSending = false
                            )
                        }
                    }
                )
            }
        }
    }

    private fun saveGeminiScanToHistory(imageUri: String, report: GeminiDiagnosisReport) {
        viewModelScope.launch {
            val date = DateFormat.format("dd MMM yyyy, hh:mm a", Date()).toString()
            val confidencePct = when (report.confidence.trim().lowercase()) {
                "high" -> 90f
                "medium" -> 70f
                "low" -> 45f
                else -> 80f
            }
            val rawDisease = report.diseaseName.trim()
            val diseaseLabel = when {
                report.isHealthy() -> {
                    val cropLabel = report.crop.trim()
                    if (rawDisease.contains("healthy", ignoreCase = true)) {
                        rawDisease
                    } else if (cropLabel.isNotBlank()) {
                        "$cropLabel Healthy"
                    } else {
                        "Healthy Crop"
                    }
                }
                rawDisease.isNotBlank() && !rawDisease.equals("none", ignoreCase = true) -> rawDisease
                else -> report.healthStatus.ifBlank { "Crop Analysis" }
            }
            val record = ScanRecord(
                imagePath = imageUri,
                diseaseName = diseaseLabel,
                confidence = confidencePct,
                date = date,
                cropType = report.crop.ifBlank { "Unknown" },
                source = ScanRecord.SOURCE_GEMINI,
                geminiReportJson = report.rawJson,
                isSynced = false
            )
            scanRepository.insertScan(record)
            launch { scanRepository.syncUnsyncedScans() }
        }
    }
}
