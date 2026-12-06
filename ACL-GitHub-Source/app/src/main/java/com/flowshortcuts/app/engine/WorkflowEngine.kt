package com.flowshortcuts.app.engine

import com.flowshortcuts.app.domain.model.ActionStep
import com.flowshortcuts.app.domain.model.ActionType
import com.flowshortcuts.app.domain.model.ConditionOperator
import com.flowshortcuts.app.domain.model.ExecutionLog
import com.flowshortcuts.app.domain.model.ExecutionStatus
import com.flowshortcuts.app.domain.model.RevertOperation
import com.flowshortcuts.app.domain.model.Shortcut
import com.flowshortcuts.app.domain.model.StepLogEntry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

data class ActionResult(
    val output: String? = null,
    val summary: String = ""
)

interface ActionExecutor {
    suspend fun execute(step: ActionStep, context: ExecutionContext): ActionResult
    suspend fun revert(operation: RevertOperation): String? = null
}

class StopShortcutSignal : Throwable()

class ExecutionContext(
    initialVariables: Map<String, String> = emptyMap(),
    val recursionDepth: Int = 0,
    val shortcutLookup: suspend (String) -> Shortcut? = { null },
    private val onRevertRecorded: ((RevertOperation) -> Unit)? = null
) {
    val variables: MutableMap<String, String> = initialVariables.toMutableMap()
    val stepLogs: MutableList<StepLogEntry> = mutableListOf()
    val revertOperations: MutableList<RevertOperation> = mutableListOf()

    fun resolve(template: String): String = VariableResolver.resolve(template, variables)

    fun setPreviousOutput(value: String?) {
        if (value != null) {
            variables["PreviousOutput"] = value
        }
    }

    fun recordRevert(op: RevertOperation) {
        revertOperations.add(op)
        onRevertRecorded?.invoke(op)
    }

    internal fun childContextForNestedRun(): ExecutionContext = ExecutionContext(
        initialVariables = variables,
        recursionDepth = recursionDepth + 1,
        shortcutLookup = shortcutLookup,
        onRevertRecorded = onRevertRecorded
    )
}

class WorkflowEngine(
    private val actionExecutor: ActionExecutor
) {
    companion object {
        const val MAX_RECURSION_DEPTH = 10
        const val MAX_LOOP_ITERATIONS = 500
    }

    suspend fun run(
        shortcut: Shortcut,
        triggerSource: String,
        initialVariables: Map<String, String> = emptyMap(),
        onRevertRecorded: ((RevertOperation) -> Unit)? = null,
        shortcutLookup: suspend (String) -> Shortcut? = { null }
    ): ExecutionLog {
        val startedAt = System.currentTimeMillis()
        val context = ExecutionContext(
            initialVariables = initialVariables,
            recursionDepth = 0,
            shortcutLookup = shortcutLookup,
            onRevertRecorded = onRevertRecorded
        )

        var status = ExecutionStatus.SUCCESS
        var errorMessage: String? = null

        try {
            executeSteps(shortcut.steps, context)
        } catch (_: StopShortcutSignal) {
            status = ExecutionStatus.SUCCESS
        } catch (ce: CancellationException) {
            status = ExecutionStatus.CANCELLED
            errorMessage = ce.message ?: "Cancelled"
            throw ce
        } catch (t: Throwable) {
            status = ExecutionStatus.FAILED
            errorMessage = t.message ?: t::class.simpleName
        }

        val duration = System.currentTimeMillis() - startedAt
        return ExecutionLog(
            shortcutId = shortcut.id,
            shortcutName = shortcut.name,
            triggerSource = triggerSource,
            timestamp = startedAt,
            durationMs = duration,
            status = status,
            finalOutput = context.variables["PreviousOutput"],
            errorMessage = errorMessage,
            stepLogs = context.stepLogs.toList()
        )
    }

    private suspend fun executeSteps(steps: List<ActionStep>, context: ExecutionContext) {
        for (step in steps) {
            currentCoroutineContext().ensureActive()
            executeSingleStep(step, context)
        }
    }

    private suspend fun executeSingleStep(step: ActionStep, context: ExecutionContext) {
        val stepStart = System.currentTimeMillis()
        try {
            when (step.type) {
                ActionType.COMMENT -> {
                    val note = context.resolve(step.parameters["text"].orEmpty())
                    recordLog(step, "Comment: ${note.take(60)}", null, false, stepStart, context)
                }

                ActionType.WAIT -> {
                    val seconds = context.resolve(step.parameters["seconds"].orEmpty())
                        .toDoubleOrNull()?.coerceIn(0.0, 3600.0) ?: 1.0
                    delay((seconds * 1000).toLong())
                    recordLog(step, "Waited ${seconds}s", null, false, stepStart, context)
                }

                ActionType.SET_VARIABLE -> {
                    val name = context.resolve(step.parameters["name"].orEmpty()).trim()
                    val value = context.resolve(step.parameters["value"].orEmpty())
                    if (name.isNotEmpty()) {
                        context.variables[name] = value
                    }
                    context.setPreviousOutput(value)
                    recordLog(step, "Set $name", value.take(120), false, stepStart, context)
                }

                ActionType.STOP_SHORTCUT -> {
                    recordLog(step, "Stopped shortcut", null, false, stepStart, context)
                    throw StopShortcutSignal()
                }

                ActionType.IF_CONDITION -> {
                    val left = context.resolve(step.parameters["left"].orEmpty())
                    val right = context.resolve(step.parameters["right"].orEmpty())
                    val opName = step.parameters["operator"] ?: ConditionOperator.CONTAINS.name
                    val operator = runCatching { ConditionOperator.valueOf(opName) }
                        .getOrDefault(ConditionOperator.CONTAINS)

                    val matched = VariableResolver.evaluateCondition(left, operator, right)
                    recordLog(
                        step,
                        "If '$left' $operator '$right' -> $matched",
                        matched.toString(),
                        false,
                        stepStart,
                        context
                    )
                    if (matched) {
                        executeSteps(step.children, context)
                    } else {
                        executeSteps(step.elseChildren, context)
                    }
                }

                ActionType.REPEAT_COUNT -> {
                    val rawCount = context.resolve(step.parameters["count"].orEmpty())
                    val count = (rawCount.toIntOrNull() ?: 1).coerceIn(0, MAX_LOOP_ITERATIONS)
                    recordLog(step, "Repeat $count times", null, false, stepStart, context)
                    val previousIndex = context.variables["RepeatIndex"]
                    for (i in 1..count) {
                        context.variables["RepeatIndex"] = i.toString()
                        executeSteps(step.children, context)
                    }
                    if (previousIndex != null) {
                        context.variables["RepeatIndex"] = previousIndex
                    } else {
                        context.variables.remove("RepeatIndex")
                    }
                }

                ActionType.FOR_EACH -> {
                    val rawItems = context.resolve(step.parameters["items"].orEmpty())
                    val delimiterType = step.parameters["delimiter"] ?: "NEWLINE"
                    val items = when (delimiterType) {
                        "COMMA" -> rawItems.split(",")
                        "SPACE" -> rawItems.split(Regex("\\s+"))
                        else -> rawItems.lines()
                    }.map { it.trim() }.filter { it.isNotEmpty() }.take(MAX_LOOP_ITERATIONS)

                    recordLog(step, "For each (${items.size} items)", null, false, stepStart, context)
                    val prevIndex = context.variables["RepeatIndex"]
                    val prevItem = context.variables["RepeatItem"]

                    items.forEachIndexed { idx, item ->
                        context.variables["RepeatIndex"] = (idx + 1).toString()
                        context.variables["RepeatItem"] = item
                        context.setPreviousOutput(item)
                        executeSteps(step.children, context)
                    }

                    if (prevIndex != null) context.variables["RepeatIndex"] = prevIndex else context.variables.remove("RepeatIndex")
                    if (prevItem != null) context.variables["RepeatItem"] = prevItem else context.variables.remove("RepeatItem")
                }

                ActionType.CALCULATE -> {
                    val expr = context.resolve(step.parameters["expression"].orEmpty())
                    val value = MathEvaluator.evaluate(expr)
                    val formatted = MathEvaluator.formatResult(value)
                    bindStepOutput(step, formatted, context)
                    recordLog(step, "$expr = $formatted", formatted, false, stepStart, context)
                }

                ActionType.RUN_SHORTCUT -> {
                    if (context.recursionDepth >= MAX_RECURSION_DEPTH) {
                        throw IllegalStateException("Max shortcut nesting depth ($MAX_RECURSION_DEPTH) exceeded")
                    }
                    val targetId = context.resolve(step.parameters["shortcutId"].orEmpty()).trim()
                    val nested = context.shortcutLookup(targetId)
                        ?: throw IllegalArgumentException("Target shortcut not found: $targetId")

                    val nestedContext = context.childContextForNestedRun()
                    try {
                        executeSteps(nested.steps, nestedContext)
                    } catch (_: StopShortcutSignal) {
                        // Nested shortcut stopped cleanly
                    }
                    val nestedOut = nestedContext.variables["PreviousOutput"]
                    bindStepOutput(step, nestedOut, context)
                    context.stepLogs.addAll(nestedContext.stepLogs)
                    context.revertOperations.addAll(nestedContext.revertOperations)
                    recordLog(step, "Ran '${nested.name}'", nestedOut?.take(120), false, stepStart, context)
                }

                ActionType.TEXT_BLOCK -> {
                    val text = context.resolve(step.parameters["text"].orEmpty())
                    bindStepOutput(step, text, context)
                    recordLog(step, "Text (${text.length} chars)", text.take(120), false, stepStart, context)
                }

                ActionType.REPLACE_TEXT -> {
                    val input = context.resolve(step.parameters["input"].orEmpty())
                    val find = context.resolve(step.parameters["find"].orEmpty())
                    val replaceWith = context.resolve(step.parameters["replaceWith"].orEmpty())
                    val result = if (find.isEmpty()) input else input.replace(find, replaceWith)
                    bindStepOutput(step, result, context)
                    recordLog(step, "Replaced '$find'", result.take(120), false, stepStart, context)
                }

                ActionType.SPLIT_TEXT -> {
                    val input = context.resolve(step.parameters["input"].orEmpty())
                    val delimiter = context.resolve(step.parameters["delimiter"].orEmpty()).ifEmpty { "," }
                    val result = input.split(delimiter).joinToString("\n") { it.trim() }
                    bindStepOutput(step, result, context)
                    recordLog(step, "Split by '$delimiter'", result.take(120), false, stepStart, context)
                }

                ActionType.GET_JSON_VALUE -> {
                    val json = context.resolve(step.parameters["json"].orEmpty())
                    val path = context.resolve(step.parameters["path"].orEmpty())
                    val extracted = VariableResolver.extractJsonPath(json, path) ?: ""
                    bindStepOutput(step, extracted, context)
                    recordLog(step, "JSON[$path]", extracted.take(120), false, stepStart, context)
                }

                ActionType.URL_ENCODE -> {
                    val raw = context.resolve(step.parameters["text"].orEmpty())
                    val encoded = URLEncoder.encode(raw, StandardCharsets.UTF_8.name())
                    bindStepOutput(step, encoded, context)
                    recordLog(step, "URL encoded", encoded.take(120), false, stepStart, context)
                }

                ActionType.PARSE_URL -> {
                    val mode = step.parameters["mode"] ?: "EXTRACT_FIRST"
                    val input = context.resolve(step.parameters["input"].orEmpty())
                    val paramName = context.resolve(step.parameters["paramName"].orEmpty())
                    val paramValue = context.resolve(step.parameters["paramValue"].orEmpty())
                    val result = UrlTools.execute(mode, input, paramName, paramValue)
                    bindStepOutput(step, result, context)
                    recordLog(step, "URL[$mode]", result.take(120), false, stepStart, context)
                }

                else -> {
                    val result = actionExecutor.execute(step, context)
                    bindStepOutput(step, result.output, context)
                    recordLog(
                        step,
                        result.summary.ifEmpty { step.type.name },
                        result.output?.take(120),
                        false,
                        stepStart,
                        context
                    )
                }
            }
        } catch (signal: StopShortcutSignal) {
            throw signal
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            recordLog(step, t.message ?: "Error", null, true, stepStart, context)
            throw t
        }
    }

    private fun bindStepOutput(step: ActionStep, output: String?, context: ExecutionContext) {
        if (output == null) return
        context.setPreviousOutput(output)
        val varName = step.outputVariableName?.trim()
        if (!varName.isNullOrEmpty()) {
            context.variables[varName] = output
        }
    }

    private fun recordLog(
        step: ActionStep,
        summary: String,
        outputPreview: String?,
        isError: Boolean,
        startTimeMs: Long,
        context: ExecutionContext
    ) {
        context.stepLogs.add(
            StepLogEntry(
                stepId = step.id,
                actionType = step.type,
                summary = summary,
                outputPreview = outputPreview,
                isError = isError,
                durationMs = System.currentTimeMillis() - startTimeMs
            )
        )
    }
}
