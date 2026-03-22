package com.example.zvt

object ZvtLogFormatter {
    fun format(frame: ZvtFrame): String = when (frame) {
        is ZvtControlFrame -> {
            "ZVT control frame: control=${frame.controlByte.name}, raw=${frame.raw.toHexString()}"
        }

        is ZvtCommandFrame -> {
            buildString {
                append("ZVT command frame: ")
                append("class=0x%02X".format(frame.command.commandClass))
                append(", instruction=0x%02X".format(frame.command.instruction))
                append(", code=0x%04X".format(frame.command.commandCode))
                append(", envelope=${frame.envelope}")
                append(", payload=${frame.command.payload.toHexString()}")
                append(", raw=${frame.raw.toHexString()}")
            }
        }
    }

    fun format(bytes: ByteArray, parser: ZvtParser = ZvtParser()): String = format(parser.parse(bytes))

    private fun ByteArray.toHexString(): String = joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }
}

