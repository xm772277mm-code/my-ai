package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class AppWorkspace {
    USER_AI,
    ADMIN_STUDIO,
}

enum class ReasoningMode {
    ZERO_BASE,
    HIGH_THINKING,
    SEARCH_GROUNDED;

    companion object {
        fun fromRaw(raw: String): ReasoningMode =
            entries.firstOrNull { it.name == raw } ?: ZERO_BASE
    }
}

enum class NodeType {
    ROOT,
    BRANCH;

    companion object {
        fun fromRaw(raw: String): NodeType =
            entries.firstOrNull { it.name == raw } ?: ROOT
    }
}

enum class SourceType {
    TEXT,
    FILE;

    companion object {
        fun fromRaw(raw: String): SourceType =
            entries.firstOrNull { it.name == raw } ?: TEXT
    }
}

@Keep
@IgnoreExtraProperties
data class KnowledgeNode(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val content: String = "",
    val domain: String = "عام",
    val nodeType: String = NodeType.ROOT.name,
    val parentNodeId: String = "",
    val branchRelation: String = "",
    val sourceId: String = "manual",
    val sourceName: String = "نص مباشر",
    val keywords: List<String> = emptyList(),
    val depth: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val safeNodeType: NodeType get() = NodeType.fromRaw(nodeType)
}

@Keep
@IgnoreExtraProperties
data class TeachingSource(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val sourceType: String = SourceType.TEXT.name,
    val fileName: String = "",
    val rawContent: String = "",
    val extractedCount: Long = 0L,
    val branchedCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val safeSourceType: SourceType get() = SourceType.fromRaw(sourceType)
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sender: String = "USER",
    val text: String = "",
    val reasoningMode: String = ReasoningMode.ZERO_BASE.name,
    val usedNodeTitles: List<String> = emptyList(),
    val branchedInsights: List<String> = emptyList(),
    val groundingSources: List<String> = emptyList(),
    val thoughtSummary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val safeReasoningMode: ReasoningMode get() = ReasoningMode.fromRaw(reasoningMode)
}

@Keep
@IgnoreExtraProperties
data class BrainConfig(
    @DocumentId val id: String = "",
    val userId: String = "",
    val modelName: String = "نواة الصفري v1",
    val strictZeroMode: Boolean = true,
    val systemPersona: String = "تعلم من النصوص بمرونة وفرّع المفاهيم المنطقية دون أتمتة حرفية جامدة.",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

enum class RestoreMode {
    REPLACE,
    MERGE,
}

@Keep
@IgnoreExtraProperties
data class BrainBackup(
    @DocumentId val id: String = "",
    val userId: String = "",
    val label: String = "",
    val notes: String = "",
    val modelName: String = "نواة الصفري v1",
    val strictZeroMode: Boolean = true,
    val systemPersona: String = "",
    val nodeCount: Long = 0L,
    val sourceCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

