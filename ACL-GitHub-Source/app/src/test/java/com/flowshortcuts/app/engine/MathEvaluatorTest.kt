package com.flowshortcuts.app.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class MathEvaluatorTest {

    @Test
    fun `evaluates precedence and parentheses`() {
        val result = MathEvaluator.evaluate("2 + 3 * (4 - 1) - 5 / 2")
        assertEquals(8.5, result, 1e-9)
        assertEquals("8.5", MathEvaluator.formatResult(result))
    }

    @Test
    fun `evaluates unary minus and modulo`() {
        val result = MathEvaluator.evaluate("-10 + 17 % 5")
        assertEquals("-8", MathEvaluator.formatResult(result))
    }

    @Test(expected = ArithmeticException::class)
    fun `division by zero throws`() {
        MathEvaluator.evaluate("10 / (2 - 2)")
    }
}
