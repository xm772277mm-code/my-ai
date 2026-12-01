package com.example.ui.screens

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SubdirectoryArrowLeft
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.KnowledgeNode
import com.example.data.NodeType
import com.example.data.SourceType
import com.example.data.TeachingSource
import com.example.data.UiState
import com.example.ui.ActionFeedback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader

@Composable
fun AdminTeachScreen(
    sourcesState: UiState<List<TeachingSource>>,
    nodeCount: Int,
    teachFeedback: ActionFeedback,
    backupFeedback: ActionFeedback,
    onTeachLesson: (title: String, rawText: String, sourceType: SourceType, fileName: String, autoBranch: Boolean) -> Unit,
    onQuickBackupCheckpoint: (label: String, notes: String) -> Unit,
    onOpenBackupsTab: () -> Unit,
    onDeleteSource: (String) -> Unit,
    onDismissFeedback: () -> Unit,
    onDismissBackupFeedback: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var lessonTitle by remember { mutableStateOf("") }
    var lessonContent by remember { mutableStateOf("") }
    var selectedFileName by remember { mutableStateOf("") }
    var autoBranch by remember { mutableStateOf(true) }
    var fileReadError by remember { mutableStateOf<String?>(null) }
    var showQuickBackupDialog by remember { mutableStateOf(false) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            fileReadError = null
            val result = withContext(Dispatchers.IO) {
                readTextFromUri(context, uri)
            }
            result.onSuccess { (name, text) ->
                selectedFileName = name
                if (lessonTitle.isBlank()) {
                    lessonTitle = name.substringBeforeLast('.').take(120)
                }
                lessonContent = text.take(25000)
            }.onFailure { err ->
                fileReadError = err.localizedMessage ?: "تعذر قراءة الملف النصي."
            }
        }
    }

    val isBusy = teachFeedback is ActionFeedback.Busy
    val sources = (sourcesState as? UiState.Success)?.data.orEmpty()

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Psychology,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(26.dp),
                            )
                            Column {
                                Text(
                                    text = stringResource(R.string.teach_text_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "يقرأ النص أو الملف، يستخلص المفاهيم، ويفرّعها بمرونة في السحابة",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        // Quick Checkpoint Bar for safe iterative teaching
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                TextButton(
                                    onClick = { showQuickBackupDialog = true },
                                    enabled = nodeCount > 0 && !isBusy,
                                    modifier = Modifier.testTag("quick_checkpoint_button"),
                                ) {
                                    Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("حفظ نسخة قبل الدرس ($nodeCount عقدة)")
                                }
                                TextButton(
                                    onClick = onOpenBackupsTab,
                                    modifier = Modifier.testTag("open_backups_tab_shortcut"),
                                ) {
                                    Text("الاستعادة والنسخ")
                                }
                            }
                        }

                        FeedbackBanner(
                            feedback = backupFeedback,
                            onDismiss = onDismissBackupFeedback,
                        )

                        // Zero-permission SAF Text File Picker
                        OutlinedButton(
                            onClick = {
                                filePickerLauncher.launch(
                                    arrayOf("text/plain", "text/markdown", "text/csv", "application/json", "text/*")
                                )
                            },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("pick_text_file_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.FolderOpen,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (selectedFileName.isBlank()) {
                                    stringResource(R.string.teach_pick_file_button)
                                } else {
                                    "ملف محدد: $selectedFileName"
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        if (fileReadError != null) {
                            Text(
                                text = fileReadError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }

                        OutlinedTextField(
                            value = lessonTitle,
                            onValueChange = { lessonTitle = it },
                            label = { Text("عنوان الدرس أو المجال (اختياري)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("lesson_title_input"),
                        )

                        OutlinedTextField(
                            value = lessonContent,
                            onValueChange = {
                                lessonContent = it
                                if (it.isBlank()) selectedFileName = ""
                            },
                            label = { Text("النص التعليمي أو محتوى الملف") },
                            placeholder = { Text("اكتب القواعد، المعارف، المفاهيم، أو الصق نصاً طويلاً ليتعلمه النموذج ويفرّعه...") },
                            minLines = 5,
                            maxLines = 12,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("lesson_content_input"),
                        )

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "تفريع ذكي تلقائي (ThinkingLevel.HIGH)",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "توليد استنتاجات وتطبيقات وحالات فرعية مرنة حول كل مفهوم",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = autoBranch,
                                    onCheckedChange = { autoBranch = it },
                                    modifier = Modifier.testTag("auto_branch_switch"),
                                )
                            }
                        }

                        FeedbackBanner(
                            feedback = teachFeedback,
                            onDismiss = onDismissFeedback,
                        )

                        Button(
                            onClick = {
                                val srcType = if (selectedFileName.isNotBlank()) SourceType.FILE else SourceType.TEXT
                                onTeachLesson(
                                    lessonTitle,
                                    lessonContent,
                                    srcType,
                                    selectedFileName,
                                    autoBranch,
                                )
                            },
                            enabled = lessonContent.isNotBlank() && !isBusy,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("teach_submit_button"),
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onSecondary,
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("جارٍ التعلم والتفريع...")
                            } else {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.teach_button_learn))
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "سجل الدروس والملفات المحفوظة سحابياً (${sources.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            if (sources.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "لم تُضف أي دروس أو ملفات نصية بعد. النواة لا تزال في الحالة الصفرية.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            } else {
                items(sources, key = { it.id }) { source ->
                    TeachingSourceCard(
                        source = source,
                        onDelete = { onDeleteSource(source.id) },
                    )
                }
            }
        }
    }

    if (showQuickBackupDialog) {
        CreateBackupDialog(
            defaultLabel = if (lessonTitle.isNotBlank()) "قبل درس: ${lessonTitle.take(40)}" else "نقطة استعادة ($nodeCount عقدة)",
            onDismiss = { showQuickBackupDialog = false },
            onConfirm = { label, notes ->
                showQuickBackupDialog = false
                onQuickBackupCheckpoint(label, notes)
            },
        )
    }
}

@Composable
private fun TeachingSourceCard(
    source: TeachingSource,
    onDelete: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.size(42.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (source.sourceType == SourceType.FILE.name) {
                            Icons.Default.FolderOpen
                        } else {
                            Icons.Default.Description
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = source.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (source.fileName.isNotBlank()) {
                    Text(
                        text = source.fileName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Text(
                    text = "${source.extractedCount} أصل • ${source.branchedCount} تفريع ذكي",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }

            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "حذف السجل",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminKnowledgeTreeScreen(
    nodesState: UiState<List<KnowledgeNode>>,
    expandingNodeId: String?,
    treeFeedback: ActionFeedback,
    onExpandBranches: (KnowledgeNode) -> Unit,
    onUpdateNode: (KnowledgeNode, String, String, String, String) -> Unit,
    onDeleteNode: (KnowledgeNode) -> Unit,
    onDismissFeedback: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val nodes = (nodesState as? UiState.Success)?.data.orEmpty()
    var searchQuery by remember { mutableStateOf("") }
    var selectedDomain by remember { mutableStateOf("الكل") }
    var editingNode by remember { mutableStateOf<KnowledgeNode?>(null) }

    val domains = remember(nodes) {
        listOf("الكل") + nodes.map { it.domain }.filter { it.isNotBlank() }.distinct()
    }

    val filteredRoots = remember(nodes, searchQuery, selectedDomain) {
        val roots = nodes.filter { it.safeNodeType == NodeType.ROOT || it.parentNodeId.isBlank() }
        val childrenMap = nodes.groupBy { it.parentNodeId }
        roots.filter { root ->
            val domainMatch = selectedDomain == "الكل" || root.domain == selectedDomain
            val children = childrenMap[root.id].orEmpty()
            val queryMatch = searchQuery.isBlank() ||
                root.title.contains(searchQuery, ignoreCase = true) ||
                root.content.contains(searchQuery, ignoreCase = true) ||
                children.any {
                    it.title.contains(searchQuery, ignoreCase = true) ||
                        it.content.contains(searchQuery, ignoreCase = true)
                }
            domainMatch && queryMatch
        }
    }

    val childrenMap = remember(nodes) { nodes.groupBy { it.parentNodeId } }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("ابحث في شجرة المعرفة والتفريعات...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tree_search_input"),
                )
            }

            if (domains.size > 1) {
                item {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        domains.forEach { domain ->
                            FilterChip(
                                selected = selectedDomain == domain,
                                onClick = { selectedDomain = domain },
                                label = { Text(domain) },
                            )
                        }
                    }
                }
            }

            item {
                FeedbackBanner(feedback = treeFeedback, onDismiss = onDismissFeedback)
            }

            when (nodesState) {
                is UiState.Loading -> {
                    item {
                        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        Text(
                            text = nodesState.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                is UiState.Success -> {
                    if (filteredRoots.isEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AccountTree,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(40.dp),
                                    )
                                    Text(
                                        text = if (nodes.isEmpty()) "شجرة المعرفة في الحالة الصفرية" else "لا توجد نتائج مطابقة",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "انتقل إلى تبويب التعليم لتزويد النواة بنصوص أو ملفات نصية لبناء الشجرة المعرفية.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    } else {
                        items(filteredRoots, key = { it.id }) { root ->
                            val directBranches = childrenMap[root.id].orEmpty()
                            RootKnowledgeCard(
                                root = root,
                                branches = directBranches,
                                childrenMap = childrenMap,
                                expandingNodeId = expandingNodeId,
                                onExpandBranches = onExpandBranches,
                                onEditNode = { editingNode = it },
                                onDeleteNode = onDeleteNode,
                            )
                        }
                    }
                }
            }
        }
    }

    val nodeToEdit = editingNode
    if (nodeToEdit != null) {
        EditNodeDialog(
            node = nodeToEdit,
            onDismiss = { editingNode = null },
            onConfirm = { newTitle, newContent, newDomain, newRel ->
                onUpdateNode(nodeToEdit, newTitle, newContent, newDomain, newRel)
                editingNode = null
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RootKnowledgeCard(
    root: KnowledgeNode,
    branches: List<KnowledgeNode>,
    childrenMap: Map<String, List<KnowledgeNode>>,
    expandingNodeId: String?,
    onExpandBranches: (KnowledgeNode) -> Unit,
    onEditNode: (KnowledgeNode) -> Unit,
    onDeleteNode: (KnowledgeNode) -> Unit,
) {
    val isExpandingThis = expandingNodeId == root.id

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            text = root.domain,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    Text(
                        text = root.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Row {
                    IconButton(onClick = { onEditNode(root) }) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "تعديل",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { onDeleteNode(root) }) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "حذف",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            Text(
                text = root.content,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (root.keywords.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    root.keywords.forEach { kw ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(
                                text = "#$kw",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = { onExpandBranches(root) },
                enabled = expandingNodeId == null,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (isExpandingThis) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("جارٍ التفريع العميق...")
                } else {
                    Icon(Icons.Default.AccountTree, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("تفريع ذكي إضافي من هذه العقدة")
                }
            }

            if (branches.isNotEmpty()) {
                Column(
                    modifier = Modifier.padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    branches.forEach { branch ->
                        BranchNodeCard(
                            branch = branch,
                            subBranches = childrenMap[branch.id].orEmpty(),
                            expandingNodeId = expandingNodeId,
                            onExpandBranches = onExpandBranches,
                            onEditNode = onEditNode,
                            onDeleteNode = onDeleteNode,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BranchNodeCard(
    branch: KnowledgeNode,
    subBranches: List<KnowledgeNode>,
    expandingNodeId: String?,
    onExpandBranches: (KnowledgeNode) -> Unit,
    onEditNode: (KnowledgeNode) -> Unit,
    onDeleteNode: (KnowledgeNode) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.38f),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Default.SubdirectoryArrowLeft,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp),
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Text(
                            text = branch.branchRelation.ifBlank { "تفريع" },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    Text(
                        text = branch.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Row {
                    if (branch.depth < 4L) {
                        IconButton(
                            onClick = { onExpandBranches(branch) },
                            enabled = expandingNodeId == null,
                        ) {
                            if (expandingNodeId == branch.id) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Hub,
                                    contentDescription = "تفريع أعمق",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                    IconButton(onClick = { onEditNode(branch) }) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "تعديل",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(onClick = { onDeleteNode(branch) }) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "حذف",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Text(
                text = branch.content,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            subBranches.forEach { child ->
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, top = 4.dp),
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "↳ [${child.branchRelation.ifBlank { "تفريع" }}] ${child.title}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        Text(
                            text = child.content,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditNodeDialog(
    node: KnowledgeNode,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, String) -> Unit,
) {
    var title by remember(node.id) { mutableStateOf(node.title) }
    var content by remember(node.id) { mutableStateOf(node.content) }
    var domain by remember(node.id) { mutableStateOf(node.domain) }
    var relation by remember(node.id) { mutableStateOf(node.branchRelation) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعديل العقدة المعرفية") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("العنوان") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = domain,
                    onValueChange = { domain = it },
                    label = { Text("المجال") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (node.safeNodeType == NodeType.BRANCH) {
                    OutlinedTextField(
                        value = relation,
                        onValueChange = { relation = it },
                        label = { Text("نوع التفريع") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("المحتوى") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title, content, domain, relation) },
                enabled = title.isNotBlank() && content.isNotBlank(),
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        },
    )
}

@Composable
fun FeedbackBanner(
    feedback: ActionFeedback,
    onDismiss: () -> Unit,
) {
    if (feedback is ActionFeedback.Idle) return
    val (bg, fg, msg) = when (feedback) {
        is ActionFeedback.Busy -> Triple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            feedback.message,
        )
        is ActionFeedback.Success -> Triple(
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
            feedback.message,
        )
        is ActionFeedback.Error -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            feedback.message,
        )
        ActionFeedback.Idle -> return
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = msg,
                style = MaterialTheme.typography.bodySmall,
                color = fg,
                modifier = Modifier.weight(1f),
            )
            if (feedback !is ActionFeedback.Busy) {
                TextButton(onClick = onDismiss) {
                    Text("حسناً", color = fg)
                }
            }
        }
    }
}

private fun readTextFromUri(context: Context, uri: Uri): Result<Pair<String, String>> {
    return try {
        var displayName = "lesson.txt"
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && nameIdx >= 0) {
                displayName = cursor.getString(nameIdx) ?: displayName
            }
        }
        val text = context.contentResolver.openInputStream(uri)?.use { stream ->
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).readText()
        } ?: return Result.failure(IllegalStateException("تعذر فتح الملف."))
        if (text.isBlank()) {
            return Result.failure(IllegalStateException("الملف النصي فارغ."))
        }
        Result.success(displayName to text)
    } catch (e: Exception) {
        Result.failure(e)
    }
}
