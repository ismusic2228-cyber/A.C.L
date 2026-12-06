package com.flowshortcuts.app.engine

import com.flowshortcuts.app.domain.model.ConditionOperator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VariableResolverTest {

    @Test
    fun `resolve replaces placeholders and missing keys become empty`() {
        val vars = mapOf("name" to "Alex", "BatteryLevel" to "84")
        val resolved = VariableResolver.resolve(
            "Hello {{name}}, battery={{BatteryLevel}}%, unknown={{missing}}",
            vars
        )
        assertEquals("Hello Alex, battery=84%, unknown=", resolved)
    }

    @Test
    fun `resolve extracts nested json object and array paths`() {
        val json = """
            {
              "current_weather": { "temperature": 21.5 },
              "items": [
                { "title": "first" },
                { "title": "second" }
              ]
            }
        """.trimIndent()
        val vars = mapOf("resp" to json)

        assertEquals("21.5", VariableResolver.resolve("{{resp.current_weather.temperature}}", vars))
        assertEquals("second", VariableResolver.resolve("{{resp.items.1.title}}", vars))
        assertNull(VariableResolver.extractJsonPath(json, "items.99.title"))
    }

    @Test
    fun `evaluateCondition handles numeric and text comparisons`() {
        assertTrue(VariableResolver.evaluateCondition("10", ConditionOperator.GREATER_THAN, "2"))
        assertFalse(VariableResolver.evaluateCondition("2", ConditionOperator.GREATER_THAN, "10"))
        assertTrue(VariableResolver.evaluateCondition("Hello World", ConditionOperator.CONTAINS, "world"))
        assertTrue(VariableResolver.evaluateCondition("   ", ConditionOperator.IS_EMPTY, ""))
        assertTrue(VariableResolver.evaluateCondition("abc", ConditionOperator.IS_NOT_EMPTY, ""))
        assertTrue(VariableResolver.evaluateCondition("42", ConditionOperator.EQUALS, "42"))
    }
}
