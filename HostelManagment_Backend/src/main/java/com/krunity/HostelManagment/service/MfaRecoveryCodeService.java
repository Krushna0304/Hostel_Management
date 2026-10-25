package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.exception.MfaVerificationFailedException;
import com.krunity.HostelManagment.model.MfaRecoveryCode;
import com.krunity.HostelManagment.model.MfaTotpSecret;
import com.krunity.HostelManagment.model.User;
import com.krunity.HostelManagment.repository.MfaRecoveryCodeRepository;
import com.krunity.HostelManagment.repository.MfaTotpSecretRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
public class MfaRecoveryCodeService {

    private final MfaRecoveryCodeRepository recoveryCodeRepository;
    private final MfaTotpSecretRepository totpSecretRepository;
    private final PasswordEncoder passwordEncoder;
    private final SecureRandom secureRandom = new SecureRandom();
    
    @Value("${app.mfa.recovery-codes.count:10}")
    private int recoveryCodeCount;
    
    private static final String ALPHANUMERIC = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final int MAX_RECOVERY_ATTEMPTS = 6;
    private static final Duration RECOVERY_LOCK_DURATION = Duration.ofMinutes(5);

    public MfaRecoveryCodeService(MfaRecoveryCodeRepository recoveryCodeRepository,
                                  MfaTotpSecretRepository totpSecretRepository,
                                  PasswordEncoder passwordEncoder) {
        this.recoveryCodeRepository = recoveryCodeRepository;
        this.totpSecretRepository = totpSecretRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Generate recovery codes for user
     */
    @Transactional
    public List<String> generateRecoveryCodes(User user) {
        log.info("Generating recovery codes for user: {}", user.getUsername());
        
        // Delete all existing codes
        recoveryCodeRepository.deleteByUserId(user.getUserId());
        
        // Generate new codes
        List<String> plainCodes = new ArrayList<>();
        for (int i = 0; i < recoveryCodeCount; i++) {
            String code = generateRecoveryCode();
            plainCodes.add(code);
            
            // Hash and save
            String codeHash = passwordEncoder.encode(code);
            MfaRecoveryCode recoveryCode = MfaRecoveryCode.builder()
                    .userId(user.getUserId())
                    .codeHash(codeHash)
                    .build();
            recoveryCodeRepository.save(recoveryCode);
        }
        
        // Update backup codes generated timestamp
        totpSecretRepository.findByUserId(user.getUserId()).ifPresent(secret -> {
            secret.setBackupCodesGeneratedAt(LocalDateTime.now());
            totpSecretRepository.save(secret);
        });
        
        log.info("Generated {} recovery codes for user: {}", recoveryCodeCount, user.getUsername());
        return plainCodes;
    }

    /**
     * Verify recovery code
     */
    @Transactional(noRollbackFor = MfaVerificationFailedException.class)
    public void verifyRecoveryCode(User user, String rawCode) {
        log.debug("Verifying recovery code for user: {}", user.getUsername());

        MfaTotpSecret secret = totpSecretRepository.findByUserId(user.getUserId())
                .orElseThrow(() -> new MfaVerificationFailedException("MFA is not configured for this account"));
        LocalDateTime now = LocalDateTime.now();
        if (secret.getRecoveryLockedUntil() != null && now.isBefore(secret.getRecoveryLockedUntil())) {
            long retryAfter = Math.max(1, Duration.between(now, secret.getRecoveryLockedUntil()).getSeconds());
            throw new MfaVerificationFailedException("Too many failed attempts. Please try again in " + retryAfter + " seconds.", retryAfter);
        }
        if (secret.getRecoveryLockedUntil() != null) {
            secret.setRecoveryLockedUntil(null);
            secret.setRecoveryFailedAttempts(0);
        }
        
        List<MfaRecoveryCode> unusedCodes = recoveryCodeRepository
                .findByUserIdAndUsedAtIsNull(user.getUserId());
        
        for (MfaRecoveryCode code : unusedCodes) {
            if (passwordEncoder.matches(rawCode, code.getCodeHash())) {
                // Mark as used
                code.setUsedAt(LocalDateTime.now());
                recoveryCodeRepository.save(code);
                secret.setRecoveryFailedAttempts(0);
                secret.setRecoveryLockedUntil(null);
                totpSecretRepository.save(secret);
                log.info("Recovery code verified and marked as used for user: {}", user.getUsername());
                return;
            }
        }
        
        log.warn("Invalid or already used recovery code for user: {}", user.getUsername());
        int attempts = secret.getRecoveryFailedAttempts() + 1;
        secret.setRecoveryFailedAttempts(attempts);
        if (attempts >= MAX_RECOVERY_ATTEMPTS) {
            secret.setRecoveryLockedUntil(now.plus(RECOVERY_LOCK_DURATION));
            throw new MfaVerificationFailedException("Too many failed attempts. Please try again in 300 seconds.", 300L);
        }
        int remaining = MAX_RECOVERY_ATTEMPTS - attempts;
        totpSecretRepository.save(secret);
        throw new MfaVerificationFailedException("Invalid recovery code. " + remaining
                + " attempt(s) remaining before a temporary lock.");
    }

    /**
     * Regenerate recovery codes (delete old, generate new)
     */
    @Transactional
    public List<String> regenerateRecoveryCodes(User user) {
        log.info("Regenerating recovery codes for user: {}", user.getUsername());
        recoveryCodeRepository.deleteByUserId(user.getUserId());
        return generateRecoveryCodes(user);
    }

    /**
     * Delete all recovery codes for user (used when disabling MFA)
     */
    @Transactional
    public void deleteRecoveryCodes(User user) {
        log.info("Deleting all recovery codes for user: {}", user.getUsername());
        recoveryCodeRepository.deleteByUserId(user.getUserId());
    }

    /**
     * Delete all recovery codes without regenerating (used when disabling MFA)
     */
    @Transactional
    public void deleteAllRecoveryCodes(User user) {
        log.info("Deleting all recovery codes for user: {}", user.getUsername());
        recoveryCodeRepository.deleteByUserId(user.getUserId());
    }

    /**
     * Check if user has recovery codes
     */
    public boolean hasRecoveryCodes(User user) {
        List<MfaRecoveryCode> codes = recoveryCodeRepository
                .findByUserIdAndUsedAtIsNull(user.getUserId());
        return !codes.isEmpty();
    }

    /**
     * Generate a single recovery code in format XXXX-XXXX-XXXX
     */
    private String generateRecoveryCode() {
        StringBuilder code = new StringBuilder();
        for (int segment = 0; segment < 3; segment++) {
            if (segment > 0) {
                code.append("-");
            }
            for (int i = 0; i < 4; i++) {
                int index = secureRandom.nextInt(ALPHANUMERIC.length());
                code.append(ALPHANUMERIC.charAt(index));
            }
        }
        return code.toString();
    }
}
