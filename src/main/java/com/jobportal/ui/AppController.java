package com.jobportal.ui;

import com.jobportal.database.Database;
import com.jobportal.model.User;
import com.jobportal.security.AuthorizationService;
import com.jobportal.security.PasswordUtil;
import com.jobportal.security.SessionManager;
import com.jobportal.service.BackgroundTaskManager;
import com.jobportal.service.ResumeService;

import javax.swing.*;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

/**
 * Shared application controller bridging Swing UI panels with secure backend services
 * and executing database/I-O work off the EDT via SwingWorker.
 */
public class AppController {
    private final Database db;
    private final SessionManager sessionManager;
    private final AuthorizationService authService;
    private final ResumeService resumeService;
    private final BackgroundTaskManager taskManager;

    private User currentUser;
    private String sessionToken;
    private Runnable onSessionChanged;

    public AppController(Database db, SessionManager sessionManager, AuthorizationService authService,
                         ResumeService resumeService, BackgroundTaskManager taskManager) {
        this.db = db;
        this.sessionManager = sessionManager;
        this.authService = authService;
        this.resumeService = resumeService;
        this.taskManager = taskManager;
    }

    public Database getDb() { return db; }
    public SessionManager getSessionManager() { return sessionManager; }
    public AuthorizationService getAuthService() { return authService; }
    public ResumeService getResumeService() { return resumeService; }
    public BackgroundTaskManager getTaskManager() { return taskManager; }

    public User getCurrentUser() {
        if (sessionToken == null) return null;
        String uid = sessionManager.getUserIdForToken(sessionToken);
        if (uid == null) {
            currentUser = null;
            sessionToken = null;
            return null;
        }
        return currentUser;
    }

    public String getSessionToken() { return sessionToken; }

    public void setOnSessionChanged(Runnable callback) {
        this.onSessionChanged = callback;
    }

    public User login(String email, String password) {
        User user = db.getUserByEmail(email);
        if (user == null || !PasswordUtil.verifyPassword(password, user.getPassword())) {
            throw new IllegalArgumentException("Invalid email or password.");
        }
        if ("suspended".equalsIgnoreCase(user.getStatus())) {
            throw new IllegalStateException("Your account is suspended. Contact administrator.");
        }
        if (PasswordUtil.needsRehash(user.getPassword())) {
            String upgraded = PasswordUtil.hashPassword(password);
            db.updatePasswordHash(user.getId(), upgraded);
            user.setPassword(upgraded);
        }
        this.sessionToken = sessionManager.createSession(user.getId());
        this.currentUser = user;
        db.logActivity("user_login", user.getName(), user.getRole(), user.getName() + " signed in via Swing GUI");
        notifySessionChanged();
        return user;
    }

    public User registerSeeker(String name, String email, String password, String title, String location) {
        if (name == null || name.isBlank() || email == null || !email.contains("@")) {
            throw new IllegalArgumentException("Valid name and email are required.");
        }
        String err = PasswordUtil.validateStrength(password);
        if (err != null) throw new IllegalArgumentException(err);
        if (!db.getSettings().isAllowNewRegistrations()) {
            throw new IllegalStateException("New user registrations are currently disabled by administrator.");
        }
        if (db.getUserByEmail(email) != null) {
            throw new IllegalArgumentException("An account with this email already exists.");
        }
        User u = new User();
        u.setName(name.trim());
        u.setEmail(email.trim());
        u.setPassword(PasswordUtil.hashPassword(password));
        u.setRole("seeker");
        u.setStatus("active");
        u.setTitle(title != null ? title.trim() : "");
        u.setLocation(location != null ? location.trim() : "");
        User created = db.createUser(u);
        this.sessionToken = sessionManager.createSession(created.getId());
        this.currentUser = created;
        notifySessionChanged();
        return created;
    }

    public void refreshCurrentUser() {
        User u = getCurrentUser();
        if (u != null) {
            this.currentUser = db.getUserById(u.getId());
            notifySessionChanged();
        }
    }

    public void logout() {
        if (sessionToken != null) {
            sessionManager.invalidateSession(sessionToken);
        }
        sessionToken = null;
        currentUser = null;
        notifySessionChanged();
    }

    private void notifySessionChanged() {
        if (onSessionChanged != null) {
            SwingUtilities.invokeLater(onSessionChanged);
        }
    }

    /**
     * Executes background database/service work off the EDT using SwingWorker
     * and dispatches success/error callbacks safely on the EDT.
     */
    public <T> void runAsync(Callable<T> work, Consumer<T> onSuccess, Consumer<Throwable> onError) {
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return work.call();
            }

            @Override
            protected void done() {
                try {
                    T result = get();
                    if (onSuccess != null) onSuccess.accept(result);
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    if (onError != null) onError.accept(cause);
                }
            }
        }.execute();
    }
}
