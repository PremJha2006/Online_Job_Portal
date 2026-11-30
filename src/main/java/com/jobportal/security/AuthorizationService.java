package com.jobportal.security;

import com.jobportal.model.Application;
import com.jobportal.model.Job;
import com.jobportal.model.User;

import java.util.Arrays;
import java.util.List;

/**
 * Centralized Role-Based Access Control (RBAC) & Resource Ownership Authorization Service.
 * Prevents horizontal (IDOR) and vertical privilege escalation across Admin, Employer, and Job Seeker roles.
 */
public class AuthorizationService {

    public static class AuthException extends RuntimeException {
        private final int statusCode;

        public AuthException(int statusCode, String message) {
            super(message);
            this.statusCode = statusCode;
        }

        public int getStatusCode() {
            return statusCode;
        }
    }

    public void requireAuthenticated(User user) {
        if (user == null) {
            throw new AuthException(401, "Authentication required. Please sign in.");
        }
        if ("suspended".equalsIgnoreCase(user.getStatus())) {
            throw new AuthException(403, "Your account is suspended.");
        }
    }

    public void requireRole(User user, String... allowedRoles) {
        requireAuthenticated(user);
        for (String role : allowedRoles) {
            if (role.equalsIgnoreCase(user.getRole())) {
                return;
            }
        }
        throw new AuthException(403, "Forbidden: Insufficient permissions for role '" + user.getRole() + "'.");
    }

    public boolean isAdmin(User user) {
        return user != null && "admin".equalsIgnoreCase(user.getRole());
    }

    public boolean isEmployer(User user) {
        return user != null && "employer".equalsIgnoreCase(user.getRole());
    }

    public boolean isSeeker(User user) {
        return user != null && "seeker".equalsIgnoreCase(user.getRole());
    }

    public void requireCanManageJob(User user, Job job) {
        requireRole(user, "admin", "employer");
        if (job == null) {
            throw new AuthException(404, "Job listing not found.");
        }
        if (!isAdmin(user) && !user.getId().equals(job.getEmployerId())) {
            throw new AuthException(403, "Forbidden: You can only manage your own job postings.");
        }
    }

    public void requireCanAccessApplication(User user, Application app) {
        requireAuthenticated(user);
        if (app == null) {
            throw new AuthException(404, "Application not found.");
        }
        if (isAdmin(user)) return;
        if (isEmployer(user) && user.getId().equals(app.getEmployerId())) return;
        if (isSeeker(user) && user.getId().equals(app.getSeekerId())) return;
        throw new AuthException(403, "Forbidden: You are not authorized to access this application.");
    }

    public void requireCanModifyApplicationStatus(User user, Application app) {
        requireRole(user, "admin", "employer");
        if (app == null) {
            throw new AuthException(404, "Application not found.");
        }
        if (!isAdmin(user) && !user.getId().equals(app.getEmployerId())) {
            throw new AuthException(403, "Forbidden: You can only update applications for your own job postings.");
        }
    }

    public void requireCanModifyUser(User actor, String targetUserId) {
        requireAuthenticated(actor);
        if (isAdmin(actor)) return;
        if (!actor.getId().equals(targetUserId)) {
            throw new AuthException(403, "Forbidden: You cannot modify another user's profile.");
        }
    }

    public void requireCanAccessResume(User actor, String resumeUrl, List<User> allUsers, List<Application> allApplications) {
        requireAuthenticated(actor);
        if (isAdmin(actor)) return;

        // Owner seeker check
        if (resumeUrl.equals(actor.getResumeUrl())) {
            return;
        }

        // Check if an applicant owns this resume AND applied to a job owned by this employer
        if (isEmployer(actor) && allApplications != null) {
            for (Application app : allApplications) {
                if (actor.getId().equals(app.getEmployerId()) && resumeUrl.equals(app.getResumeUrl())) {
                    return;
                }
            }
        }

        // Also allow seeker if any of their own applications reference this resumeUrl
        if (isSeeker(actor) && allApplications != null) {
            for (Application app : allApplications) {
                if (actor.getId().equals(app.getSeekerId()) && resumeUrl.equals(app.getResumeUrl())) {
                    return;
                }
            }
        }

        throw new AuthException(403, "Forbidden: You are not authorized to access this private resume file.");
    }

    public boolean isValidRoleValue(String role) {
        return role != null && Arrays.asList("admin", "employer", "seeker").contains(role.toLowerCase());
    }
}
