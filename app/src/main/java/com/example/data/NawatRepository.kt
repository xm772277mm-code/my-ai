package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

data class BackupFileBundle(
    val modelName: String,
    val strictZeroMode: Boolean,
    val systemPersona: String,
    val nodes: List<KnowledgeNode>,
    val sources: List<TeachingSource>,
)

class NawatRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول عبر Google للوصول إلى الخادم السحابي.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    fun observeKnowledgeNodes(userId: String): Flow<List<KnowledgeNode>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/knowledge_nodes"
        emitAll(
            userDoc(userId).collection("knowledge_nodes")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        KnowledgeNode::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeTeachingSources(userId: String): Flow<List<TeachingSource>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/teaching_sources"
        emitAll(
            userDoc(userId).collection("teaching_sources")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TeachingSource::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeChatMessages(userId: String): Flow<List<ChatMessage>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/chat_messages"
        emitAll(
            userDoc(userId).collection("chat_messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeBrainConfig(userId: String): Flow<BrainConfig> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/brain_settings/default"
        emitAll(
            userDoc(userId).collection("brain_settings").document("default")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            BrainConfig::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: BrainConfig(userId = userId)
                    } else {
                        BrainConfig(userId = userId)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeBrainBackups(userId: String): Flow<List<BrainBackup>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/brain_backups"
        emitAll(
            userDoc(userId).collection("brain_backups")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BrainBackup::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveBrainConfig(
        userId: String,
        modelName: String,
        strictZeroMode: Boolean,
        systemPersona: String,
    ): Result<Unit> {
        val docPath = "users/$userId/brain_settings/default"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            upsertBrainConfig(uid, modelName, strictZeroMode, systemPersona)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun upsertBrainConfig(
        uid: String,
        modelName: String,
        strictZeroMode: Boolean,
        systemPersona: String,
    ) {
        val safeName = modelName.trim().take(60).ifBlank { "نواة الصفري v1" }
        val safePersona = systemPersona.trim().take(1000)
        val docRef = userDoc(uid).collection("brain_settings").document("default")
        val existing = docRef.get().await()
        if (existing.exists()) {
            docRef.update(
                mapOf(
                    "modelName" to safeName,
                    "strictZeroMode" to strictZeroMode,
                    "systemPersona" to safePersona,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } else {
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "modelName" to safeName,
                    "strictZeroMode" to strictZeroMode,
                    "systemPersona" to safePersona,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }
    }

    suspend fun saveLearnedLesson(
        userId: String,
        title: String,
        sourceType: SourceType,
        fileName: String,
        rawContent: String,
        rootNodesWithBranches: List<Pair<KnowledgeNode, List<KnowledgeNode>>>,
    ): Result<Pair<Int, Int>> {
        val basePath = "users/$userId/teaching_sources"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }

            val safeTitle = title.trim().take(140).ifBlank { "درس معرفي" }
            val safeFileName = fileName.trim().take(180)
            val safeRaw = rawContent.trim().take(25000)
            require(safeRaw.isNotEmpty()) { "المحتوى التعليمي فارغ." }

            val sourceRef = userDoc(uid).collection("teaching_sources").document()
            val sourceId = sourceRef.id
            val nodesCol = userDoc(uid).collection("knowledge_nodes")

            val rootCount = rootNodesWithBranches.size.coerceAtMost(100)
            var branchCount = 0

            val writes = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()
            writes += sourceRef to mapOf(
                "userId" to uid,
                "title" to safeTitle,
                "sourceType" to sourceType.name,
                "fileName" to safeFileName,
                "rawContent" to safeRaw,
                "extractedCount" to rootCount.toLong(),
                "branchedCount" to 0L, // updated below before commit
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )

            for ((root, branches) in rootNodesWithBranches) {
                val rootRef = nodesCol.document()
                val rootId = rootRef.id
                writes += rootRef to buildNodeCreateMap(
                    uid = uid,
                    node = root.copy(
                        nodeType = NodeType.ROOT.name,
                        parentNodeId = "",
                        branchRelation = "",
                        sourceId = sourceId,
                        sourceName = safeFileName.ifBlank { safeTitle }.take(120),
                        depth = 0L,
                    )
                )

                for (branch in branches) {
                    if (branchCount >= 200) break
                    val branchRef = nodesCol.document()
                    writes += branchRef to buildNodeCreateMap(
                        uid = uid,
                        node = branch.copy(
                            nodeType = NodeType.BRANCH.name,
                            parentNodeId = rootId,
                            sourceId = sourceId,
                            sourceName = safeFileName.ifBlank { safeTitle }.take(120),
                            depth = 1L,
                        )
                    )
                    branchCount++
                }
            }

            writes[0] = sourceRef to mapOf(
                "userId" to uid,
                "title" to safeTitle,
                "sourceType" to sourceType.name,
                "fileName" to safeFileName,
                "rawContent" to safeRaw,
                "extractedCount" to rootCount.toLong(),
                "branchedCount" to branchCount.toLong(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )

            commitWritesInChunks(writes)
            Result.success(rootCount to branchCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, basePath)
            Result.failure(e)
        }
    }

    suspend fun addBranchesToNode(
        userId: String,
        parentNode: KnowledgeNode,
        branches: List<KnowledgeNode>,
    ): Result<Int> {
        val path = "users/$userId/knowledge_nodes"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(parentNode.id.isNotBlank()) { "Parent node ID required" }

            val nextDepth = (parentNode.depth + 1L).coerceIn(1L, 5L)
            val nodesCol = userDoc(uid).collection("knowledge_nodes")
            val writes = branches.take(20).map { branch ->
                nodesCol.document() to buildNodeCreateMap(
                    uid = uid,
                    node = branch.copy(
                        nodeType = NodeType.BRANCH.name,
                        parentNodeId = parentNode.id,
                        sourceId = parentNode.sourceId.ifBlank { "branched" },
                        sourceName = "تفريع: ${parentNode.title}".take(120),
                        depth = nextDepth,
                    )
                )
            }
            commitWritesInChunks(writes)
            Result.success(writes.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateKnowledgeNode(
        userId: String,
        nodeId: String,
        title: String,
        content: String,
        domain: String,
        branchRelation: String,
        keywords: List<String>,
    ): Result<Unit> {
        val docPath = "users/$userId/knowledge_nodes/$nodeId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(nodeId.isNotBlank()) { "Node ID must not be blank" }

            val safeTitle = title.trim().take(120).ifBlank { "مفهوم" }
            val safeContent = content.trim().take(4000).ifBlank { safeTitle }
            val safeDomain = domain.trim().take(60).ifBlank { "عام" }
            val safeRelation = branchRelation.trim().take(80)
            val safeKeywords = keywords.map { it.trim().take(40) }.filter { it.isNotEmpty() }.take(12)

            userDoc(uid).collection("knowledge_nodes").document(nodeId)
                .update(
                    mapOf(
                        "title" to safeTitle,
                        "content" to safeContent,
                        "domain" to safeDomain,
                        "branchRelation" to safeRelation,
                        "keywords" to safeKeywords,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteKnowledgeNodeAndChildren(
        userId: String,
        nodeId: String,
        allNodes: List<KnowledgeNode>,
    ): Result<Unit> {
        val docPath = "users/$userId/knowledge_nodes/$nodeId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(nodeId.isNotBlank()) { "Node ID must not be blank" }

            val toDelete = (collectDescendantIds(nodeId, allNodes) + nodeId).distinct()
            val nodesCol = userDoc(uid).collection("knowledge_nodes")
            deleteRefsInChunks(toDelete.map { nodesCol.document(it) })
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTeachingSource(userId: String, sourceId: String): Result<Unit> {
        val docPath = "users/$userId/teaching_sources/$sourceId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(sourceId.isNotBlank()) { "Source ID required" }
            userDoc(uid).collection("teaching_sources").document(sourceId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addChatMessage(userId: String, message: ChatMessage): Result<Unit> {
        val path = "users/$userId/chat_messages"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val docRef = userDoc(uid).collection("chat_messages").document()
            val payload = mapOf(
                "userId" to uid,
                "sender" to if (message.sender == "AI") "AI" else "USER",
                "text" to message.text.trim().take(15000).ifBlank { "..." },
                "reasoningMode" to message.safeReasoningMode.name,
                "usedNodeTitles" to message.usedNodeTitles.map { it.take(120) }.take(15),
                "branchedInsights" to message.branchedInsights.map { it.take(200) }.take(10),
                "groundingSources" to message.groundingSources.map { it.take(400) }.take(10),
                "thoughtSummary" to message.thoughtSummary.trim().take(4000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun clearChatHistory(userId: String, messages: List<ChatMessage>): Result<Unit> {
        val path = "users/$userId/chat_messages"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val col = userDoc(uid).collection("chat_messages")
            val refs = messages.map { it.id }.filter { it.isNotBlank() }.map { col.document(it) }
            deleteRefsInChunks(refs)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun resetToZeroState(
        userId: String,
        nodes: List<KnowledgeNode>,
        sources: List<TeachingSource>,
        messages: List<ChatMessage>,
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val refs = buildList {
                nodes.filter { it.id.isNotBlank() }.forEach {
                    add(userDoc(uid).collection("knowledge_nodes").document(it.id))
                }
                sources.filter { it.id.isNotBlank() }.forEach {
                    add(userDoc(uid).collection("teaching_sources").document(it.id))
                }
                messages.filter { it.id.isNotBlank() }.forEach {
                    add(userDoc(uid).collection("chat_messages").document(it.id))
                }
            }
            deleteRefsInChunks(refs)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Cloud Backup & Restore Operations ---

    suspend fun createCloudBackup(
        userId: String,
        label: String,
        notes: String,
        config: BrainConfig,
        nodes: List<KnowledgeNode>,
        sources: List<TeachingSource>,
    ): Result<Unit> {
        val path = "users/$userId/brain_backups"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }

            val safeLabel = label.trim().take(120).ifBlank { "نسخة احتياطية" }
            val safeNotes = notes.trim().take(400)
            val limitedNodes = nodes.take(500)
            val limitedSources = sources.take(200)

            val backupRef = userDoc(uid).collection("brain_backups").document()
            val backupMap = mapOf(
                "userId" to uid,
                "label" to safeLabel,
                "notes" to safeNotes,
                "modelName" to config.modelName.trim().take(60).ifBlank { "نواة الصفري v1" },
                "strictZeroMode" to config.strictZeroMode,
                "systemPersona" to config.systemPersona.trim().take(1000),
                "nodeCount" to limitedNodes.size.toLong(),
                "sourceCount" to limitedSources.size.toLong(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )

            val writes = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()
            writes += backupRef to backupMap

            val nodesSubCol = backupRef.collection("nodes")
            limitedNodes.forEach { node ->
                val targetRef = if (isSafeDocId(node.id)) nodesSubCol.document(node.id) else nodesSubCol.document()
                writes += targetRef to buildNodeCreateMap(uid, node)
            }

            val sourcesSubCol = backupRef.collection("sources")
            limitedSources.forEach { src ->
                val targetRef = if (isSafeDocId(src.id)) sourcesSubCol.document(src.id) else sourcesSubCol.document()
                writes += targetRef to buildSourceCreateMap(uid, src)
            }

            commitWritesInChunks(writes)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun restoreFromCloudBackup(
        userId: String,
        backup: BrainBackup,
        currentNodes: List<KnowledgeNode>,
        currentSources: List<TeachingSource>,
        mode: RestoreMode,
    ): Result<Pair<Int, Int>> {
        val path = "users/$userId/brain_backups/${backup.id}"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(backup.id.isNotBlank()) { "معرف النسخة الاحتياطية غير صالح." }

            val backupRef = userDoc(uid).collection("brain_backups").document(backup.id)
            val backedNodes = backupRef.collection("nodes").get().await()
                .toObjects(KnowledgeNode::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val backedSources = backupRef.collection("sources").get().await()
                .toObjects(TeachingSource::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

            val bundle = BackupFileBundle(
                modelName = backup.modelName,
                strictZeroMode = backup.strictZeroMode,
                systemPersona = backup.systemPersona,
                nodes = backedNodes,
                sources = backedSources,
            )

            applyRestoredBundle(
                uid = uid,
                bundle = bundle,
                currentNodes = currentNodes,
                currentSources = currentSources,
                mode = mode,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun restoreFromFileBundle(
        userId: String,
        bundle: BackupFileBundle,
        currentNodes: List<KnowledgeNode>,
        currentSources: List<TeachingSource>,
        mode: RestoreMode,
    ): Result<Pair<Int, Int>> {
        val path = "users/$userId/knowledge_nodes"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            applyRestoredBundle(
                uid = uid,
                bundle = bundle,
                currentNodes = currentNodes,
                currentSources = currentSources,
                mode = mode,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudBackup(userId: String, backupId: String): Result<Unit> {
        val path = "users/$userId/brain_backups/$backupId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(backupId.isNotBlank()) { "معرف النسخة مطلوب." }

            val backupRef = userDoc(uid).collection("brain_backups").document(backupId)
            val nodeSnaps = backupRef.collection("nodes").get().await()
            val sourceSnaps = backupRef.collection("sources").get().await()

            val refs = buildList {
                nodeSnaps.documents.forEach { add(it.reference) }
                sourceSnaps.documents.forEach { add(it.reference) }
                add(backupRef)
            }
            deleteRefsInChunks(refs)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun exportBackupToJson(
        config: BrainConfig,
        nodes: List<KnowledgeNode>,
        sources: List<TeachingSource>,
    ): String {
        val root = JSONObject().apply {
            put("version", 1)
            put("modelName", config.modelName)
            put("strictZeroMode", config.strictZeroMode)
            put("systemPersona", config.systemPersona)
            put("nodes", JSONArray().apply {
                nodes.forEach { node ->
                    put(JSONObject().apply {
                        put("id", node.id)
                        put("title", node.title)
                        put("content", node.content)
                        put("domain", node.domain)
                        put("nodeType", node.safeNodeType.name)
                        put("parentNodeId", node.parentNodeId)
                        put("branchRelation", node.branchRelation)
                        put("sourceId", node.sourceId)
                        put("sourceName", node.sourceName)
                        put("keywords", JSONArray(node.keywords))
                        put("depth", node.depth)
                    })
                }
            })
            put("sources", JSONArray().apply {
                sources.forEach { src ->
                    put(JSONObject().apply {
                        put("id", src.id)
                        put("title", src.title)
                        put("sourceType", src.safeSourceType.name)
                        put("fileName", src.fileName)
                        put("rawContent", src.rawContent)
                        put("extractedCount", src.extractedCount)
                        put("branchedCount", src.branchedCount)
                    })
                }
            })
        }
        return root.toString(2)
    }

    fun parseBackupFromJson(jsonText: String): Result<BackupFileBundle> {
        return try {
            val root = JSONObject(jsonText)
            val modelName = root.optString("modelName", "نواة الصفري v1").ifBlank { "نواة الصفري v1" }
            val strictZeroMode = root.optBoolean("strictZeroMode", true)
            val systemPersona = root.optString("systemPersona", "")

            val nodesJson = root.optJSONArray("nodes") ?: JSONArray()
            val nodes = buildList {
                for (i in 0 until nodesJson.length()) {
                    val obj = nodesJson.optJSONObject(i) ?: continue
                    val title = obj.optString("title").trim()
                    val content = obj.optString("content").trim()
                    if (title.isBlank() || content.isBlank()) continue
                    val kwArray = obj.optJSONArray("keywords")
                    val keywords = buildList {
                        if (kwArray != null) {
                            for (k in 0 until kwArray.length()) {
                                val v = kwArray.optString(k).trim()
                                if (v.isNotEmpty()) add(v)
                            }
                        }
                    }
                    add(
                        KnowledgeNode(
                            id = obj.optString("id"),
                            title = title,
                            content = content,
                            domain = obj.optString("domain", "عام").ifBlank { "عام" },
                            nodeType = NodeType.fromRaw(obj.optString("nodeType")).name,
                            parentNodeId = obj.optString("parentNodeId"),
                            branchRelation = obj.optString("branchRelation"),
                            sourceId = obj.optString("sourceId", "restored").ifBlank { "restored" },
                            sourceName = obj.optString("sourceName", "نسخة مستعادة").ifBlank { "نسخة مستعادة" },
                            keywords = keywords,
                            depth = obj.optLong("depth", 0L).coerceIn(0L, 5L),
                        )
                    )
                }
            }

            val sourcesJson = root.optJSONArray("sources") ?: JSONArray()
            val sources = buildList {
                for (i in 0 until sourcesJson.length()) {
                    val obj = sourcesJson.optJSONObject(i) ?: continue
                    val title = obj.optString("title").trim()
                    val raw = obj.optString("rawContent").trim()
                    if (title.isBlank() || raw.isBlank()) continue
                    add(
                        TeachingSource(
                            id = obj.optString("id"),
                            title = title,
                            sourceType = SourceType.fromRaw(obj.optString("sourceType")).name,
                            fileName = obj.optString("fileName"),
                            rawContent = raw,
                            extractedCount = obj.optLong("extractedCount", 0L).coerceIn(0L, 100L),
                            branchedCount = obj.optLong("branchedCount", 0L).coerceIn(0L, 200L),
                        )
                    )
                }
            }

            if (nodes.isEmpty() && sources.isEmpty()) {
                return Result.failure(IllegalArgumentException("ملف النسخة الاحتياطية لا يحتوي على عقد معرفة أو دروس صالحة."))
            }

            Result.success(
                BackupFileBundle(
                    modelName = modelName,
                    strictZeroMode = strictZeroMode,
                    systemPersona = systemPersona,
                    nodes = nodes,
                    sources = sources,
                )
            )
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("ملف النسخة الاحتياطية غير صالح: ${e.localizedMessage}"))
        }
    }

    private suspend fun applyRestoredBundle(
        uid: String,
        bundle: BackupFileBundle,
        currentNodes: List<KnowledgeNode>,
        currentSources: List<TeachingSource>,
        mode: RestoreMode,
    ): Result<Pair<Int, Int>> {
        val nodesCol = userDoc(uid).collection("knowledge_nodes")
        val sourcesCol = userDoc(uid).collection("teaching_sources")

        if (mode == RestoreMode.REPLACE) {
            val toDelete = buildList {
                currentNodes.filter { it.id.isNotBlank() }.forEach { add(nodesCol.document(it.id)) }
                currentSources.filter { it.id.isNotBlank() }.forEach { add(sourcesCol.document(it.id)) }
            }
            deleteRefsInChunks(toDelete)
            upsertBrainConfig(uid, bundle.modelName, bundle.strictZeroMode, bundle.systemPersona)
        }

        // Remap IDs cleanly (preserves tree parentNodeId relationships in both REPLACE and MERGE)
        val sourceIdMap = mutableMapOf<String, String>()
        val sourceWrites = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()

        bundle.sources.forEach { src ->
            val targetRef = if (mode == RestoreMode.REPLACE && isSafeDocId(src.id)) {
                sourcesCol.document(src.id)
            } else {
                sourcesCol.document()
            }
            if (src.id.isNotBlank()) {
                sourceIdMap[src.id] = targetRef.id
            }
            sourceWrites += targetRef to buildSourceCreateMap(uid, src)
        }

        val nodeIdMap = mutableMapOf<String, String>()
        val nodeTargetRefs = bundle.nodes.map { node ->
            val targetRef = if (mode == RestoreMode.REPLACE && isSafeDocId(node.id)) {
                nodesCol.document(node.id)
            } else {
                nodesCol.document()
            }
            if (node.id.isNotBlank()) {
                nodeIdMap[node.id] = targetRef.id
            }
            node to targetRef
        }

        val nodeWrites = nodeTargetRefs.map { (node, targetRef) ->
            val remappedParent = if (node.parentNodeId.isBlank()) {
                ""
            } else {
                nodeIdMap[node.parentNodeId] ?: if (mode == RestoreMode.REPLACE) node.parentNodeId else ""
            }
            val remappedSource = sourceIdMap[node.sourceId] ?: node.sourceId.ifBlank { "restored" }
            targetRef to buildNodeCreateMap(
                uid = uid,
                node = node.copy(
                    parentNodeId = remappedParent,
                    sourceId = remappedSource,
                )
            )
        }

        commitWritesInChunks(sourceWrites + nodeWrites)
        return Result.success(nodeWrites.size to sourceWrites.size)
    }

    private fun isSafeDocId(id: String): Boolean {
        return id.isNotBlank() && id.length <= 128 && id.matches(Regex("^[a-zA-Z0-9_\\-]+$"))
    }

    private suspend fun commitWritesInChunks(writes: List<Pair<DocumentReference, Map<String, Any>>>) {
        if (writes.isEmpty()) return
        writes.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { (ref, data) -> batch.set(ref, data) }
            batch.commit().await()
        }
    }

    private suspend fun deleteRefsInChunks(refs: List<DocumentReference>) {
        if (refs.isEmpty()) return
        refs.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { ref -> batch.delete(ref) }
            batch.commit().await()
        }
    }

    private fun buildNodeCreateMap(uid: String, node: KnowledgeNode): Map<String, Any> {
        return mapOf(
            "userId" to uid,
            "title" to node.title.trim().take(120).ifBlank { "مفهوم معرفي" },
            "content" to node.content.trim().take(4000).ifBlank { node.title.trim().take(120).ifBlank { "محتوى معرفي" } },
            "domain" to node.domain.trim().take(60).ifBlank { "عام" },
            "nodeType" to node.safeNodeType.name,
            "parentNodeId" to node.parentNodeId.trim().take(128),
            "branchRelation" to node.branchRelation.trim().take(80),
            "sourceId" to node.sourceId.trim().take(128).ifBlank { "manual" },
            "sourceName" to node.sourceName.trim().take(120).ifBlank { "نص مباشر" },
            "keywords" to node.keywords.map { it.trim().take(40) }.filter { it.isNotEmpty() }.take(12),
            "depth" to node.depth.coerceIn(0L, 5L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
    }

    private fun buildSourceCreateMap(uid: String, src: TeachingSource): Map<String, Any> {
        return mapOf(
            "userId" to uid,
            "title" to src.title.trim().take(140).ifBlank { "درس معرفي" },
            "sourceType" to src.safeSourceType.name,
            "fileName" to src.fileName.trim().take(180),
            "rawContent" to src.rawContent.trim().take(25000).ifBlank { src.title.trim().take(140).ifBlank { "محتوى" } },
            "extractedCount" to src.extractedCount.coerceIn(0L, 100L),
            "branchedCount" to src.branchedCount.coerceIn(0L, 200L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
    }

    private fun collectDescendantIds(parentId: String, allNodes: List<KnowledgeNode>): List<String> {
        val children = allNodes.filter { it.parentNodeId == parentId }.map { it.id }
        return children + children.flatMap { collectDescendantIds(it, allNodes) }
    }
}
