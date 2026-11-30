package com.jobportal.model;

public enum ApplicationStatus {
    SUBMITTED,
    UNDER_REVIEW,
    SHORTLISTED,
    INTERVIEW_SCHEDULED,
    OFFERED,
    REJECTED,
    HIRED;

    public static ApplicationStatus fromString(String val) {
        if (val == null) return SUBMITTED;
        switch (val.toLowerCase().trim().replace(" ", "_")) {
            case "under_review": return UNDER_REVIEW;
            case "shortlisted": return SHORTLISTED;
            case "interview_scheduled":
            case "interview": return INTERVIEW_SCHEDULED;
            case "offered": return OFFERED;
            case "rejected": return REJECTED;
            case "hired": return HIRED;
            default: return SUBMITTED;
        }
    }
}
