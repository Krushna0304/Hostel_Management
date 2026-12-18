package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.Mapper.ElectricityMapper;
import com.krunity.HostelManagment.dto.ElectricityPaymentDto;
import com.krunity.HostelManagment.dto.ElectricityPaymentRequest;
import com.krunity.HostelManagment.enums.PaymentStatus;
import com.krunity.HostelManagment.enums.TransactionMode;
import com.krunity.HostelManagment.enums.TransactionStatus;
import com.krunity.HostelManagment.exception.ConflictException;
import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.model.*;
import com.krunity.HostelManagment.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.Month;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class ElectricityPaymentService {

    private final ElectricityBillRepository billRepository;
    private final ElectricityPaymentRepository paymentRepository;
    private final TransactionRepository transactionRepository;

    private final UserService userService;
    private final CashPaymentOtpService cashPaymentOtpService;
    private final AllotmentService allotmentService;


    // Payment Management
    @Transactional
    public ElectricityPaymentDto recordPayment(ElectricityPaymentRequest request) {

        UUID tenantId = userService.getLoggedInUserId();
        log.info("Recording electricity payment for bill: {} by tenant: {}", request.getBillId(), tenantId);

        ElectricityBill bill = billRepository.findById(request.getBillId())
                .orElseThrow(() -> new NotFoundException("Electricity bill not found"));

        // The tenant pays their own pre-allocated share of the bill.
        ElectricityPayment share = paymentRepository
                .findByBillIdAndTenantId(request.getBillId(), tenantId)
                .orElseThrow(() -> new ConflictException("You don't have a share in this bill"));

        if (share.getStatus() == PaymentStatus.COMPLETED) {
            throw new ConflictException("Your share for this bill is already paid");
        }

        // Each share is paid in full.
        if (request.getAmount().compareTo(share.getAmount()) != 0) {
            throw new ConflictException("Payment amount must equal your share of "
                    + share.getAmount());
        }

        // Verify OTP for cash payments
        if (request.getPaymentMode() == com.krunity.HostelManagment.enums.TransactionMode.CASH) {
            if (request.getOtp() == null || request.getOtp().trim().isEmpty()) {
                throw new ConflictException("OTP is required for cash payments");
            }
            boolean otpValid = cashPaymentOtpService.verifyElectricityOtp(request.getBillId(), request.getOtp().trim());
            if (!otpValid) {
                throw new ConflictException("Invalid or expired OTP. Please request a new OTP.");
            }
        }

        // Mark the tenant's share as paid.
        share.setStatus(PaymentStatus.COMPLETED);
        share.setPaymentMode(request.getPaymentMode());
        share.setPaymentReference(request.getPaymentReference());
        share.setRazorpayOrderId(request.getRazorpayOrderId());
        share.setRazorpayPaymentId(request.getRazorpayPaymentId());
        share.setNotes(request.getNotes());
        share.setPaidAt(LocalDateTime.now());
        share = paymentRepository.save(share);

        // Roll the share up into the bill totals; status flips to COMPLETED when
        // every share has been paid (remaining amount hits 0).
        bill.setPaidAmount(bill.getPaidAmount().add(share.getAmount()));
        bill.updateRemainingAmount();
        billRepository.save(bill);

        // Record the transaction so it appears in Payment History.
        recordElectricityTransaction(bill, tenantId, share.getAmount(), request.getPaymentMode(),
                request.getPaymentMode() == TransactionMode.CASH);

        log.info("Share paid by tenant {}. Bill status: {}, Remaining: {}",
                tenantId, bill.getStatus(), bill.getRemainingAmount());

        return ElectricityMapper.mapToPaymentDto(share);
    }

    /**
     * Issues a single cash OTP covering all of a tenant's outstanding electricity
     * bills. One {@code cash_payment_otps} row is created with one {@code payment_otps}
     * row per bill, so the tenant can pay every bill (pay-all) with the same OTP.
     */
    @Transactional
    public String sendPayAllOtp() {
        UUID tenantId = userService.getLoggedInUserId();
        List<ElectricityPayment> pendingShares = paymentRepository.findByTenantIdWithBillDetails(tenantId).stream()
                .filter(s -> s.getStatus() != PaymentStatus.COMPLETED)
                .toList();

        if (pendingShares.isEmpty()) {
            throw new ConflictException("No outstanding electricity bills to pay");
        }

        List<String> billIds = pendingShares.stream()
                .map(s -> s.getBillId().toString())
                .distinct()
                .collect(Collectors.toList());

        // Owner of the bills (tenant's electricity bills belong to their room's owner).
        User owner = pendingShares.getFirst().getElectricityBill().getRoom().getHostel().getOwner();

        return cashPaymentOtpService.generateAndSend(
                owner, com.krunity.HostelManagment.enums.CashPaymentMethod.ELECTRICITY_BILL, billIds);
    }

    @Transactional
    public int collectTenantDues(UUID tenantId) {

        UUID ownerId = userService.getLoggedInUserId();
        List<ElectricityPayment> shares = paymentRepository
                .findByOwnerIdAndTenantIdWithDetails(ownerId, tenantId);

        int collected = 0;
        for (ElectricityPayment share : shares) {
            if (share.getStatus() == PaymentStatus.COMPLETED) {
                continue;
            }
            share.setStatus(PaymentStatus.COMPLETED);
            share.setPaymentMode(com.krunity.HostelManagment.enums.TransactionMode.CASH);
            share.setPaidAt(LocalDateTime.now());
            share.setNotes("Collected by owner");
            paymentRepository.save(share);

            ElectricityBill bill = share.getElectricityBill();
            bill.setPaidAmount(bill.getPaidAmount().add(share.getAmount()));
            bill.updateRemainingAmount();
            billRepository.save(bill);

            // Owner-collected cash payment — record the transaction (no OTP).
            recordElectricityTransaction(bill, tenantId, share.getAmount(), TransactionMode.CASH, false);
            collected++;
        }

        log.info("Owner {} collected {} electricity share(s) from tenant {}", ownerId, collected, tenantId);
        return collected;
    }








    //helper methods
    private void recordElectricityTransaction(ElectricityBill bill, UUID tenantId,
                                              java.math.BigDecimal amount, TransactionMode mode,
                                              boolean otpVerified) {
        User tenant = userService.getUserByIdDefaultNull(tenantId);
        User owner = userService.getUserByIdDefaultNull(bill.getOwnerId());
        if (tenant == null || owner == null) {
            log.warn("Skipping electricity transaction record; tenant or owner not found");
            return;
        }
        String period = Month.of(bill.getBillMonth()).name() + " " + bill.getBillYear();
        transactionRepository.save(Transaction.builder()
                .fromUser(tenant)
                .toUser(owner)
                .amount(amount.longValue()) // Transaction.amount is stored in rupees
                .mode(mode)
                .status(TransactionStatus.COMPLETED)
                .reason("Electricity bill payment: " + period)
                .otpVerified(otpVerified)
                .confirmedAt(LocalDateTime.now())
                .build());
    }

    public void createTenantShares(ElectricityBill bill, UUID roomId) {
        List<UUID> eligibleTenantIds = allotmentService.getCurrentlyOccupiedTenants(roomId);

        if (eligibleTenantIds.isEmpty()) {
            log.info("No eligible tenants for bill {} (room {}); no shares created", bill.getBillId(), roomId);
            return;
        }

        List<BigDecimal> shares = splitAmount(bill.getTotalAmount(), eligibleTenantIds.size());
        for (int i = 0; i < eligibleTenantIds.size(); i++) {
            ElectricityPayment share = ElectricityPayment.builder()
                    .billId(bill.getBillId())
                    .tenantId(eligibleTenantIds.get(i))
                    .amount(shares.get(i))
                    .status(PaymentStatus.PENDING)
                    .build();
            paymentRepository.save(share);
        }

        log.info("Bill {} split into {} share(s)", bill.getBillId(), eligibleTenantIds.size());
    }

    public BigDecimal calculateOutstandingElectricityBills(Agreement agreement) {
        if (agreement.getRoomId() == null) {
            return BigDecimal.ZERO;
        }

        return paymentRepository.findByTenantIdWithBillDetails(agreement.getUserId()).stream()
                .filter(payment -> payment.getStatus() != PaymentStatus.COMPLETED)
                .filter(payment -> payment.getElectricityBill() != null)
                .filter(payment -> agreement.getRoomId().equals(payment.getElectricityBill().getRoomId()))
                .map(ElectricityPayment::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
    private List<BigDecimal> splitAmount(BigDecimal total, int parts) {
        BigDecimal base = total.divide(BigDecimal.valueOf(parts), 2, RoundingMode.DOWN);
        List<BigDecimal> shares = new ArrayList<>();
        for (int i = 0; i < parts; i++) {
            shares.add(base);
        }
        BigDecimal remainder = total.subtract(base.multiply(BigDecimal.valueOf(parts)));
        shares.set(0, shares.getFirst().add(remainder));
        return shares;
    }

    public Integer getTenantsCountForBillId(UUID billId) {
        return Math.toIntExact(paymentRepository.countByBillId(billId));
    }


    public List<ElectricityPayment> findByBillIdWithTenantDetails(UUID billId) {
        return paymentRepository.findByBillIdWithTenantDetails(billId);
    }

    public Optional<ElectricityPayment> findByBillIdAndTenantId(UUID billId, UUID tenantId){
        return paymentRepository.findByBillIdAndTenantId(billId,tenantId);
    }

    public List<ElectricityPayment> findByTenantIdWithBillDetails(UUID tenantId){
        return paymentRepository.findByTenantIdWithBillDetails(tenantId);
    }


    public void finalizeElectricityPaymentsOnSettlement(Agreement agreement) {
        if (agreement.getRoomId() == null) return;

        List<ElectricityPayment> payments =
                paymentRepository.findByTenantIdWithBillDetails(agreement.getUserId());

        List<ElectricityPayment> toUpdate = new ArrayList<>();
        for (ElectricityPayment payment : payments) {
            // Already paid or already cancel – skip
            if (payment.getStatus() == PaymentStatus.COMPLETED
                    || payment.getStatus() == PaymentStatus.CANCELLED) {
                continue;
            }

            ElectricityBill bill = payment.getElectricityBill();
            if (bill == null) continue;

            // Only touch bills for this tenant's room (mirrors calculateOutstandingElectricityBills)
            if (!agreement.getRoomId().equals(bill.getRoomId())) continue;

            // Mark cancel – absorbed into settlement (whether before or after settlementDate)
            payment.setStatus(PaymentStatus.CANCELLED);
            toUpdate.add(payment);
            log.debug("ElectricityPayment (id={}, bill={}/{}) cancelled on settlement",
                    payment.getPaymentId(), bill.getBillMonth(), bill.getBillYear());
        }

        if (!toUpdate.isEmpty()) {
            paymentRepository.saveAll(toUpdate);
            log.info("Finalised {} electricity payment(s) for agreement {}",
                    toUpdate.size(), agreement.getId());
        }
    }

    /** Electricity payment history (all shares) for one tenant, owner view. */
    @Transactional(readOnly = true)
    public List<ElectricityPaymentDto> getTenantElectricityHistory(UUID tenantId) {
        UUID ownerId = userService.getLoggedInUserId();
        return paymentRepository.findByOwnerIdAndTenantIdWithDetails(ownerId, tenantId).stream()
                .map(this::mapToPaymentDtoWithBill)
                .collect(Collectors.toList());
    }

    private ElectricityPaymentDto mapToPaymentDtoWithBill(ElectricityPayment payment) {
        ElectricityPaymentDto dto = ElectricityMapper.mapToPaymentDto(payment);
        ElectricityBill bill = payment.getElectricityBill();
        if (bill != null) {
            dto.setBillPeriod(Month.of(bill.getBillMonth()).name() + " " + bill.getBillYear());
            dto.setRoomNumber(bill.getRoom() != null ? bill.getRoom().getRoomNumber() : null);
        }
        return dto;
    }

    public List<ElectricityPayment> findByOwnerIdWithDetails(UUID ownerId){
        return paymentRepository.findByOwnerIdWithDetails(ownerId);
    }

}
