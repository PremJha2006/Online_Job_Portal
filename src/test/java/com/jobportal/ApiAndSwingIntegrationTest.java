package com.jobportal;

import com.jobportal.config.DatabaseConfig;
import com.jobportal.database.Database;
import com.jobportal.handler.ApiHandler;
import com.jobportal.handler.StaticFileHandler;
import com.jobportal.security.AuthorizationService;
import com.jobportal.security.SessionManager;
import com.jobportal.service.BackgroundTaskManager;
import com.jobportal.service.ResumeService;
import com.jobportal.ui.AppController;
import com.jobportal.ui.MainFrame;
import com.jobportal.util.JsonUtil;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.*;
import java.awt.*;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.*;

public class ApiAndSwingIntegrationTest {
    private Database db;
    private SessionManager sessionManager;
    private AuthorizationService authService;
    private ResumeService resumeService;
    private BackgroundTaskManager taskManager;
    private HttpServer server;
    private int port;
    private HttpClient client;

    @BeforeEach
    void setUp() throws Exception {
        Path uploadDir = Files.createTempDirectory("jp-int-uploads");
        DatabaseConfig cfg = DatabaseConfig.forInMemoryTest("int_" + System.nanoTime(), uploadDir.toString());
        db = new Database(cfg);
        sessionManager = new SessionManager();
        authService = new AuthorizationService();
        resumeService = new ResumeService(cfg.getUploadDir());
        taskManager = new BackgroundTaskManager();
        taskManager.start(db, sessionManager);

        server = HttpServer.create(new InetSocketAddress(0), 0);
        port = server.getAddress().getPort();
        server.createContext("/api", new ApiHandler(db, sessionManager, authService, resumeService, taskManager));
        server.createContext("/", new StaticFileHandler(db, sessionManager, authService, resumeService));
        server.setExecutor(Executors.newFixedThreadPool(4));
        server.start();

        client = HttpClient.newHttpClient();
    }

    @AfterEach
    void tearDown() {
        if (server != null) server.stop(0);
        if (taskManager != null) taskManager.shutdown();
        if (db != null) db.shutdown();
    }

    private HttpResponse<String> request(String method, String path, String body, String token) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
            .uri(URI.create("http://localhost:" + port + path))
            .header("Content-Type", "application/json");
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        if ("GET".equals(method)) {
            builder.GET();
        } else if ("POST".equals(method)) {
            builder.POST(HttpRequest.BodyPublishers.ofString(body != null ? body : ""));
        } else if ("PATCH".equals(method)) {
            builder.method("PATCH", HttpRequest.BodyPublishers.ofString(body != null ? body : ""));
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void rbacBlocksUnauthenticatedAndUnauthorizedRequestsOverHttp() throws Exception {
        // Unauthenticated users endpoint must return 401
        HttpResponse<String> unauthUsers = request("GET", "/api/users", null, null);
        assertEquals(401, unauthUsers.statusCode());

        // Login as seeker
        HttpResponse<String> loginSeeker = request("POST", "/api/auth/login",
            "{\"email\":\"john.dev@gmail.com\",\"password\":\"password123\"}", null);
        assertEquals(200, loginSeeker.statusCode());
        Map<String, Object> loginMap = JsonUtil.parseObject(loginSeeker.body());
        String seekerToken = JsonUtil.getStr(loginMap, "token", "");
        assertFalse(seekerToken.isBlank());
        assertFalse(loginSeeker.body().contains("pbkdf2_sha256"), "Password hash must never appear in API JSON");

        // Seeker cannot list users or access admin stats -> 403
        assertEquals(403, request("GET", "/api/users", null, seekerToken).statusCode());
        assertEquals(403, request("GET", "/api/stats/admin", null, seekerToken).statusCode());

        // Login as admin -> 200
        HttpResponse<String> loginAdmin = request("POST", "/api/auth/login",
            "{\"email\":\"admin@jobportal.com\",\"password\":\"password123\"}", null);
        String adminToken = JsonUtil.getStr(JsonUtil.parseObject(loginAdmin.body()), "token", "");
        assertEquals(200, request("GET", "/api/users", null, adminToken).statusCode());
    }

    @Test
    void providerApplicationAndResumeUploadEndToEndOverHttp() throws Exception {
        // Guest applies to become Job Provider
        Map<String, Object> provPayload = new HashMap<>();
        provPayload.put("applicantName", "Nadia Lin");
        provPayload.put("applicantEmail", "nadia@novaops.io");
        provPayload.put("password", "NovaPass99");
        provPayload.put("companyName", "NovaOps Inc");
        provPayload.put("industry", "Cloud");
        provPayload.put("location", "Denver, CO");
        provPayload.put("justification", "Hiring cloud reliability engineers.");

        HttpResponse<String> provRes = request("POST", "/api/provider-applications", JsonUtil.toJson(provPayload), null);
        assertEquals(201, provRes.statusCode());

        // Seeker uploads valid PDF resume and downloads it with token; unauthorized user gets 403
        HttpResponse<String> loginSeeker1 = request("POST", "/api/auth/login",
            "{\"email\":\"john.dev@gmail.com\",\"password\":\"password123\"}", null);
        String s1Token = JsonUtil.getStr(JsonUtil.parseObject(loginSeeker1.body()), "token", "");

        HttpResponse<String> loginSeeker2 = request("POST", "/api/auth/login",
            "{\"email\":\"emily.ux@gmail.com\",\"password\":\"password123\"}", null);
        String s2Token = JsonUtil.getStr(JsonUtil.parseObject(loginSeeker2.body()), "token", "");

        String b64Pdf = Base64.getEncoder().encodeToString("%PDF-1.4\nJohn Resume".getBytes(StandardCharsets.UTF_8));
        HttpResponse<String> upRes = request("POST", "/api/upload-resume",
            "{\"fileName\":\"john_cv.pdf\",\"contentBase64\":\"" + b64Pdf + "\"}", s1Token);
        assertEquals(200, upRes.statusCode());
        String fileUrl = JsonUtil.getStr(JsonUtil.parseObject(upRes.body()), "fileUrl", "");
        assertTrue(fileUrl.startsWith("/uploads/"));

        // Owner can download
        assertEquals(200, request("GET", fileUrl, null, s1Token).statusCode());
        // Other seeker gets 403
        assertEquals(403, request("GET", fileUrl, null, s2Token).statusCode());
    }

    @Test
    void swingMainFrameInitializesCleanlyOnEdt() throws Exception {
        if (GraphicsEnvironment.isHeadless()) {
            return;
        }
        AppController ctrl = new AppController(db, sessionManager, authService, resumeService, taskManager);
        SwingUtilities.invokeAndWait(() -> {
            MainFrame frame = new MainFrame(ctrl, port, null);
            assertNotNull(frame);
            assertEquals("CareerPulse — Online Job Portal (Java Swing & Web Suite)", frame.getTitle());
            frame.showSection("SEEKER");
            frame.showSection("PROVIDER");
            frame.showSection("BECOME_PROVIDER");
            frame.dispose();
        });
    }
}
