package com.jobportal.config;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * Loads database and server configuration safely from environment variables
 * or an external properties file (config/db.properties) excluded from version control.
 */
public class DatabaseConfig {
    private static final String DEFAULT_CONFIG_PATH = "config/db.properties";
    private static final String DEFAULT_H2_URL = "jdbc:h2:file:./data/jobportal;MODE=MySQL;DB_CLOSE_DELAY=-1";

    private final String url;
    private final String username;
    private final String password;
    private final int poolSize;
    private final String uploadDir;
    private final int serverPort;

    public DatabaseConfig(String url, String username, String password, int poolSize, String uploadDir, int serverPort) {
        this.url = url;
        this.username = username != null ? username : "";
        this.password = password != null ? password : "";
        this.poolSize = Math.max(2, poolSize);
        this.uploadDir = (uploadDir != null && !uploadDir.isBlank()) ? uploadDir : "uploads";
        this.serverPort = serverPort > 0 ? serverPort : 8080;
    }

    /**
     * Loads configuration with precedence:
     * 1. Environment variables (JOBPORTAL_DB_URL, JOBPORTAL_DB_USER, JOBPORTAL_DB_PASSWORD, etc.)
     * 2. External file config/db.properties (if present)
     * 3. Safe embedded H2 local database defaults (no hardcoded external credentials)
     */
    public static DatabaseConfig load() {
        return load(DEFAULT_CONFIG_PATH);
    }

    public static DatabaseConfig load(String configPath) {
        Properties props = new Properties();
        File configFile = new File(configPath);
        if (configFile.exists() && configFile.isFile()) {
            try (InputStream is = new FileInputStream(configFile)) {
                props.load(is);
            } catch (IOException e) {
                System.err.println("Warning: Could not read " + configPath + ": " + e.getMessage());
            }
        }

        String url = resolve("JOBPORTAL_DB_URL", props.getProperty("db.url"), DEFAULT_H2_URL);
        String user = resolve("JOBPORTAL_DB_USER", props.getProperty("db.user"), "");
        String pass = resolve("JOBPORTAL_DB_PASSWORD", props.getProperty("db.password"), "");
        int poolSize = parseInt(resolve("JOBPORTAL_DB_POOL_SIZE", props.getProperty("db.poolSize"), "8"), 8);
        String uploadDir = resolve("JOBPORTAL_UPLOAD_DIR", props.getProperty("uploads.dir"), "uploads");
        int port = parseInt(resolve("PORT", resolve("JOBPORTAL_PORT", props.getProperty("server.port"), "8080"), "8080"), 8080);

        return new DatabaseConfig(url, user, pass, poolSize, uploadDir, port);
    }

    /**
     * Creates an isolated in-memory H2 configuration for automated JUnit tests.
     */
    public static DatabaseConfig forInMemoryTest(String dbName, String uploadDir) {
        String safeName = (dbName != null && !dbName.isBlank()) ? dbName : "testdb";
        return new DatabaseConfig(
            "jdbc:h2:mem:" + safeName + ";MODE=MySQL;DB_CLOSE_DELAY=-1",
            "",
            "",
            4,
            uploadDir,
            8080
        );
    }

    private static String resolve(String envKey, String propValue, String fallback) {
        String envVal = System.getenv(envKey);
        if (envVal != null && !envVal.isBlank()) {
            return envVal.trim();
        }
        if (propValue != null && !propValue.isBlank()) {
            return propValue.trim();
        }
        return fallback;
    }

    private static int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public String getUrl() { return url; }
    public String getUsername() { return username; }
    public String getPassword() { return password; }
    public int getPoolSize() { return poolSize; }
    public String getUploadDir() { return uploadDir; }
    public int getServerPort() { return serverPort; }
}
