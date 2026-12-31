package com.amrreda.swiftgrab.engine

object BatchUrlGenerator {

    private val urlRegex = Regex("""https?://[^\s<>"'\)\]]+""", RegexOption.IGNORE_CASE)
    private val numericPatternRegex = Regex("""\[(\d+)\s*-\s*(\d+)]""")
    private val alphaPatternRegex = Regex("""\[([a-zA-Z])\s*-\s*([a-zA-Z])]""")

    fun extractUrlsFromText(text: String): List<String> {
        return urlRegex.findAll(text)
            .map { it.value.trimEnd('.', ',', ';', ':') }
            .filter { FileCategoryDetector.isHttpUrl(it) }
            .distinct()
            .toList()
    }

    fun expandPattern(pattern: String, maxCount: Int = 200): List<String> {
        val trimmed = pattern.trim()
        if (trimmed.isBlank()) return emptyList()

        val numMatch = numericPatternRegex.find(trimmed)
        if (numMatch != null) {
            val startStr = numMatch.groupValues[1]
            val endStr = numMatch.groupValues[2]
            val start = startStr.toIntOrNull() ?: return emptyList()
            val end = endStr.toIntOrNull() ?: return emptyList()
            val width = if (startStr.startsWith("0") || endStr.startsWith("0")) {
                maxOf(startStr.length, endStr.length)
            } else {
                0
            }

            val step = if (start <= end) 1 else -1
            val results = mutableListOf<String>()
            var current = start
            while (results.size < maxCount) {
                val formatted = if (width > 0) {
                    current.toString().padStart(width, '0')
                } else {
                    current.toString()
                }
                results.add(trimmed.replaceRange(numMatch.range, formatted))
                if (current == end) break
                current += step
            }
            return results
        }

        val alphaMatch = alphaPatternRegex.find(trimmed)
        if (alphaMatch != null) {
            val startChar = alphaMatch.groupValues[1].first()
            val endChar = alphaMatch.groupValues[2].first()
            if (startChar.isUpperCase() != endChar.isUpperCase()) {
                return listOf(trimmed)
            }
            val step = if (startChar <= endChar) 1 else -1
            val results = mutableListOf<String>()
            var current = startChar
            while (results.size < maxCount) {
                results.add(trimmed.replaceRange(alphaMatch.range, current.toString()))
                if (current == endChar) break
                current = (current.code + step).toChar()
            }
            return results
        }

        return if (FileCategoryDetector.isHttpUrl(trimmed)) listOf(trimmed) else emptyList()
    }
}
