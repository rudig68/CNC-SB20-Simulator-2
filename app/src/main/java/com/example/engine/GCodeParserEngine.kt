package com.example.engine

import com.example.domain.model.CodeOrigin
import com.example.domain.model.GCodeWord
import com.example.domain.model.ParsedBlock
import com.example.domain.model.Sb20rManualCatalog

/**
 * Native Kotlin G-Code Parser tailored for STAR SB-20R type G (FANUC Series 0i-TD, Type A).
 *
 * Capabilities:
 * - Parses multi-command blocks, line numbers, sequence numbers (N), program IDs (O),
 *   block-skip '/', comments '(...)' and ';...', macro assignments '#522=0.04',
 *   and coordinate/modal addresses X, Y, Z, C, U, V, W, H, I, J, K, R, F, S, T, G, M, P, Q, A, B, L.
 * - Separates verified ISO/FANUC codes from Star-unique codes.
 * - Flags unverified/unknown codes explicitly as UNKNOWN / NEED VERIFICATION without fabricating functions.
 */
class GCodeParserEngine {

    private val macroAssignRegex = Regex("""#(\d+)\s*=\s*([+-]?\d+(?:\.\d+)?)""")
    private val wordRegex = Regex("""([A-Za-z])\s*(#\d+|[+-]?(?:\d+(?:\.\d*)?|\.\d+))""")

    fun parse(programText: String): List<ParsedBlock> {
        if (programText.isBlank()) return emptyList()

        val lines = programText.lines()
        val result = ArrayList<ParsedBlock>(lines.size)

        lines.forEachIndexed { idx, originalLine ->
            val lineNum = idx + 1
            result.add(parseLine(lineNum, originalLine))
        }
        return result
    }

    fun parseLine(lineNumber: Int, rawLine: String): ParsedBlock {
        val trimmed = rawLine.trim()
        if (trimmed.isEmpty() || trimmed == "%") {
            return ParsedBlock(
                lineNumber = lineNumber,
                rawLine = rawLine,
                isEmpty = true
            )
        }

        val syntaxErrors = mutableListOf<String>()
        val comments = mutableListOf<String>()

        // 1. Extract semicolon comments
        var work = trimmed
        val semiIndex = work.indexOf(';')
        if (semiIndex >= 0) {
            val cmt = work.substring(semiIndex + 1).trim()
            if (cmt.isNotEmpty()) comments.add(cmt)
            work = work.substring(0, semiIndex).trim()
        }

        // 2. Extract parenthesized comments (...)
        val strippedBuilder = StringBuilder()
        var i = 0
        while (i < work.length) {
            when (work[i]) {
                '(' -> {
                    val closeIdx = work.indexOf(')', i + 1)
                    if (closeIdx < 0) {
                        syntaxErrors.add("Komentar '(' tidak ditutup dengan ')' pada baris $lineNumber")
                        comments.add(work.substring(i + 1).trim())
                        i = work.length
                    } else {
                        val cmt = work.substring(i + 1, closeIdx).trim()
                        if (cmt.isNotEmpty()) comments.add(cmt)
                        i = closeIdx + 1
                    }
                }
                ')' -> {
                    syntaxErrors.add("Karakter ')' tanpa pembuka '(' pada baris $lineNumber")
                    i++
                }
                else -> {
                    strippedBuilder.append(work[i])
                    i++
                }
            }
        }

        var codePart = strippedBuilder.toString().trim()
        if (codePart.isEmpty()) {
            return ParsedBlock(
                lineNumber = lineNumber,
                rawLine = rawLine,
                comments = comments,
                syntaxErrors = syntaxErrors,
                isEmpty = comments.isEmpty() && syntaxErrors.isEmpty()
            )
        }

        // 3. Check optional block skip '/'
        var isBlockSkip = false
        if (codePart.startsWith("/")) {
            isBlockSkip = true
            // Support / or /2 style block skip
            codePart = codePart.drop(1).trimStart()
            if (codePart.isNotEmpty() && codePart[0].isDigit() &&
                (codePart.length == 1 || codePart[1].isWhitespace())
            ) {
                codePart = codePart.drop(1).trimStart()
            }
        }

        // 4. Extract macro variable assignments e.g. #522=0.04
        val macroAssignments = mutableMapOf<Int, Double>()
        codePart = macroAssignRegex.replace(codePart) { match ->
            val varNum = match.groupValues[1].toIntOrNull()
            val numVal = match.groupValues[2].toDoubleOrNull()
            if (varNum != null && numVal != null) {
                macroAssignments[varNum] = numVal
            } else {
                syntaxErrors.add("Sintaks makro tidak valid '${match.value}' pada baris $lineNumber")
            }
            " "
        }.trim()

        // 5. Tokenize G-code words and verify no unparsed garbage remains
        val words = mutableListOf<GCodeWord>()
        val gCodes = mutableListOf<Int>()
        val mCodes = mutableListOf<Int>()
        val unknownCodes = mutableListOf<String>()
        var sequenceNumber: Int? = null
        var programNumber: String? = null

        val consumedRanges = mutableListOf<IntRange>()
        for (match in wordRegex.findAll(codePart)) {
            consumedRanges.add(match.range)
            val letter = match.groupValues[1].first().uppercaseChar()
            val rawVal = match.groupValues[2]

            val macroVar = if (rawVal.startsWith("#")) rawVal.drop(1).toIntOrNull() else null
            val numericVal = if (macroVar == null) rawVal.toDoubleOrNull() else null

            if (macroVar == null && numericVal == null) {
                syntaxErrors.add("Nilai numerik tidak valid untuk alamat '$letter$rawVal'")
                continue
            }

            when (letter) {
                'O' -> {
                    programNumber = "O$rawVal"
                }
                'N' -> {
                    sequenceNumber = numericVal?.toInt()
                }
                'G' -> {
                    val gInt = numericVal?.toInt()
                    if (gInt != null) {
                        gCodes.add(gInt)
                        if (Sb20rManualCatalog.classifyGCode(gInt) == CodeOrigin.UNKNOWN_NEED_VERIFICATION) {
                            unknownCodes.add("G$rawVal")
                        }
                    }
                    words.add(GCodeWord(letter, rawVal, numericVal, macroVar))
                }
                'M' -> {
                    val mInt = numericVal?.toInt()
                    if (mInt != null) {
                        mCodes.add(mInt)
                        if (Sb20rManualCatalog.classifyMCode(mInt) == CodeOrigin.UNKNOWN_NEED_VERIFICATION) {
                            unknownCodes.add("M$rawVal")
                        }
                    }
                    words.add(GCodeWord(letter, rawVal, numericVal, macroVar))
                }
                in VALID_ADDRESSES -> {
                    words.add(GCodeWord(letter, rawVal, numericVal, macroVar))
                }
                else -> {
                    syntaxErrors.add("Alamat huruf tidak dikenal '$letter$rawVal' pada baris $lineNumber")
                }
            }
        }

        // Check leftover non-whitespace characters that did not match any valid word
        val leftover = buildString {
            codePart.forEachIndexed { idx, ch ->
                val inside = consumedRanges.any { idx in it }
                if (!inside && !ch.isWhitespace()) {
                    append(ch)
                }
            }
        }
        if (leftover.isNotEmpty()) {
            syntaxErrors.add("Token/sintaks tidak dikenal '$leftover' pada baris $lineNumber")
        }

        return ParsedBlock(
            lineNumber = lineNumber,
            rawLine = rawLine,
            sequenceNumber = sequenceNumber,
            isBlockSkip = isBlockSkip,
            programNumber = programNumber,
            comments = comments,
            words = words,
            gCodes = gCodes,
            mCodes = mCodes,
            macroAssignments = macroAssignments,
            syntaxErrors = syntaxErrors,
            unknownCodes = unknownCodes,
            isEmpty = false
        )
    }

    companion object {
        private val VALID_ADDRESSES = setOf(
            'A', 'B', 'C', 'D', 'E', 'F', 'H', 'I', 'J', 'K', 'L',
            'P', 'Q', 'R', 'S', 'T', 'U', 'V', 'W', 'X', 'Y', 'Z'
        )
    }
}
