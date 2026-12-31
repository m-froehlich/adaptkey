// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import java.math.BigDecimal
import java.math.MathContext
import kotlin.math.PI
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.cos
import kotlin.math.tan
import kotlin.math.sqrt

/**
 * D-674: the calculator evaluation grammar — the pure half of the "=" chip feature.
 *
 * The service's contract (see the plan `calculator-evaluation.md`): every commit of a bare `=`
 * commits verbatim as always; afterwards [evaluate] looks at the text before the caret and
 * extracts the maximal *term* — a backward walk over term tokens only, ended by the first
 * foreign character (the [SignFlip] precedent). A term that carries math intent is parsed with
 * a small recursive-descent grammar and evaluated; the formatted result is what the additive
 * suggestion-bar chip offers, and the chip tap inserts it right after the `=` (the service owns
 * the whitespace mirror via [anchor]).
 *
 * Term tokens: ASCII digits plus the [CalculatorLocale] decimal separator; the operators
 * `+ − × ÷ / ^` (both minus forms — U+2212 from the calculator page and the ASCII hyphen from
 * the number row's 6-left corner — normalize to the same operator; `^` admitted as the one
 * newly reachable operator via the number row's 6-left hint); parentheses; `π`; `√` (prefix);
 * superscript digits `⁰¹²³⁴⁵⁶⁷⁸⁹` (postfix powers — D-105 popups and the calculator page's
 * ²/³ hints produce these); `%` (postfix ÷100, the Gboard/Samsung convention, deliberately NOT
 * the additive reading); `°` (postfix annotation marking its operand as given in degrees, so
 * the trig functions convert it while a standalone "90°" still prints 90); spaces *between*
 * tokens; and the six lowercase function/angle words `sin cos tan log deg rad`. A letter run is
 * part of the term only if it **fully segments** into that vocabulary by greedy longest-match,
 * case-sensitively — the calculator page's deg/rad keys commit their labels verbatim, so a
 * leading `deg` glues onto the function word ("degsin30" parses; "blog", "radar", "tangent",
 * "logic" and the capitalised German "Rad" reject).
 *
 * Deliberately outside the grammar (they end the walk): thousands separators and currency
 * glyphs, ASCII `*`/`&` (code contexts), any uppercase function spelling. D-718: where one of
 * [TERM_BREAKERS] ends the walk between two digits, there is no term at all - the walk
 * would have cut a number or a calculation in two and offered a wrong result. There is no implicit
 * detection anywhere — without a deliberate `=` nothing ever evaluates, so prose ranges
 * ("3-4", "2012-2015") never fire.
 *
 * The extracted term must carry math intent: at least one operator, function, `π`, `√` or
 * postfix — "42=" and "Blog 100 =" stay exactly as typed, with no chip and no error.
 *
 * Evaluation is IEEE double — sufficient for this scale; ÷0 yields ±Infinity, 0/0 NaN, and any
 * non-finite result is reported as [Evaluation.formatted] = null (the service's error chip).
 * Formatting ([format]) rounds to 12 significant digits and strips trailing zeros, so
 * 0.1+0.2 prints as 0.3; integers print without a fraction; negatives keep the ASCII hyphen
 * (field-safe, never U+2212 in output); there is no scientific notation (plain-decimal print
 * only, a documented limit).
 *
 * Pure and JVM-testable ([MathTermTest]); the service applies its results (D-669/D-670's
 * pure-policy precedent, no Robolectric harness).
 */
object MathTerm {

    /**
     * D-674: the calculator grammar's own function and angle words. The service's learning
     * lockout reads this set — these six lowercase tokens never learn anywhere, as words or as
     * n-gram context, whether or not they were typed as part of a term ("rad"/"log" as ordinary
     * words are rare enough that the loss is negligible; the capitalised German "Rad" is
     * unaffected — the set is case-sensitive, exactly like the segmentation).
     */
    val FUNCTION_TOKENS = setOf("sin", "cos", "tan", "log", "deg", "rad")

    /**
     * How far back the service reads before the caret when extracting a term. Generous for any
     * realistic term with spaces and function words, small enough to stay a cheap single
     * [android.view.inputmethod.InputConnection.getTextBeforeCursor] round-trip.
     */
    const val LOOKBACK = 96

    private const val MINUS_SIGN = '−' // U+2212, the calculator page's minus key
    private const val TIMES = '×'
    private const val DIVIDE = '÷'
    private const val PI_CHAR = 'π'
    private const val SQRT = '√'

    /**
     * D-718: foreign characters that belong to a number or a calculation when they stand between
     * two digits (see [splitsCalculation] for spaces around them): the other locale's decimal or the thousands separator, both apostrophes
     * (Swiss grouping), and the ASCII spellings of times and divided by.
     */
    private const val TERM_BREAKERS = ".,'\u2019*:"

    /** The superscript digits (D-105/D-92 popups), mapped to their plain values. */
    private val SUPERSCRIPTS = mapOf(
        '⁰' to '0', '¹' to '1', '²' to '2', '³' to '3', '⁴' to '4',
        '⁵' to '5', '⁶' to '6', '⁷' to '7', '⁸' to '8', '⁹' to '9'
    )

    /** A term is reported as `[term, formatted]`; [formatted] is null for ÷0/∞/NaN (error chip). */
    data class Evaluation(val term: String, val formatted: String?)

    /** The anchor state behind the committed `=` while a chip is alive. */
    data class Anchor(
        /** The whitespace run between the `=` and the caret (possibly empty). */
        val whitespace: String,
        /** What a chip tap inserts before the result: nothing when whitespace is already there
         * (typed spaces are never touched), the mirrored one space when the user left none but
         * whitespace sat before the `=`, nothing otherwise. */
        val insertionPrefix: String
    )

    /**
     * Extracts and evaluates the term in [before] (the text immediately before the caret, which
     * ends with the just-committed `=`), or null when there is no valid term with math intent —
     * the caller's cue to show no chip at all. [decimalSeparator] is the CalculatorLocale
     * separator (the same resolver the calculator page's keys use).
     */
    fun evaluate(before: String, decimalSeparator: Char): Evaluation? {
        var end = before.length
        // The term always sits before the `=` that triggered this; without it there is nothing.
        if (end == 0 || before[end - 1] != '=') return null
        end--
        // The whitespace run the user may have typed between the term and the `=` is boundary,
        // not term content (and never part of the walk's collection).
        while (end > 0 && before[end - 1].isWhitespace()) end--
        val start = termStart(before, end, decimalSeparator) ?: return null
        val term = before.substring(start, end)
        if (!hasIntent(term, decimalSeparator)) return null
        val tokens = tokenize(term, decimalSeparator) ?: return null
        val value = Parser(tokens).parse() ?: return null
        return if (value.isFinite()) {
            Evaluation(term, format(value, decimalSeparator))
        } else {
            Evaluation(term, null)
        }
    }

    /**
     * The chip's aliveness check, re-derived from the live document on every render and every
     * tap (the D-657 takeover discipline — a stale chip can never act). The chip stays alive
     * exactly while [before] still ends with the anchored `term` + `=` + a whitespace run:
     * spaces typed behind the `=` keep it, whitespace-only backspaces keep it, a non-whitespace
     * keystroke, a backspace past the `=` (or into the term), a caret move away and a field
     * change all break the match and kill it.
     */
    fun anchor(before: String, term: String): Anchor? {
        // The whitespace run behind the '=' comes off first - typed spaces mean the text does
        // NOT end with the '=' itself.
        var wsStart = before.length
        while (wsStart > 0 && before[wsStart - 1].isWhitespace()) wsStart--
        if (wsStart == 0 || before[wsStart - 1] != '=') return null
        val equalsIndex = wsStart - 1
        // The term ends at the `=` up to the whitespace run the user may have typed between
        // them (evaluate strips that run when arming — the anchor must tolerate the same gap).
        var termEnd = equalsIndex
        while (termEnd > 0 && before[termEnd - 1].isWhitespace()) termEnd--
        val termStart = termEnd - term.length
        if (termStart < 0 || !before.regionMatches(termStart, term, 0, term.length)) return null
        val whitespace = before.substring(equalsIndex + 1)
        // The mirror rule reads the character immediately before the `=` itself (the user's
        // contract): a typed whitespace run behind the `=` is kept as-is and nothing is added;
        // otherwise one space is inserted exactly when whitespace sat immediately before the `=`.
        val insertionPrefix = when {
            whitespace.isNotEmpty() -> ""
            equalsIndex == 0 || before[equalsIndex - 1].isWhitespace() -> " "
            else -> ""
        }
        return Anchor(whitespace, insertionPrefix)
    }

    /**
     * Formats [value] for the chip and the insertion: 12 significant digits, trailing zeros and
     * float noise stripped (0.1+0.2 → 0.3), integers without a fraction, plain-decimal only
     * (never scientific notation), ASCII hyphen for negatives, [decimalSeparator] as the
     * separator. Non-finite values never reach this (the caller shows the error chip).
     */
    fun format(value: Double, decimalSeparator: Char): String {
        if (value == 0.0) return "0" // never "-0"
        val rounded = BigDecimal(value).round(MathContext(12)).stripTrailingZeros()
        return rounded.toPlainString().replace('.', decimalSeparator)
    }

    /**
     * The backward walk: from [end] over term tokens only, the first foreign character ending
     * the walk ([SignFlip]'s precedent). Whitespace is collected only *between* tokens; a letter
     * run joins only when it fully segments into [FUNCTION_TOKENS]; everything else (`,` `:`
     * currency glyphs, `~` `&` `|`, `*`, any other letter run) ends the walk. Returns the term's
     * start index, or null when no token at all was collected or one of [TERM_BREAKERS] stands
     * between two digits (D-718: no chip is better than the result of half a term).
     */
    private fun termStart(before: String, end: Int, decimalSeparator: Char): Int? {
        var i = end
        var sawToken = false
        while (i > 0) {
            val c = before[i - 1]
            when {
                c.isWhitespace() -> {
                    if (!sawToken) return null
                    i--
                }
                isTermChar(c, decimalSeparator) -> {
                    sawToken = true
                    i--
                }
                c.isLetter() -> {
                    val runEnd = i
                    while (i > 0 && before[i - 1].isLetter()) i--
                    // Round-1 device fix: a letter run that does not segment ENDS the walk —
                    // the term collected so far stays. Rejecting the whole walk here (the old
                    // return null) broke every term embedded behind prose: "Das ist 15 + 13="
                    // never reached "15 + 13". ("Blog 100=" had passed by coincidence — its
                    // intended outcome happened to equal the broken one.)
                    if (!segmented(before.substring(i, runEnd))) {
                        i = runEnd
                        break
                    }
                    sawToken = true
                }
                c in TERM_BREAKERS && splitsCalculation(before, i - 1, end) -> return null
                else -> return if (sawToken) i else null
            }
        }
        return if (sawToken) i else null
    }

    /**
     * Whether the character of [TERM_BREAKERS] at [index] stands between two digits, looking no
     * further than [end]. For `*` it is enough that a value ends before it ("2*(3+4)", "(1+2)*3").
     * Spaces around it are allowed for `*`, and for `:` only on both sides, as "Teil 3: 5+2=" is
     * prose. A line break never counts as a space: "* 5+2=" may be a list item.
     */
    private fun splitsCalculation(before: String, index: Int, end: Int): Boolean {
        var left = index - 1
        while (left >= 0 && isInlineSpace(before[left])) left--
        if (before[index] == '*') return left >= 0 && endsValue(before[left])
        var right = index + 1
        while (right < end && isInlineSpace(before[right])) right++
        if (left < 0 || right >= end || !before[left].isDigit() || !before[right].isDigit()) return false
        val spaceBefore = left < index - 1
        val spaceAfter = right > index + 1
        return if (before[index] == ':') spaceBefore == spaceAfter else !spaceBefore && !spaceAfter
    }

    /** Whether [c] can be the last character of a value: a digit, a closing parenthesis, π or a postfix. */
    private fun endsValue(c: Char): Boolean {
        return c.isDigit() || c == ')' || c == PI_CHAR || c == '%' || c == '°' || SUPERSCRIPTS.containsKey(c)
    }

    private fun isInlineSpace(c: Char): Boolean = c.isWhitespace() && c != '\n' && c != '\r'

    private fun isTermChar(c: Char, decimalSeparator: Char): Boolean {
        return c.isDigit() || c == decimalSeparator || c == '+' || c == MINUS_SIGN || c == '-' ||
            c == TIMES || c == DIVIDE || c == '/' || c == '^' || c == '(' || c == ')' ||
            c == PI_CHAR || c == SQRT || c == '%' || c == '°' || SUPERSCRIPTS.containsKey(c)
    }

    /** Greedy longest-match segmentation of a letter run into [FUNCTION_TOKENS] (case-sensitive). */
    private fun segmented(run: String): Boolean {
        var i = 0
        while (i < run.length) {
            val match = FUNCTION_TOKENS.filter { run.startsWith(it, i) }.maxByOrNull { it.length } ?: return false
            i += match.length
        }
        return true
    }

    /** Math intent: at least one operator, function word, π, √ or postfix — parens alone and a
     * bare number never count, so "42=" and "(42)=" stay literal. */
    private fun hasIntent(term: String, decimalSeparator: Char): Boolean {
        return term.any { c ->
            c.isLetter() || c == PI_CHAR || c == SQRT || c == '%' || c == '°' ||
                c == '+' || c == MINUS_SIGN || c == '-' || c == TIMES || c == DIVIDE ||
                c == '/' || c == '^' || SUPERSCRIPTS.containsKey(c)
        }
    }

    // ---------------------------------------------------------------- the token model

    private sealed class Token {
        /** A number literal; [text] uses `.` as its separator (normalized for parsing). */
        data class Number(val text: String) : Token()
        data class Op(val symbol: Char) : Token() // one of + - * / ^
        data class Superscript(val digits: String) : Token()
        data class Function(val name: String) : Token() // sin cos tan log
        data class Angle(val word: String) : Token() // deg rad — prepass-extracted, never parsed
        object Pi : Token()
        object Sqrt : Token()
        object Percent : Token()
        object Degree : Token()
        object LParen : Token()
        object RParen : Token()
    }

    /** Forward tokenization of the walked term; null on a malformed literal (two separators). */
    private fun tokenize(term: String, decimalSeparator: Char): List<Token>? {
        val tokens = ArrayList<Token>()
        var i = 0
        while (i < term.length) {
            val c = term[i]
            when {
                c.isWhitespace() -> i++
                c.isDigit() || c == decimalSeparator -> {
                    val numberStart = i
                    var separators = 0
                    while (i < term.length && (term[i].isDigit() || term[i] == decimalSeparator)) {
                        if (term[i] == decimalSeparator) separators++
                        i++
                    }
                    if (separators > 1) return null
                    val text = term.substring(numberStart, i)
                    val normalized = if (decimalSeparator == '.') text else text.replace(decimalSeparator, '.')
                    tokens.add(Token.Number(normalized))
                }
                SUPERSCRIPTS.containsKey(c) -> {
                    val digits = StringBuilder()
                    while (i < term.length && SUPERSCRIPTS.containsKey(term[i])) {
                        digits.append(SUPERSCRIPTS[term[i]])
                        i++
                    }
                    tokens.add(Token.Superscript(digits.toString()))
                }
                c == PI_CHAR -> { tokens.add(Token.Pi); i++ }
                c == SQRT -> { tokens.add(Token.Sqrt); i++ }
                c == '%' -> { tokens.add(Token.Percent); i++ }
                c == '°' -> { tokens.add(Token.Degree); i++ }
                c == '(' -> { tokens.add(Token.LParen); i++ }
                c == ')' -> { tokens.add(Token.RParen); i++ }
                c == '+' || c == MINUS_SIGN || c == '-' || c == TIMES || c == DIVIDE || c == '/' || c == '^' -> {
                    tokens.add(Token.Op(operatorSymbol(c)))
                    i++
                }
                c.isLetter() -> {
                    val runStart = i
                    while (i < term.length && term[i].isLetter()) i++
                    val run = term.substring(runStart, i)
                    var j = 0
                    while (j < run.length) {
                        val match = FUNCTION_TOKENS.filter { run.startsWith(it, j) }.maxByOrNull { it.length } ?: return null
                        tokens.add(if (match == "deg" || match == "rad") Token.Angle(match) else Token.Function(match))
                        j += match.length
                    }
                }
                else -> return null
            }
        }
        return tokens
    }

    private fun operatorSymbol(c: Char): Char = when (c) {
        MINUS_SIGN -> '-'
        TIMES -> '*'
        DIVIDE -> '/'
        else -> c
    }

    // ---------------------------------------------------------------- the parser

    /**
     * Recursive descent over the token list. Precedence, low → high: `+ −`; `× ÷ /` and implicit
     * multiplication (a value followed by π, `(`, `√` or a function — "2π", "3(4+5)", "2√9",
     * "2sin30"); unary minus; `^` right-associative and binding tighter than unary minus
     * ("-2^2" = -4, "2^-3" legal); postfix `² ³ ⁿ % °` binding tightest; parentheses above all.
     * A `deg`/`rad` token anywhere in the term sets the trig angle mode for the whole term, the
     * last one winning; absent a token the default is degrees (the angle-unit key's own label).
     */
    private class Parser(tokens: List<Token>) {

        /** A parsed value: [degrees] marks an operand a `°` postfix annotated as given in
         * degrees (the only state a trig function ever reads; plain arithmetic drops it). */
        private data class Val(val v: Double, val degrees: Boolean = false)

        private var tokens: List<Token> = tokens

        private var pos = 0

        private var mode: String = "deg"

        fun parse(): Double? {
            if (tokens.isEmpty()) return null
            // The angle mode: the last deg/rad token anywhere in the term wins (prepass — the
            // tokens themselves parse away; "30deg45" leaves "30 45", which then fails to parse).
            mode = tokens.filterIsInstance<Token.Angle>().lastOrNull()?.word ?: "deg"
            tokens = tokens.filterNot { it is Token.Angle }
            val value = parseExpr()
            return if (pos == tokens.size) value?.v else null
        }

        /** expr := term (('+' | '-') term)* */
        private fun parseExpr(): Val? {
            var left = parseTerm() ?: return null
            while (peek() is Token.Op && (peek() as Token.Op).symbol.let { it == '+' || it == '-' }) {
                val symbol = (peek() as Token.Op).symbol
                pos++
                val right = parseTerm() ?: return null
                left = Val(if (symbol == '+') left.v + right.v else left.v - right.v)
            }
            return left
        }

        /** term := unary ((('×'|'÷'|'/') | implicit) unary)* */
        private fun parseTerm(): Val? {
            var left = parseUnary() ?: return null
            while (pos < tokens.size) {
                val t = tokens[pos]
                if (t is Token.Op && (t.symbol == '*' || t.symbol == '/')) {
                    pos++
                    val right = parseUnary() ?: return null
                    left = Val(if (t.symbol == '*') left.v * right.v else left.v / right.v)
                } else if (startsImplicitValue(t)) {
                    val right = parseUnary() ?: return null
                    left = Val(left.v * right.v)
                } else {
                    break
                }
            }
            return left
        }

        /** Implicit multiplication: a completed value directly followed by π, `(`, `√` or a
         * function call — never by a bare number ("2 3" is two tokens, not 6). */
        private fun startsImplicitValue(t: Token): Boolean {
            return t is Token.Pi || t is Token.LParen || t is Token.Sqrt || t is Token.Function
        }

        /** unary := '-' unary | power */
        private fun parseUnary(): Val? {
            val t = peek()
            if (t is Token.Op && t.symbol == '-') {
                pos++
                val operand = parseUnary() ?: return null
                return Val(-operand.v, operand.degrees)
            }
            return parsePower()
        }

        /** power := postfix ('^' unary)? — right-associative via the unary recursion. */
        private fun parsePower(): Val? {
            val base = parsePostfix() ?: return null
            val t = peek()
            if (t is Token.Op && t.symbol == '^') {
                pos++
                val exponent = parseUnary() ?: return null
                return Val(base.v.pow(exponent.v))
            }
            return base
        }

        /** postfix := primary (superscript-run | '%' | '°')* — binding tightest. */
        private fun parsePostfix(): Val? {
            var value = parsePrimary() ?: return null
            while (pos < tokens.size) {
                when (val t = tokens[pos]) {
                    is Token.Superscript -> {
                        pos++
                        value = Val(value.v.pow(t.digits.toDouble()))
                    }
                    is Token.Percent -> {
                        pos++
                        value = Val(value.v / 100.0)
                    }
                    is Token.Degree -> {
                        pos++
                        value = Val(value.v, degrees = true)
                    }
                    else -> return value
                }
            }
            return value
        }

        /** primary := number | π | '(' expr ')' | '√' unary | function */
        private fun parsePrimary(): Val? {
            val t = peek()
            return when (t) {
                is Token.Number -> {
                    pos++
                    val value = t.text.toDoubleOrNull() ?: return null
                    Val(value)
                }
                is Token.Pi -> {
                    pos++
                    Val(PI)
                }
                is Token.LParen -> {
                    pos++
                    val inner = parseExpr() ?: return null
                    if (peek() !is Token.RParen) return null
                    pos++
                    Val(inner.v, inner.degrees)
                }
                is Token.Sqrt -> {
                    pos++
                    val operand = parseUnary() ?: return null
                    Val(sqrt(operand.v))
                }
                is Token.Function -> {
                    pos++
                    // The argument binds tighter than '^' (sin30^2 = (sin30)^2, calculator
                    // convention); "sin30", "sin(30)" and "sin(3+4)" all reach here. A `°`-annotated
                    // argument converts regardless of the mode; otherwise the mode decides, with
                    // degrees the default (the angle-unit key's own label).
                    val argument = parsePostfix() ?: return null
                    val radians = when {
                        argument.degrees -> argument.v * PI / 180.0
                        mode == "rad" -> argument.v
                        else -> argument.v * PI / 180.0
                    }
                    val result = when (t.name) {
                        "sin" -> sin(radians)
                        "cos" -> cos(radians)
                        "tan" -> tan(radians)
                        else -> log10(argument.v) // log = base 10; ln stays out (no key anywhere)
                    }
                    Val(result)
                }
                else -> null
            }
        }

        private fun peek(): Token? = tokens.getOrNull(pos)
    }
}
