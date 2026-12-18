package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.enums.CashPaymentIntentStatus;
import com.krunity.HostelManagment.enums.CashPaymentMethod;
import com.krunity.HostelManagment.enums.CashPaymentSubjectType;
import com.krunity.HostelManagment.exception.BadRequestException;
import com.krunity.HostelManagment.exception.ConflictException;
import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.model.CashPaymentAllocation;
import com.krunity.HostelManagment.model.CashPaymentIntent;
import com.krunity.HostelManagment.model.User;
import com.krunity.HostelManagment.repository.CashPaymentAllocationRepository;
import com.krunity.HostelManagment.repository.CashPaymentIntentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Central lifecycle for cash-payment authorization. Domain services remain
 * responsible for validating and posting their own payable records.
 */
@Service
@RequiredArgsConstructor
public class CashPaymentIntentService {

    private final CashPaymentIntentRepository intentRepository;
    private final CashPaymentAllocationRepository allocationRepository;
    private final CashPaymentOtpService cashPaymentOtpService;

    @Transactional
    public CashPaymentIntent issueOtp(User confirmationRecipient, CreateIntentCommand command) {
        validate(command);

        return intentRepository.findByIdempotencyKey(command.idempotencyKey())
                .map(existing -> reuseExistingIntent(existing, command))
                .orElseGet(() -> createIntent(confirmationRecipient, command));
    }

    @Transactional
    public CashPaymentIntent confirm(UUID intentId, String otp) {
        CashPaymentIntent intent = getRequired(intentId);
        if (intent.getStatus() == CashPaymentIntentStatus.CONFIRMED
                || intent.getStatus() == CashPaymentIntentStatus.POSTED) {
            return intent;
        }
        if (intent.getStatus() != CashPaymentIntentStatus.OTP_ISSUED) {
            throw new ConflictException("Cash payment intent is not awaiting OTP confirmation");
        }

        cashPaymentOtpService.verifyIntentOtp(intent.getPaymentMethod(), intentId, otp);
        intent.setStatus(CashPaymentIntentStatus.CONFIRMED);
        intent.setConfirmedAt(Instant.now());
        return intentRepository.save(intent);
    }

    @Transactional
    public CashPaymentIntent markPosted(UUID intentId) {
        CashPaymentIntent intent = getRequired(intentId);
        if (intent.getStatus() == CashPaymentIntentStatus.POSTED) {
            return intent;
        }
        if (intent.getStatus() != CashPaymentIntentStatus.CONFIRMED) {
            throw new ConflictException("Cash payment intent must be OTP-confirmed before posting");
        }
        intent.setStatus(CashPaymentIntentStatus.POSTED);
        intent.setPostedAt(Instant.now());
        return intentRepository.save(intent);
    }

    @Transactional(readOnly = true)
    public List<CashPaymentAllocation> getAllocations(UUID intentId) {
        getRequired(intentId);
        return allocationRepository.findByIntent_IntentId(intentId);
    }

    @Transactional(readOnly = true)
    public CashPaymentIntent getIntent(UUID intentId) {
        return getRequired(intentId);
    }

    private CashPaymentIntent createIntent(User confirmationRecipient, CreateIntentCommand command) {
        CashPaymentIntent intent = intentRepository.save(CashPaymentIntent.builder()
                .payerId(command.payerId())
                .payeeId(command.payeeId())
                .paymentMethod(command.paymentMethod())
                .expectedAmount(command.expectedAmount())
                .currency(command.currency())
                .status(CashPaymentIntentStatus.OTP_ISSUED)
                .idempotencyKey(command.idempotencyKey())
                .build());

        List<CashPaymentAllocation> allocations = command.allocations().stream()
                .map(allocation -> CashPaymentAllocation.builder()
                        .intent(intent)
                        .subjectType(allocation.subjectType())
                        .subjectId(allocation.subjectId())
                        .amount(allocation.amount())
                        .build())
                .toList();
        allocationRepository.saveAll(allocations);

        cashPaymentOtpService.generateAndSendForIntent(
                confirmationRecipient, command.paymentMethod(), intent.getIntentId());
        return intent;
    }

    private CashPaymentIntent reuseExistingIntent(CashPaymentIntent existing, CreateIntentCommand command) {
        if (existing.getPayerId().equals(command.payerId())
                && existing.getPayeeId().equals(command.payeeId())
                && existing.getPaymentMethod() == command.paymentMethod()
                && existing.getExpectedAmount().compareTo(command.expectedAmount()) == 0) {
            return existing;
        }
        throw new ConflictException("Idempotency key is already associated with a different cash payment");
    }

    private CashPaymentIntent getRequired(UUID intentId) {
        return intentRepository.findById(intentId)
                .orElseThrow(() -> new NotFoundException("Cash payment intent not found"));
    }

    private void validate(CreateIntentCommand command) {
        if (command == null || command.payerId() == null || command.payeeId() == null
                || command.paymentMethod() == null || command.expectedAmount() == null
                || command.expectedAmount().signum() <= 0 || command.idempotencyKey() == null
                || command.idempotencyKey().isBlank() || command.allocations() == null
                || command.allocations().isEmpty()) {
            throw new BadRequestException("A complete cash payment intent is required");
        }
        BigDecimal allocatedAmount = command.allocations().stream()
                .map(AllocationCommand::amount)
                .filter(amount -> amount != null && amount.signum() > 0)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (allocatedAmount.compareTo(command.expectedAmount()) != 0
                || command.allocations().stream().anyMatch(allocation -> allocation.subjectId() == null
                || allocation.subjectType() == null || allocation.amount() == null
                || allocation.amount().signum() <= 0)) {
            throw new BadRequestException("Cash payment allocations must exactly match the expected amount");
        }
    }

    public record CreateIntentCommand(UUID payerId, UUID payeeId, CashPaymentMethod paymentMethod,
                                      BigDecimal expectedAmount, String currency, String idempotencyKey,
                                      List<AllocationCommand> allocations) {
        public CreateIntentCommand {
            currency = currency == null || currency.isBlank() ? "INR" : currency;
        }
    }

    public record AllocationCommand(CashPaymentSubjectType subjectType, UUID subjectId, BigDecimal amount) {
    }
}
