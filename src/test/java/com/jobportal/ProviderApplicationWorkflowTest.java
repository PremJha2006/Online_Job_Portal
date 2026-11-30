package com.jobportal;

import com.jobportal.config.DatabaseConfig;
import com.jobportal.database.Database;
import com.jobportal.model.ProviderApplication;
import com.jobportal.model.User;
import com.jobportal.security.PasswordUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

public class ProviderApplicationWorkflowTest {
    private Database db;

    @BeforeEach
    void setUp() throws Exception {
        Path tempDir = Files.createTempDirectory("jp-prov-test");
        db = new Database(DatabaseConfig.forInMemoryTest("prov_" + System.nanoTime(), tempDir.toString()));
    }

    @AfterEach
    void tearDown() {
        if (db != null) db.shutdown();
    }

    @Test
    void guestCanApplyAndAdminApprovalCreatesActiveEmployerAccount() {
        User admin = db.getUserById("u-admin-1");

        ProviderApplication pa = new ProviderApplication();
        pa.setApplicantName("Priya Nair");
        pa.setApplicantEmail("priya@quantumhire.io");
        pa.setAccountPasswordHash(PasswordUtil.hashPassword("QuantumPass99"));
        pa.setCompanyName("QuantumHire Systems");
        pa.setIndustry("Enterprise SaaS");
        pa.setLocation("Austin, TX");
        pa.setJustification("Hiring 10 full-stack engineers.");

        ProviderApplication submitted = db.submitProviderApplication(pa);
        assertEquals("pending", submitted.getStatus());

        // Duplicate pending submission blocked
        assertThrows(IllegalStateException.class, () -> db.submitProviderApplication(pa));

        // Admin approves -> creates employer account atomically
        ProviderApplication approved = db.reviewProviderApplication(submitted.getId(), "approved", "Verified business", admin);
        assertEquals("approved", approved.getStatus());

        User newEmployer = db.getUserByEmail("priya@quantumhire.io");
        assertNotNull(newEmployer);
        assertEquals("employer", newEmployer.getRole());
        assertEquals("QuantumHire Systems", newEmployer.getCompanyName());
        assertTrue(PasswordUtil.verifyPassword("QuantumPass99", newEmployer.getPassword()));
    }

    @Test
    void existingSeekerApprovalPromotesAccountToEmployer() {
        User admin = db.getUserById("u-admin-1");
        User seeker = db.getUserById("u-seeker-3");

        ProviderApplication pa = new ProviderApplication();
        pa.setApplicantUserId(seeker.getId());
        pa.setApplicantName(seeker.getName());
        pa.setApplicantEmail(seeker.getEmail());
        pa.setCompanyName("Marcus AI Consulting");
        pa.setJustification("Launching AI consulting practice.");

        ProviderApplication submitted = db.submitProviderApplication(pa);
        db.reviewProviderApplication(submitted.getId(), "approved", "Approved", admin);

        User promoted = db.getUserById(seeker.getId());
        assertEquals("employer", promoted.getRole());
        assertEquals("Marcus AI Consulting", promoted.getCompanyName());
    }
}
