package com.jobportal.service;

import com.jobportal.database.Database;
import com.jobportal.security.SessionManager;

import java.time.LocalDate;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Managed background task lifecycle coordinator using bounded ExecutorService and ScheduledExecutorService.
 * Handles asynchronous background jobs, periodic session cleanup, job deadline checks, and graceful shutdown.
 */
public class BackgroundTaskManager {
    private final ExecutorService workerPool;
    private final ScheduledExecutorService scheduler;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicInteger completedTaskCount = new AtomicInteger(0);

    public BackgroundTaskManager() {
        ThreadFactory workerFactory = new NamedThreadFactory("jobportal-worker-");
        ThreadFactory schedulerFactory = new NamedThreadFactory("jobportal-scheduler-");

        this.workerPool = new ThreadPoolExecutor(
            2, 4,
            60L, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(200),
            workerFactory,
            new ThreadPoolExecutor.CallerRunsPolicy()
        );
        this.scheduler = Executors.newScheduledThreadPool(2, schedulerFactory);
    }

    public void start(Database db, SessionManager sessionManager) {
        if (!running.compareAndSet(false, true)) {
            return;
        }

        // Periodic expired session & password-reset token cleanup (every 5 minutes)
        scheduler.scheduleAtFixedRate(() -> {
            try {
                int removed = sessionManager.cleanupExpiredTokens();
                completedTaskCount.incrementAndGet();
                if (removed > 0) {
                    System.out.println("[BackgroundTask] Cleaned up " + removed + " expired session/reset tokens.");
                }
            } catch (Exception e) {
                System.err.println("[BackgroundTask] Session cleanup error: " + e.getMessage());
            }
        }, 1, 5, TimeUnit.MINUTES);

        // Periodic expired job deadline closer (every 15 minutes)
        scheduler.scheduleAtFixedRate(() -> {
            try {
                int closed = db.closeExpiredJobs(LocalDate.now().toString());
                completedTaskCount.incrementAndGet();
                if (closed > 0) {
                    db.logActivity("jobs_expired", "System", "system", "Auto-closed " + closed + " expired job listings.");
                }
            } catch (Exception e) {
                System.err.println("[BackgroundTask] Job deadline check error: " + e.getMessage());
            }
        }, 1, 15, TimeUnit.MINUTES);
    }

    /**
     * Submits a managed asynchronous task with exception isolation so failures never crash worker threads.
     */
    public Future<?> submitAsync(Runnable task) {
        if (!running.get() && workerPool.isShutdown()) {
            throw new IllegalStateException("BackgroundTaskManager is shut down.");
        }
        return workerPool.submit(() -> {
            try {
                task.run();
                completedTaskCount.incrementAndGet();
            } catch (Exception e) {
                System.err.println("[BackgroundTask] Async task failed: " + e.getMessage());
            }
        });
    }

    public int getCompletedTaskCount() {
        return completedTaskCount.get();
    }

    public boolean isRunning() {
        return running.get() && !workerPool.isShutdown() && !scheduler.isShutdown();
    }

    public boolean isTerminated() {
        return workerPool.isTerminated() && scheduler.isTerminated();
    }

    /**
     * Gracefully terminates all background executors to prevent orphaned threads or memory leaks.
     */
    public void shutdown() {
        running.set(false);
        scheduler.shutdown();
        workerPool.shutdown();
        try {
            if (!scheduler.awaitTermination(3, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
            if (!workerPool.awaitTermination(5, TimeUnit.SECONDS)) {
                workerPool.shutdownNow();
            }
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
            workerPool.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    private static class NamedThreadFactory implements ThreadFactory {
        private final String prefix;
        private final AtomicInteger counter = new AtomicInteger(1);

        NamedThreadFactory(String prefix) {
            this.prefix = prefix;
        }

        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, prefix + counter.getAndIncrement());
            t.setDaemon(true);
            return t;
        }
    }
}
