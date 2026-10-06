package com.krunity.HostelManagment.aspect;

import com.krunity.HostelManagment.annotation.QuotaLimit;
import com.krunity.HostelManagment.exception.QuotaExceededException;
import com.krunity.HostelManagment.service.FeatureUsageService;
import com.krunity.HostelManagment.Utils.ApplicationContext;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Quota Enforcement Aspect
 * Intercepts methods annotated with @QuotaLimit to enforce subscription quotas
 * Checks limits BEFORE method execution, blocks if exceeded
 * Increments usage AFTER successful method execution
 */
@Aspect
@Component
@Slf4j
public class QuotaEnforcementAspect {

    private final FeatureUsageService featureUsageService;

    public QuotaEnforcementAspect(FeatureUsageService featureUsageService) {
        this.featureUsageService = featureUsageService;
    }

    /**
     * Around advice for @QuotaLimit annotation
     * Executes quota check before method, increments usage after success
     */
    @Around("@annotation(quotaLimit)")
    public Object enforceQuota(ProceedingJoinPoint joinPoint, QuotaLimit quotaLimit) throws Throwable {
        String featureCode = quotaLimit.value();
        long amount = quotaLimit.amount();

        // Get current owner from security context
        UUID ownerId = getCurrentOwnerId();

        if (ownerId == null) {
            log.warn("Cannot enforce quota - owner not found in context");
            // If owner not found, allow method to proceed (might be admin or test)
            return joinPoint.proceed();
        }

        log.debug("Enforcing quota - featureCode: {}, ownerId: {}, amount: {}", 
                  featureCode, ownerId, amount);

        try {
            // CHECK LIMIT BEFORE EXECUTION
            featureUsageService.enforceLimit(ownerId, featureCode, amount);
            log.debug("Quota check passed - featureCode: {}, ownerId: {}", featureCode, ownerId);
        } catch (QuotaExceededException e) {
            log.warn("Quota exceeded - featureCode: {}, ownerId: {}, error: {}", 
                     featureCode, ownerId, e.getMessage());
            throw e; // Re-throw to be caught by global exception handler
        }

        // PROCEED WITH METHOD EXECUTION
        Object result = null;
        try {
            result = joinPoint.proceed();
            log.debug("Method executed successfully - featureCode: {}", featureCode);
        } catch (Exception e) {
            // If method fails, don't increment usage
            log.warn("Method execution failed, usage not incremented - featureCode: {}, error: {}", 
                     featureCode, e.getMessage());
            throw e;
        }

        // INCREMENT USAGE AFTER SUCCESS
        try {
            long newUsage = featureUsageService.incrementUsage(ownerId, featureCode, amount);
            log.debug("Usage incremented - featureCode: {}, ownerId: {}, newUsage: {}", 
                      featureCode, ownerId, newUsage);
        } catch (Exception e) {
            log.error("Failed to increment usage - featureCode: {}, ownerId: {}, error: {}", 
                      featureCode, ownerId, e.getMessage(), e);
            // Don't throw - operation succeeded, just log the increment failure
        }

        return result;
    }

    /**
     * Get current owner ID from security context
     * TODO: Implement proper extraction from JWT/SecurityContext
     */
    private UUID getCurrentOwnerId() {
        try {
            // Using ApplicationContext utility (assuming it exists)
            return ApplicationContext.getUser().getUserId();
        } catch (Exception e) {
            log.warn("Could not extract owner ID from context", e);
            return null;
        }
    }
}
