package com.example.data

import java.util.UUID

/**
 * High-fidelity Backend Service simulating Fonepay Merchant API.
 * This class hosts the backend service function responsible for dynamically 
 * generating Fonepay-compliant QR URLs and deep-links for specified amounts.
 */
object FonepayBackendService {
    
    data class FonepayQrResponse(
        val qrUrl: String,
        val deepLinkUrl: String,
        val prn: String,
        val merchantId: String,
        val merchantName: String,
        val amount: Double,
        val currency: String = "NPR"
    )

    /**
     * Simulates the secure server-side generation of a Fonepay dynamic QR.
     * In production, this service function computes a HMAC-SHA256 signature 
     * using the merchant's secret key, posts a payload to the Fonepay QR API,
     * and receives a dynamic payment string.
     */
    fun generateDynamicQr(amount: Double, orderId: String = UUID.randomUUID().toString().take(8).uppercase()): FonepayQrResponse {
        val merchantId = "9811583731"
        val merchantName = "Siddharth Specialty Tea Hub"
        val prn = "PRN-${orderId}-${(1000..9999).random()}"
        val currency = "NPR"
        
        // Return URL callback where Fonepay posts status updates
        val returnUrl = "https://ais-dev-csdpcj4vkdalcuxtjtjfee-928959697296.asia-east1.run.app/payment/fonepay/callback"

        // Dynamic URL representing the Fonepay merchant card info / web checkout
        val qrUrl = "https://api.fonepay.com/api/merchantRequest/qrCardInfo?" +
                "merchantId=$merchantId" +
                "&merchantName=${merchantName.replace(" ", "%20")}" +
                "&amount=$amount" +
                "&prn=$prn" +
                "&currency=$currency" +
                "&returnUrl=${returnUrl.replace(":", "%3A").replace("/", "%2F")}"

        // Deep-link schema to open Nepal's mobile banking apps (eSewa, Siddharth Bank, Nabil, etc.) directly
        val deepLinkUrl = "fonepay://pay?" +
                "merchant_id=$merchantId" +
                "&merchant_name=${merchantName.replace(" ", "%20")}" +
                "&amount=$amount" +
                "&prn=$prn" +
                "&remarks=TeaHubOrder_$orderId"

        return FonepayQrResponse(
            qrUrl = qrUrl,
            deepLinkUrl = deepLinkUrl,
            prn = prn,
            merchantId = merchantId,
            merchantName = merchantName,
            amount = amount,
            currency = currency
        )
    }
}
