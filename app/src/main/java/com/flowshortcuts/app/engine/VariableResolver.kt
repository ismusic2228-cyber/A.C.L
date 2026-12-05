package com.flowshortcuts.app.engine

import com.flowshortcuts.app.domain.model.ConditionOperator
import org.json.JSONArray
import org.json.JSONObject

object VariableResolver {

    private val pattern = Regex("""\{\{\s*([a-zA-Z0-9_.\-]+)\s*\}\}""")

    fun resolve(template: String, variables: Map<String, String>): String {
        if (!template.contains("{{")) return template
        return pattern.replace(template) { match ->
            val key = match.groupValues[1]
            lookupVariable(key, variables) ?: ""
        }
    }

    fun lookupVariable(key: String, variables: Map<String, String>): String? {
        variables[key]?.let { return it }

        val firstDot = key.indexOf('.')
        if (firstDot <= 0) return null

        val rootName = key.substring(0, firstDot)
        val jsonPath = key.substring(firstDot + 1)
        val rootValue = variables[rootName] ?: return null
        return extractJsonPath(rootValue, jsonPath)
    }

    fun extractJsonPath(jsonText: String, path: String): String? {
        val trimmed = jsonText.trim()
        if (trimmed.isEmpty() || path.isBlank()) return null

        var current: Any? = try {
            when {
                trimmed.startsWith("{") -> JSONObject(trimmed)
                trimmed.startsWith("[") -> JSONArray(trimmed)
                else -> return null
            }
        } catch (_: Exception) {
            return null
        }

        val segments = path.split('.')
        for (segment in segments) {
            current = when (current) {
                is JSONObject -> if (current.has(segment)) current.opt(segment) else null
                is JSONArray -> {
                    val index = segment.toIntOrNull() ?: return null
                    if (index in 0 until current.length()) current.opt(index) else null
                }
                else -> return null
            }
            if (current == null || current == JSONObject.NULL) return null
        }

        return current.toString()
    }

    fun evaluateCondition(
        left: String,
        operator: ConditionOperator,
        right: String
    ): Boolean {
        return when (operator) {
            ConditionOperator.EQUALS -> left.trim() == right.trim()
            ConditionOperator.NOT_EQUALS -> left.trim() != right.trim()
            ConditionOperator.CONTAINS -> left.contains(right, ignoreCase = true)
            ConditionOperator.NOT_CONTAINS -> !left.contains(right, ignoreCase = true)
            ConditionOperator.IS_EMPTY -> left.isBlank()
            ConditionOperator.IS_NOT_EMPTY -> left.isNotBlank()
            ConditionOperator.GREATER_THAN -> compareNumbers(left, right) > 0
            ConditionOperator.LESS_THAN -> compareNumbers(left, right) < 0
        }
    }

    private fun compareNumbers(left: String, right: String): Int {
        val leftNum = left.trim().replace(',', '.').toDoubleOrNull()
        val rightNum = right.trim().replace(',', '.').toDoubleOrNull()
        return if (leftNum != null && rightNum != null) {
            leftNum.compareTo(rightNum)
        } else {
            left.compareTo(right)
        }
    }
}
