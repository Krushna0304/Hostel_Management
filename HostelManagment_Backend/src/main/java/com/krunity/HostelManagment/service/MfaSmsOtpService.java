package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.exception.MfaVerificationFailedException;
import com.krunity.HostelManagment.exception.RateLimitExceededException;
import com.krunity.HostelManagment.model.MfaOtpChallenge;
import com.krunity.HostelManagment.model.User;
import com.krunity.HostelManagment.repository.MfaOtpChallengeRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
public class MfaSmsOtpService {

    private final MfaOtpChallengeRepository otpChallengeRepository;
    private final PasswordEncoder passwordEncoder;
    private final NotificationManagementService notificationManagementService;
    private final SecureRandom secureRandom = new SecureRandom();
    
    @Value("${app.mfa.otp.length:6}")
    private int otpLength;
    
    @Value("${app.mfa.otp.expiry-minutes:5}")
    private int expiryMinutes;
    
    @Value("${app.mfa.otp.max-attempts:3}")
    private int maxAttempts;
    
    @Value("${app.mfa.otp.resend-cooldown-seconds:60}")
    private int resendCooldownSeconds;

    public MfaSmsOtpService(MfaOtpChallengeRepository otpChallengeRepository,
                            PasswordEncoder passwordEncoder,
                            NotificationManagementService notificationManagementService) {
        this.otpChallengeRepository = otpChallengeRepository;
        this.passwordEncoder = passwordEncoder;
        this.notificationManagementService = notificationManagementService;
    }

    /**
     * Generate and send SMS OTP
     */
    @Transactional
    public void generateAndSendSmsOtp(User user) {
        log.info("Generating SMS OTP for user: {}", user.getUsername());
        
        // Check resend cooldown
        List<MfaOtpChallenge> existingChallenges = otpChallengeRepository
                .findByUserIdAndExpiryTimeAfter(user.getUserId(), LocalDateTime.now());
        
        for (MfaOtpChallenge challenge : existingChallenges) {
            LocalDateTime cooldownTime = challenge.getCreatedAt().plusSeconds(resendCooldownSeconds);
            if (LocalDateTime.now().isBefore(cooldownTime)) {
                log.warn("Resend cooldown active for user: {}", user.getUsername());
                throw new RateLimitExceededException("Please wait before requesting a new code");
            }
        }
        
        // Delete existing challenges
        otpChallengeRepository.deleteByUserId(user.getUserId());
        
        // Generate OTP - NEVER hardcoded
        String otp = generateSecureOtp();
        
        // Hash with BCrypt
        String otpHash = passwordEncoder.encode(otp);
        
        // Save challenge
        MfaOtpChallenge challenge = MfaOtpChallenge.builder()
                .userId(user.getUserId())
                .otpHash(otpHash)
                .channel("SMS")
                .expiryTime(LocalDateTime.now().plusMinutes(expiryMinutes))
                .attempts(0)
                .build();
        otpChallengeRepository.save(challenge);
        
        // Send SMS (NOT logged)
        String message = String.format("Your GetKrunity MFA code is: %s. Valid for %d minutes.", 
                otp, expiryMinutes);
        notificationManagementService.enqueueEnabledChannels(
                NotificationManagementService.MFA_SMS_OTP,
                user.getPhoneNumber(),
                java.util.Map.of("otp", otp, "expiryMinutes", String.valueOf(expiryMinutes)),
                "mfa-sms-otp:" + user.getUserId() + ":" + challenge.getId());
        
        log.info("SMS OTP sent to user: {}", user.getUsername());
    }

    /**
     * Verify SMS OTP
     */
    @Transactional
    public void verifySmsOtp(User user, String otp) {
        log.debug("Verifying SMS OTP for user: {}", user.getUsername());
        
        // Find valid challenge
        List<MfaOtpChallenge> challenges = otpChallengeRepository
                .findByUserIdAndExpiryTimeAfter(user.getUserId(), LocalDateTime.now());
        
        if (challenges.isEmpty()) {
            log.warn("No valid OTP challenge found for user: {}", user.getUsername());
            throw new MfaVerificationFailedException("Code expired or not found");
        }
        
        MfaOtpChallenge challenge = challenges.get(0);
        
        // Check attempt limit
        if (challenge.getAttempts() >= maxAttempts) {
            log.warn("Max attempts exceeded for user: {}", user.getUsername());
            throw new RateLimitExceededException("Too many failed attempts");
        }
        
        // Increment attempts
        challenge.setAttempts(challenge.getAttempts() + 1);
        otpChallengeRepository.save(challenge);
        
        // Verify OTP
        if (passwordEncoder.matches(otp, challenge.getOtpHash())) {
            log.info("SMS OTP verification successful for user: {}", user.getUsername());
            // Delete challenge after successful verification
            otpChallengeRepository.delete(challenge);
        } else {
            log.warn("Invalid SMS OTP for user: {}", user.getUsername());
            throw new MfaVerificationFailedException("Invalid code");
        }
    }

    /**
     * Generate secure random OTP
     */
    private String generateSecureOtp() {
        int otp = 100000 + secureRandom.nextInt(900000); // 6-digit OTP
        return String.valueOf(otp);
    }

    /**
     * Cleanup expired challenges
     */
    @Transactional
    public void cleanupExpiredChallenges() {
        otpChallengeRepository.deleteByExpiryTimeBefore(LocalDateTime.now());
    }
}
