package com.jobportal.model;

/**
 * Represents an application submitted by any user or guest to become a verified Job Provider (Employer).
 */
public class ProviderApplication {
    private String id;
    private String applicantUserId; // nullable if guest application
    private String applicantName;
    private String applicantEmail;
    private transient String accountPasswordHash; // used only when creating a new employer account on approval
    private String companyName;
    private String industry;
    private String companyWebsite;
    private String businessRegistrationNumber;
    private String location;
    private String justification;
    private String status = "pending"; // "pending", "approved", "rejected"
    private String adminNotes = "";
    private String reviewedBy = "";
    private String createdAt;
    private String reviewedAt = "";

    public ProviderApplication() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getApplicantUserId() { return applicantUserId; }
    public void setApplicantUserId(String applicantUserId) { this.applicantUserId = applicantUserId; }

    public String getApplicantName() { return applicantName; }
    public void setApplicantName(String applicantName) { this.applicantName = applicantName; }

    public String getApplicantEmail() { return applicantEmail; }
    public void setApplicantEmail(String applicantEmail) { this.applicantEmail = applicantEmail; }

    public String getAccountPasswordHash() { return accountPasswordHash; }
    public void setAccountPasswordHash(String accountPasswordHash) { this.accountPasswordHash = accountPasswordHash; }

    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }

    public String getIndustry() { return industry; }
    public void setIndustry(String industry) { this.industry = industry; }

    public String getCompanyWebsite() { return companyWebsite; }
    public void setCompanyWebsite(String companyWebsite) { this.companyWebsite = companyWebsite; }

    public String getBusinessRegistrationNumber() { return businessRegistrationNumber; }
    public void setBusinessRegistrationNumber(String businessRegistrationNumber) { this.businessRegistrationNumber = businessRegistrationNumber; }

    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }

    public String getJustification() { return justification; }
    public void setJustification(String justification) { this.justification = justification; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getAdminNotes() { return adminNotes; }
    public void setAdminNotes(String adminNotes) { this.adminNotes = adminNotes; }

    public String getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(String reviewedBy) { this.reviewedBy = reviewedBy; }

    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }

    public String getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(String reviewedAt) { this.reviewedAt = reviewedAt; }
}
