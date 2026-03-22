# ZVT Android Parser Library

Small Kotlin library for Android or PAX POS applications that need to parse incoming ZVT requests.

## What it does

- Parses single-byte ZVT control frames such as `ACK`, `NAK`, `EOT`, and `WACK`
- Parses command frames with configurable length-field size and endianness
- Supports raw command frames and `DLE/STX ... DLE/ETX` wrapped frames
- Includes a small TLV helper for payloads that use single-byte tag and single-byte length encoding
- Includes a stream decoder for serial, USB, or TCP chunk reassembly

## Project layout

- `src/main/kotlin/com/example/zvt`: core parser library
- `src/test/kotlin/com/example/zvt`: self-test runner

## Core usage

```kotlin
import com.example.zvt.ZvtParser
import com.example.zvt.ZvtParserConfig

val parser = ZvtParser(
    ZvtParserConfig(
        lengthFieldSize = 2,
        supportDleStxEnvelope = true
    )
)

val frame = parser.parse(incomingBytes)
```

### Streaming parser for socket or serial reads

```kotlin
import com.example.zvt.ZvtStreamDecoder

val decoder = ZvtStreamDecoder()

fun onChunkReceived(chunk: ByteArray) {
    val frames = decoder.append(chunk)
    frames.forEach { frame ->
        // Handle fully decoded control or command frame
    }
}
```

## Local verification

```bash
gradle test
```

### Parsing from a PAX Android app

```kotlin
class PaymentTerminalListener {
    private val parser = ZvtParser()

    fun onBytesReceived(buffer: ByteArray) {
        val frame = parser.parse(buffer)

        when (frame) {
            is ZvtControlFrame -> {
                // Handle ACK/NAK/WACK etc.
            }
            is ZvtCommandFrame -> {
                val command = frame.command
                // Route by command.commandClass, command.instruction, command.payload
            }
        }
    }
}
```

### Sample request and log output

```kotlin
val sampleRequest = byteArrayOf(
    0x06,
    0x01,
    0x03,
    0x00,
    0x11,
    0x22,
    0x33
)

val parser = ZvtParser()
val frame = parser.parse(sampleRequest)
println(ZvtLogFormatter.format(frame))
```

Example log:

```text
ZVT command frame: class=0x06, instruction=0x01, code=0x0601, envelope=RAW, payload=11 22 33, raw=06 01 03 00 11 22 33
```

### Parsing formatted trace input like `06 00 37|01 02 03|...`

If your input comes from logs or a spec document, convert it first:

```kotlin
val input = """
    06 00 37|01 02 03|8F|09 78|03 01 06 2D 14 01 FF
    40 02 B0 80 26 24 0A 02 04 0F 0A 02 04 FF 0A 02
    06 0F 0A 02 06 1E 0A 02 06 D3 0A 02 06 D8 0A 02
    06 D9 0A 02 06 DA 0A 02 06 DB
""".trimIndent()

val bytes = ZvtHexInputParser.parseHexTrace(input)
val frame = ZvtParser(ZvtParserConfig(lengthFieldSize = 1)).parse(bytes)
println(ZvtLogFormatter.format(frame))
```

For this sample:

- `06` = command class
- `00` = instruction
- `37` = payload length (`0x37` = 55 bytes)
- everything after that is payload

The `|` characters are just visual separators and are ignored by `ZvtHexInputParser`.

### Example nexo Retailer `SaleToPOIRequest` JSON

If you want a nexo Retailer payment request in JSON form, the target shape looks like this:

```json
{
  "SaleToPOIRequest": {
    "MessageHeader": {
      "ProtocolVersion": "3.1",
      "MessageClass": "Service",
      "MessageCategory": "Payment",
      "MessageType": "Request",
      "ServiceID": "1524253497",
      "SaleID": "ECR1",
      "POIID": "A-POIID"
    },
    "PaymentRequest": {
      "SaleData": {
        "SaleTransactionID": {
          "TransactionID": "1524253496",
          "TimeStamp": "2023-09-08T16:17:32.9834651+02:00"
        }
      },
      "PaymentTransaction": {
        "AmountsReq": {
          "Currency": "SEK",
          "RequestedAmount": 38.00
        }
      }
    }
  }
}
```

You can generate that JSON with [NexoSaleToPoiJsonBuilder.kt](/Users/aniket/Documents/New%20project/src/main/kotlin/com/example/zvt/NexoSaleToPoiJsonBuilder.kt).

### Create nexo JSON after ZVT parsing

If you want to parse a ZVT request first and then create a nexo Retailer `SaleToPOIRequest`, use [ZvtToNexoConverter.kt](/Users/aniket/Documents/New%20project/src/main/kotlin/com/example/zvt/ZvtToNexoConverter.kt):

```kotlin
val zvtInput = """
    06 00 37|01 02 03|8F|09 78|03 01 06 2D 14 01 FF
    40 02 B0 80 26 24 0A 02 04 0F 0A 02 04 FF 0A 02
    06 0F 0A 02 06 1E 0A 02 06 D3 0A 02 06 D8 0A 02
    06 D9 0A 02 06 DA 0A 02 06 DB
""".trimIndent()

val json = ZvtToNexoConverter.toPaymentRequestJson(
    hexTrace = zvtInput,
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
```

Current assumption:

- the converter safely maps ZVT transport metadata into nexo `SaleToAcquirerData`
- `MessageCategory` is inferred from the ZVT command code when possible
- for `06 01`, the converter currently interprets the first 4 payload bytes as a little-endian amount in minor units
- currency and transaction timestamp still need to be supplied explicitly
- this is still a bridge from parsed ZVT frame data, not yet a full semantic decoder for every ZVT business field

## Important assumption

ZVT integrations vary by transport and framing details. This library keeps the framing configurable through `ZvtParserConfig`, but you may still need to tune the length-field size and envelope handling to match the exact PAX terminal profile or middleware in your estate.

## Next step ideas

- Map known command codes to typed request objects
- Add LRC or checksum validation if your terminal variant requires it
