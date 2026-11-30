package com.jobportal.database;

import com.jobportal.config.DatabaseConfig;
import com.jobportal.model.*;
import com.jobportal.security.PasswordUtil;
import com.jobportal.util.JsonUtil;

import java.sql.*;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.locks.ReentrantLock;

/**
 * JDBC-backed Database layer using a thread-safe ConnectionPool, PreparedStatements,
 * try-with-resources, explicit transactions with rollback, and safe schema migrations.
 */
public class Database {
    private static Database instance;
    private static final ReentrantLock INSTANCE_LOCK = new ReentrantLock();

    private final DatabaseConfig config;
    private final ConnectionPool pool;

    public Database(DatabaseConfig config) {
        this.config = config;
        try {
            this.pool = new ConnectionPool(config);
            SchemaMigrator.migrate(this.pool);
            seedIfEmpty();
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to initialize JDBC Database: " + e.getMessage(), e);
        }
    }

    public static Database getInstance() {
        if (instance == null) {
            INSTANCE_LOCK.lock();
            try {
                if (instance == null) {
                    instance = new Database(DatabaseConfig.load());
                }
            } finally {
                INSTANCE_LOCK.unlock();
            }
        }
        return instance;
    }

    public DatabaseConfig getConfig() {
        return config;
    }

    public ConnectionPool getPool() {
        return pool;
    }

    public void shutdown() {
        pool.shutdown();
    }

    // Functional interfaces for clean connection & transaction management
    @FunctionalInterface
    public interface SqlFunction<T> {
        T apply(Connection conn) throws SQLException;
    }

    public <T> T withConnection(SqlFunction<T> action) {
        Connection conn = null;
        try {
            conn = pool.borrowConnection();
            return action.apply(conn);
        } catch (SQLException e) {
            throw new RuntimeException("Database operation failed: " + e.getMessage(), e);
        } finally {
            pool.releaseConnection(conn);
        }
    }

    public <T> T withTransaction(SqlFunction<T> action) {
        Connection conn = null;
        try {
            conn = pool.borrowConnection();
            conn.setAutoCommit(false);
            T result = action.apply(conn);
            conn.commit();
            return result;
        } catch (SQLException | RuntimeException e) {
            if (conn != null) {
                try {
                    conn.rollback();
                } catch (SQLException ignored) {}
            }
            if (e instanceof RuntimeException) throw (RuntimeException) e;
            throw new RuntimeException("Database transaction rolled back: " + e.getMessage(), e);
        } finally {
            if (conn != null) {
                try {
                    conn.setAutoCommit(true);
                } catch (SQLException ignored) {}
                pool.releaseConnection(conn);
            }
        }
    }

    private void seedIfEmpty() {
        int userCount = withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM users");
                 ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        });
        if (userCount == 0) {
            resetToSeed();
        }
    }

    public void resetToSeed() {
        withTransaction(conn -> {
            String[] tables = {
                "notifications", "provider_applications", "activity_logs",
                "saved_jobs", "messages", "applications", "jobs", "users", "system_settings"
            };
            try (Statement st = conn.createStatement()) {
                for (String t : tables) {
                    st.executeUpdate("DELETE FROM " + t);
                }
            }

            for (User u : SeedData.getInitialUsers()) {
                insertUserRow(conn, u);
            }
            for (Job j : SeedData.getInitialJobs()) {
                insertJobRow(conn, j);
            }
            for (Application a : SeedData.getInitialApplications()) {
                insertApplicationRow(conn, a);
            }
            for (ProviderApplication pa : SeedData.getInitialProviderApplications()) {
                insertProviderAppRow(conn, pa);
            }
            for (Message m : SeedData.getInitialMessages()) {
                insertMessageRow(conn, m);
            }
            for (ActivityLog log : SeedData.getInitialLogs()) {
                insertActivityLogRow(conn, log);
            }
            for (Notification n : SeedData.getInitialNotifications()) {
                insertNotificationRow(conn, n);
            }

            try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO saved_jobs (seeker_id, job_id, saved_at) VALUES (?, ?, ?)")) {
                ps.setString(1, "u-seeker-1");
                ps.setString(2, "job-103");
                ps.setString(3, "2026-02-26T18:00:00.000Z");
                ps.executeUpdate();
            }

            saveSettingsRow(conn, new SystemSettings());
            return null;
        });
    }

    // ================= ACTIVITY LOGS =================

    public void logActivity(String action, String userName, String role, String details) {
        withConnection(conn -> {
            insertActivityLogRow(conn, createLogObject(action, userName, role, details));
            return null;
        });
    }

    private ActivityLog createLogObject(String action, String userName, String role, String details) {
        String id = "act-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 4);
        return new ActivityLog(
            id,
            action,
            userName != null ? userName : "System",
            role != null ? role : "system",
            details,
            Instant.now().toString()
        );
    }

    private void insertActivityLogRow(Connection conn, ActivityLog log) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
            "INSERT INTO activity_logs (id, action, user_name, role, details, timestamp) VALUES (?, ?, ?, ?, ?, ?)")) {
            ps.setString(1, log.getId());
            ps.setString(2, log.getAction());
            ps.setString(3, log.getUser());
            ps.setString(4, log.getRole());
            ps.setString(5, log.getDetails());
            ps.setString(6, log.getTimestamp());
            ps.executeUpdate();
        }
    }

    public List<ActivityLog> getActivityLogs(int limit) {
        int safeLimit = Math.min(200, Math.max(1, limit));
        return withConnection(conn -> {
            List<ActivityLog> list = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(
                "SELECT id, action, user_name, role, details, timestamp FROM activity_logs ORDER BY timestamp DESC LIMIT ?")) {
                ps.setInt(1, safeLimit);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(new ActivityLog(
                            rs.getString("id"),
                            rs.getString("action"),
                            rs.getString("user_name"),
                            rs.getString("role"),
                            rs.getString("details"),
                            rs.getString("timestamp")
                        ));
                    }
                }
            }
            return list;
        });
    }

    // ================= USERS =================

    public List<User> getAllUsers() {
        return withConnection(conn -> {
            List<User> list = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM users ORDER BY created_at DESC");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapUser(rs));
                }
            }
            return list;
        });
    }

    public User getUserById(String id) {
        if (id == null || id.isBlank()) return null;
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM users WHERE id = ?")) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? mapUser(rs) : null;
                }
            }
        });
    }

    public User getUserByEmail(String email) {
        if (email == null || email.isBlank()) return null;
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM users WHERE LOWER(email) = LOWER(?)")) {
                ps.setString(1, email.trim());
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? mapUser(rs) : null;
                }
            }
        });
    }

    public User createUser(User user) {
        return withTransaction(conn -> {
            if (user.getId() == null || user.getId().isEmpty()) {
                user.setId("u-" + (user.getRole() != null ? user.getRole() : "user") + "-" + System.currentTimeMillis());
            }
            if (user.getCreatedAt() == null) {
                user.setCreatedAt(Instant.now().toString());
            }
            if (user.getStatus() == null || user.getStatus().isEmpty()) {
                user.setStatus("active");
            }
            if (user.getPassword() != null && PasswordUtil.needsRehash(user.getPassword())) {
                user.setPassword(PasswordUtil.hashPassword(user.getPassword()));
            }
            insertUserRow(conn, user);
            insertActivityLogRow(conn, createLogObject("user_created", user.getName(), user.getRole(),
                "Created account for " + user.getName() + " (" + user.getRole() + ")"));
            return user;
        });
    }

    public User updateUser(String id, User updates) {
        return withTransaction(conn -> {
            User existing = null;
            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM users WHERE id = ?")) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) existing = mapUser(rs);
                }
            }
            if (existing == null) return null;

            if (updates.getName() != null) existing.setName(updates.getName());
            if (updates.getEmail() != null) existing.setEmail(updates.getEmail());
            if (updates.getPassword() != null && !updates.getPassword().isEmpty()) {
                existing.setPassword(PasswordUtil.needsRehash(updates.getPassword())
                    ? PasswordUtil.hashPassword(updates.getPassword()) : updates.getPassword());
            }
            if (updates.getRole() != null) existing.setRole(updates.getRole());
            if (updates.getStatus() != null) existing.setStatus(updates.getStatus());
            if (updates.getCompanyName() != null) existing.setCompanyName(updates.getCompanyName());
            if (updates.getCompanyWebsite() != null) existing.setCompanyWebsite(updates.getCompanyWebsite());
            if (updates.getCompanyLogo() != null) existing.setCompanyLogo(updates.getCompanyLogo());
            if (updates.getIndustry() != null) existing.setIndustry(updates.getIndustry());
            if (updates.getTitle() != null) existing.setTitle(updates.getTitle());
            if (updates.getPhone() != null) existing.setPhone(updates.getPhone());
            if (updates.getLocation() != null) existing.setLocation(updates.getLocation());
            if (updates.getBio() != null) existing.setBio(updates.getBio());
            if (updates.getSkills() != null) existing.setSkills(updates.getSkills());
            if (updates.getExperienceYears() > 0) existing.setExperienceYears(updates.getExperienceYears());
            if (updates.getPortfolioUrl() != null) existing.setPortfolioUrl(updates.getPortfolioUrl());
            if (updates.getGithubUrl() != null) existing.setGithubUrl(updates.getGithubUrl());
            if (updates.getLinkedinUrl() != null) existing.setLinkedinUrl(updates.getLinkedinUrl());
            if (updates.getResumeFileName() != null) existing.setResumeFileName(updates.getResumeFileName());
            if (updates.getResumeUrl() != null) existing.setResumeUrl(updates.getResumeUrl());

            updateUserRow(conn, existing);
            insertActivityLogRow(conn, createLogObject("user_updated", existing.getName(), existing.getRole(),
                "Updated account profile for " + existing.getName()));
            return existing;
        });
    }

    public void updatePasswordHash(String userId, String newHash) {
        withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("UPDATE users SET password_hash = ? WHERE id = ?")) {
                ps.setString(1, newHash);
                ps.setString(2, userId);
                ps.executeUpdate();
            }
            return null;
        });
    }

    public boolean deleteUser(String id) {
        return withTransaction(conn -> {
            User existing = null;
            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM users WHERE id = ?")) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) existing = mapUser(rs);
                }
            }
            if (existing == null) return false;

            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM saved_jobs WHERE seeker_id = ?")) {
                ps.setString(1, id);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM notifications WHERE user_id = ?")) {
                ps.setString(1, id);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM users WHERE id = ?")) {
                ps.setString(1, id);
                ps.executeUpdate();
            }

            insertActivityLogRow(conn, createLogObject("user_deleted", "Admin", "admin",
                "Deleted user account: " + existing.getName() + " (" + existing.getEmail() + ")"));
            return true;
        });
    }

    private void insertUserRow(Connection conn, User u) throws SQLException {
        String sql = "INSERT INTO users (id, name, email, password_hash, role, status, avatar, company_name, "
            + "company_website, company_logo, industry, title, phone, location, bio, skills_json, experience_years, "
            + "portfolio_url, github_url, linkedin_url, resume_file_name, resume_url, created_at) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, u.getId());
            ps.setString(2, u.getName());
            ps.setString(3, u.getEmail());
            ps.setString(4, u.getPassword());
            ps.setString(5, u.getRole());
            ps.setString(6, u.getStatus());
            ps.setString(7, u.getAvatar());
            ps.setString(8, u.getCompanyName());
            ps.setString(9, u.getCompanyWebsite());
            ps.setString(10, u.getCompanyLogo());
            ps.setString(11, u.getIndustry());
            ps.setString(12, u.getTitle());
            ps.setString(13, u.getPhone());
            ps.setString(14, u.getLocation());
            ps.setString(15, u.getBio());
            ps.setString(16, JsonUtil.toJson(u.getSkills()));
            ps.setInt(17, u.getExperienceYears());
            ps.setString(18, u.getPortfolioUrl());
            ps.setString(19, u.getGithubUrl());
            ps.setString(20, u.getLinkedinUrl());
            ps.setString(21, u.getResumeFileName());
            ps.setString(22, u.getResumeUrl());
            ps.setString(23, u.getCreatedAt());
            ps.executeUpdate();
        }
    }

    private void updateUserRow(Connection conn, User u) throws SQLException {
        String sql = "UPDATE users SET name=?, email=?, password_hash=?, role=?, status=?, avatar=?, company_name=?, "
            + "company_website=?, company_logo=?, industry=?, title=?, phone=?, location=?, bio=?, skills_json=?, "
            + "experience_years=?, portfolio_url=?, github_url=?, linkedin_url=?, resume_file_name=?, resume_url=? WHERE id=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, u.getName());
            ps.setString(2, u.getEmail());
            ps.setString(3, u.getPassword());
            ps.setString(4, u.getRole());
            ps.setString(5, u.getStatus());
            ps.setString(6, u.getAvatar());
            ps.setString(7, u.getCompanyName());
            ps.setString(8, u.getCompanyWebsite());
            ps.setString(9, u.getCompanyLogo());
            ps.setString(10, u.getIndustry());
            ps.setString(11, u.getTitle());
            ps.setString(12, u.getPhone());
            ps.setString(13, u.getLocation());
            ps.setString(14, u.getBio());
            ps.setString(15, JsonUtil.toJson(u.getSkills()));
            ps.setInt(16, u.getExperienceYears());
            ps.setString(17, u.getPortfolioUrl());
            ps.setString(18, u.getGithubUrl());
            ps.setString(19, u.getLinkedinUrl());
            ps.setString(20, u.getResumeFileName());
            ps.setString(21, u.getResumeUrl());
            ps.setString(22, u.getId());
            ps.executeUpdate();
        }
    }

    private User mapUser(ResultSet rs) throws SQLException {
        User u = new User();
        u.setId(rs.getString("id"));
        u.setName(rs.getString("name"));
        u.setEmail(rs.getString("email"));
        u.setPassword(rs.getString("password_hash"));
        u.setRole(rs.getString("role"));
        u.setStatus(rs.getString("status"));
        u.setAvatar(rs.getString("avatar"));
        u.setCompanyName(rs.getString("company_name"));
        u.setCompanyWebsite(rs.getString("company_website"));
        u.setCompanyLogo(rs.getString("company_logo"));
        u.setIndustry(rs.getString("industry"));
        u.setTitle(rs.getString("title"));
        u.setPhone(rs.getString("phone"));
        u.setLocation(rs.getString("location"));
        u.setBio(rs.getString("bio"));
        u.setSkills(parseStringListJson(rs.getString("skills_json")));
        u.setExperienceYears(rs.getInt("experience_years"));
        u.setPortfolioUrl(rs.getString("portfolio_url"));
        u.setGithubUrl(rs.getString("github_url"));
        u.setLinkedinUrl(rs.getString("linkedin_url"));
        u.setResumeFileName(rs.getString("resume_file_name"));
        u.setResumeUrl(rs.getString("resume_url"));
        u.setCreatedAt(rs.getString("created_at"));
        return u;
    }

    // ================= JOBS =================

    public List<Job> getJobs(Map<String, String> filters) {
        return withConnection(conn -> {
            StringBuilder sql = new StringBuilder("SELECT * FROM jobs WHERE 1=1");
            List<Object> params = new ArrayList<>();

            if (filters != null) {
                String search = filters.get("search");
                if (search != null && !search.trim().isEmpty()) {
                    String like = "%" + search.trim().toLowerCase() + "%";
                    sql.append(" AND (LOWER(title) LIKE ? OR LOWER(company_name) LIKE ? OR LOWER(description) LIKE ? OR LOWER(skills_json) LIKE ?)");
                    params.add(like);
                    params.add(like);
                    params.add(like);
                    params.add(like);
                }
                String category = filters.get("category");
                if (category != null && !category.equalsIgnoreCase("All") && !category.trim().isEmpty()) {
                    sql.append(" AND LOWER(category) = LOWER(?)");
                    params.add(category.trim());
                }
                String jobType = filters.get("jobType");
                if (jobType != null && !jobType.equalsIgnoreCase("All") && !jobType.trim().isEmpty()) {
                    sql.append(" AND LOWER(job_type) = LOWER(?)");
                    params.add(jobType.trim());
                }
                String workplaceType = filters.get("workplaceType");
                if (workplaceType != null && !workplaceType.equalsIgnoreCase("All") && !workplaceType.trim().isEmpty()) {
                    sql.append(" AND LOWER(workplace_type) = LOWER(?)");
                    params.add(workplaceType.trim());
                }
                String approvalStatus = filters.get("approvalStatus");
                if (approvalStatus != null && !approvalStatus.equalsIgnoreCase("All") && !approvalStatus.trim().isEmpty()) {
                    sql.append(" AND LOWER(approval_status) = LOWER(?)");
                    params.add(approvalStatus.trim());
                }
                String employerId = filters.get("employerId");
                if (employerId != null && !employerId.trim().isEmpty()) {
                    sql.append(" AND employer_id = ?");
                    params.add(employerId.trim());
                }
                String status = filters.get("status");
                if (status != null && !status.equalsIgnoreCase("All") && !status.trim().isEmpty()) {
                    sql.append(" AND LOWER(status) = LOWER(?)");
                    params.add(status.trim());
                }
            }

            sql.append(" ORDER BY created_at DESC");

            List<Job> list = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
                for (int i = 0; i < params.size(); i++) {
                    ps.setObject(i + 1, params.get(i));
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(mapJob(rs));
                    }
                }
            }
            return list;
        });
    }

    public Job getJobById(String id) {
        return getJobById(id, true);
    }

    public Job getJobById(String id, boolean incrementViews) {
        if (id == null || id.isBlank()) return null;
        return withTransaction(conn -> {
            if (incrementViews) {
                try (PreparedStatement upd = conn.prepareStatement("UPDATE jobs SET views_count = views_count + 1 WHERE id = ?")) {
                    upd.setString(1, id);
                    upd.executeUpdate();
                }
            }
            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM jobs WHERE id = ?")) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? mapJob(rs) : null;
                }
            }
        });
    }

    public Job createJob(Job job, User currentUser) {
        return withTransaction(conn -> {
            SystemSettings currentSettings = loadSettingsRow(conn);
            boolean autoApprove = currentSettings.isAutoApproveJobs();
            job.setId("job-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 3));
            if (currentUser != null) {
                job.setEmployerId(currentUser.getId());
                job.setEmployerName(currentUser.getName());
                if (currentUser.getCompanyName() != null && !currentUser.getCompanyName().isEmpty()) {
                    job.setCompanyName(currentUser.getCompanyName());
                }
                if (currentUser.getCompanyLogo() != null && !currentUser.getCompanyLogo().isEmpty()) {
                    job.setCompanyLogo(currentUser.getCompanyLogo());
                }
            }
            job.setApprovalStatus(autoApprove ? "approved" : "pending");
            job.setStatus(autoApprove ? "active" : "pending_approval");
            job.setViewsCount(0);
            job.setCreatedAt(Instant.now().toString());

            insertJobRow(conn, job);
            insertActivityLogRow(conn, createLogObject("job_posted",
                currentUser != null ? currentUser.getName() : job.getEmployerName(),
                "employer",
                "Posted new job '" + job.getTitle() + "' at " + job.getCompanyName()));
            return job;
        });
    }

    public Job updateJob(String id, Job updates, User currentUser) {
        return withTransaction(conn -> {
            Job existing = null;
            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM jobs WHERE id = ?")) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) existing = mapJob(rs);
                }
            }
            if (existing == null) return null;

            if (updates.getTitle() != null && !updates.getTitle().isEmpty()) existing.setTitle(updates.getTitle());
            if (updates.getCategory() != null && !updates.getCategory().isEmpty()) existing.setCategory(updates.getCategory());
            if (updates.getJobType() != null && !updates.getJobType().isEmpty()) existing.setJobType(updates.getJobType());
            if (updates.getWorkplaceType() != null && !updates.getWorkplaceType().isEmpty()) existing.setWorkplaceType(updates.getWorkplaceType());
            if (updates.getLocation() != null && !updates.getLocation().isEmpty()) existing.setLocation(updates.getLocation());
            if (updates.getSalaryMin() > 0) existing.setSalaryMin(updates.getSalaryMin());
            if (updates.getSalaryMax() > 0) existing.setSalaryMax(updates.getSalaryMax());
            if (updates.getExperienceLevel() != null && !updates.getExperienceLevel().isEmpty()) existing.setExperienceLevel(updates.getExperienceLevel());
            if (updates.getDescription() != null && !updates.getDescription().isEmpty()) existing.setDescription(updates.getDescription());
            if (updates.getRequirements() != null && !updates.getRequirements().isEmpty()) existing.setRequirements(updates.getRequirements());
            if (updates.getBenefits() != null && !updates.getBenefits().isEmpty()) existing.setBenefits(updates.getBenefits());
            if (updates.getSkills() != null && !updates.getSkills().isEmpty()) existing.setSkills(updates.getSkills());
            if (updates.getStatus() != null && !updates.getStatus().isEmpty()) existing.setStatus(updates.getStatus());
            if (updates.getDeadline() != null && !updates.getDeadline().isEmpty()) existing.setDeadline(updates.getDeadline());

            updateJobRow(conn, existing);
            insertActivityLogRow(conn, createLogObject("job_updated",
                currentUser != null ? currentUser.getName() : "Employer",
                currentUser != null ? currentUser.getRole() : "employer",
                "Updated job listing '" + existing.getTitle() + "'"));
            return existing;
        });
    }

    public Job updateJobApproval(String id, String approvalStatus, String rejectionReason, User adminUser) {
        return withTransaction(conn -> {
            Job job = null;
            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM jobs WHERE id = ?")) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) job = mapJob(rs);
                }
            }
            if (job == null) return null;

            job.setApprovalStatus(approvalStatus.toLowerCase());
            if (rejectionReason != null) {
                job.setRejectionReason(rejectionReason);
            }
            if ("approved".equalsIgnoreCase(approvalStatus)) {
                job.setStatus("active");
            } else if ("rejected".equalsIgnoreCase(approvalStatus)) {
                job.setStatus("rejected");
            }

            try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE jobs SET approval_status=?, status=?, rejection_reason=? WHERE id=?")) {
                ps.setString(1, job.getApprovalStatus());
                ps.setString(2, job.getStatus());
                ps.setString(3, job.getRejectionReason());
                ps.setString(4, job.getId());
                ps.executeUpdate();
            }

            String actionLabel = "approved".equalsIgnoreCase(approvalStatus) ? "Approved" : "Rejected";
            insertActivityLogRow(conn, createLogObject("job_" + job.getApprovalStatus(),
                adminUser != null ? adminUser.getName() : "Admin", "admin",
                actionLabel + " job listing '" + job.getTitle() + "' (" + job.getCompanyName() + ")"));

            if (job.getEmployerId() != null) {
                insertNotificationRow(conn, new Notification(
                    "notif-" + System.currentTimeMillis(),
                    job.getEmployerId(),
                    "job_approval",
                    "Job Listing " + actionLabel,
                    "Your job listing '" + job.getTitle() + "' was " + actionLabel.toLowerCase() + " by administrator.",
                    false,
                    Instant.now().toString()
                ));
            }
            return job;
        });
    }

    public boolean deleteJob(String id, User currentUser) {
        return withTransaction(conn -> {
            Job existing = null;
            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM jobs WHERE id = ?")) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) existing = mapJob(rs);
                }
            }
            if (existing == null) return false;

            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM saved_jobs WHERE job_id = ?")) {
                ps.setString(1, id);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM jobs WHERE id = ?")) {
                ps.setString(1, id);
                ps.executeUpdate();
            }

            insertActivityLogRow(conn, createLogObject("job_deleted",
                currentUser != null ? currentUser.getName() : "Admin",
                currentUser != null ? currentUser.getRole() : "admin",
                "Deleted job listing '" + existing.getTitle() + "'"));
            return true;
        });
    }

    public int closeExpiredJobs(String todayIsoDate) {
        return withTransaction(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE jobs SET status = 'closed' WHERE status = 'active' AND deadline IS NOT NULL AND deadline <> '' AND deadline < ?")) {
                ps.setString(1, todayIsoDate);
                return ps.executeUpdate();
            }
        });
    }

    private void insertJobRow(Connection conn, Job j) throws SQLException {
        String sql = "INSERT INTO jobs (id, employer_id, employer_name, company_name, company_logo, title, category, "
            + "job_type, workplace_type, location, salary_min, salary_max, currency, experience_level, description, "
            + "requirements_json, benefits_json, skills_json, approval_status, status, views_count, deadline, rejection_reason, created_at) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, j.getId());
            ps.setString(2, j.getEmployerId());
            ps.setString(3, j.getEmployerName());
            ps.setString(4, j.getCompanyName());
            ps.setString(5, j.getCompanyLogo());
            ps.setString(6, j.getTitle());
            ps.setString(7, j.getCategory());
            ps.setString(8, j.getJobType());
            ps.setString(9, j.getWorkplaceType());
            ps.setString(10, j.getLocation());
            ps.setInt(11, j.getSalaryMin());
            ps.setInt(12, j.getSalaryMax());
            ps.setString(13, j.getCurrency());
            ps.setString(14, j.getExperienceLevel());
            ps.setString(15, j.getDescription());
            ps.setString(16, JsonUtil.toJson(j.getRequirements()));
            ps.setString(17, JsonUtil.toJson(j.getBenefits()));
            ps.setString(18, JsonUtil.toJson(j.getSkills()));
            ps.setString(19, j.getApprovalStatus());
            ps.setString(20, j.getStatus());
            ps.setInt(21, j.getViewsCount());
            ps.setString(22, j.getDeadline());
            ps.setString(23, j.getRejectionReason());
            ps.setString(24, j.getCreatedAt());
            ps.executeUpdate();
        }
    }

    private void updateJobRow(Connection conn, Job j) throws SQLException {
        String sql = "UPDATE jobs SET title=?, category=?, job_type=?, workplace_type=?, location=?, salary_min=?, "
            + "salary_max=?, experience_level=?, description=?, requirements_json=?, benefits_json=?, skills_json=?, "
            + "status=?, deadline=? WHERE id=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, j.getTitle());
            ps.setString(2, j.getCategory());
            ps.setString(3, j.getJobType());
            ps.setString(4, j.getWorkplaceType());
            ps.setString(5, j.getLocation());
            ps.setInt(6, j.getSalaryMin());
            ps.setInt(7, j.getSalaryMax());
            ps.setString(8, j.getExperienceLevel());
            ps.setString(9, j.getDescription());
            ps.setString(10, JsonUtil.toJson(j.getRequirements()));
            ps.setString(11, JsonUtil.toJson(j.getBenefits()));
            ps.setString(12, JsonUtil.toJson(j.getSkills()));
            ps.setString(13, j.getStatus());
            ps.setString(14, j.getDeadline());
            ps.setString(15, j.getId());
            ps.executeUpdate();
        }
    }

    private Job mapJob(ResultSet rs) throws SQLException {
        Job j = new Job();
        j.setId(rs.getString("id"));
        j.setEmployerId(rs.getString("employer_id"));
        j.setEmployerName(rs.getString("employer_name"));
        j.setCompanyName(rs.getString("company_name"));
        j.setCompanyLogo(rs.getString("company_logo"));
        j.setTitle(rs.getString("title"));
        j.setCategory(rs.getString("category"));
        j.setJobType(rs.getString("job_type"));
        j.setWorkplaceType(rs.getString("workplace_type"));
        j.setLocation(rs.getString("location"));
        j.setSalaryMin(rs.getInt("salary_min"));
        j.setSalaryMax(rs.getInt("salary_max"));
        j.setCurrency(rs.getString("currency"));
        j.setExperienceLevel(rs.getString("experience_level"));
        j.setDescription(rs.getString("description"));
        j.setRequirements(parseStringListJson(rs.getString("requirements_json")));
        j.setBenefits(parseStringListJson(rs.getString("benefits_json")));
        j.setSkills(parseStringListJson(rs.getString("skills_json")));
        j.setApprovalStatus(rs.getString("approval_status"));
        j.setStatus(rs.getString("status"));
        j.setViewsCount(rs.getInt("views_count"));
        j.setDeadline(rs.getString("deadline"));
        j.setRejectionReason(rs.getString("rejection_reason"));
        j.setCreatedAt(rs.getString("created_at"));
        return j;
    }

    // ================= APPLICATIONS =================

    public List<Application> getApplications(Map<String, String> filters) {
        return withConnection(conn -> {
            StringBuilder sql = new StringBuilder("SELECT * FROM applications WHERE 1=1");
            List<Object> params = new ArrayList<>();

            if (filters != null) {
                String employerId = filters.get("employerId");
                if (employerId != null && !employerId.isEmpty()) {
                    sql.append(" AND employer_id = ?");
                    params.add(employerId);
                }
                String seekerId = filters.get("seekerId");
                if (seekerId != null && !seekerId.isEmpty()) {
                    sql.append(" AND seeker_id = ?");
                    params.add(seekerId);
                }
                String jobId = filters.get("jobId");
                if (jobId != null && !jobId.isEmpty()) {
                    sql.append(" AND job_id = ?");
                    params.add(jobId);
                }
                String status = filters.get("status");
                if (status != null && !status.equalsIgnoreCase("All") && !status.isEmpty()) {
                    sql.append(" AND LOWER(status) = LOWER(?)");
                    params.add(status);
                }
            }
            sql.append(" ORDER BY applied_at DESC");

            List<Application> list = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
                for (int i = 0; i < params.size(); i++) {
                    ps.setObject(i + 1, params.get(i));
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(mapApplication(rs));
                    }
                }
            }
            return list;
        });
    }

    public Application getApplicationById(String id) {
        if (id == null || id.isBlank()) return null;
        return withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM applications WHERE id = ?")) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? mapApplication(rs) : null;
                }
            }
        });
    }

    public Application createApplication(Application app, User user) throws Exception {
        return withTransaction(conn -> {
            String seekerId = user != null ? user.getId() : app.getSeekerId();
            if (seekerId == null || seekerId.isBlank()) {
                throw new IllegalArgumentException("Applicant user ID is required.");
            }

            try (PreparedStatement dup = conn.prepareStatement(
                "SELECT id FROM applications WHERE job_id = ? AND seeker_id = ?")) {
                dup.setString(1, app.getJobId());
                dup.setString(2, seekerId);
                try (ResultSet rs = dup.executeQuery()) {
                    if (rs.next()) {
                        throw new IllegalStateException("You have already applied for this position.");
                    }
                }
            }

            Job job = null;
            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM jobs WHERE id = ?")) {
                ps.setString(1, app.getJobId());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) job = mapJob(rs);
                }
            }
            if (job == null) {
                throw new IllegalArgumentException("Job position not found.");
            }
            if (!"approved".equalsIgnoreCase(job.getApprovalStatus()) || !"active".equalsIgnoreCase(job.getStatus())) {
                throw new IllegalStateException("This job listing is not currently accepting applications.");
            }

            app.setId("app-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 3));
            app.setJobTitle(job.getTitle());
            app.setCompanyName(job.getCompanyName());
            app.setEmployerId(job.getEmployerId());
            app.setSeekerId(seekerId);

            if (user != null) {
                if (app.getApplicantName() == null || app.getApplicantName().isEmpty()) app.setApplicantName(user.getName());
                if (app.getApplicantEmail() == null || app.getApplicantEmail().isEmpty()) app.setApplicantEmail(user.getEmail());
                if (app.getApplicantPhone() == null || app.getApplicantPhone().isEmpty()) app.setApplicantPhone(user.getPhone());
                if (app.getApplicantTitle() == null || app.getApplicantTitle().isEmpty()) app.setApplicantTitle(user.getTitle());
                if (app.getExperienceYears() == 0) app.setExperienceYears(user.getExperienceYears());
                if (app.getSkills() == null || app.getSkills().isEmpty()) app.setSkills(user.getSkills());
                if (app.getResumeFileName() == null || app.getResumeFileName().isEmpty()) app.setResumeFileName(user.getResumeFileName());
                if (app.getResumeUrl() == null || app.getResumeUrl().isEmpty()) app.setResumeUrl(user.getResumeUrl());
            }

            app.setStatus("submitted");
            app.setAppliedAt(Instant.now().toString());

            List<Map<String, String>> history = new ArrayList<>();
            Map<String, String> h = new HashMap<>();
            h.put("status", "submitted");
            h.put("date", app.getAppliedAt());
            h.put("note", "Application successfully submitted by candidate.");
            history.add(h);
            app.setStatusHistory(history);

            insertApplicationRow(conn, app);
            insertActivityLogRow(conn, createLogObject("application_submitted", app.getApplicantName(), "seeker",
                "Applied for '" + job.getTitle() + "' at " + job.getCompanyName()));
            insertNotificationRow(conn, new Notification(
                "notif-" + System.currentTimeMillis(),
                job.getEmployerId(),
                "application_update",
                "New Candidate Application",
                app.getApplicantName() + " applied for '" + job.getTitle() + "'.",
                false,
                Instant.now().toString()
            ));
            return app;
        });
    }

    public Application updateApplicationStatus(String id, String newStatus, String note, User user) {
        return withTransaction(conn -> {
            Application app = null;
            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM applications WHERE id = ?")) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) app = mapApplication(rs);
                }
            }
            if (app == null) return null;

            app.setStatus(newStatus);
            if (app.getStatusHistory() == null) app.setStatusHistory(new ArrayList<>());

            Map<String, String> h = new HashMap<>();
            h.put("status", newStatus);
            h.put("date", Instant.now().toString());
            h.put("note", note != null && !note.isEmpty() ? note : "Status updated to " + newStatus.replace('_', ' '));
            app.getStatusHistory().add(h);

            try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE applications SET status = ?, status_history_json = ? WHERE id = ?")) {
                ps.setString(1, app.getStatus());
                ps.setString(2, JsonUtil.toJson(app.getStatusHistory()));
                ps.setString(3, app.getId());
                ps.executeUpdate();
            }

            insertActivityLogRow(conn, createLogObject("application_status_updated",
                user != null ? user.getName() : "Employer", "employer",
                "Updated " + app.getApplicantName() + "'s application status to '" + newStatus.replace('_', ' ') + "' for " + app.getJobTitle()));

            insertNotificationRow(conn, new Notification(
                "notif-" + System.currentTimeMillis(),
                app.getSeekerId(),
                "application_update",
                "Application Status Updated",
                "Your application for '" + app.getJobTitle() + "' at " + app.getCompanyName() + " is now: " + newStatus.replace('_', ' '),
                false,
                Instant.now().toString()
            ));
            return app;
        });
    }

    public Application updateApplicationNotes(String id, String notes, int rating) {
        return withTransaction(conn -> {
            Application app = null;
            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM applications WHERE id = ?")) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) app = mapApplication(rs);
                }
            }
            if (app == null) return null;

            if (notes != null) app.setEmployerNotes(notes);
            if (rating > 0) app.setRating(Math.min(5, rating));

            try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE applications SET employer_notes = ?, rating = ? WHERE id = ?")) {
                ps.setString(1, app.getEmployerNotes());
                ps.setInt(2, app.getRating());
                ps.setString(3, app.getId());
                ps.executeUpdate();
            }
            return app;
        });
    }

    private void insertApplicationRow(Connection conn, Application a) throws SQLException {
        String sql = "INSERT INTO applications (id, job_id, job_title, company_name, employer_id, seeker_id, "
            + "applicant_name, applicant_email, applicant_phone, applicant_title, experience_years, skills_json, "
            + "resume_file_name, resume_url, portfolio_url, cover_letter, status, rating, employer_notes, applied_at, status_history_json) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, a.getId());
            ps.setString(2, a.getJobId());
            ps.setString(3, a.getJobTitle());
            ps.setString(4, a.getCompanyName());
            ps.setString(5, a.getEmployerId());
            ps.setString(6, a.getSeekerId());
            ps.setString(7, a.getApplicantName());
            ps.setString(8, a.getApplicantEmail());
            ps.setString(9, a.getApplicantPhone());
            ps.setString(10, a.getApplicantTitle());
            ps.setInt(11, a.getExperienceYears());
            ps.setString(12, JsonUtil.toJson(a.getSkills()));
            ps.setString(13, a.getResumeFileName());
            ps.setString(14, a.getResumeUrl());
            ps.setString(15, a.getPortfolioUrl());
            ps.setString(16, a.getCoverLetter());
            ps.setString(17, a.getStatus());
            ps.setInt(18, a.getRating());
            ps.setString(19, a.getEmployerNotes());
            ps.setString(20, a.getAppliedAt());
            ps.setString(21, JsonUtil.toJson(a.getStatusHistory()));
            ps.executeUpdate();
        }
    }

    @SuppressWarnings("unchecked")
    private Application mapApplication(ResultSet rs) throws SQLException {
        Application a = new Application();
        a.setId(rs.getString("id"));
        a.setJobId(rs.getString("job_id"));
        a.setJobTitle(rs.getString("job_title"));
        a.setCompanyName(rs.getString("company_name"));
        a.setEmployerId(rs.getString("employer_id"));
        a.setSeekerId(rs.getString("seeker_id"));
        a.setApplicantName(rs.getString("applicant_name"));
        a.setApplicantEmail(rs.getString("applicant_email"));
        a.setApplicantPhone(rs.getString("applicant_phone"));
        a.setApplicantTitle(rs.getString("applicant_title"));
        a.setExperienceYears(rs.getInt("experience_years"));
        a.setSkills(parseStringListJson(rs.getString("skills_json")));
        a.setResumeFileName(rs.getString("resume_file_name"));
        a.setResumeUrl(rs.getString("resume_url"));
        a.setPortfolioUrl(rs.getString("portfolio_url"));
        a.setCoverLetter(rs.getString("cover_letter"));
        a.setStatus(rs.getString("status"));
        a.setRating(rs.getInt("rating"));
        a.setEmployerNotes(rs.getString("employer_notes"));
        a.setAppliedAt(rs.getString("applied_at"));

        List<Map<String, String>> hist = new ArrayList<>();
        String histJson = rs.getString("status_history_json");
        if (histJson != null && !histJson.isBlank()) {
            for (Object obj : JsonUtil.parseArray(histJson)) {
                if (obj instanceof Map) {
                    Map<String, String> entry = new HashMap<>();
                    ((Map<String, Object>) obj).forEach((k, v) -> entry.put(k, v != null ? String.valueOf(v) : ""));
                    hist.add(entry);
                }
            }
        }
        a.setStatusHistory(hist);
        return a;
    }

    // ================= PROVIDER APPLICATIONS ("APPLY TO BE JOB PROVIDER") =================

    public ProviderApplication submitProviderApplication(ProviderApplication pa) {
        return withTransaction(conn -> {
            // Check duplicate pending application for same email
            try (PreparedStatement dup = conn.prepareStatement(
                "SELECT id FROM provider_applications WHERE LOWER(applicant_email) = LOWER(?) AND status = 'pending'")) {
                dup.setString(1, pa.getApplicantEmail());
                try (ResultSet rs = dup.executeQuery()) {
                    if (rs.next()) {
                        throw new IllegalStateException("A pending Job Provider application already exists for this email.");
                    }
                }
            }

            pa.setId("prov-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 3));
            pa.setStatus("pending");
            pa.setCreatedAt(Instant.now().toString());
            if (pa.getAccountPasswordHash() != null && PasswordUtil.needsRehash(pa.getAccountPasswordHash())) {
                pa.setAccountPasswordHash(PasswordUtil.hashPassword(pa.getAccountPasswordHash()));
            }

            insertProviderAppRow(conn, pa);
            insertActivityLogRow(conn, createLogObject("provider_applied", pa.getApplicantName(),
                pa.getApplicantUserId() != null ? "seeker" : "guest",
                "Submitted Job Provider application for '" + pa.getCompanyName() + "'"));

            // Notify all admins
            try (PreparedStatement ps = conn.prepareStatement("SELECT id FROM users WHERE LOWER(role) = 'admin'");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    insertNotificationRow(conn, new Notification(
                        "notif-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 3),
                        rs.getString("id"),
                        "provider_decision",
                        "New Job Provider Application",
                        pa.getApplicantName() + " (" + pa.getCompanyName() + ") applied to become a verified Job Provider.",
                        false,
                        Instant.now().toString()
                    ));
                }
            }
            return pa;
        });
    }

    public List<ProviderApplication> getProviderApplications(String statusFilter, String applicantEmailFilter) {
        return withConnection(conn -> {
            StringBuilder sql = new StringBuilder("SELECT * FROM provider_applications WHERE 1=1");
            List<Object> params = new ArrayList<>();
            if (statusFilter != null && !statusFilter.equalsIgnoreCase("All") && !statusFilter.isBlank()) {
                sql.append(" AND LOWER(status) = LOWER(?)");
                params.add(statusFilter.trim());
            }
            if (applicantEmailFilter != null && !applicantEmailFilter.isBlank()) {
                sql.append(" AND LOWER(applicant_email) = LOWER(?)");
                params.add(applicantEmailFilter.trim());
            }
            sql.append(" ORDER BY created_at DESC");

            List<ProviderApplication> list = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
                for (int i = 0; i < params.size(); i++) {
                    ps.setObject(i + 1, params.get(i));
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(mapProviderApp(rs));
                    }
                }
            }
            return list;
        });
    }

    public ProviderApplication reviewProviderApplication(String id, String decision, String adminNotes, User adminUser) {
        return withTransaction(conn -> {
            ProviderApplication pa = null;
            try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM provider_applications WHERE id = ?")) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) pa = mapProviderApp(rs);
                }
            }
            if (pa == null) return null;

            String normalizedDecision = "approved".equalsIgnoreCase(decision) ? "approved" : "rejected";
            pa.setStatus(normalizedDecision);
            pa.setAdminNotes(adminNotes != null ? adminNotes : "");
            pa.setReviewedBy(adminUser != null ? adminUser.getName() : "Admin");
            pa.setReviewedAt(Instant.now().toString());

            try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE provider_applications SET status=?, admin_notes=?, reviewed_by=?, reviewed_at=? WHERE id=?")) {
                ps.setString(1, pa.getStatus());
                ps.setString(2, pa.getAdminNotes());
                ps.setString(3, pa.getReviewedBy());
                ps.setString(4, pa.getReviewedAt());
                ps.setString(5, pa.getId());
                ps.executeUpdate();
            }

            if ("approved".equals(normalizedDecision)) {
                User existingUser = null;
                try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM users WHERE LOWER(email) = LOWER(?)")) {
                    ps.setString(1, pa.getApplicantEmail());
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) existingUser = mapUser(rs);
                    }
                }
                if (existingUser != null) {
                    // Promote existing user to employer (unless admin)
                    if (!"admin".equalsIgnoreCase(existingUser.getRole())) {
                        existingUser.setRole("employer");
                    }
                    existingUser.setCompanyName(pa.getCompanyName());
                    existingUser.setIndustry(pa.getIndustry());
                    existingUser.setCompanyWebsite(pa.getCompanyWebsite());
                    existingUser.setLocation(pa.getLocation());
                    existingUser.setStatus("active");
                    updateUserRow(conn, existingUser);
                    insertNotificationRow(conn, new Notification(
                        "notif-" + System.currentTimeMillis(),
                        existingUser.getId(),
                        "provider_decision",
                        "Job Provider Application Approved!",
                        "Congratulations! Your account is now verified as a Job Provider for " + pa.getCompanyName() + ".",
                        false,
                        Instant.now().toString()
                    ));
                } else {
                    User newEmployer = new User();
                    newEmployer.setId("u-emp-" + System.currentTimeMillis());
                    newEmployer.setName(pa.getApplicantName());
                    newEmployer.setEmail(pa.getApplicantEmail());
                    newEmployer.setPassword(pa.getAccountPasswordHash() != null && !pa.getAccountPasswordHash().isEmpty()
                        ? pa.getAccountPasswordHash()
                        : PasswordUtil.hashPassword("Provider@123"));
                    newEmployer.setRole("employer");
                    newEmployer.setStatus("active");
                    newEmployer.setCompanyName(pa.getCompanyName());
                    newEmployer.setIndustry(pa.getIndustry());
                    newEmployer.setCompanyWebsite(pa.getCompanyWebsite());
                    newEmployer.setLocation(pa.getLocation());
                    newEmployer.setTitle("Hiring Manager");
                    newEmployer.setCreatedAt(Instant.now().toString());
                    insertUserRow(conn, newEmployer);
                    pa.setApplicantUserId(newEmployer.getId());
                    try (PreparedStatement updPa = conn.prepareStatement("UPDATE provider_applications SET applicant_user_id=? WHERE id=?")) {
                        updPa.setString(1, newEmployer.getId());
                        updPa.setString(2, pa.getId());
                        updPa.executeUpdate();
                    }
                }
            } else if (pa.getApplicantUserId() != null && !pa.getApplicantUserId().isEmpty()) {
                insertNotificationRow(conn, new Notification(
                    "notif-" + System.currentTimeMillis(),
                    pa.getApplicantUserId(),
                    "provider_decision",
                    "Job Provider Application Update",
                    "Your application for " + pa.getCompanyName() + " was not approved. Note: " + pa.getAdminNotes(),
                    false,
                    Instant.now().toString()
                ));
            }

            insertActivityLogRow(conn, createLogObject("provider_" + normalizedDecision,
                adminUser != null ? adminUser.getName() : "Admin", "admin",
                ("approved".equals(normalizedDecision) ? "Approved" : "Rejected") + " Job Provider application for '" + pa.getCompanyName() + "'"));
            return pa;
        });
    }

    private void insertProviderAppRow(Connection conn, ProviderApplication pa) throws SQLException {
        String sql = "INSERT INTO provider_applications (id, applicant_user_id, applicant_name, applicant_email, "
            + "account_password_hash, company_name, industry, company_website, business_reg_no, location, justification, "
            + "status, admin_notes, reviewed_by, created_at, reviewed_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, pa.getId());
            ps.setString(2, pa.getApplicantUserId());
            ps.setString(3, pa.getApplicantName());
            ps.setString(4, pa.getApplicantEmail());
            ps.setString(5, pa.getAccountPasswordHash());
            ps.setString(6, pa.getCompanyName());
            ps.setString(7, pa.getIndustry());
            ps.setString(8, pa.getCompanyWebsite());
            ps.setString(9, pa.getBusinessRegistrationNumber());
            ps.setString(10, pa.getLocation());
            ps.setString(11, pa.getJustification());
            ps.setString(12, pa.getStatus());
            ps.setString(13, pa.getAdminNotes());
            ps.setString(14, pa.getReviewedBy());
            ps.setString(15, pa.getCreatedAt());
            ps.setString(16, pa.getReviewedAt());
            ps.executeUpdate();
        }
    }

    private ProviderApplication mapProviderApp(ResultSet rs) throws SQLException {
        ProviderApplication pa = new ProviderApplication();
        pa.setId(rs.getString("id"));
        pa.setApplicantUserId(rs.getString("applicant_user_id"));
        pa.setApplicantName(rs.getString("applicant_name"));
        pa.setApplicantEmail(rs.getString("applicant_email"));
        pa.setAccountPasswordHash(rs.getString("account_password_hash"));
        pa.setCompanyName(rs.getString("company_name"));
        pa.setIndustry(rs.getString("industry"));
        pa.setCompanyWebsite(rs.getString("company_website"));
        pa.setBusinessRegistrationNumber(rs.getString("business_reg_no"));
        pa.setLocation(rs.getString("location"));
        pa.setJustification(rs.getString("justification"));
        pa.setStatus(rs.getString("status"));
        pa.setAdminNotes(rs.getString("admin_notes"));
        pa.setReviewedBy(rs.getString("reviewed_by"));
        pa.setCreatedAt(rs.getString("created_at"));
        pa.setReviewedAt(rs.getString("reviewed_at"));
        return pa;
    }

    // ================= SAVED JOBS =================

    public List<Job> getSavedJobs(String seekerId) {
        if (seekerId == null || seekerId.isBlank()) return new ArrayList<>();
        return withConnection(conn -> {
            List<Job> list = new ArrayList<>();
            String sql = "SELECT j.* FROM jobs j INNER JOIN saved_jobs s ON j.id = s.job_id WHERE s.seeker_id = ? ORDER BY s.saved_at DESC";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, seekerId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(mapJob(rs));
                    }
                }
            }
            return list;
        });
    }

    public boolean toggleSaveJob(String seekerId, String jobId) {
        return withTransaction(conn -> {
            boolean exists;
            try (PreparedStatement chk = conn.prepareStatement("SELECT 1 FROM saved_jobs WHERE seeker_id = ? AND job_id = ?")) {
                chk.setString(1, seekerId);
                chk.setString(2, jobId);
                try (ResultSet rs = chk.executeQuery()) {
                    exists = rs.next();
                }
            }
            if (exists) {
                try (PreparedStatement del = conn.prepareStatement("DELETE FROM saved_jobs WHERE seeker_id = ? AND job_id = ?")) {
                    del.setString(1, seekerId);
                    del.setString(2, jobId);
                    del.executeUpdate();
                }
                return false;
            } else {
                try (PreparedStatement ins = conn.prepareStatement("INSERT INTO saved_jobs (seeker_id, job_id, saved_at) VALUES (?, ?, ?)")) {
                    ins.setString(1, seekerId);
                    ins.setString(2, jobId);
                    ins.setString(3, Instant.now().toString());
                    ins.executeUpdate();
                }
                return true;
            }
        });
    }

    // ================= MESSAGES =================

    public List<Message> getMessages(String userId, String jobId) {
        return withConnection(conn -> {
            StringBuilder sql = new StringBuilder("SELECT * FROM messages WHERE 1=1");
            List<Object> params = new ArrayList<>();
            if (userId != null && !userId.isEmpty()) {
                sql.append(" AND (sender_id = ? OR recipient_id = ?)");
                params.add(userId);
                params.add(userId);
            }
            if (jobId != null && !jobId.isEmpty()) {
                sql.append(" AND job_id = ?");
                params.add(jobId);
            }
            sql.append(" ORDER BY created_at ASC");

            List<Message> list = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql.toString())) {
                for (int i = 0; i < params.size(); i++) {
                    ps.setObject(i + 1, params.get(i));
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(mapMessage(rs));
                    }
                }
            }
            return list;
        });
    }

    public Message sendMessage(Message msg, User sender) {
        return withTransaction(conn -> {
            msg.setId("msg-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 3));
            if (sender != null) {
                msg.setSenderId(sender.getId());
                msg.setSenderName(sender.getName());
                msg.setSenderRole(sender.getRole());
            }
            msg.setCreatedAt(Instant.now().toString());
            msg.setRead(false);

            insertMessageRow(conn, msg);
            insertActivityLogRow(conn, createLogObject("message_sent",
                sender != null ? sender.getName() : "User",
                sender != null ? sender.getRole() : "seeker",
                "Sent message regarding '" + msg.getJobTitle() + "' to " + msg.getRecipientName()));

            if (msg.getRecipientId() != null && !msg.getRecipientId().isBlank()) {
                insertNotificationRow(conn, new Notification(
                    "notif-" + System.currentTimeMillis(),
                    msg.getRecipientId(),
                    "message",
                    "New Message from " + msg.getSenderName(),
                    msg.getMessage().length() > 80 ? msg.getMessage().substring(0, 80) + "..." : msg.getMessage(),
                    false,
                    Instant.now().toString()
                ));
            }
            return msg;
        });
    }

    private void insertMessageRow(Connection conn, Message m) throws SQLException {
        String sql = "INSERT INTO messages (id, sender_id, sender_name, sender_role, recipient_id, recipient_name, "
            + "job_id, job_title, message, created_at, is_read) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, m.getId());
            ps.setString(2, m.getSenderId());
            ps.setString(3, m.getSenderName());
            ps.setString(4, m.getSenderRole());
            ps.setString(5, m.getRecipientId());
            ps.setString(6, m.getRecipientName());
            ps.setString(7, m.getJobId());
            ps.setString(8, m.getJobTitle());
            ps.setString(9, m.getMessage());
            ps.setString(10, m.getCreatedAt());
            ps.setBoolean(11, m.isRead());
            ps.executeUpdate();
        }
    }

    private Message mapMessage(ResultSet rs) throws SQLException {
        Message m = new Message();
        m.setId(rs.getString("id"));
        m.setSenderId(rs.getString("sender_id"));
        m.setSenderName(rs.getString("sender_name"));
        m.setSenderRole(rs.getString("sender_role"));
        m.setRecipientId(rs.getString("recipient_id"));
        m.setRecipientName(rs.getString("recipient_name"));
        m.setJobId(rs.getString("job_id"));
        m.setJobTitle(rs.getString("job_title"));
        m.setMessage(rs.getString("message"));
        m.setCreatedAt(rs.getString("created_at"));
        m.setRead(rs.getBoolean("is_read"));
        return m;
    }

    // ================= NOTIFICATIONS =================

    public List<Notification> getNotificationsForUser(String userId) {
        if (userId == null || userId.isBlank()) return new ArrayList<>();
        return withConnection(conn -> {
            List<Notification> list = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(
                "SELECT * FROM notifications WHERE user_id = ? ORDER BY created_at DESC LIMIT 30")) {
                ps.setString(1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(new Notification(
                            rs.getString("id"),
                            rs.getString("user_id"),
                            rs.getString("type"),
                            rs.getString("title"),
                            rs.getString("message"),
                            rs.getBoolean("is_read"),
                            rs.getString("created_at")
                        ));
                    }
                }
            }
            return list;
        });
    }

    public void createNotification(Notification n) {
        withConnection(conn -> {
            insertNotificationRow(conn, n);
            return null;
        });
    }

    public void markNotificationsRead(String userId) {
        withConnection(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("UPDATE notifications SET is_read = TRUE WHERE user_id = ?")) {
                ps.setString(1, userId);
                ps.executeUpdate();
            }
            return null;
        });
    }

    private void insertNotificationRow(Connection conn, Notification n) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
            "INSERT INTO notifications (id, user_id, type, title, message, is_read, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
            ps.setString(1, n.getId());
            ps.setString(2, n.getUserId());
            ps.setString(3, n.getType());
            ps.setString(4, n.getTitle());
            ps.setString(5, n.getMessage());
            ps.setBoolean(6, n.isRead());
            ps.setString(7, n.getCreatedAt());
            ps.executeUpdate();
        }
    }

    // ================= SETTINGS =================

    public SystemSettings getSettings() {
        return withConnection(this::loadSettingsRow);
    }

    public SystemSettings updateSettings(SystemSettings newSettings, User adminUser) {
        return withTransaction(conn -> {
            saveSettingsRow(conn, newSettings);
            insertActivityLogRow(conn, createLogObject("settings_updated",
                adminUser != null ? adminUser.getName() : "Admin", "admin",
                "Updated system-wide configuration settings"));
            return newSettings;
        });
    }

    private SystemSettings loadSettingsRow(Connection conn) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT settings_json FROM system_settings WHERE id = 1");
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                Map<String, Object> map = JsonUtil.parseObject(rs.getString("settings_json"));
                SystemSettings s = new SystemSettings();
                s.setPortalName(JsonUtil.getStr(map, "portalName", s.getPortalName()));
                s.setSupportEmail(JsonUtil.getStr(map, "supportEmail", s.getSupportEmail()));
                s.setAllowNewRegistrations(JsonUtil.getBool(map, "allowNewRegistrations", true));
                s.setAutoApproveJobs(JsonUtil.getBool(map, "autoApproveJobs", false));
                s.setMaintenanceMode(JsonUtil.getBool(map, "maintenanceMode", false));
                s.setMaxResumeSizeMB(JsonUtil.getInt(map, "maxResumeSizeMB", 10));
                List<String> formats = JsonUtil.getStringList(map, "allowedResumeFormats");
                if (!formats.isEmpty()) s.setAllowedResumeFormats(formats);
                List<String> cats = JsonUtil.getStringList(map, "categories");
                if (!cats.isEmpty()) s.setCategories(cats);
                return s;
            }
        }
        return new SystemSettings();
    }

    private void saveSettingsRow(Connection conn, SystemSettings s) throws SQLException {
        String json = JsonUtil.toJson(s);
        try (PreparedStatement del = conn.prepareStatement("DELETE FROM system_settings WHERE id = 1")) {
            del.executeUpdate();
        }
        try (PreparedStatement ins = conn.prepareStatement("INSERT INTO system_settings (id, settings_json) VALUES (1, ?)")) {
            ins.setString(1, json);
            ins.executeUpdate();
        }
    }

    // ================= STATS =================

    public Map<String, Object> getAdminStats() {
        List<User> allUsers = getAllUsers();
        List<Job> allJobs = getJobs(null);
        List<Application> allApps = getApplications(null);
        List<ProviderApplication> allProvApps = getProviderApplications(null, null);

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalUsers", allUsers.size());

        Map<String, Integer> usersByRole = new HashMap<>();
        usersByRole.put("admin", (int) allUsers.stream().filter(u -> "admin".equalsIgnoreCase(u.getRole())).count());
        usersByRole.put("employer", (int) allUsers.stream().filter(u -> "employer".equalsIgnoreCase(u.getRole())).count());
        usersByRole.put("seeker", (int) allUsers.stream().filter(u -> "seeker".equalsIgnoreCase(u.getRole())).count());
        stats.put("usersByRole", usersByRole);

        stats.put("totalJobs", allJobs.size());
        Map<String, Integer> jobsByStatus = new HashMap<>();
        jobsByStatus.put("active", (int) allJobs.stream().filter(j -> "active".equalsIgnoreCase(j.getStatus()) && "approved".equalsIgnoreCase(j.getApprovalStatus())).count());
        jobsByStatus.put("pending", (int) allJobs.stream().filter(j -> "pending".equalsIgnoreCase(j.getApprovalStatus())).count());
        jobsByStatus.put("rejected", (int) allJobs.stream().filter(j -> "rejected".equalsIgnoreCase(j.getApprovalStatus())).count());
        jobsByStatus.put("closed", (int) allJobs.stream().filter(j -> "closed".equalsIgnoreCase(j.getStatus())).count());
        stats.put("jobsByStatus", jobsByStatus);

        stats.put("totalApplications", allApps.size());
        Map<String, Integer> appsByStatus = new HashMap<>();
        for (String st : Arrays.asList("submitted", "under_review", "shortlisted", "interview_scheduled", "offered", "rejected", "hired")) {
            appsByStatus.put(st, (int) allApps.stream().filter(a -> st.equalsIgnoreCase(a.getStatus())).count());
        }
        stats.put("applicationsByStatus", appsByStatus);

        stats.put("pendingProviderApplications", (int) allProvApps.stream().filter(p -> "pending".equalsIgnoreCase(p.getStatus())).count());

        Map<String, Integer> jobsByCategory = new HashMap<>();
        for (Job j : allJobs) {
            if (j.getCategory() != null) {
                jobsByCategory.put(j.getCategory(), jobsByCategory.getOrDefault(j.getCategory(), 0) + 1);
            }
        }
        stats.put("jobsByCategory", jobsByCategory);

        List<Map<String, Object>> trends = new ArrayList<>();
        trends.add(createTrend("Oct 2025", 8, 24, 14));
        trends.add(createTrend("Nov 2025", 12, 42, 22));
        trends.add(createTrend("Dec 2025", 15, 58, 31));
        trends.add(createTrend("Jan 2026", 24, 95, 48));
        trends.add(createTrend("Feb 2026", 38, 142, 76));
        trends.add(createTrend("Mar 2026", allJobs.size() + 10, allApps.size() + 35, allUsers.size() + 15));
        stats.put("monthlyTrends", trends);

        return stats;
    }

    private Map<String, Object> createTrend(String month, int j, int a, int u) {
        Map<String, Object> m = new HashMap<>();
        m.put("month", month);
        m.put("jobs", j);
        m.put("applications", a);
        m.put("users", u);
        return m;
    }

    public Map<String, Object> getEmployerStats(String employerId) {
        Map<String, String> jf = new HashMap<>();
        jf.put("employerId", employerId);
        List<Job> myJobs = getJobs(jf);
        List<Application> myApps = getApplications(jf);

        int totalViews = myJobs.stream().mapToInt(Job::getViewsCount).sum();

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalJobs", myJobs.size());
        stats.put("activeJobs", (int) myJobs.stream().filter(j -> "active".equalsIgnoreCase(j.getStatus()) && "approved".equalsIgnoreCase(j.getApprovalStatus())).count());
        stats.put("pendingJobs", (int) myJobs.stream().filter(j -> "pending".equalsIgnoreCase(j.getApprovalStatus())).count());
        stats.put("totalApplications", myApps.size());
        stats.put("totalViews", totalViews);
        stats.put("conversionRate", totalViews > 0 ? String.format(Locale.US, "%.1f", ((double) myApps.size() / totalViews) * 100) : "0.0");
        stats.put("shortlistedCount", (int) myApps.stream().filter(a -> "shortlisted".equalsIgnoreCase(a.getStatus()) || "interview_scheduled".equalsIgnoreCase(a.getStatus())).count());

        List<Map<String, Object>> appsByJob = new ArrayList<>();
        for (Job j : myJobs) {
            Map<String, Object> jMap = new HashMap<>();
            jMap.put("id", j.getId());
            jMap.put("title", j.getTitle());
            jMap.put("views", j.getViewsCount());
            jMap.put("applications", (int) myApps.stream().filter(a -> j.getId().equals(a.getJobId())).count());
            appsByJob.add(jMap);
        }
        stats.put("applicationsByJob", appsByJob);

        Map<String, Integer> funnel = new HashMap<>();
        for (String st : Arrays.asList("submitted", "under_review", "shortlisted", "interview_scheduled", "offered", "rejected", "hired")) {
            funnel.put(st, (int) myApps.stream().filter(a -> st.equalsIgnoreCase(a.getStatus())).count());
        }
        stats.put("statusFunnel", funnel);

        return stats;
    }

    private List<String> parseStringListJson(String json) {
        List<String> list = new ArrayList<>();
        if (json == null || json.isBlank()) return list;
        for (Object item : JsonUtil.parseArray(json)) {
            if (item != null) list.add(String.valueOf(item));
        }
        return list;
    }
}
