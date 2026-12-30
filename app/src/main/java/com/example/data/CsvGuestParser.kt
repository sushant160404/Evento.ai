package com.example.data

import java.util.UUID

data class ParsedGuestDraft(
    val id: String = UUID.randomUUID().toString().replace("-", "").take(20),
    val guestName: String,
    val phoneNumber: String,
    val partySize: Int = 1,
    val language: AssistantLanguage = AssistantLanguage.ENGLISH,
    val dietaryNote: String? = null
)

object CsvGuestParser {
    private val headerKeywords = setOf("name", "guest", "guestname", "phone", "mobile", "number")

    fun parse(csvContent: String): List<ParsedGuestDraft> {
        val lines = csvContent
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()
        if (lines.isEmpty()) return emptyList()

        val drafts = mutableListOf<ParsedGuestDraft>()
        lines.forEachIndexed { index, line ->
            val columns = splitCsvLine(line).map { it.trim() }
            if (columns.size < 2) return@forEachIndexed
            val firstNormalized = columns[0].lowercase().replace(" ", "")
            val secondNormalized = columns[1].lowercase().replace(" ", "")
            if (index == 0 && (firstNormalized in headerKeywords || secondNormalized in headerKeywords)) {
                return@forEachIndexed
            }

            val name = columns[0].take(120)
            val phone = normalizeIndianPhone(columns[1]).take(40)
            if (name.isBlank() || phone.length < 3) return@forEachIndexed

            val partySize = columns.getOrNull(2)?.toIntOrNull()?.coerceIn(1, 50) ?: 1
            val langRaw = columns.getOrNull(3)?.lowercase().orEmpty()
            val language = if (langRaw.startsWith("hi") || langRaw.contains("हिन्दी")) {
                AssistantLanguage.HINDI
            } else {
                AssistantLanguage.ENGLISH
            }
            val dietary = columns.getOrNull(4)?.takeIf { it.isNotBlank() }?.take(200)

            drafts += ParsedGuestDraft(
                guestName = name,
                phoneNumber = phone,
                partySize = partySize,
                language = language,
                dietaryNote = dietary
            )
        }
        return drafts
    }

    fun normalizeIndianPhone(raw: String): String {
        val trimmed = raw.trim()
        val digitsOnly = trimmed.filter { it.isDigit() }
        return when {
            trimmed.startsWith("+") && digitsOnly.length >= 10 -> trimmed
            digitsOnly.length == 10 -> "+91 ${digitsOnly.substring(0, 5)} ${digitsOnly.substring(5)}"
            digitsOnly.length == 12 && digitsOnly.startsWith("91") ->
                "+91 ${digitsOnly.substring(2, 7)} ${digitsOnly.substring(7)}"
            else -> trimmed
        }
    }

    private fun splitCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == ',' && !inQuotes -> {
                    result.add(current.toString())
                    current.clear()
                }
                else -> current.append(ch)
            }
            i++
        }
        result.add(current.toString())
        return result
    }
}
