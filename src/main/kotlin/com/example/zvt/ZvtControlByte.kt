package com.example.zvt

enum class ZvtControlByte(val code: UByte) {
    ACK(0x06u),
    EOT(0x04u),
    NAK(0x15u),
    DLE(0x10u),
    STX(0x02u),
    ETX(0x03u),
    WACK(0x13u);

    companion object {
        fun from(value: Int): ZvtControlByte? = entries.firstOrNull { it.code.toInt() == (value and 0xFF) }
        fun from(value: UByte): ZvtControlByte? = entries.firstOrNull { it.code == value }
    }
}

