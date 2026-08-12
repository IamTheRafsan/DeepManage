package com.digitalrangersbd.DeepManage.Enum;

public enum MembershipStatus {

    /** May select this business and act in it. */
    ACTIVE,

    /** Invited but not yet accepted. Cannot be selected. */
    INVITED,

    /** Access withdrawn. Retained rather than deleted so audit history resolves. */
    REVOKED
}
