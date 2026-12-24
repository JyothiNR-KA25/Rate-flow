package com.rateflow.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.rateflow.data.repository.ApprovalQueueItem
import com.rateflow.data.repository.DashboardSummary
import com.rateflow.data.repository.HistoryItem
import com.rateflow.domain.model.ApprovalStatus
import com.rateflow.domain.model.AutomationRuleDefinition
import com.rateflow.domain.model.CalculationInputField
import com.rateflow.domain.model.CalculationRuleDefinition
import com.rateflow.domain.model.ConversationType
import com.rateflow.domain.model.DestinationConversation
import com.rateflow.domain.model.FixedDecimal
import com.rateflow.domain.model.KeywordMatchMode
import com.rateflow.domain.model.MessageTemplate
import com.rateflow.domain.model.MonitoredConversation
import com.rateflow.domain.model.TransactionIdentificationMethod
import com.rateflow.domain.model.TransactionType
import com.rateflow.platform.PlatformCapabilities
import com.rateflow.presentation.AppDestination
import com.rateflow.presentation.RateFlowUiState
import com.rateflow.presentation.approval.ApprovalQueueScreen
import com.rateflow.presentation.automation.AutomationRulesScreen
import com.rateflow.presentation.conversations.ConversationsScreen
import com.rateflow.presentation.dashboard.DashboardScreen
import com.rateflow.presentation.destinations.DestinationsScreen
import com.rateflow.presentation.history.HistoryScreen
import com.rateflow.presentation.onboarding.OnboardingScreen
import com.rateflow.presentation.settings.SettingsScreen
import com.rateflow.presentation.templates.TemplatesScreen
import com.rateflow.theme.RateFlowTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ScreenControlsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun onboardingButtonsInvokeEveryAction() {
        var opened = false
        var refreshed = false
        var continued = false
        composeRule.setContent {
            RateFlowTheme {
                OnboardingScreen(
                    populatedState().let { state ->
                        state.copy(
                            showOnboarding = true,
                            platformCapabilities = state.platformCapabilities.copy(notificationAccessGranted = false),
                        )
                    },
                    { opened = true },
                    { refreshed = true },
                    { continued = true },
                )
            }
        }

        composeRule.onNodeWithText("Open access settings").performClick()
        composeRule.onNodeWithText("Refresh").performClick()
        composeRule.onNodeWithText("Continue to RateFlow").performClick()
        composeRule.runOnIdle {
            assertTrue(opened)
            assertTrue(refreshed)
            assertTrue(continued)
        }
    }

    @Test
    fun dashboardShowsOperationalCountsAndNavigationActions() {
        var approvalFilter: ApprovalStatus? = null
        composeRule.setContent {
            RateFlowTheme {
                DashboardScreen(
                    populatedState(),
                    {},
                    {},
                    {},
                    { approvalFilter = it },
                )
            }
        }

        composeRule.onNodeWithText("Dashboard").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Open approval queue"))
        composeRule.onNodeWithText("Open approval queue").performClick()
        composeRule.runOnIdle { assertEquals(ApprovalStatus.PENDING_APPROVAL, approvalFilter) }
    }

    @Test
    fun dashboardTreatsDestinationSelectionAsRoutineReview() {
        composeRule.setContent {
            RateFlowTheme {
                DashboardScreen(
                    populatedState().copy(history = emptyList()),
                    {},
                    {},
                    {},
                    {},
                )
            }
        }

        composeRule.onNodeWithText("Awaiting your review").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("Needs attention").fetchSemanticsNodes().size)
        composeRule.onNodeWithText("1 DESTINATION TO SELECT").assertIsDisplayed()
    }

    @Test
    fun sourcesExposeFiltersDefaultSidesAndMonitoringSwitch() {
        var selectedSide: TransactionType? = null
        composeRule.setContent {
            RateFlowTheme {
                ConversationsScreen(
                    populatedState(),
                    { _, _ -> },
                    { _, side -> selectedSide = side },
                )
            }
        }

        composeRule.onNodeWithText("Mounika Reddy").assertIsDisplayed()
        composeRule.onNodeWithText("Groups").performClick()
        composeRule.onNodeWithText("Individuals").performClick()
        val sellNodes = composeRule.onAllNodesWithText("SELL")
        assertTrue(sellNodes.fetchSemanticsNodes().isNotEmpty())
        sellNodes[sellNodes.fetchSemanticsNodes().lastIndex].performClick()
        assertTrue(composeRule.onAllNodes(isToggleable()).fetchSemanticsNodes().isNotEmpty())
        composeRule.runOnIdle { assertEquals(TransactionType.SELL, selectedSide) }
    }

    @Test
    fun destinationsAddDialogCapturesLabelNameAndType() {
        var added: Triple<String, String, ConversationType>? = null
        composeRule.setContent {
            RateFlowTheme {
                DestinationsScreen(populatedState(), { _, _ -> }) { label, name, type ->
                    added = Triple(label, name, type)
                }
            }
        }

        composeRule.onNodeWithText("Add").performClick()
        val addDestinationNodes = composeRule.onAllNodesWithText("Add destination")
        addDestinationNodes[addDestinationNodes.fetchSemanticsNodes().lastIndex].assertIsDisplayed()
        val fields = composeRule.onAllNodes(hasSetTextAction())
        assertTrue(fields.fetchSemanticsNodes().size >= 3)
        fields[1].performTextInput("G3")
        fields[2].performTextInput("Trader Group 3")
        val individualNodes = composeRule.onAllNodesWithText("Individual")
        individualNodes[individualNodes.fetchSemanticsNodes().lastIndex].performClick()
        val addButtons = composeRule.onAllNodesWithText("Add destination")
        addButtons[addButtons.fetchSemanticsNodes().lastIndex].performClick()
        composeRule.runOnIdle {
            assertEquals(Triple("G3", "Trader Group 3", ConversationType.INDIVIDUAL), added)
        }
    }

    @Test
    fun templatesCreateAndSaveVersionControlsAreWired() {
        var created: Pair<String, TransactionType>? = null
        var saved: MessageTemplate? = null
        composeRule.setContent {
            RateFlowTheme {
                TemplatesScreen(
                    populatedState(),
                    { saved = it },
                    { name, type -> created = name to type },
                )
            }
        }

        composeRule.onNodeWithText("New").performClick()
        val createFields = composeRule.onAllNodes(hasSetTextAction())
        createFields[createFields.fetchSemanticsNodes().lastIndex].performTextInput("Client SELL")
        val sellNodes = composeRule.onAllNodesWithText("SELL")
        sellNodes[sellNodes.fetchSemanticsNodes().lastIndex].performClick()
        val createButtons = composeRule.onAllNodesWithText("Create template")
        createButtons[createButtons.fetchSemanticsNodes().lastIndex].performClick()
        composeRule.runOnIdle { assertEquals("Client SELL" to TransactionType.SELL, created) }

        composeRule.onNodeWithText("BUY rate update").performClick()
        composeRule.onNodeWithText("Save version").performScrollTo().performClick()
        composeRule.runOnIdle {
            assertEquals("default-buy-template-v1", saved?.id)
            assertEquals(2, saved?.version)
        }
    }

    @Test
    fun automationEditorShowsAllSectionsAndSavesDraft() {
        var saved: AutomationRuleDefinition? = null
        composeRule.setContent {
            RateFlowTheme {
                AutomationRulesScreen(populatedState(), {}, { saved = it }, {})
            }
        }

        composeRule.onNodeWithText("Mounika routing").performClick()
        composeRule.onNodeWithText("Match").assertIsDisplayed()
        composeRule.onNodeWithText("Extract").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Route").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Save rule").performScrollTo().performClick()
        composeRule.runOnIdle {
            assertEquals("automation-one", saved?.id)
            assertEquals(2, saved?.version)
        }
    }

    @Test
    fun approvalRequiresDestinationThenEnablesApprovalAndRejectDialog() {
        var state by mutableStateOf(populatedState())
        var approved = false
        var rejectedReason: String? = null
        composeRule.setContent {
            RateFlowTheme {
                ApprovalQueueScreen(
                    state,
                    {},
                    { approved = true },
                    { rejectedReason = it },
                    {},
                    {},
                    {},
                    {},
                    { destinationId ->
                        val item = state.approvalQueue.single()
                        state = state.copy(
                            approvalQueue = listOf(
                                item.copy(
                                    destinationConversationId = destinationId,
                                    destinationLabel = state.destinations.firstOrNull { it.id == destinationId }?.label,
                                    status = ApprovalStatus.PENDING_APPROVAL,
                                ),
                            ),
                        )
                    },
                )
            }
        }

        composeRule.onNodeWithText("Mounika Reddy").performClick()
        composeRule.onNodeWithText("Destination required").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Approve"))
        composeRule.onNodeWithText("Approve").assertIsNotEnabled()
        composeRule.onNodeWithText("G2").performClick()
        composeRule.onNodeWithText("Approve").assertIsEnabled().performClick()
        composeRule.onNodeWithText("Reject").performClick()
        val reasonField = composeRule.onNode(hasSetTextAction() and hasText("Reason"))
        reasonField.performTextInput("Incorrect quote")
        val rejectButtons = composeRule.onAllNodesWithText("Reject")
        rejectButtons[rejectButtons.fetchSemanticsNodes().lastIndex].performClick()
        composeRule.runOnIdle {
            assertTrue(approved)
            assertEquals("Incorrect quote", rejectedReason)
        }
    }

    @Test
    fun historyCorrectionRequiresConfirmationBeforeReprocess() {
        var reprocessed: List<Any?>? = null
        composeRule.setContent {
            RateFlowTheme {
                HistoryScreen(
                    populatedState(),
                    { id, side, fts, gs -> reprocessed = listOf(id, side, fts, gs) },
                    {},
                )
            }
        }

        val fields = composeRule.onAllNodes(hasSetTextAction())
        assertTrue(fields.fetchSemanticsNodes().size >= 3)
        fields[1].performTextReplacement("10000")
        fields[2].performTextReplacement("100")
        val buyNodes = composeRule.onAllNodesWithText("BUY")
        buyNodes[buyNodes.fetchSemanticsNodes().lastIndex].performClick()
        composeRule.onNodeWithText("Reprocess").performScrollTo().performClick()
        composeRule.onNodeWithText("Reprocess with these values?").assertIsDisplayed()
        val buttons = composeRule.onAllNodesWithText("Reprocess")
        buttons[buttons.fetchSemanticsNodes().lastIndex].performClick()
        composeRule.runOnIdle {
            assertEquals(listOf("notification-one", TransactionType.BUY, "10000", "100"), reprocessed)
        }
    }

    @Test
    fun settingsSectionsBackupAndDeleteConfirmationsAreWired() {
        var exportedPassphrase: String? = null
        var deleted = false
        composeRule.setContent {
            RateFlowTheme {
                SettingsScreen(
                    populatedState(),
                    {},
                    {},
                    { _, _, _, _ -> },
                    { _, _ -> },
                    {},
                    {},
                    {},
                    {},
                    {},
                    { exportedPassphrase = it },
                    {},
                    { deleted = true },
                )
            }
        }

        composeRule.onNodeWithText("Processing").performClick()
        composeRule.onNodeWithText("Calculation input").assertIsDisplayed()
        composeRule.onNodeWithText("Privacy").performClick()
        composeRule.onNodeWithText("Export backup").performScrollTo().performClick()
        composeRule.onNode(hasSetTextAction() and hasText("Backup passphrase")).performTextInput("password123")
        composeRule.onNodeWithText("Export").performClick()
        composeRule.runOnIdle { assertEquals("password123", exportedPassphrase) }

        composeRule.onNodeWithText("Data").performClick()
        val deleteButton = composeRule.onNode(hasClickAction() and hasText("Delete local data"))
        deleteButton.performScrollTo().performClick()
        composeRule.onNodeWithText("Delete all local data?").assertIsDisplayed()
        composeRule.onNodeWithText("Delete permanently").performClick()
        composeRule.runOnIdle { assertTrue(deleted) }
    }

    private fun populatedState(): RateFlowUiState {
        val buyRule = CalculationRuleDefinition(
            id = "default-buy-rule-v1",
            name = "BUY × 0.99",
            transactionType = TransactionType.BUY,
            adjustment = FixedDecimal.parse("0.99"),
            decimalPrecision = 2,
            roundingMode = "HALF_UP",
            version = 1,
            isActive = true,
            isDemonstration = false,
        )
        val sellRule = buyRule.copy(
            id = "default-sell-rule-v1",
            name = "SELL × 1.01",
            transactionType = TransactionType.SELL,
            adjustment = FixedDecimal.parse("1.01"),
        )
        val buyTemplate = MessageTemplate(
            "default-buy-template-v1",
            "BUY rate update",
            TransactionType.BUY,
            "BUY {BUY_RATE}",
            true,
            1,
            false,
        )
        val sellTemplate = MessageTemplate(
            "default-sell-template-v1",
            "SELL rate update",
            TransactionType.SELL,
            "SELL {SELL_RATE}",
            true,
            1,
            false,
        )
        val destinations = listOf(
            DestinationConversation("g1", "G1", "Trader Group 1", ConversationType.GROUP, true, null),
            DestinationConversation("g2", "G2", "Trader Group 2", ConversationType.GROUP, true, null),
        )
        val approval = ApprovalQueueItem(
            approvalId = "approval-one",
            generatedMessageId = "generated-one",
            status = ApprovalStatus.NEEDS_MANUAL_REVIEW,
            sourceConversation = "Mounika Reddy",
            destinationConversationId = null,
            destinationLabel = null,
            destinationDisplayName = null,
            sourceContent = "FTS: 10000 G/S Rate: 100 BUY",
            transactionType = TransactionType.BUY,
            ftsValue = "10000",
            gsRateValue = "100",
            calculationInputValue = "10000",
            calculationFactor = "0.99",
            calculatedValue = "9900.00",
            decimalPrecision = 2,
            roundingMode = "HALF_UP",
            generatedMessage = "BUY 9,900.00",
            ruleName = "BUY × 0.99",
            templateName = "BUY rate update",
            templateVersion = 1,
            isValidationValid = true,
            validationMessages = "",
            isDemonstration = false,
            createdAtEpochMillis = 1_700_000_000_000,
            updatedAtEpochMillis = 1_700_000_000_000,
        )
        val history = HistoryItem(
            notificationId = "notification-one",
            conversationId = "mounika",
            packageName = "com.whatsapp",
            contentRetained = "FTS: 10000 G/S Rate: 100 BUY",
            isDemonstration = false,
            sourceDefaultTransactionType = null,
            receivedAtEpochMillis = 1_700_000_000_000,
            sourceConversation = "Mounika Reddy",
            transactionType = TransactionType.BUY,
            ftsValue = "10000",
            gsRateValue = "100",
            originalRate = "10000",
            calculatedRate = null,
            status = "INCOMPLETE",
            issueMessages = "Manual correction required",
        )
        val automation = AutomationRuleDefinition(
            id = "automation-one",
            name = "Mounika routing",
            isActive = true,
            sourceConversationId = "mounika",
            includeKeywords = listOf("BUY"),
            excludeKeywords = emptyList(),
            keywordMatchMode = KeywordMatchMode.ANY,
            contentRegex = null,
            ftsLabels = listOf("FTS"),
            gsRateLabels = listOf("G/S Rate"),
            calculationInputField = CalculationInputField.FTS,
            transactionIdentificationMethod = TransactionIdentificationMethod.KEYWORD,
            calculationRuleId = buyRule.id,
            templateId = buyTemplate.id,
            destinationConversationId = null,
            priority = 100,
            version = 1,
        )
        return RateFlowUiState(
            isLoading = false,
            showOnboarding = false,
            platformCapabilities = PlatformCapabilities(
                platformName = "Android",
                applicationVersion = "test",
                supportsNotificationAccess = true,
                notificationAccessGranted = true,
                notificationListenerConnected = true,
                supportsWhatsAppPreparation = true,
                whatsAppInstalled = true,
                detail = "Ready",
            ),
            dashboard = DashboardSummary(2, 1, 0, 0, 1),
            conversations = listOf(
                MonitoredConversation("mounika", "Mounika Reddy", ConversationType.INDIVIDUAL, true, null, null),
                MonitoredConversation("rates", "Rates Group", ConversationType.GROUP, true, TransactionType.SELL, null),
            ),
            destinations = destinations,
            approvalQueue = listOf(approval),
            selectedApprovalId = approval.generatedMessageId,
            calculationRules = listOf(buyRule, sellRule),
            automationRules = listOf(automation),
            templates = listOf(buyTemplate, sellTemplate),
            history = listOf(history),
        )
    }
}
