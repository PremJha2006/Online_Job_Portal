# Marking Rubric Alignment (`RUBRIC_MAPPING.md`)

## 1. Category Assessment & Architectural Note

During Phase 1 inspection, the existing repository (`online-job-portal-java`) was identified as a **Java Web Application** (`com.sun.net.httpserver.HttpServer` + REST JSON API + Web SPA). At the same time, the tutor evaluation rubric referenced a **Java Swing GUI** expectation and the project owner explicitly requested full GUI coverage.

To honor the existing architecture **without destroying working web functionality** and satisfy the desktop GUI requirement cleanly:
- **Primary Applicable Rubric Category**: **B. Java Web Based Projects** (embedded HTTP server + REST backend + web frontend).
- **Desktop GUI Parity Added**: A complete, responsive **Java Swing Desktop GUI** (`com.jobportal.ui.*`) was layered cleanly onto the exact same `AppController` / `Database` / `Security` / `Service` backend—without introducing artificial servlets that conflict with the embedded `HttpServer` stack.

---

## 2. Rubric Coverage Table

### Category B: Java Web Based Projects (Primary Fit)

| Criterion | Max Marks | Supporting Evidence & Implemented Features |
|---|---|---|
| **1. Code Quality & Testing** | **10** | - Clean OOP separation: `config/`, `model/`, `security/`, `database/`, `service/`, `handler/`, `ui/`, `util/`.<br>- JDBC `ConnectionPool` with health validation, `PreparedStatement` everywhere, `try-with-resources`, and `withTransaction()` rollback safety.<br>- `PBKDF2WithHmacSHA256` salted password hashing (`PasswordUtil`), Bearer token auth (`SessionManager`), centralized RBAC (`AuthorizationService`), and validated uploads (`ResumeService`).<br>- **22 passing JUnit 5 tests** across 8 test classes (`.\test.ps1`). |
| **2. Teamwork & Collaboration** | **5** | - Git baseline checkpoint (`c136a3f`) preserved before improvements.<br>- `.gitignore` and `config/db.properties.example` prevent credential leakage between collaborators.<br>- `README.md` includes a structured module-ownership & contribution matrix ready to be completed with real team member details (no fabricated commits or fake contributions). |
| **3. Innovation / Extra Effort** | **2** | - **Dual Interface Parity**: Simultaneous Java Swing Desktop GUI + Browser Web Portal sharing one secure backend.<br>- **Specialized Distinct UIs**: Consumer Card Marketplace (`SeekerSectionPanel`) vs. Left-Rail B2B Command Center (`ProviderSectionPanel`), strictly in Solid White & Light Blue.<br>- **"Become a Job Provider" Onboarding Workflow**: Public/seeker application form with tracking ID lookup + transactional Admin approval that promotes/creates Employer accounts.<br>- Real-time notifications, 5-stage application stepper, Java2D & Chart.js analytics, and live audit logging. |

### Alignment Notes for Category A (Java GUI Based Projects — Reference)

| Criterion | Max Marks | Supporting Evidence in This Project |
|---|---|---|
| **Code Quality & Execution** | **5** | Full Java Swing Desktop GUI (`MainFrame`, `SeekerSectionPanel`, `ProviderSectionPanel`, `BecomeProviderPanel`, `AdminSectionPanel`) running off the EDT via `SwingWorker` and `SwingUtilities.invokeLater`, with graceful `ExecutorService` and `ConnectionPool` shutdown. |
| **Innovation / Extra Effort** | **2** | Custom Java2D solid-blue charts (`SimpleBarChartPanel`), `JFileChooser` resume validation, split-pane Candidate Review Workbench, and embedded HTTP REST server parity. |
| **Architectural Note on Servlets** | *(10)* | Because the baseline project uses `com.sun.net.httpserver.HttpServer` + Swing rather than a Jakarta Servlet container (Tomcat/Jetty WAR), adding `HttpServlet` wrappers arbitrarily would break standalone execution (`java -cp ... com.jobportal.Main`). Instead, clean `HttpHandler` REST controllers (`ApiHandler`, `StaticFileHandler`) follow standard controller separation. If a Servlet container deployment is mandatory for grading, `ApiHandler` methods can be wrapped in a `DispatcherServlet` mapped to `/api/*` using the same `Database`, `AuthorizationService`, and `ResumeService` classes. |
