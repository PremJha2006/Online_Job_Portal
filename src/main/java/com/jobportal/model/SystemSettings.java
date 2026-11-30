package com.jobportal.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class SystemSettings {
    private String portalName = "CareerPulse - Next-Gen Job Portal";
    private String supportEmail = "support@careerpulse.io";
    private boolean allowNewRegistrations = true;
    private boolean autoApproveJobs = false;
    private boolean maintenanceMode = false;
    private int maxResumeSizeMB = 10;
    private List<String> allowedResumeFormats = new ArrayList<>(Arrays.asList("pdf", "docx", "doc"));
    private int featuredJobsLimit = 6;
    private boolean emailAlertsEnabled = true;
    private boolean applicationNotifications = true;
    private List<String> categories = new ArrayList<>(Arrays.asList(
        "Software Engineering",
        "UI/UX & Product Design",
        "Data Science & AI",
        "DevOps & Cloud",
        "Product Management",
        "Marketing & Sales",
        "Cybersecurity",
        "Finance & HR"
    ));

    public SystemSettings() {}

    // Getters and Setters
    public String getPortalName() { return portalName; }
    public void setPortalName(String portalName) { this.portalName = portalName; }

    public String getSupportEmail() { return supportEmail; }
    public void setSupportEmail(String supportEmail) { this.supportEmail = supportEmail; }

    public boolean isAllowNewRegistrations() { return allowNewRegistrations; }
    public void setAllowNewRegistrations(boolean allowNewRegistrations) { this.allowNewRegistrations = allowNewRegistrations; }

    public boolean isAutoApproveJobs() { return autoApproveJobs; }
    public void setAutoApproveJobs(boolean autoApproveJobs) { this.autoApproveJobs = autoApproveJobs; }

    public boolean isMaintenanceMode() { return maintenanceMode; }
    public void setMaintenanceMode(boolean maintenanceMode) { this.maintenanceMode = maintenanceMode; }

    public int getMaxResumeSizeMB() { return maxResumeSizeMB; }
    public void setMaxResumeSizeMB(int maxResumeSizeMB) { this.maxResumeSizeMB = maxResumeSizeMB; }

    public List<String> getAllowedResumeFormats() { return allowedResumeFormats; }
    public void setAllowedResumeFormats(List<String> allowedResumeFormats) { this.allowedResumeFormats = allowedResumeFormats; }

    public int getFeaturedJobsLimit() { return featuredJobsLimit; }
    public void setFeaturedJobsLimit(int featuredJobsLimit) { this.featuredJobsLimit = featuredJobsLimit; }

    public boolean isEmailAlertsEnabled() { return emailAlertsEnabled; }
    public void setEmailAlertsEnabled(boolean emailAlertsEnabled) { this.emailAlertsEnabled = emailAlertsEnabled; }

    public boolean isApplicationNotifications() { return applicationNotifications; }
    public void setApplicationNotifications(boolean applicationNotifications) { this.applicationNotifications = applicationNotifications; }

    public List<String> getCategories() { return categories; }
    public void setCategories(List<String> categories) { this.categories = categories; }
}
