package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.enums.CashPaymentMethod;
import com.krunity.HostelManagment.exception.ConflictException;
import com.krunity.HostelManagment.model.CashPaymentOtpCandidate;
import com.krunity.HostelManagment.repository.CashPaymentOtpRepository;
import com.krunity.HostelManagment.repository.PaymentOtpRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CashPaymentOtpServiceTest {

    @Mock
    private CashPaymentOtpRepository otpRepository;

    @Mock
    private PaymentOtpRepository paymentOtpRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private ResourceResolver resourceResolver;

    @Mock
    private CashPaymentSettingsService cashPaymentSettingsService;

    @Mock
    private NotificationManagementService notificationManagementService;

    @InjectMocks
    private CashPaymentOtpService cashPaymentOtpService;

    @Test
    void verifyUsesOneCandidateQueryAndConsumesMatchedAuthorization() {
        UUID authorizationId = UUID.randomUUID();
        when(paymentOtpRepository.findVerificationCandidates(
                eq("request-1"), eq(CashPaymentMethod.AGREEMENT.name()), any()))
                .thenReturn(List.of(new CashPaymentOtpCandidate(authorizationId, "encoded-otp")));
        when(passwordEncoder.matches("123456", "encoded-otp")).thenReturn(true);
        when(paymentOtpRepository.markUsedIfUnused(authorizationId)).thenReturn(1);

        assertTrue(cashPaymentOtpService.verifyAgreementOtp("request-1", "123456"));

        verify(paymentOtpRepository, times(1)).findVerificationCandidates(
                eq("request-1"), eq(CashPaymentMethod.AGREEMENT.name()), any());
        verify(paymentOtpRepository, times(1)).markUsedIfUnused(authorizationId);
        verifyNoInteractions(otpRepository);
    }

    @Test
    void verifyThrowsForInvalidOtpWithoutConsumingAuthorization() {
        when(paymentOtpRepository.findVerificationCandidates(
                eq("request-1"), eq(CashPaymentMethod.AGREEMENT.name()), any()))
                .thenReturn(List.of(new CashPaymentOtpCandidate(UUID.randomUUID(), "encoded-otp")));
        when(passwordEncoder.matches("000000", "encoded-otp")).thenReturn(false);

        assertThrows(ConflictException.class,
                () -> cashPaymentOtpService.verifyAgreementOtp("request-1", "000000"));

        verify(paymentOtpRepository, never()).markUsedIfUnused(any());
    }
}
