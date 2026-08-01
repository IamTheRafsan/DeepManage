package com.digitalrangersbd.DeepManage.Enum;

public enum TenantStatus {

    /** Signed up, inside the evaluation window. */
    TRIAL,

    /** Paying, or otherwise entitled to full access. */
    ACTIVE,

    /** Access blocked (non-payment, abuse, or by request). Data is retained. */
    SUSPENDED,

    /** Scheduled for deletion. Cannot be logged into. */
    CLOSED
}
