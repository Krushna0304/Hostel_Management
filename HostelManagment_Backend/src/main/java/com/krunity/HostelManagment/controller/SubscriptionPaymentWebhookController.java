package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.service.SubscriptionPaymentService;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;


/** Receives signed Razorpay events so subscription activation does not depend on the browser. */
@RestController
@RequestMapping("/api/subscriptions/webhook")
@Slf4j
public class SubscriptionPaymentWebhookController {

    private final SubscriptionPaymentService subscriptionPaymentService;
    private final com.krunity.HostelManagment.service.AutoRenewalService autoRenewalService;
    private final String webhookSecret;

    public SubscriptionPaymentWebhookController(
            SubscriptionPaymentService subscriptionPaymentService,
            com.krunity.HostelManagment.service.AutoRenewalService autoRenewalService,
            @Value("${payment.razorpay.webhook-secret:}") String webhookSecret
    ) {
        this.subscriptionPaymentService = subscriptionPaymentService;
        this.autoRenewalService = autoRenewalService;
        this.webhookSecret = webhookSecret;
    }

    @PostMapping
    public ResponseEntity<Void> receiveRazorpayWebhook(
            @RequestHeader(value = "X-Razorpay-Signature", required = false) String signature,
            @RequestBody String payload
    ) {
        if (webhookSecret.isBlank() || !subscriptionPaymentService.validSignature(payload, signature,webhookSecret)) {
            log.warn("Rejected subscription payment webhook with an invalid signature");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        JSONObject root = new JSONObject(payload);
        String event = root.optString("event");
        JSONObject payloadObject = root.optJSONObject("payload");
        JSONObject subscriptionObject = payloadObject == null ? null : payloadObject.optJSONObject("subscription");
        JSONObject subscription = subscriptionObject == null ? null : subscriptionObject.optJSONObject("entity");
        JSONObject paymentObject = payloadObject == null ? null : payloadObject.optJSONObject("payment");
        JSONObject payment = paymentObject == null ? null : paymentObject.optJSONObject("entity");
        JSONObject invoiceObject = payloadObject == null ? null : payloadObject.optJSONObject("invoice");
        JSONObject invoice = invoiceObject == null ? null : invoiceObject.optJSONObject("entity");
        if (subscription != null && event.startsWith("subscription.")) {
            autoRenewalService.reconcileWebhook(event, subscription, payment, invoice);
            return ResponseEntity.ok().build();
        }
        if (subscription != null && "invoice.paid".equals(event)) {
            autoRenewalService.reconcileWebhook(event, subscription, payment, invoice);
            return ResponseEntity.ok().build();
        }
        if (payment == null) {
            return ResponseEntity.badRequest().build();
        }

        String orderId = payment.optString("order_id");
        if (orderId.isBlank()) {
            return ResponseEntity.badRequest().build();
        }

        if ("payment.captured".equals(event)) {
            subscriptionPaymentService.completePaymentFromWebhook(orderId, payment.getString("id"));
        } else if ("payment.failed".equals(event)) {
            subscriptionPaymentService.recordPaymentFailureFromWebhook(
                    orderId,
                    payment.optString("id", null),
                    payment.optString("error_description", "Payment failed")
            );
        }
        return ResponseEntity.ok().build();
    }


}
