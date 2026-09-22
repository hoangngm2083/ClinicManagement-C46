package com.clinic.c46.booking.billing.infrastructure.adapter.payment;

import com.clinic.c46.booking.billing.application.dto.WebhookResult;
import static org.assertj.core.api.Assertions.assertThat;

import com.clinic.c46.booking.billing.infrastructure.config.payment.vnpay.VNPayConfig;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class VNPayPaymentGatewayTest {

    private static final String SECRET = "TEST-SECRET-KEY-0123456789";
    private static final DateTimeFormatter VNP_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private VNPayPaymentGateway gateway;

    @BeforeEach
    void setUp() {
        VNPayConfig config = new VNPayConfig();
        config.setPayUrl("https://sandbox.vnpayment.vn/paymentv2/vpcpay.html");
        config.setReturnUrl("http://localhost:3000/receptionist/billing/payment-result");
        config.setTmnCode("TESTTMN1");
        config.setSecretKey(SECRET);
        config.setExpireMinutes(15);
        gateway = new VNPayPaymentGateway(config);
    }

    @Test
    @DisplayName("The payment URL carries the merchant, the amount in cents and the transaction reference")
    void paymentUrlCarriesTheOrderData() {
        Map<String, String> params = query(gateway.generateURL("txn-1", new BigDecimal("150000"), "203.0.113.7"));

        assertThat(params)
                .containsEntry("vnp_TmnCode", "TESTTMN1")
                .containsEntry("vnp_Amount", "15000000")
                .containsEntry("vnp_TxnRef", "txn-1")
                .containsEntry("vnp_CurrCode", "VND")
                .containsEntry("vnp_Command", "pay")
                .containsEntry("vnp_IpAddr", "203.0.113.7")
                .containsEntry("vnp_ReturnUrl",
                        "http://localhost:3000/receptionist/billing/payment-result?gateway=VNPAY");
    }

    @Test
    @DisplayName("An IPv6 client address is replaced by 127.0.0.1 because VNPay rejects IPv6")
    void ipv6ClientAddressIsReplaced() {
        Map<String, String> params = query(gateway.generateURL("txn-1", BigDecimal.TEN, "0:0:0:0:0:0:0:1"));

        assertThat(params).containsEntry("vnp_IpAddr", "127.0.0.1");
    }

    @Test
    @DisplayName("The payment expires after the configured number of minutes")
    void paymentExpiresAfterConfiguredMinutes() {
        Map<String, String> params = query(gateway.generateURL("txn-1", BigDecimal.TEN, "1.1.1.1"));

        LocalDateTime created = LocalDateTime.parse(params.get("vnp_CreateDate"), VNP_TIME);
        LocalDateTime expires = LocalDateTime.parse(params.get("vnp_ExpireDate"), VNP_TIME);
        assertThat(expires).isEqualTo(created.plusMinutes(15));
    }

    @Test
    @DisplayName("The secure hash is the HMAC-SHA512 of the sorted, URL-encoded parameters")
    void secureHashMatchesAnIndependentComputation() {
        String url = gateway.generateURL("txn-1", new BigDecimal("150000"), "1.1.1.1");
        Map<String, String> params = query(url);
        String actual = params.remove("vnp_SecureHash");

        assertThat(actual).isEqualTo(hmac(SECRET, hashData(params)));
    }

    @Test
    @DisplayName("A callback signed with the secret is accepted and reports the payment result")
    void validCallbackIsAccepted() {
        Map<String, String> callback = signedCallback("txn-1", "00");

        WebhookResult result = gateway.handleWebhook(callback).join();

        assertThat(result.validSignature()).isTrue();
        assertThat(result.success()).isTrue();
        assertThat(result.transactionId()).isEqualTo("txn-1");
        assertThat(result.gatewayTransactionId()).isEqualTo("14012345");
    }

    @Test
    @DisplayName("A valid callback with a failure response code is a failed payment, not an invalid signature")
    void failedPaymentIsReported() {
        WebhookResult result = gateway.handleWebhook(signedCallback("txn-1", "24")).join();

        assertThat(result.validSignature()).isTrue();
        assertThat(result.success()).isFalse();
    }

    @Test
    @DisplayName("A callback whose amount was changed after signing is rejected")
    void tamperedCallbackIsRejected() {
        Map<String, String> callback = signedCallback("txn-1", "00");
        callback.put("vnp_Amount", "1");

        assertThat(gateway.handleWebhook(callback).join().validSignature()).isFalse();
    }

    @Test
    @DisplayName("A callback signed with another secret or without a signature is rejected")
    void wrongOrMissingSignatureIsRejected() {
        Map<String, String> wrongSecret = signedCallback("txn-1", "00");
        wrongSecret.put("vnp_SecureHash", hmac("another-secret", "vnp_ResponseCode=00"));
        Map<String, String> unsigned = signedCallback("txn-1", "00");
        unsigned.remove("vnp_SecureHash");

        assertThat(gateway.handleWebhook(wrongSecret).join().validSignature()).isFalse();
        assertThat(gateway.handleWebhook(unsigned).join().validSignature()).isFalse();
    }

    private Map<String, String> signedCallback(String txnRef, String responseCode) {
        Map<String, String> callback = new LinkedHashMap<>();
        callback.put("vnp_TmnCode", "TESTTMN1");
        callback.put("vnp_Amount", "15000000");
        callback.put("vnp_TxnRef", txnRef);
        callback.put("vnp_TransactionNo", "14012345");
        callback.put("vnp_ResponseCode", responseCode);
        callback.put("vnp_OrderInfo", "Thanh toan hoa don kham suc khoe");
        callback.put("vnp_SecureHash", hmac(SECRET, hashData(new TreeMap<>(callback))));
        return callback;
    }

    /** {@code name=urlencoded(value)} joined by {@code &} in alphabetical order, as VNPay specifies. */
    private static String hashData(Map<String, String> params) {
        StringBuilder data = new StringBuilder();
        new TreeMap<>(params).forEach((name, value) -> {
            if (value != null && !value.isEmpty()) {
                if (data.length() > 0) {
                    data.append('&');
                }
                data.append(name).append('=').append(java.net.URLEncoder.encode(value, StandardCharsets.UTF_8));
            }
        });
        return data.toString();
    }

    private static String hmac(String key, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA512");
            mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
            StringBuilder hex = new StringBuilder();
            for (byte b : mac.doFinal(data.getBytes(StandardCharsets.UTF_8))) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static Map<String, String> query(String url) {
        Map<String, String> params = new LinkedHashMap<>();
        for (String pair : URI.create(url).getRawQuery().split("&")) {
            String[] kv = pair.split("=", 2);
            params.put(URLDecoder.decode(kv[0], StandardCharsets.UTF_8), URLDecoder.decode(kv[1], StandardCharsets.UTF_8));
        }
        return params;
    }
}
