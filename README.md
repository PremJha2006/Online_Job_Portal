# CareerPulse — Online Job Portal (Java Swing & Web Edition)

A secure, role-based **Java Online Job Portal** featuring both a **native Java Swing Desktop GUI** and an **embedded HTTP/REST Web Portal** backed by a pooled **JDBC SQL database**. The interface uses a crisp, solid **white and light blue** theme with **distinct, specialized UIs** for Job Seekers, Job Providers, Provider Onboarding, and System Administrators.

---

## 1. Project Overview & Key Features

### Specialized Section UIs (Solid White & Light Blue)
1. **Job Seeker Hub (`SeekerSectionPanel` / Web Seeker View)**
   - **Layout**: Consumer career marketplace featuring a sky-blue top header, horizontal sub-tabs, left smart filter panel (keyword, location, category, workplace policy, salary slider, sort), and a 2-column job card feed.
   - **Capabilities**: Search & filter verified jobs, bookmark/save jobs, upload validated resumes (`PDF`/`DOCX`/`DOC`), submit applications, track progress via a 5-stage visual stepper (`Applied` → `Under Review` → `Shortlisted` → `Interview` → `Decision`), manage profile & resume vault, and reply to recruiters.
2. **Job Provider Console (`ProviderSectionPanel` / Web Provider View)**
   - **Layout**: Distinct B2B enterprise workspace featuring a fixed **left vertical command rail** and an operational right canvas—completely different from the Job Seeker marketplace UI.
   - **Capabilities**: Hiring overview KPIs & hiring funnel bar chart, Vacancy Operations table (edit, toggle active/closed, delete), split-pane Candidate Review Workbench (view authorized resumes, 1–5 star rating, internal notes, stage updates), direct Candidate Messenger, and Post Vacancy Studio.
3. **Become a Job Provider (`BecomeProviderPanel` / Web Onboarding View)**
   - **Open to Anyone**: Unauthenticated guests and logged-in Job Seekers can submit a formal verification request (Organization Name, Industry, Website, Registration No., Location, Hiring Justification) to become a Job Provider.
   - **Tracking & Onboarding**: Generates a tracking ID (`prov-...`) for live status lookups; upon Administrator approval, the applicant's account is atomically created or promoted to `employer`.
4. **Administrator Console (`AdminSectionPanel` / Web Admin View)**
   - **Capabilities**: Full User Account CRUD (create, suspend/activate, delete), Job Verification Queue (approve or reject with feedback), **Provider Application Approvals**, Platform Statistics charts, Live Activity Audit Feed, and System Settings configuration.

---

## 2. Technology Stack

- **Language**: Java 17+ (verified on Java 26.0.2 SE)
- **Desktop GUI**: Java Swing (`javax.swing.*`, `java.awt.*`, `SwingWorker`, Java2D Charts)
- **Web Server & API**: Built-in `com.sun.net.httpserver.HttpServer` + HTML5 / Tailwind CSS / Chart.js / Vanilla JS SPA
- **Database & Persistence**: JDBC with bounded `ConnectionPool`, `PreparedStatement`, explicit transactions, and `SchemaMigrator` (H2 2.2.224 embedded SQL in MySQL compatibility mode by default; MySQL Connector/J 8.4.0 supported via external configuration)
- **Security**: `PBKDF2WithHmacSHA256` password hashing (`65,536` iterations + 16-byte `SecureRandom` salt), Bearer session tokens (`SessionManager`), centralized RBAC (`AuthorizationService`), and magic-byte + path-traversal resume validation (`ResumeService`)
- **Automated Testing**: JUnit Jupiter 5.10.2 (`22` unit & integration tests)

---

## 3. Project Architecture & Directory Structure

```text
online-job-portal-java/
├── pom.xml                                  # Maven build & dependencies (H2, MySQL, JUnit 5)
├── config/
│   └── db.properties.example                # External configuration template (real config excluded)
├── run.ps1 / run.bat                        # Compile & launch Swing GUI + embedded Web Server
├── test.ps1 / test.bat                      # Compile & execute all JUnit 5 automated tests
├── EVALUATION_IMPROVEMENTS.md               # Detailed tutor feedback audit & fixes report
├── RUBRIC_MAPPING.md                        # Marking scheme alignment & collaboration template
├── uploads/                                 # Sandboxed storage for validated candidate resumes
└── src/
    ├── main/
    │   ├── java/com/jobportal/
    │   │   ├── Main.java                    # App bootstrap, HTTP server, Swing EDT launch, shutdown hook
    │   │   ├── config/DatabaseConfig.java   # Env var & external properties loader
    │   │   ├── security/
    │   │   │   ├── PasswordUtil.java        # PBKDF2WithHmacSHA256 + legacy migration
    │   │   │   ├── SessionManager.java      # SecureRandom Bearer session & reset tokens
    │   │   │   └── AuthorizationService.java# Centralized RBAC & ownership/IDOR checks
    │   │   ├── database/
    │   │   │   ├── ConnectionPool.java      # Thread-safe JDBC pool with health checks
    │   │   │   ├── SchemaMigrator.java      # Transactional versioned SQL schema migrations
    │   │   │   ├── Database.java            # Parameterized JDBC DAO + transactions
    │   │   │   └── SeedData.java            # Initial hashed accounts, jobs, apps, notifications
    │   │   ├── service/
    │   │   │   ├── ResumeService.java       # Extension, magic bytes, size & path-traversal checks
    │   │   │   └── BackgroundTaskManager.java # Managed ExecutorService & graceful shutdown
    │   │   ├── model/                       # User, Job, Application, ProviderApplication, Message, Notification, etc.
    │   │   ├── handler/                     # ApiHandler & StaticFileHandler (REST + authorized uploads)
    │   │   ├── ui/                          # Solid White & Light Blue Java Swing Desktop GUI
    │   │   │   ├── MainFrame.java
    │   │   │   ├── SeekerSectionPanel.java
    │   │   │   ├── ProviderSectionPanel.java
    │   │   │   ├── BecomeProviderPanel.java
    │   │   │   ├── AdminSectionPanel.java
    │   │   │   ├── AuthDialogs.java
    │   │   │   ├── AppController.java
    │   │   │   ├── SimpleBarChartPanel.java
    │   │   │   └── UiTheme.java
    │   │   └── util/JsonUtil.java           # Zero-dependency JSON parser/serializer
    │   └── resources/web/                   # Embedded Web SPA (index.html, css/style.css, js/app.js)
    └── test/java/com/jobportal/             # JUnit 5 Test Suites + TestConsoleRunner
```

---

## 4. Database Setup & Environment Configuration

1. **Zero-Config Embedded SQL Default**: By default, the application uses an embedded H2 SQL database (`jdbc:h2:file:./data/jobportal;MODE=MySQL;DB_CLOSE_DELAY=-1`) and automatically runs `SchemaMigrator` on startup.
2. **External Configuration (MySQL or Custom Paths)**:
   - Copy `config/db.properties.example` to `config/db.properties` (excluded from Git via `.gitignore`), **or** set environment variables:
     - `JOBPORTAL_DB_URL`
     - `JOBPORTAL_DB_USER`
     - `JOBPORTAL_DB_PASSWORD`
     - `JOBPORTAL_DB_POOL_SIZE`
     - `JOBPORTAL_UPLOAD_DIR`
     - `JOBPORTAL_PORT`
   - Never commit real database passwords into source files or version control.

---

## 5. How to Compile & Run

### Option A: PowerShell / Batch Scripts (No Maven Required)
```powershell
cd "C:\Users\Shivendra Sharma\.gemini\antigravity\scratch\online-job-portal-java"
powershell -ExecutionPolicy Bypass -File .\run.ps1
```
*(Or double-click `run.bat`. Pass `--headless` to run only the web portal without opening the Swing window.)*

### Option B: Maven
```bash
mvn compile exec:java
```

Once launched:
- **Java Swing Desktop GUI** opens automatically.
- **Web Portal** is simultaneously accessible at `http://localhost:8080`.

---

## 6. How to Run Automated Tests

```powershell
cd "C:\Users\Shivendra Sharma\.gemini\antigravity\scratch\online-job-portal-java"
powershell -ExecutionPolicy Bypass -File .\test.ps1
```
*(Or `test.bat` / `mvn test` if Maven is installed.)*

---

## 7. Security Improvements Implemented

- **Password Security**: `PBKDF2WithHmacSHA256` (`65,536` iterations + `16-byte` random salt + constant-time `MessageDigest.isEqual`), `transient` password fields (never serialized in JSON), password strength validation, and safe one-time migration for legacy SHA-256/plaintext records.
- **Database Security**: Zero hardcoded DB passwords; `PreparedStatement` with `?` placeholders across all SQL queries; `try-with-resources` + explicit `commit()` / `rollback()` transaction control.
- **Strict RBAC & Anti-IDOR**: Server-issued `SecureRandom` Bearer tokens (`SessionManager`) replace spoofable headers; `AuthorizationService` enforces role and resource ownership checks on every endpoint and resume download.
- **Resume Upload Protection**: Validates file extension, file size, and binary magic bytes (`%PDF-`, `PK`, `D0 CF 11 E0`), sanitizes names to UUIDs, and blocks path traversal (`..`, `/`, `\`).
- **Managed Concurrency**: Bounded `ThreadPoolExecutor` & `ScheduledExecutorService` with exception isolation and graceful shutdown hooks; all Swing updates execute safely via `SwingWorker` and `SwingUtilities.invokeLater`.

---

## 8. User Roles, Permissions & Demo Accounts

| Role | Key Capabilities | Demo Email |
|---|---|---|
| **Administrator** (`admin`) | User CRUD, Approve/Reject Jobs, Approve/Reject Provider Applications, Stats, Audit Logs, Settings | `admin@jobportal.com` |
| **Job Provider** (`employer`) | Post/Edit/Close own Jobs, Review own Job Applicants, Rate & Update Stages, Message Applicants | `recruiter@techcorp.com` |
| **Job Seeker** (`seeker`) | Search/Filter Jobs, Bookmark Jobs, Upload Resume, Submit Applications, Track 5-Stage Progress, Inbox | `john.dev@gmail.com` / `emily.ux@gmail.com` |
| **Guest / Any User** | Browse approved active jobs, Register as Seeker, **Apply to Become a Job Provider** | N/A |

*(Default password for seeded demo accounts: `password123` or `JOBPORTAL_DEMO_PASSWORD` env var.)*

---

## 9. Team Collaboration & Contributions (Template)

> *Note: Complete the table below with actual team member names, student IDs, and verified Git commits prior to final submission.*

| Team Member | Student ID | Assigned Module(s) | Verification Notes |
|---|---|---|---|
| *[Member 1 Name]* | *[ID]* | Core Backend, `Database` & `SchemaMigrator`, `ConnectionPool` | Verified via `DatabaseAndWorkflowTest` |
| *[Member 2 Name]* | *[ID]* | Security (`PasswordUtil`, `SessionManager`, `AuthorizationService`), `ResumeService` | Verified via `PasswordUtilTest`, `AuthorizationServiceTest`, `ResumeServiceTest` |
| *[Member 3 Name]* | *[ID]* | Swing Desktop GUI (`MainFrame`, `SeekerSectionPanel`, `ProviderSectionPanel`, `BecomeProviderPanel`) | Verified via `ApiAndSwingIntegrationTest` |
| *[Member 4 Name]* | *[ID]* | Web SPA (`index.html`, `app.js`), Documentation & QA Testing | Verified via live HTTP & JUnit 5 suite |

---

## 10. Known Limitations & Screenshot Instructions

- **Known Limitations**:
  - Password reset tokens are generated in memory via `SessionManager` without an external SMTP relay configured by default (reset token dispatch logs an audit event; SMTP integration can be added via `BackgroundTaskManager`).
  - Embedded H2 file storage is enabled by default for zero-setup portability; production multi-node deployments should point `config/db.properties` to an external MySQL instance.
- **Capturing Screenshots for Submission**:
  1. Launch `.\run.ps1` and capture **Job Seeker Hub** (card feed + filter sidebar).
  2. Click **Job Provider Console** (sign in via `Provider (TechCorp)`) to capture the distinct **left-rail B2B workbench**.
  3. Click **Become a Job Provider** to capture the provider onboarding form and status lookup.
  4. Sign in as **Admin (Alex)** and capture **Provider Applications** and **Platform Statistics**.
