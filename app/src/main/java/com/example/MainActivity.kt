package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.NawatAiEngine
import com.example.app.configureAppCheck
import com.example.auth.attemptAutoSignIn
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.AppWorkspace
import com.example.data.NawatRepository
import com.example.ui.AdminSection
import com.example.ui.NawatViewModel
import com.example.ui.screens.AdminKnowledgeTreeScreen
import com.example.ui.screens.AdminTeachScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CloudSettingsScreen
import com.example.ui.screens.UserChatScreen
import com.example.ui.theme.NawatAiTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Mandatory first step: configure App Check with launch intent before UI or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            NawatAiTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    AppNavigation()
                }
            }
        }
    }
}

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    LaunchedEffect(Unit) {
        if (auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = scope,
            )
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            val viewModel: NawatViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        NawatViewModel(
                            repository = NawatRepository(db),
                            aiEngine = NawatAiEngine(),
                            currentUserId = user.uid,
                        )
                    }
                }
            )

            MainWorkspaceShell(
                viewModel = viewModel,
                userEmail = user.email,
                onSignOut = {
                    signOut(credentialManager = credentialManager, scope = scope)
                },
            )
        }
    }
}

@Composable
internal fun MainWorkspaceShell(
    viewModel: NawatViewModel,
    userEmail: String?,
    onSignOut: () -> Unit,
) {
    val workspace by viewModel.workspace.collectAsStateWithLifecycle()
    val adminSection by viewModel.adminSection.collectAsStateWithLifecycle()
    val nodesState by viewModel.knowledgeNodesState.collectAsStateWithLifecycle()
    val sourcesState by viewModel.teachingSourcesState.collectAsStateWithLifecycle()
    val messagesState by viewModel.chatMessagesState.collectAsStateWithLifecycle()
    val brainConfigState by viewModel.brainConfigState.collectAsStateWithLifecycle()
    val backupsState by viewModel.brainBackupsState.collectAsStateWithLifecycle()

    val useHighThinking by viewModel.useHighThinking.collectAsStateWithLifecycle()
    val useGoogleSearch by viewModel.useGoogleSearch.collectAsStateWithLifecycle()
    val chatBusy by viewModel.chatBusy.collectAsStateWithLifecycle()
    val chatError by viewModel.chatError.collectAsStateWithLifecycle()
    val teachFeedback by viewModel.teachFeedback.collectAsStateWithLifecycle()
    val expandingNodeId by viewModel.expandingNodeId.collectAsStateWithLifecycle()
    val treeFeedback by viewModel.treeFeedback.collectAsStateWithLifecycle()
    val cloudFeedback by viewModel.cloudFeedback.collectAsStateWithLifecycle()
    val backupFeedback by viewModel.backupFeedback.collectAsStateWithLifecycle()

    if (workspace == AppWorkspace.ADMIN_STUDIO) {
        BackHandler {
            if (adminSection != AdminSection.TEACH) {
                viewModel.selectAdminSection(AdminSection.TEACH)
            } else {
                viewModel.selectWorkspace(AppWorkspace.USER_AI)
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                WorkspaceTopBar(
                    workspace = workspace,
                    onSelectWorkspace = viewModel::selectWorkspace,
                )
            },
            bottomBar = {
                if (!isWideScreen && workspace == AppWorkspace.ADMIN_STUDIO) {
                    AdminBottomNavBar(
                        selectedSection = adminSection,
                        onSelectSection = viewModel::selectAdminSection,
                    )
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (isWideScreen && workspace == AppWorkspace.ADMIN_STUDIO) {
                    AdminSideNavRail(
                        selectedSection = adminSection,
                        onSelectSection = viewModel::selectAdminSection,
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (workspace) {
                        AppWorkspace.USER_AI -> {
                            UserChatScreen(
                                nodesState = nodesState,
                                messagesState = messagesState,
                                brainConfigState = brainConfigState,
                                useHighThinking = useHighThinking,
                                useGoogleSearch = useGoogleSearch,
                                chatBusy = chatBusy,
                                chatError = chatError,
                                onToggleHighThinking = viewModel::toggleHighThinking,
                                onToggleGoogleSearch = viewModel::toggleGoogleSearch,
                                onSendQuestion = viewModel::sendUserQuestion,
                                onDismissError = viewModel::dismissChatError,
                                onOpenAdminTeach = {
                                    viewModel.selectWorkspace(AppWorkspace.ADMIN_STUDIO)
                                    viewModel.selectAdminSection(AdminSection.TEACH)
                                },
                            )
                        }

                        AppWorkspace.ADMIN_STUDIO -> {
                            when (adminSection) {
                                AdminSection.TEACH -> {
                                    val nodeCount = (nodesState as? com.example.data.UiState.Success)?.data?.size ?: 0
                                    AdminTeachScreen(
                                        sourcesState = sourcesState,
                                        nodeCount = nodeCount,
                                        teachFeedback = teachFeedback,
                                        backupFeedback = backupFeedback,
                                        onTeachLesson = viewModel::teachLesson,
                                        onQuickBackupCheckpoint = viewModel::createCloudBackup,
                                        onOpenBackupsTab = { viewModel.selectAdminSection(AdminSection.CLOUD) },
                                        onDeleteSource = viewModel::deleteSource,
                                        onDismissFeedback = viewModel::dismissTeachFeedback,
                                        onDismissBackupFeedback = viewModel::dismissBackupFeedback,
                                    )
                                }

                                AdminSection.TREE -> {
                                    AdminKnowledgeTreeScreen(
                                        nodesState = nodesState,
                                        expandingNodeId = expandingNodeId,
                                        treeFeedback = treeFeedback,
                                        onExpandBranches = viewModel::expandBranches,
                                        onUpdateNode = viewModel::updateNode,
                                        onDeleteNode = viewModel::deleteNode,
                                        onDismissFeedback = viewModel::dismissTreeFeedback,
                                    )
                                }

                                AdminSection.CLOUD -> {
                                    CloudSettingsScreen(
                                        userEmail = userEmail,
                                        nodesState = nodesState,
                                        sourcesState = sourcesState,
                                        messagesState = messagesState,
                                        brainConfigState = brainConfigState,
                                        backupsState = backupsState,
                                        cloudFeedback = cloudFeedback,
                                        backupFeedback = backupFeedback,
                                        onSaveBrainConfig = viewModel::saveBrainConfig,
                                        onCreateCloudBackup = viewModel::createCloudBackup,
                                        onRestoreCloudBackup = viewModel::restoreCloudBackup,
                                        onDeleteCloudBackup = viewModel::deleteCloudBackup,
                                        onBuildExportJson = viewModel::buildExportBackupJson,
                                        onRestoreFromFileJson = viewModel::restoreFromFileJson,
                                        onClearChat = viewModel::clearChatHistory,
                                        onResetZeroState = viewModel::resetToZeroState,
                                        onSignOut = onSignOut,
                                        onDismissCloudFeedback = viewModel::dismissCloudFeedback,
                                        onDismissBackupFeedback = viewModel::dismissBackupFeedback,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkspaceTopBar(
    workspace: AppWorkspace,
    onSelectWorkspace: (AppWorkspace) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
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
                ) {
                    Icon(
                        imageVector = Icons.Default.Psychology,
                        contentDescription = null,
                        tint = if (workspace == AppWorkspace.USER_AI) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.secondary
                        },
                        modifier = Modifier.size(26.dp),
                    )
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Surface(
                    color = if (workspace == AppWorkspace.USER_AI) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text(
                        text = if (workspace == AppWorkspace.USER_AI) "واجهة المستخدم" else "استوديو الإدارة",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (workspace == AppWorkspace.USER_AI) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }

            SingleChoiceSegmentedButtonRow(
                modifier = Modifier.fillMaxWidth(),
            ) {
                SegmentedButton(
                    selected = workspace == AppWorkspace.USER_AI,
                    onClick = { onSelectWorkspace(AppWorkspace.USER_AI) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    icon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Chat,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    modifier = Modifier.testTag("workspace_user_ai_tab"),
                ) {
                    Text(
                        text = stringResource(R.string.mode_user_app),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                SegmentedButton(
                    selected = workspace == AppWorkspace.ADMIN_STUDIO,
                    onClick = { onSelectWorkspace(AppWorkspace.ADMIN_STUDIO) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    icon = {
                        Icon(
                            imageVector = Icons.Default.School,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    modifier = Modifier.testTag("workspace_admin_studio_tab"),
                ) {
                    Text(
                        text = stringResource(R.string.mode_admin_app),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminBottomNavBar(
    selectedSection: AdminSection,
    onSelectSection: (AdminSection) -> Unit,
) {
    NavigationBar(
        windowInsets = WindowInsets.navigationBars,
    ) {
        NavigationBarItem(
            selected = selectedSection == AdminSection.TEACH,
            onClick = { onSelectSection(AdminSection.TEACH) },
            icon = {
                Icon(
                    imageVector = if (selectedSection == AdminSection.TEACH) Icons.Filled.School else Icons.Outlined.School,
                    contentDescription = null,
                )
            },
            label = { Text(stringResource(R.string.nav_teach)) },
            modifier = Modifier.testTag("admin_nav_teach"),
        )
        NavigationBarItem(
            selected = selectedSection == AdminSection.TREE,
            onClick = { onSelectSection(AdminSection.TREE) },
            icon = {
                Icon(
                    imageVector = if (selectedSection == AdminSection.TREE) Icons.Filled.AccountTree else Icons.Outlined.AccountTree,
                    contentDescription = null,
                )
            },
            label = { Text(stringResource(R.string.nav_tree)) },
            modifier = Modifier.testTag("admin_nav_tree"),
        )
        NavigationBarItem(
            selected = selectedSection == AdminSection.CLOUD,
            onClick = { onSelectSection(AdminSection.CLOUD) },
            icon = {
                Icon(
                    imageVector = if (selectedSection == AdminSection.CLOUD) Icons.Filled.Cloud else Icons.Outlined.Cloud,
                    contentDescription = null,
                )
            },
            label = { Text(stringResource(R.string.nav_cloud)) },
            modifier = Modifier.testTag("admin_nav_cloud"),
        )
    }
}

@Composable
private fun AdminSideNavRail(
    selectedSection: AdminSection,
    onSelectSection: (AdminSection) -> Unit,
) {
    NavigationRail(
        modifier = Modifier.padding(top = 8.dp),
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        NavigationRailItem(
            selected = selectedSection == AdminSection.TEACH,
            onClick = { onSelectSection(AdminSection.TEACH) },
            icon = { Icon(Icons.Filled.School, contentDescription = null) },
            label = { Text("التعليم") },
        )
        NavigationRailItem(
            selected = selectedSection == AdminSection.TREE,
            onClick = { onSelectSection(AdminSection.TREE) },
            icon = { Icon(Icons.Filled.AccountTree, contentDescription = null) },
            label = { Text("الشجرة") },
        )
        NavigationRailItem(
            selected = selectedSection == AdminSection.CLOUD,
            onClick = { onSelectSection(AdminSection.CLOUD) },
            icon = { Icon(Icons.Filled.Cloud, contentDescription = null) },
            label = { Text("السحابة") },
        )
    }
}
