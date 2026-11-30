package com.jobportal.model;

public enum Role {
    ADMIN,
    EMPLOYER,
    SEEKER;

    public static Role fromString(String val) {
        if (val == null) return SEEKER;
        switch (val.toLowerCase().trim()) {
            case "admin": return ADMIN;
            case "employer": return EMPLOYER;
            default: return SEEKER;
        }
    }
}
