package com.jobportal.database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;

/**
 * Idempotent SQL schema creator and versioned database migrator.
 * Ensures schema upgrades occur safely inside transactions without wiping existing data.
 */
public final class SchemaMigrator {
    private static final int LATEST_VERSION = 2;

    private SchemaMigrator() {}

    public static void migrate(ConnectionPool pool) throws SQLException {
        Connection conn = pool.borrowConnection();
        try {
            conn.setAutoCommit(false);

            try (Statement st = conn.createStatement()) {
                st.execute("CREATE TABLE IF NOT EXISTS schema_version ("
                    + "version INT PRIMARY KEY, "
                    + "applied_at VARCHAR(64) NOT NULL"
                    + ")");
            }

            int currentVersion = getCurrentVersion(conn);

            if (currentVersion < 1) {
                applyV1(conn);
                recordVersion(conn, 1);
            }
            if (currentVersion < 2) {
                applyV2(conn);
                recordVersion(conn, 2);
            }

            conn.commit();
        } catch (SQLException e) {
            try {
                conn.rollback();
            } catch (SQLException ignored) {}
            throw e;
        } finally {
            try {
                conn.setAutoCommit(true);
            } catch (SQLException ignored) {}
            pool.releaseConnection(conn);
        }
    }

    private static int getCurrentVersion(Connection conn) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT COALESCE(MAX(version), 0) FROM schema_version");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private static void recordVersion(Connection conn, int version) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
            "INSERT INTO schema_version (version, applied_at) VALUES (?, ?)")) {
            ps.setInt(1, version);
            ps.setString(2, Instant.now().toString());
            ps.executeUpdate();
        }
    }

    private static void applyV1(Connection conn) throws SQLException {
        try (Statement st = conn.createStatement()) {
            st.execute("CREATE TABLE IF NOT EXISTS users ("
                + "id VARCHAR(64) PRIMARY KEY, "
                + "name VARCHAR(150) NOT NULL, "
                + "email VARCHAR(190) NOT NULL UNIQUE, "
                + "password_hash VARCHAR(255) NOT NULL, "
                + "role VARCHAR(32) NOT NULL, "
                + "status VARCHAR(32) NOT NULL DEFAULT 'active', "
                + "avatar VARCHAR(500), "
                + "company_name VARCHAR(200), "
                + "company_website VARCHAR(300), "
                + "company_logo VARCHAR(500), "
                + "industry VARCHAR(150), "
                + "title VARCHAR(150), "
                + "phone VARCHAR(64), "
                + "location VARCHAR(150), "
                + "bio TEXT, "
                + "skills_json TEXT, "
                + "experience_years INT DEFAULT 0, "
                + "portfolio_url VARCHAR(300), "
                + "github_url VARCHAR(300), "
                + "linkedin_url VARCHAR(300), "
                + "resume_file_name VARCHAR(255), "
                + "resume_url VARCHAR(300), "
                + "created_at VARCHAR(64) NOT NULL"
                + ")");

            st.execute("CREATE TABLE IF NOT EXISTS jobs ("
                + "id VARCHAR(64) PRIMARY KEY, "
                + "employer_id VARCHAR(64) NOT NULL, "
                + "employer_name VARCHAR(150), "
                + "company_name VARCHAR(200), "
                + "company_logo VARCHAR(500), "
                + "title VARCHAR(200) NOT NULL, "
                + "category VARCHAR(120), "
                + "job_type VARCHAR(64), "
                + "workplace_type VARCHAR(64), "
                + "location VARCHAR(150), "
                + "salary_min INT DEFAULT 0, "
                + "salary_max INT DEFAULT 0, "
                + "currency VARCHAR(16) DEFAULT 'USD', "
                + "experience_level VARCHAR(100), "
                + "description TEXT, "
                + "requirements_json TEXT, "
                + "benefits_json TEXT, "
                + "skills_json TEXT, "
                + "approval_status VARCHAR(32) DEFAULT 'pending', "
                + "status VARCHAR(32) DEFAULT 'pending_approval', "
                + "views_count INT DEFAULT 0, "
                + "deadline VARCHAR(64), "
                + "rejection_reason TEXT, "
                + "created_at VARCHAR(64) NOT NULL"
                + ")");

            st.execute("CREATE TABLE IF NOT EXISTS applications ("
                + "id VARCHAR(64) PRIMARY KEY, "
                + "job_id VARCHAR(64) NOT NULL, "
                + "job_title VARCHAR(200), "
                + "company_name VARCHAR(200), "
                + "employer_id VARCHAR(64) NOT NULL, "
                + "seeker_id VARCHAR(64) NOT NULL, "
                + "applicant_name VARCHAR(150), "
                + "applicant_email VARCHAR(190), "
                + "applicant_phone VARCHAR(64), "
                + "applicant_title VARCHAR(150), "
                + "experience_years INT DEFAULT 0, "
                + "skills_json TEXT, "
                + "resume_file_name VARCHAR(255), "
                + "resume_url VARCHAR(300), "
                + "portfolio_url VARCHAR(300), "
                + "cover_letter TEXT, "
                + "status VARCHAR(40) DEFAULT 'submitted', "
                + "rating INT DEFAULT 0, "
                + "employer_notes TEXT, "
                + "applied_at VARCHAR(64) NOT NULL, "
                + "status_history_json TEXT"
                + ")");

            st.execute("CREATE TABLE IF NOT EXISTS messages ("
                + "id VARCHAR(64) PRIMARY KEY, "
                + "sender_id VARCHAR(64) NOT NULL, "
                + "sender_name VARCHAR(150), "
                + "sender_role VARCHAR(32), "
                + "recipient_id VARCHAR(64) NOT NULL, "
                + "recipient_name VARCHAR(150), "
                + "job_id VARCHAR(64), "
                + "job_title VARCHAR(200), "
                + "message TEXT NOT NULL, "
                + "created_at VARCHAR(64) NOT NULL, "
                + "is_read BOOLEAN DEFAULT FALSE"
                + ")");

            st.execute("CREATE TABLE IF NOT EXISTS saved_jobs ("
                + "seeker_id VARCHAR(64) NOT NULL, "
                + "job_id VARCHAR(64) NOT NULL, "
                + "saved_at VARCHAR(64) NOT NULL, "
                + "PRIMARY KEY (seeker_id, job_id)"
                + ")");

            st.execute("CREATE TABLE IF NOT EXISTS activity_logs ("
                + "id VARCHAR(64) PRIMARY KEY, "
                + "action VARCHAR(64) NOT NULL, "
                + "user_name VARCHAR(150), "
                + "role VARCHAR(32), "
                + "details TEXT, "
                + "timestamp VARCHAR(64) NOT NULL"
                + ")");

            st.execute("CREATE TABLE IF NOT EXISTS system_settings ("
                + "id INT PRIMARY KEY, "
                + "settings_json TEXT NOT NULL"
                + ")");
        }
    }

    private static void applyV2(Connection conn) throws SQLException {
        try (Statement st = conn.createStatement()) {
            // Provider Applications table (for anyone applying to become a Job Provider)
            st.execute("CREATE TABLE IF NOT EXISTS provider_applications ("
                + "id VARCHAR(64) PRIMARY KEY, "
                + "applicant_user_id VARCHAR(64), "
                + "applicant_name VARCHAR(150) NOT NULL, "
                + "applicant_email VARCHAR(190) NOT NULL, "
                + "account_password_hash VARCHAR(255), "
                + "company_name VARCHAR(200) NOT NULL, "
                + "industry VARCHAR(150), "
                + "company_website VARCHAR(300), "
                + "business_reg_no VARCHAR(120), "
                + "location VARCHAR(150), "
                + "justification TEXT, "
                + "status VARCHAR(32) DEFAULT 'pending', "
                + "admin_notes TEXT, "
                + "reviewed_by VARCHAR(150), "
                + "created_at VARCHAR(64) NOT NULL, "
                + "reviewed_at VARCHAR(64)"
                + ")");

            // Notifications table
            st.execute("CREATE TABLE IF NOT EXISTS notifications ("
                + "id VARCHAR(64) PRIMARY KEY, "
                + "user_id VARCHAR(64) NOT NULL, "
                + "type VARCHAR(64) NOT NULL, "
                + "title VARCHAR(200) NOT NULL, "
                + "message TEXT NOT NULL, "
                + "is_read BOOLEAN DEFAULT FALSE, "
                + "created_at VARCHAR(64) NOT NULL"
                + ")");
        }
    }

    public static int getLatestVersion() {
        return LATEST_VERSION;
    }
}
