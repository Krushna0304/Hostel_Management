package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.Mapper.AgreementMapper;
import com.krunity.HostelManagment.dto.*;
import com.krunity.HostelManagment.enums.*;
import com.krunity.HostelManagment.exception.InternalServerErrorException;
import com.krunity.HostelManagment.model.Agreement;
import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.model.*;
import com.krunity.HostelManagment.repository.*;
import com.krunity.HostelManagment.util.ApplicationContext;
import com.krunity.HostelManagment.util.QrCodeGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AgreementService {

        private final AgreementRepository agreementRepository;
        private final RoomRepository roomRepository;
        private final PaymentTypeRepository paymentTypeRepository;
        private final TransactionRepository transactionRepository;
        private final TenantPaymentPlanRepository paymentPlanRepository;

        private final AllotmentService allotmentService;
        private final BusinessNotificationService businessNotificationService;

        private final UserService userService;
        private final PasswordResetService passwordResetService;

        private final PaymentScheduleService paymentScheduleService;
        private final PaymentService paymentService; // 1 method
        private final PaymentCalculationService paymentCalculationService;
        private final CashPaymentOtpService cashPaymentOtpService;

        private final RoomAgreementPlanService roomAgreementPlanService; //2 methods
        private final RoomAvailabilityService roomAvailabilityService;




 private static final int QR_TOKEN_EXPIRY_HOURS = 72; // 3 days


//    Service methods used by controllers
    public QrCodeResponse getQRCodeImage(String token)
    {
        Optional<Agreement> agreementOpt = validateQrToken(token);

        if (agreementOpt.isEmpty()) {
            throw new NotFoundException("Agreement not found with QR token: " + token);
        }

        Agreement agreement = agreementOpt.get();
        try {
            String frontendUrl = "https://hostel-management-dashboard.onrender.com";
            String activationUrl = frontendUrl + "/tenant/activate?token=" + agreement.getQrToken();
            String qrCodeBase64 = QrCodeGenerator.generateQrCodeBase64(activationUrl);

            QrCodeResponse response = new QrCodeResponse();
            response.setQrCodeBase64(qrCodeBase64);
            response.setActivationUrl(activationUrl);
            response.setQrToken(agreement.getQrToken());

            return response;
        } catch (Exception e) {
            throw new InternalServerErrorException("Error generating QR code image");
        }
    }
    public AgreementResponse getAgreementByQrToken(String token)
    {
        Optional<Agreement> agreementOpt = validateQrToken(token);

        if (agreementOpt.isEmpty()) {
            throw new NotFoundException("Agreement not found with QR token: " + token);
        }

        Agreement agreement = agreementOpt.get();

        AgreementResponse response = AgreementMapper.toResponse(agreement);

        allotmentService.findByNewAgreementId(agreement.getId()).ifPresent(request -> {
            response.setActivationPayableAmount(request.getTotalAmount());
            response.setPreviousAgreementRefundableCredit(request.getPreviousAgreementRefundableAmount());
        });
        return response;
    }

    @Transactional
    public QrActivationResponse createRoomAgreement(CreateRoomAgreementRequest request){
    // --- Validate room exists and is of type PG_ROOM ---
    roomAvailabilityService.getRoomByIdAndType(request.getRoomId(),RoomType.PG_ROOM);

    // --- Validate plan exists and is of type PG_ROOM ---
    RoomAgreementPlan planSnapshot = roomAgreementPlanService.getPlanByIdAndType(request.getPlanId(),PlanType.PG_ROOM);

    // Create agreement with plan snapshot
    Agreement agreement = enrichEntityWithPlanSnapshot((CreateFlatAgreementRequest) request, planSnapshot,AgreementType.PG_ROOM);
    Agreement created = createAgreement(agreement);

    // Mark plan as in use
    roomAgreementPlanService.markPlanAsInUse(request.getPlanId());

    // --- Build and return QR activation response ---
    return buildQrActivationResponse(created);
}

    @Transactional
    public QrActivationResponse createFlatAgreement(CreateFlatAgreementRequest request) {
        // --- Validate room exists and is of type FLAT ---
        roomAvailabilityService.getRoomByIdAndType(request.getRoomId(),RoomType.FLAT);

        // --- Validate co-tenant count based on date-aware availability ---
        List<String> coTenantNames = validateAndGetCoTenants(request);

        // --- Validate plan exists and is of type FLAT ---
        RoomAgreementPlan plan = roomAgreementPlanService.getPlanByIdAndType(request.getPlanId(), PlanType.FLAT);

        // Create agreement with plan snapshot
        Agreement agreement = enrichEntityWithPlanSnapshot(request, plan,AgreementType.FLAT);
        Agreement created = createAgreement(agreement);

        created.setCoTenantNames(coTenantNames);

        // Mark plan as in use
        roomAgreementPlanService.markPlanAsInUse(request.getPlanId());

        // --- Build and return QR activation response ---
        return buildQrActivationResponse(created);
    }

    public List<AgreementResponse> getMyTenantAgreements(UUID tenantId) {
        // Find all agreements for this tenant
        List<Agreement> agreements = agreementRepository.findByUserId(tenantId);

        return agreements.stream()
                .sorted(java.util.Comparator
                        .comparing(Agreement::getStartDate,
                                java.util.Comparator.nullsLast(java.util.Comparator.reverseOrder()))
                        .thenComparing(Agreement::getCreatedAt,
                                java.util.Comparator.nullsLast(java.util.Comparator.reverseOrder())))
                .map(agreement -> {
                    AgreementResponse response = AgreementMapper.toResponse(agreement);
                    response.setRefundableAmount(paymentCalculationService
                            .calculatePaymentBreakdown(agreement.getPlanSnapshot())
                            .getAgreementTimeRefundable());
                    if (agreement.getRoomId() != null) {
                        roomRepository.findById(agreement.getRoomId())
                                .map(Room::getRoomNumber)
                                .ifPresent(response::setRoomNumber);
                    }
                    return response;
                })
                .collect(java.util.stream.Collectors.toList());
    }

    @Transactional
    public AcceptAgreementResponse activateAgreement(String agreementId, AcceptAgreementRequest request) {
        Agreement agreement = agreementRepository.findById(agreementId)
                .orElseThrow(() -> new NotFoundException("Agreement not found with ID: " + agreementId));

        // Validate QR token is not used
        if (agreement.getQrUsed() != null && agreement.getQrUsed()) {
            throw new IllegalStateException("Agreement QR token has already been used");
        }

        // Validate token is not expired
        if (agreement.getQrExpiry() != null && agreement.getQrExpiry().isBefore(Instant.now())) {
            throw new IllegalStateException("Agreement QR token has expired");
        }

        // Validate status
        if (agreement.getStatus() != AgreementStatus.PENDING_TENANT_ACTION) {
            throw new IllegalStateException("Agreement is not in PENDING_TENANT_ACTION status");
        }

        // Verify OTP for cash payment
        if (request.getPaymentMode() == TransactionMode.CASH) {
            if (request.getOtp() == null || request.getOtp().trim().isEmpty()) {
                throw new IllegalStateException("OTP is required for cash payment");
            }
            boolean isOtpValid = cashPaymentOtpService.verifyOtp(agreementId, request.getOtp());
            if (!isOtpValid) {
                throw new IllegalStateException("Invalid or expired OTP");
            }
        }

        // Verify Razorpay signature for online payment
        if (request.getPaymentMode() == TransactionMode.ONLINE) {
            if (request.getRazorpayOrderId() == null || request.getRazorpayPaymentId() == null || request.getRazorpaySignature() == null) {
                throw new IllegalStateException("Razorpay payment details (orderId, paymentId, signature) are required for online payment");
            }
            com.krunity.HostelManagment.dto.VerifyPaymentRequest verifyRequest =
                    new com.krunity.HostelManagment.dto.VerifyPaymentRequest();
            verifyRequest.setOrderId(request.getRazorpayOrderId());
            verifyRequest.setPaymentId(request.getRazorpayPaymentId());
            verifyRequest.setSignature(request.getRazorpaySignature());
            verifyRequest.setAgreementId(agreementId);

            com.krunity.HostelManagment.dto.VerifyPaymentResponse verifyResponse =
                    paymentService.verifyAgreementPayment(verifyRequest);

            if (!verifyResponse.isVerified()) {
                throw new IllegalStateException("Online payment verification failed: " + verifyResponse.getMessage());
            }
        }

        // Get user
        User tenant = userService.getUserById(agreement.getUserId());

        // Create payment artifacts. An extension is accepted through this same
        // endpoint, but it must create a linked extension allotment rather than
        // being discarded by the normal "tenant already has an allotment" guard.
        Optional<ExtendAllotmentRequest> extensionRequest =
                allotmentService.findByNewAgreementId(agreementId);
        TenantPaymentPlan paymentPlan = createPaymentPlan(agreement, tenant);
        Transaction transaction = processPayment(agreement, tenant, paymentPlan, request,
                extensionRequest.orElse(null));
        if (extensionRequest.isPresent()) {
            allotmentService.createExtensionRoomAllotment(extensionRequest.get(), paymentPlan, transaction);
        } else {
            allotmentService.createRoomAllotment(agreement, tenant, paymentPlan, transaction);
        }

        // Generate installment schedule with activation transaction link
        paymentScheduleService.generateSchedule(paymentPlan, agreement.getPlanSnapshot(), transaction);

        // Update agreement
        // A signed extension must not replace the current agreement until that
        // agreement's settlement payment has completed.
        agreement.setStatus(extensionRequest.isPresent()
                ? AgreementStatus.PENDING_PREVIOUS_SETTLEMENT
                : AgreementStatus.ACTIVE);
        agreement.setQrUsed(true);
        agreement.setIsAccepted(true);
        agreement.setActivatedAt(Instant.now());

        // Activate user account
        tenant.setActive(true);
        userService.saveUser(tenant);

        // Generate password reset token for tenant to set password — returned to frontend
        String resetToken = passwordResetService.generatePasswordResetToken(tenant.getUserId());

        Agreement savedAgreement = agreementRepository.save(agreement);

        extensionRequest.ifPresent(requestRecord -> {
            requestRecord.updateStatus(ExtendAllotmentStatus.AGREEMENT_CREATED);
            if (agreement.getStartDate() != null && !agreement.getStartDate().isAfter(LocalDate.now())) {
                requestRecord.updateStatus(ExtendAllotmentStatus.ACTIVE);
            }
            allotmentService.save(requestRecord);
        });

        // Resolve hostel and room info for SMS context
        String hostelName = "N/A";
        String roomNumber = "N/A";
        if ((agreement.getType() == AgreementType.PG_ROOM) && agreement.getRoomId() != null) {
            try {
                Optional<Room> room = roomAvailabilityService.getRoomByIdWithOptional(agreement.getRoomId());
                if (room.isPresent()) {
                    roomNumber = room.get().getRoomNumber();
                    if (room.get().getHostel() != null) {
                        hostelName = room.get().getHostel().getHostelName();
                    }
                }
            } catch (Exception ignored) { }
        }

        // Notify owner — SMS with tenant name, hostel, room, plan, rent
        User owner = getOwnerForAgreement(agreement);
        businessNotificationService.sendAgreementAcceptedNotification(savedAgreement, owner, hostelName, roomNumber);
        businessNotificationService.sendAgreementActivatedSmsToTenant(savedAgreement, tenant, hostelName, roomNumber);
        // Attach reset token to agreement transiently so controller can pass it to frontend
        savedAgreement.setPasswordResetToken(resetToken);

        return AgreementMapper.toAcceptResponse(savedAgreement);

    }

    @Transactional
    public AgreementResponse rejectAgreement(String agreementId) {
        Agreement agreement = agreementRepository.findById(agreementId)
                .orElseThrow(() -> new NotFoundException("Agreement not found with ID: " + agreementId));

        if (agreement.getStatus() != AgreementStatus.PENDING_TENANT_ACTION) {
            throw new IllegalStateException("Agreement cannot be rejected in current status");
        }

        agreement.setStatus(AgreementStatus.REJECTED);
        agreement.setQrUsed(true); // Mark QR as used even if rejected

        return AgreementMapper.toResponse(agreementRepository.save(agreement));
    }

    @Transactional
    public List<AdminAgreementMonitoringDto> listAllAgreements() {
        var agreements = agreementRepository.findAll();
        var userIds = agreements.stream().map(Agreement::getUserId).filter(Objects::nonNull).collect(Collectors.toSet());
        agreements.stream().map(Agreement::getOwnerId).filter(Objects::nonNull).forEach(userIds::add);
        var roomIds = agreements.stream().map(Agreement::getRoomId).filter(Objects::nonNull).collect(Collectors.toSet());

        Map<UUID, User> users = userService.getUsersByIds(new ArrayList<>(userIds)).stream()
                .collect(Collectors.toMap(User::getUserId, Function.identity()));
        Map<UUID, Room> rooms = roomAvailabilityService.getAllRoomsByIds(new ArrayList<>(roomIds)).stream()
                .collect(Collectors.toMap(Room::getRoomId, Function.identity()));

        return agreements.stream().map(agreement -> {
            User tenant = users.get(agreement.getUserId());
            User owner = users.get(agreement.getOwnerId());
            Room room = rooms.get(agreement.getRoomId());
            String hostelName = room != null && room.getHostel() != null ? room.getHostel().getHostelName() : null;
            String roomNumber = room != null ? room.getRoomNumber() : null;
            return new AdminAgreementMonitoringDto(
                    agreement.getId(), agreement.getType(), agreement.getStatus(), agreement.getOwnerId(),
                    owner == null ? null : owner.getDisplayName(), agreement.getUserId(),
                    tenant == null ? null : tenant.getDisplayName(), tenant == null ? null : tenant.getPhoneNumber(),
                    hostelName, roomNumber, agreement.getStartDate(), agreement.getEndDate(), agreement.getRent(),
                    agreement.getDeposit(), agreement.getCreatedAt(), agreement.getActivatedAt());
        }).toList();
    }
    public List<AgreementResponse> getAllAgreementsResponses(){
        List<Agreement> agreements = getAllAgreements();
        return  agreements.stream()
                .map(this::toAgreementResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public List<AgreementCardResponse> getAgreementCardResponses(){
        List<Agreement> agreements = getAllAgreements();
        return agreements.stream()
                .map(this::toCardResponse)
                .collect(Collectors.toList());
    }

    public AgreementResponse getAgreementResponseById(String id)
    {
        Optional<Agreement> agreementOpt = getAgreementById(id);
        if (agreementOpt.isEmpty()) {
            throw new NotFoundException("Agreement not found with ID: " + id);
        }
        Agreement agreement = agreementOpt.get();
        return toAgreementResponse(agreement);
    }

    public Optional<Agreement> getAgreementById(String agreementId)
    {
        User user = ApplicationContext.getUser();
        if (user != null && user.getRole() != null
                && "TENANT".equalsIgnoreCase(user.getRole().getName())) {
            // A tenant may access only their own agreement. This also supports extension requests.
            return agreementRepository.findById(agreementId)
                    .filter(agreement -> user.getUserId().equals(agreement.getUserId()));
        }
        if (user != null) {
            // Owners may access only agreements belonging to them.
            return agreementRepository.findByIdAndOwnerId(agreementId, user.getUserId());
        }
        return agreementRepository.findById(agreementId);
    }


    //local helper methods

    private AgreementCardResponse toCardResponse(Agreement agreement){
        // Fetch only necessary related entities for card display
        User tenant = userService.getUserByIdDefaultNull(agreement.getUserId());
        Room room = null;
        Floor floor = null;
        Hostel hostel = null;

        try {
            // Fetch tenant details
            if (agreement.getUserId() != null) {
            }

            // Fetch room and related entities
            if (agreement.getRoomId() != null) {
                Optional<Room> roomOpt = roomAvailabilityService.getRoomByIdWithOptional(agreement.getRoomId());
                if (roomOpt.isPresent()) {
                    room = roomOpt.get();
                    floor = room.getFloor();
                    hostel = floor != null ? floor.getHostel() : null;
                }
            }
        } catch (Exception e) {
            // Log error but continue with basic mapping
            log.error("Error fetching agreement card details: {}", e.getMessage());
        }

        return AgreementMapper.toCardResponse(agreement, tenant, room, floor, hostel);
    }

    private String generateQrToken()
    {
        // Generate a secure random token
        return UUID.randomUUID().toString().replace("-", "") +
               Instant.now().toEpochMilli();
    }

    private Transaction processPayment(
            Agreement agreement,
            User tenant,
            TenantPaymentPlan paymentPlan,
            AcceptAgreementRequest request,
            ExtendAllotmentRequest extensionRequest
    ) {
        // Use new payment calculation service
        PaymentCalculationService.PaymentBreakdown breakdown =
            paymentCalculationService.calculatePaymentBreakdown(agreement.getPlanSnapshot());

        // Total activation payment = AT_AGREEMENT charges (deposit + one-time) + first installment
        BigDecimal firstInstallment = BigDecimal.valueOf(paymentPlan.getInstallmentAmount());
        BigDecimal totalAmount = extensionRequest != null
                ? extensionRequest.getTotalAmount()
                : breakdown.getTotalAgreementTime().add(firstInstallment);

        // Fallback to legacy calculation if no plan snapshot
        if (totalAmount.equals(firstInstallment)) {
            totalAmount = resolveBaseRent(agreement)
                    .add(defaultAmount(agreement.getDeposit()))
                    .add(defaultAmount(agreement.getCleaningCharges()))
                    .add(firstInstallment);
        }

        // Get owner (assuming first user with OWNER role or from room's hostel owner)
        User owner = getOwnerForAgreement(agreement);


        // Create transaction
        Transaction transaction = Transaction.builder()
                .planId(paymentPlan)
                .fromUser(tenant)
                .toUser(owner)
                .amount(totalAmount.longValue())
                .mode(request.getPaymentMode())
                .status(TransactionStatus.COMPLETED)
                .reason("Agreement activation payment")
                .otpVerified(request.getPaymentMode() == TransactionMode.CASH && request.getOtp() != null)
                .build();

        return transactionRepository.save(transaction);
    }

    private TenantPaymentPlan createPaymentPlan(Agreement agreement, User tenant)
    {
        // Use new payment calculation service
        PaymentCalculationService.PaymentBreakdown breakdown =
            paymentCalculationService.calculatePaymentBreakdown(agreement.getPlanSnapshot());

        // Create payment plan
        TenantPaymentPlan paymentPlan = new TenantPaymentPlan();
        paymentPlan.setTenant(tenant);
        paymentPlan.setPaymentType(resolvePaymentType(agreement));
        paymentPlan.setTenantPlanId(buildTenantPlanId(agreement, tenant));
        paymentPlan.setAgreementId(agreement.getId());
        paymentPlan.setPaymentFrequency(resolvePaymentFrequency(agreement));

        // Use new calculation for deposit amount (refundable amount at agreement time)
        paymentPlan.setDepositAmount(breakdown.getAgreementTimeRefundable().longValue());

        // Use new calculation for installment amount
        paymentPlan.setInstallmentAmount(resolveInstallmentAmount(agreement));
        paymentPlan.setStartDate(agreement.getStartDate());
        paymentPlan.setPendingInstallments(resolvePendingInstallments(agreement));
        paymentPlan.setActive(true);

        return paymentPlanRepository.save(paymentPlan);
    }

    private String buildTenantPlanId(Agreement agreement, User tenant)
    {
        String agreementReference = agreement.getId() != null
                ? agreement.getId()
                : UUID.randomUUID().toString();

        return "TPP-" + tenant.getUserId() + "-" + agreementReference;
    }

    private int resolvePendingInstallments(Agreement agreement)
    {
        com.krunity.HostelManagment.model.RoomAgreementPlan snap = agreement.getPlanSnapshot();
        if (isNotFixedDuration(snap)) {
            // For NOT_FIXED: generate installments equal to the minimum stay months upfront
            int minStay = (snap.getDuration().getMinimumStayMonths() != null)
                    ? snap.getDuration().getMinimumStayMonths() : 1;
            return Math.max(minStay, 1);
        }
        if (agreement.getPlanSnapshot() != null
                && agreement.getPlanSnapshot().getPaymentModel() != null
                && agreement.getPlanSnapshot().getPaymentModel().getInstallments() != null) {
            return Math.max(agreement.getPlanSnapshot().getPaymentModel().getInstallments(), 1);
        }

        if (agreement.getPlanSnapshot() != null
                && agreement.getPlanSnapshot().getDuration() != null
                && agreement.getPlanSnapshot().getDuration().getValue() != null) {
            Integer durationValue = agreement.getPlanSnapshot().getDuration().getValue();
            return Math.max(durationValue, 1);
        }

        return 12;
    }

    private long resolveInstallmentAmount(Agreement agreement)
    {
        // Use new payment calculation service
        if (agreement.getPlanSnapshot() != null) {
            PaymentCalculationService.PaymentBreakdown breakdown =
                paymentCalculationService.calculatePaymentBreakdown(agreement.getPlanSnapshot());

            if (breakdown.getInstallmentAmount().compareTo(BigDecimal.ZERO) > 0) {
                int monthsPerInstallment = resolveMonthsPerInstallment(agreement.getPlanSnapshot());
                return breakdown.getInstallmentAmount()
                        .multiply(BigDecimal.valueOf(monthsPerInstallment))
                        .longValue();
            }
        }

        // Fallback to legacy calculation
        if (agreement.getPlanSnapshot() != null
                && agreement.getPlanSnapshot().getRentDetails() != null
                && agreement.getPlanSnapshot().getRentDetails().getMonthlyRent() != null) {
            int monthsPerInstallment = resolveMonthsPerInstallment(agreement.getPlanSnapshot());
            return agreement.getPlanSnapshot().getRentDetails().getMonthlyRent()
                    .multiply(BigDecimal.valueOf(monthsPerInstallment))
                    .longValue();
        }

        if (agreement.getRent() != null) {
            return agreement.getRent().longValue();
        }

        throw new IllegalStateException("Agreement rent is required to create a tenant payment plan");
    }

    private PaymentType resolvePaymentType(Agreement agreement)
    {
        String typeName = resolvePaymentFrequency(agreement).name();
        return paymentTypeRepository.findByTypeNameIgnoreCase(typeName)
                .orElseGet(() -> paymentTypeRepository.save(
                        PaymentType.builder().typeName(typeName).build()
                ));
    }

    private BigDecimal resolveBaseRent(Agreement agreement)
    {
        if (agreement.getRent() != null) {
            return agreement.getRent();
        }

        if (agreement.getPlanSnapshot() != null
                && agreement.getPlanSnapshot().getRentDetails() != null
                && agreement.getPlanSnapshot().getRentDetails().getMonthlyRent() != null) {
            return agreement.getPlanSnapshot().getRentDetails().getMonthlyRent();
        }

        return BigDecimal.ZERO;
    }

    private List<String> validateAndGetCoTenants(CreateFlatAgreementRequest request)
    {
        List<String> coTenantNames = request.getCoTenantNames() != null
                ? request.getCoTenantNames()
                : new ArrayList<>();

        LocalDate startDate = request.getStartDate() != null ? request.getStartDate() : LocalDate.now();
        LocalDate endDate = request.getEndDate() != null ? request.getEndDate() : startDate.plusYears(1);
        int bedsRequired = 1 + coTenantNames.size();
        int availableBeds = roomAvailabilityService.getAvailableBeds(request.getRoomId(), startDate, endDate);

        if (availableBeds < bedsRequired) {
            throw new IllegalArgumentException(String.format(
                    "Room capacity exceeded from %s to %s. Available beds: %d, required: %d (1 primary + %d co-tenants).",
                    startDate, endDate, availableBeds, bedsRequired, coTenantNames.size()));
        }

        int maxCoTenants = availableBeds - 1;
        if (coTenantNames.size() > maxCoTenants) {
            throw new IllegalArgumentException(String.format(
                    "Maximum %d co-tenants allowed for this room from %s to %s (%d beds available, 1 reserved for primary tenant). Provided: %d co-tenants.",
                    maxCoTenants, startDate, endDate, availableBeds, coTenantNames.size()));
        }
        return  coTenantNames;
    }

    private void CheckIsAgreementPossible(Agreement agreement)
    {
        if (agreement.getRoomId() != null
                && agreement.getType() == AgreementType.PG_ROOM || agreement.getType() == AgreementType.FLAT)
        {
            LocalDate startDate = agreement.getStartDate() != null ? agreement.getStartDate() : LocalDate.now();
            LocalDate endDate = agreement.getEndDate() != null ? agreement.getEndDate() : startDate.plusYears(1);
            roomAvailabilityService.validateRoomHasBeds(agreement.getRoomId(), startDate, endDate, 1);
        }
    }

    private BigDecimal defaultAmount(BigDecimal amount)
    {
        return amount != null ? amount : BigDecimal.ZERO;}

    private User getOwnerForAgreement(Agreement agreement)
    {
            // If room agreement, get owner from room's hostel
            if (agreement.getType() == AgreementType.PG_ROOM && agreement.getRoomId() != null) {
                Room room = roomAvailabilityService.getRoomById(agreement.getRoomId());
                return room.getHostel().getOwner();
            }

            // Otherwise, find first user with OWNER role
            return userService.findFirstOwner();
    }

    private  Agreement enrichEntityWithPlanSnapshot(CreateFlatAgreementRequest request,
            RoomAgreementPlan planSnapshot,AgreementType agreementType)
    {
        Agreement.AgreementBuilder builder = Agreement.builder()
                .type(agreementType)
                .userId(request.getUserId())
                .roomId(request.getRoomId())
                .planId(request.getPlanId())
                .planSnapshot(planSnapshot)
                .startDate(request.getStartDate())
                .endDate(request.getEndDate());


        //is it required
        // Populate legacy fields from plan snapshot for backward compatibility
        if (planSnapshot != null && planSnapshot.getRentDetails() != null) {
            builder.rent(planSnapshot.getRentDetails().getMonthlyRent());
        }
        if (planSnapshot != null && planSnapshot.getCharges() != null) {
            if (planSnapshot.getCharges().getSecurityDeposit() != null) {
                builder.deposit(planSnapshot.getCharges().getSecurityDeposit().getAmount());
            }
            if (planSnapshot.getCharges().getCleaningCharges() != null && planSnapshot.getCharges().getCleaningCharges().getDeepCleaningOnExit() != null) {
                builder.cleaningCharges(planSnapshot.getCharges().getCleaningCharges().getDeepCleaningOnExit().getAmount());
            }
        }

        return builder.build();
    }

    private QrActivationResponse buildQrActivationResponse(Agreement agreement)
    {
        QrActivationResponse response = new QrActivationResponse();
        response.setAgreementId(agreement.getId());
        response.setQrToken(agreement.getQrToken());
        response.setExpiry(agreement.getQrExpiry());
        return response;
    }

    private Optional<Agreement> validateQrToken(String token)
    {
        return agreementRepository.findByQrTokenAndQrUsedFalseAndQrExpiryAfter(token, Instant.now());
    }

    private int resolveMonthsPerInstallment(RoomAgreementPlan planSnapshot)
    {
        if (isNotFixedDuration(planSnapshot)) {
            return 1; // Monthly rolling — always 1 month per installment
        }
        if (planSnapshot.getDuration() != null && planSnapshot.getPaymentModel() != null
                && planSnapshot.getDuration().getValue() != null
                && planSnapshot.getPaymentModel().getInstallments() != null
                && planSnapshot.getPaymentModel().getInstallments() > 0) {
            int totalMonths = planSnapshot.getDuration().getValue();
            int installments = planSnapshot.getPaymentModel().getInstallments();
            return Math.max(1, (int) Math.ceil((double) totalMonths / installments));
        }
        return 1;
    }

    private PaymentFrequency resolvePaymentFrequency(Agreement agreement)
    {
        if (agreement.getPlanSnapshot() != null
                && agreement.getPlanSnapshot().getPaymentModel() != null
                && agreement.getPlanSnapshot().getPaymentModel().getMode() != null) {
            return PaymentFrequency.valueOf(
                    agreement.getPlanSnapshot().getPaymentModel().getMode().trim().toUpperCase()
            );
        }

        return PaymentFrequency.MONTHLY;
    }

    private AgreementResponse toAgreementResponse(Agreement agreement)
    {

        User tenant = null;
        Room room = null;
        Floor floor = null;
        Hostel hostel = null;

        try {
            // Fetch tenant details
            if (agreement.getUserId() != null) {
                tenant = userService.getUserById(agreement.getUserId());
            }

            if (agreement.getRoomId() != null) {
                Optional<Room> roomOpt = roomAvailabilityService.getRoomByIdWithOptional(agreement.getRoomId());
                if (roomOpt.isPresent()) {
                    room = roomOpt.get();
                    floor = room.getFloor();
                    hostel = floor != null ? floor.getHostel() : null;
                }
            }
        } catch (Exception e) {
            // Log error but continue with basic mapping
            log.error("Error fetching agreement details: {}", e.getMessage());
        }

        return AgreementMapper.toResponseWithDetails(agreement, tenant, room, floor, hostel);
    }

    private List<Agreement> getAllAgreements()
    {
        User owner = ApplicationContext.getUser();
        if (owner != null) {
            return agreementRepository.findByOwnerId(owner.getUserId());
        }
        return agreementRepository.findAll();
    }

    //public helper methods

    @Transactional
    public Agreement createAgreement(Agreement agreement){

        // Validate target tenant user exists
        User user = userService.validateUserExistWithTargetRole(agreement.getUserId(), "TENANT");

        // Validate room exists and has availability for the agreement start/end dates
        CheckIsAgreementPossible(agreement);

        // Stamp the currently logged-in owner on the agreement
        User owner = userService.getLoginUser();

        agreement.setOwnerId(owner.getUserId());

        // Set status and timestamps
        agreement.setStatus(AgreementStatus.PENDING_TENANT_ACTION);
        agreement.setCreatedAt(Instant.now());
        agreement.setQrUsed(false);
        agreement.setIsAccepted(false);

        // Generate QR token
        String qrToken = generateQrToken();
        agreement.setQrToken(qrToken);
        agreement.setQrExpiry(Instant.now().plus(QR_TOKEN_EXPIRY_HOURS, ChronoUnit.HOURS));

        Agreement savedAgreement = agreementRepository.save(agreement);

        // Resolve hostel and room info for SMS context
        String hostelName = "N/A";
        UUID roomId = agreement.getRoomId();
        Room room = roomAvailabilityService.getRoomById(roomId);
        String roomNumber = room.getRoomNumber() != null ? room.getRoomNumber() : "N/A";
        if (room.getHostel() != null && room.getHostel().getHostelName() != null) {
            hostelName = room.getHostel().getHostelName();
        }

        // Send notifications to tenant (email + SMS with activation link)
        businessNotificationService.agreementCreated(savedAgreement, user, hostelName, roomNumber);

        return savedAgreement;
    }

    public static boolean isNotFixedDuration(RoomAgreementPlan planSnapshot)
    {
        if (planSnapshot == null || planSnapshot.getDuration() == null) return false;
        return "NOT_FIXED".equalsIgnoreCase(planSnapshot.getDuration().getDurationType());
    }
}
