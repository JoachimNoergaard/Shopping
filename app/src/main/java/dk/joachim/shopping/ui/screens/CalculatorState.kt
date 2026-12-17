package dk.joachim.shopping.ui.screens

import java.io.Serializable
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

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

internal data class CalculatorTerm(val number: String, val operation: CalculatorOperation) : Serializable

internal data class CalculatorState(
    private val terms: List<CalculatorTerm> = emptyList(),
    private val entry: String = "",
    private val finished: Boolean = false
) : Serializable {
    val expression: String
        get() = buildString {
            for (term in terms) {
                if (isNotEmpty()) append(' ')
                append(term.number)
                append(' ')
                append(term.operation.symbol)
            }
            if (entry.isNotEmpty()) {
                if (isNotEmpty()) append(' ')
                append(entry)
            }
        }

    // Evaluate from left to right, as when pressing an operator on the keypad.
    val runningResult: String?
        get() {
            var result = (terms.firstOrNull()?.number ?: entry.ifEmpty { "0" }).toBigDecimal()
            for ((index, term) in terms.withIndex()) {
                val nextNumber = terms.getOrNull(index + 1)?.number ?: entry
                if (nextNumber.isEmpty()) break
                result = term.operation.apply(result, nextNumber.toBigDecimal()) ?: return null
            }
            return result.toDisplayString()
        }

    fun enter(key: String): CalculatorState {
        val state = if (finished) CalculatorState() else this
        val current = state.entry
        val next = when {
            key == "." -> if ('.' in current) current else "${current.ifEmpty { "0" }}."
            current == "0" -> key
            current.count { it.isDigit() } < MathContext.DECIMAL64.precision -> current + key
            else -> current
        }
        return state.copy(entry = next)
    }

    fun delete(): CalculatorState {
        if (entry.isNotEmpty()) return copy(entry = entry.dropLast(1), finished = false)
        val lastTerm = terms.lastOrNull() ?: return this
        return CalculatorState(terms = terms.dropLast(1), entry = lastTerm.number)
    }

    fun select(nextOperation: CalculatorOperation): CalculatorState {
        if (entry.isEmpty() && terms.isNotEmpty()) {
            val replacement = terms.last().copy(operation = nextOperation)
            return CalculatorState(terms = terms.dropLast(1) + replacement)
        }
        if (runningResult == null) return this
        return CalculatorState(terms = terms + CalculatorTerm(entry.ifEmpty { "0" }, nextOperation))
    }

    fun equalsResult(): CalculatorState {
        if (terms.isEmpty() || entry.isEmpty()) return this
        return copy(finished = true)
    }
}

private fun BigDecimal.toDisplayString(): String {
    val rounded = if (scale() > 2) setScale(2, RoundingMode.HALF_UP) else this
    val normalized = rounded.stripTrailingZeros()
    val integerDigits = (normalized.precision().toLong() - normalized.scale()).coerceAtLeast(1)
    val fractionalDigits = normalized.scale().coerceAtLeast(0)
    return if (integerDigits + fractionalDigits <= 18) {
        normalized.toPlainString()
    } else {
        normalized.toString()
    }
}
