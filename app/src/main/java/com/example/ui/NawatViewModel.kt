package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.NawatAiEngine
import com.example.data.AppWorkspace
import com.example.data.BrainBackup
import com.example.data.BrainConfig
import com.example.data.ChatMessage
import com.example.data.KnowledgeNode
import com.example.data.NawatRepository
import com.example.data.ReasoningMode
import com.example.data.RestoreMode
import com.example.data.SourceType
import com.example.data.TeachingSource
import com.example.data.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AdminSection {
    TEACH,
    TREE,
    CLOUD,
}

sealed interface ActionFeedback {
    data object Idle : ActionFeedback
    data class Busy(val message: String) : ActionFeedback
    data class Success(val message: String) : ActionFeedback
    data class Error(val message: String) : ActionFeedback
}

class NawatViewModel(
    private val repository: NawatRepository,
    private val aiEngine: NawatAiEngine,
    private val currentUserId: String,
) : ViewModel() {

    private companion object {
        const val TAG = "NawatVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }

    val knowledgeNodesState: StateFlow<UiState<List<KnowledgeNode>>> =
        repository.observeKnowledgeNodes(currentUserId)
            .map<List<KnowledgeNode>, UiState<List<KnowledgeNode>>> { UiState.Success(it) }
            .catch { error -> emit(mapFlowError("تعذر تحميل شجرة المعرفة السحابية", error)) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val teachingSourcesState: StateFlow<UiState<List<TeachingSource>>> =
        repository.observeTeachingSources(currentUserId)
            .map<List<TeachingSource>, UiState<List<TeachingSource>>> { UiState.Success(it) }
            .catch { error -> emit(mapFlowError("تعذر تحميل سجل الدروس", error)) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val chatMessagesState: StateFlow<UiState<List<ChatMessage>>> =
        repository.observeChatMessages(currentUserId)
            .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
            .catch { error -> emit(mapFlowError("تعذر تحميل المحادثة", error)) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val brainConfigState: StateFlow<UiState<BrainConfig>> =
        repository.observeBrainConfig(currentUserId)
            .map<BrainConfig, UiState<BrainConfig>> { UiState.Success(it) }
            .catch { error -> emit(mapFlowError("تعذر تحميل إعدادات النواة", error)) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val brainBackupsState: StateFlow<UiState<List<BrainBackup>>> =
        repository.observeBrainBackups(currentUserId)
            .map<List<BrainBackup>, UiState<List<BrainBackup>>> { UiState.Success(it) }
            .catch { error -> emit(mapFlowError("تعذر تحميل النسخ الاحتياطية السحابية", error)) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val _workspace = MutableStateFlow(AppWorkspace.USER_AI)
    val workspace: StateFlow<AppWorkspace> = _workspace.asStateFlow()

    private val _adminSection = MutableStateFlow(AdminSection.TEACH)
    val adminSection: StateFlow<AdminSection> = _adminSection.asStateFlow()

    private val _useHighThinking = MutableStateFlow(true)
    val useHighThinking: StateFlow<Boolean> = _useHighThinking.asStateFlow()

    private val _useGoogleSearch = MutableStateFlow(false)
    val useGoogleSearch: StateFlow<Boolean> = _useGoogleSearch.asStateFlow()

    private val _chatBusy = MutableStateFlow(false)
    val chatBusy: StateFlow<Boolean> = _chatBusy.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _teachFeedback = MutableStateFlow<ActionFeedback>(ActionFeedback.Idle)
    val teachFeedback: StateFlow<ActionFeedback> = _teachFeedback.asStateFlow()

    private val _expandingNodeId = MutableStateFlow<String?>(null)
    val expandingNodeId: StateFlow<String?> = _expandingNodeId.asStateFlow()

    private val _treeFeedback = MutableStateFlow<ActionFeedback>(ActionFeedback.Idle)
    val treeFeedback: StateFlow<ActionFeedback> = _treeFeedback.asStateFlow()

    private val _cloudFeedback = MutableStateFlow<ActionFeedback>(ActionFeedback.Idle)
    val cloudFeedback: StateFlow<ActionFeedback> = _cloudFeedback.asStateFlow()

    private val _backupFeedback = MutableStateFlow<ActionFeedback>(ActionFeedback.Idle)
    val backupFeedback: StateFlow<ActionFeedback> = _backupFeedback.asStateFlow()

    fun selectWorkspace(target: AppWorkspace) {
        _workspace.value = target
    }

    fun selectAdminSection(section: AdminSection) {
        _adminSection.value = section
    }

    fun toggleHighThinking(enabled: Boolean) {
        _useHighThinking.value = enabled
        if (enabled) _useGoogleSearch.value = false
    }

    fun toggleGoogleSearch(enabled: Boolean) {
        _useGoogleSearch.value = enabled
        if (enabled) _useHighThinking.value = false
    }

    fun dismissChatError() {
        _chatError.value = null
    }

    fun dismissTeachFeedback() {
        _teachFeedback.value = ActionFeedback.Idle
    }

    fun dismissTreeFeedback() {
        _treeFeedback.value = ActionFeedback.Idle
    }

    fun dismissCloudFeedback() {
        _cloudFeedback.value = ActionFeedback.Idle
    }

    fun dismissBackupFeedback() {
        _backupFeedback.value = ActionFeedback.Idle
    }

    fun sendUserQuestion(rawQuestion: String) {
        val question = rawQuestion.trim()
        if (question.isBlank() || _chatBusy.value) return

        val nodes = (knowledgeNodesState.value as? UiState.Success)?.data.orEmpty()
        val history = (chatMessagesState.value as? UiState.Success)?.data.orEmpty()
        val config = (brainConfigState.value as? UiState.Success)?.data ?: BrainConfig(userId = currentUserId)
        val highThinking = _useHighThinking.value
        val googleSearch = _useGoogleSearch.value

        val mode = when {
            googleSearch -> ReasoningMode.SEARCH_GROUNDED
            highThinking -> ReasoningMode.HIGH_THINKING
            else -> ReasoningMode.ZERO_BASE
        }

        viewModelScope.launch {
            _chatBusy.value = true
            _chatError.value = null
            try {
                val userSaveResult = repository.addChatMessage(
                    userId = currentUserId,
                    message = ChatMessage(
                        userId = currentUserId,
                        sender = "USER",
                        text = question,
                        reasoningMode = mode.name,
                    )
                )
                if (userSaveResult.isFailure) {
                    _chatError.value = userSaveResult.exceptionOrNull()?.localizedMessage
                        ?: "تعذر حفظ الرسالة على الخادم السحابي."
                    return@launch
                }

                val aiResult = aiEngine.askUserAi(
                    question = question,
                    learnedNodes = nodes,
                    recentHistory = history,
                    brainConfig = config,
                    useHighThinking = highThinking,
                    useGoogleSearch = googleSearch,
                )

                aiResult.onSuccess { answer ->
                    val saveAiResult = repository.addChatMessage(
                        userId = currentUserId,
                        message = ChatMessage(
                            userId = currentUserId,
                            sender = "AI",
                            text = answer.text,
                            reasoningMode = answer.reasoningMode.name,
                            usedNodeTitles = answer.usedNodeTitles,
                            branchedInsights = answer.branchedInsights,
                            groundingSources = answer.groundingSources,
                            thoughtSummary = answer.thoughtSummary,
                        )
                    )
                    if (saveAiResult.isFailure) {
                        _chatError.value = saveAiResult.exceptionOrNull()?.localizedMessage
                            ?: "تم توليد الرد لكن تعذر حفظه في السحابة."
                    }
                }.onFailure { err ->
                    _chatError.value = err.localizedMessage ?: "حدث خطأ أثناء استجابة الذكاء الاصطناعي."
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _chatBusy.value = false
            }
        }
    }

    fun teachLesson(
        titleHint: String,
        rawText: String,
        sourceType: SourceType,
        fileName: String,
        autoBranch: Boolean,
    ) {
        val cleaned = rawText.trim()
        if (cleaned.isEmpty()) {
            _teachFeedback.value = ActionFeedback.Error("يرجى إدخال نص أو اختيار ملف نصي أولاً.")
            return
        }

        val existingNodes = (knowledgeNodesState.value as? UiState.Success)?.data.orEmpty()

        viewModelScope.launch {
            _teachFeedback.value = ActionFeedback.Busy("جارٍ التحليل والتفريع العميق وحفظ المعرفة في السحابة...")
            try {
                val analysisResult = aiEngine.teachAndBranch(
                    titleHint = titleHint,
                    rawText = cleaned,
                    existingNodes = existingNodes,
                    autoBranch = autoBranch,
                )

                analysisResult.onSuccess { (resolvedTitle, nodeTreePairs) ->
                    val saveResult = repository.saveLearnedLesson(
                        userId = currentUserId,
                        title = resolvedTitle,
                        sourceType = sourceType,
                        fileName = fileName,
                        rawContent = cleaned,
                        rootNodesWithBranches = nodeTreePairs,
                    )
                    saveResult.onSuccess { (roots, branches) ->
                        _teachFeedback.value = ActionFeedback.Success(
                            "تم تعلم $roots مفهوم أساسي وتفريع $branches فرع ذكي وحفظها سحابياً!"
                        )
                    }.onFailure { err ->
                        _teachFeedback.value = ActionFeedback.Error(
                            err.localizedMessage ?: "تعذر حفظ المعرفة على الخادم السحابي."
                        )
                    }
                }.onFailure { err ->
                    _teachFeedback.value = ActionFeedback.Error(
                        err.localizedMessage ?: "تعذر تحليل النص التعليمي."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun expandBranches(node: KnowledgeNode) {
        if (_expandingNodeId.value != null) return
        val allNodes = (knowledgeNodesState.value as? UiState.Success)?.data.orEmpty()

        viewModelScope.launch {
            _expandingNodeId.value = node.id
            _treeFeedback.value = ActionFeedback.Busy("جارٍ التفريع العميق لعقدة '${node.title}'...")
            try {
                val aiResult = aiEngine.expandBranchesForNode(node, allNodes)
                aiResult.onSuccess { newBranches ->
                    val saveResult = repository.addBranchesToNode(currentUserId, node, newBranches)
                    saveResult.onSuccess { count ->
                        _treeFeedback.value = ActionFeedback.Success("تم توليد وحفظ $count تفريعات جديدة في السحابة.")
                    }.onFailure { err ->
                        _treeFeedback.value = ActionFeedback.Error(err.localizedMessage ?: "تعذر حفظ التفريعات.")
                    }
                }.onFailure { err ->
                    _treeFeedback.value = ActionFeedback.Error(err.localizedMessage ?: "تعذر توليد التفريعات.")
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _expandingNodeId.value = null
            }
        }
    }

    fun updateNode(
        node: KnowledgeNode,
        newTitle: String,
        newContent: String,
        newDomain: String,
        newRelation: String,
    ) {
        viewModelScope.launch {
            val result = repository.updateKnowledgeNode(
                userId = currentUserId,
                nodeId = node.id,
                title = newTitle,
                content = newContent,
                domain = newDomain,
                branchRelation = newRelation,
                keywords = node.keywords,
            )
            result.onSuccess {
                _treeFeedback.value = ActionFeedback.Success("تم تحديث العقدة في السحابة.")
            }.onFailure { err ->
                _treeFeedback.value = ActionFeedback.Error(err.localizedMessage ?: "فشل التحديث.")
            }
        }
    }

    fun deleteNode(node: KnowledgeNode) {
        val allNodes = (knowledgeNodesState.value as? UiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            val result = repository.deleteKnowledgeNodeAndChildren(currentUserId, node.id, allNodes)
            result.onSuccess {
                _treeFeedback.value = ActionFeedback.Success("تم حذف العقدة وتفريعاتها من السحابة.")
            }.onFailure { err ->
                _treeFeedback.value = ActionFeedback.Error(err.localizedMessage ?: "فشل الحذف.")
            }
        }
    }

    fun deleteSource(sourceId: String) {
        viewModelScope.launch {
            val result = repository.deleteTeachingSource(currentUserId, sourceId)
            result.onFailure { err ->
                _teachFeedback.value = ActionFeedback.Error(err.localizedMessage ?: "تعذر حذف سجل الدرس.")
            }
        }
    }

    fun saveBrainConfig(modelName: String, strictZeroMode: Boolean, systemPersona: String) {
        viewModelScope.launch {
            _cloudFeedback.value = ActionFeedback.Busy("جارٍ حفظ إعدادات النواة سحابياً...")
            val result = repository.saveBrainConfig(
                userId = currentUserId,
                modelName = modelName,
                strictZeroMode = strictZeroMode,
                systemPersona = systemPersona,
            )
            result.onSuccess {
                _cloudFeedback.value = ActionFeedback.Success("تم تحديث إعدادات الخادم السحابي.")
            }.onFailure { err ->
                _cloudFeedback.value = ActionFeedback.Error(err.localizedMessage ?: "تعذر حفظ الإعدادات.")
            }
        }
    }

    fun clearChatHistory() {
        val messages = (chatMessagesState.value as? UiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            val result = repository.clearChatHistory(currentUserId, messages)
            result.onSuccess {
                _cloudFeedback.value = ActionFeedback.Success("تم مسح سجل المحادثة من السحابة.")
            }.onFailure { err ->
                _cloudFeedback.value = ActionFeedback.Error(err.localizedMessage ?: "تعذر مسح المحادثة.")
            }
        }
    }

    fun resetToZeroState() {
        val nodes = (knowledgeNodesState.value as? UiState.Success)?.data.orEmpty()
        val sources = (teachingSourcesState.value as? UiState.Success)?.data.orEmpty()
        val messages = (chatMessagesState.value as? UiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            _cloudFeedback.value = ActionFeedback.Busy("جارٍ إعادة ضبط النموذج إلى الحالة الصفرية...")
            val result = repository.resetToZeroState(currentUserId, nodes, sources, messages)
            result.onSuccess {
                _cloudFeedback.value = ActionFeedback.Success("عاد النموذج الآن إلى الحالة الصفرية (0 عقد معرفة).")
            }.onFailure { err ->
                _cloudFeedback.value = ActionFeedback.Error(err.localizedMessage ?: "تعذر إعادة الضبط.")
            }
        }
    }

    fun createCloudBackup(label: String, notes: String) {
        val nodes = (knowledgeNodesState.value as? UiState.Success)?.data.orEmpty()
        val sources = (teachingSourcesState.value as? UiState.Success)?.data.orEmpty()
        val config = (brainConfigState.value as? UiState.Success)?.data ?: BrainConfig(userId = currentUserId)

        if (nodes.isEmpty() && sources.isEmpty()) {
            _backupFeedback.value = ActionFeedback.Error("النواة في الحالة الصفرية حالياً؛ علّمها درساً واحداً على الأقل قبل أخذ نسخة احتياطية.")
            return
        }

        viewModelScope.launch {
            _backupFeedback.value = ActionFeedback.Busy("جارٍ حفظ النسخة الاحتياطية على الخادم السحابي...")
            val result = repository.createCloudBackup(
                userId = currentUserId,
                label = label,
                notes = notes,
                config = config,
                nodes = nodes,
                sources = sources,
            )
            result.onSuccess {
                _backupFeedback.value = ActionFeedback.Success("تم حفظ النسخة الاحتياطية '${label.ifBlank { "نسخة احتياطية" }}' (${nodes.size} عقدة، ${sources.size} درس).")
            }.onFailure { err ->
                _backupFeedback.value = ActionFeedback.Error(err.localizedMessage ?: "تعذر حفظ النسخة الاحتياطية.")
            }
        }
    }

    fun restoreCloudBackup(backup: BrainBackup, mode: RestoreMode) {
        val currentNodes = (knowledgeNodesState.value as? UiState.Success)?.data.orEmpty()
        val currentSources = (teachingSourcesState.value as? UiState.Success)?.data.orEmpty()

        viewModelScope.launch {
            val actionLabel = if (mode == RestoreMode.REPLACE) "استبدال المعرفة الحالية" else "دمج المعرفة"
            _backupFeedback.value = ActionFeedback.Busy("جارٍ $actionLabel من النسخة '${backup.label}'...")
            val result = repository.restoreFromCloudBackup(
                userId = currentUserId,
                backup = backup,
                currentNodes = currentNodes,
                currentSources = currentSources,
                mode = mode,
            )
            result.onSuccess { (restoredNodes, restoredSources) ->
                _backupFeedback.value = ActionFeedback.Success(
                    "تمت الاستعادة بنجاح ($restoredNodes عقدة معرفة، $restoredSources درس تعليمي)."
                )
            }.onFailure { err ->
                _backupFeedback.value = ActionFeedback.Error(err.localizedMessage ?: "تعذر استعادة النسخة الاحتياطية.")
            }
        }
    }

    fun deleteCloudBackup(backupId: String) {
        viewModelScope.launch {
            _backupFeedback.value = ActionFeedback.Busy("جارٍ حذف النسخة الاحتياطية...")
            val result = repository.deleteCloudBackup(currentUserId, backupId)
            result.onSuccess {
                _backupFeedback.value = ActionFeedback.Success("تم حذف النسخة الاحتياطية من السحابة.")
            }.onFailure { err ->
                _backupFeedback.value = ActionFeedback.Error(err.localizedMessage ?: "تعذر حذف النسخة.")
            }
        }
    }

    fun buildExportBackupJson(): String {
        val nodes = (knowledgeNodesState.value as? UiState.Success)?.data.orEmpty()
        val sources = (teachingSourcesState.value as? UiState.Success)?.data.orEmpty()
        val config = (brainConfigState.value as? UiState.Success)?.data ?: BrainConfig(userId = currentUserId)
        return repository.exportBackupToJson(config, nodes, sources)
    }

    fun restoreFromFileJson(jsonContent: String, mode: RestoreMode) {
        val currentNodes = (knowledgeNodesState.value as? UiState.Success)?.data.orEmpty()
        val currentSources = (teachingSourcesState.value as? UiState.Success)?.data.orEmpty()

        val parsed = repository.parseBackupFromJson(jsonContent)
        parsed.onFailure { err ->
            _backupFeedback.value = ActionFeedback.Error(err.localizedMessage ?: "ملف النسخة غير صالح.")
            return
        }

        val bundle = parsed.getOrThrow()
        viewModelScope.launch {
            _backupFeedback.value = ActionFeedback.Busy("جارٍ استيراد واستعادة المعرفة من الملف...")
            val result = repository.restoreFromFileBundle(
                userId = currentUserId,
                bundle = bundle,
                currentNodes = currentNodes,
                currentSources = currentSources,
                mode = mode,
            )
            result.onSuccess { (restoredNodes, restoredSources) ->
                _backupFeedback.value = ActionFeedback.Success(
                    "تم استيراد الملف بنجاح ($restoredNodes عقدة معرفة، $restoredSources درس تعليمي)."
                )
            }.onFailure { err ->
                _backupFeedback.value = ActionFeedback.Error(err.localizedMessage ?: "تعذر استيراد النسخة.")
            }
        }
    }

    private fun <T> mapFlowError(fallback: String, error: Throwable): UiState<T> {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, fallback, rootError)
        return UiState.Error(rootError.message ?: fallback)
    }
}
