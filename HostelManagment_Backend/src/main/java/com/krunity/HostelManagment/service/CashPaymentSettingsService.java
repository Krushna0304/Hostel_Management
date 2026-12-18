package com.krunity.HostelManagment.service;


import com.krunity.HostelManagment.dto.CashPaymentAllowDto;
import com.krunity.HostelManagment.enums.CashPaymentMethod;
import com.krunity.HostelManagment.exception.BadRequestException;
import com.krunity.HostelManagment.exception.ConflictException;
import com.krunity.HostelManagment.model.CashPaymentAllow;
import com.krunity.HostelManagment.repository.CashPaymentAllowRepository;
import com.krunity.HostelManagment.util.ApplicationContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CashPaymentSettingsService {

    private final CashPaymentAllowRepository allowRepository;

    // ── Owner cash-payment settings ────────────────────────────────────────────

    /** Seeds one config row per method for a new owner (configurable ones disabled). */
    @Transactional
    public void seedDefaultsForOwner(UUID ownerId) {
        for (CashPaymentMethod method : CashPaymentMethod.values()) {
            getOrCreateConfig(ownerId, method);
        }
    }

    /** Returns the owner's togglable cash-payment methods for the Settings screen. */
    @Transactional
    public List<CashPaymentAllowDto> getOwnerSettings() {
        UUID ownerId = ApplicationContext.getUser().getUserId();

        return CashPaymentMethod.configurableMethods().stream()
                .map(method -> {
                    CashPaymentAllow cfg = getOrCreateConfig(ownerId, method);
                    return CashPaymentAllowDto.builder()
                            .method(method.name())
                            .displayName(method.getDisplayName())
                            .isAllowed(Boolean.TRUE.equals(cfg.getIsAllowed()))
                            .build();
                })
                .toList();
    }

    @Transactional
    public CashPaymentAllowDto updateOwnerSetting(String methodName, boolean isAllowed) {
        UUID ownerId = ApplicationContext.getUser().getUserId();
        CashPaymentMethod method = parsePaymentMethod(methodName);
        if (!method.isOwnerConfigurable()) {
            throw new BadRequestException(method.getDisplayName() + " cannot be configured");
        }
        CashPaymentAllow cfg = getOrCreateConfig(ownerId, method);
        cfg.setIsAllowed(isAllowed);
        allowRepository.save(cfg);
        return CashPaymentAllowDto.builder()
                .method(method.name())
                .displayName(method.getDisplayName())
                .isAllowed(isAllowed)
                .build();
    }

    public CashPaymentAllow getOrCreateConfig(UUID ownerId, CashPaymentMethod method) {
        return allowRepository.findByOwnerIdAndMethodName(ownerId, method.name())
                .orElseGet(() -> allowRepository.save(CashPaymentAllow.builder()
                        .ownerId(ownerId)
                        .methodName(method.name())
                        .isAllowed(!method.isOwnerConfigurable())
                        .build()));
    }
    private CashPaymentMethod parsePaymentMethod(String methodName) {

        if (methodName == null || methodName.isBlank()) {
            throw new BadRequestException(
                    "Cash payment method is required"
            );
        }

        try {
            return CashPaymentMethod.valueOf(
                    methodName.trim().toUpperCase(Locale.ROOT)
            );
        } catch (IllegalArgumentException exception) {
            throw new BadRequestException(
                    "Unsupported cash payment method: " + methodName
            );
        }
    }


}
