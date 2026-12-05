package com.flowshortcuts.app.engine

import android.content.Context
import com.flowshortcuts.app.data.ShortcutRepository
import com.flowshortcuts.app.domain.model.ActionType
import com.flowshortcuts.app.domain.model.ExecutionLog
import com.flowshortcuts.app.domain.model.ExecutionStatus
import com.flowshortcuts.app.domain.model.RevertOperation
import com.flowshortcuts.app.domain.model.Shortcut
import com.flowshortcuts.app.domain.model.StepLogEntry
import com.flowshortcuts.app.system.AndroidActionExecutor
import com.flowshortcuts.app.system.ShortcutWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ShortcutRunner(
    private val context: Context,
    private val repository: ShortcutRepository
) {
    private val executor = AndroidActionExecutor(context)
    private val engine = WorkflowEngine(executor)
    private val runnerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _runningShortcutId = MutableStateFlow<String?>(null)
    val runningShortcutId: StateFlow<String?> = _runningShortcutId.asStateFlow()

    private val _lastRunResult = MutableStateFlow<ExecutionLog?>(null)
    val lastRunResult: StateFlow<ExecutionLog?> = _lastRunResult.asStateFlow()

    suspend fun runShortcutSync(
        shortcut: Shortcut,
        triggerSource: String,
        extraVariables: Map<String, String> = emptyMap(),
        onRevertRecorded: ((RevertOperation) -> Unit)? = null
    ): ExecutionLog {
        _runningShortcutId.value = shortcut.id
        return try {
            val systemVars = executor.buildDynamicSystemVariables()
            val merged = systemVars + extraVariables
            val log = engine.run(
                shortcut = shortcut,
                triggerSource = triggerSource,
                initialVariables = merged,
                onRevertRecorded = onRevertRecorded,
                shortcutLookup = { id -> repository.getShortcutById(id) }
            )
            if (log.status == ExecutionStatus.SUCCESS) {
                repository.incrementRunCount(shortcut.id)
            }
            repository.appendLog(log)
            _lastRunResult.value = log
            ShortcutWidgetProvider.requestRefresh(context)
            log
        } finally {
            _runningShortcutId.value = null
        }
    }

    fun runShortcutAsync(
        shortcutId: String,
        triggerSource: String,
        extraVariables: Map<String, String> = emptyMap(),
        onRevertRecorded: ((RevertOperation) -> Unit)? = null,
        onFinished: ((ExecutionLog) -> Unit)? = null
    ): Job? {
        val shortcut = repository.getShortcutById(shortcutId) ?: return null
        return runnerScope.launch {
            val log = runShortcutSync(shortcut, triggerSource, extraVariables, onRevertRecorded)
            onFinished?.invoke(log)
        }
    }

    fun revertOperationsAsync(
        shortcutId: String,
        shortcutName: String,
        operations: List<RevertOperation>,
        reason: String
    ) {
        if (operations.isEmpty()) return
        runnerScope.launch {
            val startedAt = System.currentTimeMillis()
            val stepLogs = mutableListOf<StepLogEntry>()
            var errorMsg: String? = null
            var status = ExecutionStatus.SUCCESS

            for (op in operations.asReversed()) {
                val stepStart = System.currentTimeMillis()
                try {
                    val summary = executor.revert(op)
                    if (!summary.isNullOrBlank()) {
                        stepLogs.add(
                            StepLogEntry(
                                stepId = "revert_${op.hashCode()}",
                                actionType = actionTypeForRevert(op),
                                summary = summary,
                                durationMs = System.currentTimeMillis() - stepStart
                            )
                        )
                    }
                } catch (t: Throwable) {
                    status = ExecutionStatus.FAILED
                    errorMsg = t.message ?: t::class.simpleName
                    stepLogs.add(
                        StepLogEntry(
                            stepId = "revert_${op.hashCode()}",
                            actionType = actionTypeForRevert(op),
                            summary = errorMsg ?: "Revert failed",
                            isError = true,
                            durationMs = System.currentTimeMillis() - stepStart
                        )
                    )
                }
            }

            if (stepLogs.isNotEmpty()) {
                val log = ExecutionLog(
                    shortcutId = shortcutId,
                    shortcutName = "$shortcutName (Откат)",
                    triggerSource = reason,
                    timestamp = startedAt,
                    durationMs = System.currentTimeMillis() - startedAt,
                    status = status,
                    errorMessage = errorMsg,
                    stepLogs = stepLogs
                )
                repository.appendLog(log)
                ShortcutWidgetProvider.requestRefresh(context)
            }
        }
    }

    private fun actionTypeForRevert(op: RevertOperation): ActionType = when (op) {
        is RevertOperation.VpnDisconnect -> ActionType.CONTROL_VPN
        is RevertOperation.RestoreDnd -> ActionType.SET_DND
        is RevertOperation.RestoreFlashlight -> ActionType.TOGGLE_FLASHLIGHT
        is RevertOperation.RestoreBrightness -> ActionType.SET_BRIGHTNESS
        is RevertOperation.RestoreVolume -> ActionType.SET_VOLUME
        is RevertOperation.RestoreRingerMode -> ActionType.SET_RINGER_MODE
        is RevertOperation.PauseMedia -> ActionType.MEDIA_CONTROL
        is RevertOperation.DisconnectBluetooth -> ActionType.CONNECT_BLUETOOTH
    }

    fun clearLastResult() {
        _lastRunResult.value = null
    }
}
