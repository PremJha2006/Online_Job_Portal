# Evaluation Improvements & Audit Report (`EVALUATION_IMPROVEMENTS.md`)

## 1. Phase 1 Project Audit Summary

### Original Architecture Observed
Prior to remediation, the project at `online-job-portal-java/` was a **Java Web Application** powered by `com.sun.net.httpserver.HttpServer` (`Main.java`, `ApiHandler.java`, `StaticFileHandler.java`) with an HTML/JS frontend (`src/main/resources/web/`) and an in-memory `ConcurrentHashMap` store (`Database.java`).

### Key Weaknesses & Tutor-Identified Issues Found in Audit
1. **Plaintext Passwords & Credential Exposure**:
   - `SeedData.java` and `ApiHandler.java` stored raw plaintext passwords (`"password123"`) in `User.password`.
   - `JsonUtil.toJson(user)` serialized all fields via reflection, exposing passwords in `/api/auth/login` and `/api/users` JSON responses.
2. **Broken Authentication & Missing RBAC (IDOR Vulnerability)**:
   - `ApiHandler` trusted a raw client-supplied `x-user-id` header with no cryptographic session validation—allowing any caller to impersonate an Administrator (`x-user-id: u-admin-1`).
   - Protected routes (`/api/users`, `/api/jobs/{id}/approval`, `/api/settings`, `/api/activity-logs`, `/uploads/*`) lacked server-side role and resource-ownership checks.
3. **No JDBC Persistence, Pooling, or Transactions**:
   - Data resided solely in volatile `ConcurrentHashMap` structures with no `PreparedStatement`, no SQL injection test coverage, no connection pool, and no rollback on multi-step failures.
4. **Unvalidated Resume Handling**:
   - `handleUploadResume` generated placeholder names without reading or validating file bytes, extensions, size limits, or path traversal (`..`).
   - `/uploads/*` allowed unauthenticated downloads of any file.
5. **Lack of Native Java Swing GUI & Unmanaged Background Threads**:
   - Although the tutor evaluation referenced a Java Swing desktop GUI, no Swing interface existed—and the UI lacked separate specialized layouts for Job Seekers vs. Job Providers as well as a public "Apply to become a Job Provider" section.
6. **Zero Automated Tests**:
   - `src/test/java/` did not exist.

---

## 2. Implemented Solutions Mapped to Tutor Feedback

| Tutor Recommendation | Implemented Solution & File(s) |
|---|---|
| **1. Password Security** | Created `PasswordUtil.java` using `PBKDF2WithHmacSHA256` (`65,536` iterations, 16-byte `SecureRandom` salt, constant-time `MessageDigest.isEqual`). Marked `User.password` and `ProviderApplication.accountPasswordHash` as `transient` so hashes never appear in JSON. Added `verifyPassword` legacy SHA-256/plaintext migration (`needsRehash`), password strength checks, `/api/auth/change-password`, `/api/auth/request-reset`, and `/api/auth/reset-password`. |
| **2. Database Security & 8. Connection Management** | Created `DatabaseConfig.java` (reads env vars or external `config/db.properties` excluded via `.gitignore`; template at `config/db.properties.example`), `ConnectionPool.java` (thread-safe bounded queue with `isValid(2)` health checks, auto-reconnect, and clean `shutdown()`), `SchemaMigrator.java` (versioned transactional SQL migrations), and JDBC `Database.java` using 100% `PreparedStatement`, `try-with-resources`, and `withTransaction()` (`setAutoCommit(false)` / `commit()` / `rollback()`). |
| **3. Strict RBAC** | Created `SessionManager.java` (256-bit `SecureRandom` Bearer tokens with TTL) and `AuthorizationService.java`. Enforced `401`/`403` checks across `ApiHandler.java`, `StaticFileHandler.java`, and Swing controllers (`ProviderSectionPanel`, `AdminSectionPanel`), blocking cross-employer IDOR, self-role escalation, and unauthorized resume access. |
| **4. Multithreading & 5. Background Task Lifecycle** | Created `BackgroundTaskManager.java` with bounded `ThreadPoolExecutor`, `ScheduledExecutorService`, named daemon threads, exception isolation, periodic token cleanup, expired-job closure, and JVM shutdown hook in `Main.java`. Swing UI updates execute safely off the EDT via `SwingWorker` in `AppController.java`. |
| **6. Resume Handling** | Created `ResumeService.java` validating allowed extensions (`pdf`, `docx`, `doc`), binary magic bytes (`%PDF-`, `PK`, OLE2), max size (`SystemSettings`), strict path-traversal rejection (`..`, `/`, `\`, null byte, canonical containment), and UUID storage names. |
| **7. Automated Testing** | Added 6 JUnit 5 test suites (`22` tests total) + `TestConsoleRunner.java` + `test.ps1` / `test.bat` covering hashing, RBAC/IDOR, JDBC transactions & SQL injection, provider onboarding, resume validation, messaging privacy, background task shutdown, HTTP integration, and Swing `MainFrame` initialization. |
| **UI Specialization & Solid White/Light Blue Theme** | Built both a native **Java Swing Desktop GUI** (`com.jobportal.ui.*`) and updated the **Web SPA** (`src/main/resources/web/*`) strictly in **solid white & light blue** (`#ffffff`, `#f4f9fd`, `#f0f7ff`, `#e0f2fe`, `#0284c7`, `#0369a1`) with distinct UIs for **Job Seeker Hub**, **Job Provider Console**, **Become a Job Provider**, and **Admin Console**. |

---

## 3. Testing Performed & Verification Results

1. **Automated JUnit 5 Suite (`powershell -ExecutionPolicy Bypass -File .\test.ps1`)**:
   - **Containers**: `8` found, `8` started, `8` successful, `0` failed.
   - **Tests**: `22` found, `22` started, `22` successful, `0` failed, `0` skipped.
   - Test classes executed:
     - `PasswordUtilTest` (4 tests)
     - `AuthorizationServiceTest` (4 tests)
     - `DatabaseAndWorkflowTest` (4 tests)
     - `ProviderApplicationWorkflowTest` (2 tests)
     - `ResumeServiceTest` (3 tests)
     - `MessagingAndBackgroundTaskTest` (2 tests)
     - `ApiAndSwingIntegrationTest` (3 tests — live HTTP RBAC, end-to-end provider application & resume download authorization, and Swing `MainFrame` EDT instantiation).
2. **Live Server Boot & HTTP Verification (`Main --headless`)**:
   - Started `com.jobportal.Main --headless` on port `18080`.
   - Verified `GET /` returned HTTP `200`, `GET /api/jobs` returned `3` approved active jobs (hiding `2` pending jobs), and `POST /api/auth/login` issued a 43-character Bearer token for `admin@jobportal.com`.

---

## 4. Mapping to Marking Rubric

See [`RUBRIC_MAPPING.md`](RUBRIC_MAPPING.md) for the complete breakdown across both **Java Web Based Projects** and **Java GUI Based Projects** evaluation criteria.
