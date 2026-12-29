package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.HospitalCatalog
import com.example.data.model.TriageRuleEngine
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiTriageViewModel"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

enum class TriageUrgency(val label: String) {
    EMERGENCY("建议急诊"),
    PRIORITY("建议尽快就诊"),
    ROUTINE("常规门诊");

    companion object {
        fun fromRaw(raw: String): TriageUrgency = when (raw.uppercase()) {
            "EMERGENCY" -> EMERGENCY
            "PRIORITY" -> PRIORITY
            else -> ROUTINE
        }
    }
}

data class TriageResult(
    val urgency: TriageUrgency,
    val urgencyLabel: String,
    val recommendedDepartmentId: String,
    val recommendedDepartmentName: String,
    val alternativeDepartmentId: String?,
    val reasoning: String,
    val preparationTips: List<String>,
    val redFlagWarning: String,
    val disclaimer: String,
)

data class TriageChatMessage(
    val id: String,
    val fromUser: Boolean,
    val text: String,
    val streaming: Boolean = false,
)

sealed interface TriageUiState {
    data object Idle : TriageUiState
    data object Loading : TriageUiState
    data class Success(val result: TriageResult) : TriageUiState
    data class Error(val message: String) : TriageUiState
}

class AiTriageViewModel : ViewModel() {

    private val departmentIds = HospitalCatalog.departments.map { it.id }

    private val departmentGuideText = HospitalCatalog.departments.joinToString("\n") { dept ->
        "- ${dept.id}: ${dept.name}（${dept.buildingFloor}）— ${dept.description}"
    }

    private val triageSystemInstruction = content {
        text(
            """
            你是一名三甲医院智慧门诊的 AI 导诊助手，仅用温和、清晰、简洁的简体中文回复。
            请严格根据患者描述的症状，从以下本院 8 个科室中选择最匹配的一个科室：
            $departmentGuideText
            原则：
            1. 绝不做出确定性医疗诊断或开具具体处方药；
            2. 若出现胸痛剧烈、呼吸困难、意识障碍、大出血、高热抽搐等危重信号，urgencyLevel 必须为 "EMERGENCY"；
            3. preparationTips 提供 3 条简洁实用的就诊前准备建议；
            4. reasoning 控制在 120 字以内，通俗易懂。
            5. redFlagWarning 简明提示需要立即前往急诊的情况。
            """.trimIndent()
        )
    }

    private val chatSystemInstruction = content {
        text(
            """
            你是一名三甲医院智慧门诊的 AI 导诊助手，使用温和、简洁、清晰的简体中文解答患者的追问（如挂号前准备、症状观察要点、检查注意事项）。
            医院科室包括：
            $departmentGuideText
            严禁给出确诊结论或具体处方药用量；遇到危急症状请明确建议立即就医或拨打 120。每次回复控制在 180 字以内。
            """.trimIndent()
        )
    }

    private val triageSchema = Schema.obj(
        properties = mapOf(
            "urgencyLevel" to Schema.enumeration(
                values = listOf("EMERGENCY", "PRIORITY", "ROUTINE"),
                description = "就诊紧急程度"
            ),
            "urgencyLabel" to Schema.string(description = "如：常规门诊、建议尽快就诊、建议急诊"),
            "recommendedDepartmentId" to Schema.enumeration(
                values = departmentIds,
                description = "推荐科室 ID"
            ),
            "recommendedDepartmentName" to Schema.string(description = "推荐科室中文名称"),
            "alternativeDepartmentId" to Schema.string(
                description = "可选备选科室 ID",
                nullable = true
            ),
            "reasoning" to Schema.string(description = "简洁通俗的推荐理由"),
            "preparationTips" to Schema.array(
                items = Schema.string(),
                description = "就诊前准备建议（3条）"
            ),
            "redFlagWarning" to Schema.string(description = "需立即急诊的危险信号提示"),
            "disclaimer" to Schema.string(description = "简短免责声明"),
        ),
        optionalProperties = listOf("alternativeDepartmentId")
    )

    private fun triageConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = triageSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun chatConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryTriageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = triageConfig(ThinkingLevel.LOW),
            systemInstruction = triageSystemInstruction,
        )
    }

    private val fallbackTriageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = triageConfig(ThinkingLevel.MINIMAL),
            systemInstruction = triageSystemInstruction,
        )
    }

    private val primaryChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = chatConfig(ThinkingLevel.LOW),
            systemInstruction = chatSystemInstruction,
        )
    }

    private val fallbackChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = chatConfig(ThinkingLevel.MINIMAL),
            systemInstruction = chatSystemInstruction,
        )
    }

    private val _triageState = MutableStateFlow<TriageUiState>(TriageUiState.Idle)
    val triageState: StateFlow<TriageUiState> = _triageState.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<TriageChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<TriageChatMessage>> = _chatMessages.asStateFlow()

    private val _isChatBusy = MutableStateFlow(false)
    val isChatBusy: StateFlow<Boolean> = _isChatBusy.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val chatHistory = mutableListOf<Content>()
    private var messageSeq = 0L

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun analyzeSymptoms(symptomText: String) {
        val cleaned = symptomText.trim()
        if (cleaned.isEmpty()) return

        _chatError.value = null
        _chatMessages.value = emptyList()
        chatHistory.clear()

        // 规则层优先：危险信号在调用 AI 前硬拦截
        TriageRuleEngine.checkRedFlags(cleaned)?.let { intercepted ->
            _triageState.value = TriageUiState.Success(intercepted)
            return
        }
        _triageState.value = TriageUiState.Loading

        viewModelScope.launch {
            try {
                val jsonString = runWithFallback(
                    primary = primaryTriageModel,
                    fallback = fallbackTriageModel,
                ) { model ->
                    val buffer = StringBuilder()
                    model.generateContentStream("患者自述症状：$cleaned").collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                        }
                    }
                    buffer.toString()
                }

                if (jsonString.isBlank()) {
                    _triageState.value = TriageUiState.Error("未收到有效的导诊结果，请稍后重试。")
                    return@launch
                }

                val json = JSONObject(jsonString)
                val urgencyRaw = json.optString("urgencyLevel", "ROUTINE")
                val deptId = json.optString("recommendedDepartmentId", "respiratory")
                val matchedDept = HospitalCatalog.departments.firstOrNull { it.id == deptId }
                    ?: HospitalCatalog.departments.first()
                val tipsArray = json.optJSONArray("preparationTips")
                val tips = buildList {
                    if (tipsArray != null) {
                        for (i in 0 until tipsArray.length()) {
                            val tip = tipsArray.optString(i).trim()
                            if (tip.isNotEmpty()) add(tip)
                        }
                    }
                }
                val altDeptId = json.optString("alternativeDepartmentId", "")
                    .takeIf { it.isNotBlank() && it in departmentIds && it != matchedDept.id }

                val result = TriageResult(
                    urgency = TriageUrgency.fromRaw(urgencyRaw),
                    urgencyLabel = json.optString("urgencyLabel", TriageUrgency.fromRaw(urgencyRaw).label),
                    recommendedDepartmentId = matchedDept.id,
                    recommendedDepartmentName = matchedDept.name,
                    alternativeDepartmentId = altDeptId,
                    reasoning = json.optString("reasoning", ""),
                    preparationTips = tips,
                    redFlagWarning = json.optString("redFlagWarning", "如症状持续加重或伴随剧烈疼痛、呼吸困难，请立即前往急诊。"),
                    disclaimer = json.optString("disclaimer", "AI 导诊结果仅供参考，不替代执业医师的面对面诊断。"),
                )

                chatHistory.add(content("user") { text("我的症状是：$cleaned") })
                chatHistory.add(
                    content("model") {
                        text("已初步建议您前往${result.recommendedDepartmentName}（${result.urgencyLabel}）。原因：${result.reasoning}")
                    }
                )
                _triageState.value = TriageUiState.Success(result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI triage timed out; rule fallback", e)
                _triageState.value = TriageUiState.Success(TriageRuleEngine.fallback(cleaned))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI triage failed; rule fallback", e)
                _triageState.value = TriageUiState.Success(TriageRuleEngine.fallback(cleaned))
            }
        }
    }

    fun sendFollowUp(question: String) {
        val cleaned = question.trim()
        if (cleaned.isEmpty() || _isChatBusy.value) return

        // 追问同样过红旗检查
        TriageRuleEngine.checkRedFlags(cleaned)?.let { intercepted ->
            _triageState.value = TriageUiState.Success(intercepted)
            return
        }

        val userMsgId = "msg_${++messageSeq}"
        val assistantMsgId = "msg_${++messageSeq}"
        _chatError.value = null
        _isChatBusy.value = true
        _chatMessages.value = _chatMessages.value + listOf(
            TriageChatMessage(id = userMsgId, fromUser = true, text = cleaned),
            TriageChatMessage(id = assistantMsgId, fromUser = false, text = "", streaming = true),
        )

        viewModelScope.launch {
            try {
                val replyText = runWithFallback(
                    primary = primaryChatModel,
                    fallback = fallbackChatModel,
                ) { model ->
                    val chat = model.startChat(history = chatHistory.toList())
                    val buffer = StringBuilder()
                    chat.sendMessageStream(cleaned).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                            updateAssistantMessage(assistantMsgId, buffer.toString(), streaming = true)
                        }
                    }
                    buffer.toString()
                }

                if (replyText.isNotBlank()) {
                    chatHistory.add(content("user") { text(cleaned) })
                    chatHistory.add(content("model") { text(replyText) })
                    updateAssistantMessage(assistantMsgId, replyText, streaming = false)
                } else {
                    removeMessage(assistantMsgId)
                    _chatError.value = "未收到回复，请重试。"
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI follow-up timed out", e)
                removeMessage(assistantMsgId)
                _chatError.value = "回复超时，请稍后重试。"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI follow-up failed", e)
                removeMessage(assistantMsgId)
                _chatError.value = e.localizedMessage ?: "追问失败，请稍后重试。"
            } finally {
                _isChatBusy.value = false
            }
        }
    }

    fun reset() {
        _triageState.value = TriageUiState.Idle
        _chatMessages.value = emptyList()
        _chatError.value = null
        chatHistory.clear()
    }

    private fun updateAssistantMessage(id: String, text: String, streaming: Boolean) {
        _chatMessages.value = _chatMessages.value.map { msg ->
            if (msg.id == id) msg.copy(text = text, streaming = streaming) else msg
        }
    }

    private fun removeMessage(id: String) {
        _chatMessages.value = _chatMessages.value.filterNot { it.id == id }
    }
}
