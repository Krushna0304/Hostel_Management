package com.krunity.HostelManagment.config;

import com.krunity.HostelManagment.service.PaymentGateway;
import com.krunity.HostelManagment.service.RazorpayPaymentGateway;
import com.razorpay.RazorpayException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * PaymentGatewayConfig — Factory that resolves the correct PaymentGateway bean.
 *
 * Switching providers = change PAYMENT_PROVIDER env var.
 * No business logic changes required anywhere else.
 *
 * Supported value: razorpay
 */
@Slf4j
@Configuration
public class PaymentGatewayConfig {

    @Value("${payment.provider:razorpay}")
    private String provider;

    @Value("${payment.razorpay.key-id:}")
    private String razorpayKeyId;

    @Value("${payment.razorpay.key-secret:}")
    private String razorpayKeySecret;

    @Value("${payment.razorpay.currency:INR}")
    private String razorpayCurrency;

    @Bean
    public PaymentGateway paymentGateway() throws RazorpayException {
        log.info("🔧 Resolving PaymentGateway for provider: '{}'", provider);

        return switch (provider.toLowerCase().trim()) {
            case "razorpay" -> {
                log.info("✅ Using RazorpayPaymentGateway");
                yield new RazorpayPaymentGateway(razorpayKeyId, razorpayKeySecret, razorpayCurrency);
            }
            default -> throw new IllegalArgumentException(
                "Unknown payment provider: '" + provider + "'. Supported: razorpay"
            );
        };
    }
}
