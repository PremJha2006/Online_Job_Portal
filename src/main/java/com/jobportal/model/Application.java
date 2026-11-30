package com.jobportal.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class Application {
    private String id;
    private String jobId;
    private String jobTitle;
    private String companyName;
    private String employerId;
    private String seekerId;
    private String applicantName;
    private String applicantEmail;
    private String applicantPhone;
    private String applicantTitle;
    private int experienceYears;
    private List<String> skills = new ArrayList<>();
    private String resumeFileName;
    private String resumeUrl;
    private String portfolioUrl;
    private String coverLetter;
    private String status = "submitted"; // "submitted", "under_review", "shortlisted", "interview_scheduled", "offered", "rejected", "hired"
    private int rating = 0; // 1 to 5 stars
    private String employerNotes = "";
    private String appliedAt;
    private List<Map<String, String>> statusHistory = new ArrayList<>();

    public Application() {}

    // Getters and Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getJobId() { return jobId; }
    public void setJobId(String jobId) { this.jobId = jobId; }

    public String getJobTitle() { return jobTitle; }
    public void setJobTitle(String jobTitle) { this.jobTitle = jobTitle; }

    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }

    public String getEmployerId() { return employerId; }
    public void setEmployerId(String employerId) { this.employerId = employerId; }

    public String getSeekerId() { return seekerId; }
    public void setSeekerId(String seekerId) { this.seekerId = seekerId; }

    public String getApplicantName() { return applicantName; }
    public void setApplicantName(String applicantName) { this.applicantName = applicantName; }

    public String getApplicantEmail() { return applicantEmail; }
    public void setApplicantEmail(String applicantEmail) { this.applicantEmail = applicantEmail; }

    public String getApplicantPhone() { return applicantPhone; }
    public void setApplicantPhone(String applicantPhone) { this.applicantPhone = applicantPhone; }

    public String getApplicantTitle() { return applicantTitle; }
    public void setApplicantTitle(String applicantTitle) { this.applicantTitle = applicantTitle; }

    public int getExperienceYears() { return experienceYears; }
    public void setExperienceYears(int experienceYears) { this.experienceYears = experienceYears; }

    public List<String> getSkills() { return skills; }
    public void setSkills(List<String> skills) { this.skills = skills; }

    public String getResumeFileName() { return resumeFileName; }
    public void setResumeFileName(String resumeFileName) { this.resumeFileName = resumeFileName; }

    public String getResumeUrl() { return resumeUrl; }
    public void setResumeUrl(String resumeUrl) { this.resumeUrl = resumeUrl; }

    public String getPortfolioUrl() { return portfolioUrl; }
    public void setPortfolioUrl(String portfolioUrl) { this.portfolioUrl = portfolioUrl; }

    public String getCoverLetter() { return coverLetter; }
    public void setCoverLetter(String coverLetter) { this.coverLetter = coverLetter; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public int getRating() { return rating; }
    public void setRating(int rating) { this.rating = rating; }

    public String getEmployerNotes() { return employerNotes; }
    public void setEmployerNotes(String employerNotes) { this.employerNotes = employerNotes; }

    public String getAppliedAt() { return appliedAt; }
    public void setAppliedAt(String appliedAt) { this.appliedAt = appliedAt; }

    public List<Map<String, String>> getStatusHistory() { return statusHistory; }
    public void setStatusHistory(List<Map<String, String>> statusHistory) { this.statusHistory = statusHistory; }
}
