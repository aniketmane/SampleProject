package com.example.zvt

import java.math.BigDecimal

object ZvtParserSelfTest {
    @JvmStatic
    fun main(args: Array<String>) {
        parsesSingleByteAckControlFrame()
        parsesRawCommandFrameUsingLittleEndianLength()
        parsesDleStxWrappedCommandFrame()
        throwsWhenPayloadLengthDoesNotMatchBytes()
        parsesSimpleSingleByteTagTlvPayload()
        streamDecoderJoinsPartialRawCommandChunks()
        streamDecoderEmitsControlAndWrappedCommandFramesInOrder()
        formatsSampleRequestForLogging()
        parsesFormattedHexTraceInput()
        buildsNexoPaymentRequestJson()
        convertsParsedZvtIntoNexoPaymentRequestJson()
        decodesAmountAndMessageCategoryFromRegistrationRequest()
        println("All ZVT self-tests passed.")
    }

    private fun parsesSingleByteAckControlFrame() {
        val parser = ZvtParser()
        val frame = parser.parse(byteArrayOf(0x06))
        check(frame is ZvtControlFrame) { "Expected control frame." }
        check(frame.controlByte == ZvtControlByte.ACK) { "Expected ACK." }
    }

    private fun parsesRawCommandFrameUsingLittleEndianLength() {
        val parser = ZvtParser()
        val frame = parser.parse(byteArrayOf(0x06, 0x01, 0x03, 0x00, 0x11, 0x22, 0x33))
        check(frame is ZvtCommandFrame) { "Expected command frame." }
        check(frame.command.commandCode == 0x0601) { "Unexpected command code." }
        check(frame.command.payload.contentEquals(byteArrayOf(0x11, 0x22, 0x33))) { "Unexpected payload." }
        check(frame.envelope == ZvtFrameEnvelope.RAW) { "Unexpected envelope." }
    }

    private fun parsesDleStxWrappedCommandFrame() {
        val parser = ZvtParser(
            ZvtParserConfig(lengthFieldSize = 1)
        )
        val frame = parser.parse(
            byteArrayOf(
                0x10,
                0x02,
                0x04,
                0x0F,
                0x02,
                0xAA.toByte(),
                0xBB.toByte(),
                0x10,
                0x03
            )
        )
        check(frame is ZvtCommandFrame) { "Expected wrapped command frame." }
        check(frame.command.commandCode == 0x040F) { "Unexpected wrapped command code." }
        check(frame.command.payload.contentEquals(byteArrayOf(0xAA.toByte(), 0xBB.toByte()))) {
            "Unexpected wrapped payload."
        }
        check(frame.envelope == ZvtFrameEnvelope.DLE_STX_ETX) { "Unexpected wrapped envelope." }
    }

    private fun throwsWhenPayloadLengthDoesNotMatchBytes() {
        val parser = ZvtParser()
        var thrown = false

        try {
            parser.parse(byteArrayOf(0x06, 0x01, 0x05, 0x00, 0x11))
        } catch (_: ZvtParseException) {
            thrown = true
        }

        check(thrown) { "Expected payload length mismatch exception." }
    }

    private fun parsesSimpleSingleByteTagTlvPayload() {
        val tags = ZvtTlvParser.parseSingleByteTags(
            byteArrayOf(0x29, 0x02, 0x12, 0x34, 0x49, 0x01, 0x01)
        )

        check(tags.size == 2) { "Unexpected TLV count." }
        check(tags[0].id == 0x29) { "Unexpected first tag id." }
        check(tags[0].value.contentEquals(byteArrayOf(0x12, 0x34))) { "Unexpected first tag value." }
        check(tags[1].id == 0x49) { "Unexpected second tag id." }
        check(tags[1].value.contentEquals(byteArrayOf(0x01))) { "Unexpected second tag value." }
    }

    private fun streamDecoderJoinsPartialRawCommandChunks() {
        val decoder = ZvtStreamDecoder()

        val firstChunk = decoder.append(byteArrayOf(0x06, 0x01, 0x03))
        val secondChunk = decoder.append(byteArrayOf(0x00, 0x44, 0x55, 0x66))

        check(firstChunk.isEmpty()) { "Expected no frame from first chunk." }
        check(secondChunk.size == 1) { "Expected one frame from second chunk." }
        val frame = secondChunk.single()
        check(frame is ZvtCommandFrame) { "Expected joined command frame." }
        check(frame.command.payload.contentEquals(byteArrayOf(0x44, 0x55, 0x66))) { "Unexpected joined payload." }
    }

    private fun streamDecoderEmitsControlAndWrappedCommandFramesInOrder() {
        val decoder = ZvtStreamDecoder(
            ZvtParserConfig(lengthFieldSize = 1)
        )

        val frames = decoder.append(
            byteArrayOf(
                0x06,
                0x10,
                0x02,
                0x04,
                0x0F,
                0x01,
                0x7F,
                0x10,
                0x03
            )
        )

        check(frames.size == 2) { "Expected control and wrapped command frame." }
        check(frames[0] is ZvtControlFrame) { "Expected first frame to be control." }
        check(frames[1] is ZvtCommandFrame) { "Expected second frame to be command." }
        val commandFrame = frames[1] as ZvtCommandFrame
        check(commandFrame.command.commandCode == 0x040F) { "Unexpected streamed command code." }
        check(commandFrame.command.payload.contentEquals(byteArrayOf(0x7F))) { "Unexpected streamed payload." }
    }

    private fun formatsSampleRequestForLogging() {
        val message = ZvtLogFormatter.format(
            byteArrayOf(0x06, 0x01, 0x03, 0x00, 0x11, 0x22, 0x33),
            ZvtParser()
        )

        check("code=0x0601" in message) { "Expected command code in log output." }
        check("payload=11 22 33" in message) { "Expected payload in log output." }
        check("raw=06 01 03 00 11 22 33" in message) { "Expected raw bytes in log output." }
    }

    private fun parsesFormattedHexTraceInput() {
        val input = """
            06 00 37|01 02 03|8F|09 78|03 01 06 2D 14 01 FF
            40 02 B0 80 26 24 0A 02 04 0F 0A 02 04 FF 0A 02
            06 0F 0A 02 06 1E 0A 02 06 D3 0A 02 06 D8 0A 02
            06 D9 0A 02 06 DA 0A 02 06 DB
        """.trimIndent()

        val bytes = ZvtHexInputParser.parseHexTrace(input)
        check(bytes.size == 58) { "Unexpected byte count for formatted input." }

        val frame = ZvtParser(ZvtParserConfig(lengthFieldSize = 1)).parse(bytes)
        check(frame is ZvtCommandFrame) { "Expected command frame from formatted input." }
        check(frame.command.commandCode == 0x0600) { "Expected command code 0x0600." }
        check(frame.command.payload.size == 55) { "Expected payload length 55." }
    }

    private fun buildsNexoPaymentRequestJson() {
        val json = NexoSaleToPoiJsonBuilder.paymentRequest(
            NexoPaymentRequestParams(
                poiId = "A-POIID",
                saleId = "ECR1",
                serviceId = "1524253497",
                transactionId = "1524253496",
                requestedAmount = BigDecimal("38.00"),
                currency = "SEK",
                timestamp = "2023-09-08T16:17:32.9834651+02:00",
                messageCategory = "Payment"
            )
        )

        check("\"SaleToPOIRequest\"" in json) { "Expected SaleToPOIRequest wrapper." }
        check("\"MessageCategory\": \"Payment\"" in json) { "Expected Payment message category." }
        check("\"RequestedAmount\": 38.00" in json) { "Expected requested amount." }
        check("\"Currency\": \"SEK\"" in json) { "Expected currency." }
    }

    private fun convertsParsedZvtIntoNexoPaymentRequestJson() {
        val input = """
            06 00 37|01 02 03|8F|09 78|03 01 06 2D 14 01 FF
            40 02 B0 80 26 24 0A 02 04 0F 0A 02 04 FF 0A 02
            06 0F 0A 02 06 1E 0A 02 06 D3 0A 02 06 D8 0A 02
            06 D9 0A 02 06 DA 0A 02 06 DB
        """.trimIndent()

        val json = ZvtToNexoConverter.toPaymentRequestJson(
            hexTrace = input,
            parserConfig = ZvtParserConfig(lengthFieldSize = 1),
            params = ZvtToNexoConversionParams(
                poiId = "PAX-A920-01",
                saleId = "ECR-01",
                serviceId = "100001",
                transactionId = "TX-100001",
                requestedAmount = BigDecimal("38.00"),
                currency = "EUR",
                timestamp = "2026-03-21T10:15:30+00:00"
            )
        )

        check("\"SaleToPOIRequest\"" in json) { "Expected SaleToPOIRequest wrapper." }
        check("\"MessageCategory\": \"Payment\"" in json) { "Expected Payment category." }
        check("\"SaleToAcquirerData\"" in json) { "Expected embedded ZVT metadata." }
        check("0600" in json) { "Expected ZVT command code in embedded metadata." }
        check("\"RequestedAmount\": 38.00" in json) { "Expected requested amount." }
    }

    private fun decodesAmountAndMessageCategoryFromRegistrationRequest() {
        val input = "06 01 0A 04 10 00 00 00 10 00 49 09 78"
        val frame = ZvtParser(ZvtParserConfig(lengthFieldSize = 1)).parse(
            ZvtHexInputParser.parseHexTrace(input)
        )
        check(frame is ZvtCommandFrame) { "Expected command frame." }

        val decoded = ZvtBusinessDecoder.decode(frame)
        check(decoded.messageCategory == "Payment") { "Expected payment message category." }
        check(decoded.requestedAmount == BigDecimal("41.00")) { "Expected 41.00 inferred amount." }

        val json = ZvtToNexoConverter.toPaymentRequestJson(
            frame = frame,
            params = ZvtToNexoConversionParams(
                poiId = "PAX-A920-01",
                saleId = "ECR-01",
                serviceId = "100002",
                transactionId = "TX-100002",
                currency = "EUR",
                timestamp = "2026-03-21T10:16:30+00:00"
            )
        )

        check("\"MessageCategory\": \"Payment\"" in json) { "Expected dynamic message category." }
        check("\"RequestedAmount\": 41.00" in json) { "Expected inferred requested amount." }
    }
}
