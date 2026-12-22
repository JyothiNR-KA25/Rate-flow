package com.rateflow.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.Rule
import androidx.compose.material.icons.automirrored.outlined.TextSnippet
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PendingActions
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rateflow.presentation.AppDestination
import com.rateflow.presentation.RateFlowStore
import com.rateflow.presentation.RateFlowUiState
import com.rateflow.presentation.approval.ApprovalQueueScreen
import com.rateflow.presentation.automation.AutomationRulesScreen
import com.rateflow.presentation.components.EmptyState
import com.rateflow.presentation.conversations.ConversationsScreen
import com.rateflow.presentation.dashboard.DashboardScreen
import com.rateflow.presentation.destinations.DestinationsScreen
import com.rateflow.presentation.history.HistoryScreen
import com.rateflow.presentation.onboarding.OnboardingScreen
import com.rateflow.presentation.rules.RulesScreen
import com.rateflow.presentation.settings.SettingsScreen
import com.rateflow.presentation.templates.TemplatesScreen
import com.rateflow.presentation.testing.TestConsoleScreen
import com.rateflow.theme.RateFlowSpacing
import com.rateflow.theme.RateFlowTheme

private data class NavigationEntry(val destination: AppDestination, val icon: ImageVector)

private val navigationEntries = listOf(
    NavigationEntry(AppDestination.DASHBOARD, Icons.Outlined.Dashboard),
    NavigationEntry(AppDestination.CONVERSATIONS, Icons.AutoMirrored.Outlined.Chat),
    NavigationEntry(AppDestination.DESTINATIONS, Icons.AutoMirrored.Outlined.Chat),
    NavigationEntry(AppDestination.APPROVALS, Icons.Outlined.PendingActions),
    NavigationEntry(AppDestination.RULES, Icons.Outlined.Calculate),
    NavigationEntry(AppDestination.AUTOMATION_RULES, Icons.AutoMirrored.Outlined.Rule),
    NavigationEntry(AppDestination.TEMPLATES, Icons.AutoMirrored.Outlined.TextSnippet),
    NavigationEntry(AppDestination.HISTORY, Icons.Outlined.History),
    NavigationEntry(AppDestination.TEST_CONSOLE, Icons.Outlined.PlayCircle),
    NavigationEntry(AppDestination.SETTINGS, Icons.Outlined.Settings),
)

private val mobileNavigationLabels = mapOf(
    AppDestination.DASHBOARD to "Home",
    AppDestination.CONVERSATIONS to "Sources",
    AppDestination.APPROVALS to "Review",
    AppDestination.TEST_CONSOLE to "Test",
)

@Composable
fun RateFlowApp(store: RateFlowStore) {
    val state by store.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(store) { store.initialize() }
    LaunchedEffect(state.noticeMessage, state.errorMessage) {
        val message = state.errorMessage ?: state.noticeMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            store.clearFeedback()
        }
    }

    RateFlowTheme(state.themePreference) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            if (state.showOnboarding) {
                OnboardingScreen(
                    state = state,
                    onOpenNotificationSettings = store::openNotificationAccessSettings,
                    onRefreshStatus = store::refreshCapabilities,
                    onContinue = store::completeOnboarding,
                )
            } else {
                BoxWithConstraints {
                    if (maxWidth >= 840.dp) {
                        DesktopShell(state, store, snackbarHostState)
                    } else {
                        MobileShell(state, store, snackbarHostState)
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopShell(state: RateFlowUiState, store: RateFlowStore, snackbar: SnackbarHostState) {
    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        Row(Modifier.fillMaxSize().padding(padding)) {
            Surface(
                modifier = Modifier.width(232.dp).fillMaxHeight(),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text("RateFlow", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(12.dp))
                    Text(
                        "LOCAL APPROVAL WORKSPACE",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                    HorizontalDivider(Modifier.padding(vertical = 12.dp))
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                        navigationEntries.forEach { entry ->
                            NavigationDrawerItem(
                                label = { Text(entry.destination.label) },
                                icon = { Icon(entry.icon, contentDescription = null) },
                                selected = state.destination == entry.destination,
                                onClick = { store.navigate(entry.destination) },
                                modifier = Modifier.padding(vertical = 2.dp),
                                colors = NavigationDrawerItemDefaults.colors(),
                            )
                        }
                    }
                }
            }
            Column(Modifier.weight(1f)) {
                CompactTopBar(state)
                DestinationContent(state, store, Modifier.weight(1f))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MobileShell(state: RateFlowUiState, store: RateFlowStore, snackbar: SnackbarHostState) {
    var menuExpanded by remember { mutableStateOf(false) }
    val primary = navigationEntries.filter {
        it.destination in setOf(AppDestination.DASHBOARD, AppDestination.APPROVALS, AppDestination.CONVERSATIONS, AppDestination.TEST_CONSOLE)
    }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("RateFlow") },
                actions = {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "More destinations")
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        navigationEntries.filter { it !in primary }.forEach { entry ->
                            DropdownMenuItem(
                                text = { Text(entry.destination.label) },
                                leadingIcon = { Icon(entry.icon, contentDescription = null) },
                                onClick = {
                                    store.navigate(entry.destination)
                                    menuExpanded = false
                                },
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
        bottomBar = {
            NavigationBar {
                primary.forEach { entry ->
                    NavigationBarItem(
                        selected = state.destination == entry.destination,
                        onClick = { store.navigate(entry.destination) },
                        icon = { Icon(entry.icon, contentDescription = entry.destination.label) },
                        label = { Text(mobileNavigationLabels[entry.destination] ?: entry.destination.label) },
                    )
                }
            }
        },
    ) { padding ->
        DestinationContent(state, store, Modifier.fillMaxSize().padding(padding))
    }
}

@Composable
private fun CompactTopBar(state: RateFlowUiState) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(Modifier.padding(horizontal = 24.dp, vertical = 12.dp)) {
            Text(state.destination.label, style = MaterialTheme.typography.titleMedium)
            Box(Modifier.weight(1f))
            Text(
                if (state.isBusy) "Working..." else state.platformCapabilities.platformName,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DestinationContent(state: RateFlowUiState, store: RateFlowStore, modifier: Modifier = Modifier) {
    Box(modifier) {
        if (state.isLoading) {
            CircularProgressIndicator(Modifier.padding(RateFlowSpacing.large))
            return@Box
        }
        when (state.destination) {
            AppDestination.DASHBOARD -> DashboardScreen(
                state,
                store::navigate,
                store::selectApproval,
                store::openHistoryWithStatusFilter,
                store::openApprovalsWithStatusFilter,
            )
            AppDestination.CONVERSATIONS -> ConversationsScreen(
                state,
                store::toggleConversation,
                store::setConversationDefaultSide,
                store::addConversation,
            )
            AppDestination.DESTINATIONS -> DestinationsScreen(state, store::toggleDestination, store::addDestination)
            AppDestination.APPROVALS -> ApprovalQueueScreen(
                state,
                store::selectApproval,
                store::approveSelected,
                store::rejectSelected,
                store::prepareSelectedInWhatsApp,
                store::confirmSelectedSent,
                store::setApprovalStatusFilter,
                store::editSelectedGeneratedMessage,
                store::setSelectedApprovalDestination,
            )
            AppDestination.RULES -> RulesScreen(state, store::saveRule)
            AppDestination.AUTOMATION_RULES -> AutomationRulesScreen(
                state,
                store::createAutomationRule,
                store::saveAutomationRule,
                store::deleteAutomationRule,
            )
            AppDestination.TEMPLATES -> TemplatesScreen(
                state,
                store::saveTemplate,
                store::duplicateTemplate,
                store::createTemplate,
            )
            AppDestination.HISTORY -> HistoryScreen(state, store::reprocessHistoryItem, store::setHistoryStatusFilter)
            AppDestination.TEST_CONSOLE -> TestConsoleScreen(
                state,
                store::updateTestInput,
                store::useTestPreset,
                store::setTestTransactionOverride,
                store::runTestPipeline,
            )
            AppDestination.SETTINGS -> SettingsScreen(
                state,
                store::setMonitoringEnabled,
                store::setProductionProcessingEnabled,
                store::setCalculationInputField,
                store::setExtractionLabels,
                store::setUseGroupingSeparators,
                store::openNotificationAccessSettings,
                store::refreshCapabilities,
                store::setThemePreference,
                store::setRetentionDays,
                store::setRetainRawNotifications,
                store::restoreDefaultConfiguration,
                store::exportEncryptedBackup,
                store::restoreEncryptedBackup,
                store::clearLocalData,
            )
        }
    }
}