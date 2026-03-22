package com.example.zvt

object ZvtHexInputParser {
    fun parseHexTrace(input: String): ByteArray {
        val normalized = input
            .replace("|", " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        if (normalized.isEmpty()) {
            throw ZvtParseException("Hex input is empty.")
        }

        val tokens = normalized.split(" ")
        return ByteArray(tokens.size) { index ->
            val token = tokens[index]
            if (!token.matches(Regex("[0-9A-Fa-f]{2}"))) {
                throw ZvtParseException("Invalid hex token '$token' at position $index.")
            }
            token.toInt(16).toByte()
        }
    }
}

