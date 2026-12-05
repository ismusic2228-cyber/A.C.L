package com.flowshortcuts.app.engine

import com.flowshortcuts.app.domain.model.ActionStep
import com.flowshortcuts.app.domain.model.ActionType
import com.flowshortcuts.app.domain.model.AutomationRule
import com.flowshortcuts.app.domain.model.ExecutionStatus
import com.flowshortcuts.app.domain.model.RevertOperation
import com.flowshortcuts.app.domain.model.Shortcut
import com.flowshortcuts.app.domain.model.ShortcutBundle
import com.flowshortcuts.app.domain.model.TriggerConfig
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkflowEngineTest {

    private val fakeExecutor = object : ActionExecutor {
        override suspend fun execute(step: ActionStep, context: ExecutionContext): ActionResult {
            return ActionResult(output = "executed:${step.type.name}", summary = step.type.name)
        }
    }

    private val engine = WorkflowEngine(fakeExecutor)

    @Test
    fun `executes variables calculate condition and loops`() = runTest {
        val shortcut = Shortcut(
            id = "sc1",
            name = "Test Flow",
            steps = listOf(
                ActionStep(
                    type = ActionType.SET_VARIABLE,
                    parameters = mapOf("name" to "base", "value" to "10")
                ),
                ActionStep(
                    type = ActionType.CALCULATE,
                    parameters = mapOf("expression" to "{{base}} * 2 + 5"),
                    outputVariableName = "calc"
                ),
                ActionStep(
                    type = ActionType.IF_CONDITION,
                    parameters = mapOf(
                        "left" to "{{calc}}",
                        "operator" to "GREATER_THAN",
                        "right" to "20"
                    ),
                    children = listOf(
                        ActionStep(
                            type = ActionType.FOR_EACH,
                            parameters = mapOf("items" to "a, b", "delimiter" to "COMMA"),
                            children = listOf(
                                ActionStep(
                                    type = ActionType.TEXT_BLOCK,
                                    parameters = mapOf("text" to "{{RepeatIndex}}:{{RepeatItem}}:{{calc}}")
                                )
                            )
                        )
                    ),
                    elseChildren = listOf(
                        ActionStep(
                            type = ActionType.TEXT_BLOCK,
                            parameters = mapOf("text" to "low")
                        )
                    )
                )
            )
        )

        val log = engine.run(shortcut, "UnitTest")
        assertEquals(ExecutionStatus.SUCCESS, log.status)
        assertEquals("2:b:25", log.finalOutput)
    }

    @Test
    fun `stop shortcut halts execution cleanly`() = runTest {
        val shortcut = Shortcut(
            id = "sc_stop",
            name = "Stop Test",
            steps = listOf(
                ActionStep(type = ActionType.TEXT_BLOCK, parameters = mapOf("text" to "first")),
                ActionStep(type = ActionType.STOP_SHORTCUT),
                ActionStep(type = ActionType.TEXT_BLOCK, parameters = mapOf("text" to "unreachable"))
            )
        )

        val log = engine.run(shortcut, "UnitTest")
        assertEquals(ExecutionStatus.SUCCESS, log.status)
        assertEquals("first", log.finalOutput)
    }

    @Test
    fun `nested run shortcut passes output and prevents infinite recursion`() = runTest {
        val child = Shortcut(
            id = "child",
            name = "Child",
            steps = listOf(
                ActionStep(type = ActionType.TEXT_BLOCK, parameters = mapOf("text" to "hello-from-child"))
            )
        )
        val parent = Shortcut(
            id = "parent",
            name = "Parent",
            steps = listOf(
                ActionStep(type = ActionType.RUN_SHORTCUT, parameters = mapOf("shortcutId" to "child")),
                ActionStep(type = ActionType.URL_ENCODE, parameters = mapOf("text" to "{{PreviousOutput}} world"))
            )
        )

        val log = engine.run(parent, "UnitTest") { id ->
            if (id == "child") child else null
        }
        assertEquals(ExecutionStatus.SUCCESS, log.status)
        assertEquals("hello-from-child+world", log.finalOutput)

        val recursive = Shortcut(
            id = "rec",
            name = "Recursive",
            steps = listOf(ActionStep(type = ActionType.RUN_SHORTCUT, parameters = mapOf("shortcutId" to "rec")))
        )
        val recLog = engine.run(recursive, "UnitTest") { recursive }
        assertEquals(ExecutionStatus.FAILED, recLog.status)
        assertTrue(recLog.errorMessage.orEmpty().contains("depth"))
    }

    @Test
    fun `shortcut bundle serializes and deserializes cleanly`() {
        val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }
        val bundle = ShortcutBundle(
            shortcuts = listOf(
                Shortcut(
                    id = "s1",
                    name = "Demo",
                    steps = listOf(ActionStep(type = ActionType.GET_JSON_VALUE, parameters = mapOf("path" to "a.b")))
                )
            ),
            automations = listOf(
                AutomationRule(
                    id = "a1",
                    name = "Morning",
                    shortcutId = "s1",
                    trigger = TriggerConfig.TimeOfDay(hour = 8, minute = 30)
                )
            )
        )

        val encoded = json.encodeToString(bundle)
        val decoded = json.decodeFromString<ShortcutBundle>(encoded)
        assertEquals(bundle, decoded)
    }

    @Test
    fun `records revert operations immediately including nested shortcuts`() = runTest {
        val recordingExecutor = object : ActionExecutor {
            override suspend fun execute(step: ActionStep, context: ExecutionContext): ActionResult {
                if (step.type == ActionType.CONTROL_VPN) {
                    context.recordRevert(
                        RevertOperation.VpnDisconnect("WIREGUARD_TUNNEL", "org.amnezia.awg", "Asanov_AWG_KZ")
                    )
                }
                return ActionResult(output = "ACTIVE", summary = "VPN on")
            }
        }
        val child = Shortcut(
            id = "child_vpn",
            name = "VPN",
            steps = listOf(ActionStep(type = ActionType.CONTROL_VPN))
        )
        val parent = Shortcut(
            id = "parent_vpn",
            name = "Parent",
            steps = listOf(ActionStep(type = ActionType.RUN_SHORTCUT, parameters = mapOf("shortcutId" to "child_vpn")))
        )
        val captured = mutableListOf<RevertOperation>()
        val log = WorkflowEngine(recordingExecutor).run(
            shortcut = parent,
            triggerSource = "UnitTest",
            onRevertRecorded = { captured.add(it) }
        ) { id -> if (id == "child_vpn") child else null }

        assertEquals(ExecutionStatus.SUCCESS, log.status)
        assertEquals(1, captured.size)
        assertEquals(
            RevertOperation.VpnDisconnect("WIREGUARD_TUNNEL", "org.amnezia.awg", "Asanov_AWG_KZ"),
            captured.first()
        )
    }
}
