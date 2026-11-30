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
import com.sun.net.httpserver.HttpServer;

import javax.swing.*;
import java.awt.*;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;

/**
 * Application entrypoint: initializes externalized configuration, JDBC connection pool,
 * security services, managed background task lifecycle, embedded HTTP/REST server,
 * and launches the Solid White & Light Blue Java Swing Desktop GUI on the EDT.
 */
public class Main {
    private HttpServer server;
    private Database db;
    private BackgroundTaskManager taskManager;
    private MainFrame mainFrame;

    public void start(boolean launchGui) throws Exception {
        DatabaseConfig config = DatabaseConfig.load();
        int port = config.getServerPort();

        this.db = new Database(config);
        SessionManager sessionManager = new SessionManager();
        AuthorizationService authService = new AuthorizationService();
        ResumeService resumeService = new ResumeService(config.getUploadDir());
        this.taskManager = new BackgroundTaskManager();
        this.taskManager.start(db, sessionManager);

        this.server = HttpServer.create(new InetSocketAddress(port), 0);
        this.server.createContext("/api", new ApiHandler(db, sessionManager, authService, resumeService, taskManager));
        this.server.createContext("/", new StaticFileHandler(db, sessionManager, authService, resumeService));
        this.server.setExecutor(Executors.newFixedThreadPool(16));
        this.server.start();

        Runtime.getRuntime().addShutdownHook(new Thread(this::stop, "jobportal-shutdown-hook"));

        System.out.println("==================================================================");
        System.out.println("  CareerPulse - Online Job Portal (Java Swing & Web Suite)");
        System.out.println("  JDBC Persistence | PBKDF2 Auth | RBAC | Separate Role UIs");
        System.out.println("==================================================================");
        System.out.println("  Web Portal URL  : http://localhost:" + port);
        System.out.println("  REST API Base   : http://localhost:" + port + "/api");
        System.out.println("  Database URL    : " + config.getUrl());
        System.out.println("  Desktop GUI     : " + (launchGui && !GraphicsEnvironment.isHeadless() ? "Launching Swing GUI..." : "Headless mode"));
        System.out.println("==================================================================");

        if (launchGui && !GraphicsEnvironment.isHeadless()) {
            AppController controller = new AppController(db, sessionManager, authService, resumeService, taskManager);
            SwingUtilities.invokeLater(() -> {
                try {
                    UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
                } catch (Exception ignored) {}
                this.mainFrame = new MainFrame(controller, port, this::stop);
                this.mainFrame.setVisible(true);
            });
        }
    }

    public void stop() {
        if (mainFrame != null) {
            SwingUtilities.invokeLater(() -> {
                if (mainFrame != null) {
                    mainFrame.dispose();
                    mainFrame = null;
                }
            });
        }
        if (server != null) {
            server.stop(1);
            server = null;
        }
        if (taskManager != null) {
            taskManager.shutdown();
        }
        if (db != null) {
            db.shutdown();
        }
    }

    public static void main(String[] args) {
        boolean headlessArg = false;
        for (String arg : args) {
            if ("--headless".equalsIgnoreCase(arg)) {
                headlessArg = true;
            }
        }
        Main app = new Main();
        try {
            app.start(!headlessArg);
        } catch (Exception e) {
            System.err.println("Failed to start CareerPulse Java Application: " + e.getMessage());
            e.printStackTrace();
            app.stop();
        }
    }
}
