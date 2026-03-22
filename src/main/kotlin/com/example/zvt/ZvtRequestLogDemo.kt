package com.example.zvt

import java.math.BigDecimal

object ZvtRequestLogDemo {
    @JvmStatic
    fun main(args: Array<String>) {
        val zvtRequest = "06 01 0A 04 10 00 00 00 10 00 49 09 78"

        println("Incoming ZVT request: $zvtRequest")

        val bytes = ZvtHexInputParser.parseHexTrace(zvtRequest)
        val frame = ZvtParser(ZvtParserConfig(lengthFieldSize = 1)).parse(bytes)

        println("Parsed frame:")
        println(ZvtLogFormatter.format(frame))

        if (frame is ZvtCommandFrame) {
            val businessFields = ZvtBusinessDecoder.decode(frame)
            println("Inferred messageCategory=${businessFields.messageCategory}")
            println("Inferred requestedAmount=${businessFields.requestedAmount ?: "N/A"}")

            val nexoJson = ZvtToNexoConverter.toPaymentRequestJson(
                frame = frame,
                params = ZvtToNexoConversionParams(
                    poiId = "PAX-A920-01",
                    saleId = "ECR-01",
                    serviceId = "100002",
                    transactionId = "TX-100002",
                    currency = "EUR",
                    timestamp = "2026-03-22T10:16:30+00:00",
                    requestedAmount = businessFields.requestedAmount ?: BigDecimal("0.00"),
                    messageCategory = businessFields.messageCategory
                )
            )

            println("Converted nexo SaleToPOIRequest:")
            println(nexoJson)
        }
    }
}
