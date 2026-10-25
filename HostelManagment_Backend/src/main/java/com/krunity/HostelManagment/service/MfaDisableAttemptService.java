package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.exception.MfaVerificationFailedException;
import com.krunity.HostelManagment.model.MfaTotpSecret;
import com.krunity.HostelManagment.model.User;
import com.krunity.HostelManagment.repository.MfaTotpSecretRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;

@Service
public class MfaDisableAttemptService {

    private static final int MAX_ATTEMPTS = 6;
    private static final Duration LOCK_DURATION = Duration.ofMinutes(5);

    private final MfaTotpSecretRepository totpSecretRepository;

    public MfaDisableAttemptService(MfaTotpSecretRepository totpSecretRepository) {
        this.totpSecretRepository = totpSecretRepository;
    }

    @Transactional(noRollbackFor = MfaVerificationFailedException.class)
    public void ensureCanAttempt(User user) {
        MfaTotpSecret secret = getSecret(user);
        LocalDateTime now = LocalDateTime.now();
        if (secret.getDisableLockedUntil() != null && now.isBefore(secret.getDisableLockedUntil())) {
            throw lockedException(now, secret.getDisableLockedUntil());
        }
        if (secret.getDisableLockedUntil() != null) {
            secret.setDisableLockedUntil(null);
            secret.setDisableFailedAttempts(0);
        }
    }

    @Transactional(noRollbackFor = MfaVerificationFailedException.class)
    public MfaVerificationFailedException recordFailure(User user) {
        MfaTotpSecret secret = getSecret(user);
        LocalDateTime now = LocalDateTime.now();
        if (secret.getDisableLockedUntil() != null && now.isBefore(secret.getDisableLockedUntil())) {
            return lockedException(now, secret.getDisableLockedUntil());
        }

        int attempts = secret.getDisableFailedAttempts() + 1;
        secret.setDisableFailedAttempts(attempts);
        if (attempts >= MAX_ATTEMPTS) {
            secret.setDisableLockedUntil(now.plus(LOCK_DURATION));
            return new MfaVerificationFailedException("Too many incorrect attempts. Please try again in 300 seconds.", 300L);
        }

        totpSecretRepository.save(secret);
        int remaining = MAX_ATTEMPTS - attempts;
        return new MfaVerificationFailedException("Invalid password or verification code. " + remaining
                + " attempt(s) remaining before a temporary lock.");
    }

    @Transactional
    public void clearFailures(User user) {
        MfaTotpSecret secret = getSecret(user);
        secret.setDisableFailedAttempts(0);
        secret.setDisableLockedUntil(null);
        totpSecretRepository.save(secret);
    }

    private MfaTotpSecret getSecret(User user) {
        return totpSecretRepository.findByUserId(user.getUserId())
                .orElseThrow(() -> new MfaVerificationFailedException("MFA is not configured for this account"));
    }

    private MfaVerificationFailedException lockedException(LocalDateTime now, LocalDateTime lockedUntil) {
        long retryAfter = Math.max(1, Duration.between(now, lockedUntil).getSeconds());
        return new MfaVerificationFailedException(
                "Too many incorrect attempts. Please try again in " + retryAfter + " seconds.", retryAfter);
    }
}
