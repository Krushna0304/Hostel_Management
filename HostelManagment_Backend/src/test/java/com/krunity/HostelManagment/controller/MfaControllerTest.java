package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.model.Role;
import com.krunity.HostelManagment.model.User;
import com.krunity.HostelManagment.repository.UserRepository;
import com.krunity.HostelManagment.security.JwtFilter;
import com.krunity.HostelManagment.security.JwtUtils;
import com.krunity.HostelManagment.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
    "jwt.secret=testSecretKeyForJwtTokenGenerationThatIsLongEnough",
    "jwt.expiration-ms=3600000",
    "app.mfa.challenge-token.expiry-minutes=5"
})
class MfaControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtils jwtUtils;

    @MockBean
    private UserRepository userRepository;

    @MockBean
    private MfaTotpService mfaTotpService;

    @MockBean
    private MfaSmsOtpService mfaSmsOtpService;

    @MockBean
    private MfaRecoveryCodeService mfaRecoveryCodeService;

    @MockBean
    private MfaAuditService mfaAuditService;

    @MockBean
    private SubscriptionService subscriptionService;

    @MockBean
    private PasswordEncoder passwordEncoder;

    private User testUser;
    private Role testRole;

    @BeforeEach
    void setUp() {
        testRole = new Role();
        testRole.setRoleId(UUID.randomUUID());
        testRole.setName("USER");

        testUser = new User();
        testUser.setUserId(UUID.randomUUID());
        testUser.setUsername("testuser");
        testUser.setDisplayName("Test User");
        testUser.setPhoneNumber("+1234567890");
        testUser.setRole(testRole);
        testUser.setMfaEnabled(true);
        testUser.setMfaMethod("TOTP");

        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));
    }

    @Test
    void challengeTokenAccessingMfaStatus_shouldReturn403() throws Exception {
        // Generate a challenge token
        String challengeToken = jwtUtils.generateMfaChallengeToken("testuser");

        mockMvc.perform(get("/api/mfa/status")
                .header("Authorization", "Bearer " + challengeToken)
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Full authentication required for MFA management operations"));
    }

    @Test
    void challengeTokenAccessingEnrollStart_shouldReturn403() throws Exception {
        // Generate a challenge token
        String challengeToken = jwtUtils.generateMfaChallengeToken("testuser");

        mockMvc.perform(post("/api/mfa/totp/enroll/start")
                .header("Authorization", "Bearer " + challengeToken)
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Full authentication required for MFA management operations"));
    }

    @Test
    void challengeTokenAccessingMfaVerify_shouldReturn200() throws Exception {
        // Generate a challenge token
        String challengeToken = jwtUtils.generateMfaChallengeToken("testuser");

        // Mock the verification to succeed
        when(mfaTotpService.verifyTotp(any(), any())).thenReturn(true);

        mockMvc.perform(post("/api/mfa/verify")
                .header("Authorization", "Bearer " + challengeToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"totpCode\":\"123456\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void normalTokenAccessingMfaStatus_shouldReturn200() throws Exception {
        // Generate a normal (non-challenge) token
        String normalToken = jwtUtils.generateToken("testuser");

        // Mock the recovery code check
        when(mfaRecoveryCodeService.hasRecoveryCodes(any())).thenReturn(true);

        mockMvc.perform(get("/api/mfa/status")
                .header("Authorization", "Bearer " + normalToken)
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mfaEnabled").value(true))
                .andExpect(jsonPath("$.mfaMethod").value("TOTP"));
    }

    @Test
    void challengeTokenAccessingSmsVerify_shouldReturn200() throws Exception {
        // Generate a challenge token
        String challengeToken = jwtUtils.generateMfaChallengeToken("testuser");

        // Mock SMS verification - don't throw exception for success
        // The service method is void, so we just don't mock it to throw

        mockMvc.perform(post("/api/mfa/sms/verify")
                .header("Authorization", "Bearer " + challengeToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"otpCode\":\"123456\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void challengeTokenAccessingSmsSend_shouldReturn200() throws Exception {
        // Generate a challenge token
        String challengeToken = jwtUtils.generateMfaChallengeToken("testuser");

        // Mock SMS sending - don't throw exception for success
        // The service method is void, so we just don't mock it to throw

        mockMvc.perform(post("/api/mfa/sms/send")
                .header("Authorization", "Bearer " + challengeToken)
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("OTP sent to registered phone number"));
    }
}
