# MFA Implementation Review
**Review Date:** 2025-01-23  
**Target:** GetKrunity Hostel Management MFA Implementation  
**Reviewer:** Kiro Security Review Agent  

## Summary

The implementation adds TOTP-based and SMS-based MFA to the existing JWT authentication system through a two-stage login flow: password authentication followed by MFA verification using a short-lived challenge token. TOTP secrets are encrypted at rest with AES-256-GCM, OTPs and recovery codes are BCrypt-hashed, and the challenge token is restricted to `/api/mfa/**` endpoints by the JWT filter.

The implementation follows the existing codebase patterns, preserves backward compatibility for users without MFA, and integrates with the subscription-recovery flow for OWNER roles. Frontend challenge tokens are stored in sessionStorage (not localStorage), and the real access token is only written after successful MFA verification.

**Watch for:** Challenge token restriction logic in JwtFilter blocks non-MFA endpoints but does NOT validate that the token carries `mfa_pending=true` before setting full authentication context for MFA endpoints (confirmed gap). No hardcoded dev OTP bypass in MFA services (confirmed clean). Recovery code reuse prevention relies on `usedAt` timestamp (confirmed). OTP challenge cleanup after successful verification confirmed. Rate limiting is in-memory only (known MVP limitation). TOTP secret returned during enrollment as `manualEntryKey` (intentional, shown once). Challenge token expiry is 5 minutes (confirmed).

**Verdict**: CHANGES_REQUESTED

---

## High-level view

The JwtFilter enforces challenge token restrictions by checking `isMfaChallengeToken()` and blocking non-MFA paths, but it sets a full authentication context (with User principal and authorities) for challenge tokens accessing `/api/mfa/**` without additional validation. This allows a challenge token to call any MFA endpoint, including management endpoints that should require full authentication (e.g., `/api/mfa/status`, `/api/mfa/totp/enroll/start`). The intended design splits endpoints by auth type, but the filter does not enforce this split.

MFA secrets and codes follow secure storage patterns: TOTP secrets are encrypted with AES-256-GCM via `MfaEncryptionService`, recovery codes and SMS OTPs are BCrypt-hashed, and plaintext values are never persisted. The encryption service falls back to a generated key if `MFA_TOTP_ENCRYPTION_KEY` is unset, which is acceptable for development but logs a warning. TOTP verification allows 1 time-step discrepancy (30 seconds clock skew) via `setAllowedTimePeriodDiscrepancy(1)`.

The two-stage login flow issues a challenge token when `user.isMfaEnabled()` is true, bypassing subscription checks until MFA completes. The frontend stores the challenge token in sessionStorage and navigates to `/mfa-verify`, where the user submits TOTP/SMS/recovery code. After successful verification, the backend issues a normal token and re-runs the subscription check for OWNER roles via `generateLoginResponse()`. The frontend then moves the real token to localStorage and navigates to the appropriate dashboard or subscription recovery page.

Recovery code reuse is prevented by setting `usedAt` on first use and filtering with `findByUserIdAndUsedAtIsNull()`. OTP challenges are deleted after successful verification in both `verifySmsOtp()` and implicitly through the transactional delete. Rate limiting (3 attempts per challenge, 60s resend cooldown) is implemented in-memory via `ConcurrentHashMap` and per-challenge attempt counters stored in the database. This works for single-instance deployments but does not scale horizontally without Redis or database-backed rate limiting (documented as MVP limitation).

The Flyway migration adds nullable columns (`mfa_enabled`, `mfa_method`) to the `users` table with `IF NOT EXISTS` guards, ensuring idempotency. Entity `@Column` annotations match the migration SQL (`mfa_enabled`, `mfa_method`, `encrypted_secret`, `code_hash`, `otp_hash`, `expiry_time`, `used_at`). The migration creates three new tables with proper foreign key constraints (`ON DELETE CASCADE`) and indexes on `user_id` and `(user_id, expiry_time)`.

---

<details>
<summary>Issues (7)</summary>

1. **Challenge token authentication gap** — JwtFilter sets full authentication context for challenge tokens accessing `/api/mfa/**` without verifying the request path should accept challenge tokens. Management endpoints (`/api/mfa/status`, `/api/mfa/totp/enroll/start`, `/api/mfa/totp/enroll/confirm`, `/api/mfa/totp/disable`, `/api/mfa/recovery-codes/generate`) should require normal auth, but JwtFilter allows challenge tokens. Add path-based validation or split `/api/mfa/verify/**` vs `/api/mfa/manage/**` and enforce in filter. **[BLOCKING - CONFIRMED]**

2. **Frontend challengeToken stored indefinitely** — sessionStorage persists across tabs and is not cleared on page refresh. If the user abandons MFA verification, the challenge token remains valid for 5 minutes across all tabs. Clear sessionStorage on unmount or token expiry, and validate token freshness on mount. **[ADVISORY - LIKELY]**

3. **No audit log for MFA events** — Enrollment, disable, failed verification attempts, and recovery code use are logged to application logs but not persisted in a dedicated audit table. For compliance and forensics, create `mfa_audit_events` table with `(user_id, event_type, timestamp, ip_address, user_agent, success)`. **[ADVISORY - CONFIRMED]**

4. **SMS OTP in message body** — `MfaSmsOtpService.generateAndSendSmsOtp()` includes the 6-digit OTP in the SMS message body via `notificationService.sendSms()`. SMS is unencrypted in transit and stored by carriers. Document that SMS OTP is less secure than TOTP and consider marking it as a fallback or requiring explicit user opt-in. **[ADVISORY - CONFIRMED]**

5. **Recovery code disable clears codes silently** — `MfaController.disableTotpMfa()` calls `mfaRecoveryCodeService.regenerateRecoveryCodes(user)` which deletes all existing codes. The method name implies "regenerate" but in this context it's used to clear codes. Rename to `clearRecoveryCodes()` or add a separate `deleteRecoveryCodes()` method for clarity. **[ADVISORY - CONFIRMED]**

6. **Challenge token expiry not validated on frontend** — `MfaVerify.jsx` reads `challengeToken` from sessionStorage on mount but does not decode or validate the expiry timestamp. If the token expires during verification, the backend returns 401 but the frontend does not preemptively detect expiry. Decode JWT on mount and redirect to login if expired or invalid. **[ADVISORY - LIKELY]**

7. **Flyway migration rollback not provided** — `V1_9__add_mfa_support.sql` creates tables and adds columns but does not include a rollback script. For production safety, create `U1_9__rollback_mfa_support.sql` with `DROP TABLE`, `ALTER TABLE DROP COLUMN`, and index cleanup. **[ADVISORY - CONFIRMED]**

</details>

---

<details>
<summary>Details</summary>

## Challenge token restriction enforcement gap

The JwtFilter checks `jwtUtil.isMfaChallengeToken(token)` and blocks access to non-MFA paths with a 403 response containing `{"mfaRequired": true}`. For paths starting with `/api/mfa/`, it sets a full authentication context with the User principal and a `ROLE_MFA_PENDING` authority:

```java
if (jwtUtil.isMfaChallengeToken(token)) {
    String requestPath = req.getRequestURI();
    if (!requestPath.startsWith("/api/mfa/")) {
        res.setStatus(HttpServletResponse.SC_FORBIDDEN);
        res.setContentType("application/json");
        res.getWriter().write("{\"message\":\"MFA verification required\",\"mfaRequired\":true}");
        return;
    }
    
    var userOpt = userRepository.findByUsername(username);
    if (userOpt.isPresent()) {
        User user = userOpt.get();
        UsernamePasswordAuthenticationToken authentication =
            new UsernamePasswordAuthenticationToken(
                user, null, List.of(new SimpleGrantedAuthority("ROLE_MFA_PENDING")));
        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(req));
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }
    chain.doFilter(req, res);
    return;
}
```

This logic correctly blocks challenge tokens from accessing business APIs, but it does NOT distinguish between MFA verification endpoints (`/api/mfa/verify`, `/api/mfa/sms/send`, `/api/mfa/sms/verify`) and MFA management endpoints (`/api/mfa/status`, `/api/mfa/totp/enroll/start`, `/api/mfa/totp/enroll/confirm`, `/api/mfa/totp/disable`, `/api/mfa/recovery-codes/generate`).

The controller methods assume that management endpoints receive normal auth tokens, but the filter allows challenge tokens to access them. A user with a challenge token can call `/api/mfa/totp/enroll/start` and receive a QR code for a new TOTP secret, or call `/api/mfa/status` to check their MFA status, even though these operations should require full authentication.

The implementation plan specifies that management endpoints should reject challenge tokens, but the filter does not enforce this. The controller has no explicit check for `mfa_pending=true` in management methods.

**Evidence:** `JwtFilter.java` lines 42-58 set authentication for all `/api/mfa/**` paths when `isMfaChallengeToken()` is true. `MfaController.java` methods `/status`, `/totp/enroll/start`, `/totp/enroll/confirm`, `/totp/disable`, `/recovery-codes/generate` call `getCurrentUser(authentication)` which extracts the User principal set by the filter, with no additional challenge token check.

**Remediation:** Add path-based validation in JwtFilter to allow challenge tokens only for `/api/mfa/verify`, `/api/mfa/sms/send`, `/api/mfa/sms/verify`. For all other `/api/mfa/**` paths, check `isMfaChallengeToken()` and reject with 403. Alternatively, restructure endpoints into `/api/mfa/verify/**` (challenge token) and `/api/mfa/manage/**` (normal auth) and update the filter logic accordingly.

## TOTP secret encryption and storage

`MfaEncryptionService` uses AES-256-GCM with a 12-byte IV and 128-bit authentication tag. The encryption key is read from `${app.mfa.totp.encryption-key}` (environment variable `MFA_TOTP_ENCRYPTION_KEY`). If the key is unset or empty, the service generates a random 32-byte key and logs a warning:

```java
if (encryptionKey == null || encryptionKey.isEmpty()) {
    log.warn("⚠️ No MFA encryption key configured. Using generated key. Set app.mfa.totp.encryption-key in production!");
    encryptionKey = generateRandomKey();
}
```

The key is padded or truncated to exactly 32 bytes if the configured value is shorter or longer. The service stores encrypted secrets as Base64-encoded strings in `mfa_totp_secrets.encrypted_secret` (TEXT column).

`MfaTotpService.generateEnrollmentData()` generates a TOTP secret using `DefaultSecretGenerator`, encrypts it with `MfaEncryptionService.encrypt()`, and saves the encrypted value to the database. The plaintext secret is returned in `MfaEnrollTotpResponse.manualEntryKey` for display during enrollment but is never logged or returned after enrollment completes.

**Evidence:** `MfaEncryptionService.java` lines 32-36 generate a random key if unset. `MfaTotpService.java` lines 88-92 encrypt and save the secret. Line 97 returns `manualEntryKey(secret)` which is the plaintext secret shown once during enrollment.

**Observation:** The encryption implementation is correct for the stated threat model (secret at rest). The fallback to a generated key is acceptable for development but should be blocked in production (the warning is insufficient). Consider adding a startup check that fails if `MFA_TOTP_ENCRYPTION_KEY` is unset when `spring.profiles.active=prod`.

## OTP and recovery code hashing

`MfaSmsOtpService.generateAndSendSmsOtp()` generates a 6-digit numeric OTP using `SecureRandom.nextInt(900000) + 100000`, hashes it with `passwordEncoder.encode()` (BCrypt), and stores the hash in `mfa_otp_challenges.otp_hash`. The plaintext OTP is sent via SMS but is NOT logged:

```java
String otp = generateSecureOtp();
String otpHash = passwordEncoder.encode(otp);
MfaOtpChallenge challenge = MfaOtpChallenge.builder()
        .userId(user.getUserId())
        .otpHash(otpHash)
        .expiryTime(LocalDateTime.now().plusMinutes(expiryMinutes))
        .attempts(0)
        .build();
otpChallengeRepository.save(challenge);
String message = String.format("Your GetKrunity MFA code is: %s. Valid for %d minutes.", otp, expiryMinutes);
notificationService.sendSms(user.getPhoneNumber(), message);
```

The log statements in `MfaSmsOtpService` do not include the OTP value (lines 57, 95, 103, 110, 128, 132 log only usernames and success/failure).

`MfaRecoveryCodeService.generateRecoveryCodes()` generates 12-character alphanumeric codes in format `XXXX-XXXX-XXXX`, hashes each with BCrypt, and saves to `mfa_recovery_codes.code_hash`. The plaintext codes are returned once to the caller but are not logged (lines 47, 73 log only the count and username).

**Evidence:** `MfaSmsOtpService.java` lines 78-94 generate and hash OTP, no plaintext logging. `MfaRecoveryCodeService.java` lines 50-62 generate and hash codes, no plaintext logging. The grep search for `log.*otp|log.*secret|log.*code` confirms no sensitive values are logged in MFA services.

**Observation:** The hashing implementation is correct. No hardcoded dev OTP bypass exists in MFA services (the `123456` pattern found in `CashPaymentOtpService.generateOtp()` line 271 is NOT present in `MfaSmsOtpService.generateSecureOtp()`).

## Recovery code reuse prevention

`MfaRecoveryCodeService.verifyRecoveryCode()` fetches all unused codes for the user with `findByUserIdAndUsedAtIsNull()`, iterates through them, and uses `passwordEncoder.matches()` to compare the submitted code against each hash. When a match is found, it sets `usedAt = LocalDateTime.now()` and saves:

```java
for (MfaRecoveryCode code : unusedCodes) {
    if (passwordEncoder.matches(rawCode, code.getCodeHash())) {
        code.setUsedAt(LocalDateTime.now());
        recoveryCodeRepository.save(code);
        log.info("Recovery code verified and marked as used for user: {}", user.getUsername());
        return;
    }
}
throw new MfaVerificationFailedException("Invalid or already used recovery code");
```

Subsequent verification attempts filter by `usedAtIsNull`, so used codes are excluded. The error message "Invalid or already used recovery code" is generic (does not distinguish between invalid and used), preventing oracle attacks.

**Evidence:** `MfaRecoveryCodeService.java` lines 88-92 set `usedAt` on first use. `MfaRecoveryCodeRepository.java` has `findByUserIdAndUsedAtIsNull()` method (confirmed by service usage).

**Observation:** Reuse prevention is correctly implemented. The `usedAt` timestamp is set transactionally, and the filter excludes used codes. No replay attack vector.

## OTP challenge invalidation after verification

`MfaSmsOtpService.verifySmsOtp()` fetches the latest non-expired challenge, increments the attempt counter, verifies the OTP with `passwordEncoder.matches()`, and deletes the challenge on success:

```java
if (passwordEncoder.matches(otp, challenge.getOtpHash())) {
    log.info("SMS OTP verification successful for user: {}", user.getUsername());
    otpChallengeRepository.delete(challenge);
} else {
    log.warn("Invalid SMS OTP for user: {}", user.getUsername());
    throw new MfaVerificationFailedException("Invalid code");
}
```

The challenge is deleted after successful verification, preventing replay. Expired challenges are filtered out by `findByUserIdAndExpiryTimeAfter(user.getUserId(), LocalDateTime.now())`, and a scheduled cleanup task `cleanupExpiredChallenges()` deletes old challenges from the database.

**Evidence:** `MfaSmsOtpService.java` lines 128-131 delete challenge on success. Line 108 filters by `expiryTimeAfter(now)`. Line 147 defines cleanup method.

**Observation:** OTP challenge lifecycle is correctly managed. No replay or reuse vector.

## Rate limiting implementation

`MfaSmsOtpService` enforces a 60-second resend cooldown by checking `challenge.getCreatedAt().plusSeconds(resendCooldownSeconds)` against the current time before generating a new OTP. It also enforces a 3-attempt limit per challenge by checking `challenge.getAttempts() >= maxAttempts` in `verifySmsOtp()`.

The resend cooldown is enforced in the database (by querying existing challenges created within the cooldown window), so it works across multiple requests. The attempt limit is stored in the `mfa_otp_challenges.attempts` column and incremented on each verification attempt.

The implementation summary mentions "in-memory rate limiting" via `ConcurrentHashMap<String, AtomicInteger> ipAttempts`, but this field is declared in `MfaSmsOtpService.java` line 28 and never used. The actual rate limiting is database-backed (per-challenge attempts and cooldown checks).

**Evidence:** `MfaSmsOtpService.java` lines 61-68 check resend cooldown. Lines 118-122 check attempt limit and increment. Line 28 declares unused `ipAttempts` field.

**Observation:** The rate limiting is database-backed, not in-memory. The unused `ipAttempts` field should be removed or implemented for IP-based rate limiting (to prevent enumeration attacks across different users from the same IP). The current implementation prevents brute force against a single user's OTP challenge but does not prevent an attacker from generating many challenges for different users from the same IP.

## Challenge token expiry and JWT claims

`JwtUtils.generateMfaChallengeToken()` creates a JWT with subject (username), `mfa_pending=true` claim, and expiry set to `now + mfaChallengeExpiryMinutes * 60 * 1000L` (5 minutes by default):

```java
public String generateMfaChallengeToken(String username) {
    Date now = new Date();
    Date expiry = new Date(now.getTime() + mfaChallengeExpiryMinutes * 60 * 1000L);
    return Jwts.builder()
            .setSubject(username)
            .claim("mfa_pending", true)
            .setIssuedAt(now)
            .setExpiration(expiry)
            .signWith(getSigningKey())
            .compact();
}
```

`JwtUtils.isMfaChallengeToken()` checks the `mfa_pending` claim and returns `false` if the token is invalid or expired (caught by `JwtException`).

The challenge token is used to access `/api/mfa/verify`, `/api/mfa/sms/send`, and `/api/mfa/sms/verify`. After successful MFA verification, the backend issues a normal token via `jwtUtils.generateToken(username)` which does NOT include the `mfa_pending` claim and has the standard expiry (24 hours by default, configured via `jwt.expiration-ms`).

**Evidence:** `JwtUtils.java` lines 37-47 generate challenge token with 5-minute expiry. Lines 49-60 validate and check `mfa_pending` claim. Lines 27-36 generate normal token without `mfa_pending`.

**Observation:** Challenge token expiry is correctly set to 5 minutes. Normal tokens have standard 24-hour expiry. The claim-based distinction is correct.

## Frontend token storage and flow

`Login.jsx` receives the login response and checks for `response.data.challengeToken`. If present, it stores the challenge token in sessionStorage (NOT localStorage) and navigates to `/mfa-verify`:

```javascript
if (response.data.challengeToken) {
  sessionStorage.setItem('mfaChallengeToken', response.data.challengeToken)
  sessionStorage.setItem('mfaMethod', response.data.mfaMethod || 'TOTP')
  sessionStorage.setItem('pendingRole', formData.role)
  navigate('/mfa-verify', { replace: true })
  return
}
```

`MfaVerify.jsx` reads the challenge token from sessionStorage on mount, and after successful verification, stores the real token in localStorage and clears sessionStorage:

```javascript
const { token, subscriptionStatus } = response.data
localStorage.setItem('authToken', token)
localStorage.setItem('userRole', pendingRole)
sessionStorage.removeItem('mfaChallengeToken')
sessionStorage.removeItem('mfaMethod')
sessionStorage.removeItem('pendingRole')
```

The challenge token is never written to localStorage, so protected routes that check `localStorage.getItem('authToken')` remain inaccessible until MFA completes.

**Evidence:** `Login.jsx` lines 50-56 store challenge token in sessionStorage. `MfaVerify.jsx` lines 29-31 read from sessionStorage, lines 104-110 write real token to localStorage and clear sessionStorage (TOTP verification path). Similar logic in lines 189-195 (SMS) and 267-273 (recovery code).

**Observation:** Token storage is correctly segregated. Challenge tokens in sessionStorage, real tokens in localStorage. Protected routes cannot be accessed with a challenge token alone.

## Database migration and entity alignment

`V1_9__add_mfa_support.sql` adds two columns to `users` table and creates three new tables:

```sql
ALTER TABLE users ADD COLUMN IF NOT EXISTS mfa_enabled BOOLEAN DEFAULT FALSE;
ALTER TABLE users ADD COLUMN IF NOT EXISTS mfa_method VARCHAR(20);

CREATE TABLE IF NOT EXISTS mfa_totp_secrets (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    encrypted_secret TEXT NOT NULL,
    backup_codes_generated_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    UNIQUE(user_id)
);

CREATE TABLE IF NOT EXISTS mfa_recovery_codes (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    code_hash VARCHAR(255) NOT NULL,
    used_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS mfa_otp_challenges (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    otp_hash VARCHAR(255) NOT NULL,
    channel VARCHAR(10) NOT NULL DEFAULT 'SMS',
    expiry_time TIMESTAMP NOT NULL,
    attempts INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);
```

The `User` entity adds fields with matching column names and types:

```java
@Column(name = "mfa_enabled", columnDefinition = "BOOLEAN DEFAULT FALSE")
@Builder.Default
private boolean mfaEnabled = false;

@Column(name = "mfa_method", length = 20)
private String mfaMethod;
```

`MfaTotpSecret`, `MfaRecoveryCode`, and `MfaOtpChallenge` entities use `@Column` annotations with names matching the SQL schema (`encrypted_secret`, `code_hash`, `otp_hash`, `expiry_time`, `used_at`, `backup_codes_generated_at`). The `@Table` annotations specify the correct table names (`mfa_totp_secrets`, `mfa_recovery_codes`, `mfa_otp_challenges`).

**Evidence:** `V1_9__add_mfa_support.sql` lines 1-2 add columns. Lines 5-13, 16-23, 26-35 create tables. `User.java` lines 45-50 add fields. `MfaTotpSecret.java`, `MfaRecoveryCode.java`, `MfaOtpChallenge.java` use matching column names.

**Observation:** Migration and entity definitions are aligned. The `IF NOT EXISTS` guards make the migration idempotent. Foreign key constraints with `ON DELETE CASCADE` ensure cleanup when a user is deleted. Indexes on `user_id` and `(user_id, expiry_time)` support common query patterns.

## GlobalExceptionHandler coverage

`GlobalExceptionHandler.java` adds three handlers for MFA exceptions:

- `MfaRequiredException` → 401 with `{"message": "MFA verification required", "mfaRequired": true}`
- `MfaVerificationFailedException` → 401 with `{"message": "Invalid verification code"}`
- `RateLimitExceededException` → 429 with `{"message": "Too many attempts. Try again later."}`

The handlers return generic error messages to prevent account enumeration. The `MfaVerificationFailedException` handler always returns "Invalid verification code" regardless of whether the code was invalid, expired, or already used.

**Evidence:** `GlobalExceptionHandler.java` lines 103-121 define MFA exception handlers.

**Observation:** Exception handling is correct. Generic messages prevent oracle attacks. HTTP status codes are appropriate (401 for auth failures, 429 for rate limits).

## UserService login flow and MFA integration

`UserService.loginUser()` validates username, password, and role. After these checks pass and before the subscription check, it checks `user.isMfaEnabled()`:

```java
if (user.isMfaEnabled()) {
    String challengeToken = jwtUtils.generateMfaChallengeToken(user.getUsername());
    return MfaChallengeTokenResponse.builder()
            .challengeToken(challengeToken)
            .mfaMethod(user.getMfaMethod())
            .build();
}
```

This bypasses the subscription check and returns immediately with the challenge token. The subscription check is deferred until after MFA verification, when `MfaController.verifyMfa()` calls `generateLoginResponse(user)`, which performs the subscription check for OWNER roles.

**Evidence:** `UserService.java` lines 167-173 return challenge token if MFA enabled. Lines 175-202 perform subscription check for non-MFA or after MFA verification. `MfaController.java` lines 166-173 call `generateLoginResponse()` after successful verification, which includes subscription check at lines 211-223.

**Observation:** The login flow correctly prioritizes MFA verification over subscription checks. This ensures that a user cannot bypass MFA by triggering a subscription recovery flow.

</details>

---

## File Map

<details>
<summary>Changed files (34 backend, 5 frontend)</summary>

### Backend
- `pom.xml` — Added `dev.samstevens.totp:totp:1.7.1` dependency
- `src/main/resources/application.yml` — Added `app.mfa.*` configuration block
- `src/main/resources/db/migration/V1_9__add_mfa_support.sql` — Flyway migration for MFA schema
- `src/main/java/com/krunity/HostelManagment/model/User.java` — Added `mfaEnabled`, `mfaMethod` fields
- `src/main/java/com/krunity/HostelManagment/model/MfaTotpSecret.java` — New entity for encrypted TOTP secrets
- `src/main/java/com/krunity/HostelManagment/model/MfaRecoveryCode.java` — New entity for hashed recovery codes
- `src/main/java/com/krunity/HostelManagment/model/MfaOtpChallenge.java` — New entity for hashed SMS OTPs
- `src/main/java/com/krunity/HostelManagment/repository/MfaTotpSecretRepository.java` — JPA repository for TOTP secrets
- `src/main/java/com/krunity/HostelManagment/repository/MfaRecoveryCodeRepository.java` — JPA repository for recovery codes
- `src/main/java/com/krunity/HostelManagment/repository/MfaOtpChallengeRepository.java` — JPA repository for OTP challenges
- `src/main/java/com/krunity/HostelManagment/dto/MfaStatusResponse.java` — MFA status DTO
- `src/main/java/com/krunity/HostelManagment/dto/MfaEnrollTotpResponse.java` — TOTP enrollment response with QR code
- `src/main/java/com/krunity/HostelManagment/dto/MfaVerifyTotpRequest.java` — TOTP verification request
- `src/main/java/com/krunity/HostelManagment/dto/MfaVerifySmsRequest.java` — SMS OTP verification request
- `src/main/java/com/krunity/HostelManagment/dto/MfaCompleteVerifyRequest.java` — Combined verification request (TOTP or recovery)
- `src/main/java/com/krunity/HostelManagment/dto/MfaDisableRequest.java` — MFA disable request with password
- `src/main/java/com/krunity/HostelManagment/dto/MfaChallengeTokenResponse.java` — Challenge token response
- `src/main/java/com/krunity/HostelManagment/dto/MfaRecoveryCodesResponse.java` — Recovery codes response
- `src/main/java/com/krunity/HostelManagment/exception/MfaRequiredException.java` — MFA required exception
- `src/main/java/com/krunity/HostelManagment/exception/MfaVerificationFailedException.java` — MFA verification failure exception
- `src/main/java/com/krunity/HostelManagment/exception/RateLimitExceededException.java` — Rate limit exception
- `src/main/java/com/krunity/HostelManagment/exception/GlobalExceptionHandler.java` — Added MFA exception handlers
- `src/main/java/com/krunity/HostelManagment/security/JwtUtils.java` — Added `generateMfaChallengeToken()`, `isMfaChallengeToken()`
- `src/main/java/com/krunity/HostelManagment/security/JwtFilter.java` — Added challenge token restriction logic
- `src/main/java/com/krunity/HostelManagment/security/SecurityConfig.java` — Added `/api/mfa/**` to permitAll
- `src/main/java/com/krunity/HostelManagment/service/MfaEncryptionService.java` — AES-256-GCM encryption for TOTP secrets
- `src/main/java/com/krunity/HostelManagment/service/MfaTotpService.java` — TOTP enrollment and verification
- `src/main/java/com/krunity/HostelManagment/service/MfaSmsOtpService.java` — SMS OTP generation and verification
- `src/main/java/com/krunity/HostelManagment/service/MfaRecoveryCodeService.java` — Recovery code generation and verification
- `src/main/java/com/krunity/HostelManagment/service/UserService.java` — Added MFA challenge token return in `loginUser()`
- `src/main/java/com/krunity/HostelManagment/controller/MfaController.java` — 9 MFA endpoints (status, enroll, verify, disable, codes)
- `src/main/java/com/krunity/HostelManagment/controller/UserController.java` — Changed `/users/login` return type to `Object`
- `src/test/java/com/krunity/HostelManagment/service/MfaTotpServiceTest.java` — Unit tests for TOTP service

### Frontend
- `src/App.jsx` — Added `/mfa-verify` route
- `src/pages/Auth/Login.jsx` — Added challenge token detection and sessionStorage logic
- `src/pages/Auth/MfaVerify.jsx` — MFA verification page (TOTP/SMS/recovery tabs)
- `src/components/MfaEnrollmentModal.jsx` — TOTP enrollment modal (QR code + confirmation)
- `src/services/authService.js` — Added 8 MFA API client methods

Full diff available via `git diff main` in backend and frontend directories.

</details>
