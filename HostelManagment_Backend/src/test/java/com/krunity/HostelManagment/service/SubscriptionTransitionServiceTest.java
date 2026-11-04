package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.dto.SubscriptionTransitionDto;
import com.krunity.HostelManagment.enums.SubscriptionStatus;
import com.krunity.HostelManagment.exception.ValidationException;
import com.krunity.HostelManagment.model.*;
import com.krunity.HostelManagment.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Owner subscription transition conflict workflow")
class SubscriptionTransitionServiceTest {
    @Mock private OwnerSubscriptionRepository subscriptionRepository;
    @Mock private SubscriptionPendingTransitionRepository pendingRepository;
    @Mock private SubscriptionVersionFeatureRepository versionFeatureRepository;
    @Mock private OwnerSubscriptionFeatureRepository ownerFeatureRepository;
    @Mock private OwnerFeatureUsageRepository featureUsageRepository;
    @Mock private SubscriptionAuditTrailService auditService;
    @Mock private SubscriptionPlanVersionRepository versionRepository;
    @Mock private SubscriptionPaymentRepository paymentRepository;
    @Mock private PaymentService paymentService;
    @InjectMocks private SubscriptionTransitionService service;

    private UUID ownerId;
    private OwnerSubscription subscription;
    private SubscriptionPlanVersion premium;
    private SubscriptionPlanVersion basic;

    @BeforeEach
    void setUp() {
        ownerId = UUID.randomUUID();
        User owner = User.builder().userId(ownerId).username("owner").build();
        premium = version("Premium", 1000, 2700, 10000);
        basic = version("Basic", 500, 1350, 5000);
        subscription = OwnerSubscription.builder().ownerSubscriptionId(UUID.randomUUID()).owner(owner).version(premium)
                .status(SubscriptionStatus.ACTIVE).isActive(true).billingCycle("MONTHLY").pricePaid(BigDecimal.valueOf(1000))
                .nextRenewalDate(LocalDate.now().plusMonths(1)).build();
        when(subscriptionRepository.findByOwner_UserIdAndIsActiveTrue(ownerId)).thenReturn(Optional.of(subscription));
        when(subscriptionRepository.findByIdForUpdate(subscription.getOwnerSubscriptionId())).thenReturn(Optional.of(subscription));
        when(pendingRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(versionRepository.findById(basic.getVersionId())).thenReturn(Optional.of(basic));
        when(versionRepository.findById(premium.getVersionId())).thenReturn(Optional.of(premium));
    }

    @Test
    void pendingBillingCycleChangeOffersReplaceAndCombineForDowngrade() {
        SubscriptionPendingTransition pending = scheduled("BILLING_CYCLE_CHANGE", premium, premium, "MONTHLY", "ANNUAL");
        when(pendingRepository.findOpenByOwnerSubscriptionId(subscription.getOwnerSubscriptionId())).thenReturn(List.of(pending));

        var preview = service.previewScheduledChange(ownerId, SubscriptionTransitionDto.TransitionPreviewRequest.builder()
                .requestedType("DOWNGRADE").targetVersionId(basic.getVersionId()).build());

        assertTrue(preview.isDecisionRequired());
        assertEquals("BASIC", preview.getCombine().getPlanName().toUpperCase());
        assertEquals("ANNUAL", preview.getCombine().getBillingCycle());
        assertEquals("MONTHLY", preview.getReplace().getBillingCycle());
    }

    @Test
    void combiningBillingCycleChangeWithDowngradeSupersedesOldTransition() {
        SubscriptionPendingTransition pending = scheduled("BILLING_CYCLE_CHANGE", premium, premium, "MONTHLY", "ANNUAL");
        when(pendingRepository.findOpenByOwnerSubscriptionIdForUpdate(subscription.getOwnerSubscriptionId())).thenReturn(List.of(pending));

        service.pendDowngrade(ownerId, basic.getVersionId(), null, "COMBINE");

        assertEquals("SUPERSEDED", pending.getStatus());
        ArgumentCaptor<SubscriptionPendingTransition> captor = ArgumentCaptor.forClass(SubscriptionPendingTransition.class);
        verify(pendingRepository, atLeast(2)).save(captor.capture());
        SubscriptionPendingTransition replacement = captor.getAllValues().get(captor.getAllValues().size() - 1);
        assertEquals("DOWNGRADE", replacement.getTransitionType());
        assertEquals("ANNUAL", replacement.getToBillingCycle());
        assertEquals(basic, replacement.getToVersion());
    }

    @Test
    void combiningDowngradeWithBillingCycleChangeCreatesOneFuturePaidTransition() {
        SubscriptionPendingTransition pending = scheduled("DOWNGRADE", premium, basic, "MONTHLY", "MONTHLY");
        when(pendingRepository.findOpenByOwnerSubscriptionIdForUpdate(subscription.getOwnerSubscriptionId())).thenReturn(List.of(pending));

        var result = service.beginBillingCycleChange(ownerId, "ANNUAL", "COMBINE");

        assertEquals("SUPERSEDED", pending.getStatus());
        assertEquals(basic.getVersionId(), result.getToVersionId());
        assertEquals("ANNUAL", result.getToBillingCycle());
        assertEquals(BigDecimal.valueOf(5000), result.getChargeAmount());
    }

    @Test
    void immediateUpgradeSupersedesScheduledTransitionBeforePayment() {
        SubscriptionPlanVersion enterprise = version("Enterprise", 1500, 4050, 15000);
        when(versionRepository.findById(enterprise.getVersionId())).thenReturn(Optional.of(enterprise));
        SubscriptionPendingTransition pending = scheduled("DOWNGRADE", premium, basic, "MONTHLY", "MONTHLY");
        when(pendingRepository.findOpenByOwnerSubscriptionIdForUpdate(subscription.getOwnerSubscriptionId())).thenReturn(List.of(pending));

        service.beginUpgrade(ownerId, enterprise.getVersionId(), null);

        assertEquals("SUPERSEDED", pending.getStatus());
        verify(pendingRepository, atLeast(2)).save(any(SubscriptionPendingTransition.class));
    }

    @Test
    void pendingPaymentBlocksConflictingRequests() {
        SubscriptionPendingTransition payment = scheduled("UPGRADE", premium, basic, "MONTHLY", "MONTHLY");
        payment.setStatus("PENDING_PAYMENT");
        when(pendingRepository.findOpenByOwnerSubscriptionIdForUpdate(subscription.getOwnerSubscriptionId())).thenReturn(List.of(payment));

        assertThrows(ValidationException.class, () -> service.pendDowngrade(ownerId, basic.getVersionId(), null, null));
        assertThrows(ValidationException.class, () -> service.beginBillingCycleChange(ownerId, "ANNUAL", null));
    }

    @Test
    void changeOptionsAreUnavailableWhileAnySubscriptionCheckoutIsPending() {
        SubscriptionPendingTransition payment = scheduled("UPGRADE", premium, basic, "MONTHLY", "MONTHLY");
        payment.setStatus("PENDING_PAYMENT");
        when(pendingRepository.findOpenByOwnerSubscriptionId(subscription.getOwnerSubscriptionId())).thenReturn(List.of(payment));

        var result = service.getChangeOptions(ownerId, "UPGRADE");

        assertFalse(result.actionAvailable());
        assertTrue(result.options().isEmpty());
        assertTrue(result.message().contains("checkout is awaiting completion"));
        verify(versionRepository, never()).findByIsCurrentTrueAndPlan_IsActiveTrue();
    }

    @Test
    void pendingBillingCyclePaymentCanBeResumedWithoutCreatingAnotherTransition() {
        SubscriptionPendingTransition payment = scheduled("BILLING_CYCLE_CHANGE", premium, premium, "MONTHLY", "ANNUAL");
        payment.setStatus("PENDING_PAYMENT");
        payment.setChargeAmount(BigDecimal.valueOf(10000));
        when(pendingRepository.findOpenByOwnerSubscriptionIdForUpdate(subscription.getOwnerSubscriptionId())).thenReturn(List.of(payment));

        var result = service.beginBillingCycleChange(ownerId, "ANNUAL", null);

        assertEquals(payment.getTransitionId(), result.getPendingTransitionId());
        assertEquals(premium.getVersionId(), result.getToVersionId());
        verify(pendingRepository, never()).save(any());
    }

    @Test
    void billingCycleChangeIsScheduledWithoutAnImmediatePayment() {
        when(pendingRepository.findOpenByOwnerSubscriptionIdForUpdate(subscription.getOwnerSubscriptionId())).thenReturn(List.of());

        var result = service.beginBillingCycleChange(ownerId, "ANNUAL", null);

        assertFalse(result.isPaymentRequired());
        ArgumentCaptor<SubscriptionPendingTransition> transition = ArgumentCaptor.forClass(SubscriptionPendingTransition.class);
        verify(pendingRepository).save(transition.capture());
        assertEquals("PENDING", transition.getValue().getStatus());
        verify(auditService).logTransition(any(), eq(ownerId), eq("BILLING_CYCLE_CHANGE_SCHEDULED"), any(), any(), any(), any(), isNull(), any(), eq("OWNER"));
    }

    @Test
    void cancellationKeepsCurrentSubscriptionAndMarksScheduledTransitionCancelled() {
        SubscriptionPendingTransition pending = scheduled("BILLING_CYCLE_CHANGE", premium, premium, "MONTHLY", "ANNUAL");
        pending.setOwner(subscription.getOwner());
        when(pendingRepository.findById(pending.getTransitionId())).thenReturn(Optional.of(pending));
        when(paymentRepository.findByTransitionIdAndStatus(pending.getTransitionId(), com.krunity.HostelManagment.enums.PaymentStatus.COMPLETED)).thenReturn(Optional.empty());

        service.cancelPendingDowngrade(ownerId, pending.getTransitionId(), "Owner changed mind");

        assertEquals("CANCELLED", pending.getStatus());
        assertEquals("MONTHLY", subscription.getBillingCycle());
        assertEquals(premium, subscription.getVersion());
        ArgumentCaptor<BigDecimal> fromPrice = ArgumentCaptor.forClass(BigDecimal.class);
        ArgumentCaptor<BigDecimal> toPrice = ArgumentCaptor.forClass(BigDecimal.class);
        verify(auditService).logTransition(any(), any(), any(), any(), any(), fromPrice.capture(), toPrice.capture(),
                isNull(), any(), any());
        assertEquals(BigDecimal.valueOf(1000), fromPrice.getValue());
        assertEquals(BigDecimal.valueOf(10000), toPrice.getValue());
    }

    @Test
    void cancellationAllowsAnUpgradeAwaitingPayment() {
        SubscriptionPendingTransition pending = scheduled("UPGRADE", premium, basic, "MONTHLY", "MONTHLY");
        pending.setStatus("PENDING_PAYMENT");
        when(pendingRepository.findById(pending.getTransitionId())).thenReturn(Optional.of(pending));

        service.cancelPendingDowngrade(ownerId, pending.getTransitionId(), "Owner cancelled checkout");

        assertEquals("CANCELLED", pending.getStatus());
        verify(paymentRepository).findByTransitionIdAndStatus(pending.getTransitionId(), com.krunity.HostelManagment.enums.PaymentStatus.PENDING);
        verify(auditService).logTransition(any(), eq(ownerId), eq("UPGRADE_CANCELLED"), any(), any(), any(), any(), isNull(), any(), eq("OWNER"));
    }

    private SubscriptionPlanVersion version(String name, long monthly, long quarterly, long annual) {
        SubscriptionPlan plan = SubscriptionPlan.builder().planId(UUID.randomUUID()).planName(name).isActive(true).build();
        return SubscriptionPlanVersion.builder().versionId(UUID.randomUUID()).plan(plan).versionNumber(1).isCurrent(true)
                .priceMonthly(BigDecimal.valueOf(monthly)).priceQuarterly(BigDecimal.valueOf(quarterly)).priceAnnually(BigDecimal.valueOf(annual)).build();
    }

    private SubscriptionPendingTransition scheduled(String type, SubscriptionPlanVersion from, SubscriptionPlanVersion to, String fromCycle, String toCycle) {
        return SubscriptionPendingTransition.builder().transitionId(UUID.randomUUID()).ownerSubscription(subscription).owner(subscription.getOwner())
                .transitionType(type).fromVersion(from).toVersion(to).fromBillingCycle(fromCycle).toBillingCycle(toCycle)
                .scheduledDate(subscription.getNextRenewalDate()).status("PENDING").build();
    }
}
