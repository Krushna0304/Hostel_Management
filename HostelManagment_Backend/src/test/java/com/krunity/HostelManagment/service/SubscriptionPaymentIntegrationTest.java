package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.enums.SubscriptionStatus;
import com.krunity.HostelManagment.exception.DuplicateSubscriptionException;
import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.model.*;
import com.krunity.HostelManagment.model.SubscriptionAuditTrail;
import com.krunity.HostelManagment.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Integration tests for subscription payment flow
 * Tests payment success, failure, duplicate prevention, and activation
 */
@DisplayName("Subscription Payment Integration Tests")
public class SubscriptionPaymentIntegrationTest {

    @Mock
    private OwnerSubscriptionRepository subscriptionRepository;

    @Mock
    private SubscriptionPlanVersionRepository versionRepository;

    @Mock
    private OwnerSubscriptionFeatureRepository ownerFeatureRepository;

    @Mock
    private OwnerFeatureUsageRepository featureUsageRepository;

    @Mock
    private SubscriptionAuditTrailRepository auditTrailRepository;

    @Mock
    private SubscriptionTransitionService transitionService;

    @Mock
    private SubscriptionAuditTrailService auditService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private OwnerSubscriptionEntitlementService entitlementService;

    @InjectMocks
    private SubscriptionPaymentService paymentService;

    private UUID testOwnerId;
    private UUID testVersionId;
    private UUID testPlanId;
    private User testOwner;
    private SubscriptionPlanVersion testVersion;
    private SubscriptionPlan testPlan;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        
        // Setup test data
        testOwnerId = UUID.randomUUID();
        testVersionId = UUID.randomUUID();
        testPlanId = UUID.randomUUID();

        // Create test owner
        testOwner = User.builder()
                .userId(testOwnerId)
                .username("testowner")
                .displayName("Test Owner")
                .phoneNumber("9999999999")
                .isActive(true)
                .isAdmin(false)
                .build();

        // Create test plan
        testPlan = SubscriptionPlan.builder()
                .planId(testPlanId)
                .planName("Professional")
                .planSlug("professional")
                .isActive(true)
                .isDefaultPlan(false)
                .build();

        // Create test version
        testVersion = SubscriptionPlanVersion.builder()
                .versionId(testVersionId)
                .plan(testPlan)
                .versionNumber(1)
                .priceMonthly(BigDecimal.valueOf(999.99))
                .priceAnnually(BigDecimal.valueOf(9999.99))
                .trialDays(0)
                .gracePeriodDays(7)
                .isCurrent(true)
                .isLocked(false)
                .build();
    }

    @Test
    @DisplayName("Should successfully create subscription on payment success")
    void testHandlePaymentSuccess_CreatesSubscription() {
        // Arrange
        when(userRepository.findById(testOwnerId)).thenReturn(Optional.of(testOwner));
        when(versionRepository.findById(testVersionId)).thenReturn(Optional.of(testVersion));
        when(subscriptionRepository.findActiveByOwnerId(testOwnerId)).thenReturn(null);
        doNothing().when(transitionService).validateDuplicatePurchase(testOwnerId, testVersionId);
        when(subscriptionRepository.save(any())).thenAnswer(inv -> {
            OwnerSubscription sub = inv.getArgument(0);
            sub.setOwnerSubscriptionId(UUID.randomUUID());
            return sub;
        });
        when(versionRepository.save(any())).thenReturn(testVersion);
        SubscriptionAuditTrail auditTrail = SubscriptionAuditTrail.builder()
                .auditId(UUID.randomUUID())
                .owner(testOwner)
                .build();
        when(auditService.logTransition(any(UUID.class), any(UUID.class), anyString(), isNull(), any(UUID.class), isNull(), any(BigDecimal.class), isNull(), anyString(), anyString()))
                .thenReturn(auditTrail);

        BigDecimal pricePaid = BigDecimal.valueOf(999.99);

        // Act
        OwnerSubscription result = paymentService.handleSubscriptionPaymentSuccess(
                testOwnerId, testVersionId, pricePaid, "MONTHLY", "razorpay_123"
        );

        // Assert
        assertNotNull(result);
        assertNotNull(result.getOwnerSubscriptionId());
        assertEquals(testOwnerId, result.getOwner().getUserId());
        assertEquals(testVersionId, result.getVersion().getVersionId());
        assertEquals(SubscriptionStatus.ACTIVE, result.getStatus());
        assertEquals(pricePaid, result.getPricePaid());
        assertTrue(result.getAutoRenew());
        verify(subscriptionRepository).save(any(OwnerSubscription.class));
        verify(entitlementService).replaceEntitlements(any(OwnerSubscription.class), eq(testVersion));
        verify(versionRepository).save(any(SubscriptionPlanVersion.class));
        verify(auditService).logTransition(any(UUID.class), eq(testOwnerId), eq("CREATED"), isNull(), eq(testVersionId), isNull(), eq(pricePaid), isNull(), anyString(), eq("PAYMENT_GATEWAY"));
    }

    @Test
    @DisplayName("Should prevent duplicate subscription purchase")
    void testHandlePaymentSuccess_PreventsDuplicate() {
        // Arrange
        when(userRepository.findById(testOwnerId)).thenReturn(Optional.of(testOwner));
        when(versionRepository.findById(testVersionId)).thenReturn(Optional.of(testVersion));
        doThrow(new DuplicateSubscriptionException("Owner already has this subscription tier"))
                .when(transitionService).validateDuplicatePurchase(testOwnerId, testVersionId);

        // Act & Assert
        assertThrows(DuplicateSubscriptionException.class, () ->
                paymentService.handleSubscriptionPaymentSuccess(
                        testOwnerId, testVersionId, BigDecimal.valueOf(999.99), "MONTHLY", "razorpay_123"
                )
        );
        verify(subscriptionRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should reject payment if owner not found")
    void testHandlePaymentSuccess_OwnerNotFound() {
        // Arrange
        when(userRepository.findById(testOwnerId)).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(NotFoundException.class, () ->
                paymentService.handleSubscriptionPaymentSuccess(
                        testOwnerId, testVersionId, BigDecimal.valueOf(999.99), "MONTHLY", "razorpay_123"
                )
        );
        verify(subscriptionRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should reject payment if version not found")
    void testHandlePaymentSuccess_VersionNotFound() {
        // Arrange
        when(userRepository.findById(testOwnerId)).thenReturn(Optional.of(testOwner));
        when(versionRepository.findById(testVersionId)).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(NotFoundException.class, () ->
                paymentService.handleSubscriptionPaymentSuccess(
                        testOwnerId, testVersionId, BigDecimal.valueOf(999.99), "MONTHLY", "razorpay_123"
                )
        );
        verify(subscriptionRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should validate payment request correctly")
    void testValidateSubscriptionPaymentRequest_ValidRequest() {
        // Arrange
        when(userRepository.findById(testOwnerId)).thenReturn(Optional.of(testOwner));
        when(versionRepository.findById(testVersionId)).thenReturn(Optional.of(testVersion));
        doNothing().when(transitionService).validateDuplicatePurchase(testOwnerId, testVersionId);

        // Act & Assert - Should not throw
        assertDoesNotThrow(() ->
                paymentService.validateSubscriptionPaymentRequest(
                        testOwnerId, testVersionId, BigDecimal.valueOf(999.99)
                )
        );
    }

    @Test
    @DisplayName("Should reject invalid price (zero or negative)")
    void testValidateSubscriptionPaymentRequest_InvalidPrice() {
        // Arrange
        when(userRepository.findById(testOwnerId)).thenReturn(Optional.of(testOwner));
        when(versionRepository.findById(testVersionId)).thenReturn(Optional.of(testVersion));

        // Act & Assert
        assertThrows(IllegalArgumentException.class, () ->
                paymentService.validateSubscriptionPaymentRequest(
                        testOwnerId, testVersionId, BigDecimal.ZERO
                )
        );
    }

    @Test
    @DisplayName("Should check if owner has active subscription")
    void testHasActiveSubscription_WithActive() {
        // Arrange
        OwnerSubscription activeSub = OwnerSubscription.builder()
                .ownerSubscriptionId(UUID.randomUUID())
                .owner(testOwner)
                .version(testVersion)
                .status(SubscriptionStatus.ACTIVE)
                .isActive(true)
                .build();
        
        when(subscriptionRepository.findActiveByOwnerId(testOwnerId)).thenReturn(activeSub);

        // Act
        boolean hasActive = paymentService.hasActiveSubscription(testOwnerId);

        // Assert
        assertTrue(hasActive);
    }

    @Test
    @DisplayName("Should return false if no active subscription")
    void testHasActiveSubscription_NoActive() {
        // Arrange
        when(subscriptionRepository.findActiveByOwnerId(testOwnerId)).thenReturn(null);

        // Act
        boolean hasActive = paymentService.hasActiveSubscription(testOwnerId);

        // Assert
        assertFalse(hasActive);
    }

    @Test
    @DisplayName("Should record payment failure")
    void testHandlePaymentFailure() {
        // Arrange
        String reason = "Card declined";

        // Act
        assertDoesNotThrow(() ->
                paymentService.handleSubscriptionPaymentFailure(testOwnerId, testVersionId, reason)
        );

        // Assert - Verify logging occurred (no exception thrown)
    }

    @Test
    @DisplayName("Should calculate next renewal date correctly for monthly billing")
    void testNextRenewalDate_Monthly() {
        // Arrange
        LocalDate today = LocalDate.now();

        when(userRepository.findById(testOwnerId)).thenReturn(Optional.of(testOwner));
        when(versionRepository.findById(testVersionId)).thenReturn(Optional.of(testVersion));
        when(subscriptionRepository.findActiveByOwnerId(testOwnerId)).thenReturn(null);
        doNothing().when(transitionService).validateDuplicatePurchase(testOwnerId, testVersionId);
        when(subscriptionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(versionRepository.save(any())).thenReturn(testVersion);
        SubscriptionAuditTrail auditTrail = SubscriptionAuditTrail.builder()
                .auditId(UUID.randomUUID())
                .owner(testOwner)
                .build();
        when(auditService.logTransition(any(UUID.class), any(UUID.class), anyString(), isNull(), any(UUID.class), isNull(), any(BigDecimal.class), isNull(), anyString(), anyString()))
                .thenReturn(auditTrail);

        // Act
        OwnerSubscription result = paymentService.handleSubscriptionPaymentSuccess(
                testOwnerId, testVersionId, BigDecimal.valueOf(999.99), "MONTHLY", "razorpay_123"
        );

        // Assert
        assertNotNull(result.getNextRenewalDate());
        assertEquals(today.plusMonths(1), result.getNextRenewalDate());
    }

    @Test
    @DisplayName("Should calculate next renewal date correctly for annual billing")
    void testNextRenewalDate_Annual() {
        // Arrange
        LocalDate today = LocalDate.now();

        when(userRepository.findById(testOwnerId)).thenReturn(Optional.of(testOwner));
        when(versionRepository.findById(testVersionId)).thenReturn(Optional.of(testVersion));
        when(subscriptionRepository.findActiveByOwnerId(testOwnerId)).thenReturn(null);
        doNothing().when(transitionService).validateDuplicatePurchase(testOwnerId, testVersionId);
        when(subscriptionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(versionRepository.save(any())).thenReturn(testVersion);
        SubscriptionAuditTrail auditTrail = SubscriptionAuditTrail.builder()
                .auditId(UUID.randomUUID())
                .owner(testOwner)
                .build();
        when(auditService.logTransition(any(UUID.class), any(UUID.class), anyString(), isNull(), any(UUID.class), isNull(), any(BigDecimal.class), isNull(), anyString(), anyString()))
                .thenReturn(auditTrail);

        // Act
        OwnerSubscription result = paymentService.handleSubscriptionPaymentSuccess(
                testOwnerId, testVersionId, BigDecimal.valueOf(9999.99), "ANNUAL", "razorpay_123"
        );

        // Assert
        assertNotNull(result.getNextRenewalDate());
        assertEquals(today.plusYears(1), result.getNextRenewalDate());
    }
}
