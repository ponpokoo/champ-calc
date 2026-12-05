package com.pokechamp.calc.data.master

/**
 * Fast Japanese + English incremental search normalizer & matcher.
 * - Converts Katakana (ァ..ヶ) to Hiragana (ぁ..ゖ)
 * - Converts Full-width ASCII (！..～) to Half-width ASCII
 * - Normalizes ASCII to lowercase and strips extra whitespace
 */
object KanaSearchNormalizer {

    private val whitespaceRegex = Regex("[\\s　]+")

    fun normalize(input: String): String {
        if (input.isEmpty()) return ""
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val mapped = when (ch) {
                in '\u30A1'..'\u30F6' -> (ch.code - 0x60).toChar() // Katakana -> Hiragana
                in '\uFF01'..'\uFF5E' -> (ch.code - 0xFEE0).toChar() // Fullwidth ASCII -> Halfwidth
                '\u3000' -> ' ' // Ideographic space
                'ー', '－', '―', '‐' -> 'ー'
                else -> ch
            }
            sb.append(mapped.lowercaseChar())
        }
        return sb.toString().trim()
    }

    fun tokenize(query: String): List<String> {
        val norm = normalize(query)
        if (norm.isEmpty()) return emptyList()
        return norm.split(whitespaceRegex).filter { it.isNotEmpty() }
    }

    /**
     * Returns match quality score (lower is better), or null if not matched.
     *  0 = exact match on primary name or search key
     *  1 = prefix match on primary Japanese name
     *  2 = prefix match on any search key / English name
     *  3 = substring match on primary Japanese name
     *  4 = substring match on any search key / English name
     */
    fun matchScore(
        tokens: List<String>,
        normalizedPrimaryName: String,
        normalizedKeys: List<String>
    ): Int? {
        if (tokens.isEmpty()) return 0

        var worstScore = 0
        for (token in tokens) {
            val tokenScore = when {
                normalizedPrimaryName == token -> 0
                normalizedKeys.any { it == token } -> 0
                normalizedPrimaryName.startsWith(token) -> 1
                normalizedKeys.any { it.startsWith(token) } -> 2
                normalizedPrimaryName.contains(token) -> 3
                normalizedKeys.any { it.contains(token) } -> 4
                else -> return null
            }
            if (tokenScore > worstScore) {
                worstScore = tokenScore
            }
        }
        return worstScore
    }
}
