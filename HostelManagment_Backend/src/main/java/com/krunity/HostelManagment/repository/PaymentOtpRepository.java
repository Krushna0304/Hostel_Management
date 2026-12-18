package com.krunity.HostelManagment.repository;

import com.krunity.HostelManagment.model.CashPaymentOtpCandidate;
import com.krunity.HostelManagment.model.PaymentOtp;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Repository
public interface PaymentOtpRepository extends JpaRepository<PaymentOtp, UUID> {

    // Outstanding (unused) authorisations for a request, newest first.
    List<PaymentOtp> findByRequestIdAndUsedFalseOrderByCreatedAtDesc(String requestId);

    @Query("""
            SELECT new com.krunity.HostelManagment.model.CashPaymentOtpCandidate(po.id, otp.otpHash)
            FROM PaymentOtp po, CashPaymentOtp otp, CashPaymentAllow cfg
            WHERE po.otpId = otp.otpId
              AND po.cpId = cfg.cpId
              AND po.requestId = :requestId
              AND po.used = false
              AND otp.expiryTime > :now
              AND cfg.methodName = :methodName
            ORDER BY po.createdAt DESC
            """)
    List<CashPaymentOtpCandidate> findVerificationCandidates(
            @Param("requestId") String requestId,
            @Param("methodName") String methodName,
            @Param("now") Instant now
    );

    @Modifying
    @Query("UPDATE PaymentOtp po SET po.used = true WHERE po.id = :paymentOtpId AND po.used = false")
    int markUsedIfUnused(@Param("paymentOtpId") UUID paymentOtpId);
}
