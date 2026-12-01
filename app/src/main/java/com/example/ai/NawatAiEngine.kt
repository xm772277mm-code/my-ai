package com.example.ai

import android.util.Log
import com.example.data.BrainConfig
import com.example.data.ChatMessage
import com.example.data.KnowledgeNode
import com.example.data.NodeType
import com.example.data.ReasoningMode
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

data class AiChatAnswer(
    val text: String,
    val reasoningMode: ReasoningMode,
    val usedNodeTitles: List<String>,
    val branchedInsights: List<String>,
    val groundingSources: List<String>,
    val thoughtSummary: String,
)

class NawatAiEngine {

    private companion object {
        const val TAG = "NawatAiEngine"
        const val AI_TIMEOUT_MS = 60_000L
        const val MODEL_FAST_ZERO = "gemini-3.8-flash"
        const val MODEL_HIGH_THINKING = "gemini-4-carbon"
        const val MODEL_SEARCH_GROUNDING = "gemini-4-hydrogen"
    }

    private val chatResponseSchema = Schema.obj(
        properties = mapOf(
            "answer" to Schema.string(description = "الإجابة النهائية الموجهة للمستخدم باللغة العربية بأسلوب واضح ومرن."),
            "usedNodeTitles" to Schema.array(
                items = Schema.string(),
                description = "عناوين عقد المعرفة التي تم الاعتماد عليها."
            ),
            "branchedInsights" to Schema.array(
                items = Schema.string(),
                description = "استنتاجات أو تفريعات منطقية جديدة مستنبطة من العقد وليست نسخاً حرفياً."
            ),
            "reasoningNote" to Schema.string(description = "ملخص مختصر لكيفية الربط والتفريع بين المفاهيم."),
        )
    )

    private val teachingSchema = Schema.obj(
        properties = mapOf(
            "suggestedTitle" to Schema.string(description = "عنوان موجز ومعبر للدرس المستفاد."),
            "concepts" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "اسم المفهوم الأساسي."),
                        "content" to Schema.string(description = "شرح المفهوم والقاعدة المستخلصة بوضوح."),
                        "domain" to Schema.string(description = "التصنيف أو المجال المعرفي."),
                        "keywords" to Schema.array(items = Schema.string(), description = "كلمات مفتاحية مرتبطة."),
                        "branches" to Schema.array(
                            items = Schema.obj(
                                properties = mapOf(
                                    "title" to Schema.string(description = "عنوان الفرع المعرفي المستنبط."),
                                    "content" to Schema.string(description = "تفصيل الاستنتاج أو التطبيق أو الحالة الاستثنائية."),
                                    "relation" to Schema.string(description = "نوع العلاقة مثل: استنتاج منطقي، تطبيق عملي، حالة استثنائية، ربط مفاهيمي."),
                                    "keywords" to Schema.array(items = Schema.string())
                                )
                            ),
                            description = "تفريعات ذكية مرنة غير جامدة مشتقة من هذا المفهوم."
                        )
                    )
                ),
                description = "قائمة المفاهيم الأساسية المستخرجة مع تفريعاتها."
            )
        )
    )

    private val branchExpandSchema = Schema.obj(
        properties = mapOf(
            "branches" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "عنوان الفرع المعرفي الجديد."),
                        "content" to Schema.string(description = "شرح عميق للفكرة أو الاستنتاج المتفرع."),
                        "relation" to Schema.string(description = "علاقة التفريع مع العقدة الأم."),
                        "keywords" to Schema.array(items = Schema.string())
                    )
                ),
                description = "تفريعات منطقية وابتكارية جديدة مبنية على العقدة الأم والمعرفة السحابية."
            )
        )
    )

    private val zeroBaseChatModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = MODEL_FAST_ZERO,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = chatResponseSchema
            }
        )
    }

    // Required High Thinking model: gemini-4-carbon with ThinkingLevel.HIGH and NO maxOutputTokens
    private val highThinkingChatModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = MODEL_HIGH_THINKING,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.HIGH
                    includeThoughts = true
                }
                responseMimeType = "application/json"
                responseSchema = chatResponseSchema
            }
        )
    }

    private val highThinkingTeachingModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = MODEL_HIGH_THINKING,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.HIGH
                    includeThoughts = true
                }
                responseMimeType = "application/json"
                responseSchema = teachingSchema
            }
        )
    }

    private val highThinkingBranchModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = MODEL_HIGH_THINKING,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.HIGH
                    includeThoughts = true
                }
                responseMimeType = "application/json"
                responseSchema = branchExpandSchema
            }
        )
    }

    // Required Google Search Grounding model: gemini-4-hydrogen with googleSearch tool
    private val searchGroundedModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = MODEL_SEARCH_GROUNDING,
            tools = listOf(Tool.googleSearch())
        )
    }

    suspend fun askUserAi(
        question: String,
        learnedNodes: List<KnowledgeNode>,
        recentHistory: List<ChatMessage>,
        brainConfig: BrainConfig,
        useHighThinking: Boolean,
        useGoogleSearch: Boolean,
    ): Result<AiChatAnswer> {
        return try {
            if (learnedNodes.isEmpty() && brainConfig.strictZeroMode && !useGoogleSearch) {
                return Result.success(
                    AiChatAnswer(
                        text = "أنا حالياً في **الحالة الصفرية** (0 عقد معرفة متعلمة على الخادم السحابي).\n" +
                            "لا أمتلك معلومات مسبقة بعد؛ يمكنك الانتقال إلى **تطبيق الإدارة والتعليم** لتغذيتي بالنصوص أو الملفات النصية، أو تفعيل **بحث Google المباشر** من الأعلى للإجابة من الويب.",
                        reasoningMode = ReasoningMode.ZERO_BASE,
                        usedNodeTitles = emptyList(),
                        branchedInsights = emptyList(),
                        groundingSources = emptyList(),
                        thoughtSummary = "الحالة الصفرية مفعّلة ولا توجد عقد متعلمة في الخادم السحابي بعد.",
                    )
                )
            }

            val knowledgeContext = buildKnowledgeTreePrompt(learnedNodes)
            val historyContext = recentHistory.takeLast(6).joinToString("\n") { msg ->
                val roleLabel = if (msg.sender == "AI") "نواة AI" else "المستخدم"
                "$roleLabel: ${msg.text.take(350)}"
            }

            if (useGoogleSearch) {
                val prompt = buildString {
                    appendLine("أنت '${brainConfig.modelName}'، نموذج ذكاء اصطناعي متعلم سحابياً مع قدرة البحث المباشر في Google.")
                    if (brainConfig.systemPersona.isNotBlank()) {
                        appendLine("توجيه الشخصية: ${brainConfig.systemPersona}")
                    }
                    if (learnedNodes.isNotEmpty()) {
                        appendLine("\n### ما تعلمته مسبقاً في شجرة المعرفة السحابية:")
                        appendLine(knowledgeContext)
                    } else {
                        appendLine("\n(الذاكرة الداخلية في الحالة الصفرية حالياً — اعتمد على بحث Google المباشر ووضّح ذلك).")
                    }
                    if (historyContext.isNotBlank()) {
                        appendLine("\n### سياق الحوار الأخير:")
                        appendLine(historyContext)
                    }
                    appendLine("\n### سؤال المستخدم:")
                    appendLine(question)
                    appendLine("\nأجب بالعربية بوضوح، واربط المعلومات المكتشفة من بحث Google بما تعلّمته في السحابة إذا كان ذا صلة.")
                }

                val response = withTimeout(AI_TIMEOUT_MS) {
                    searchGroundedModel.generateContent(content { text(prompt) })
                }

                val text = response.text?.trim().orEmpty()
                if (text.isBlank()) {
                    return Result.failure(IllegalStateException("أعاد النموذج استجابة فارغة."))
                }

                val groundingMetadata = response.candidates.firstOrNull()?.groundingMetadata
                val sources = groundingMetadata?.groundingChunks
                    ?.mapNotNull { chunk ->
                        val web = chunk.web
                        val uri = web?.uri
                        val title = web?.title
                        if (!uri.isNullOrBlank()) {
                            "${title?.ifBlank { uri } ?: uri}|$uri"
                        } else null
                    }
                    ?.distinct()
                    ?.take(8)
                    .orEmpty()

                val matchedTitles = learnedNodes
                    .filter { node -> question.contains(node.title, ignoreCase = true) || text.contains(node.title, ignoreCase = true) }
                    .map { it.title }
                    .distinct()
                    .take(6)

                return Result.success(
                    AiChatAnswer(
                        text = text,
                        reasoningMode = ReasoningMode.SEARCH_GROUNDED,
                        usedNodeTitles = matchedTitles,
                        branchedInsights = emptyList(),
                        groundingSources = sources,
                        thoughtSummary = if (sources.isNotEmpty()) {
                            "تم التحقق عبر بحث Google المباشر مع دمج ${sources.size} مصدر موثق."
                        } else {
                            "تمت المعالجة عبر محرك البحث المباشر."
                        },
                    )
                )
            }

            // Zero-base / Learned Cloud Knowledge reasoning (either Fast or High Thinking)
            val prompt = buildString {
                appendLine("أنت '${brainConfig.modelName}'، نموذج ذكاء اصطناعي صفري يتعلم من الصفر ويحفظ معرفته على خادم سحابي.")
                if (brainConfig.systemPersona.isNotBlank()) {
                    appendLine("توجيه الإدارة: ${brainConfig.systemPersona}")
                }
                if (brainConfig.strictZeroMode) {
                    appendLine(
                        "قاعدة الصفرية الصارمة: ذاكرتك الوحيدة هي شجرة المعرفة المتعلمة أدناه. " +
                            "ممنوع استخدام معلومات عامة لم تتعلمها من الإدارة إلا لإعطاء مثال توضيحي طفيف أو للقول بصدق أن هذا خارج ما تعلمته. " +
                            "لكن لا تكن أتمتة حرفية جامدة! استخدم الفهم الدلالي، اربط بين العقد المتعلمة، وفرّع منها استنتاجات منطقية وتطبيقات وحالات ذكية."
                    )
                } else {
                    appendLine(
                        "الوضع المرن: اجعل شجرة المعرفة السحابية أدناه هي المرجع الأساسي والأعلى أولوية، " +
                            "وفرّع منها استنتاجات منطقية مع إمكانية سد الفجوات بأسلوب مرن وواضح."
                    )
                }
                appendLine("\n### شجرة المعرفة المتعلمة السحابية (${learnedNodes.size} عقدة):")
                appendLine(knowledgeContext)
                if (historyContext.isNotBlank()) {
                    appendLine("\n### سياق الحوار السابق:")
                    appendLine(historyContext)
                }
                appendLine("\n### سؤال المستخدم:")
                appendLine(question)
                appendLine("\nأعد الإجابة بصيغة JSON مطابقة للمخطط فقط.")
            }

            val model = if (useHighThinking) highThinkingChatModel else zeroBaseChatModel
            val response = withTimeout(AI_TIMEOUT_MS) {
                model.generateContent(prompt)
            }

            val jsonText = response.text?.trim()
                ?: return Result.failure(IllegalStateException("لم يُرجع النموذج أي نص."))

            val json = JSONObject(jsonText)
            val answer = json.optString("answer").ifBlank { "لم أتمكن من صياغة إجابة." }
            val usedTitles = jsonArrayToList(json.optJSONArray("usedNodeTitles")).take(15)
            val branchedInsights = jsonArrayToList(json.optJSONArray("branchedInsights")).take(10)
            val reasoningNote = json.optString("reasoningNote")
            val nativeThoughts = response.thoughtSummary?.trim().orEmpty()
            val combinedThought = listOf(nativeThoughts, reasoningNote)
                .filter { it.isNotBlank() }
                .joinToString("\n\n")
                .take(4000)

            Result.success(
                AiChatAnswer(
                    text = answer,
                    reasoningMode = if (useHighThinking) ReasoningMode.HIGH_THINKING else ReasoningMode.ZERO_BASE,
                    usedNodeTitles = usedTitles,
                    branchedInsights = branchedInsights,
                    groundingSources = emptyList(),
                    thoughtSummary = combinedThought,
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI chat timed out", e)
            Result.failure(Exception("انتهت مهلة الاستجابة (60 ثانية). حاول مرة أخرى."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI chat failed", e)
            Result.failure(e)
        }
    }

    /**
     * Admin Studio learning pipeline: takes plain text or imported text file content,
     * uses High Thinking (gemini-4-carbon) to extract ROOT concepts and derive non-rigid BRANCH concepts.
     */
    suspend fun teachAndBranch(
        titleHint: String,
        rawText: String,
        existingNodes: List<KnowledgeNode>,
        autoBranch: Boolean,
    ): Result<Pair<String, List<Pair<KnowledgeNode, List<KnowledgeNode>>>>> {
        return try {
            val existingContext = if (existingNodes.isEmpty()) {
                "لا توجد معرفة سابقة (الحالة الصفرية)."
            } else {
                existingNodes.take(40).joinToString("\n") { "- [${it.domain}] ${it.title}: ${it.content.take(120)}" }
            }

            val prompt = buildString {
                appendLine("أنت محرك التعلم والتفريع المعرفي لنظام (نواة AI).")
                appendLine("المطلوب تحليل النص التعليمي التالي واستخلاص المفاهيم الأساسية (ROOT) وتفريعها بذكاء مرن (ليس أتمتة جامدة أو نسخاً حرفياً).")
                if (autoBranch) {
                    appendLine("لكل مفهوم أساسي، أنشئ من 2 إلى 3 تفريعات ذكية (branches) توضح: استنتاجاً منطقياً، تطبيقاً عملياً، حالة استثنائية، أو ربطاً بالمعرفة السابقة.")
                } else {
                    appendLine("استخلص المفاهيم الأساسية بدقة، ويمكنك ترك قائمة branches فارغة أو إضافة فرع واحد عند الضرورة القصوى.")
                }
                if (titleHint.isNotBlank()) {
                    appendLine("تلميح العنوان: $titleHint")
                }
                appendLine("\n### المعرفة السحابية الموجودة حالياً:")
                appendLine(existingContext)
                appendLine("\n### النص التعليمي الجديد للتعلم:")
                appendLine(rawText.take(20000))
                appendLine("\nأخرج JSON مطابقاً للمخطط فقط.")
            }

            val response = withTimeout(AI_TIMEOUT_MS) {
                highThinkingTeachingModel.generateContent(prompt)
            }

            val jsonText = response.text?.trim()
                ?: return Result.failure(IllegalStateException("فشل استخلاص المعرفة: استجابة فارغة."))

            val json = JSONObject(jsonText)
            val suggestedTitle = json.optString("suggestedTitle").ifBlank {
                titleHint.ifBlank { "درس معرفي" }
            }.take(140)

            val conceptsArray = json.optJSONArray("concepts") ?: JSONArray()
            val resultPairs = mutableListOf<Pair<KnowledgeNode, List<KnowledgeNode>>>()

            for (i in 0 until conceptsArray.length()) {
                val item = conceptsArray.optJSONObject(i) ?: continue
                val cTitle = item.optString("title").trim()
                val cContent = item.optString("content").trim()
                if (cTitle.isBlank() || cContent.isBlank()) continue
                val cDomain = item.optString("domain").ifBlank { "عام" }
                val cKeywords = jsonArrayToList(item.optJSONArray("keywords"))

                val rootNode = KnowledgeNode(
                    title = cTitle.take(120),
                    content = cContent.take(4000),
                    domain = cDomain.take(60),
                    nodeType = NodeType.ROOT.name,
                    keywords = cKeywords.take(12),
                    depth = 0L,
                )

                val branchesArray = item.optJSONArray("branches") ?: JSONArray()
                val branches = mutableListOf<KnowledgeNode>()
                for (j in 0 until branchesArray.length()) {
                    val bObj = branchesArray.optJSONObject(j) ?: continue
                    val bTitle = bObj.optString("title").trim()
                    val bContent = bObj.optString("content").trim()
                    if (bTitle.isBlank() || bContent.isBlank()) continue
                    val bRel = bObj.optString("relation").ifBlank { "تفريع ذكي" }
                    val bKeywords = jsonArrayToList(bObj.optJSONArray("keywords"))
                    branches += KnowledgeNode(
                        title = bTitle.take(120),
                        content = bContent.take(4000),
                        domain = cDomain.take(60),
                        nodeType = NodeType.BRANCH.name,
                        branchRelation = bRel.take(80),
                        keywords = bKeywords.take(12),
                        depth = 1L,
                    )
                }
                resultPairs += rootNode to branches
            }

            if (resultPairs.isEmpty()) {
                return Result.failure(IllegalStateException("لم يتم استخلاص أي عقد معرفية صالحة من النص."))
            }

            Result.success(suggestedTitle to resultPairs)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Teaching AI timed out", e)
            Result.failure(Exception("استغرق تحليل وتفريع الدرس وقتاً طويلاً. جرّب نصاً أقصر قليلاً."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Teaching AI failed", e)
            Result.failure(e)
        }
    }

    /**
     * Generates deeper creative/logical branches for an existing KnowledgeNode using ThinkingLevel.HIGH.
     */
    suspend fun expandBranchesForNode(
        targetNode: KnowledgeNode,
        allNodes: List<KnowledgeNode>,
    ): Result<List<KnowledgeNode>> {
        return try {
            val existingChildren = allNodes.filter { it.parentNodeId == targetNode.id }
                .joinToString("\n") { "- ${it.title}: ${it.content.take(100)}" }
            val otherContext = allNodes.filter { it.id != targetNode.id && it.parentNodeId != targetNode.id }
                .take(20)
                .joinToString("\n") { "- [${it.domain}] ${it.title}" }

            val prompt = buildString {
                appendLine("أنت محرك التفريع الذكي في نواة AI.")
                appendLine("المطلوب توليد 3 تفريعات معرفية جديدة غير مكررة ومبتكرة (ليست أتمتة جامدة) انطلاقاً من العقدة المستهدفة:")
                appendLine("العنوان: ${targetNode.title}")
                appendLine("المحتوى: ${targetNode.content}")
                appendLine("المجال: ${targetNode.domain}")
                if (existingChildren.isNotBlank()) {
                    appendLine("\nتفريعات موجودة بالفعل (تجنب تكرارها):")
                    appendLine(existingChildren)
                }
                if (otherContext.isNotBlank()) {
                    appendLine("\nعقد أخرى في السحابة يمكن الربط بها:")
                    appendLine(otherContext)
                }
                appendLine("\nأعد JSON مطابقاً للمخطط فقط.")
            }

            val response = withTimeout(AI_TIMEOUT_MS) {
                highThinkingBranchModel.generateContent(prompt)
            }
            val jsonText = response.text?.trim()
                ?: return Result.failure(IllegalStateException("استجابة فارغة أثناء التفريع."))

            val json = JSONObject(jsonText)
            val branchesArray = json.optJSONArray("branches") ?: JSONArray()
            val generated = mutableListOf<KnowledgeNode>()
            for (i in 0 until branchesArray.length()) {
                val bObj = branchesArray.optJSONObject(i) ?: continue
                val bTitle = bObj.optString("title").trim()
                val bContent = bObj.optString("content").trim()
                if (bTitle.isBlank() || bContent.isBlank()) continue
                generated += KnowledgeNode(
                    title = bTitle.take(120),
                    content = bContent.take(4000),
                    domain = targetNode.domain,
                    nodeType = NodeType.BRANCH.name,
                    parentNodeId = targetNode.id,
                    branchRelation = bObj.optString("relation").ifBlank { "تفريع عميق" }.take(80),
                    keywords = jsonArrayToList(bObj.optJSONArray("keywords")).take(12),
                    depth = (targetNode.depth + 1L).coerceIn(1L, 5L),
                )
            }

            if (generated.isEmpty()) {
                return Result.failure(IllegalStateException("لم يتم توليد تفريعات جديدة."))
            }
            Result.success(generated)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Branch expansion timed out", e)
            Result.failure(Exception("انتهت مهلة التفريع الذكي."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Branch expansion failed", e)
            Result.failure(e)
        }
    }

    private fun buildKnowledgeTreePrompt(nodes: List<KnowledgeNode>): String {
        if (nodes.isEmpty()) return "(فارغة — الحالة الصفرية)"
        val byId = nodes.associateBy { it.id }
        val roots = nodes.filter { it.safeNodeType == NodeType.ROOT || it.parentNodeId.isBlank() }
        val childrenMap = nodes.groupBy { it.parentNodeId }

        return buildString {
            roots.take(50).forEach { root ->
                appendLine("• [${root.domain}] ${root.title}: ${root.content}")
                val branches = childrenMap[root.id].orEmpty()
                branches.forEach { branch ->
                    appendLine("   ↳ (${branch.branchRelation.ifBlank { "فرع" }}) ${branch.title}: ${branch.content}")
                    val grandChildren = childrenMap[branch.id].orEmpty()
                    grandChildren.forEach { gc ->
                        appendLine("      ↳ (${gc.branchRelation.ifBlank { "فرع عميق" }}) ${gc.title}: ${gc.content}")
                    }
                }
            }
            val orphans = nodes.filter { it.safeNodeType == NodeType.BRANCH && it.parentNodeId.isNotBlank() && !byId.containsKey(it.parentNodeId) }
            orphans.forEach { orphan ->
                appendLine("• [فرع] ${orphan.title}: ${orphan.content}")
            }
        }
    }

    private fun jsonArrayToList(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val value = array.optString(i).trim()
                if (value.isNotEmpty()) add(value)
            }
        }
    }
}
