package com.krunity.HostelManagment.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.krunity.HostelManagment.dto.MfaEnrollTotpResponse;
import com.krunity.HostelManagment.exception.MfaVerificationFailedException;
import com.krunity.HostelManagment.model.MfaTotpSecret;
import com.krunity.HostelManagment.model.User;
import com.krunity.HostelManagment.repository.MfaTotpSecretRepository;
import com.krunity.HostelManagment.repository.UserRepository;
import dev.samstevens.totp.code.CodeVerifier;
import dev.samstevens.totp.code.DefaultCodeGenerator;
import dev.samstevens.totp.code.DefaultCodeVerifier;
import dev.samstevens.totp.qr.QrData;
import dev.samstevens.totp.secret.DefaultSecretGenerator;
import dev.samstevens.totp.secret.SecretGenerator;
import dev.samstevens.totp.time.SystemTimeProvider;
import dev.samstevens.totp.time.TimeProvider;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;

@Slf4j
@Service
public class MfaTotpService {

    private static final int MAX_ENROLLMENT_ATTEMPTS = 5;
    private static final Duration ENROLLMENT_LOCK_DURATION = Duration.ofMinutes(5);
    // Permit five failed submissions; the sixth failure starts the temporary lock.
    private static final int MAX_VERIFICATION_ATTEMPTS = 6;
    private static final Duration VERIFICATION_LOCK_DURATION = Duration.ofMinutes(5);

    private final MfaTotpSecretRepository totpSecretRepository;
    private final UserRepository userRepository;
    private final MfaEncryptionService encryptionService;
    private final SecretGenerator secretGenerator;
    private final CodeVerifier codeVerifier;
    
    @Value("${app.mfa.totp.issuer:GetKrunity Hostel Management}")
    private String totpIssuer;

    public MfaTotpService(MfaTotpSecretRepository totpSecretRepository,
                          UserRepository userRepository,
                          MfaEncryptionService encryptionService) {
        this.totpSecretRepository = totpSecretRepository;
        this.userRepository = userRepository;
        this.encryptionService = encryptionService;
        this.secretGenerator = new DefaultSecretGenerator();
        
        TimeProvider timeProvider = new SystemTimeProvider();
        DefaultCodeVerifier verifier = new DefaultCodeVerifier(new DefaultCodeGenerator(), timeProvider);
        verifier.setAllowedTimePeriodDiscrepancy(1); // Allow 30s clock skew
        this.codeVerifier = verifier;
    }

    /**
     * Generate TOTP enrollment data with QR code and manual entry key
     */
    @Transactional
    public MfaEnrollTotpResponse generateEnrollmentData(User user) {
        log.info("Generating TOTP enrollment data for user: {}", user.getUsername());
        
        // Generate new secret
        String secret = secretGenerator.generate();
        
        // Create QR code data URI
        QrData qrData = new QrData.Builder()
                .label(user.getUsername())
                .secret(secret)
                .issuer(totpIssuer)
                .algorithm(dev.samstevens.totp.code.HashingAlgorithm.SHA1)
                .digits(6)
                .period(30)
                .build();
        
        // Generate QR code image as Base64 data URL
        String qrCodeDataUrl = generateQrCodeImage(qrData.getUri());
        
        // Encrypt and save secret
        String encryptedSecret = encryptionService.encrypt(secret);
        MfaTotpSecret totpSecret = totpSecretRepository.findByUserId(user.getUserId())
                .map(existing -> {
                    log.debug("Replacing pending TOTP secret for user: {}", user.getUsername());
                    existing.setEncryptedSecret(encryptedSecret);
                    existing.setBackupCodesGeneratedAt(null);
                    existing.setEnrollmentFailedAttempts(0);
                    existing.setEnrollmentLockedUntil(null);
                    return existing;
                })
                .orElseGet(() -> MfaTotpSecret.builder()
                        .userId(user.getUserId())
                        .encryptedSecret(encryptedSecret)
                        .build());
        totpSecretRepository.save(totpSecret);
        
        log.info("TOTP secret generated and saved for user: {}", user.getUsername());
        
        return MfaEnrollTotpResponse.builder()
                .qrCodeDataUrl(qrCodeDataUrl)
                .manualEntryKey(secret) // Shown once during enrollment
                .build();
    }

    /**
     * Verify TOTP code and enable MFA for the user
     */
    @Transactional(noRollbackFor = MfaVerificationFailedException.class)
    public void verifyAndEnroll(User user, String totpCode) {
        log.info("Verifying TOTP code for enrollment: {}", user.getUsername());
        
        MfaTotpSecret totpSecret = totpSecretRepository.findByUserIdForUpdate(user.getUserId())
                .orElseThrow(() -> new MfaVerificationFailedException("No TOTP secret found. Please restart enrollment."));

        LocalDateTime now = LocalDateTime.now();
        if (totpSecret.getEnrollmentLockedUntil() != null && now.isBefore(totpSecret.getEnrollmentLockedUntil())) {
            long retryAfterSeconds = Math.max(1, Duration.between(now, totpSecret.getEnrollmentLockedUntil()).getSeconds());
            throw new MfaVerificationFailedException(
                    "Too many incorrect codes. Please wait for the verification lock to end.",
                    retryAfterSeconds);
        }
        if (totpSecret.getEnrollmentLockedUntil() != null) {
            totpSecret.setEnrollmentLockedUntil(null);
            totpSecret.setEnrollmentFailedAttempts(0);
        }
        
        String secret = encryptionService.decrypt(totpSecret.getEncryptedSecret());
        
        if (!codeVerifier.isValidCode(secret, totpCode)) {
            int failedAttempts = totpSecret.getEnrollmentFailedAttempts() + 1;
            totpSecret.setEnrollmentFailedAttempts(failedAttempts);
            if (failedAttempts >= MAX_ENROLLMENT_ATTEMPTS) {
                totpSecret.setEnrollmentLockedUntil(now.plus(ENROLLMENT_LOCK_DURATION));
                totpSecretRepository.save(totpSecret);
                throw new MfaVerificationFailedException(
                        "Too many incorrect codes. Verification is paused for 5 minutes.",
                        ENROLLMENT_LOCK_DURATION.getSeconds());
            }
            totpSecretRepository.save(totpSecret);
            log.warn("Invalid TOTP code during enrollment for user: {}", user.getUsername());
            throw new MfaVerificationFailedException("Invalid verification code. Please check your authenticator app and try again. "
                    + (MAX_ENROLLMENT_ATTEMPTS - failedAttempts) + " attempt(s) remaining before a 5-minute pause.");
        }
        
        totpSecret.setEnrollmentFailedAttempts(0);
        totpSecret.setEnrollmentLockedUntil(null);
        // Enable MFA on user
        user.setMfaEnabled(true);
        user.setMfaMethod("TOTP");
        userRepository.save(user);
        
        log.info("TOTP MFA enabled for user: {}", user.getUsername());
    }

    /**
     * Verify TOTP code for login
     */
    @Transactional(noRollbackFor = MfaVerificationFailedException.class)
    public boolean verifyTotp(User user, String totpCode) {
        log.debug("Verifying TOTP code for login: {}", user.getUsername());
        
        MfaTotpSecret totpSecret = totpSecretRepository.findByUserId(user.getUserId())
                .orElseThrow(() -> new MfaVerificationFailedException("No TOTP secret found"));

        LocalDateTime now = LocalDateTime.now();
        if (totpSecret.getVerificationLockedUntil() != null && now.isBefore(totpSecret.getVerificationLockedUntil())) {
            long retryAfter = Math.max(1, Duration.between(now, totpSecret.getVerificationLockedUntil()).getSeconds());
            throw new MfaVerificationFailedException("Too many incorrect attempts. Please try again in " + retryAfter + " seconds.", retryAfter);
        }
        if (totpSecret.getVerificationLockedUntil() != null) {
            totpSecret.setVerificationLockedUntil(null);
            totpSecret.setVerificationFailedAttempts(0);
        }
        
        String secret = encryptionService.decrypt(totpSecret.getEncryptedSecret());
        
        boolean valid = codeVerifier.isValidCode(secret, totpCode);
        
        if (valid) {
            totpSecret.setVerificationFailedAttempts(0);
            totpSecret.setVerificationLockedUntil(null);
            log.info("TOTP verification successful for user: {}", user.getUsername());
        } else {
            int attempts = totpSecret.getVerificationFailedAttempts() + 1;
            totpSecret.setVerificationFailedAttempts(attempts);
            if (attempts >= MAX_VERIFICATION_ATTEMPTS) {
                totpSecret.setVerificationLockedUntil(now.plus(VERIFICATION_LOCK_DURATION));
                throw new MfaVerificationFailedException("Too many incorrect attempts. Please try again in 300 seconds.", 300L);
            }
            log.warn("TOTP verification failed for user: {}", user.getUsername());
            throw new MfaVerificationFailedException("Invalid 6-digit code. Please check your authenticator app and try again. "
                    + (MAX_VERIFICATION_ATTEMPTS - attempts) + " attempt(s) remaining before a 5-minute pause.");
        }
        
        return valid;
    }

    /**
     * Disable TOTP MFA for user
     */
    @Transactional
    public void disableMfaTotp(User user) {
        log.info("Disabling TOTP MFA for user: {}", user.getUsername());
        
        totpSecretRepository.deleteByUserId(user.getUserId());
        
        user.setMfaEnabled(false);
        user.setMfaMethod(null);
        userRepository.save(user);
        
        log.info("TOTP MFA disabled for user: {}", user.getUsername());
    }

    /**
     * Generate QR code image as Base64 data URL
     */
    private String generateQrCodeImage(String uri) {
        try {
            QRCodeWriter writer = new QRCodeWriter();
            BitMatrix matrix = writer.encode(uri, BarcodeFormat.QR_CODE, 300, 300);
            
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", baos);
            byte[] pngBytes = baos.toByteArray();
            
            return "data:image/png;base64," + Base64.getEncoder().encodeToString(pngBytes);
        } catch (Exception e) {
            log.error("Failed to generate QR code", e);
            throw new RuntimeException("Failed to generate QR code", e);
        }
    }
}
