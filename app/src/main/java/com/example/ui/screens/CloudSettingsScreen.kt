package com.example.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.data.BrainBackup
import com.example.data.BrainConfig
import com.example.data.ChatMessage
import com.example.data.KnowledgeNode
import com.example.data.NodeType
import com.example.data.RestoreMode
import com.example.data.TeachingSource
import com.example.data.UiState
import com.example.ui.ActionFeedback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CloudSettingsScreen(
    userEmail: String?,
    nodesState: UiState<List<KnowledgeNode>>,
    sourcesState: UiState<List<TeachingSource>>,
    messagesState: UiState<List<ChatMessage>>,
    brainConfigState: UiState<BrainConfig>,
    backupsState: UiState<List<BrainBackup>>,
    cloudFeedback: ActionFeedback,
    backupFeedback: ActionFeedback,
    onSaveBrainConfig: (modelName: String, strictZeroMode: Boolean, systemPersona: String) -> Unit,
    onCreateCloudBackup: (label: String, notes: String) -> Unit,
    onRestoreCloudBackup: (BrainBackup, RestoreMode) -> Unit,
    onDeleteCloudBackup: (String) -> Unit,
    onBuildExportJson: () -> String,
    onRestoreFromFileJson: (String, RestoreMode) -> Unit,
    onClearChat: () -> Unit,
    onResetZeroState: () -> Unit,
    onSignOut: () -> Unit,
    onDismissCloudFeedback: () -> Unit,
    onDismissBackupFeedback: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val nodes = (nodesState as? UiState.Success)?.data.orEmpty()
    val sources = (sourcesState as? UiState.Success)?.data.orEmpty()
    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    val config = (brainConfigState as? UiState.Success)?.data ?: BrainConfig()
    val backups = (backupsState as? UiState.Success)?.data.orEmpty()

    val rootCount = remember(nodes) { nodes.count { it.safeNodeType == NodeType.ROOT } }
    val branchCount = remember(nodes) { nodes.count { it.safeNodeType == NodeType.BRANCH } }

    var modelName by remember(config.modelName) { mutableStateOf(config.modelName) }
    var strictZeroMode by remember(config.strictZeroMode) { mutableStateOf(config.strictZeroMode) }
    var systemPersona by remember(config.systemPersona) { mutableStateOf(config.systemPersona) }

    var showCreateBackupDialog by remember { mutableStateOf(false) }
    var backupToRestore by remember { mutableStateOf<BrainBackup?>(null) }
    var pendingFileJsonToRestore by remember { mutableStateOf<String?>(null) }
    var fileIoStatus by remember { mutableStateOf<String?>(null) }
    var showResetDialog by remember { mutableStateOf(false) }

    val exportFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            fileIoStatus = null
            val json = onBuildExportJson()
            val writeResult = withContext(Dispatchers.IO) {
                writeTextToUri(context, uri, json)
            }
            writeResult.onSuccess {
                fileIoStatus = "تم تصدير ملف النسخة الاحتياطية (.json) بنجاح."
            }.onFailure { err ->
                fileIoStatus = "تعذر تصدير الملف: ${err.localizedMessage}"
            }
        }
    }

    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            fileIoStatus = null
            val readResult = withContext(Dispatchers.IO) {
                readTextFromBackupUri(context, uri)
            }
            readResult.onSuccess { jsonContent ->
                pendingFileJsonToRestore = jsonContent
            }.onFailure { err ->
                fileIoStatus = "تعذر قراءة ملف النسخة: ${err.localizedMessage}"
            }
        }
    }

    LaunchedEffect(config) {
        modelName = config.modelName
        strictZeroMode = config.strictZeroMode
        systemPersona = config.systemPersona
    }

    val isBackupBusy = backupFeedback is ActionFeedback.Busy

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
                                imageVector = Icons.Default.CloudDone,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(26.dp),
                            )
                            Column {
                                Text(
                                    text = "حالة الخادم السحابي (Cloud Firestore)",
                                    style = MaterialTheme.typography.titleLarge,
                                )
                                Text(
                                    text = userEmail ?: "حساب Google متصل",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            TelemetryMiniBox(
                                label = "أصول المعرفة",
                                value = rootCount.toString(),
                                modifier = Modifier.weight(1f),
                            )
                            TelemetryMiniBox(
                                label = "التفريعات",
                                value = branchCount.toString(),
                                modifier = Modifier.weight(1f),
                            )
                            TelemetryMiniBox(
                                label = "الدروس",
                                value = sources.size.toString(),
                                modifier = Modifier.weight(1f),
                            )
                            TelemetryMiniBox(
                                label = "النسخ",
                                value = backups.size.toString(),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // Backup & Restore Studio Card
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
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(26.dp),
                            )
                            Column {
                                Text(
                                    text = "النسخ الاحتياطي والاستعادة السحابية",
                                    style = MaterialTheme.typography.titleLarge,
                                )
                                Text(
                                    text = "احفظ نقاط استعادة قبل تجارب التعليم أو ادمج حزم معرفة جاهزة بمرونة",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Button(
                            onClick = { showCreateBackupDialog = true },
                            enabled = !isBackupBusy,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("create_cloud_backup_button"),
                        ) {
                            if (isBackupBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onSecondary,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("جارٍ المعالجة...")
                            } else {
                                Icon(Icons.Default.Backup, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("أخذ نسخة احتياطية سحابية الآن")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                                    exportFileLauncher.launch("nawat_brain_$stamp.json")
                                },
                                enabled = nodes.isNotEmpty() && !isBackupBusy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("export_backup_file_button"),
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("تصدير ملف", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }

                            OutlinedButton(
                                onClick = {
                                    importFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                },
                                enabled = !isBackupBusy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("import_backup_file_button"),
                            ) {
                                Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("استيراد ملف", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        if (fileIoStatus != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = fileIoStatus.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }

                        FeedbackBanner(
                            feedback = backupFeedback,
                            onDismiss = onDismissBackupFeedback,
                        )
                    }
                }
            }

            if (backups.isNotEmpty()) {
                item {
                    Text(
                        text = "نقاط الاستعادة المحفوظة (${backups.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }

                items(backups, key = { it.id }) { backup ->
                    CloudBackupCard(
                        backup = backup,
                        enabled = !isBackupBusy,
                        onRestoreClick = { backupToRestore = backup },
                        onDeleteClick = { onDeleteCloudBackup(backup.id) },
                    )
                }
            } else if (backupsState is UiState.Success) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "لا توجد نسخ احتياطية سحابية بعد. خذ نسخة احتياطية قبل البدء بدروس متقدمة لتتمكن من المقارنة أو التراجع أو الدمج.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
            }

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
                        Text(
                            text = "إعدادات النموذج الصفري",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )

                        OutlinedTextField(
                            value = modelName,
                            onValueChange = { modelName = it },
                            label = { Text("اسم النموذج المخصص") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("brain_model_name_input"),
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
                                        text = "الوضع الصفري الصارم",
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        text = "يمنع النموذج من استخدام معرفة خارج ما تعلمه من الإدارة (ما لم تفعّل بحث Google).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = strictZeroMode,
                                    onCheckedChange = { strictZeroMode = it },
                                    modifier = Modifier.testTag("strict_zero_mode_switch"),
                                )
                            }
                        }

                        OutlinedTextField(
                            value = systemPersona,
                            onValueChange = { systemPersona = it },
                            label = { Text("توجيه سلوك النواة (Persona)") },
                            minLines = 2,
                            maxLines = 5,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("brain_persona_input"),
                        )

                        FeedbackBanner(feedback = cloudFeedback, onDismiss = onDismissCloudFeedback)

                        Button(
                            onClick = { onSaveBrainConfig(modelName, strictZeroMode, systemPersona) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("save_cloud_config_button"),
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("حفظ إعدادات الخادم السحابي")
                        }
                    }
                }
            }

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
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "إدارة الذاكرة والحساب",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )

                        OutlinedButton(
                            onClick = onClearChat,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("clear_chat_button"),
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("مسح سجل المحادثات السحابي")
                        }

                        OutlinedButton(
                            onClick = { showResetDialog = true },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error,
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("reset_zero_button"),
                        ) {
                            Icon(Icons.Default.RestartAlt, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.reset_zero_state))
                        }

                        Button(
                            onClick = onSignOut,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("sign_out_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.sign_out))
                        }
                    }
                }
            }
        }
    }

    if (showCreateBackupDialog) {
        CreateBackupDialog(
            defaultLabel = "نقطة استعادة (${nodes.size} عقدة)",
            onDismiss = { showCreateBackupDialog = false },
            onConfirm = { label, notes ->
                showCreateBackupDialog = false
                onCreateCloudBackup(label, notes)
            },
        )
    }

    val targetCloudBackup = backupToRestore
    if (targetCloudBackup != null) {
        RestoreModeDialog(
            title = "استعادة: ${targetCloudBackup.label}",
            subtitle = "تحتوي على ${targetCloudBackup.nodeCount} عقدة معرفة و ${targetCloudBackup.sourceCount} درس تعليمي.",
            onDismiss = { backupToRestore = null },
            onConfirm = { mode ->
                backupToRestore = null
                onRestoreCloudBackup(targetCloudBackup, mode)
            },
        )
    }

    val fileJson = pendingFileJsonToRestore
    if (fileJson != null) {
        RestoreModeDialog(
            title = "استعادة من ملف خارجي",
            subtitle = "اختر كيف تريد تطبيق المعرفة الموجودة داخل الملف المستورد:",
            onDismiss = { pendingFileJsonToRestore = null },
            onConfirm = { mode ->
                pendingFileJsonToRestore = null
                onRestoreFromFileJson(fileJson, mode)
            },
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("تأكيد إعادة الضبط الصفري") },
            text = {
                Text("سيتم حذف جميع عقد المعرفة المتعلمة والتفريعات والدروس والمحادثات من الخادم السحابي ليعود النموذج إلى الحالة الصفرية (0 معرفة). تظل النسخ الاحتياطية السحابية محفوظة لتتمكن من الاستعادة لاحقاً.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetDialog = false
                        onResetZeroState()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text("إعادة ضبط الآن")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("إلغاء")
                }
            },
        )
    }
}

@Composable
private fun CloudBackupCard(
    backup: BrainBackup,
    enabled: Boolean,
    onRestoreClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    val dateLabel = remember(backup.createdAt) {
        val date = backup.createdAt?.toDate() ?: Date()
        SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault()).format(date)
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = backup.label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "$dateLabel • ${backup.modelName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                IconButton(onClick = onDeleteClick, enabled = enabled) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "حذف النسخة",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }

            if (backup.notes.isNotBlank()) {
                Text(
                    text = backup.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        text = "${backup.nodeCount} عقدة • ${backup.sourceCount} درس",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }

                Button(
                    onClick = onRestoreClick,
                    enabled = enabled,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("restore_backup_${backup.id}"),
                ) {
                    Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("استعادة")
                }
            }
        }
    }
}

@Composable
fun CreateBackupDialog(
    defaultLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (label: String, notes: String) -> Unit,
) {
    var label by remember { mutableStateOf(defaultLabel) }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إنشاء نسخة احتياطية سحابية") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "تُحفظ هذه النقطة على الخادم السحابي لتتمكن من العودة إليها أو دمجها لاحقاً أثناء التعليم.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("اسم النسخة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("backup_label_input"),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات تعليمية (اختياري)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("backup_notes_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(label, notes) },
                enabled = label.isNotBlank(),
                modifier = Modifier.testTag("confirm_create_backup_button"),
            ) {
                Text("حفظ النسخة")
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
private fun RestoreModeDialog(
    title: String,
    subtitle: String,
    onDismiss: () -> Unit,
    onConfirm: (RestoreMode) -> Unit,
) {
    var selectedMode by remember { mutableStateOf(RestoreMode.REPLACE) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    onClick = { selectedMode = RestoreMode.REPLACE },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selectedMode == RestoreMode.REPLACE,
                            onClick = { selectedMode = RestoreMode.REPLACE },
                        )
                        Column {
                            Text("استبدال كامل (تراجع لنقطة سابقة)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "يستبدل المعرفة الحالية تماماً بهذه النسخة وإعداداتها.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    onClick = { selectedMode = RestoreMode.MERGE },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selectedMode == RestoreMode.MERGE,
                            onClick = { selectedMode = RestoreMode.MERGE },
                        )
                        Column {
                            Text("دمج تعليمي (تركيب فوق الحالي)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "يضيف عقد المعرفة وتفريعاتها فوق المعرفة الحالية دون حذفها.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedMode) },
                modifier = Modifier.testTag("confirm_restore_button"),
            ) {
                Text("تنفيذ الاستعادة")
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
private fun TelemetryMiniBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun writeTextToUri(context: Context, uri: Uri, content: String): Result<Unit> {
    return try {
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            stream.write(content.toByteArray(Charsets.UTF_8))
        } ?: return Result.failure(IllegalStateException("تعذر فتح ملف التصدير للكتابة."))
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }
}

private fun readTextFromBackupUri(context: Context, uri: Uri): Result<String> {
    return try {
        val text = context.contentResolver.openInputStream(uri)?.use { stream ->
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).readText()
        } ?: return Result.failure(IllegalStateException("تعذر قراءة الملف."))
        Result.success(text)
    } catch (e: Exception) {
        Result.failure(e)
    }
}
