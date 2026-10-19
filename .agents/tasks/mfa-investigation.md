# MFA Architecture Investigation Report
## GetKrunity Hostel Management SaaS

**Investigation Date:** 2026  
**Scope:** Full codebase analysis before implementing Multi-Factor Authentication  

---

## Executive Summary

The codebase is a Spring Boot 3.5.9 / Java 17 backend (base package `com.krunity.HostelManagment`) with a React 18 + Vite frontend. Authentication is JWT-based using the `jjwt` 0.11.5 library (HMAC-SHA256), stateless (no sessions), with tokens stored in `localStorage`. There is **no existing MFA**, no refresh token mechanism, no token blacklist, and no `tokenVersion` field. The database uses **JPA/Hibernate with `ddl-auto: update`** — there are Flyway migration files in `src/main/resources/db/migration` but the latest is only `V1_8`, and schema evolution for the main entities is handled by Hibernate auto-update. The project has `spring-boot-starter-mail` and a `JavaMailSender` wired up (disabled by default via `app.email.enabled=false`). An `EncryptionService` using AES-256-GCM already exists. OTP infrastructure already exists for cash payments (SMS-based, 6-digit, bcrypt-hashed). There are zero existing auth-related tests.

**Key constraints for MFA implementation:**
1. No email field on User — only `username` (not an email) and `phoneNumber`. Email OTP must be sent via phone (SMS/Twilio) or the `username` if it happens to be an email.
2. No refresh token mechanism — logout is purely client-side (remove from localStorage).
3. `JwtUtils.generateToken()` only takes a `subject` string — no claims/role injection yet.
4. The `pom.xml` specifies `<java.version>17</java.version>` despite the request mentioning Java 21.
5. Flyway is present but the main schema is managed by Hibernate `ddl-auto: update`. New MFA tables should use Flyway migrations continuing from `V1_9__`.
6. QR code library (ZXing) is already present for TOTP QR generation.

---

## 1. Project Structure

**Base package:** `com.krunity.HostelManagment`

**Backend root:** `d:\Last Project\HostelManagment_Backend`  
**Frontend root:** `d:\Last Project\HostelManagement_Frontend`

### Backend package hierarchy

```
com.krunity.HostelManagment
├── annotation/
├── aspect/
├── config/          AgreementConfig, CorsConfig, DataConfig, JacksonConfig,
│                    PaymentConfig, PlanConfig, RoomConfig, TwilioConfig
├── controller/      43 controllers (UserController, PasswordResetController, etc.)
├── dto/             ~60 DTOs (LoginRequest, LoginResponse, CreateUserRequest, UserResponse,
│                    TokenResponse, ResetPasswordRequest, ...)
├── enums/           AgreementStatus, AgreementType, BillingCycle, RoomAllotmentStatus,
│                    SubscriptionStatus, etc.
├── exception/       GlobalExceptionHandler, AlreadyExistException, NotFoundException,
│                    UnauthorizedException, ValidationException, ConflictException,
│                    SubscriptionRequiredException, QuotaExceededException, ...
├── model/           User, Role, Agreement (MongoDB), Room, Hostel, RoomAllotment,
│                    SettlementRequest, CashPaymentOtp, PaymentOtp, ...
│   └── plan/        SecurityDeposit, plan-related entities
├── repository/      UserRepository, RoleRepository, PasswordResetTokenRepository, ...
├── security/        SecurityConfig, JwtUtils, JwtFilter, CustomUserDetails,
│                    UserDetailsServiceImpl, SubscriptionAccessFilter, MaintenanceModeFilter
├── service/         UserService, EncryptionService, NotificationService, SmsService,
│                    CashPaymentOtpService, PasswordResetService, SubscriptionService, ...
└── util/            SecurityUtils, ApplicationUtils
```

### Frontend structure

```
HostelManagement_Frontend/src
├── components/      ProtectedRoute.jsx, FormInput.jsx, FormSelect.jsx, ui/
├── contexts/        AdminPreferencesContext.jsx (only 1 context)
├── hooks/           useAuthState.js, useConfirmation.js, useAbortController.js
├── layouts/         DashboardLayout, AdminLayout, AuthLayout
├── pages/
│   ├── Auth/        Login.jsx, Register.jsx, OwnerRegistration.jsx
│   ├── Admin/       Dashboard, Owners, Tenants, Payments, ...
│   ├── Owner/       Dashboard, Hostels, Agreements, Subscription, ...
│   └── Tenant/      Dashboard, Agreements, Settlements, ...
├── services/        apiClient.js, authService.js, (30+ service files)
└── App.jsx          Routing root
```

---

## 2. Security Configuration

**File:** `src/main/java/com/krunity/HostelManagment/security/SecurityConfig.java`

### JWT mode
- **Stateless** — `SessionCreationPolicy.STATELESS`
- **Header-based** — `Authorization: Bearer <token>` (checked in `JwtFilter`)
- **No cookies**

### Filter chain order
1. `JwtFilter` (before `UsernamePasswordAuthenticationFilter`)
2. `SubscriptionAccessFilter` (after `JwtFilter`)
3. `MaintenanceModeFilter` (after `SubscriptionAccessFilter`)

### Permitted endpoints (no auth required)
```
/users/**                              (all user operations including login/register)
GET /api/subscriptions/plans
GET /api/subscriptions/plans/*/versions
POST /api/subscriptions/register
POST /api/subscriptions/webhook
/api/agreements/qr/**
/api/password-reset/**
/api/cash-payment-otp/**
/api/payments/create-order
/api/agreements/*/accept
/api/agreements/*/reject
/api/support/external/**
/owner/subscription/plans
```

### Secured endpoints
```
/admin/**             → authenticated
/tenant/**            → authenticated
/owner/reports/**     → authenticated
anyRequest()          → authenticated
```

### CORS
- Configured via both `SecurityConfig.corsConfigurationSource()` and `CorsConfig.addCorsMappings()` (double registration — minor redundancy).
- `allowedOrigins` from `${app.cors.allowed-origins}` — dev: `localhost:5173`, `localhost:3000`
- All methods (GET, POST, PUT, PATCH, DELETE, OPTIONS), all headers, credentials allowed.

### Password encoder
- `BCryptPasswordEncoder` (default strength 10)

### Rate limiting / brute-force
- **None implemented.** No rate limiting, account lockout, or failed-attempt tracking.

### CSRF
- **Disabled** (`AbstractHttpConfigurer::disable`) — consistent with stateless JWT.

---

## 3. Authentication Controllers

### UserController
**File:** `src/main/java/com/krunity/HostelManagment/controller/UserController.java`  
**Mapping:** `@RequestMapping("/users")`

| Method | Path | Auth | Purpose |
|--------|------|------|---------|
| POST | `/users` | No | Create user (register) |
| POST | `/users/login` | No | Login (returns JWT) |
| GET | `/users/{username}` | No | Get user by username |
| GET | `/users/{username}/role/{roleName}` | No | Get user by username+role |
| DELETE | `/users/{username}` | No | Delete user |
| PATCH | `/users/{username}/profile` | No | Update profile |

**Note:** All `/users/**` is `permitAll()` in security config — no JWT required. This is a significant security gap for profile/delete endpoints.

#### Login request shape
```json
{ "username": "string", "password": "string", "role": "OWNER|ADMIN|TENANT|CLEANER" }
```

#### Login response shape
```json
{
  "token": "eyJ...",
  "subscriptionStatus": "ALLOWED|EXPIRED|TRIAL_ENDED|SUSPENDED|null",
  "paymentRequired": true|false|null
}
```

### PasswordResetController
**File:** `src/main/java/com/krunity/HostelManagment/controller/PasswordResetController.java`  
**Mapping:** `/api/password-reset`

| Method | Path | Purpose |
|--------|------|---------|
| POST | `/api/password-reset/generate/{userId}` | Generate reset token (returns empty `TokenResponse`) |
| POST | `/api/password-reset/reset` | Reset password with token |
| GET | `/api/password-reset/validate/{token}` | Validate token |

**Note:** `TokenResponse` class is empty — the generate endpoint returns HTTP 200 with an empty body. The token is stored in `Agreement.PasswordResetToken` (PostgreSQL via `PasswordResetTokenRepository`).

---

## 4. JWT Infrastructure

### JwtUtils
**File:** `src/main/java/com/krunity/HostelManagment/security/JwtUtils.java`

```java
@Value("${jwt.secret}")          // configured in application.properties
private String jwtSecret;

@Value("${jwt.expiration-ms}")   // configured in application.properties
private long jwtExpirationMs;
```

**Config values (application.properties):**
```properties
jwt.secret = fjb2387rbqjwhfb2873fqjhbf8723grfjhb387jhb3287grbqejhfb
jwt.expiration-ms = 30000000000000000   # extremely large — effectively never expires
```

**Note:** The `application.yml` also defines `app.jwt.secret` and `app.jwt.expiration` under a different key path — but the running app reads from `application.properties` (profile: dev) which uses `jwt.secret` and `jwt.expiration-ms`. The YML and properties files have conflicting key naming.

#### Token generation
```java
public String generateToken(String subject) {
    // subject = username
    // Claims: sub, iat, exp
    // Algorithm: HMAC-SHA256 (derived from Keys.hmacShaKeyFor)
    // No role, no jti, no tokenVersion, no custom claims
}
```

#### Token validation
- `Jwts.parserBuilder().setSigningKey(key).build().parseClaimsJws(token)` — throws `JwtException` on failure
- No blacklist check, no `tokenVersion` check

#### JwtFilter
- Reads `Authorization: Bearer <token>` header
- Calls `jwtUtil.validateToken(token)` then `jwtUtil.getSubjectFromToken(token)` to get username
- Looks up `User` from `UserRepository.findByUsername(username)`
- Sets principal as the `User` entity itself (not `CustomUserDetails`)
- **Authorities:** built from `user.getRole().getName()` with `ROLE_` prefix

#### Refresh tokens
- **None.** No refresh token endpoint or mechanism exists.

#### Token blacklist / logout
- **None.** Logout is purely client-side: `localStorage.removeItem('authToken')`.
- `apiClient.js` removes token and redirects to `/login` on 401 response.

#### tokenVersion / jti
- **None.** No invalidation mechanism exists on the backend.

---

## 5. User Entity

**File:** `src/main/java/com/krunity/HostelManagment/model/User.java`  
**Table:** `users`

```java
@Entity
@Table(name = "users")
public class User {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "display_name", nullable = false, length = 100)
    private String displayName;

    @Column(name = "username", unique = true, nullable = false, length = 50)
    private String username;         // NOT an email address

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "phone_number", nullable = false, unique = true, length = 15)
    private String phoneNumber;

    @ManyToOne
    @JoinColumn(name = "role_id", nullable = false)
    private Role role;

    @Column(name = "is_active", columnDefinition = "BOOLEAN DEFAULT TRUE")
    private boolean isActive;

    @Column(name = "is_admin", columnDefinition = "BOOLEAN DEFAULT FALSE")
    private boolean isAdmin;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
```

**Critical notes:**
- **No email field.** The `username` is a plain identifier (4–50 chars, alphanumeric/dot/underscore/hyphen), NOT guaranteed to be an email.
- **No MFA fields** of any kind.
- Does NOT implement `UserDetails` directly — `CustomUserDetails` wraps it.
- `UserResponse` DTO: `userId, displayName, username, phoneNumber, role, isActive`

---

## 6. User Roles

**File:** `src/main/java/com/krunity/HostelManagment/model/Role.java`  
**Seeded in:** `src/main/resources/data.sql`

```java
@Entity @Table(name = "roles")
public class Role {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID roleId;
    @Column(nullable = false, unique = true)
    private String name;
}
```

**Known role names (from data.sql):**
```sql
INSERT INTO roles (role_id, name) VALUES 
('11111111-...', 'ADMIN'),
('22222222-...', 'OWNER'), 
('33333333-...', 'TENANT')
ON CONFLICT (name) DO NOTHING;
```

**Additional roles implied by frontend:** The Login page has a `CLEANER` option in the role dropdown. The `ADMIN` check uses `hasRole("ADMIN")` → authority `ROLE_ADMIN`.

---

## 7. Database Migrations

**Tool:** Flyway (files exist in `src/main/resources/db/migration`)  
**Also:** `spring.jpa.hibernate.ddl-auto=update` is active — main schema managed by Hibernate, Flyway for supplemental/data migrations.

**Existing migrations:**
```
V1_7__make_agreement_id_nullable_in_cash_payment_otps.sql
V1_8__initialize_subscription_system.sql
```

**Next version:** `V1_9__`

**Naming convention:** `V<major>_<minor>__<description>.sql` (underscore separator between major and minor, double underscore before description)

**Note on schema management:** Because `ddl-auto=update` is active, new `@Entity` classes are auto-created by Hibernate. MFA entities can be created by Hibernate. However, non-entity schema changes (adding columns to existing tables like `users`) should be done via Flyway migrations to ensure ordering and reproducibility.

**User table schema (inferred from entity + data.sql):**
```sql
CREATE TABLE users (
    user_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    display_name VARCHAR(100) NOT NULL,
    username VARCHAR(50) UNIQUE NOT NULL,
    password_hash VARCHAR NOT NULL,
    phone_number VARCHAR(15) UNIQUE NOT NULL,
    role_id UUID NOT NULL REFERENCES roles(role_id),
    is_active BOOLEAN DEFAULT TRUE,
    is_admin BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL
);
```

---

## 8. Email Infrastructure

**Primary:** `spring-boot-starter-mail` with Gmail SMTP  
**Config (application.yml):**
```yaml
spring.mail:
  host: smtp.gmail.com
  port: 587
  username: ${MAIL_USERNAME:your-email@gmail.com}
  password: ${MAIL_PASSWORD:your-app-password}
  properties.mail.smtp.auth: true
  properties.mail.smtp.starttls.enable: true

app.email.enabled: ${EMAIL_ENABLED:false}   # DISABLED by default
```

**`JavaMailSender`** is `@Autowired(required = false)` in `NotificationService` — gracefully absent when mail is not configured.

**`NotificationService`** (`src/main/java/com/krunity/HostelManagment/service/NotificationService.java`):
- `sendEmail(String toEmail, String subject, String body)` — guarded by `emailEnabled` flag
- `sendSms(String phoneNumber, String message)` — uses `SmsService` → Twilio
- All email methods use `SimpleMailMessage` (plain text)
- Email recipients derived from `user.getUsername() + "@example.com"` when username is not an email — **broken in production**

**SMS / Twilio:**
- `SmsService` → `TwilioConfig` (`twilio.enabled` = false by default)
- `sendOtp(String phoneNumber, String otp)` already exists for cash payment OTPs
- Phone number format: Indian (`+91` prefix auto-added)

**Important:** The User entity has no email field. Email OTP for MFA must either:
1. Use SMS via `phoneNumber` (Twilio), or
2. Require users to provide an email during MFA enrollment (new field on User or separate MFA entity)

---

## 9. Application Configuration

### application.properties (active dev profile)
```properties
spring.profiles.active=dev
app.isDev=true

# Database
spring.datasource.url=jdbc:postgresql://localhost:5432/hostel_management
spring.datasource.username=postgres
spring.datasource.password=Admin@123

# JWT (ACTUAL keys used at runtime)
jwt.secret=fjb2387rbqjwhfb2873fqjhbf8723grfjhb387jhb3287grbqejhfb
jwt.expiration-ms=30000000000000000   # ~347 years — effectively never expires

# MongoDB
spring.data.mongodb.uri=mongodb+srv://...
server.port=8080
app.cors.allowed-origins=http://localhost:5173,...
app.plan.initializer.enabled=false
```

### application.yml (supplemental)
```yaml
# Mail
spring.mail.host: smtp.gmail.com
spring.mail.username: ${MAIL_USERNAME:your-email@gmail.com}

# JWT (different key path — only used if properties don't override)
app.jwt.secret: ${JWT_SECRET:}
app.jwt.expiration: 86400000  # 24h

# Encryption
app.encryption.key: ${ENCRYPTION_KEY:your-encryption-key-...}
payment.razorpay.encryption.key: ${RAZORPAY_ENCRYPTION_KEY:development-only-...}

# Email toggle
app.email.enabled: ${EMAIL_ENABLED:false}

# Twilio
twilio.account-sid: ${TWILIO_ACCOUNT_SID:}
twilio.enabled: ${TWILIO_ENABLED:false}
```

**Key conflict:** `jwt.secret` / `jwt.expiration-ms` (in `.properties`) vs `app.jwt.secret` / `app.jwt.expiration` (in `.yml`). The running code reads `jwt.secret` and `jwt.expiration-ms`. MFA config keys should use the `app.*` namespace in YML for consistency with other new keys.

---

## 10. Exception Handling

**File:** `src/main/java/com/krunity/HostelManagment/exception/GlobalExceptionHandler.java`  
**Annotation:** `@RestControllerAdvice`

### Standard error response format
All exceptions return `Map<String, String>` or `Map<String, Object>` as JSON:

```json
{ "message": "Error description here" }
```

For validation errors:
```json
{ "fieldName": "validation error message", "otherField": "..." }
```

For subscription errors:
```json
{ "success": false, "message": "...", "subscriptionRequired": true }
```

For quota exceeded:
```json
{
  "success": false,
  "error": "Quota Exceeded",
  "message": "...",
  "details": { "feature": "...", "limit": N, "current": N, "requested": N }
}
```

### HTTP status mappings
| Exception | HTTP Status |
|-----------|-------------|
| `MethodArgumentNotValidException` | 400 |
| `ValidationException` | 400 |
| `IllegalArgumentException` | 400 |
| `AlreadyExistException` | 409 |
| `ConflictException` | 409 |
| `NotFoundException` | 404 |
| `UnauthorizedException` | 401 |
| `DataIntegrityViolationException` | 409 |
| `SubscriptionRequiredException` | 402 |
| `QuotaExceededException` | 402 |
| `Exception` (catch-all) | 500 |

**Note:** There is no custom 403 handler. Spring Security returns its own 403 for access denied. MFA should introduce a new `MfaRequiredException` or use HTTP 401/403 consistently.

---

## 11. Successful Response Format

There is **no universal `ApiResponse<T>` wrapper**. Controllers return:
- `ResponseEntity.status(200).body(someDto)` — DTO directly as JSON
- `ResponseEntity.status(201).build()` — no body
- `ResponseEntity.ok(someDto)` — DTO directly
- `ResponseEntity.noContent().build()` — 204

**Example — Login success:**
```json
HTTP 200
{
  "token": "eyJ...",
  "subscriptionStatus": "ALLOWED",
  "paymentRequired": false
}
```

**Example — Create user success:**
```
HTTP 201 (no body)
```

MFA endpoints should follow the same pattern: return plain DTOs without an API wrapper.

---

## 12. Existing Tests

**Test directory:** `src/test/java/com/krunity/HostelManagment/`  
**Framework:** JUnit 5 (Jupiter) + Mockito + `@SpringBootTest` + H2 in-memory DB  
**Build command:** `mvn test`

**Test files found:**
```
HostelManagmentApplicationTests.java                      (context load test only)
controller/
  EnhancedSettlementControllerTest.java
  PlanExpiryNotificationControllerTest.java
  RoomAllocationControllerTest.java                       (MockMvc, Mockito)
model/
  PlanExpiryTest.java (presumed)
repository/
  2 repository test files
service/
  AdminPreferenceServiceTest.java
  ErrorHandlingValidationTest.java
  ExtendedAllotmentServiceTest.java
  ExtensionWorkflowIntegrationTest.java
  PaymentOverdueJobTest.java
  PlanExpiryNotificationServiceTest.java
  PlanExpiryNotificationWorkflowTest.java
  QuotaEnforcementIntegrationTest.java
  RoomOverbookingIntegrationTest.java
  RoomOverbookingManagerTest.java
  SettlementTransactionWorkflowTest.java
  SubscriptionDowngradeCronJobTest.java
  SubscriptionPaymentIntegrationTest.java
  SystemManagementServiceTest.java
```

**Test pattern observed (RoomAllocationControllerTest):**
- `@ExtendWith(MockitoExtension.class)` for unit tests
- `MockMvcBuilders.standaloneSetup(controller).build()` (no Spring context)
- `@Mock` / `@InjectMocks` Mockito pattern
- No auth/JWT setup in existing controller tests

**No auth-specific tests exist.** There are no tests for `UserController`, `UserService`, `JwtUtils`, `JwtFilter`, or `SecurityConfig`.

---

## 13. Build File (pom.xml)

**Spring Boot:** 3.5.9  
**Java source level:** `<java.version>17</java.version>` ← **Java 17, not 21**  
**Build tool:** Maven

### Security & Auth dependencies
```xml
spring-boot-starter-security
io.jsonwebtoken:jjwt-api:0.11.5
io.jsonwebtoken:jjwt-impl:0.11.5
io.jsonwebtoken:jjwt-jackson:0.11.5
spring-boot-starter-validation
```

### Email & SMS
```xml
spring-boot-starter-mail
com.twilio.sdk:twilio:9.14.1
```

### QR code
```xml
com.google.zxing:core:3.5.2
com.google.zxing:javase:3.5.2
```

### Database
```xml
spring-boot-starter-data-jpa
spring-boot-starter-data-mongodb
org.postgresql:postgresql
com.h2database:h2 (test scope)
```

### Missing for MFA
```xml
<!-- TOTP library — not present. Must add one of: -->
<!-- dev.samstevens.totp:totp:1.7.1  (recommended, Java 17 compatible) -->
<!-- or: com.eatthepath:java-otp:0.4.0 -->

<!-- Flyway — not present as explicit dependency; may be auto-configured -->
<!-- org.flywaydb:flyway-core if needed explicitly -->
```

---

## 14. Frontend Structure

**Framework:** React 18.2  
**Build tool:** Vite 5  
**UI library:** Tailwind CSS 3.3 (utility-first, no component library like MUI or Ant Design)  
**HTTP client:** Axios 1.6.2 via `apiClient.js`  
**Routing:** React Router DOM 6.20  
**Other:** SweetAlert2 (popup alerts), Recharts (charts), qrcode.react (already present)

### Routing setup (App.jsx)
- `BrowserRouter` wraps everything
- `ProtectedRoute` checks `isAuthenticated && userRole === requiredRole`
- Role-based route prefixes: `/admin/*`, `/owner/*`, `/tenant-portal/*`, `/mcp/*`
- Public routes: `/login`, `/register`, `/register-owner`, `/tenant/activate`

### Auth state management (useAuthState.js)
```javascript
// State read from localStorage on every mount
const token = localStorage.getItem('authToken')
const role = localStorage.getItem('userRole')
isAuthenticated = Boolean(token && role)

// Set on login:
localStorage.setItem('authToken', token)
localStorage.setItem('userRole', resolvedRole)

// Cleared on 401 by apiClient interceptor:
localStorage.removeItem('authToken')
localStorage.removeItem('userRole')
```

**No Context/Redux for auth state** — only a custom hook reading localStorage directly. `App.jsx` uses `useAuthState()` at the top level and passes `authenticate` callback down to `Login`.

### Token storage
- **`localStorage`** — susceptible to XSS but consistent with existing architecture
- Token attached as `Authorization: Bearer <token>` by `apiClient.js` request interceptor
- No httpOnly cookie mechanism

### Login component (Login.jsx)
- Fields: `username`, `password`, `role` (select: OWNER, TENANT, CLEANER, ADMIN)
- POSTs to `/users/login`
- On success: stores `authToken` + `userRole` in localStorage, calls `onAuthenticated(role)`, navigates to role dashboard
- Subscription recovery: if `subscriptionStatus` is not ALLOWED, redirects OWNER to `/owner/subscription/recover`
- No MFA step exists

### API interceptors (apiClient.js)
- 401 → clear localStorage + redirect to `/login` (except during login itself)
- 402 + `subscriptionStatus` → redirect to `/owner/subscription/recover`
- 503 + `maintenanceMode` → redirect to `/maintenance`

### UI components used in auth
- `AuthLayout` — wrapper for auth pages
- `FormInput` — input with label + error
- `FormSelect` — select with label + error
- `Button` — button with loading state
- `Alert` — success/error inline alerts
- All use Tailwind CSS classes

### Existing frontend tests
- `EarlySettlementRequestModal.test.jsx`
- `ExtensionRequestModal.test.jsx`
- `SettlementSummary.test.jsx`
- `SettlementTransactionModal.test.jsx`
- No auth/login tests

---

## 15. Additional Observations

### EncryptionService
**File:** `src/main/java/com/krunity/HostelManagment/service/EncryptionService.java`

Already implements AES-256-GCM with random IV. Key sourced from:
```java
@Value("${payment.razorpay.encryption.key:${app.encryption.key:}}")
```
This same service can be reused for encrypting TOTP secrets. MFA encryption key config should use `app.mfa.totp.encryption-key` as a separate property to allow independent rotation.

### CashPaymentOtpService — OTP pattern to reuse
- Generates 6-digit numeric OTP via `SecureRandom`
- Hashes with `BCrypt` via injected `PasswordEncoder`
- Stores hash + expiry in DB (`CashPaymentOtp` entity)
- Verifies with `passwordEncoder.matches(otp, hash)`
- Dev mode returns hardcoded `123456` (guarded by `@Value("${app.isDev}")`)
- SMS delivery via `NotificationService.sendCashPaymentOtp()`

This exact pattern should be replicated for email/SMS OTP in MFA.

### QR Code Utils
**File:** `src/main/java/com/krunity/HostelManagment/util/QrCodeUtils.java` (name inferred from `util/` directory listing)  
ZXing is present in pom.xml. QR codes are used for agreement activation. The same infrastructure can generate TOTP enrollment QR codes (otpauth:// URI format).

### UserContact model
There is a `UserContact.java` in the model package listing but was not accessible — may be a deleted class from the build cache.

### MongoDB usage
- `Agreement` is a MongoDB document (`@Document(collection = "agreements")`)
- All other core entities (User, Role, Room, etc.) are PostgreSQL JPA entities
- MFA tables should be PostgreSQL (JPA) for transactional consistency

---

## 16. Conclusions and Recommendations

### Architecture decisions for MFA

#### A. MFA state storage
Add MFA fields to the `User` entity **or** create a separate `UserMfa` entity (recommended for separation of concerns). Given the existing pattern, adding a `UserMfa` @Entity is cleaner. New columns on `users` should be done via Flyway `V1_9__add_mfa_columns_to_users.sql`.

#### B. TOTP secret encryption
Reuse the existing `EncryptionService` (AES-256-GCM). Add a dedicated config key `app.mfa.totp.encryption-key` and inject it into `EncryptionService` or create a `MfaEncryptionService` extending the same pattern.

#### C. TOTP library
Add `dev.samstevens.totp:totp:1.7.1` to pom.xml. It is MIT-licensed, supports RFC 6238, works with Java 17+, and produces otpauth:// URIs compatible with Google/Microsoft Authenticator.

#### D. Email OTP delivery
Since the User entity has **no email field**, Email OTP for MFA should be delivered via SMS (`phoneNumber` field using existing Twilio/SMS infrastructure). Alternatively, add an optional `email` column to `users` via Flyway and make SMS the fallback. The request calls it "Email OTP" but the infrastructure points to SMS as the primary delivery channel.

#### E. MFA challenge token
The current `JwtUtils.generateToken(String subject)` produces generic tokens. For the MFA challenge token (step 4 in the two-stage flow), add `generateMfaChallengeToken(String subject)` to `JwtUtils` that injects a `mfa_pending: true` claim and a short expiry (e.g., 5 minutes). The `JwtFilter` must check for this claim and reject challenge tokens from accessing normal protected APIs.

#### F. No refresh tokens
There is no refresh token mechanism to worry about. MFA cannot be bypassed via refresh.

#### G. Rate limiting
No rate limiting exists. Spring Boot's built-in mechanisms should be used for MFA OTP endpoint rate limiting (e.g., in-memory AtomicInteger per IP + Guava RateLimiter, or a simple `@Component` attempt-counter).

#### H. Recovery codes
Should be hashed with BCrypt (same `PasswordEncoder` bean already in use) and stored in a `mfa_recovery_codes` table managed by a new Flyway migration.

#### I. Frontend — MFA challenge route
Add a `/mfa-verify` route to `App.jsx` (public, but only accessible after Stage 1 login succeeds). After Stage 1, store the MFA challenge token in `sessionStorage` (not localStorage), navigate to `/mfa-verify`. On Stage 2 success, move the real access token to `localStorage` and proceed.

#### J. Java version
The `pom.xml` declares `<java.version>17</java.version>`. The request mentions Java 21. Before adding any Java 21-specific language features (e.g., records pattern matching, virtual threads), confirm the runtime. All recommended libraries (jjwt 0.11.5, totp 1.7.1, ZXing 3.5.2) work on Java 17.

#### K. `ddl-auto: update` vs Flyway
The main schema is managed by Hibernate `ddl-auto: update`. New `@Entity` classes (e.g., `UserMfa`, `MfaRecoveryCode`, `MfaOtpChallenge`) will be auto-created by Hibernate. However, for adding columns to the existing `users` table (e.g., `mfa_enabled` flag), a Flyway migration (`V1_9__`) is safer and more reproducible than relying on Hibernate alter-table.

#### L. Existing OTP security gap
`CashPaymentOtpService.generateOtp()` returns `"123456"` when `isDev=true`. MFA OTP must never use hardcoded dev values — always use `SecureRandom` and log a warning in dev mode only.

---

## File Reference Quick-Index

| Concern | File |
|---------|------|
| Security filter chain | `security/SecurityConfig.java` |
| JWT generation/validation | `security/JwtUtils.java` |
| JWT request filter | `security/JwtFilter.java` |
| UserDetails wrapper | `security/CustomUserDetails.java` |
| UserDetailsService | `security/UserDetailsServiceImpl.java` |
| Subscription filter | `security/SubscriptionAccessFilter.java` |
| Maintenance filter | `security/MaintenanceModeFilter.java` |
| Login endpoint | `controller/UserController.java` → `POST /users/login` |
| Login service logic | `service/UserService.java` → `loginUser()` |
| Password reset | `controller/PasswordResetController.java`, `service/PasswordResetService.java` |
| User entity | `model/User.java` |
| Role entity | `model/Role.java` |
| AES-256-GCM encryption | `service/EncryptionService.java` |
| OTP generation pattern | `service/CashPaymentOtpService.java` |
| Email/SMS notifications | `service/NotificationService.java` |
| SMS service | `service/SmsService.java` |
| Exception handling | `exception/GlobalExceptionHandler.java` |
| Login DTO in | `dto/LoginRequest.java` |
| Login DTO out | `dto/LoginResponse.java` |
| User DTO out | `dto/UserResponse.java` |
| Security utilities | `util/SecurityUtils.java` |
| Frontend login | `HostelManagement_Frontend/src/pages/Auth/Login.jsx` |
| Frontend auth state | `HostelManagement_Frontend/src/hooks/useAuthState.js` |
| Frontend HTTP client | `HostelManagement_Frontend/src/services/apiClient.js` |
| Frontend auth service | `HostelManagement_Frontend/src/services/authService.js` |
| Frontend route guard | `HostelManagement_Frontend/src/components/ProtectedRoute.jsx` |
| Frontend routing | `HostelManagement_Frontend/src/App.jsx` |
| DB migrations | `src/main/resources/db/migration/V1_7__*.sql`, `V1_8__*.sql` |
| Roles seed data | `src/main/resources/data.sql` |
| Build config | `HostelManagment_Backend/pom.xml` |
| App config | `src/main/resources/application.properties` (active) |
| App config supplemental | `src/main/resources/application.yml` |
