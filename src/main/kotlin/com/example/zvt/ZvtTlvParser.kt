package com.example.zvt

data class ZvtTag(
    val id: Int,
    val value: ByteArray
)

object ZvtTlvParser {
    fun parseSingleByteTags(payload: ByteArray): List<ZvtTag> {
        val tags = mutableListOf<ZvtTag>()
        var index = 0

        while (index < payload.size) {
            if (index + 2 > payload.size) {
                throw ZvtParseException("Incomplete TLV header at payload index $index.")
            }

            val tag = payload[index].toInt() and 0xFF
            val length = payload[index + 1].toInt() and 0xFF
            val valueStart = index + 2
            val valueEnd = valueStart + length

            if (valueEnd > payload.size) {
                throw ZvtParseException("TLV length $length exceeds payload size for tag 0x%02X.".format(tag))
            }

            tags += ZvtTag(tag, payload.copyOfRange(valueStart, valueEnd))
            index = valueEnd
        }

        return tags
    }
}
