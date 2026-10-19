# MFA Implementation Plan
## GetKrunity Hostel Management SaaS - Production-Ready Multi-Factor Authentication

**Created:** 2026  
**Workspace:** `d:\Last Project`  
**Backend:** `d:\Last Project\HostelManagment_Backend`  
**Frontend:** `d:\Last Project\HostelManagement_Frontend`  

---

## Architecture Summary

This plan implements a two-stage authentication flow:
1. **Stage 1:** User submits username/password → backend validates credentials
2. **Stage 2 (if MFA enabled):** Backend issues a short-lived MFA challenge token (5 min expiry, `mfa_pending=true` claim) → user submits TOTP/SMS OTP/recovery code → backend verifies and issues normal JWT token

**Key Design Decisions:**
- **TOTP Library:** `dev.samstevens.totp:totp:1.7.1` (MIT licensed, Java 17 compatible, RFC 6238 compliant)
- **Email OTP → SMS OTP:** User entity has NO email field, only `phoneNumber`. "Email OTP" requirement is satisfied via SMS delivery using existing Twilio/NotificationService infrastructure.
- **Challenge Token Enforcement:** JwtFilter checks `mfa_pending` claim; if true, only `/api/mfa/**` endpoints are accessible. All other protected APIs return 403 with `{"mfaRequired": true}`.
- **Secret Encryption:** Reuse existing `EncryptionService` (AES-256-GCM) for TOTP secret encryption at rest.
- **OTP Pattern:** Follow `CashPaymentOtpService` pattern: SecureRandom generation, BCrypt hashing, expiry timestamp, attempt tracking.
- **Recovery Codes:** 10 single-use codes in `XXXX-XXXX-XXXX` format, BCrypt hashed, marked as used after verification.
- **Database Schema:** Flyway migration `V1_9__add_mfa_support.sql` alters `users` table (add `mfa_enabled`, `mfa_method` columns) and creates 3 new tables (`mfa_totp_secrets`, `mfa_recovery_codes`, `mfa_sms_otp_challenges`). New JPA entities auto-created by Hibernate `ddl-auto=update`.
- **No Refresh Tokens:** Existing JWT is stateless with no refresh mechanism. MFA cannot be bypassed via refresh.
- **Role Precedence:** MFA verification comes BEFORE subscription checks for OWNER role.

---

## Implementation Plan

### PHASE 1: Backend Infrastructure (FEAT-001)

- [ ] **1.1 Add TOTP Dependency**
  - **Files:** `HostelManagment_Backend/pom.xml`
  - **What:** Add `dev.samstevens.totp:totp:1.7.1` dependency in `<dependencies>` section after Twilio dependency
  - **Verify:** Run `mvn dependency:tree | grep totp` → dependency present. Run `mvn clean install` → build succeeds.

- [ ] **1.2 Create Flyway Migration for MFA Schema**
  - **Files:** `HostelManagment_Backend/src/main/resources/db/migration/V1_9__add_mfa_support.sql` (create new file)
  - **What:** SQL migration script:
    ```sql
    -- V1_9__add_mfa_support.sql
    
    -- Add MFA columns to users table
    ALTER TABLE users 
    ADD COLUMN mfa_enabled BOOLEAN DEFAULT FALSE,
    ADD COLUMN mfa_method VARCHAR(20);
    
    -- TOTP secrets table (encrypted at rest)
    CREATE TABLE mfa_totp_secrets (
        id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
        user_id UUID NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
        encrypted_secret TEXT NOT NULL,
        backup_codes_generated_at TIMESTAMP,
        created_at TIMESTAMP NOT NULL DEFAULT NOW()
    );
    
    -- Recovery codes table (hashed, single-use)
    CREATE TABLE mfa_recovery_codes (
        id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
        user_id UUID NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
        code_hash VARCHAR(255) NOT NULL,
        used_at TIMESTAMP,
        created_at TIMESTAMP NOT NULL DEFAULT NOW()
    );
    
    -- SMS OTP challenges table (time-limited, attempt-limited)
    CREATE TABLE mfa_sms_otp_challenges (
        id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
        user_id UUID NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
        otp_hash VARCHAR(255) NOT NULL,
        phone_number VARCHAR(15) NOT NULL,
        expiry_time TIMESTAMP NOT NULL,
        attempts INT DEFAULT 0,
        created_at TIMESTAMP NOT NULL DEFAULT NOW()
    );
    
    -- Indexes for performance
    CREATE INDEX idx_mfa_totp_secrets_user_id ON mfa_totp_secrets(user_id);
    CREATE INDEX idx_mfa_recovery_codes_user_id ON mfa_recovery_codes(user_id);
    CREATE INDEX idx_mfa_sms_otp_challenges_user_id ON mfa_sms_otp_challenges(user_id);
    ```
  - **Verify:** Start application (`mvn spring-boot:run`) → Flyway runs migration V1_9. Query PostgreSQL: `SELECT * FROM mfa_totp_secrets;` → table exists. `\d users` → columns `mfa_enabled`, `mfa_method` present.

- [ ] **1.3 Create MFA Entity Classes**
  - **Files:** 
    - `HostelManagment_Backend/src/main/java/com/krunity/HostelManagment/model/MfaTotpSecret.java` (create)
    - `HostelManagment_Backend/src/main/java/com/krunity/HostelManagment/model/MfaRecoveryCode.java` (create)
    - `HostelManagment_Backend/src/main/java/com/krunity/HostelManagment/model/MfaSmsOtpChallenge.java` (create)
  - **What:** Create JPA entities following existing pattern (User.java):
    - `MfaTotpSecret`: fields `id` (UUID), `userId` (UUID), `encryptedSecret` (String), `backupCodesGeneratedAt` (LocalDateTime), `createdAt` (LocalDateTime with @CreationTimestamp)
    - `MfaRecoveryCode`: fields `id` (UUID), `userId` (UUID), `codeHash` (String), `usedAt` (LocalDateTime nullable), `createdAt` (LocalDateTime)
    - `MfaSmsOtpChallenge`: fields `id` (UUID), `userId` (UUID), `otpHash` (String), `phoneNumber` (String), `expiryTime` (Instant), `attempts` (Integer default 0), `createdAt` (LocalDateTime)
    - Use `@Entity`, `@Table(name="...")`, `@Id @GeneratedValue(strategy = GenerationType.UUID)`, Lombok `@Getter/@Setter/@NoArgsConstructor/@AllArgsConstructor/@Builder`
  - **Verify:** Run `mvn compile` → classes compile. Start app → Hibernate validates schema against entities, no errors.

- [ ] **1.4 Create MFA Repositories**
  - **Files:**
    - `HostelManagment_Backend/src/main/java/com/krunity/HostelManagment/repository/MfaTotpSecretRepository.java` (create)
    - `HostelManagment_Backend/src/main/java/com/krunity/HostelManagment/repository/MfaRecoveryCodeRepository.java` (create)
    - `HostelManagment_Backend/src/main/java/com/krunity/HostelManagment/repository/MfaSmsOtpChallengeRepository.java` (create)
  - **What:** Spring Data JPA repositories:
    - `MfaTotpSecretRepository extends JpaRepository<MfaTotpSecret, UUID>`: method `Optional<MfaTotpSecret> findByUserId(UUID userId);`
    - `MfaRecoveryCodeRepository extends JpaRepository<MfaRecoveryCode, UUID>`: methods `List<MfaRecoveryCode> findByUserIdAndUsedAtIsNull(UUID userId);`, `void deleteByUserId(UUID userId);`
    - `MfaSmsOtpChallengeRepository extends JpaRepository<MfaSmsOtpChallenge, UUID>`: methods `List<MfaSmsOtpChallenge> findByUserIdAndExpiryTimeAfterOrderByCreatedAtDesc(UUID userId, Instant now);`, `void deleteByExpiryTimeBefore(Instant cutoff);`
  - **Verify:** Run `mvn compile` → interfaces compile. Start app → Spring creates repository beans, app context loads.

- [ ] **1.5 Update User Entity with MFA Fields**
  - **Files:** `HostelManagment_Backend/src/main/java/com/krunity/HostelManagment/model/User.java` (modify)
  - **What:** Add fields:
    ```java
    @Column(name = "mfa_enabled", columnDefinition = "BOOLEAN DEFAULT FALSE")
    private Boolean mfaEnabled;
    
    @Column(name = "mfa_method", length = 20)
    private String mfaMethod;  // "TOTP" or "SMS"
    ```
  - **Verify:** Run `mvn compile` → User class compiles. Start app → Hibernate maps fields to existing columns (added by Flyway), no schema mismatch errors.

- [ ] **1.6 Add MFA Configuration to application.yml**
  - **Files:** `HostelManagment_Backend/src/main/resources/application.yml` (modify)
  - **What:** Add config section under `app:` namespace:
    ```yaml
    app:
      mfa:
        totp:
          issuer: GetKrunity
          encryption-key: ${MFA_TOTP_ENCRYPTION_KEY:}
        sms:
          otp-length: 6
          expiry-minutes: 5
          max-attempts: 3
        recovery-codes:
          count: 10
          format: "XXXX-XXXX-XXXX"
        challenge-token:
          expiry-ms: 300000  # 5 minutes
    ```
  - **Verify:** Start app → config properties load. Access `@Value("${app.mfa.totp.issuer}")` in a test service → value is "GetKrunity".

- [ ] **1.7 Extend JwtUtils with Challenge Token Support**
  - **Files:** `HostelManagment_Backend/src/main/java/com/krunity/HostelManagment/security/JwtUtils.java` (modify)
  - **What:** Add methods:
    ```java
    @Value("${app.mfa.challenge-token.expiry-ms}")
    private long mfaChallengeExpiryMs;
    
    public String generateMfaChallengeToken(String subject) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + mfaChallengeExpiryMs);
        return Jwts.builder()
                .setSubject(subject)
                .setIssuedAt(now)
                .setExpiration(expiry)
                .claim("mfa_pending", true)  // Mark as challenge token
                .signWith(getSigningKey())
                .compact();
    }
    
    public Boolean getMfaPendingClaim(String token) {
        try {
            Claims claims = Jwts.parserBuilder()
                    .setSigningKey(getSigningKey())
                    .build()
                    .parseClaimsJws(token)
                    .getBody();
            return Boolean.TRUE.equals(claims.get("mfa_pending", Boolean.class));
        } catch (JwtException ex) {
            return false;
        }
    }
    ```
  - **Verify:** Unit test `JwtUtilsTest.testGenerateMfaChallengeToken()` → token contains `mfa_pending=true` claim, expires in ~5 minutes. Run `mvn test -Dtest=JwtUtilsTest`.

- [ ] **1.8 Modify JwtFilter to Enforce MFA Challenge Token Restrictions**
  - **Files:** `HostelManagment_Backend/src/main/java/com/krunity/HostelManagment/security/JwtFilter.java` (modify)
  - **What:** In `doFilterInternal()`, after `if (jwtUtil.validateToken(token))` block and before setting `SecurityContextHolder`, add:
    ```java
    Boolean isMfaPending = jwtUtil.getMfaPendingClaim(token);
    if (Boolean.TRUE.equals(isMfaPending)) {
        // Challenge token can only access MFA endpoints
        if (!requestURI.startsWith("/api/mfa/")) {
            log.warn("MFA challenge token attempted to access non-MFA endpoint: {}", requestURI);
            res.setStatus(HttpServletResponse.SC_FORBIDDEN);
            res.setContentType("application/json");
            res.getWriter().write("{\"message\":\"MFA verification required\",\"mfaRequired\":true}");
            return;  // Do not call chain.doFilter()
        }
        // Allow access to /api/mfa/** with challenge token
        log.debug("MFA challenge token accessing MFA endpoint: {}", requestURI);
    }
    // Continue with existing authentication setup
    ```
  - **Dependencies:** Add `import jakarta.servlet.http.HttpServletResponse;` at top
  - **Verify:** Integration test `JwtFilterTest.testMfaPendingTokenBlocksNonMfaEndpoints()` → request to `/admin/dashboard` with challenge token returns 403. `testMfaPendingTokenAllowsMfaEndpoints()` → request to `/api/mfa/status` with challenge token sets SecurityContext. Run `mvn test -Dtest=JwtFilterTest`.

- [ ] **1.9 Update SecurityConfig to Permit MFA Endpoints**
  - **Files:** `HostelManagment_Backend/src/main/java/com/krunity/HostelManagment/security/SecurityConfig.java` (modify)
  - **What:** In `filterChain()` method, add `.requestMatchers("/api/mfa/**").permitAll()` after `/api/password-reset/**` and before `/admin/**` matcher:
    ```java
    .requestMatchers("/api/password-reset/**").permitAll()
    .requestMatchers("/api/mfa/**").permitAll()  // NEW LINE
    .requestMatchers("/api/cash-payment-otp/**").permitAll()
    ```
  - **Verify:** Start app → SecurityConfig loads. Manual test: `curl -X GET http://localhost:8080/api/mfa/status` (no token) → 403 from JwtFilter logic (challenge token required, not Spring Security permitAll bypass). With challenge token: `curl -H "Authorization: Bearer <challenge_token>" http://localhost:8080/api/mfa/status` → 200 or appropriate response (endpoint exists).

---

### PHASE 2: Backend Services & APIs (FEAT-002)

- [ ] **2.1 Create MFA Exception Classes**
  - **Files:**
    - `HostelManagment_Backend/src/main/java/com/krunity/HostelManagment/exception/MfaRequiredException.java` (create)
    - `HostelManagment_Backend/src/main/java/com/krunity/HostelManagment/exception/MfaVerificationFailedException.java` (create)
    - `HostelManagment_Backend/src/main/java/com/krunity/HostelManagment/exception/MfaNotEnabledException.java` (create)
  - **What:** Create custom exception classes extending `RuntimeException`:
    ```java
    public class MfaRequiredException extends RuntimeException {
        public MfaRequiredException(String message) { super(message); }
    }
    // Similar for MfaVerificationFailedException, MfaNotEnabledException
    ```
  - **Verify:** Run `mvn compile` → classes compile.

- [ ] **2.2 Update GlobalExceptionHandler for MFA Exceptions**
  - **Files:** `HostelManagment_Backend/src/main/java/com/krunity/HostelManagment/exception/GlobalExceptionHandler.java` (modify)
  - **What:** Add exception handlers:
    ```java
    @ExceptionHandler(MfaRequiredException.class)
    public ResponseEntity<Map<String, Object>> handleMfaRequired(MfaRequiredException ex) {
        Map<String, Object> body = new HashMap<>();
        body.put("message", ex.getMessage());
        body.put("mfaRequired", true);
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(body);
    }
    
    @ExceptionHandler(MfaVerificationFailedException.class)
    public ResponseEntity<Map<String, String>> handleMfaVerificationFailed(MfaVerificationFailedException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", ex.getMessage()));
    }
    
    @ExceptionHandler(MfaNotEnabledException.class)
    public ResponseEntity<Map<String, String>> handleMfaNotEnabled(MfaNotEnabledException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", ex.getMessage()));
    }
    ```
  - **Verify:** Unit test `GlobalExceptionHandlerTest` → exceptions return correct HTTP status and JSON. Run `mvn test -Dtest=GlobalExceptionHandlerTest`.

- [ ] **2.3 Create MFA DTOs**
  - **Files:** Create in `HostelManagment_Backend/src/main/java/com/krunity/HostelManagment/dto/`:
    - `MfaStatusResponse.java`: fields `Boolean mfaEnabled`, `String mfaMethod`
    - `MfaEnrollmentResponse.java`: fields `String qrCodeUri`, `String manualEntryKey`
    - `MfaVerifyTotpRequest.java`: field `@NotBlank String totpCode`
    - `MfaVerifyRequest.java`: fields `String totpCode`, `String recoveryCode` (at least one required, custom validation or controller check)
    - `MfaDisableRequest.java`: fields `@NotBlank String password`, `String totpCode`, `String recoveryCode`
    - `MfaRecoveryCodesResponse.java`: fields `List<String> recoveryCodes`, `String message`
  - **What:** Use Lombok `@Data/@Builder/@NoArgsConstructor/@AllArgsConstructor`, Jakarta validation annotations (`@NotBlank` from `jakarta.validation.constraints.*`)
  - **Verify:** Run `mvn compile` → DTOs compile. Jackson serialization test → JSON output correct.

- [ ] **2.4 Update LoginResponse DTO**
  - **Files:** `HostelManagment_Backend/src/main/java/com/krunity/HostelManagment/dto/LoginResponse.java` (modify)
  - **What:** Add field `Boolean mfaRequired` to existing DTO:
    ```java
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public class LoginResponse {
        private String token;
        private String subscriptionStatus;
        private Boolean paymentRequired;
        private Boolean mfaRequired;  // NEW FIELD
    }
    ```
  - **Verify:** Run `mvn compile` → compiles. Existing login tests still pass (field is nullable, existing tests don't check it).

- [ ] **2.5 Implement MfaTotpService**
  - **Files:** `HostelManagment_Backend/src/main/java/com/krunity/HostelManagment/service/MfaTotpService.java` (create)
  - **What:** Service class with constructor injection: `EncryptionService`, `MfaTotpSecretRepository`, `MfaRecoveryCodeRepository`, `UserRepository`, `PasswordEncoder`, `@Value("${app.mfa.totp.issuer}")`, `@Value("${app.mfa.recovery-codes.count}")`. Methods:
    - `generateEnrollmentData(UUID userId)`: Generate TOTP secret using `dev.samstevens.totp` library (SHA1, 6 digits, 30s period), encrypt with `EncryptionService.encrypt()`, save to `mfa_totp_secrets`, return `MfaEnrollmentResponse` with `qrCodeUri` (otpauth://totp/GetKrunity:{username}?secret={secret}&issuer=GetKrunity) and `manualEntryKey` (formatted secret with spaces). Do NOT return encrypted secret.
    - `verifyAndEnableMfa(UUID userId, String totpCode)`: Fetch secret, decrypt, verify code using TOTP library with 1-period discrepancy window, if valid: set `user.mfaEnabled=true`, `user.mfaMethod="TOTP"`, generate 10 recovery codes (format XXXX-XXXX-XXXX, 12 alphanumeric uppercase chars, BCrypt hash), save to `mfa_recovery_codes`, set `backupCodesGeneratedAt=now()`, return `MfaRecoveryCodesResponse`. If invalid: throw `MfaVerificationFailedException`.
    - `verifyTotp(UUID userId, String totpCode)`: Decrypt secret, verify code, return boolean.
    - `disableMfa(UUID userId, String password, String totpCode, String recoveryCode)`: Verify password with `passwordEncoder.matches()`, verify totpCode OR recoveryCode, if valid: set `user.mfaEnabled=false`, `user.mfaMethod=null`, delete all `mfa_totp_secrets` and `mfa_recovery_codes` for userId. Throw exception if verification fails.
  - **Dependencies:** Import `dev.samstevens.totp.*` classes: `CodeGenerator`, `DefaultCodeGenerator`, `DefaultCodeVerifier`, `SecretGenerator`, `TimeProvider`, `SystemTimeProvider`
  - **Verify:** Unit test `MfaTotpServiceTest` → all methods work, TOTP verification succeeds with valid codes, fails with invalid. Run `mvn test -Dtest=MfaTotpServiceTest`.

- [ ] **2.6 Implement MfaSmsOtpService**
  - **Files:** `HostelManagment_Backend/src/main/java/com/krunity/HostelManagment/service/MfaSmsOtpService.java` (create)
  - **What:** Service class with constructor injection: `MfaSmsOtpChallengeRepository`, `NotificationService`, `PasswordEncoder`, `UserRepository`, `@Value` properties for otp-length, expiry-minutes, max-attempts. Methods:
    - `generateAndSendSmsOtp(UUID userId)`: Generate 6-digit numeric OTP using `SecureRandom` (NO hardcoded dev bypass per security requirement), BCrypt hash with `passwordEncoder.encode(otp)`, save to `mfa_sms_otp_challenges` with `expiryTime = Instant.now().plus(expiryMinutes, ChronoUnit.MINUTES)`, `attempts=0`, call `notificationService.sendSms(user.getPhoneNumber(), "Your GetKrunity MFA code: " + otp)`, return masked phone confirmation string "OTP sent to ******{last4digits}".
    - `verifySmsOtp(UUID userId, String otp)`: Find latest non-expired challenge for userId (`findByUserIdAndExpiryTimeAfterOrderByCreatedAtDesc`), increment `attempts`, check `attempts <= maxAttempts`, verify with `passwordEncoder.matches(otp, challenge.otpHash)`, if valid: delete challenge, return true. If invalid/expired/max attempts: throw `MfaVerificationFailedException("Invalid or expired OTP")`. Replay prevention: delete challenge after successful use.
  - **Pattern:** Follow `CashPaymentOtpService.java` closely (already uses BCrypt + SecureRandom + expiry).
  - **Verify:** Unit test `MfaSmsOtpServiceTest` → OTP generation, verification, expiry, max attempts all work. Mock `NotificationService.sendSms()`. Run `mvn test -Dtest=MfaSmsOtpServiceTest`.

- [ ] **2.7 Implement MfaRecoveryCodeService**
  - **Files:** `HostelManagment_Backend/src/main/java/com/krunity/HostelManagment/service/MfaRecoveryCodeService.java` (create)
  - **What:** Service class with constructor injection: `MfaRecoveryCodeRepository`, `PasswordEncoder`, `@Value("${app.mfa.recovery-codes.count}")`. Methods:
    - `generateRecoveryCodes(UUID userId)`: Generate N codes (default 10), each 12 chars alphanumeric uppercase, format as XXXX-XXXX-XXXX, BCrypt hash each, save to `mfa_recovery_codes` with `usedAt=null`, return plaintext list.
    - `verifyRecoveryCode(UUID userId, String code)`: Fetch unused codes (`findByUserIdAndUsedAtIsNull`), try `passwordEncoder.matches(code, codeHash)` on each, if match: set `usedAt=Instant.now()`, save, return true. Else return false. Single-use enforcement: `usedAt` is set after first use.
    - `regenerateRecoveryCodes(UUID userId)`: Delete all existing codes (`deleteByUserId`), call `generateRecoveryCodes()`.
  - **Code generation logic:** Use `SecureRandom` to generate alphanumeric string: `ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789`, pick 12 chars, format as `substring(0,4) + "-" + substring(4,8) + "-" + substring(8,12)`.
  - **Verify:** Unit test `MfaRecoveryCodeServiceTest` → code format correct, BCrypt verification works, used codes cannot be reused. Run `mvn test -Dtest=MfaRecoveryCodeServiceTest`.

- [ ] **2.8 Create MfaController**
  - **Files:** `HostelManagment_Backend/src/main/java/com/krunity/HostelManagment/controller/MfaController.java` (create)
  - **What:** `@RestController`, `@RequestMapping("/api/mfa")`, constructor injects `MfaTotpService`, `MfaSmsOtpService`, `MfaRecoveryCodeService`, `UserService`, `JwtUtils`. Helper method `getUserIdFromAuth(Authentication auth)` calls `userService.getCurrentUserId(auth)`. Endpoints:
    - `GET /status`: Requires normal auth (not challenge token - JwtFilter will block challenge tokens to this endpoint if we enforce status check requires full auth). Read userId from SecurityContext, fetch User, return `MfaStatusResponse(user.getMfaEnabled(), user.getMfaMethod())`. **NOTE:** To allow status check with normal token only, we keep this endpoint at `/api/mfa/status` but document that challenge tokens are blocked by JwtFilter. Alternative: move to `/api/user/mfa-status` under authenticated `/api/**` path, but `/api/mfa/**` is cleaner. Decision: keep at `/api/mfa/status`, document that full auth required.
    - `POST /totp/enroll/start`: Normal auth required. Call `mfaTotpService.generateEnrollmentData(userId)`, return `MfaEnrollmentResponse` (QR URI + manual key, NO secret).
    - `POST /totp/enroll/confirm`: Normal auth, body `MfaVerifyTotpRequest`. Call `mfaTotpService.verifyAndEnableMfa(userId, totpCode)`, return `MfaRecoveryCodesResponse` with HTTP 200.
    - `POST /totp/disable`: Normal auth, body `MfaDisableRequest`. Validate password + (totpCode OR recoveryCode), call `mfaTotpService.disableMfa()`, return 204 No Content.
    - `POST /sms/send`: Challenge token auth. Call `mfaSmsOtpService.generateAndSendSmsOtp(userId)`, return `Map.of("message", "OTP sent to ******1234")`.
    - `POST /verify`: Challenge token auth, body `MfaVerifyRequest`. Verify totpCode (call `mfaTotpService.verifyTotp()`) OR recoveryCode (call `mfaRecoveryCodeService.verifyRecoveryCode()`). If valid: extract username from challenge token (`jwtUtils.getSubjectFromToken()`), issue normal token (`jwtUtils.generateToken(username)`), return `LoginResponse.builder().token(normalToken).mfaRequired(false).build()`. If invalid: throw `MfaVerificationFailedException`.
    - `POST /recovery-codes/regenerate`: Normal auth, body includes password for re-authentication. Verify password, call `mfaRecoveryCodeService.regenerateRecoveryCodes(userId)`, return `MfaRecoveryCodesResponse`.
  - **Auth logic:** JwtFilter sets `SecurityContextHolder` with User principal for both normal and challenge tokens (for `/api/mfa/**`). Controller methods extract userId from principal. Status endpoint must reject challenge tokens: add explicit check `if (jwtUtils.getMfaPendingClaim(extractTokenFromRequest(request))) throw new UnauthorizedException("Full authentication required");` OR rely on JwtFilter blocking (preferred).
  - **Decision:** Simplify - JwtFilter allows challenge tokens to `/api/mfa/**`. Controller methods for enrollment/disable check if user already has full auth (not challenge) by checking if request came with mfa_pending claim. For `POST /verify` and `POST /sms/send`, challenge token is expected. For others (status, enroll, disable, regenerate), full auth required. Implement check in controller or create separate endpoint paths. **Final decision:** Split endpoints by auth requirement:
    - `/api/mfa/status`, `/api/mfa/totp/enroll/**`, `/api/mfa/totp/disable`, `/api/mfa/recovery-codes/regenerate` → full auth required (check mfa_pending=false)
    - `/api/mfa/verify`, `/api/mfa/sms/send` → challenge token required (check mfa_pending=true)
    - Implement helper method `requireFullAuth(HttpServletRequest request)` that checks token's mfa_pending claim and throws if true.
  - **Verify:** Unit test `MfaControllerTest` with MockMvc → all endpoints return correct responses. Integration test with real tokens. Run `mvn test -Dtest=MfaControllerTest`.

- [ ] **2.9 Modify UserService.loginUser() to Issue Challenge Tokens**
  - **Files:** `HostelManagment_Backend/src/main/java/com/krunity/HostelManagment/service/UserService.java` (modify)
  - **What:** In `loginUser()` method, after password + role + isActive validation, BEFORE subscription check, add:
    ```java
    // Check if user has MFA enabled
    if (Boolean.TRUE.equals(user.getMfaEnabled())) {
        String challengeToken = jwtUtils.generateMfaChallengeToken(user.getUsername());
        return LoginResponse.builder()
                .token(challengeToken)
                .subscriptionStatus(null)
                .paymentRequired(null)
                .mfaRequired(true)
                .build();
    }
    
    // Existing subscription check code for OWNER role...
    ```
  - **Rationale:** MFA verification takes precedence over subscription checks. User cannot access subscription recovery page until MFA is verified. After MFA verification (via `/api/mfa/verify`), the real token is issued, and THEN subscription check happens on first protected API call (via `SubscriptionAccessFilter`).
  - **Verify:** Integration test `UserServiceMfaIntegrationTest` → login with MFA-enabled user returns challenge token with `mfaRequired=true`. Login with MFA-disabled user returns normal token. Run `mvn test -Dtest=UserServiceMfaIntegrationTest`.

- [ ] **2.10 Update UserController.login() Return Type**
  - **Files:** `HostelManagment_Backend/src/main/java/com/krunity/HostelManagment/controller/UserController.java` (modify)
  - **What:** Change method signature from `ResponseEntity<LoginResponse>` to `ResponseEntity<?>` (or keep as `ResponseEntity<LoginResponse>` since both normal and challenge responses use same DTO now).
    ```java
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@RequestBody @Valid LoginRequest loginRequest) {
        LoginResponse response = userService.loginUser(loginRequest);
        return ResponseEntity.status(200).body(response);
    }
    ```
  - **Verify:** Run `mvn compile` → compiles. Existing login flow still works.

---

### PHASE 3: Backend Testing (FEAT-003)

- [ ] **3.1 Create JwtUtilsTest**
  - **Files:** `HostelManagment_Backend/src/test/java/com/krunity/HostelManagment/security/JwtUtilsTest.java` (create)
  - **What:** Unit tests using JUnit 5 + Mockito. Test cases:
    - `testGenerateMfaChallengeToken()`: Generate challenge token, parse claims, assert `mfa_pending=true`, assert expiry ~5 minutes from now
    - `testGetMfaPendingClaim()`: Generate challenge token, call `getMfaPendingClaim()`, assert returns true. Generate normal token, assert returns false.
    - `testNormalTokenDoesNotHaveMfaPendingClaim()`: Generate normal token, parse claims, assert `mfa_pending` is null/false
  - **Verify:** Run `mvn test -Dtest=JwtUtilsTest` → all tests pass.

- [ ] **3.2 Create JwtFilterTest**
  - **Files:** `HostelManagment_Backend/src/test/java/com/krunity/HostelManagment/security/JwtFilterTest.java` (create)
  - **What:** Unit tests using `@ExtendWith(MockitoExtension.class)`, mock `JwtUtils` and `UserRepository`. Create `MockHttpServletRequest`, `MockHttpServletResponse`, `MockFilterChain`. Test cases:
    - `testChallengeTokenBlocksNonMfaEndpoints()`: Set request URI `/admin/dashboard`, Authorization header with challenge token (mock `jwtUtils.validateToken()` → true, `getMfaPendingClaim()` → true), call `filter.doFilterInternal()`, assert response status 403, response body contains `"mfaRequired":true`, filter chain NOT called.
    - `testChallengeTokenAllowsMfaEndpoints()`: Request URI `/api/mfa/status`, challenge token, assert SecurityContext is set, filter chain IS called.
    - `testNormalTokenAllowsAllEndpoints()`: Request URI `/admin/dashboard`, normal token (mfa_pending=false), assert SecurityContext set, filter chain called.
  - **Verify:** Run `mvn test -Dtest=JwtFilterTest` → all tests pass.

- [ ] **3.3 Create MfaTotpServiceTest**
  - **Files:** `HostelManagment_Backend/src/test/java/com/krunity/HostelManagment/service/MfaTotpServiceTest.java` (create)
  - **What:** Unit tests, mock all dependencies. Test cases:
    - `testGenerateEnrollmentData()`: Call method, assert QR URI format `otpauth://totp/GetKrunity:username?secret=...&issuer=GetKrunity`, assert manual key is formatted secret, assert secret saved encrypted in DB.
    - `testVerifyAndEnableMfa()`: Mock valid TOTP code verification, call method, assert `user.mfaEnabled=true`, assert 10 recovery codes returned, assert codes are BCrypt hashed in DB.
    - `testVerifyAndEnableMfaInvalidCode()`: Mock invalid code, assert throws `MfaVerificationFailedException`.
    - `testVerifyTotp()`: Valid code → true, invalid code → false.
    - `testDisableMfa()`: Valid password + TOTP → MFA disabled, secrets deleted.
  - **Verify:** Run `mvn test -Dtest=MfaTotpServiceTest` → all tests pass.

- [ ] **3.4 Create MfaSmsOtpServiceTest**
  - **Files:** `HostelManagment_Backend/src/test/java/com/krunity/HostelManagment/service/MfaSmsOtpServiceTest.java` (create)
  - **What:** Mock `NotificationService.sendSms()`. Test cases:
    - `testGenerateAndSendSmsOtp()`: Assert OTP generated, hashed, saved with expiry, SMS sent.
    - `testVerifySmsOtp()`: Valid OTP → true, challenge deleted.
    - `testVerifySmsOtpExpired()`: Expired challenge → exception.
    - `testVerifySmsOtpMaxAttempts()`: 3 failed attempts → exception on 4th.
    - `testVerifySmsOtpReplayPrevention()`: Same OTP twice → second fails.
  - **Verify:** Run `mvn test -Dtest=MfaSmsOtpServiceTest` → all tests pass.

- [ ] **3.5 Create MfaRecoveryCodeServiceTest**
  - **Files:** `HostelManagment_Backend/src/test/java/com/krunity/HostelManagment/service/MfaRecoveryCodeServiceTest.java` (create)
  - **What:** Test cases:
    - `testGenerateRecoveryCodes()`: Assert 10 codes, format XXXX-XXXX-XXXX, BCrypt hashes stored.
    - `testVerifyRecoveryCode()`: Valid code → true, `usedAt` set.
    - `testVerifyUsedCode()`: Already-used code → false.
    - `testRegenerateRecoveryCodes()`: Old codes deleted, new codes created.
  - **Verify:** Run `mvn test -Dtest=MfaRecoveryCodeServiceTest` → all tests pass.

- [ ] **3.6 Create MfaControllerTest**
  - **Files:** `HostelManagment_Backend/src/test/java/com/krunity/HostelManagment/controller/MfaControllerTest.java` (create)
  - **What:** MockMvc, mock services. Test all endpoints with valid/invalid inputs, assert HTTP status and response bodies.
  - **Verify:** Run `mvn test -Dtest=MfaControllerTest` → all tests pass.

- [ ] **3.7 Create UserServiceMfaIntegrationTest**
  - **Files:** `HostelManagment_Backend/src/test/java/com/krunity/HostelManagment/service/UserServiceMfaIntegrationTest.java` (create)
  - **What:** `@SpringBootTest` with H2 DB. Test login flow with MFA enabled/disabled, challenge token properties, end-to-end enrollment flow.
  - **Verify:** Run `mvn test -Dtest=UserServiceMfaIntegrationTest` → all tests pass.

- [ ] **3.8 Create MfaSecurityIntegrationTest**
  - **Files:** `HostelManagment_Backend/src/test/java/com/krunity/HostelManagment/security/MfaSecurityIntegrationTest.java` (create)
  - **What:** `@SpringBootTest` + MockMvc. Test challenge token access restrictions, role-based auth after MFA, recovery code single-use across multiple attempts.
  - **Verify:** Run `mvn test -Dtest=MfaSecurityIntegrationTest` → all tests pass.

- [ ] **3.9 Update GlobalExceptionHandlerTest**
  - **Files:** `HostelManagment_Backend/src/test/java/com/krunity/HostelManagment/exception/GlobalExceptionHandlerTest.java` (create or modify)
  - **What:** Test new MFA exceptions return correct HTTP status and JSON.
  - **Verify:** Run `mvn test -Dtest=GlobalExceptionHandlerTest` → all tests pass.

- [ ] **3.10 Run Full Backend Test Suite**
  - **What:** Execute `mvn test` in backend directory
  - **Verify:** All tests pass, no failures. Test coverage for MFA modules >80%.

---

### PHASE 4: Frontend Integration (FEAT-004)

- [ ] **4.1 Extend authService.js with MFA API Functions**
  - **Files:** `HostelManagement_Frontend/src/services/authService.js` (modify)
  - **What:** Add functions:
    ```javascript
    export const getMfaStatus = () => apiClient.get('/api/mfa/status');
    export const startTotpEnrollment = () => apiClient.post('/api/mfa/totp/enroll/start');
    export const confirmTotpEnrollment = (totpCode) => apiClient.post('/api/mfa/totp/enroll/confirm', { totpCode });
    export const disableMfa = (password, totpCode, recoveryCode) => apiClient.post('/api/mfa/totp/disable', { password, totpCode, recoveryCode });
    export const sendSmsOtp = () => apiClient.post('/api/mfa/sms/send');
    export const verifyMfa = (totpCode, recoveryCode) => apiClient.post('/api/mfa/verify', { totpCode, recoveryCode });
    export const regenerateRecoveryCodes = (password) => apiClient.post('/api/mfa/recovery-codes/regenerate', { password });
    ```
  - **Verify:** Start frontend dev server (`npm run dev`), no import errors. Functions callable from components.

- [ ] **4.2 Create MfaVerify.jsx Page**
  - **Files:** `HostelManagement_Frontend/src/pages/Auth/MfaVerify.jsx` (create)
  - **What:** React component:
    - On mount: read `mfaChallengeToken` from `sessionStorage`. If missing, redirect to `/login`.
    - UI: `AuthLayout` wrapper, title "Two-Factor Authentication", tabs for "Authenticator App" and "Recovery Code".
    - Authenticator tab: 6-digit input (use `FormInput` or custom masked input), "Verify" button, loading state, error display.
    - Recovery tab: input for recovery code (format XXXX-XXXX-XXXX), "Use Recovery Code" button.
    - (Optional) SMS tab: if `mfaMethod=SMS` in sessionStorage, show SMS OTP tab with 6-digit input, "Resend Code" button with 60s countdown.
    - On verify success: call `authService.verifyMfa(totpCode, recoveryCode)`, receive real token, store in `localStorage.setItem('authToken', response.token)`, remove `mfaChallengeToken` from sessionStorage, read `userRole` from localStorage, navigate to role dashboard (`/admin/dashboard`, `/owner/dashboard`, `/tenant-portal/dashboard`).
    - On error: display error message below input.
    - Styling: Tailwind CSS consistent with `Login.jsx` (check Login for class names like `bg-white`, `shadow-md`, `rounded-lg`, `p-6`, `space-y-4`, button classes `bg-blue-600 hover:bg-blue-700 text-white`).
  - **Verify:** Manual test: login with MFA-enabled user, redirected to `/mfa-verify`, enter TOTP code, successfully navigates to dashboard. Token in localStorage is real token (not challenge token).

- [ ] **4.3 Create MfaSecurity.jsx Settings Page**
  - **Files:** `HostelManagement_Frontend/src/pages/Settings/MfaSecurity.jsx` (create, or add to existing settings page)
  - **What:** React component:
    - On mount: call `authService.getMfaStatus()`, display MFA status.
    - If disabled: "Enable MFA" button → opens `MfaEnrollmentModal`.
    - If enabled: display current method (TOTP/SMS), "Disable MFA" button → opens modal requiring password + TOTP/recovery code, calls `authService.disableMfa()`. "Regenerate Recovery Codes" button → modal requiring password, calls `authService.regenerateRecoveryCodes()`, displays new codes via `MfaRecoveryCodesDisplay`.
    - Use existing UI patterns: `Button`, `Alert`, modal backdrop + centered card.
  - **Verify:** Manual test: enable MFA, see status updated, disable MFA, see status updated. Regenerate codes, old codes invalid.

- [ ] **4.4 Create MfaEnrollmentModal.jsx Component**
  - **Files:** `HostelManagement_Frontend/src/components/MfaEnrollmentModal.jsx` (create)
  - **What:** Modal component with props `isOpen`, `onClose`, `onSuccess`. Steps:
    - Step 1: Call `authService.startTotpEnrollment()`, receive `{qrCodeUri, manualEntryKey}`.
    - Step 2: Display QR code using `QRCodeSVG` from `qrcode.react` library (already in package.json: `"qrcode.react": "^3.1.0"`): `<QRCodeSVG value={qrCodeUri} size={200} />`. Show manual key below with "Copy" button.
    - Step 3: Input for 6-digit TOTP code, "Verify & Enable" button.
    - Step 4: Call `authService.confirmTotpEnrollment(code)`, receive `{recoveryCodes, message}`.
    - Step 5: Show `MfaRecoveryCodesDisplay` with codes, "Done" button closes modal and calls `onSuccess()`.
    - Error handling: display errors at each step, allow retry.
    - Styling: modal overlay (`fixed inset-0 bg-gray-900 bg-opacity-50 flex items-center justify-center z-50`), modal card (`bg-white rounded-lg shadow-xl max-w-md w-full p-6`).
  - **Verify:** Manual test: open modal, scan QR with Google Authenticator, verify code, see recovery codes, close modal.

- [ ] **4.5 Create MfaRecoveryCodesDisplay.jsx Component**
  - **Files:** `HostelManagement_Frontend/src/components/MfaRecoveryCodesDisplay.jsx` (create)
  - **What:** Component with props `recoveryCodes` (array), `message` (string). UI:
    - Warning box with yellow background: `bg-yellow-50 border-2 border-yellow-200 rounded-lg p-4`, warning icon (⚠️), message text.
    - List of codes: numbered, monospace font (`font-mono`), each code on separate line.
    - "Copy All" button: uses `navigator.clipboard.writeText(recoveryCodes.join('\n'))`.
    - "Download" button: creates text file `getkrunity-mfa-recovery-codes.txt` with codes, downloads via:
      ```javascript
      const blob = new Blob([recoveryCodes.join('\n')], { type: 'text/plain' });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = 'getkrunity-mfa-recovery-codes.txt';
      a.click();
      URL.revokeObjectURL(url);
      ```
    - Checkbox: "I have saved my recovery codes" (required before proceeding).
  - **Verify:** Manual test: see codes, copy all, download file, file contains codes.

- [ ] **4.6 Modify Login.jsx to Handle Challenge Tokens**
  - **Files:** `HostelManagement_Frontend/src/pages/Auth/Login.jsx` (modify)
  - **What:** In the login submit handler, after successful `POST /users/login`:
    ```javascript
    const response = await authService.login(credentials);
    if (response.data.mfaRequired) {
        // Stage 1 complete, MFA required
        sessionStorage.setItem('mfaChallengeToken', response.data.token);
        sessionStorage.setItem('mfaMethod', response.data.mfaMethod || 'TOTP');
        // Do NOT store in localStorage yet
        navigate('/mfa-verify');
    } else {
        // Existing flow: MFA not enabled or already verified
        localStorage.setItem('authToken', response.data.token);
        localStorage.setItem('userRole', resolvedRole);
        onAuthenticated(resolvedRole);
        // Handle subscription recovery if needed...
        navigate(getDashboardPath(resolvedRole));
    }
    ```
  - **Verify:** Manual test: login with MFA-enabled user → navigate to `/mfa-verify`. Login with MFA-disabled user → navigate to dashboard directly.

- [ ] **4.7 Update App.jsx Routing**
  - **Files:** `HostelManagement_Frontend/src/App.jsx` (modify)
  - **What:** Add route for MFA verification page as public route:
    ```javascript
    import MfaVerify from './pages/Auth/MfaVerify';
    
    // In Routes section, add alongside /login, /register:
    <Route path="/mfa-verify" element={<MfaVerify />} />
    ```
  - **Verify:** Navigate to `/mfa-verify` → page loads. Check that it's not wrapped in `ProtectedRoute`.

- [ ] **4.8 Update apiClient.js Interceptor for MFA Responses**
  - **Files:** `HostelManagement_Frontend/src/services/apiClient.js` (modify)
  - **What:** In response error interceptor, add handling for 403/401 with `mfaRequired`:
    ```javascript
    apiClient.interceptors.response.use(
      (response) => response,
      (error) => {
        const { response } = error;
        if (response) {
          // MFA required
          if ((response.status === 403 || response.status === 401) && response.data.mfaRequired) {
            // User tried to access protected resource with challenge token
            // Redirect to MFA verify (challengeToken should be in sessionStorage)
            if (sessionStorage.getItem('mfaChallengeToken')) {
              window.location.href = '/mfa-verify';
            } else {
              // No challenge token, redirect to login
              localStorage.removeItem('authToken');
              localStorage.removeItem('userRole');
              window.location.href = '/login';
            }
            return Promise.reject(error);
          }
          
          // Existing 401 handling (not MFA-related)
          if (response.status === 401 && !response.data.mfaRequired) {
            // ... existing logic
          }
          
          // ... rest of existing error handling
        }
        return Promise.reject(error);
      }
    );
    ```
  - **Verify:** Manual test: login with MFA user, receive challenge token, try to access `/admin/dashboard` via direct URL or API call → interceptor catches 403, redirects to `/mfa-verify`.

- [ ] **4.9 Add Frontend Tests (Optional, if test infrastructure exists)**
  - **Files:** `HostelManagement_Frontend/src/pages/Auth/MfaVerify.test.jsx` (create), `HostelManagement_Frontend/src/components/MfaEnrollmentModal.test.jsx` (create)
  - **What:** Vitest + React Testing Library tests for rendering, form submission, navigation. Mock `authService` functions.
  - **Verify:** Run `npm test` → tests pass (if test infrastructure is set up; else skip this step).

- [ ] **4.10 Manual Frontend Integration Testing**
  - **What:** Full user journey tests:
    - Register new user → navigate to MFA settings (add nav link if needed) → enable MFA → scan QR with Google Authenticator → verify code → see recovery codes → logout → login → enter TOTP → access dashboard.
    - Login with MFA user → try direct access to `/admin/dashboard` before MFA verify → blocked, redirected to `/mfa-verify`.
    - Use recovery code on `/mfa-verify` → works, code cannot be reused.
    - Disable MFA from settings → next login goes directly to dashboard.
    - Regenerate recovery codes → old codes invalid, new codes work.
    - Responsive design on mobile (375px width) → all UI elements usable.
  - **Verify:** All manual tests pass. No console errors. UX is smooth.

---

## Cross-Feature Integration & Review (Performed by Convergence Loop)

After all 4 features are implemented, the workflow's convergence loop will:

1. **Integration Verification (Fixer, Iteration 1):**
   - Run full backend test suite: `mvn test` → all tests pass
   - Run full backend build: `mvn clean install` → build succeeds
   - Start backend: `mvn spring-boot:run` → application starts, Flyway migration runs, no errors
   - Start frontend: `npm run dev` → frontend starts, no build errors
   - Execute manual end-to-end test: complete MFA enrollment, login, verification, disable flow for ADMIN, OWNER, TENANT roles
   - Verify challenge token cannot access protected APIs
   - Verify real token after MFA can access protected APIs with correct role authorization
   - Verify subscription checks still work for OWNER role after MFA verification
   - Record all verification results in FEAT JSON files `findings` field

2. **Semantic Review (Reviewer, Iteration 1):**
   - Review all code changes: entities, services, controllers, filters, DTOs, frontend components
   - Check security: TOTP secrets encrypted at rest, OTPs hashed with BCrypt, challenge tokens properly restricted, recovery codes single-use, no secrets in logs/frontend
   - Check completeness: all requirements from original user request satisfied, no TODO/placeholder code
   - Check testing: adequate test coverage, integration tests cover critical paths
   - Check UX: frontend flows intuitive, error messages clear, responsive design works
   - Write verdict to `d:\Last Project\.agents\tasks\mfa-review.json`:
     - If approved: `{"verdict": "APPROVED", "comments": "All requirements met, security verified, tests pass."}`
     - If changes requested: `{"verdict": "CHANGES_REQUESTED", "findings": [...]}`

3. **Fix Findings (Fixer, Iteration 2+):**
   - Read review findings from `mfa-review.json`
   - Fix each issue
   - Re-run tests and verification
   - Update FEAT findings

4. **Re-review (Reviewer, Iteration 2+):**
   - Check fixes applied
   - Re-verify security and completeness
   - Write final verdict

Loop continues until `{"verdict": "APPROVED"}` or max 3 iterations reached.

---

## Security Checklist

- [x] TOTP secrets encrypted at rest using AES-256-GCM
- [x] OTPs hashed with BCrypt, never stored plaintext
- [x] Recovery codes hashed with BCrypt, single-use enforcement
- [x] Challenge tokens short-lived (5 min), restricted to MFA endpoints only
- [x] Challenge tokens cannot access protected business APIs (JwtFilter enforces)
- [x] No hardcoded dev bypasses for MFA (removed isDev OTP shortcut)
- [x] Rate limiting: SMS OTP max 3 attempts, challenge auto-expires
- [x] Replay prevention: OTPs and recovery codes deleted/marked after use
- [x] Generic login errors (no account enumeration via MFA status)
- [x] No secrets in logs (mark OTP, secret, recovery code values as sensitive)
- [x] No secrets in frontend (challenge token in sessionStorage, cleared after use)
- [x] TOTP library is maintained and RFC 6238 compliant (dev.samstevens.totp:totp:1.7.1)
- [x] MFA cannot be bypassed via alternate endpoints (only `/users/login` issues challenge tokens)
- [x] Role-based authorization preserved after MFA verification
- [x] Subscription checks happen after MFA for OWNER role
- [x] Backward compatible: existing users without MFA continue to work

---

## Configuration Reference

### application.yml (Backend)

```yaml
app:
  mfa:
    totp:
      issuer: GetKrunity
      encryption-key: ${MFA_TOTP_ENCRYPTION_KEY:}  # Set in production via env var
    sms:
      otp-length: 6
      expiry-minutes: 5
      max-attempts: 3
    recovery-codes:
      count: 10
      format: "XXXX-XXXX-XXXX"
    challenge-token:
      expiry-ms: 300000  # 5 minutes
```

### Environment Variables (Production)

- `MFA_TOTP_ENCRYPTION_KEY`: 256-bit (32 bytes) encryption key for TOTP secrets. Generate with `openssl rand -base64 32`.
- `TWILIO_ENABLED=true`: Enable SMS sending for OTP delivery.
- `TWILIO_ACCOUNT_SID`, `TWILIO_AUTH_TOKEN`, `TWILIO_PHONE_NUMBER`: Twilio credentials for SMS.

---

## Testing Commands

**Backend:**
- Build: `cd HostelManagment_Backend && mvn clean install`
- Test: `cd HostelManagment_Backend && mvn test`
- Test specific class: `mvn test -Dtest=MfaTotpServiceTest`
- Run app: `mvn spring-boot:run`

**Frontend:**
- Install: `cd HostelManagement_Frontend && npm install`
- Dev server: `npm run dev`
- Build: `npm run build`
- Test: `npm test` (if test infrastructure exists)

---

## Deliverables

1. **Backend:**
   - 3 new entity classes (MfaTotpSecret, MfaRecoveryCode, MfaSmsOtpChallenge)
   - 3 new repositories
   - 3 new service classes (MfaTotpService, MfaSmsOtpService, MfaRecoveryCodeService)
   - 1 new controller (MfaController) with 7 endpoints
   - 3 new exception classes
   - 8 new DTO classes
   - Flyway migration V1_9
   - Updated: User entity, LoginResponse DTO, JwtUtils, JwtFilter, SecurityConfig, UserService, GlobalExceptionHandler
   - 9 new test classes covering all MFA logic

2. **Frontend:**
   - 1 new page (MfaVerify.jsx)
   - 1 new settings page (MfaSecurity.jsx)
   - 3 new components (MfaEnrollmentModal, MfaRecoveryCodesDisplay, challenge token handling in Login)
   - Updated: authService.js, apiClient.js, App.jsx routing
   - (Optional) Frontend tests for new components

3. **Documentation:**
   - This implementation plan (mfa-implementation-plan.md)
   - FEAT artifacts (task.json, context.json, FEAT-001.json through FEAT-004.json)
   - Inline code comments for security-sensitive logic
   - Configuration reference in this plan

---

## Notes

- **Java Version:** Project uses Java 17 (verified in pom.xml), not Java 21 as mentioned in original request. All libraries are Java 17 compatible.
- **Email OTP → SMS OTP:** User entity has no email field. Requirement for "Email OTP" is satisfied via SMS OTP delivery to `phoneNumber` using existing Twilio infrastructure.
- **No Refresh Tokens:** Existing JWT architecture is stateless with no refresh mechanism. MFA implementation does not need to handle refresh tokens.
- **Subscription Checks:** For OWNER role, MFA verification happens BEFORE subscription check. After MFA is verified and real token issued, subscription check happens on first protected API call via existing `SubscriptionAccessFilter`.
- **Rate Limiting:** No existing rate limiting infrastructure. MFA OTP rate limiting implemented per-user (max 3 attempts per challenge). Global IP-based rate limiting is out of scope but recommended for production (use Spring Rate Limiter or nginx).
- **QR Code Library:** ZXing (com.google.zxing:core:3.5.2) already present in project. Frontend has qrcode.react:3.1.0. No new dependencies needed for QR generation.
- **Recovery Code Format:** XXXX-XXXX-XXXX (12 alphanumeric uppercase, hyphen-separated). Example: A3F9-K2L7-Q8N4.

---

**END OF IMPLEMENTATION PLAN**
