package com.jobportal.handler;

import com.jobportal.database.Database;
import com.jobportal.model.User;
import com.jobportal.security.AuthorizationService;
import com.jobportal.security.AuthorizationService.AuthException;
import com.jobportal.security.SessionManager;
import com.jobportal.service.ResumeService;
import com.jobportal.service.ResumeService.ResumeValidationException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;

/**
 * Serves static SPA web assets and authorizes private resume file downloads.
 */
public class StaticFileHandler implements HttpHandler {
    private final Database db;
    private final SessionManager sessionManager;
    private final AuthorizationService authService;
    private final ResumeService resumeService;

    public StaticFileHandler(Database db, SessionManager sessionManager,
                             AuthorizationService authService, ResumeService resumeService) {
        this.db = db;
        this.sessionManager = sessionManager;
        this.authService = authService;
        this.resumeService = resumeService;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();

        if (path.equals("/") || path.isEmpty()) {
            path = "/index.html";
        }

        // Handle private resume downloads with strict RBAC + path traversal protection
        if (path.startsWith("/uploads/")) {
            serveAuthorizedResume(exchange, path);
            return;
        }

        // Reject any path traversal attempt on static web assets
        if (path.contains("..") || path.indexOf('\0') >= 0) {
            sendTextResponse(exchange, 400, "Invalid path.");
            return;
        }

        byte[] content = loadResource("/web" + path);
        if (content == null) {
            Path webRoot = Paths.get("src/main/resources/web").toAbsolutePath().normalize();
            String rel = path.startsWith("/") ? path.substring(1) : path;
            Path localPath = webRoot.resolve(rel).normalize();
            if (localPath.startsWith(webRoot) && Files.isRegularFile(localPath)) {
                content = Files.readAllBytes(localPath);
            }
        }

        if (content == null && !path.contains(".")) {
            content = loadResource("/web/index.html");
            if (content == null) {
                File localIndex = new File("src/main/resources/web/index.html");
                if (localIndex.exists()) {
                    content = Files.readAllBytes(localIndex.toPath());
                }
            }
            path = "/index.html";
        }

        if (content == null) {
            sendTextResponse(exchange, 404, "404 Not Found: " + path);
            return;
        }

        String mimeType = getMimeType(path);
        exchange.getResponseHeaders().set("Content-Type", mimeType);
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        exchange.sendResponseHeaders(200, content.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(content);
        }
    }

    private void serveAuthorizedResume(HttpExchange exchange, String path) throws IOException {
        try {
            String token = ApiHandler.extractToken(exchange);
            if (token == null || token.isBlank()) {
                Map<String, String> query = ApiHandler.parseQuery(exchange.getRequestURI().getQuery());
                token = query.get("token");
            }
            String userId = token != null ? sessionManager.getUserIdForToken(token) : null;
            User currentUser = userId != null ? db.getUserById(userId) : null;

            authService.requireCanAccessResume(currentUser, path, db.getAllUsers(), db.getApplications(null));

            String filename = path.substring("/uploads/".length());
            byte[] bytes = resumeService.readResumeBytes(filename);
            if (bytes == null) {
                sendTextResponse(exchange, 404, "Resume file not found.");
                return;
            }

            String mime = filename.toLowerCase().endsWith(".pdf") ? "application/pdf" : "application/octet-stream";
            exchange.getResponseHeaders().set("Content-Type", mime);
            exchange.getResponseHeaders().set("Content-Disposition", "inline; filename=\"" + ResumeService.sanitizeDisplayFilename(filename) + "\"");
            exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        } catch (AuthException ae) {
            sendTextResponse(exchange, ae.getStatusCode(), ae.getMessage());
        } catch (ResumeValidationException rve) {
            sendTextResponse(exchange, 400, rve.getMessage());
        }
    }

    private void sendTextResponse(HttpExchange exchange, int code, String message) throws IOException {
        byte[] bytes = message.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=UTF-8");
        exchange.sendResponseHeaders(code, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private byte[] loadResource(String resourcePath) {
        try (InputStream is = getClass().getResourceAsStream(resourcePath)) {
            if (is == null) return null;
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int r;
            while ((r = is.read(buf)) != -1) {
                baos.write(buf, 0, r);
            }
            return baos.toByteArray();
        } catch (Exception e) {
            return null;
        }
    }

    private String getMimeType(String path) {
        if (path.endsWith(".html")) return "text/html; charset=UTF-8";
        if (path.endsWith(".css")) return "text/css; charset=UTF-8";
        if (path.endsWith(".js")) return "application/javascript; charset=UTF-8";
        if (path.endsWith(".json")) return "application/json; charset=UTF-8";
        if (path.endsWith(".png")) return "image/png";
        if (path.endsWith(".jpg") || path.endsWith(".jpeg")) return "image/jpeg";
        if (path.endsWith(".svg")) return "image/svg+xml";
        if (path.endsWith(".pdf")) return "application/pdf";
        return "application/octet-stream";
    }
}
