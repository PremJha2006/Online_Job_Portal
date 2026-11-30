package com.jobportal.handler;

import com.jobportal.database.Database;
import com.jobportal.model.*;
import com.jobportal.security.AuthorizationService;
import com.jobportal.security.AuthorizationService.AuthException;
import com.jobportal.security.PasswordUtil;
import com.jobportal.security.SessionManager;
import com.jobportal.service.BackgroundTaskManager;
import com.jobportal.service.ResumeService;
import com.jobportal.service.ResumeService.ResumeUploadResult;
import com.jobportal.service.ResumeService.ResumeValidationException;
import com.jobportal.util.JsonUtil;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Central REST API HttpHandler enforcing session-token authentication, RBAC authorization,
 * input validation, safe resume handling, and structured JSON error responses.
 */
public class ApiHandler implements HttpHandler {
    private final Database db;
    private final SessionManager sessionManager;
    private final AuthorizationService authService;
    private final ResumeService resumeService;
    private final BackgroundTaskManager taskManager;

    public ApiHandler(Database db, SessionManager sessionManager, AuthorizationService authService,
                      ResumeService resumeService, BackgroundTaskManager taskManager) {
        this.db = db;
        this.sessionManager = sessionManager;
        this.authService = authService;
        this.resumeService = resumeService;
        this.taskManager = taskManager;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod().toUpperCase();
        String path = exchange.getRequestURI().getPath();

        if ("OPTIONS".equalsIgnoreCase(method)) {
            sendCorsResponse(exchange, 204, "");
            return;
        }

        try {
            User currentUser = authenticateRequest(exchange);
            Map<String, String> queryParams = parseQuery(exchange.getRequestURI().getQuery());

            // ================= AUTH ROUTES =================
            if (path.equals("/api/auth/login") && "POST".equalsIgnoreCase(method)) {
                handleLogin(exchange);
            } else if (path.equals("/api/auth/register") && "POST".equalsIgnoreCase(method)) {
                handleRegister(exchange);
            } else if (path.equals("/api/auth/logout") && "POST".equalsIgnoreCase(method)) {
                handleLogout(exchange);
            } else if (path.equals("/api/auth/me") && "GET".equalsIgnoreCase(method)) {
                handleGetMe(exchange, currentUser);
            } else if (path.equals("/api/auth/change-password") && "POST".equalsIgnoreCase(method)) {
                handleChangePassword(exchange, currentUser);
            } else if (path.equals("/api/auth/request-reset") && "POST".equalsIgnoreCase(method)) {
                handleRequestPasswordReset(exchange);
            } else if (path.equals("/api/auth/reset-password") && "POST".equalsIgnoreCase(method)) {
                handleResetPassword(exchange);
            }

            // ================= USERS ROUTES =================
            else if (path.equals("/api/users") && "GET".equalsIgnoreCase(method)) {
                handleGetUsers(exchange, currentUser, queryParams);
            } else if (path.equals("/api/users") && "POST".equalsIgnoreCase(method)) {
                handleCreateUser(exchange, currentUser);
            } else if (path.startsWith("/api/users/") && "GET".equalsIgnoreCase(method)) {
                String id = path.substring("/api/users/".length());
                handleGetUserById(exchange, currentUser, id);
            } else if (path.startsWith("/api/users/") && "PUT".equalsIgnoreCase(method)) {
                String id = path.substring("/api/users/".length());
                handleUpdateUser(exchange, currentUser, id);
            } else if (path.startsWith("/api/users/") && "DELETE".equalsIgnoreCase(method)) {
                String id = path.substring("/api/users/".length());
                handleDeleteUser(exchange, currentUser, id);
            }

            // ================= JOBS ROUTES =================
            else if (path.equals("/api/jobs") && "GET".equalsIgnoreCase(method)) {
                handleGetJobs(exchange, currentUser, queryParams);
            } else if (path.startsWith("/api/jobs/") && path.endsWith("/approval") && "PATCH".equalsIgnoreCase(method)) {
                String id = path.substring("/api/jobs/".length(), path.indexOf("/approval"));
                handleJobApproval(exchange, currentUser, id);
            } else if (path.startsWith("/api/jobs/") && "GET".equalsIgnoreCase(method)) {
                String id = path.substring("/api/jobs/".length());
                handleGetJobById(exchange, currentUser, id);
            } else if (path.equals("/api/jobs") && "POST".equalsIgnoreCase(method)) {
                handleCreateJob(exchange, currentUser);
            } else if (path.startsWith("/api/jobs/") && "PUT".equalsIgnoreCase(method)) {
                String id = path.substring("/api/jobs/".length());
                handleUpdateJob(exchange, currentUser, id);
            } else if (path.startsWith("/api/jobs/") && "DELETE".equalsIgnoreCase(method)) {
                String id = path.substring("/api/jobs/".length());
                handleDeleteJob(exchange, currentUser, id);
            }

            // ================= APPLICATIONS ROUTES =================
            else if (path.equals("/api/applications") && "GET".equalsIgnoreCase(method)) {
                handleGetApplications(exchange, currentUser, queryParams);
            } else if (path.startsWith("/api/applications/") && path.endsWith("/status") && "PATCH".equalsIgnoreCase(method)) {
                String id = path.substring("/api/applications/".length(), path.indexOf("/status"));
                handleUpdateAppStatus(exchange, currentUser, id);
            } else if (path.startsWith("/api/applications/") && path.endsWith("/notes") && "PATCH".equalsIgnoreCase(method)) {
                String id = path.substring("/api/applications/".length(), path.indexOf("/notes"));
                handleUpdateAppNotes(exchange, currentUser, id);
            } else if (path.startsWith("/api/applications/") && "GET".equalsIgnoreCase(method)) {
                String id = path.substring("/api/applications/".length());
                handleGetApplicationById(exchange, currentUser, id);
            } else if (path.equals("/api/applications") && "POST".equalsIgnoreCase(method)) {
                handleCreateApplication(exchange, currentUser);
            }

            // ================= PROVIDER APPLICATIONS ("APPLY TO BE JOB PROVIDER") =================
            else if (path.equals("/api/provider-applications") && "GET".equalsIgnoreCase(method)) {
                handleGetProviderApplications(exchange, currentUser, queryParams);
            } else if (path.equals("/api/provider-applications") && "POST".equalsIgnoreCase(method)) {
                handleSubmitProviderApplication(exchange, currentUser);
            } else if (path.startsWith("/api/provider-applications/") && path.endsWith("/review") && "PATCH".equalsIgnoreCase(method)) {
                String id = path.substring("/api/provider-applications/".length(), path.indexOf("/review"));
                handleReviewProviderApplication(exchange, currentUser, id);
            }

            // ================= SAVED JOBS =================
            else if (path.equals("/api/saved-jobs") && "GET".equalsIgnoreCase(method)) {
                authService.requireRole(currentUser, "seeker", "admin");
                String seekerId = authService.isAdmin(currentUser) && queryParams.containsKey("seekerId")
                    ? queryParams.get("seekerId")
                    : currentUser.getId();
                sendJsonResponse(exchange, 200, JsonUtil.toJson(db.getSavedJobs(seekerId)));
            } else if (path.equals("/api/saved-jobs/toggle") && "POST".equalsIgnoreCase(method)) {
                handleToggleSaveJob(exchange, currentUser);
            }

            // ================= MESSAGES =================
            else if (path.equals("/api/messages") && "GET".equalsIgnoreCase(method)) {
                handleGetMessages(exchange, currentUser, queryParams);
            } else if (path.equals("/api/messages") && "POST".equalsIgnoreCase(method)) {
                handleSendMessage(exchange, currentUser);
            }

            // ================= NOTIFICATIONS =================
            else if (path.equals("/api/notifications") && "GET".equalsIgnoreCase(method)) {
                authService.requireAuthenticated(currentUser);
                sendJsonResponse(exchange, 200, JsonUtil.toJson(db.getNotificationsForUser(currentUser.getId())));
            } else if (path.equals("/api/notifications/read") && "PATCH".equalsIgnoreCase(method)) {
                authService.requireAuthenticated(currentUser);
                db.markNotificationsRead(currentUser.getId());
                Map<String, Object> res = new HashMap<>();
                res.put("success", true);
                sendJsonResponse(exchange, 200, JsonUtil.toJson(res));
            }

            // ================= ACTIVITY LOGS & SETTINGS =================
            else if (path.equals("/api/activity-logs") && "GET".equalsIgnoreCase(method)) {
                authService.requireRole(currentUser, "admin");
                int limit = 50;
                if (queryParams.containsKey("limit")) {
                    try { limit = Integer.parseInt(queryParams.get("limit")); } catch (Exception ignored) {}
                }
                sendJsonResponse(exchange, 200, JsonUtil.toJson(db.getActivityLogs(limit)));
            } else if (path.equals("/api/settings") && "GET".equalsIgnoreCase(method)) {
                sendJsonResponse(exchange, 200, JsonUtil.toJson(db.getSettings()));
            } else if (path.equals("/api/settings") && "PUT".equalsIgnoreCase(method)) {
                handleUpdateSettings(exchange, currentUser);
            }

            // ================= STATS =================
            else if (path.equals("/api/stats/public") && "GET".equalsIgnoreCase(method)) {
                handleGetPublicStats(exchange);
            } else if (path.equals("/api/stats/admin") && "GET".equalsIgnoreCase(method)) {
                authService.requireRole(currentUser, "admin");
                sendJsonResponse(exchange, 200, JsonUtil.toJson(db.getAdminStats()));
            } else if (path.startsWith("/api/stats/employer/") && "GET".equalsIgnoreCase(method)) {
                String empId = path.substring("/api/stats/employer/".length());
                authService.requireRole(currentUser, "admin", "employer");
                if (!authService.isAdmin(currentUser) && !currentUser.getId().equals(empId)) {
                    throw new AuthException(403, "Forbidden: You can only view analytics for your own employer account.");
                }
                sendJsonResponse(exchange, 200, JsonUtil.toJson(db.getEmployerStats(empId)));
            }

            // ================= RESET DATABASE =================
            else if (path.equals("/api/reset-data") && "POST".equalsIgnoreCase(method)) {
                authService.requireRole(currentUser, "admin");
                db.resetToSeed();
                sessionManager.cleanupExpiredTokens();
                Map<String, String> res = new HashMap<>();
                res.put("message", "Database reset to default seed data successfully");
                sendJsonResponse(exchange, 200, JsonUtil.toJson(res));
            }

            // ================= UPLOAD RESUME =================
            else if (path.equals("/api/upload-resume") && "POST".equalsIgnoreCase(method)) {
                handleUploadResume(exchange, currentUser);
            }

            else {
                sendErrorResponse(exchange, 404, "Endpoint not found: " + path);
            }

        } catch (AuthException ae) {
            sendErrorResponse(exchange, ae.getStatusCode(), ae.getMessage());
        } catch (ResumeValidationException rve) {
            sendErrorResponse(exchange, 400, rve.getMessage());
        } catch (IllegalArgumentException | IllegalStateException ie) {
            sendErrorResponse(exchange, 400, ie.getMessage());
        } catch (Exception e) {
            e.printStackTrace();
            sendErrorResponse(exchange, 500, "An internal server error occurred.");
        }
    }

    private User authenticateRequest(HttpExchange exchange) {
        String token = extractToken(exchange);
        if (token == null || token.isBlank()) {
            return null;
        }
        String userId = sessionManager.getUserIdForToken(token);
        if (userId == null) {
            return null;
        }
        return db.getUserById(userId);
    }

    public static String extractToken(HttpExchange exchange) {
        String authHeader = exchange.getRequestHeaders().getFirst("Authorization");
        if (authHeader != null && authHeader.toLowerCase(Locale.ROOT).startsWith("bearer ")) {
            return authHeader.substring(7).trim();
        }
        String xToken = exchange.getRequestHeaders().getFirst("X-Auth-Token");
        if (xToken != null && !xToken.isBlank()) {
            return xToken.trim();
        }
        return null;
    }

    // ================= AUTH HANDLERS =================

    private void handleLogin(HttpExchange exchange) throws IOException {
        Map<String, Object> map = JsonUtil.parseObject(readBody(exchange));
        String email = JsonUtil.getStr(map, "email", "").trim();
        String password = JsonUtil.getStr(map, "password", "");

        if (email.isEmpty() || password.isEmpty()) {
            sendErrorResponse(exchange, 400, "Email and password are required.");
            return;
        }

        User user = db.getUserByEmail(email);
        if (user == null || !PasswordUtil.verifyPassword(password, user.getPassword())) {
            sendErrorResponse(exchange, 401, "Invalid email or password.");
            return;
        }

        if ("suspended".equalsIgnoreCase(user.getStatus())) {
            sendErrorResponse(exchange, 403, "Your account has been suspended. Please contact administrator.");
            return;
        }

        // Seamless legacy hash migration to PBKDF2WithHmacSHA256
        if (PasswordUtil.needsRehash(user.getPassword())) {
            String upgradedHash = PasswordUtil.hashPassword(password);
            db.updatePasswordHash(user.getId(), upgradedHash);
            user.setPassword(upgradedHash);
        }

        String token = sessionManager.createSession(user.getId());
        if (taskManager != null) {
            taskManager.submitAsync(() -> db.logActivity("user_login", user.getName(), user.getRole(), user.getName() + " logged in"));
        } else {
            db.logActivity("user_login", user.getName(), user.getRole(), user.getName() + " logged in");
        }

        Map<String, Object> resp = new HashMap<>();
        resp.put("token", token);
        resp.put("user", user);
        resp.put("message", "Logged in successfully");
        sendJsonResponse(exchange, 200, JsonUtil.toJson(resp));
    }

    private void handleRegister(HttpExchange exchange) throws IOException {
        Map<String, Object> map = JsonUtil.parseObject(readBody(exchange));
        String email = JsonUtil.getStr(map, "email", "").trim();
        String name = JsonUtil.getStr(map, "name", "").trim();
        String password = JsonUtil.getStr(map, "password", "");
        String requestedRole = JsonUtil.getStr(map, "role", "seeker").trim().toLowerCase(Locale.ROOT);

        if (name.isEmpty() || email.isEmpty() || !email.contains("@")) {
            sendErrorResponse(exchange, 400, "Valid full name and email address are required.");
            return;
        }
        String strengthError = PasswordUtil.validateStrength(password);
        if (strengthError != null) {
            sendErrorResponse(exchange, 400, strengthError);
            return;
        }
        // Prevent self-registration as admin
        if ("admin".equals(requestedRole)) {
            sendErrorResponse(exchange, 403, "Cannot self-register an Administrator account.");
            return;
        }
        String finalRole = "employer".equals(requestedRole) ? "employer" : "seeker";

        if (!db.getSettings().isAllowNewRegistrations()) {
            sendErrorResponse(exchange, 403, "New user registrations are currently disabled by administrator.");
            return;
        }

        if (db.getUserByEmail(email) != null) {
            sendErrorResponse(exchange, 400, "An account with this email already exists.");
            return;
        }

        User user = new User();
        user.setName(name);
        user.setEmail(email);
        user.setPassword(PasswordUtil.hashPassword(password));
        user.setRole(finalRole);
        user.setCompanyName(JsonUtil.getStr(map, "companyName", ""));
        user.setTitle(JsonUtil.getStr(map, "title", ""));
        user.setPhone(JsonUtil.getStr(map, "phone", ""));
        user.setLocation(JsonUtil.getStr(map, "location", ""));
        user.setStatus("active");

        User created = db.createUser(user);
        String token = sessionManager.createSession(created.getId());

        Map<String, Object> resp = new HashMap<>();
        resp.put("token", token);
        resp.put("user", created);
        resp.put("message", "Account created successfully");
        sendJsonResponse(exchange, 201, JsonUtil.toJson(resp));
    }

    private void handleLogout(HttpExchange exchange) throws IOException {
        String token = extractToken(exchange);
        if (token != null) {
            sessionManager.invalidateSession(token);
        }
        Map<String, Object> resp = new HashMap<>();
        resp.put("success", true);
        resp.put("message", "Logged out successfully");
        sendJsonResponse(exchange, 200, JsonUtil.toJson(resp));
    }

    private void handleGetMe(HttpExchange exchange, User currentUser) throws IOException {
        authService.requireAuthenticated(currentUser);
        Map<String, Object> resp = new HashMap<>();
        resp.put("user", currentUser);
        sendJsonResponse(exchange, 200, JsonUtil.toJson(resp));
    }

    private void handleChangePassword(HttpExchange exchange, User currentUser) throws IOException {
        authService.requireAuthenticated(currentUser);
        Map<String, Object> map = JsonUtil.parseObject(readBody(exchange));
        String currentPassword = JsonUtil.getStr(map, "currentPassword", "");
        String newPassword = JsonUtil.getStr(map, "newPassword", "");

        if (!PasswordUtil.verifyPassword(currentPassword, currentUser.getPassword())) {
            sendErrorResponse(exchange, 401, "Current password is incorrect.");
            return;
        }
        String strengthError = PasswordUtil.validateStrength(newPassword);
        if (strengthError != null) {
            sendErrorResponse(exchange, 400, strengthError);
            return;
        }

        db.updatePasswordHash(currentUser.getId(), PasswordUtil.hashPassword(newPassword));
        sessionManager.invalidateUserSessions(currentUser.getId());
        String newToken = sessionManager.createSession(currentUser.getId());
        db.logActivity("password_changed", currentUser.getName(), currentUser.getRole(), "Updated account password");

        Map<String, Object> resp = new HashMap<>();
        resp.put("success", true);
        resp.put("token", newToken);
        resp.put("message", "Password updated securely.");
        sendJsonResponse(exchange, 200, JsonUtil.toJson(resp));
    }

    private void handleRequestPasswordReset(HttpExchange exchange) throws IOException {
        Map<String, Object> map = JsonUtil.parseObject(readBody(exchange));
        String email = JsonUtil.getStr(map, "email", "").trim();
        if (email.isEmpty()) {
            sendErrorResponse(exchange, 400, "Email is required.");
            return;
        }
        User user = db.getUserByEmail(email);
        if (user != null) {
            sessionManager.createPasswordResetToken(user.getId());
            db.logActivity("password_reset_requested", user.getName(), user.getRole(), "Password reset token issued");
        }
        Map<String, Object> resp = new HashMap<>();
        resp.put("success", true);
        resp.put("message", "If an account exists for that email, a password reset instruction has been generated.");
        sendJsonResponse(exchange, 200, JsonUtil.toJson(resp));
    }

    private void handleResetPassword(HttpExchange exchange) throws IOException {
        Map<String, Object> map = JsonUtil.parseObject(readBody(exchange));
        String token = JsonUtil.getStr(map, "resetToken", "");
        String newPassword = JsonUtil.getStr(map, "newPassword", "");

        String strengthError = PasswordUtil.validateStrength(newPassword);
        if (strengthError != null) {
            sendErrorResponse(exchange, 400, strengthError);
            return;
        }
        String userId = sessionManager.consumePasswordResetToken(token);
        if (userId == null) {
            sendErrorResponse(exchange, 400, "Invalid or expired password reset token.");
            return;
        }
        db.updatePasswordHash(userId, PasswordUtil.hashPassword(newPassword));
        sessionManager.invalidateUserSessions(userId);
        db.logActivity("password_reset_completed", userId, "system", "Completed password reset");

        Map<String, Object> resp = new HashMap<>();
        resp.put("success", true);
        resp.put("message", "Password has been reset successfully. Please sign in.");
        sendJsonResponse(exchange, 200, JsonUtil.toJson(resp));
    }

    // ================= USERS HANDLERS =================

    private void handleGetUsers(HttpExchange exchange, User currentUser, Map<String, String> queryParams) throws IOException {
        authService.requireRole(currentUser, "admin");
        List<User> users = db.getAllUsers();
        String role = queryParams.get("role");
        String status = queryParams.get("status");
        String search = queryParams.get("search");

        if (role != null && !role.equalsIgnoreCase("All") && !role.isEmpty()) {
            users.removeIf(u -> !role.equalsIgnoreCase(u.getRole()));
        }
        if (status != null && !status.equalsIgnoreCase("All") && !status.isEmpty()) {
            users.removeIf(u -> !status.equalsIgnoreCase(u.getStatus()));
        }
        if (search != null && !search.isEmpty()) {
            String q = search.toLowerCase();
            users.removeIf(u -> !(u.getName().toLowerCase().contains(q) || u.getEmail().toLowerCase().contains(q)));
        }

        sendJsonResponse(exchange, 200, JsonUtil.toJson(users));
    }

    private void handleGetUserById(HttpExchange exchange, User currentUser, String id) throws IOException {
        authService.requireCanModifyUser(currentUser, id);
        User user = db.getUserById(id);
        if (user == null) {
            sendErrorResponse(exchange, 404, "User not found.");
            return;
        }
        sendJsonResponse(exchange, 200, JsonUtil.toJson(user));
    }

    private void handleCreateUser(HttpExchange exchange, User currentUser) throws IOException {
        authService.requireRole(currentUser, "admin");
        Map<String, Object> map = JsonUtil.parseObject(readBody(exchange));
        String name = JsonUtil.getStr(map, "name", "").trim();
        String email = JsonUtil.getStr(map, "email", "").trim();
        String role = JsonUtil.getStr(map, "role", "seeker").trim().toLowerCase(Locale.ROOT);
        String password = JsonUtil.getStr(map, "password", "");

        if (name.isEmpty() || email.isEmpty() || !email.contains("@")) {
            sendErrorResponse(exchange, 400, "Valid name and email are required.");
            return;
        }
        if (!authService.isValidRoleValue(role)) {
            sendErrorResponse(exchange, 400, "Invalid user role specified.");
            return;
        }
        String pwdError = PasswordUtil.validateStrength(password);
        if (pwdError != null) {
            sendErrorResponse(exchange, 400, pwdError);
            return;
        }
        if (db.getUserByEmail(email) != null) {
            sendErrorResponse(exchange, 400, "User with this email already exists.");
            return;
        }

        User u = new User();
        u.setName(name);
        u.setEmail(email);
        u.setPassword(PasswordUtil.hashPassword(password));
        u.setRole(role);
        u.setStatus(JsonUtil.getStr(map, "status", "active"));
        u.setCompanyName(JsonUtil.getStr(map, "companyName", ""));
        u.setTitle(JsonUtil.getStr(map, "title", ""));

        User created = db.createUser(u);
        sendJsonResponse(exchange, 201, JsonUtil.toJson(created));
    }

    private void handleUpdateUser(HttpExchange exchange, User currentUser, String id) throws IOException {
        authService.requireCanModifyUser(currentUser, id);
        Map<String, Object> map = JsonUtil.parseObject(readBody(exchange));
        User updates = new User();
        if (map.containsKey("name")) updates.setName(JsonUtil.getStr(map, "name", ""));
        if (map.containsKey("email")) updates.setEmail(JsonUtil.getStr(map, "email", ""));
        // Only admins can alter role or status (prevents vertical privilege escalation)
        if (authService.isAdmin(currentUser)) {
            if (map.containsKey("role")) {
                String requestedRole = JsonUtil.getStr(map, "role", "");
                if (!authService.isValidRoleValue(requestedRole)) {
                    sendErrorResponse(exchange, 400, "Invalid role.");
                    return;
                }
                updates.setRole(requestedRole.toLowerCase(Locale.ROOT));
            }
            if (map.containsKey("status")) updates.setStatus(JsonUtil.getStr(map, "status", ""));
        }
        if (map.containsKey("companyName")) updates.setCompanyName(JsonUtil.getStr(map, "companyName", ""));
        if (map.containsKey("companyWebsite")) updates.setCompanyWebsite(JsonUtil.getStr(map, "companyWebsite", ""));
        if (map.containsKey("industry")) updates.setIndustry(JsonUtil.getStr(map, "industry", ""));
        if (map.containsKey("title")) updates.setTitle(JsonUtil.getStr(map, "title", ""));
        if (map.containsKey("phone")) updates.setPhone(JsonUtil.getStr(map, "phone", ""));
        if (map.containsKey("location")) updates.setLocation(JsonUtil.getStr(map, "location", ""));
        if (map.containsKey("bio")) updates.setBio(JsonUtil.getStr(map, "bio", ""));
        if (map.containsKey("skills")) updates.setSkills(JsonUtil.getStringList(map, "skills"));
        if (map.containsKey("experienceYears")) updates.setExperienceYears(JsonUtil.getInt(map, "experienceYears", 0));
        if (map.containsKey("portfolioUrl")) updates.setPortfolioUrl(JsonUtil.getStr(map, "portfolioUrl", ""));

        User updated = db.updateUser(id, updates);
        if (updated == null) {
            sendErrorResponse(exchange, 404, "User not found.");
            return;
        }
        sendJsonResponse(exchange, 200, JsonUtil.toJson(updated));
    }

    private void handleDeleteUser(HttpExchange exchange, User currentUser, String id) throws IOException {
        authService.requireRole(currentUser, "admin");
        if (currentUser.getId().equals(id)) {
            sendErrorResponse(exchange, 400, "Administrators cannot delete their own active account.");
            return;
        }
        boolean deleted = db.deleteUser(id);
        if (!deleted) {
            sendErrorResponse(exchange, 404, "User not found.");
            return;
        }
        sessionManager.invalidateUserSessions(id);
        Map<String, Object> res = new HashMap<>();
        res.put("success", true);
        res.put("message", "User deleted successfully");
        sendJsonResponse(exchange, 200, JsonUtil.toJson(res));
    }

    // ================= JOBS HANDLERS =================

    private void handleGetJobs(HttpExchange exchange, User currentUser, Map<String, String> queryParams) throws IOException {
        Map<String, String> effectiveFilters = new HashMap<>(queryParams);
        boolean canSeeUnapproved = authService.isAdmin(currentUser)
            || (authService.isEmployer(currentUser) && currentUser.getId().equals(queryParams.get("employerId")));

        if (!canSeeUnapproved) {
            effectiveFilters.put("approvalStatus", "approved");
            effectiveFilters.put("status", "active");
        }
        List<Job> jobs = db.getJobs(effectiveFilters);
        sendJsonResponse(exchange, 200, JsonUtil.toJson(jobs));
    }

    private void handleGetJobById(HttpExchange exchange, User currentUser, String id) throws IOException {
        Job j = db.getJobById(id, true);
        if (j == null) {
            sendErrorResponse(exchange, 404, "Job listing not found.");
            return;
        }
        boolean isPublic = "approved".equalsIgnoreCase(j.getApprovalStatus()) && "active".equalsIgnoreCase(j.getStatus());
        if (!isPublic) {
            if (!authService.isAdmin(currentUser) && !(authService.isEmployer(currentUser) && currentUser.getId().equals(j.getEmployerId()))) {
                sendErrorResponse(exchange, 403, "Forbidden: Job listing is pending or closed.");
                return;
            }
        }
        sendJsonResponse(exchange, 200, JsonUtil.toJson(j));
    }

    private void handleCreateJob(HttpExchange exchange, User currentUser) throws IOException {
        authService.requireRole(currentUser, "admin", "employer");
        Map<String, Object> map = JsonUtil.parseObject(readBody(exchange));

        String title = JsonUtil.getStr(map, "title", "").trim();
        String description = JsonUtil.getStr(map, "description", "").trim();
        int salaryMin = JsonUtil.getInt(map, "salaryMin", 0);
        int salaryMax = JsonUtil.getInt(map, "salaryMax", 0);

        if (title.isEmpty() || description.isEmpty()) {
            sendErrorResponse(exchange, 400, "Job title and description are required.");
            return;
        }
        if (salaryMin < 0 || salaryMax < 0 || (salaryMax > 0 && salaryMin > salaryMax)) {
            sendErrorResponse(exchange, 400, "Salary range is invalid.");
            return;
        }

        Job j = new Job();
        j.setTitle(title);
        j.setCategory(JsonUtil.getStr(map, "category", "Software Engineering"));
        j.setJobType(JsonUtil.getStr(map, "jobType", "Full-time"));
        j.setWorkplaceType(JsonUtil.getStr(map, "workplaceType", "Remote"));
        j.setLocation(JsonUtil.getStr(map, "location", "Remote"));
        j.setSalaryMin(salaryMin);
        j.setSalaryMax(salaryMax);
        j.setExperienceLevel(JsonUtil.getStr(map, "experienceLevel", "Mid-Level"));
        j.setDescription(description);
        j.setRequirements(JsonUtil.getStringList(map, "requirements"));
        j.setBenefits(JsonUtil.getStringList(map, "benefits"));
        j.setSkills(JsonUtil.getStringList(map, "skills"));
        j.setDeadline(JsonUtil.getStr(map, "deadline", ""));

        Job created = db.createJob(j, currentUser);
        sendJsonResponse(exchange, 201, JsonUtil.toJson(created));
    }

    private void handleUpdateJob(HttpExchange exchange, User currentUser, String id) throws IOException {
        Job existing = db.getJobById(id, false);
        authService.requireCanManageJob(currentUser, existing);

        Map<String, Object> map = JsonUtil.parseObject(readBody(exchange));
        Job j = new Job();
        if (map.containsKey("title")) j.setTitle(JsonUtil.getStr(map, "title", ""));
        if (map.containsKey("category")) j.setCategory(JsonUtil.getStr(map, "category", ""));
        if (map.containsKey("jobType")) j.setJobType(JsonUtil.getStr(map, "jobType", ""));
        if (map.containsKey("workplaceType")) j.setWorkplaceType(JsonUtil.getStr(map, "workplaceType", ""));
        if (map.containsKey("location")) j.setLocation(JsonUtil.getStr(map, "location", ""));
        if (map.containsKey("salaryMin")) j.setSalaryMin(JsonUtil.getInt(map, "salaryMin", 0));
        if (map.containsKey("salaryMax")) j.setSalaryMax(JsonUtil.getInt(map, "salaryMax", 0));
        if (map.containsKey("experienceLevel")) j.setExperienceLevel(JsonUtil.getStr(map, "experienceLevel", ""));
        if (map.containsKey("description")) j.setDescription(JsonUtil.getStr(map, "description", ""));
        if (map.containsKey("requirements")) j.setRequirements(JsonUtil.getStringList(map, "requirements"));
        if (map.containsKey("benefits")) j.setBenefits(JsonUtil.getStringList(map, "benefits"));
        if (map.containsKey("skills")) j.setSkills(JsonUtil.getStringList(map, "skills"));
        if (map.containsKey("status")) j.setStatus(JsonUtil.getStr(map, "status", ""));
        if (map.containsKey("deadline")) j.setDeadline(JsonUtil.getStr(map, "deadline", ""));

        Job updated = db.updateJob(id, j, currentUser);
        sendJsonResponse(exchange, 200, JsonUtil.toJson(updated));
    }

    private void handleJobApproval(HttpExchange exchange, User currentUser, String id) throws IOException {
        authService.requireRole(currentUser, "admin");
        Map<String, Object> map = JsonUtil.parseObject(readBody(exchange));
        String approvalStatus = JsonUtil.getStr(map, "approvalStatus", "pending");
        String rejectionReason = JsonUtil.getStr(map, "rejectionReason", "");

        if (!Arrays.asList("approved", "rejected", "pending").contains(approvalStatus.toLowerCase(Locale.ROOT))) {
            sendErrorResponse(exchange, 400, "Invalid approval status.");
            return;
        }

        Job updated = db.updateJobApproval(id, approvalStatus, rejectionReason, currentUser);
        if (updated == null) {
            sendErrorResponse(exchange, 404, "Job not found.");
            return;
        }
        Map<String, Object> resp = new HashMap<>();
        resp.put("job", updated);
        resp.put("message", "Job " + approvalStatus + " successfully");
        sendJsonResponse(exchange, 200, JsonUtil.toJson(resp));
    }

    private void handleDeleteJob(HttpExchange exchange, User currentUser, String id) throws IOException {
        Job existing = db.getJobById(id, false);
        authService.requireCanManageJob(currentUser, existing);
        db.deleteJob(id, currentUser);
        Map<String, Object> res = new HashMap<>();
        res.put("success", true);
        res.put("message", "Job deleted successfully");
        sendJsonResponse(exchange, 200, JsonUtil.toJson(res));
    }

    // ================= APPLICATIONS HANDLERS =================

    private void handleGetApplications(HttpExchange exchange, User currentUser, Map<String, String> queryParams) throws IOException {
        authService.requireAuthenticated(currentUser);
        Map<String, String> scopedFilters = new HashMap<>(queryParams);

        if (authService.isSeeker(currentUser)) {
            scopedFilters.put("seekerId", currentUser.getId());
            scopedFilters.remove("employerId");
        } else if (authService.isEmployer(currentUser)) {
            scopedFilters.put("employerId", currentUser.getId());
            scopedFilters.remove("seekerId");
        }

        List<Application> list = db.getApplications(scopedFilters);
        sendJsonResponse(exchange, 200, JsonUtil.toJson(list));
    }

    private void handleGetApplicationById(HttpExchange exchange, User currentUser, String id) throws IOException {
        Application a = db.getApplicationById(id);
        authService.requireCanAccessApplication(currentUser, a);
        sendJsonResponse(exchange, 200, JsonUtil.toJson(a));
    }

    private void handleCreateApplication(HttpExchange exchange, User currentUser) throws IOException {
        authService.requireRole(currentUser, "seeker");
        Map<String, Object> map = JsonUtil.parseObject(readBody(exchange));

        String jobId = JsonUtil.getStr(map, "jobId", "").trim();
        if (jobId.isEmpty()) {
            sendErrorResponse(exchange, 400, "jobId is required.");
            return;
        }

        Application app = new Application();
        app.setJobId(jobId);
        app.setSeekerId(currentUser.getId());
        app.setApplicantName(JsonUtil.getStr(map, "applicantName", currentUser.getName()));
        app.setApplicantEmail(JsonUtil.getStr(map, "applicantEmail", currentUser.getEmail()));
        app.setApplicantPhone(JsonUtil.getStr(map, "applicantPhone", currentUser.getPhone()));
        app.setApplicantTitle(JsonUtil.getStr(map, "applicantTitle", currentUser.getTitle()));
        app.setExperienceYears(JsonUtil.getInt(map, "experienceYears", currentUser.getExperienceYears()));
        List<String> skills = JsonUtil.getStringList(map, "skills");
        app.setSkills(skills.isEmpty() ? currentUser.getSkills() : skills);
        app.setResumeFileName(JsonUtil.getStr(map, "resumeFileName", currentUser.getResumeFileName()));
        app.setResumeUrl(JsonUtil.getStr(map, "resumeUrl", currentUser.getResumeUrl()));
        app.setPortfolioUrl(JsonUtil.getStr(map, "portfolioUrl", currentUser.getPortfolioUrl()));
        app.setCoverLetter(JsonUtil.getStr(map, "coverLetter", ""));

        try {
            Application created = db.createApplication(app, currentUser);
            sendJsonResponse(exchange, 201, JsonUtil.toJson(created));
        } catch (Exception e) {
            sendErrorResponse(exchange, 400, e.getMessage());
        }
    }

    private void handleUpdateAppStatus(HttpExchange exchange, User currentUser, String id) throws IOException {
        Application existing = db.getApplicationById(id);
        authService.requireCanModifyApplicationStatus(currentUser, existing);

        Map<String, Object> map = JsonUtil.parseObject(readBody(exchange));
        String status = JsonUtil.getStr(map, "status", "submitted");
        String note = JsonUtil.getStr(map, "note", "");

        Application updated = db.updateApplicationStatus(id, status, note, currentUser);
        Map<String, Object> res = new HashMap<>();
        res.put("application", updated);
        res.put("message", "Application status updated successfully");
        sendJsonResponse(exchange, 200, JsonUtil.toJson(res));
    }

    private void handleUpdateAppNotes(HttpExchange exchange, User currentUser, String id) throws IOException {
        Application existing = db.getApplicationById(id);
        authService.requireCanModifyApplicationStatus(currentUser, existing);

        Map<String, Object> map = JsonUtil.parseObject(readBody(exchange));
        String notes = map.containsKey("notes") ? JsonUtil.getStr(map, "notes", "") : null;
        int rating = map.containsKey("rating") ? JsonUtil.getInt(map, "rating", 0) : 0;

        Application updated = db.updateApplicationNotes(id, notes, rating);
        sendJsonResponse(exchange, 200, JsonUtil.toJson(updated));
    }

    // ================= PROVIDER APPLICATION HANDLERS =================

    private void handleGetProviderApplications(HttpExchange exchange, User currentUser, Map<String, String> queryParams) throws IOException {
        if (authService.isAdmin(currentUser)) {
            List<ProviderApplication> list = db.getProviderApplications(queryParams.get("status"), null);
            sendJsonResponse(exchange, 200, JsonUtil.toJson(list));
            return;
        }
        if (currentUser != null) {
            List<ProviderApplication> own = db.getProviderApplications(null, currentUser.getEmail());
            sendJsonResponse(exchange, 200, JsonUtil.toJson(own));
            return;
        }
        // Public status lookup requires BOTH email and applicationId to avoid enumeration
        String email = queryParams.get("email");
        String appId = queryParams.get("applicationId");
        if (email != null && !email.isBlank() && appId != null && !appId.isBlank()) {
            List<ProviderApplication> matches = db.getProviderApplications(null, email);
            matches.removeIf(p -> !appId.equalsIgnoreCase(p.getId()));
            sendJsonResponse(exchange, 200, JsonUtil.toJson(matches));
            return;
        }
        throw new AuthException(401, "Authentication or valid Application ID + Email required.");
    }

    private void handleSubmitProviderApplication(HttpExchange exchange, User currentUser) throws IOException {
        Map<String, Object> map = JsonUtil.parseObject(readBody(exchange));

        String applicantName = JsonUtil.getStr(map, "applicantName",
            currentUser != null ? currentUser.getName() : "").trim();
        String applicantEmail = JsonUtil.getStr(map, "applicantEmail",
            currentUser != null ? currentUser.getEmail() : "").trim();
        String companyName = JsonUtil.getStr(map, "companyName", "").trim();
        String industry = JsonUtil.getStr(map, "industry", "").trim();
        String companyWebsite = JsonUtil.getStr(map, "companyWebsite", "").trim();
        String regNo = JsonUtil.getStr(map, "businessRegistrationNumber", "").trim();
        String location = JsonUtil.getStr(map, "location", "").trim();
        String justification = JsonUtil.getStr(map, "justification", "").trim();
        String password = JsonUtil.getStr(map, "password", "");

        if (applicantName.isEmpty() || applicantEmail.isEmpty() || !applicantEmail.contains("@") || companyName.isEmpty() || justification.isEmpty()) {
            sendErrorResponse(exchange, 400, "Full name, valid email, company name, and hiring justification are required.");
            return;
        }

        if (currentUser != null && authService.isEmployer(currentUser)) {
            sendErrorResponse(exchange, 400, "Your account is already an active Job Provider.");
            return;
        }

        ProviderApplication pa = new ProviderApplication();
        pa.setApplicantUserId(currentUser != null ? currentUser.getId() : null);
        pa.setApplicantName(applicantName);
        pa.setApplicantEmail(applicantEmail);
        pa.setCompanyName(companyName);
        pa.setIndustry(industry);
        pa.setCompanyWebsite(companyWebsite);
        pa.setBusinessRegistrationNumber(regNo);
        pa.setLocation(location);
        pa.setJustification(justification);

        // If guest applicant has no existing account, require a strong password for their future employer login
        if (currentUser == null && db.getUserByEmail(applicantEmail) == null) {
            String pwdErr = PasswordUtil.validateStrength(password);
            if (pwdErr != null) {
                sendErrorResponse(exchange, 400, pwdErr);
                return;
            }
            pa.setAccountPasswordHash(PasswordUtil.hashPassword(password));
        }

        ProviderApplication created = db.submitProviderApplication(pa);
        Map<String, Object> resp = new HashMap<>();
        resp.put("application", created);
        resp.put("message", "Job Provider application submitted! Tracking ID: " + created.getId());
        sendJsonResponse(exchange, 201, JsonUtil.toJson(resp));
    }

    private void handleReviewProviderApplication(HttpExchange exchange, User currentUser, String id) throws IOException {
        authService.requireRole(currentUser, "admin");
        Map<String, Object> map = JsonUtil.parseObject(readBody(exchange));
        String decision = JsonUtil.getStr(map, "status", "approved");
        String adminNotes = JsonUtil.getStr(map, "adminNotes", "");

        if (!"approved".equalsIgnoreCase(decision) && !"rejected".equalsIgnoreCase(decision)) {
            sendErrorResponse(exchange, 400, "Decision status must be 'approved' or 'rejected'.");
            return;
        }

        ProviderApplication updated = db.reviewProviderApplication(id, decision, adminNotes, currentUser);
        if (updated == null) {
            sendErrorResponse(exchange, 404, "Provider application not found.");
            return;
        }
        Map<String, Object> resp = new HashMap<>();
        resp.put("application", updated);
        resp.put("message", "Job Provider application " + updated.getStatus() + " successfully.");
        sendJsonResponse(exchange, 200, JsonUtil.toJson(resp));
    }

    // ================= SAVED JOBS & MESSAGING =================

    private void handleToggleSaveJob(HttpExchange exchange, User currentUser) throws IOException {
        authService.requireRole(currentUser, "seeker");
        Map<String, Object> map = JsonUtil.parseObject(readBody(exchange));
        String jobId = JsonUtil.getStr(map, "jobId", "").trim();
        if (jobId.isEmpty()) {
            sendErrorResponse(exchange, 400, "jobId is required.");
            return;
        }
        boolean saved = db.toggleSaveJob(currentUser.getId(), jobId);
        Map<String, Object> res = new HashMap<>();
        res.put("saved", saved);
        sendJsonResponse(exchange, 200, JsonUtil.toJson(res));
    }

    private void handleGetMessages(HttpExchange exchange, User currentUser, Map<String, String> queryParams) throws IOException {
        authService.requireAuthenticated(currentUser);
        String targetUserId = authService.isAdmin(currentUser) && queryParams.containsKey("userId")
            ? queryParams.get("userId")
            : currentUser.getId();
        String jobId = queryParams.get("jobId");
        sendJsonResponse(exchange, 200, JsonUtil.toJson(db.getMessages(targetUserId, jobId)));
    }

    private void handleSendMessage(HttpExchange exchange, User currentUser) throws IOException {
        authService.requireAuthenticated(currentUser);
        Map<String, Object> map = JsonUtil.parseObject(readBody(exchange));

        String recipientId = JsonUtil.getStr(map, "recipientId", "").trim();
        String body = JsonUtil.getStr(map, "message", "").trim();
        if (body.isEmpty() || recipientId.isEmpty()) {
            sendErrorResponse(exchange, 400, "Message content and recipientId are required.");
            return;
        }

        User recipient = db.getUserById(recipientId);
        if (recipient == null) {
            sendErrorResponse(exchange, 404, "Recipient user not found.");
            return;
        }

        Message msg = new Message();
        msg.setRecipientId(recipient.getId());
        msg.setRecipientName(recipient.getName());
        msg.setJobId(JsonUtil.getStr(map, "jobId", ""));
        msg.setJobTitle(JsonUtil.getStr(map, "jobTitle", "Job Inquiry"));
        msg.setMessage(body);

        Message created = db.sendMessage(msg, currentUser);
        sendJsonResponse(exchange, 201, JsonUtil.toJson(created));
    }

    // ================= SETTINGS, PUBLIC STATS & RESUMES =================

    private void handleUpdateSettings(HttpExchange exchange, User currentUser) throws IOException {
        authService.requireRole(currentUser, "admin");
        Map<String, Object> map = JsonUtil.parseObject(readBody(exchange));

        SystemSettings s = db.getSettings();
        if (map.containsKey("portalName")) s.setPortalName(JsonUtil.getStr(map, "portalName", s.getPortalName()));
        if (map.containsKey("supportEmail")) s.setSupportEmail(JsonUtil.getStr(map, "supportEmail", s.getSupportEmail()));
        if (map.containsKey("allowNewRegistrations")) s.setAllowNewRegistrations(JsonUtil.getBool(map, "allowNewRegistrations", true));
        if (map.containsKey("autoApproveJobs")) s.setAutoApproveJobs(JsonUtil.getBool(map, "autoApproveJobs", false));
        if (map.containsKey("maintenanceMode")) s.setMaintenanceMode(JsonUtil.getBool(map, "maintenanceMode", false));
        if (map.containsKey("maxResumeSizeMB")) s.setMaxResumeSizeMB(JsonUtil.getInt(map, "maxResumeSizeMB", 10));
        if (map.containsKey("allowedResumeFormats")) {
            List<String> fmts = JsonUtil.getStringList(map, "allowedResumeFormats");
            if (!fmts.isEmpty()) s.setAllowedResumeFormats(fmts);
        }
        if (map.containsKey("categories")) {
            List<String> cats = JsonUtil.getStringList(map, "categories");
            if (!cats.isEmpty()) s.setCategories(cats);
        }

        SystemSettings updated = db.updateSettings(s, currentUser);
        Map<String, Object> res = new HashMap<>();
        res.put("settings", updated);
        res.put("message", "System settings updated successfully");
        sendJsonResponse(exchange, 200, JsonUtil.toJson(res));
    }

    private void handleGetPublicStats(HttpExchange exchange) throws IOException {
        Map<String, String> activeFilter = new HashMap<>();
        activeFilter.put("approvalStatus", "approved");
        activeFilter.put("status", "active");
        List<Job> activeJobs = db.getJobs(activeFilter);

        Set<String> companies = new HashSet<>();
        for (Job j : activeJobs) {
            if (j.getCompanyName() != null) companies.add(j.getCompanyName());
        }

        Map<String, Object> stats = new HashMap<>();
        stats.put("activeJobs", activeJobs.size());
        stats.put("companiesCount", Math.max(companies.size(), 1));
        sendJsonResponse(exchange, 200, JsonUtil.toJson(stats));
    }

    private void handleUploadResume(HttpExchange exchange, User currentUser) throws IOException {
        authService.requireRole(currentUser, "seeker", "admin");
        String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
        byte[] rawBytes = readBodyBytes(exchange);

        String fileName;
        byte[] fileBytes;

        if (contentType != null && contentType.toLowerCase(Locale.ROOT).contains("application/json")) {
            Map<String, Object> map = JsonUtil.parseObject(new String(rawBytes, StandardCharsets.UTF_8));
            fileName = JsonUtil.getStr(map, "fileName", "");
            String base64 = JsonUtil.getStr(map, "contentBase64", "");
            if (base64.contains(",")) {
                base64 = base64.substring(base64.indexOf(',') + 1);
            }
            if (base64.isBlank()) {
                sendErrorResponse(exchange, 400, "Resume file content is empty.");
                return;
            }
            try {
                fileBytes = Base64.getDecoder().decode(base64.trim());
            } catch (IllegalArgumentException e) {
                sendErrorResponse(exchange, 400, "Corrupted base64 file encoding.");
                return;
            }
        } else {
            fileName = exchange.getRequestHeaders().getFirst("X-File-Name");
            fileBytes = rawBytes;
        }

        ResumeUploadResult result = resumeService.storeResume(currentUser.getId(), fileName, fileBytes, db.getSettings());

        User updates = new User();
        updates.setResumeFileName(result.getOriginalFileName());
        updates.setResumeUrl(result.getFileUrl());
        db.updateUser(currentUser.getId(), updates);

        Map<String, Object> resp = new HashMap<>();
        resp.put("fileName", result.getOriginalFileName());
        resp.put("storedName", result.getStoredFileName());
        resp.put("fileUrl", result.getFileUrl());
        resp.put("size", result.getSizeBytes());
        resp.put("message", "Resume validated and uploaded securely.");
        sendJsonResponse(exchange, 200, JsonUtil.toJson(resp));
    }

    // ================= HELPER UTILITIES =================

    private String readBody(HttpExchange exchange) throws IOException {
        return new String(readBodyBytes(exchange), StandardCharsets.UTF_8);
    }

    private byte[] readBodyBytes(HttpExchange exchange) throws IOException {
        try (InputStream is = exchange.getRequestBody();
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int read;
            long total = 0;
            long maxPayload = 16L * 1024L * 1024L;
            while ((read = is.read(buffer)) != -1) {
                total += read;
                if (total > maxPayload) {
                    throw new IllegalArgumentException("Request payload exceeds maximum allowed size.");
                }
                baos.write(buffer, 0, read);
            }
            return baos.toByteArray();
        }
    }

    public static Map<String, String> parseQuery(String query) {
        Map<String, String> map = new HashMap<>();
        if (query == null || query.trim().isEmpty()) return map;
        for (String param : query.split("&")) {
            String[] pair = param.split("=");
            try {
                String key = URLDecoder.decode(pair[0], StandardCharsets.UTF_8.name());
                String value = pair.length > 1 ? URLDecoder.decode(pair[1], StandardCharsets.UTF_8.name()) : "";
                map.put(key, value);
            } catch (Exception ignored) {}
        }
        return map;
    }

    private void sendCorsResponse(HttpExchange exchange, int statusCode, String response) throws IOException {
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, PUT, PATCH, DELETE, OPTIONS");
        exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type, Authorization, X-Auth-Token, X-File-Name");
        byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(statusCode, bytes.length > 0 ? bytes.length : -1);
        if (bytes.length > 0) {
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        }
    }

    private void sendJsonResponse(HttpExchange exchange, int statusCode, String json) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, PUT, PATCH, DELETE, OPTIONS");
        exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type, Authorization, X-Auth-Token, X-File-Name");
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private void sendErrorResponse(HttpExchange exchange, int statusCode, String message) throws IOException {
        Map<String, String> err = new HashMap<>();
        err.put("error", message);
        sendJsonResponse(exchange, statusCode, JsonUtil.toJson(err));
    }
}
