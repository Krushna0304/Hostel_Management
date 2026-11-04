package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.dto.AutoRenewDtos;
import com.krunity.HostelManagment.enums.PaymentStatus;
import com.krunity.HostelManagment.enums.SubscriptionStatus;
import com.krunity.HostelManagment.enums.InvoiceStatus;
import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.exception.UnauthorizedException;
import com.krunity.HostelManagment.exception.ValidationException;
import com.krunity.HostelManagment.model.OwnerSubscription;
import com.krunity.HostelManagment.model.SubscriptionPayment;
import com.krunity.HostelManagment.model.SubscriptionPlanVersion;
import com.krunity.HostelManagment.model.SubscriptionInvoice;
import com.krunity.HostelManagment.repository.OwnerSubscriptionRepository;
import com.krunity.HostelManagment.repository.SubscriptionPaymentRepository;
import com.krunity.HostelManagment.repository.SubscriptionPlanVersionRepository;
import com.krunity.HostelManagment.repository.SubscriptionInvoiceRepository;
import com.razorpay.Plan;
import com.razorpay.RazorpayClient;
import com.razorpay.Subscription;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

/**
 * Owns the provider mandate used to renew a paid platform subscription.
 * A mandate is explicitly authorised in checkout; recurring debits are then
 * provider initiated and are reconciled exclusively from signed webhooks.
 */
@Service
@Slf4j
public class AutoRenewalService {
    private static final ZoneId BILLING_ZONE = ZoneId.of("Asia/Kolkata");
    private static final int AUTO_RENEWAL_YEARS = 5;

    private final OwnerSubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanVersionRepository versionRepository;
    private final SubscriptionPaymentRepository paymentRepository;
    private final SubscriptionInvoiceRepository invoiceRepository;
    private final SubscriptionAuditTrailService auditService;
    private final String keyId;
    private final String keySecret;

    public AutoRenewalService(
            OwnerSubscriptionRepository subscriptionRepository,
            SubscriptionPlanVersionRepository versionRepository,
            SubscriptionPaymentRepository paymentRepository,
            SubscriptionInvoiceRepository invoiceRepository,
            SubscriptionAuditTrailService auditService,
            @Value("${payment.razorpay.key-id:}") String keyId,
            @Value("${payment.razorpay.key-secret:}") String keySecret
    ) {
        this.subscriptionRepository = subscriptionRepository;
        this.versionRepository = versionRepository;
        this.paymentRepository = paymentRepository;
        this.invoiceRepository = invoiceRepository;
        this.auditService = auditService;
        this.keyId = keyId;
        this.keySecret = keySecret;
    }

    @Transactional
    public AutoRenewDtos.CheckoutResponse beginEnable(UUID ownerId) {
        OwnerSubscription subscription = subscriptionRepository.findActiveByOwnerId(ownerId);
        if (subscription == null) throw new NotFoundException("Active subscription not found");
        if (subscription.getEndDate() == null) {
            throw new IllegalStateException("Free subscriptions do not require auto-renewal");
        }
        // A prior checkout that never completed remains in Razorpay's `created`
        // state. Replace it so configuration changes, such as the mandate
        // duration correction, take effect on the next owner attempt.
        if (subscription.getProviderSubscriptionId() != null
                && "created".equalsIgnoreCase(subscription.getProviderSubscriptionStatus())) {
            cancelUnconfirmedMandate(subscription);
        }
        if (subscription.getProviderSubscriptionId() != null
                && !"cancelled".equalsIgnoreCase(subscription.getProviderSubscriptionStatus())
                && !"halted".equalsIgnoreCase(subscription.getProviderSubscriptionStatus())
                && !"cancel_scheduled".equalsIgnoreCase(subscription.getProviderSubscriptionStatus())) {
            return AutoRenewDtos.CheckoutResponse.builder()
                    .subscriptionId(subscription.getProviderSubscriptionId()).providerKey(keyId)
                    .planName(subscription.getVersion().getPlan().getPlanName()).billingCycle(subscription.getBillingCycle()).build();
        }
        requireGatewayCredentials();
        try {
            SubscriptionPlanVersion version = subscription.getVersion();
            String providerPlanId = getOrCreateProviderPlan(version, subscription.getBillingCycle());
            JSONObject request = new JSONObject();
            request.put("plan_id", providerPlanId);
            request.put("total_count", totalCount(subscription.getBillingCycle()));
            request.put("quantity", 1);
            request.put("customer_notify", false);
            request.put("start_at", renewalStart(subscription));
            JSONObject notes = new JSONObject();
            notes.put("owner_subscription_id", subscription.getOwnerSubscriptionId().toString());
            notes.put("owner_id", ownerId.toString());
            request.put("notes", notes);
            Subscription providerSubscription = client().subscriptions.create(request);
            String providerStatus = providerSubscription.get("status");
            subscription.setProviderSubscriptionId(providerSubscription.get("id"));
            subscription.setProviderSubscriptionStatus(providerStatus);
            subscription.setAutoRenew(false); // enable only after the owner completes mandate authorisation
            subscriptionRepository.save(subscription);
            return AutoRenewDtos.CheckoutResponse.builder().subscriptionId(providerSubscription.get("id"))
                    .providerKey(keyId).planName(version.getPlan().getPlanName()).billingCycle(subscription.getBillingCycle()).build();
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to start auto-renewal authorisation: " + exception.getMessage(), exception);
        }
    }

    @Transactional
    public void confirmEnable(UUID ownerId, AutoRenewDtos.AuthorizeRequest request) {
        OwnerSubscription subscription = subscriptionRepository.findActiveByOwnerId(ownerId);
        if (subscription == null || !request.getRazorpaySubscriptionId().equals(subscription.getProviderSubscriptionId())) {
            throw new NotFoundException("Auto-renewal authorisation was not found");
        }
        if (!validCheckoutSignature(request.getRazorpaySubscriptionId(), request.getRazorpayPaymentId(), request.getRazorpaySignature())) {
            throw new IllegalArgumentException("Invalid auto-renewal payment signature");
        }
        requireGatewayCredentials();
        try {
            Subscription providerSubscription = client().subscriptions.fetch(subscription.getProviderSubscriptionId());
            String providerStatus = providerSubscription.get("status");
            if (isTerminalProviderStatus(providerStatus)) {
                throw new IllegalStateException("Razorpay mandate is " + providerStatus + " and cannot be enabled");
            }
            subscription.setProviderSubscriptionStatus(providerStatus);
        } catch (IllegalStateException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to verify auto-renewal mandate with Razorpay: "
                    + exception.getMessage(), exception);
        }
        subscription.setAutoRenew(true);
        subscription.setCancellationRequestedAt(null);
        subscription.setCancellationReason(null);
        subscriptionRepository.save(subscription);
        audit(subscription, "AUTO_RENEW_ENABLED", "Owner authorised recurring billing mandate");
    }

    @Transactional
    public AutoRenewDtos.DisableResponse disable(UUID ownerId) {
        OwnerSubscription subscription = subscriptionRepository.findActiveByOwnerId(ownerId);
        if (subscription == null) throw new NotFoundException("Active subscription not found");
        String providerSubscriptionId = subscription.getProviderSubscriptionId();
        if (providerSubscriptionId == null || providerSubscriptionId.isBlank()) {
            if (Boolean.TRUE.equals(subscription.getAutoRenew())) {
                throw new IllegalStateException("Auto-renewal is enabled locally but no Razorpay mandate is recorded. "
                        + "Do not mark it disabled until the mandate is reconciled.");
            }
            return AutoRenewDtos.DisableResponse.builder().providerStatus(subscription.getProviderSubscriptionStatus())
                    .mandateCancelled(false).alreadyDisabled(true).build();
        }

        String providerStatus = cancelProviderMandate(providerSubscriptionId);
        subscription.setAutoRenew(false);
        subscription.setCancellationRequestedAt(java.time.LocalDateTime.now());
        subscription.setCancellationReason("Auto-renewal disabled by owner");
        subscription.setProviderSubscriptionStatus(providerStatus);
        subscriptionRepository.save(subscription);
        audit(subscription, "AUTO_RENEW_DISABLED", "Razorpay recurring mandate cancelled by owner");
        return AutoRenewDtos.DisableResponse.builder().providerSubscriptionId(providerSubscriptionId)
                .providerStatus(providerStatus).mandateCancelled(true).alreadyDisabled(false).build();
    }

    /** Stops the old mandate at its natural boundary before a paid frequency change takes effect. */
    @Transactional
    public void prepareForBillingCycleChange(OwnerSubscription subscription) {
        if (!Boolean.TRUE.equals(subscription.getAutoRenew())) return;
        if (subscription.getProviderSubscriptionId() == null) {
            subscription.setAutoRenew(false);
            subscription.setCancellationRequestedAt(java.time.LocalDateTime.now());
            subscription.setCancellationReason("Billing cycle changed; enable auto-renewal for the new cycle after it takes effect");
            return;
        }
        requireGatewayCredentials();
        try {
            JSONObject request = new JSONObject();
            request.put("cancel_at_cycle_end", true);
            client().subscriptions.cancel(subscription.getProviderSubscriptionId(), request);
            subscription.setProviderSubscriptionStatus("cancel_scheduled");
            subscription.setAutoRenew(false);
            subscription.setCancellationRequestedAt(java.time.LocalDateTime.now());
            subscription.setCancellationReason("Billing cycle changed; authorise a new mandate for future renewals");
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to stop the previous auto-renewal mandate: " + exception.getMessage(), exception);
        }
    }

    /** Reconciles a signed Razorpay subscription event. It is idempotent by provider invoice ID. */
    @Transactional
    public void reconcileWebhook(String event, JSONObject subscriptionPayload, JSONObject paymentPayload, JSONObject invoicePayload) {
        if (subscriptionPayload == null) return;
        String providerId = subscriptionPayload.optString("id");
        if (providerId.isBlank()) return;
        OwnerSubscription subscription = subscriptionRepository.findByProviderSubscriptionId(providerId).orElse(null);
        if (subscription == null) {
            log.warn("Ignoring recurring event for unknown provider subscription {}", providerId);
            return;
        }
        String providerStatus = subscriptionPayload.optString("status", event);
        subscription.setProviderSubscriptionStatus(providerStatus);
        if ("subscription.activated".equals(event)) subscription.setAutoRenew(true);
        if ("subscription.halted".equals(event) || "subscription.cancelled".equals(event)) subscription.setAutoRenew(false);

        if ("subscription.charged".equals(event) || "invoice.paid".equals(event)) {
            String invoiceId = invoicePayload == null ? "" : invoicePayload.optString("id");
            String paymentId = paymentPayload == null ? "" : paymentPayload.optString("id");
            String externalId = !invoiceId.isBlank() ? invoiceId : paymentId;
            if (!externalId.isBlank() && paymentRepository.findByProviderOrderId(externalId).isEmpty()) {
                LocalDate start = subscription.getNextRenewalDate() == null ? LocalDate.now(BILLING_ZONE) : subscription.getNextRenewalDate();
                LocalDate next = BillingCyclePricing.nextRenewalDate(start, subscription.getBillingCycle());
                BigDecimal amount = BigDecimal.valueOf(invoicePayload == null ? 0 : invoicePayload.optLong("amount_paid", 0), 2);
                if (amount.signum() == 0) amount = BillingCyclePricing.priceFor(subscription.getVersion(), subscription.getBillingCycle());
                SubscriptionPayment payment = paymentRepository.save(SubscriptionPayment.builder().ownerSubscription(subscription).version(subscription.getVersion())
                        .plan(subscription.getVersion().getPlan()).amount(amount).currency("INR").billingCycle(subscription.getBillingCycle())
                        .billingPeriodStart(start).billingPeriodEnd(next.minusDays(1)).dueDate(start).status(PaymentStatus.COMPLETED)
                        .paymentMethod("RAZORPAY_SUBSCRIPTION").paymentReference(paymentId.isBlank() ? null : paymentId)
                        .providerOrderId(externalId).paymentPurpose("AUTO_RENEWAL").paidAt(java.time.LocalDateTime.now()).build());
                invoiceRepository.save(SubscriptionInvoice.builder().ownerSubscription(subscription).payment(payment)
                        .invoiceNumber("SUB-AR-" + payment.getPaymentId().toString().replace("-", "").toUpperCase())
                        .invoiceDate(LocalDate.now(BILLING_ZONE)).dueDate(start).billingPeriodStart(start).billingPeriodEnd(next.minusDays(1))
                        .planName(subscription.getVersion().getPlan().getPlanName()).planPrice(amount).totalAmount(amount)
                        .status(InvoiceStatus.PAID).build());
                subscription.setCurrentBillingPeriodStart(start);
                subscription.setCurrentBillingPeriodEnd(next.minusDays(1));
                subscription.setNextRenewalDate(next);
                subscription.setEndDate(next.atStartOfDay());
                subscription.setStatus(SubscriptionStatus.ACTIVE);
                subscription.setGracePeriodEndsAt(null);
                subscription.setSuspendedAt(null);
                subscription.setSuspendedReason(null);
                subscription.setIsActive(true);
                audit(subscription, "AUTO_RENEWED", "Recurring payment captured: " + externalId);
            }
        }
        subscriptionRepository.save(subscription);
    }

    private String getOrCreateProviderPlan(SubscriptionPlanVersion version, String billingCycle) throws Exception {
        String current = switch (BillingCyclePricing.normalize(billingCycle)) {
            case BillingCyclePricing.MONTHLY -> version.getRazorpayMonthlyPlanId();
            case BillingCyclePricing.QUARTERLY -> version.getRazorpayQuarterlyPlanId();
            case BillingCyclePricing.ANNUAL -> version.getRazorpayAnnualPlanId();
            default -> throw new IllegalStateException();
        };
        if (current != null && !current.isBlank()) return current;
        JSONObject item = new JSONObject();
        item.put("name", version.getPlan().getPlanName() + " " + billingCycle);
        item.put("description", "Krunity platform subscription, version " + version.getVersionNumber());
        item.put("amount", BillingCyclePricing.priceFor(version, billingCycle).movePointRight(2).longValueExact());
        item.put("currency", "INR");
        JSONObject request = new JSONObject();
        request.put("period", switch (BillingCyclePricing.normalize(billingCycle)) {
            case BillingCyclePricing.MONTHLY -> "monthly";
            case BillingCyclePricing.QUARTERLY -> "quarterly";
            case BillingCyclePricing.ANNUAL -> "yearly";
            default -> throw new IllegalStateException();
        });
        request.put("interval", 1);
        request.put("item", item);
        Plan plan = client().plans.create(request);
        String id = plan.get("id");
        switch (BillingCyclePricing.normalize(billingCycle)) {
            case BillingCyclePricing.MONTHLY -> version.setRazorpayMonthlyPlanId(id);
            case BillingCyclePricing.QUARTERLY -> version.setRazorpayQuarterlyPlanId(id);
            case BillingCyclePricing.ANNUAL -> version.setRazorpayAnnualPlanId(id);
        }
        versionRepository.save(version);
        return id;
    }

    private long renewalStart(OwnerSubscription subscription) {
        LocalDate date = subscription.getNextRenewalDate();
        if (date == null || !date.isAfter(LocalDate.now(BILLING_ZONE))) return java.time.Instant.now().plusSeconds(60).getEpochSecond();
        return date.atStartOfDay(BILLING_ZONE).toEpochSecond();
    }

    /** Creates a mandate for the same five-year term for every supported billing cycle. */
    private int totalCount(String billingCycle) {
        return switch (BillingCyclePricing.normalize(billingCycle)) {
            case BillingCyclePricing.MONTHLY -> AUTO_RENEWAL_YEARS * 12;
            case BillingCyclePricing.QUARTERLY -> AUTO_RENEWAL_YEARS * 4;
            case BillingCyclePricing.ANNUAL -> AUTO_RENEWAL_YEARS;
            default -> throw new IllegalStateException("Unsupported billing cycle for auto-renewal");
        };
    }

    private void cancelUnconfirmedMandate(OwnerSubscription subscription) {
        requireGatewayCredentials();
        try {
            client().subscriptions.cancel(subscription.getProviderSubscriptionId(), new JSONObject());
            subscription.setProviderSubscriptionId(null);
            subscription.setProviderSubscriptionStatus("cancelled");
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to replace the incomplete auto-renewal authorisation: "
                    + exception.getMessage(), exception);
        }
    }

    private String cancelProviderMandate(String providerSubscriptionId) {
        requireGatewayCredentials();
        try {
            Subscription providerSubscription = client().subscriptions.fetch(providerSubscriptionId);
            String currentStatus = providerSubscription.get("status");
            if (isTerminalProviderStatus(currentStatus)) return currentStatus;

            // Immediate cancellation revokes the provider mandate. The locally paid service period
            // is retained by this application through its existing end date.
            JSONObject request = new JSONObject();
            request.put("cancel_at_cycle_end", false);
            Subscription cancelled = client().subscriptions.cancel(providerSubscriptionId, request);
            String cancelledStatus = cancelled.get("status");
            if (!"cancelled".equalsIgnoreCase(cancelledStatus)) {
                throw new IllegalStateException("Razorpay returned unexpected mandate status: " + cancelledStatus);
            }
            return cancelledStatus;
        } catch (IllegalStateException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to cancel the Razorpay auto-renewal mandate: "
                    + exception.getMessage(), exception);
        }
    }

    private boolean isTerminalProviderStatus(String status) {
        return "cancelled".equalsIgnoreCase(status) || "completed".equalsIgnoreCase(status)
                || "expired".equalsIgnoreCase(status) || "halted".equalsIgnoreCase(status);
    }

    private RazorpayClient client() throws Exception { return new RazorpayClient(keyId, keySecret); }
    private void requireGatewayCredentials() {
        if (keyId.isBlank() || keySecret.isBlank()) throw new IllegalStateException("Platform Razorpay credentials are not configured");
    }
    private boolean validCheckoutSignature(String subscriptionId, String paymentId, String signature) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(keySecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] expected = mac.doFinal((paymentId + "|" + subscriptionId).getBytes(StandardCharsets.UTF_8));
            byte[] supplied = hexToBytes(signature);
            return MessageDigest.isEqual(expected, supplied);
        } catch (Exception exception) { return false; }
    }
    private byte[] hexToBytes(String value) {
        if (value.length() % 2 != 0) return new byte[0];
        byte[] result = new byte[value.length() / 2];
        for (int i = 0; i < value.length(); i += 2) {
            int high = Character.digit(value.charAt(i), 16), low = Character.digit(value.charAt(i + 1), 16);
            if (high < 0 || low < 0) return new byte[0];
            result[i / 2] = (byte) ((high << 4) + low);
        }
        return result;
    }
    private void audit(OwnerSubscription subscription, String type, String reason) {
        auditService.logTransition(subscription.getOwnerSubscriptionId(), subscription.getOwner().getUserId(), type,
                subscription.getVersion().getVersionId(), subscription.getVersion().getVersionId(), subscription.getPricePaid(),
                subscription.getPricePaid(), BigDecimal.ZERO, reason, "OWNER");
    }

    public void ensureNoRenewMandate(UUID ownerId){
        OwnerSubscription ownerSubscription = subscriptionRepository.findActiveByOwnerId(ownerId);
        
        if(ownerSubscription != null){   
            if(ownerSubscription.getAutoRenew()){
                throw new ValidationException("You should first disable auto-renew to proceed.");
            }
        }
    }
}
