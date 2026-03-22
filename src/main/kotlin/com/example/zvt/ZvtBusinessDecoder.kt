package com.example.zvt

import java.math.BigDecimal
import java.math.RoundingMode

data class ZvtBusinessFields(
    val messageCategory: String,
    val requestedAmount: BigDecimal? = null
)

object ZvtBusinessDecoder {
    fun decode(frame: ZvtCommandFrame): ZvtBusinessFields {
        val messageCategory = inferMessageCategory(frame.command.commandCode)
        val requestedAmount = inferRequestedAmount(frame)
        return ZvtBusinessFields(
            messageCategory = messageCategory,
            requestedAmount = requestedAmount
        )
    }

    fun inferMessageCategory(commandCode: Int): String {
        return when (commandCode) {
            0x0601 -> "Payment"
            0x0600 -> "Payment"
            0x0800 -> "Reversal"
            0x0501 -> "Diagnosis"
            else -> "Payment"
        }
    }

    fun inferRequestedAmount(frame: ZvtCommandFrame): BigDecimal? {
        return when (frame.command.commandCode) {
            0x0601 -> decodeRegistrationAmount(frame.command.payload)
            else -> null
        }
    }

    private fun decodeRegistrationAmount(payload: ByteArray): BigDecimal? {
        if (payload.size < 4) {
            return null
        }

        val minorUnits = payload
            .copyOfRange(0, 4)
            .foldRightIndexed(0L) { index, byte, acc ->
                acc or ((byte.toLong() and 0xFF) shl (index * 8))
            }

        return BigDecimal.valueOf(minorUnits, 2).setScale(2, RoundingMode.UNNECESSARY)
    }
}
