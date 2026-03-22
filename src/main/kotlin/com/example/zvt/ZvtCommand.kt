package com.example.zvt

data class ZvtCommand(
    val commandClass: Int,
    val instruction: Int,
    val payload: ByteArray
) {
    val commandCode: Int
        get() = ((commandClass and 0xFF) shl 8) or (instruction and 0xFF)

    fun payloadAsHex(): String = payload.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }
}

