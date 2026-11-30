package com.jobportal.model;

/**
 * In-portal user notification for application updates, job approvals, and provider onboarding decisions.
 */
public class Notification {
    private String id;
    private String userId;
    private String type; // "application_update", "job_approval", "provider_decision", "message"
    private String title;
    private String message;
    private boolean read = false;
    private String createdAt;

    public Notification() {}

    public Notification(String id, String userId, String type, String title, String message, boolean read, String createdAt) {
        this.id = id;
        this.userId = userId;
        this.type = type;
        this.title = title;
        this.message = message;
        this.read = read;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public boolean isRead() { return read; }
    public void setRead(boolean read) { this.read = read; }

    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
