package com.example.zvt

sealed interface ZvtFrame {
    val type: ZvtFrameType
    val raw: ByteArray
}

enum class ZvtFrameType {
    CONTROL,
    COMMAND
}

enum class ZvtFrameEnvelope {
    RAW,
    DLE_STX_ETX
}

data class ZvtControlFrame(
    val controlByte: ZvtControlByte,
    override val raw: ByteArray
) : ZvtFrame {
    override val type: ZvtFrameType = ZvtFrameType.CONTROL
}

data class ZvtCommandFrame(
    val command: ZvtCommand,
    val envelope: ZvtFrameEnvelope,
    override val raw: ByteArray
) : ZvtFrame {
    override val type: ZvtFrameType = ZvtFrameType.COMMAND
}
