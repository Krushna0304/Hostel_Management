package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.model.*;
import com.krunity.HostelManagment.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ResourceResolver {

    private final UserService userService;
    private final AgreementRepository agreementRepository;
    private final PaymentRequestScheduleRepository scheduleRepository;
    private final ElectricityBillRepository electricityBillRepository;
    private final ElectricityPaymentRepository electricityPaymentRepository;
    private final OtherChargeRepository otherChargeRepository;
    private final OtherChargePaymentRepository otherChargePaymentRepository;
    private final SettlementRequestRepository settlementRequestRepository;


    public User resolveAgreementOwner(String agreementId) {
        Agreement agreement = agreementRepository.findById(agreementId)
                .orElseThrow(() -> new NotFoundException("Agreement not found"));
        return userService.getUserById(agreement.getOwnerId(), "Owner not found");
    }

    public User resolveElectricityBillOwner(UUID billId) {
        return electricityBillRepository.findById(billId).map(ElectricityBill::getOwner)
                .orElseThrow(() -> new NotFoundException("Electricity Bill not found"));
    }

    public User resolveSettlementOwner(UUID settlementId) {
        return  settlementRequestRepository.findById(settlementId).map(SettlementRequest::getOwner)
                .orElseThrow(() -> new NotFoundException("Settlement not found"));
    }

    public User resolveOtherChargeOwner(UUID chargeId) {
        return otherChargeRepository.findById(chargeId).map(OtherCharge::getOwner)
                .orElseThrow(() -> new NotFoundException("Other charge not found"));
    }

    public User resolveInstallmentOwner(UUID scheduleId) {
        PaymentRequestSchedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new NotFoundException("Payment schedule not found"));
        String agreementId = schedule.getTenantPaymentPlan().getAgreementId();
        return resolveAgreementOwner(agreementId);
    }

    public User resolveAgreementTenant(String agreementId) {
        Agreement agreement = agreementRepository.findById(agreementId)
                .orElseThrow(() -> new NotFoundException("Agreement not found"));
        return userService.getUserById(agreement.getUserId(), "Owner not found");
    }

    public List<User> resolveElectricityBillTenants(UUID billId) {
        electricityBillRepository.findById(billId)
                .orElseThrow(() -> new NotFoundException("Electricity Bill not found"));
        return electricityPaymentRepository.findByBillId(billId).stream().map(ElectricityPayment::getTenant).toList();
    }

    public User resolveSettlementTenant(UUID settlementId) {
        return settlementRequestRepository.findById(settlementId).map(SettlementRequest::getTenant)
                .orElseThrow(() -> new NotFoundException("Settlement not found"));
    }

    public List<User> resolveOtherChargeTenant(UUID chargeId) {
        User tenant =  otherChargeRepository.findById(chargeId).map(OtherCharge::getTenant)
                .orElseThrow(() -> new NotFoundException("Other charge not found"));

        Set<User> tenants = otherChargePaymentRepository.findByChargeId(chargeId).stream().map(OtherChargePayment::getTenant).collect(Collectors.toSet());
        tenants.add(tenant);
        return tenants.stream().toList();
    }

    public User resolveInstallmentTenant(UUID scheduleId) {
        PaymentRequestSchedule schedule = scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new NotFoundException("Payment schedule not found"));
        return schedule.getTenantPaymentPlan().getTenant();
    }
}