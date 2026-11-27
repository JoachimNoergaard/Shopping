package dk.joachim.shopping.ui.screens

import java.io.Serializable
import java.math.BigDecimal
import java.math.MathContext

internal enum class CalculatorOperation(val symbol: String) {
    ADD("+"),
    SUBTRACT("−"),
    MULTIPLY("×"),
    DIVIDE("÷");

    fun apply(left: BigDecimal, right: BigDecimal): BigDecimal? = when (this) {
        ADD -> left.add(right, MathContext.DECIMAL64)
        SUBTRACT -> left.subtract(right, MathContext.DECIMAL64)
        MULTIPLY -> left.multiply(right, MathContext.DECIMAL64)
        DIVIDE -> if (right.signum() == 0) null else left.divide(right, MathContext.DECIMAL64)
    }
}

internal data class CalculatorState(
    val display: String? = "0",
    val leftOperand: String? = null,
    val operation: CalculatorOperation? = null,
    private val enteringNumber: Boolean = true
) : Serializable {
    fun enter(key: String): CalculatorState {
        val current = display?.takeIf { enteringNumber } ?: "0"
        val next = when {
            key == "." -> if ('.' in current) current else "$current."
            current == "0" -> key
            current.count { it.isDigit() } < MathContext.DECIMAL64.precision -> current + key
            else -> current
        }
        return copy(display = next, enteringNumber = true)
    }

    fun delete(): CalculatorState {
        if (!enteringNumber || display == null) return this
        return copy(display = display.dropLast(1).ifEmpty { "0" })
    }

    fun select(nextOperation: CalculatorOperation): CalculatorState {
        val value = (if (operation != null && enteringNumber) equalsResult().display else display)
            ?: return CalculatorState(display = null)
        val operand = value.toBigDecimal().toDisplayString()
        return CalculatorState(
            display = operand,
            leftOperand = operand,
            operation = nextOperation,
            enteringNumber = false
        )
    }

    fun equalsResult(): CalculatorState {
        if (!enteringNumber || operation == null || leftOperand == null || display == null) return this
        val result = operation.apply(leftOperand.toBigDecimal(), display.toBigDecimal())
        return CalculatorState(display = result?.toDisplayString(), enteringNumber = false)
    }
}

private fun BigDecimal.toDisplayString(): String {
    val normalized = stripTrailingZeros()
    val integerDigits = (normalized.precision().toLong() - normalized.scale()).coerceAtLeast(1)
    val fractionalDigits = normalized.scale().coerceAtLeast(0)
    return if (integerDigits + fractionalDigits <= 18) {
        normalized.toPlainString()
    } else {
        normalized.toString()
    }
}
