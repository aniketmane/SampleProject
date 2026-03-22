package com.example.zvt

class ZvtParser(
    private val config: ZvtParserConfig = ZvtParserConfig()
) {
    fun parse(bytes: ByteArray): ZvtFrame {
        require(bytes.isNotEmpty()) { "Input cannot be empty." }

        if (config.supportSingleByteControlFrames && bytes.size == 1) {
            val controlByte = ZvtControlByte.from(bytes[0].toInt())
                ?: throw ZvtParseException("Unknown control byte 0x%02X.".format(bytes[0].toInt() and 0xFF))
            return ZvtControlFrame(controlByte, bytes.copyOf())
        }

        return if (config.supportDleStxEnvelope && hasDleStxEnvelope(bytes)) {
            parseCommandFrame(
                body = unwrapDleStx(bytes),
                raw = bytes.copyOf(),
                envelope = ZvtFrameEnvelope.DLE_STX_ETX
            )
        } else {
            parseCommandFrame(
                body = bytes,
                raw = bytes.copyOf(),
                envelope = ZvtFrameEnvelope.RAW
            )
        }
    }

    private fun parseCommandFrame(
        body: ByteArray,
        raw: ByteArray,
        envelope: ZvtFrameEnvelope
    ): ZvtCommandFrame {
        val headerSize = 2 + config.lengthFieldSize
        if (body.size < headerSize) {
            throw ZvtParseException("Command frame is shorter than header size $headerSize.")
        }

        val commandClass = body[0].toInt() and 0xFF
        val instruction = body[1].toInt() and 0xFF
        val payloadLength = readLength(body, 2)
        val payloadStart = headerSize
        val payloadEnd = payloadStart + payloadLength

        if (payloadEnd != body.size) {
            throw ZvtParseException(
                "Payload length mismatch. Declared=$payloadLength, actual=${body.size - payloadStart}."
            )
        }

        return ZvtCommandFrame(
            command = ZvtCommand(
                commandClass = commandClass,
                instruction = instruction,
                payload = body.copyOfRange(payloadStart, payloadEnd)
            ),
            envelope = envelope,
            raw = raw
        )
    }

    private fun hasDleStxEnvelope(bytes: ByteArray): Boolean {
        return bytes.size >= 4 &&
            bytes[0].toUByte() == ZvtControlByte.DLE.code &&
            bytes[1].toUByte() == ZvtControlByte.STX.code &&
            bytes[bytes.lastIndex - 1].toUByte() == ZvtControlByte.DLE.code &&
            bytes.last().toUByte() == ZvtControlByte.ETX.code
    }

    private fun unwrapDleStx(bytes: ByteArray): ByteArray {
        if (!hasDleStxEnvelope(bytes)) {
            throw ZvtParseException("Expected DLE/STX ... DLE/ETX envelope.")
        }
        return bytes.copyOfRange(2, bytes.size - 2)
    }

    internal fun readLengthForStream(bytes: ByteArray, offset: Int): Int = readLength(bytes, offset)

    private fun readLength(bytes: ByteArray, offset: Int): Int {
        val first = bytes[offset].toInt() and 0xFF
        return when (config.lengthFieldSize) {
            1 -> first
            2 -> {
                val second = bytes[offset + 1].toInt() and 0xFF
                when (config.lengthByteOrder) {
                    ZvtByteOrder.BIG_ENDIAN -> (first shl 8) or second
                    ZvtByteOrder.LITTLE_ENDIAN -> first or (second shl 8)
                }
            }
            else -> throw ZvtParseException("Unsupported lengthFieldSize=${config.lengthFieldSize}.")
        }
    }
}

