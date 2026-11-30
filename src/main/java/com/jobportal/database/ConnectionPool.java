package com.jobportal.database;

import com.jobportal.config.DatabaseConfig;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Thread-safe bounded JDBC connection pool with health checks, automatic reconnection,
 * leak prevention, and graceful shutdown.
 */
public class ConnectionPool {
    private final DatabaseConfig config;
    private final BlockingQueue<Connection> available;
    private final int maxPoolSize;
    private final AtomicInteger createdCount = new AtomicInteger(0);
    private final AtomicBoolean closed = new AtomicBoolean(false);

    public ConnectionPool(DatabaseConfig config) throws SQLException {
        this.config = config;
        this.maxPoolSize = config.getPoolSize();
        this.available = new ArrayBlockingQueue<>(maxPoolSize);

        // Pre-warm initial connections (minimum 2)
        int initialCount = Math.min(2, maxPoolSize);
        for (int i = 0; i < initialCount; i++) {
            available.offer(createNewConnection());
            createdCount.incrementAndGet();
        }
    }

    private Connection createNewConnection() throws SQLException {
        if (config.getUsername().isEmpty() && config.getPassword().isEmpty()) {
            return DriverManager.getConnection(config.getUrl());
        }
        return DriverManager.getConnection(config.getUrl(), config.getUsername(), config.getPassword());
    }

    /**
     * Borrows a healthy JDBC connection from the pool, reconnecting if an idle connection became stale.
     */
    public Connection borrowConnection() throws SQLException {
        if (closed.get()) {
            throw new SQLException("ConnectionPool is already shut down.");
        }

        Connection conn = available.poll();
        if (conn == null && createdCount.get() < maxPoolSize) {
            synchronized (createdCount) {
                if (createdCount.get() < maxPoolSize) {
                    conn = createNewConnection();
                    createdCount.incrementAndGet();
                }
            }
        }

        if (conn == null) {
            try {
                conn = available.poll(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new SQLException("Interrupted while waiting for JDBC connection.", e);
            }
        }

        if (conn == null) {
            throw new SQLException("Timed out waiting for an available database connection.");
        }

        // Validate health & reconnect transparently if broken
        try {
            if (conn.isClosed() || !conn.isValid(2)) {
                closeQuietly(conn);
                conn = createNewConnection();
            }
            conn.setAutoCommit(true);
        } catch (SQLException e) {
            closeQuietly(conn);
            conn = createNewConnection();
        }

        return conn;
    }

    /**
     * Returns a connection back to the pool, or closes it if the pool is shut down or full.
     */
    public void releaseConnection(Connection conn) {
        if (conn == null) return;
        if (closed.get()) {
            closeQuietly(conn);
            return;
        }
        try {
            if (!conn.getAutoCommit()) {
                conn.rollback();
                conn.setAutoCommit(true);
            }
            if (conn.isClosed() || !available.offer(conn)) {
                closeQuietly(conn);
                createdCount.decrementAndGet();
            }
        } catch (SQLException e) {
            closeQuietly(conn);
            createdCount.decrementAndGet();
        }
    }

    public int getAvailableCount() {
        return available.size();
    }

    public int getCreatedCount() {
        return createdCount.get();
    }

    public boolean isClosed() {
        return closed.get();
    }

    /**
     * Gracefully closes all pooled JDBC connections on application shutdown.
     */
    public void shutdown() {
        if (closed.compareAndSet(false, true)) {
            Connection conn;
            while ((conn = available.poll()) != null) {
                closeQuietly(conn);
                createdCount.decrementAndGet();
            }
        }
    }

    private void closeQuietly(Connection conn) {
        try {
            if (conn != null && !conn.isClosed()) {
                conn.close();
            }
        } catch (SQLException ignored) {
        }
    }
}
