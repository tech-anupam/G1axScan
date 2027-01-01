package dev.anupam.g1axscan.core.engine

import java.util.Locale
import kotlin.math.abs

object FormulaEvaluator {
    private val cellRefRegex = Regex("""^([A-Za-z]+)(\d+)$""")
    private val funcRegex = Regex("""^([A-Za-z]+)\((.*)\)$""")

    fun evaluate(raw: String, getter: (col: Int, row: Int) -> String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("=")) return raw
        val expr = trimmed.drop(1).trim()
        if (expr.isEmpty()) return ""
        return runCatching {
            val value = evalExpr(expr, getter, mutableSetOf())
            formatNumber(value)
        }.getOrElse { "#ERR" }
    }

    fun evaluateNumeric(raw: String, getter: (col: Int, row: Int) -> String): Double? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val display = if (trimmed.startsWith("=")) evaluate(trimmed, getter) else trimmed
        val clean = display.replace(",", "").replace("$", "").replace("%", "").trim()
        val parsed = clean.toDoubleOrNull() ?: return null
        return if (display.trim().endsWith("%") && !trimmed.startsWith("=")) parsed else parsed
    }

    fun colLetter(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.append(('A' + (n % 26)))
            n = (n / 26) - 1
        }
        return sb.reverse().toString()
    }

    fun colIndex(letters: String): Int {
        var result = 0
        letters.uppercase(Locale.ENGLISH).forEach { ch ->
            result = result * 26 + (ch - 'A' + 1)
        }
        return result - 1
    }

    private fun evalExpr(expr: String, getter: (Int, Int) -> String, visited: MutableSet<String>): Double {
        val s = expr.trim()
        s.toDoubleOrNull()?.let { return it }

        val fnMatch = funcRegex.matchEntire(s)
        if (fnMatch != null && isSingleWrappedCall(s, fnMatch.groupValues[1].length)) {
            val name = fnMatch.groupValues[1].uppercase(Locale.ENGLISH)
            val argStr = fnMatch.groupValues[2]
            val args = splitTopLevelArgs(argStr)
            if (name == "IF") {
                return if (args.size < 3) 0.0
                else if (evalCondition(args[0], getter, visited)) evalExpr(args[1], getter, visited)
                else evalExpr(args[2], getter, visited)
            }
            val values = args.flatMap { arg -> expandArg(arg, getter, visited) }
            return when (name) {
                "SUM" -> values.sum()
                "AVG", "AVERAGE" -> if (values.isEmpty()) 0.0 else values.average()
                "MIN" -> values.minOrNull() ?: 0.0
                "MAX" -> values.maxOrNull() ?: 0.0
                "COUNT" -> values.size.toDouble()
                "ABS" -> abs(values.firstOrNull() ?: 0.0)
                else -> throw IllegalArgumentException("Unknown function")
            }
        }

        val addIdx = findTopLevelOp(s, charArrayOf('+', '-'), skipUnarySign = true)
        if (addIdx > 0) {
            val left = evalExpr(s.substring(0, addIdx), getter, visited)
            val right = evalExpr(s.substring(addIdx + 1), getter, visited)
            return if (s[addIdx] == '+') left + right else left - right
        }

        val mulIdx = findTopLevelOp(s, charArrayOf('*', '/'), skipUnarySign = false)
        if (mulIdx > 0) {
            val left = evalExpr(s.substring(0, mulIdx), getter, visited)
            val right = evalExpr(s.substring(mulIdx + 1), getter, visited)
            return if (s[mulIdx] == '*') left * right else {
                if (right == 0.0) throw ArithmeticException("Divide by zero")
                left / right
            }
        }

        if (s.startsWith("(") && s.endsWith(")") && isOuterParenWrapped(s)) {
            return evalExpr(s.substring(1, s.length - 1), getter, visited)
        }

        val ref = cellRefRegex.matchEntire(s)
        if (ref != null) {
            val key = s.uppercase(Locale.ENGLISH)
            if (!visited.add(key)) throw IllegalStateException("Circular ref")
            val c = colIndex(ref.groupValues[1])
            val r = ref.groupValues[2].toInt() - 1
            val raw = getter(c, r).trim()
            val value = when {
                raw.startsWith("=") -> evalExpr(raw.drop(1), getter, visited)
                raw.isEmpty() -> 0.0
                else -> raw.replace(",", "").replace("$", "").replace("%", "").trim().toDoubleOrNull() ?: 0.0
            }
            visited.remove(key)
            return value
        }

        throw IllegalArgumentException("Invalid expression")
    }

    private fun evalCondition(cond: String, getter: (Int, Int) -> String, visited: MutableSet<String>): Boolean {
        val ops = listOf(">=", "<=", "<>", "!=", "=", ">", "<")
        for (op in ops) {
            val idx = cond.indexOf(op)
            if (idx > 0) {
                val l = evalExpr(cond.substring(0, idx), getter, visited)
                val r = evalExpr(cond.substring(idx + op.length), getter, visited)
                return when (op) {
                    ">=" -> l >= r
                    "<=" -> l <= r
                    "<>", "!=" -> l != r
                    "=" -> abs(l - r) < 1e-9
                    ">" -> l > r
                    "<" -> l < r
                    else -> false
                }
            }
        }
        return evalExpr(cond, getter, visited) != 0.0
    }

    private fun expandArg(arg: String, getter: (Int, Int) -> String, visited: MutableSet<String>): List<Double> {
        val clean = arg.trim()
        if (clean.contains(":")) {
            val parts = clean.split(":")
            if (parts.size == 2) {
                val start = cellRefRegex.matchEntire(parts[0].trim())
                val end = cellRefRegex.matchEntire(parts[1].trim())
                if (start != null && end != null) {
                    val c1 = colIndex(start.groupValues[1])
                    val r1 = start.groupValues[2].toInt() - 1
                    val c2 = colIndex(end.groupValues[1])
                    val r2 = end.groupValues[2].toInt() - 1
                    val out = mutableListOf<Double>()
                    for (r in minOf(r1, r2)..maxOf(r1, r2)) {
                        for (c in minOf(c1, c2)..maxOf(c1, c2)) {
                            val raw = getter(c, r).trim()
                            if (raw.startsWith("=")) {
                                out.add(evalExpr(raw.drop(1), getter, visited))
                            } else {
                                raw.replace(",", "").replace("$", "").replace("%", "").trim().toDoubleOrNull()?.let {
                                    out.add(it)
                                }
                            }
                        }
                    }
                    return out
                }
            }
        }
        return listOf(evalExpr(clean, getter, visited))
    }

    private fun splitTopLevelArgs(s: String): List<String> {
        val out = mutableListOf<String>()
        var depth = 0
        var start = 0
        s.forEachIndexed { idx, ch ->
            when (ch) {
                '(' -> depth++
                ')' -> depth--
                ',' -> if (depth == 0) {
                    out.add(s.substring(start, idx))
                    start = idx + 1
                }
            }
        }
        out.add(s.substring(start))
        return out.filter { it.isNotBlank() }
    }

    private fun isSingleWrappedCall(s: String, nameLen: Int): Boolean {
        if (nameLen >= s.length || s[nameLen] != '(') return false
        var depth = 0
        for (i in nameLen until s.length) {
            when (s[i]) {
                '(' -> depth++
                ')' -> {
                    depth--
                    if (depth == 0) return i == s.lastIndex
                }
            }
        }
        return false
    }

    private fun isOuterParenWrapped(s: String): Boolean {
        if (!s.startsWith("(") || !s.endsWith(")")) return false
        var depth = 0
        for (i in s.indices) {
            when (s[i]) {
                '(' -> depth++
                ')' -> {
                    depth--
                    if (depth == 0) return i == s.lastIndex
                }
            }
        }
        return false
    }

    private fun findTopLevelOp(s: String, ops: CharArray, skipUnarySign: Boolean): Int {
        var depth = 0
        for (i in s.lastIndex downTo 1) {
            val ch = s[i]
            when (ch) {
                ')' -> depth++
                '(' -> depth--
                else -> if (depth == 0 && ch in ops) {
                    if (skipUnarySign && (ch == '+' || ch == '-')) {
                        val prev = s.substring(0, i).trimEnd().lastOrNull()
                        if (prev == null || prev in charArrayOf('+', '-', '*', '/', '(')) {
                            continue
                        }
                    }
                    return i
                }
            }
        }
        return -1
    }

    private fun formatNumber(value: Double): String {
        if (abs(value - value.toLong()) < 1e-9) return value.toLong().toString()
        return String.format(Locale.ENGLISH, "%.2f", value)
    }
}
