package com.krunity.HostelManagment.enums;

import java.util.EnumSet;
import java.util.Set;

public enum AgreementStatus {
    DRAFT,
    PENDING_TENANT_ACTION,
    // Tenant signed an extension; it starts only after the preceding agreement settles.
    PENDING_PREVIOUS_SETTLEMENT,
    ACTIVE,
    REJECTED,
    CLOSED,
    SETTLEMENT_REQUESTED,
    SETTLED;


    public static Set<AgreementStatus> occupyingStatuses() {
        return EnumSet.of(PENDING_PREVIOUS_SETTLEMENT, ACTIVE, SETTLEMENT_REQUESTED,SETTLED);
    }

}



// Aggrement 
/* DRAFT – created but not sent to tenant
PENDING_TENANT_ACTION – sent to tenant, awaiting their acceptance/rejection
ACTIVE – tenant has accepted; rent cycle is running
REJECTED – tenant rejected the agreement
CLOSED – formal termination of agreement (owner or tenant initiated)
SETTLEMENT_REQUESTED – tenant requested to vacate before end date
SETTLED – owner accepted settlement, final charges calculated, room available again*/
