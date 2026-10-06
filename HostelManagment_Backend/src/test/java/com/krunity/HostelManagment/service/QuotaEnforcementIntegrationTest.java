package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.enums.SubscriptionStatus;
import com.krunity.HostelManagment.exception.QuotaExceededException;
import com.krunity.HostelManagment.model.*;
import com.krunity.HostelManagment.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Integration tests for quota enforcement
 * Tests feature usage tracking and quota limit enforcement
 */
@DisplayName("Quota Enforcement Integration Tests")
public class QuotaEnforcementIntegrationTest {

    @Mock
    private OwnerSubscriptionRepository subscriptionRepository;

    @Mock
    private OwnerSubscriptionFeatureRepository ownerFeatureRepository;

    @Mock
    private OwnerFeatureUsageRepository usageRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private OwnerSubscriptionService subscriptionService;

    @InjectMocks
    private FeatureUsageService featureUsageService;

    private UUID testOwnerId;
    private UUID testSubscriptionId;
    private User testOwner;
    private OwnerSubscription testSubscription;
    private OwnerSubscriptionFeature hostelsFeature;
    private OwnerFeatureUsage hostelsUsage;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);

        testOwnerId = UUID.randomUUID();
        testSubscriptionId = UUID.randomUUID();

        testOwner = User.builder()
                .userId(testOwnerId)
                .username("testowner")
                .displayName("Test Owner")
                .isActive(true)
                .build();

        testSubscription = OwnerSubscription.builder()
                .ownerSubscriptionId(testSubscriptionId)
                .owner(testOwner)
                .status(SubscriptionStatus.ACTIVE)
                .isActive(true)
                .pricePaid(BigDecimal.valueOf(999.99))
                .billingCycle("MONTHLY")
                .build();

        hostelsFeature = OwnerSubscriptionFeature.builder()
                .ownerSubscriptionFeatureId(UUID.randomUUID())
                .ownerSubscription(testSubscription)
                .featureCode("HOSTELS")
                .featureName("Hostels")
                .limitValue(5L)
                .isIncluded(true)
                .isCustomized(false)
                .build();

        hostelsUsage = OwnerFeatureUsage.builder()
                .usageId(UUID.randomUUID())
                .owner(testOwner)
                .featureCode("HOSTELS")
                .usedValue(3L)
                .build();

        // Default setup for active subscription
        when(subscriptionService.getActiveSubscription(testOwnerId)).thenReturn(testSubscription);
    }

    @Test
    @DisplayName("Should allow resource creation when usage is within quota")
    void testEnforceLimit_WithinQuota() {
        // Arrange
        when(subscriptionRepository.findActiveByOwnerId(testOwnerId)).thenReturn(testSubscription);
        when(ownerFeatureRepository.findByOwnerSubscriptionIdAndFeatureCode(testSubscriptionId, "HOSTELS"))
                .thenReturn(Optional.of(hostelsFeature));
        when(usageRepository.findByOwnerIdAndFeatureCode(testOwnerId, "HOSTELS"))
                .thenReturn(Optional.of(hostelsUsage));

        // Act & Assert - Should not throw
        assertDoesNotThrow(() ->
                featureUsageService.enforceLimit(testOwnerId, "HOSTELS", 1)
        );
    }

    @Test
    @DisplayName("Should reject resource creation when usage exceeds quota")
    void testEnforceLimit_ExceedsQuota() {
        // Arrange
        hostelsUsage.setUsedValue(5L); // Already at limit
        when(subscriptionRepository.findActiveByOwnerId(testOwnerId)).thenReturn(testSubscription);
        when(ownerFeatureRepository.findByOwnerSubscriptionIdAndFeatureCode(testSubscriptionId, "HOSTELS"))
                .thenReturn(Optional.of(hostelsFeature));
        when(usageRepository.findByOwnerIdAndFeatureCode(testOwnerId, "HOSTELS"))
                .thenReturn(Optional.of(hostelsUsage));

        // Act & Assert
        assertThrows(QuotaExceededException.class, () ->
                featureUsageService.enforceLimit(testOwnerId, "HOSTELS", 1)
        );
    }

    @Test
    @DisplayName("Should correctly increment usage after successful operation")
    void testIncrementUsage_Success() {
        // Arrange
        when(usageRepository.findByOwnerIdAndFeatureCode(testOwnerId, "HOSTELS"))
                .thenReturn(Optional.of(hostelsUsage));
        when(usageRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        long initialUsage = hostelsUsage.getUsedValue();

        // Act
        featureUsageService.incrementUsage(testOwnerId, "HOSTELS", 1);

        // Assert
        verify(usageRepository).save(any(OwnerFeatureUsage.class));
        assertEquals(initialUsage + 1, hostelsUsage.getUsedValue());
    }

    @Test
    @DisplayName("Should correctly decrement usage")
    void testDecrementUsage_Success() {
        // Arrange
        when(usageRepository.findByOwnerIdAndFeatureCode(testOwnerId, "HOSTELS"))
                .thenReturn(Optional.of(hostelsUsage));
        when(usageRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        long initialUsage = hostelsUsage.getUsedValue();

        // Act
        featureUsageService.decrementUsage(testOwnerId, "HOSTELS", 1);

        // Assert
        verify(usageRepository).save(any(OwnerFeatureUsage.class));
        assertEquals(initialUsage - 1, hostelsUsage.getUsedValue());
    }

    @Test
    @DisplayName("Should get current usage for feature")
    void testGetUsage() {
        // Arrange
        when(usageRepository.findByOwnerIdAndFeatureCode(testOwnerId, "HOSTELS"))
                .thenReturn(Optional.of(hostelsUsage));

        // Act
        long usage = featureUsageService.getUsage(testOwnerId, "HOSTELS");

        // Assert
        assertEquals(3L, usage);
    }

    @Test
    @DisplayName("Should get feature limit from subscription")
    void testGetLimit() {
        // Arrange
        when(subscriptionRepository.findActiveByOwnerId(testOwnerId)).thenReturn(testSubscription);
        when(ownerFeatureRepository.findByOwnerSubscriptionIdAndFeatureCode(testSubscriptionId, "HOSTELS"))
                .thenReturn(Optional.of(hostelsFeature));

        // Act
        long limit = featureUsageService.getLimit(testOwnerId, "HOSTELS");

        // Assert
        assertEquals(5L, limit);
    }

    @Test
    @DisplayName("Should calculate usage percentage correctly")
    void testGetUsagePercentage() {
        // Arrange
        when(usageRepository.findByOwnerIdAndFeatureCode(testOwnerId, "HOSTELS"))
                .thenReturn(Optional.of(hostelsUsage));
        when(subscriptionRepository.findActiveByOwnerId(testOwnerId)).thenReturn(testSubscription);
        when(ownerFeatureRepository.findByOwnerSubscriptionIdAndFeatureCode(testSubscriptionId, "HOSTELS"))
                .thenReturn(Optional.of(hostelsFeature));

        // Act
        double percentage = featureUsageService.getUsagePercentage(testOwnerId, "HOSTELS");

        // Assert
        assertEquals(60.0, percentage, 0.01); // 3/5 = 60%
    }

    @Test
    @DisplayName("Should check if usage is within quota")
    void testCanUse_WithinQuota() {
        // Arrange
        when(usageRepository.findByOwnerIdAndFeatureCode(testOwnerId, "HOSTELS"))
                .thenReturn(Optional.of(hostelsUsage));
        when(subscriptionRepository.findActiveByOwnerId(testOwnerId)).thenReturn(testSubscription);
        when(ownerFeatureRepository.findByOwnerSubscriptionIdAndFeatureCode(testSubscriptionId, "HOSTELS"))
                .thenReturn(Optional.of(hostelsFeature));

        // Act
        boolean canUse = featureUsageService.canUse(testOwnerId, "HOSTELS", 1);

        // Assert
        assertTrue(canUse);
    }

    @Test
    @DisplayName("Should return false when quota would be exceeded")
    void testCanUse_WouldExceedQuota() {
        // Arrange
        hostelsUsage.setUsedValue(5L); // Already at limit
        when(usageRepository.findByOwnerIdAndFeatureCode(testOwnerId, "HOSTELS"))
                .thenReturn(Optional.of(hostelsUsage));
        when(subscriptionRepository.findActiveByOwnerId(testOwnerId)).thenReturn(testSubscription);
        when(ownerFeatureRepository.findByOwnerSubscriptionIdAndFeatureCode(testSubscriptionId, "HOSTELS"))
                .thenReturn(Optional.of(hostelsFeature));

        // Act
        boolean canUse = featureUsageService.canUse(testOwnerId, "HOSTELS", 1);

        // Assert
        assertFalse(canUse);
    }

    @Test
    @DisplayName("Should throw QuotaExceededException with correct details")
    void testQuotaExceededException_HasDetails() {
        // Arrange
        when(subscriptionRepository.findActiveByOwnerId(testOwnerId)).thenReturn(testSubscription);
        when(ownerFeatureRepository.findByOwnerSubscriptionIdAndFeatureCode(testSubscriptionId, "HOSTELS"))
                .thenReturn(Optional.of(hostelsFeature));
        when(usageRepository.findByOwnerIdAndFeatureCode(testOwnerId, "HOSTELS"))
                .thenReturn(Optional.of(hostelsUsage));
        hostelsUsage.setUsedValue(5L); // At limit

        // Act
        QuotaExceededException exception = assertThrows(QuotaExceededException.class, () ->
                featureUsageService.enforceLimit(testOwnerId, "HOSTELS", 1)
        );

        // Assert
        assertEquals("HOSTELS", exception.getFeatureCode());
        assertEquals(5L, exception.getCurrentUsage());
        assertEquals(5L, exception.getLimit());
        assertEquals(1L, exception.getRequestedAmount());
    }

    @Test
    @DisplayName("Should handle batch usage increment")
    void testIncrementUsage_Batch() {
        // Arrange
        when(usageRepository.findByOwnerIdAndFeatureCode(testOwnerId, "HOSTELS"))
                .thenReturn(Optional.of(hostelsUsage));
        when(usageRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        long initialUsage = hostelsUsage.getUsedValue();

        // Act
        featureUsageService.incrementUsage(testOwnerId, "HOSTELS", 2);

        // Assert
        verify(usageRepository).save(any(OwnerFeatureUsage.class));
        assertEquals(initialUsage + 2, hostelsUsage.getUsedValue());
    }

    @Test
    @DisplayName("Should prevent decrement below zero")
    void testDecrementUsage_PreventNegative() {
        // Arrange
        hostelsUsage.setUsedValue(0L);
        when(usageRepository.findByOwnerIdAndFeatureCode(testOwnerId, "HOSTELS"))
                .thenReturn(Optional.of(hostelsUsage));
        when(usageRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // Act
        featureUsageService.decrementUsage(testOwnerId, "HOSTELS", 1);

        // Assert - Should not go below zero
        assertEquals(0L, hostelsUsage.getUsedValue());
    }
}
