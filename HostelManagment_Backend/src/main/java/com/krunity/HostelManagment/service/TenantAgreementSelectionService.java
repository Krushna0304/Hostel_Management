package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.Mapper.AgreementMapper;
import com.krunity.HostelManagment.dto.AgreementResponse;
import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.model.Agreement;
import com.krunity.HostelManagment.model.Room;
import com.krunity.HostelManagment.model.RoomAllotment;
import com.krunity.HostelManagment.repository.AgreementRepository;
import com.krunity.HostelManagment.repository.RoomAllotmentRepository;
import com.krunity.HostelManagment.repository.RoomRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
public class TenantAgreementSelectionService {

    private final AgreementRepository agreementRepository;
    private final RoomAllotmentRepository roomAllotmentRepository;
    private final RoomRepository roomRepository;
    private final PaymentCalculationService paymentCalculationService;

    public TenantAgreementSelectionService(
            AgreementRepository agreementRepository,
            RoomAllotmentRepository roomAllotmentRepository,
            RoomRepository roomRepository,
            PaymentCalculationService paymentCalculationService) {
        this.agreementRepository = agreementRepository;
        this.roomAllotmentRepository = roomAllotmentRepository;
        this.roomRepository = roomRepository;
        this.paymentCalculationService = paymentCalculationService;
    }

    @Transactional(readOnly = true)
    public AgreementResponse getAgreementResponseForTenant(UUID tenantId) {
        Agreement agreement = selectForTenant(tenantId);
        AgreementResponse response = AgreementMapper.toResponse(agreement);

        RoomAllotment allotment = roomAllotmentRepository
                .findByTenant_UserIdAndAgreementId(tenantId, agreement.getId())
                .orElse(null);

        if (allotment != null && allotment.getRoom() != null) {
            response.setRoomNumber(allotment.getRoom().getRoomNumber());
        } else if (agreement.getRoomId() != null) {
            roomRepository.findById(agreement.getRoomId())
                    .map(Room::getRoomNumber)
                    .ifPresent(response::setRoomNumber);
        }

        response.setRefundableAmount(paymentCalculationService
                .calculatePaymentBreakdown(agreement.getPlanSnapshot())
                .getAgreementTimeRefundable());

        return response;
    }

    public Agreement selectForTenant(UUID tenantId) {
        List<Agreement> agreements = agreementRepository.findByUserId(tenantId).stream()
                .filter(agreement -> Boolean.TRUE.equals(agreement.getIsAccepted()))
                .sorted(Comparator.comparing(
                        Agreement::getEndDate,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        if (agreements.isEmpty()) {
            throw new NotFoundException("No accepted agreement found for tenant");
        }

        LocalDate today = LocalDate.now();
        return agreements.stream()
                .filter(agreement -> agreement.getEndDate() != null
                        && !agreement.getEndDate().isBefore(today))
                .findFirst()
                .orElse(agreements.get(agreements.size() - 1));
    }
}
