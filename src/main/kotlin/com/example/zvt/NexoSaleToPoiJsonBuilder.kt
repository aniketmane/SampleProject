package com.example.zvt

import java.math.BigDecimal

data class NexoPaymentRequestParams(
    val poiId: String,
    val saleId: String,
    val serviceId: String,
    val transactionId: String,
    val requestedAmount: BigDecimal,
    val currency: String,
    val timestamp: String,
    val protocolVersion: String = "3.1",
    val saleToAcquirerData: String? = null,
    val messageCategory: String = "Payment"
)

object NexoSaleToPoiJsonBuilder {
    fun paymentRequest(params: NexoPaymentRequestParams): String {
        return """
            {
              "SaleToPOIRequest": {
                "MessageHeader": {
                  "ProtocolVersion": "${params.protocolVersion.jsonEscape()}",
                  "MessageClass": "Service",
                  "MessageCategory": "${params.messageCategory.jsonEscape()}",
                  "MessageType": "Request",
                  "ServiceID": "${params.serviceId.jsonEscape()}",
                  "SaleID": "${params.saleId.jsonEscape()}",
                  "POIID": "${params.poiId.jsonEscape()}"
                },
                "PaymentRequest": {
                  "SaleData": {
                    "SaleTransactionID": {
                      "TransactionID": "${params.transactionId.jsonEscape()}",
                      "TimeStamp": "${params.timestamp.jsonEscape()}"
                    }${params.saleToAcquirerData?.let {
                        ",\n        \"SaleToAcquirerData\": \"${it.jsonEscape()}\""
                    } ?: ""}
                  },
                  "PaymentTransaction": {
                    "AmountsReq": {
                      "Currency": "${params.currency.jsonEscape()}",
                      "RequestedAmount": ${params.requestedAmount.toPlainString()}
                    }
                  }
                }
              }
            }
        """.trimIndent()
    }

    private fun String.jsonEscape(): String = buildString(length + 8) {
        for (char in this@jsonEscape) {
            when (char) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(char)
            }
        }
    }
}
