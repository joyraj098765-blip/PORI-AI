package com.poriai.app

import java.math.BigDecimal
import kotlin.math.pow

/**
 * Small, deterministic offline arithmetic evaluator.
 * It intentionally accepts expressions only; it never guesses at natural-language equations.
 */
internal object PoriMathEngine {
    fun evaluate(question: String): String? {
        if (question.length > 160) return null
        val normalized = question
            .replace('০', '0').replace('১', '1').replace('২', '2').replace('৩', '3')
            .replace('৪', '4').replace('৫', '5').replace('৬', '6').replace('৭', '7')
            .replace('৮', '8').replace('৯', '9')
            .replace('٫', '.').replace('×', '*').replace('÷', '/').replace('−', '-')
            .replace(",", "")
            .replace("কত", "").replace("হবে", "").replace("সমান", "")
            .replace("হিসাব করো", "").replace("calculate", "", ignoreCase = true)
            .replace("solve", "", ignoreCase = true)
            .replace("?", "").replace("=", "")
            .trim()
        if (normalized.isBlank() || !normalized.any { it in "+-*/%^" }) return null
        if (!normalized.matches(Regex("[0-9\\s.+*/%()\\-^]+"))) return null
        return runCatching {
            val value = Parser(normalized).parse()
            if (!value.isFinite() || kotlin.math.abs(value) > 1.0e100) return null
            val result = BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
            "হিসাবের ফলাফল: $result"
        }.getOrNull()
    }

    private class Parser(private val source: String) {
        private var index = 0

        fun parse(): Double {
            val result = expression()
            spaces()
            require(index == source.length) { "Unexpected input" }
            return result
        }

        private fun expression(): Double {
            var value = term()
            while (true) {
                spaces()
                value = when {
                    take('+') -> value + term()
                    take('-') -> value - term()
                    else -> return value
                }
            }
        }

        private fun term(): Double {
            var value = unary()
            while (true) {
                spaces()
                value = when {
                    take('*') -> value * unary()
                    take('/') -> {
                        val divisor = unary()
                        require(divisor != 0.0) { "Division by zero" }
                        value / divisor
                    }
                    take('%') -> {
                        val divisor = power()
                        require(divisor != 0.0) { "Division by zero" }
                        value % divisor
                    }
                    else -> return value
                }
            }
        }

        private fun power(): Double {
            val base = primary()
            spaces()
            if (!take('^')) return base
            val exponent = unary()
            require(kotlin.math.abs(exponent) <= 12.0) { "Exponent too large" }
            return base.powSafe(exponent)
        }

        private fun unary(): Double {
            spaces()
            return when {
                take('+') -> unary()
                take('-') -> -unary()
                else -> primary()
            }
        }

        private fun primary(): Double {
            spaces()
            if (take('(')) {
                val value = expression()
                spaces()
                require(take(')')) { "Missing closing parenthesis" }
                return value
            }
            val start = index
            var dotSeen = false
            while (index < source.length) {
                val ch = source[index]
                if (ch.isDigit()) index++
                else if (ch == '.' && !dotSeen) { dotSeen = true; index++ }
                else break
            }
            require(index > start) { "Number expected" }
            return source.substring(start, index).toDouble()
        }

        private fun spaces() { while (index < source.length && source[index].isWhitespace()) index++ }
        private fun take(char: Char): Boolean {
            if (index < source.length && source[index] == char) { index++; return true }
            return false
        }

        private fun Double.powSafe(exponent: Double): Double = this.pow(exponent)
    }
}
