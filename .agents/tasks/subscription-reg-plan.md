# Implementation Plan: Owner Registration + Subscription Creation Flow

## Project Context
- **Project Type**: Spring Boot 3.5.9 + PostgreSQL/MongoDB
- **Build**: Maven (mvn clean install, mvn spring-boot:run)
- **Architecture**: Layered (controller → service → repository)
- **Key Pattern**: Services are transactional, repositories use JPA, validation via Jakarta annotations

## Design Decisions

### 1. DTO Strategy
**Decision**: Create dedicated DTOs for owner registration instead of reusing CreateUserRequest.
**Rationale**: Owner registration requires additional fields (versionId, billingCycle) and must return subscription status + payment details. Separating concerns keeps the registration flow distinct from generic user creation and allows frontend to pre-select plans non-editably.

### 2. Service Layer Split
**Decision**: Add new methods to SubscriptionService (registerOwnerWithSubscription, createSubscriptionFromRegistration) rather than creating a new service.
**Rationale**: Keeps subscription logic in one place. SubscriptionService already has all necessary dependencies and context about plans/versions. SubscriptionPaymentService remains focused on payment-triggered transitions (handleSubscriptionPaymentSuccess).

### 3. Login Response Change
**Decision**: Introduce LoginResponse DTO to replace plain String token return. Include subscriptionStatus and paymentRequired fields.
**Rationale**: Frontend needs to know if subscription is PENDING_PAYMENT to redirect to payment page. Returning 200 (not 401/402) allows login to succeed; frontend then routes based on subscriptionStatus. This aligns with task requirement: "PENDING_PAYMENT is NOT a blocker at login."

### 4. Public Endpoint for Registration
**Decision**: Add new public endpoint at `/api/subscriptions/register` (separate from authenticated `/api/owner/subscription/*` endpoints).
**Rationale**: New owner doesn't have a token yet. New endpoint is permit-all in SecurityConfig. Existing authenticated endpoints remain under `/api/owner/subscription/`.

### 5. Payment Order Naming Convention
**Decision**: Receipt ID for subscription payments: "SUB-" + first 32 chars of versionId (hyphens removed).
**Rationale**: Distinguishes subscription payments from agreement ("AGR-") and installment ("I-") payments. Stays within Razorpay's 40-character receipt limit.

### 6. Subscription Status at Registration
**Decision**: FREE plan → status=ACTIVE, pricePaid=0, autoRenew=true, endDate=null. PAID with trialDays > 0 → status=TRIAL, pricePaid=0, trialStartedAt/trialEndsAt set. PAID with trialDays=0 → status=PENDING_PAYMENT, pricePaid=0.
**Rationale**: Follows the flow diagram and existing SubscriptionStatus enum. Allows frontend to show different UI based on status.

---

## Implementation Plan

### Phase 1: DTOs

- [ ] 1. Create `dto/OwnerRegistrationRequest.java`
      Fields: displayName, username, password, phoneNumber, versionId (UUID), billingCycle (String: MONTHLY/ANNUAL).
      Reuse validation annotations from CreateUserRequest (@NotBlank, @Pattern, @Size for password/username/phone).
      Files: `dto/OwnerRegistrationRequest.java`
      Verify: Compile with `mvn clean compile` — no errors.

- [ ] 2. Create `dto/OwnerRegistrationResponse.java`
      Fields: userId (UUID), username (String), subscriptionStatus (String), paymentRequired (boolean), orderId (String, nullable), razorpayKey (String, nullable), nextStep (String: DASHBOARD/PAYMENT/TRIAL_ACTIVE).
      Builder pattern with Lombok.
      Files: `dto/OwnerRegistrationResponse.java`
      Verify: Compile with `mvn clean compile` — no errors.

- [ ] 3. Create `dto/CreateSubscriptionPaymentOrderRequest.java`
      Fields: versionId (UUID, required), billingCycle (String: MONTHLY/ANNUAL, required), couponCode (String, optional).
      Include @Valid and @NotNull annotations.
      Files: `dto/CreateSubscriptionPaymentOrderRequest.java`
      Verify: Compile with `mvn clean compile` — no errors.

- [ ] 4. Create `dto/VerifySubscriptionPaymentRequest.java`
      Fields: orderId (String), paymentId (String), signature (String), versionId (UUID), billingCycle (String).
      Include @NotBlank and @Valid annotations.
      Files: `dto/VerifySubscriptionPaymentRequest.java`
      Verify: Compile with `mvn clean compile` — no errors.

- [ ] 5. Create `dto/LoginResponse.java`
      Fields: token (String), subscriptionStatus (String, nullable), paymentRequired (boolean).
      Include Lombok @Data @Builder.
      Files: `dto/LoginResponse.java`
      Verify: Compile with `mvn clean compile` — no errors.

### Phase 2: Service Enhancements

- [ ] 6. Add methods to `service/SubscriptionService.java`: registerOwnerWithSubscription, createSubscriptionFromRegistration
      - `registerOwnerWithSubscription(OwnerRegistrationRequest)` @Transactional: Validate username/phone uniqueness, hash password, create User (ROLE=OWNER), call cashPaymentOtpService.seedDefaults, then call createSubscriptionFromRegistration. Return OwnerRegistrationResponse.
      - `createSubscriptionFromRegistration(User owner, SubscriptionPlanVersion version, String billingCycle)`: Determine FREE/TRIAL/PENDING_PAYMENT, build OwnerSubscription with appropriate status/dates, save, log audit. Return the subscription.
      Files: `service/SubscriptionService.java`
      Verify: Compile with `mvn clean compile` — no errors. Existing tests for other SubscriptionService methods still pass (run `mvn test -Dtest=SubscriptionServiceTest`).

- [ ] 7. Add method to `service/PaymentService.java`: createSubscriptionPaymentOrder
      - `createSubscriptionPaymentOrder(long amountInRupees, String currency, UUID ownerId, UUID versionId)`: Fetch version, call getPaymentGatewayForOwner(ownerId), build CreateOrderRequest with receipt "SUB-" + versionId (no hyphens, first 32 chars), call gateway.createOrder, return response.
      Files: `service/PaymentService.java`
      Verify: Compile with `mvn clean compile` — no errors.

- [ ] 8. Add method to `service/PaymentService.java`: verifySubscriptionPayment
      - `verifySubscriptionPayment(VerifySubscriptionPaymentRequest request, UUID ownerId)`: Fetch gateway via getPaymentGatewayForOwner, call gateway.verifyPayment, on success call SubscriptionPaymentService.handleSubscriptionPaymentSuccess passing orderId + versionId + billingCycle + owner info.
      Files: `service/PaymentService.java`
      Verify: Compile with `mvn clean compile` — no errors.

- [ ] 9. Enhance `service/SubscriptionPaymentService.java`: handleSubscriptionPaymentSuccess to support PENDING_PAYMENT transition
      - If existing subscription with status=PENDING_PAYMENT found for ownerId, transition it to ACTIVE: set startDate=now, endDate=now+billingCycle, billingPeriod dates, nextRenewalDate, pricePaid from payment, lock version, initialize features, log audit.
      - If no PENDING_PAYMENT subscription exists, create new ACTIVE subscription (existing logic).
      Files: `service/SubscriptionPaymentService.java`
      Verify: Compile with `mvn clean compile` — no errors.

### Phase 3: Security & Controller Updates

- [ ] 10. Update `security/SecurityConfig.java`: Add permit-all for `/api/subscriptions/register`
       In filterChain authorizeHttpRequests, add `.requestMatchers("/api/subscriptions/register").permitAll()` before `.anyRequest().authenticated()`.
       Files: `security/SecurityConfig.java`
       Verify: Compile with `mvn clean compile` — no errors.

- [ ] 11. Update `service/UserService.java`: Modify loginUser method to return LoginResponse and allow PENDING_PAYMENT login
       - Change return type from String to LoginResponse.
       - Fetch subscription via subscriptionService.checkAccess(user.getUserId()).
       - If status is PAYMENT_REQUIRED (mapped from PENDING_PAYMENT), generate token and return LoginResponse with subscriptionStatus="PENDING_PAYMENT", paymentRequired=true.
       - For all other non-allowed statuses (EXPIRED, CANCELLED, SUSPENDED, GRACE_PERIOD_EXPIRED, TRIAL_EXPIRED, NO_SUBSCRIPTION), throw SubscriptionRequiredException.
       - For ALLOWED status, return LoginResponse with subscriptionStatus="ACTIVE", paymentRequired=false.
       Files: `service/UserService.java`
       Verify: Compile with `mvn clean compile` — no errors.

- [ ] 12. Update `controller/UserController.java`: Update login endpoint to return LoginResponse
       - Change `@PostMapping("/login")` return from `Map.of("token", token)` to new LoginResponse(token, subscriptionStatus, paymentRequired).
       - Update exception handling to catch SubscriptionRequiredException and return 402 with appropriate message.
       Files: `controller/UserController.java`
       Verify: Compile with `mvn clean compile` — no errors.

### Phase 4: New Controller Endpoints

- [ ] 13. Add new endpoints to `controller/OwnerSubscriptionController.java`
       - `POST /api/subscriptions/register` (public, no auth): Accept OwnerRegistrationRequest, call subscriptionService.registerOwnerWithSubscription, return OwnerRegistrationResponse. Include @Transactional.
       - `POST /api/owner/subscription/create-payment-order` (OWNER auth): Accept CreateSubscriptionPaymentOrderRequest, fetch version, calculate amount based on billingCycle, call paymentService.createSubscriptionPaymentOrder, return CreateOrderResponse.
       - `POST /api/owner/subscription/verify-payment` (OWNER auth): Accept VerifySubscriptionPaymentRequest, get current user ID, call paymentService.verifySubscriptionPayment(request, userId), return VerifyPaymentResponse.
       Files: `controller/OwnerSubscriptionController.java`
       Verify: Compile with `mvn clean compile` — no errors. Existing controller tests still pass (if they exist).

### Phase 5: Integration & Verification

- [ ] 14. Run full build and test suite
       - Execute `mvn clean install` to compile, run all tests, and build.
       - Verify no compilation errors.
       - Verify no test failures (or document any pre-existing failures).
       - Check that JAR builds successfully.
       Files: (all touched files)
       Verify: Build completes with `[INFO] BUILD SUCCESS`. If tests fail, investigate and fix before proceeding.

- [ ] 15. Manual integration test (local dev environment)
       - Start Spring Boot application: `mvn spring-boot:run` or run from IDE.
       - Test registration: POST to `/api/subscriptions/register` with valid OwnerRegistrationRequest (FREE plan versionId). Expect 201 with OwnerRegistrationResponse containing userId, subscriptionStatus="ACTIVE".
       - Test PENDING_PAYMENT flow: POST with PAID plan (no trial). Expect 201 with paymentRequired=true, orderId present.
       - Test login with PENDING_PAYMENT: POST to `/users/login` with registered owner. Expect 200 with LoginResponse, subscriptionStatus="PENDING_PAYMENT", token present.
       - Test payment verification: POST to `/api/owner/subscription/verify-payment` with valid Razorpay signature. Expect 200 with verified status and subscription transition to ACTIVE.
       Files: (N/A — manual testing)
       Verify: All flows complete without errors. Subscription records created in database with correct status/dates.

---

## Key Files Summary

| File | Action | Status |
|------|--------|--------|
| `dto/OwnerRegistrationRequest.java` | CREATE | Pending |
| `dto/OwnerRegistrationResponse.java` | CREATE | Pending |
| `dto/CreateSubscriptionPaymentOrderRequest.java` | CREATE | Pending |
| `dto/VerifySubscriptionPaymentRequest.java` | CREATE | Pending |
| `dto/LoginResponse.java` | CREATE | Pending |
| `service/SubscriptionService.java` | MODIFY | Pending |
| `service/PaymentService.java` | MODIFY | Pending |
| `service/SubscriptionPaymentService.java` | MODIFY | Pending |
| `service/UserService.java` | MODIFY | Pending |
| `security/SecurityConfig.java` | MODIFY | Pending |
| `controller/UserController.java` | MODIFY | Pending |
| `controller/OwnerSubscriptionController.java` | MODIFY | Pending |

---

## Dependency Ordering

- Phase 1 (DTOs) must complete before Phase 2 (services use DTOs in method signatures).
- Phase 2 (services) must complete before Phase 3 (UserService uses updated PaymentService).
- Phase 3 & 4 (Security, Controllers) can proceed in parallel after Phase 2.
- Phase 5 (Integration) validates all phases combined.

---

## Testing Strategy

- Unit tests for SubscriptionService.registerOwnerWithSubscription: verify subscription created with correct status based on plan type.
- Unit tests for PaymentService.createSubscriptionPaymentOrder: verify receipt ID format, amount calculation for MONTHLY vs ANNUAL.
- Unit tests for UserService.loginUser: verify PENDING_PAYMENT allows login with token, other blocked statuses throw exception.
- Integration tests: E2E flow from registration through payment verification.
- Manual testing: Verify Razorpay payment gateway integration works end-to-end.

---

## Known Gaps & Assumptions

1. **Razorpay Integration**: Assumed PaymentGateway interface and OwnerRazorpayGateway are available. If owner has no Razorpay config, fallback to defaultPaymentGateway is used for subscription payments.

2. **Feature Initialization**: initializeOwnerFeatures and initializeFeatureUsage methods in SubscriptionPaymentService are stubs pending feature model finalization. Payment verification will still work; feature tracking will be added separately.

3. **Coupon/Discount Support**: CreateSubscriptionPaymentOrderRequest includes couponCode field but discount logic not implemented. Can be added in a follow-up task.

4. **Idempotency**: Assumed Razorpay handles duplicate payment verification idempotently (orders are unique per owner+version combo).

5. **Email Notifications**: No email/SMS notification on registration or payment success. Can be added via post-payment hook if needed.

---

## Rollback Plan

If issues arise after deployment:

1. **Registration Failures**: Ensure versionId validation and uniqueness checks pass. If stuck subscriptions exist, admin can deactivate via AdminSubscriptionPlanService.
2. **Payment Verification Failures**: Verify Razorpay signature verification is correct. Check receipt ID format matches gateway's expectation.
3. **Login Failures**: Ensure LoginResponse JSON serialization doesn't break existing frontend. If needed, temporarily return legacy `{ "token": "..." }` format via compatibility endpoint.

---

## Sign-Off

This plan is ready for implementation. All items are concrete, ordered by dependency, and verifiable. Follow each item sequentially, running verification commands at each phase checkpoint.
