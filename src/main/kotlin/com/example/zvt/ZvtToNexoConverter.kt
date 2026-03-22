package com.example.zvt

import java.math.BigDecimal

data class ZvtToNexoConversionParams(
    val poiId: String,
    val saleId: String,
    val serviceId: String,
    val transactionId: String,
    val requestedAmount: BigDecimal? = null,
    val currency: String,
    val timestamp: String,
    val protocolVersion: String = "3.1",
    val messageCategory: String? = null
)

object ZvtToNexoConverter {
    fun toPaymentRequestJson(
        frame: ZvtCommandFrame,
        params: ZvtToNexoConversionParams
    ): String {
        val decodedFields = ZvtBusinessDecoder.decode(frame)
        val requestedAmount = params.requestedAmount ?: decodedFields.requestedAmount
            ?: error(
                "Unable to infer requested amount from ZVT command 0x%04X. Provide requestedAmount explicitly."
                    .format(frame.command.commandCode)
            )

        return NexoSaleToPoiJsonBuilder.paymentRequest(
            NexoPaymentRequestParams(
                poiId = params.poiId,
                saleId = params.saleId,
                serviceId = params.serviceId,
                transactionId = params.transactionId,
                requestedAmount = requestedAmount,
                currency = params.currency,
                timestamp = params.timestamp,
                protocolVersion = params.protocolVersion,
                saleToAcquirerData = buildSaleToAcquirerData(frame, decodedFields),
                messageCategory = params.messageCategory ?: decodedFields.messageCategory
            )
        )
    }

    fun toPaymentRequestJson(
        hexTrace: String,
        parserConfig: ZvtParserConfig,
        params: ZvtToNexoConversionParams
    ): String {
        val bytes = ZvtHexInputParser.parseHexTrace(hexTrace)
        val frame = ZvtParser(parserConfig).parse(bytes)
        require(frame is ZvtCommandFrame) {
            "Expected a ZVT command frame, but parsed ${frame::class.simpleName}."
        }
        return toPaymentRequestJson(frame, params)
    }

    private fun buildSaleToAcquirerData(frame: ZvtCommandFrame, decodedFields: ZvtBusinessFields): String {
        return """
            {
              "zvtCommandClass": "${"%02X".format(frame.command.commandClass)}",
              "zvtInstruction": "${"%02X".format(frame.command.instruction)}",
              "zvtCommandCode": "${"%04X".format(frame.command.commandCode)}",
              "zvtEnvelope": "${frame.envelope}",
              "inferredMessageCategory": "${decodedFields.messageCategory}",
              "inferredRequestedAmount": "${decodedFields.requestedAmount?.toPlainString() ?: ""}",
              "zvtPayloadHex": "${frame.command.payload.toHexString()}",
              "zvtRawHex": "${frame.raw.toHexString()}"
            }
        """.trimIndent().replace("\n", "")
    }

    private fun ByteArray.toHexString(): String = joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }
}
