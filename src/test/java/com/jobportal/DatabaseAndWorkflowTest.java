package com.jobportal;

import com.jobportal.config.DatabaseConfig;
import com.jobportal.database.Database;
import com.jobportal.model.Application;
import com.jobportal.model.Job;
import com.jobportal.model.User;
import com.jobportal.security.PasswordUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

public class DatabaseAndWorkflowTest {
    private Database db;
    private Path tempUploadDir;

    @BeforeEach
    void setUp() throws Exception {
        tempUploadDir = Files.createTempDirectory("jp-test-uploads");
        DatabaseConfig cfg = DatabaseConfig.forInMemoryTest("wf_" + System.nanoTime(), tempUploadDir.toString());
        db = new Database(cfg);
    }

    @AfterEach
    void tearDown() {
        if (db != null) db.shutdown();
    }

    @Test
    void seededUsersUsePbkdf2HashesAndVerifyLogin() {
        User admin = db.getUserByEmail("admin@jobportal.com");
        assertNotNull(admin);
        assertTrue(admin.getPassword().startsWith("pbkdf2_sha256$"));
        assertTrue(PasswordUtil.verifyPassword("password123", admin.getPassword()));
        assertFalse(PasswordUtil.verifyPassword("wrong", admin.getPassword()));
    }

    @Test
    void jobPostingApprovalApplicationAndStatusTrackingWorkflow() throws Exception {
        User emp = db.getUserById("u-emp-1");
        User seeker = db.getUserById("u-seeker-1");
        User admin = db.getUserById("u-admin-1");

        Job job = new Job();
        job.setTitle("Staff Security Architect");
        job.setCategory("Cybersecurity");
        job.setDescription("Lead application security across microservices.");
        job.setSalaryMin(160000);
        job.setSalaryMax(200000);

        Job created = db.createJob(job, emp);
        assertEquals("pending", created.getApprovalStatus());

        // Cannot apply to pending job before admin approval
        Application earlyApp = new Application();
        earlyApp.setJobId(created.getId());
        assertThrows(IllegalStateException.class, () -> db.createApplication(earlyApp, seeker));

        // Admin approves
        Job approved = db.updateJobApproval(created.getId(), "approved", "", admin);
        assertEquals("approved", approved.getApprovalStatus());
        assertEquals("active", approved.getStatus());

        // Seeker applies
        Application app = new Application();
        app.setJobId(created.getId());
        app.setCoverLetter("Ready to secure Java workloads.");
        Application submitted = db.createApplication(app, seeker);
        assertEquals("submitted", submitted.getStatus());
        assertEquals(1, submitted.getStatusHistory().size());

        // Duplicate application must fail
        Application dup = new Application();
        dup.setJobId(created.getId());
        assertThrows(IllegalStateException.class, () -> db.createApplication(dup, seeker));

        // Employer advances status
        Application updated = db.updateApplicationStatus(submitted.getId(), "shortlisted", "Strong Java security background", emp);
        assertEquals("shortlisted", updated.getStatus());
        assertEquals(2, updated.getStatusHistory().size());
    }

    @Test
    void preparedStatementsPreventSqlInjectionInSearch() {
        Map<String, String> filters = new HashMap<>();
        filters.put("search", "' OR '1'='1");
        List<Job> results = db.getJobs(filters);
        assertTrue(results.isEmpty(), "SQL injection payload must be treated as literal search text");
    }

    @Test
    void failedTransactionRollsBackAllChanges() {
        int beforeCount = db.getAllUsers().size();
        assertThrows(RuntimeException.class, () -> db.withTransaction(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO users (id, name, email, password_hash, role, status, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
                ps.setString(1, "u-tx-test");
                ps.setString(2, "Tx User");
                ps.setString(3, "tx@example.com");
                ps.setString(4, PasswordUtil.hashPassword("TestPass1"));
                ps.setString(5, "seeker");
                ps.setString(6, "active");
                ps.setString(7, "2026-03-01T00:00:00Z");
                ps.executeUpdate();
            }
            throw new IllegalStateException("Simulated mid-transaction failure");
        }));
        assertEquals(beforeCount, db.getAllUsers().size(), "Rolled back transaction must not persist partial row");
    }
}
