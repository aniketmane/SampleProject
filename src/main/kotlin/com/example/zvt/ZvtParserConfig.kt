package com.example.zvt

data class ZvtParserConfig(
    val lengthFieldSize: Int = 2,
    val lengthByteOrder: ZvtByteOrder = ZvtByteOrder.LITTLE_ENDIAN,
    val supportSingleByteControlFrames: Boolean = true,
    val supportDleStxEnvelope: Boolean = true
) {
    init {
        require(lengthFieldSize in 1..2) {
            "lengthFieldSize must be 1 or 2 bytes."
        }
    }
}

