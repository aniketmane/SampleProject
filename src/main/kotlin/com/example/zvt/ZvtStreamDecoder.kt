package com.example.zvt

class ZvtStreamDecoder(
    private val config: ZvtParserConfig = ZvtParserConfig()
) {
    private val parser = ZvtParser(config)
    private val buffer = ArrayList<Byte>()

    fun append(chunk: ByteArray): List<ZvtFrame> {
        if (chunk.isEmpty()) {
            return emptyList()
        }

        chunk.forEach(buffer::add)
        val frames = mutableListOf<ZvtFrame>()

        while (true) {
            val frame = extractFrame() ?: break
            frames += frame
        }

        return frames
    }

    fun reset() {
        buffer.clear()
    }

    private fun extractFrame(): ZvtFrame? {
        if (buffer.isEmpty()) {
            return null
        }

        val first = buffer[0].toInt() and 0xFF
        val second = buffer.getOrNull(1)?.toInt()?.and(0xFF)

        if (config.supportDleStxEnvelope &&
            first == ZvtControlByte.DLE.code.toInt() &&
            second == ZvtControlByte.STX.code.toInt()
        ) {
            val wrappedEnd = findWrappedEnd()
            if (wrappedEnd == -1) {
                return null
            }

            return parser.parse(consume(wrappedEnd + 1))
        }

        if (config.supportSingleByteControlFrames) {
            val control = ZvtControlByte.from(first)
            if (control != null) {
                if (buffer.size == 1) {
                    return parser.parse(consume(1))
                }

                if (startsWithNextWrappedFrame() || nextByteIsStandaloneControl()) {
                    return parser.parse(consume(1))
                }
            }
        }

        val headerSize = 2 + config.lengthFieldSize
        if (buffer.size < headerSize) {
            return null
        }

        val snapshot = buffer.toByteArray()
        val payloadLength = parser.readLengthForStream(snapshot, 2)
        val totalLength = headerSize + payloadLength
        if (buffer.size < totalLength) {
            return null
        }

        return parser.parse(consume(totalLength))
    }

    private fun findWrappedEnd(): Int {
        for (index in 2 until buffer.lastIndex) {
            if ((buffer[index].toInt() and 0xFF) == ZvtControlByte.DLE.code.toInt() &&
                (buffer[index + 1].toInt() and 0xFF) == ZvtControlByte.ETX.code.toInt()
            ) {
                return index + 1
            }
        }
        return -1
    }

    private fun consume(length: Int): ByteArray {
        val data = ByteArray(length)
        repeat(length) { index ->
            data[index] = buffer.removeAt(0)
        }
        return data
    }

    private fun startsWithNextWrappedFrame(): Boolean {
        return buffer.size >= 3 &&
            (buffer[1].toInt() and 0xFF) == ZvtControlByte.DLE.code.toInt() &&
            (buffer[2].toInt() and 0xFF) == ZvtControlByte.STX.code.toInt()
    }

    private fun nextByteIsStandaloneControl(): Boolean {
        return buffer.size >= 2 &&
            ZvtControlByte.from(buffer[1].toInt() and 0xFF) != null &&
            (buffer[1].toInt() and 0xFF) != ZvtControlByte.STX.code.toInt()
    }

    private fun List<Byte>.toByteArray(): ByteArray {
        val result = ByteArray(size)
        forEachIndexed { index, byte ->
            result[index] = byte
        }
        return result
    }
}

