package com.jobportal;

import com.jobportal.model.Application;
import com.jobportal.model.Job;
import com.jobportal.model.User;
import com.jobportal.security.AuthorizationService;
import com.jobportal.security.AuthorizationService.AuthException;
import com.jobportal.security.SessionManager;
import org.junit.jupiter.api.Test;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

public class AuthorizationServiceTest {
    private final AuthorizationService auth = new AuthorizationService();

    private User makeUser(String id, String role, String status) {
        User u = new User(id, "User " + id, id + "@test.com", "hash", role, status);
        return u;
    }

    @Test
    void requireRole_enforcesAdminEmployerAndSeekerPermissions() {
        User admin = makeUser("a1", "admin", "active");
        User emp = makeUser("e1", "employer", "active");
        User seeker = makeUser("s1", "seeker", "active");
        User suspended = makeUser("s2", "seeker", "suspended");

        assertDoesNotThrow(() -> auth.requireRole(admin, "admin"));
        assertThrows(AuthException.class, () -> auth.requireRole(emp, "admin"));
        assertThrows(AuthException.class, () -> auth.requireRole(seeker, "employer"));
        assertThrows(AuthException.class, () -> auth.requireAuthenticated(null));
        assertThrows(AuthException.class, () -> auth.requireAuthenticated(suspended));
    }

    @Test
    void requireCanManageJob_preventsCrossEmployerIdor() {
        User emp1 = makeUser("u-emp-1", "employer", "active");
        User emp2 = makeUser("u-emp-2", "employer", "active");
        User admin = makeUser("u-admin-1", "admin", "active");

        Job emp1Job = new Job();
        emp1Job.setId("job-1");
        emp1Job.setEmployerId("u-emp-1");

        assertDoesNotThrow(() -> auth.requireCanManageJob(emp1, emp1Job));
        assertDoesNotThrow(() -> auth.requireCanManageJob(admin, emp1Job));
        AuthException ex = assertThrows(AuthException.class, () -> auth.requireCanManageJob(emp2, emp1Job));
        assertEquals(403, ex.getStatusCode());
    }

    @Test
    void requireCanAccessResume_blocksUnauthorizedUsers() {
        User seekerOwner = makeUser("u-s1", "seeker", "active");
        seekerOwner.setResumeUrl("/uploads/resume_s1.pdf");
        User otherSeeker = makeUser("u-s2", "seeker", "active");
        User empWithApp = makeUser("u-e1", "employer", "active");
        User empWithoutApp = makeUser("u-e2", "employer", "active");

        Application app = new Application();
        app.setId("app-1");
        app.setEmployerId("u-e1");
        app.setSeekerId("u-s1");
        app.setResumeUrl("/uploads/resume_s1.pdf");

        assertDoesNotThrow(() -> auth.requireCanAccessResume(seekerOwner, "/uploads/resume_s1.pdf",
            Collections.singletonList(seekerOwner), Collections.singletonList(app)));
        assertDoesNotThrow(() -> auth.requireCanAccessResume(empWithApp, "/uploads/resume_s1.pdf",
            Collections.singletonList(seekerOwner), Collections.singletonList(app)));
        assertThrows(AuthException.class, () -> auth.requireCanAccessResume(otherSeeker, "/uploads/resume_s1.pdf",
            Collections.singletonList(seekerOwner), Collections.singletonList(app)));
        assertThrows(AuthException.class, () -> auth.requireCanAccessResume(empWithoutApp, "/uploads/resume_s1.pdf",
            Collections.singletonList(seekerOwner), Collections.singletonList(app)));
    }

    @Test
    void sessionManager_issuesValidatesAndInvalidatesTokens() {
        SessionManager sm = new SessionManager();
        String token = sm.createSession("u-seeker-1");
        assertEquals("u-seeker-1", sm.getUserIdForToken(token));
        sm.invalidateSession(token);
        assertNull(sm.getUserIdForToken(token));
    }
}
