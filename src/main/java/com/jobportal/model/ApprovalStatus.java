package com.jobportal.model;

public enum ApprovalStatus {
    APPROVED,
    PENDING,
    REJECTED;

    public static ApprovalStatus fromString(String val) {
        if (val == null) return PENDING;
        switch (val.toLowerCase().trim()) {
            case "approved": return APPROVED;
            case "rejected": return REJECTED;
            default: return PENDING;
        }
    }
}
