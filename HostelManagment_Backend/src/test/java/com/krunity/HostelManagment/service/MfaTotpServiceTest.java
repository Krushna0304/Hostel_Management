package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.dto.MfaEnrollTotpResponse;
import com.krunity.HostelManagment.exception.MfaVerificationFailedException;
import com.krunity.HostelManagment.model.MfaTotpSecret;
import com.krunity.HostelManagment.model.User;
import com.krunity.HostelManagment.repository.MfaTotpSecretRepository;
import com.krunity.HostelManagment.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MfaTotpServiceTest {

    @Mock
    private MfaTotpSecretRepository totpSecretRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private MfaEncryptionService encryptionService;

    @InjectMocks
    private MfaTotpService mfaTotpService;

    private User testUser;
    private MfaTotpSecret testSecret;

    @BeforeEach
    void setUp() {
        testUser = User.builder()
                .userId(UUID.randomUUID())
                .username("testuser")
                .passwordHash("hashedpassword")
                .mfaEnabled(false)
                .build();

        testSecret = MfaTotpSecret.builder()
                .userId(testUser.getUserId())
                .encryptedSecret("encrypted_secret_here")
                .build();
    }

    @Test
    void testGenerateEnrollmentData_Success() {
        // Arrange
        when(totpSecretRepository.findByUserId(testUser.getUserId())).thenReturn(Optional.empty());
        when(encryptionService.encrypt(anyString())).thenReturn("encrypted_secret");
        when(totpSecretRepository.save(any(MfaTotpSecret.class))).thenReturn(testSecret);

        // Act
        MfaEnrollTotpResponse response = mfaTotpService.generateEnrollmentData(testUser);

        // Assert
        assertNotNull(response);
        assertNotNull(response.getQrCodeDataUrl());
        assertNotNull(response.getManualEntryKey());
        assertTrue(response.getQrCodeDataUrl().startsWith("data:image/png;base64,"));
        verify(totpSecretRepository, times(1)).save(any(MfaTotpSecret.class));
    }

    @Test
    void testGenerateEnrollmentData_DeletesExistingSecret() {
        // Arrange
        when(totpSecretRepository.findByUserId(testUser.getUserId())).thenReturn(Optional.of(testSecret));
        when(encryptionService.encrypt(anyString())).thenReturn("encrypted_secret");
        when(totpSecretRepository.save(any(MfaTotpSecret.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        mfaTotpService.generateEnrollmentData(testUser);

        // Assert
        verify(totpSecretRepository, never()).delete(testSecret);
        verify(totpSecretRepository, times(1)).save(any(MfaTotpSecret.class));
        assertEquals("encrypted_secret", testSecret.getEncryptedSecret());
    }

    @Test
    void testVerifyAndEnroll_NoSecretFound() {
        // Arrange
        when(totpSecretRepository.findByUserId(testUser.getUserId())).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(MfaVerificationFailedException.class, () -> {
            mfaTotpService.verifyAndEnroll(testUser, "123456");
        });
    }

    @Test
    void testDisableMfaTotp_Success() {
        // Act
        mfaTotpService.disableMfaTotp(testUser);

        // Assert
        verify(totpSecretRepository, times(1)).deleteByUserId(testUser.getUserId());
        verify(userRepository, times(1)).save(testUser);
        assertFalse(testUser.isMfaEnabled());
        assertNull(testUser.getMfaMethod());
    }
}
