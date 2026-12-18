package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.Mapper.ElectricityMapper;
import com.krunity.HostelManagment.dto.*;
import com.krunity.HostelManagment.enums.BillStatus;
import com.krunity.HostelManagment.enums.PaymentStatus;
import com.krunity.HostelManagment.exception.ConflictException;
import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.model.*;
import com.krunity.HostelManagment.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.Month;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ElectricityBillService {

    private final UserService userService;
    private final ElectricityBillRepository billRepository;

    private final ElectricityPaymentService electricityPaymentService;
    private final ElectricityAccountService electricityAccountService;

    // Electricity Bill Management
    @Transactional
    public List<ElectricityBillDto> createElectricityBills(CreateElectricityBillsRequest request) {
        UUID ownerId = userService.getLoggedInUserId();

        List<ElectricityBillDto> createdBills = new ArrayList<>();

        for (CreateElectricityBillsRequest.BillItem billItem : request.getBills()) {
            // Validate and return  account belongs to owner
            ElectricityAccount account =  electricityAccountService.validateAndReturnElectricityAccountOwner(billItem.getAccountId(),ownerId);

            // Check if bill already exists for this period
            if (billRepository.findByAccountIdAndBillMonthAndBillYear(
                    billItem.getAccountId(), request.getBillMonth(), request.getBillYear()).isPresent()) {
                throw new ConflictException("Bill already exists for account " + account.getAccountNumber() + 
                        " for " + Month.of(request.getBillMonth()).name() + " " + request.getBillYear());
            }

            ElectricityBill bill = ElectricityBill.builder()
                    .accountId(billItem.getAccountId())
                    .roomId(account.getRoomId())
                    .ownerId(ownerId)
                    .billMonth(request.getBillMonth())
                    .billYear(request.getBillYear())
                    .totalAmount(billItem.getAmount())
                    .paidAmount(BigDecimal.ZERO)
                    .remainingAmount(billItem.getAmount())
                    .status(BillStatus.PENDING)
                    .notes(billItem.getNotes())
                    .dueDate(LocalDateTime.now().plusDays(30)) // 30 days from creation
                    .build();

            bill = billRepository.save(bill);

            // Split the bill into one PENDING share per eligible tenant.
            electricityPaymentService.createTenantShares(bill, account.getRoomId());

            Integer tenantCnt = electricityPaymentService.getTenantsCountForBillId(bill.getBillId());
            createdBills.add(ElectricityMapper.mapToBillDto(bill,tenantCnt));
        }
        return createdBills;
    }

    @Transactional(readOnly = true)
    public List<ElectricityBillDto> getOwnerBills() {
        UUID ownerId = userService.getLoggedInUserId();
        List<ElectricityBill> bills = billRepository.findByOwnerIdWithAccountAndRoomDetails(ownerId);
        return bills.stream()
                .map( bill -> ElectricityMapper.mapToBillDto(bill,electricityPaymentService.getTenantsCountForBillId(bill.getBillId())))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<ElectricityBillDto> getTenantBills() {
        UUID tenantId = userService.getLoggedInUserId();

        // A tenant sees one entry per share they own; amounts reflect their share.
        List<ElectricityPayment> shares = electricityPaymentService.findByTenantIdWithBillDetails(tenantId);
        return shares.stream()
                .map(share -> ElectricityMapper.mapShareToBillDto(share.getElectricityBill(), share))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public ElectricityBillDto getBillDetails(UUID billId) {
        UUID userId = userService.getLoggedInUserId();
        ElectricityBill bill = getElectricityBillById(billId);

        boolean isOwner = bill.getOwnerId().equals(userId);

        ElectricityPayment tenantShare = electricityPaymentService
                .findByBillIdAndTenantId(billId, userId).orElse(null);

        // Access: the owner of the bill, or a tenant holding a share of it.
        if (!isOwner && tenantShare == null) {
            throw new ConflictException("You don't have access to this bill");
        }

        ElectricityBillDto billDto;
        if (isOwner) {
            Integer tenantCnt = electricityPaymentService.getTenantsCountForBillId(bill.getBillId());
            billDto = ElectricityMapper.mapToBillDto(bill,tenantCnt);
            // Owner perspective: remaining across all pending bills for the account.
            billDto.setTotalRemainingForRoom(
                    billRepository.sumRemainingAmountByAccountId(bill.getAccountId()));
        } else {
            // Tenant perspective: amounts/status reflect their own share so the
            // payment modal pays exactly that amount.
            billDto = ElectricityMapper.mapShareToBillDto(bill, tenantShare);
        }

        // Payment history. The owner sees every tenant's share; a tenant only sees
        // their own share (no other tenants' payment details).
        List<ElectricityPayment> payments = electricityPaymentService.findByBillIdWithTenantDetails(billId);
        billDto.setPayments(payments.stream()
                .filter(p -> isOwner || p.getTenantId().equals(userId))
                .map(ElectricityMapper::mapToPaymentDto)
                .collect(Collectors.toList()));

        return billDto;
    }



























    // Owner Collections dashboard

    /**
     * Per-tenant aggregate of electricity dues across all the owner's bills,
     * for the owner Collections dashboard.
     */
    @Transactional(readOnly = true)
    public List<ElectricityCollectionRowDto> getOwnerCollectionSummary() {

        UUID ownerId = userService.getLoggedInUserId();
        LocalDateTime now = LocalDateTime.now();
        List<ElectricityPayment> shares = electricityPaymentService.findByOwnerIdWithDetails(ownerId);

        // Group shares by tenant, accumulating amounts.
        java.util.Map<UUID, ElectricityCollectionRowDto.ElectricityCollectionRowDtoBuilder> rows =
                new java.util.LinkedHashMap<>();
        java.util.Map<UUID, BigDecimal[]> sums = new java.util.HashMap<>(); // [total, paid, outstanding, overdue]
        java.util.Map<UUID, Integer> pendingCounts = new java.util.HashMap<>();

        for (ElectricityPayment share : shares) {
            UUID tenantId = share.getTenantId();
            ElectricityBill bill = share.getElectricityBill();
            Room room = bill.getRoom();

            rows.computeIfAbsent(tenantId, id -> ElectricityCollectionRowDto.builder()
                    .tenantId(tenantId)
                    .tenantName(share.getTenant() != null ? share.getTenant().getDisplayName() : "N/A")
                    .hostelName(room != null && room.getHostel() != null ? room.getHostel().getHostelName() : "N/A")
                    .roomNumber(room != null ? room.getRoomNumber() : "N/A"));

            BigDecimal[] s = sums.computeIfAbsent(tenantId,
                    id -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
            s[0] = s[0].add(share.getAmount());

            boolean paid = share.getStatus() == PaymentStatus.COMPLETED;
            if (paid) {
                s[1] = s[1].add(share.getAmount());
            } else {
                s[2] = s[2].add(share.getAmount());
                pendingCounts.merge(tenantId, 1, Integer::sum);
                if (bill.getDueDate() != null && bill.getDueDate().isBefore(now)) {
                    s[3] = s[3].add(share.getAmount());
                }
            }
        }

        List<ElectricityCollectionRowDto> result = new ArrayList<>();
        for (java.util.Map.Entry<UUID, ElectricityCollectionRowDto.ElectricityCollectionRowDtoBuilder> e : rows.entrySet()) {
            BigDecimal[] s = sums.get(e.getKey());
            result.add(e.getValue()
                    .totalAmount(s[0])
                    .paidAmount(s[1])
                    .outstandingAmount(s[2])
                    .overdueAmount(s[3])
                    .pendingBills(pendingCounts.getOrDefault(e.getKey(), 0))
                    .build());
        }
        return result;
    }

    public  ElectricityBill getElectricityBillById(UUID billId) {
        return billRepository.findById(billId)
                .orElseThrow(() -> new NotFoundException("Electricity bill not found"));
    }
}
