package com.jobportal.model;

public enum JobStatus {
    ACTIVE,
    PENDING_APPROVAL,
    REJECTED,
    CLOSED;

    public static JobStatus fromString(String val) {
        if (val == null) return ACTIVE;
        switch (val.toLowerCase().trim()) {
            case "pending":
            case "pending_approval": return PENDING_APPROVAL;
            case "rejected": return REJECTED;
            case "closed": return CLOSED;
            default: return ACTIVE;
        }
    }
}
