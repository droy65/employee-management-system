# PeopleDesk — Employee Management System

A full-stack, production-structured Employee Management System built with **Java 17**, **Spring Boot 3.3.5**, **Spring Data JPA + JdbcTemplate**, **Spring Security**, **MySQL 8**, and a responsive **HTML/CSS/JavaScript** dashboard.

---

## Core & Enhanced Features

1. **Authentication & Role-Based Access Control**
   - Employee self-registration (automatically provisions & links an Employee profile)
   - One-time first-run HR Administrator bootstrap (`/api/auth/bootstrap-admin`), permanently locked once the first user exists
   - BCrypt password hashing, password change endpoint, and stateless HTTP Basic security
2. **Employee Directory & Profiles**
   - Full CRUD (Admin) with auto-generated `EMP-1001` employee codes, compensation privacy (salary hidden from peers), and cascading cleanup on deletion
   - Multi-criteria search & filter by keyword, department, employment status (`ACTIVE`, `ON_LEAVE`, `INACTIVE`), employment type (`FULL_TIME`, `PART_TIME`, `INTERN`, `CONTRACT`), and sorting
   - Slide-over employee detail drawer + **CSV export** (`/api/employees/export`)
   - Self-service contact profile updates (`/api/profile`)
3. **Attendance Management**
   - Employee one-click **Self Check-In / Check-Out** with work mode (`ONSITE`, `REMOTE`, `HYBRID`) and automatic late-arrival detection
   - Admin attendance marking with duplicate employee/date protection and date/status filters
4. **Leave Management & Balances**
   - Leave types (`ANNUAL`, `SICK`, `CASUAL`, `UNPAID`) with automatic day-count calculation and balance validation
   - Admin approval/rejection workflow with reviewer comments and automatic balance deduction on approval
   - Employee ability to cancel `PENDING` leave requests
5. **JDBC + JPA Hybrid Persistence**
   - **JPA (`JpaRepository`)** for transactional entity CRUD and JPQL directory filtering
   - **JDBC (`JdbcTemplate`)** in `DashboardJdbcRepository` for fast SQL aggregations (department headcount, average compensation, 7-day attendance trends, leave breakdown)
6. **Announcements & Holidays Feed**
   - Admin-published company notices, HR policies, events, and holidays with pinning support
   - One-click **Load Sample Data** action for instant demonstration
7. **Validation, Exception Handling & Testing**
   - Jakarta Bean Validation on request DTOs with structured `ApiError` responses (`fieldErrors` map)
   - JUnit 5 + Mockito unit tests and `@SpringBootTest` + `MockMvc` integration tests using an isolated H2 test profile
8. **Containerized Deployment & CI**
   - `Dockerfile`, `docker-compose.yml` (App + MySQL 8), Spring Boot Actuator `/actuator/health`, and `.github/workflows/ci.yml`

---

## Requirements

- **Java 17+**
- **Maven 3.8+** (or Docker)
- **MySQL 8.0+**

---

## Running Locally (Windows PowerShell)

1. Start MySQL 8.0 locally (database `ems_db` is auto-created via `createDatabaseIfNotExist=true`).
2. Set your MySQL credentials in PowerShell (or edit `src/main/resources/application.properties`):
   ```powershell
   $env:DB_USERNAME="root"
   $env:DB_PASSWORD="your_mysql_password"
   ```
3. Run the application:
   ```powershell
   mvn spring-boot:run
   ```
4. Open **http://localhost:8080** in your browser.
5. On first launch, use the **Admin Setup** tab to create your initial HR Administrator account, sign in, and optionally click **Load Sample Data** on the dashboard.

---

## Running JUnit Tests

The test suite uses an isolated in-memory H2 database (`test` profile) so tests execute fast without needing a live MySQL server:

```powershell
mvn test
```

---

## Docker Deployment (App + MySQL 8)

```powershell
docker compose up --build -d
```

Then open **http://localhost:8080** (health probe at `/actuator/health`).

---

## REST API Reference (`/api`)

| Method | Endpoint | Access | Description |
|---|---|---|---|
| `GET` | `/auth/status` | Public | Check whether initial admin setup is required |
| `POST` | `/auth/bootstrap-admin` | First run only | Create initial HR Administrator |
| `POST` | `/auth/register` | Public | Register a new employee account |
| `GET` | `/auth/me` | Authenticated | Current user & leave balances |
| `PUT` | `/auth/change-password` | Authenticated | Update password |
| `GET` | `/dashboard/summary` | Authenticated | JDBC-powered KPIs, department stats & 7-day trend |
| `POST` | `/admin/seed-demo` | Admin | Load sample workforce data |
| `GET` | `/employees` | Authenticated | Search, filter (`q`, `department`, `status`, `employmentType`) & sort |
| `GET` | `/employees/departments` | Authenticated | Distinct department list |
| `GET` | `/employees/{id}` | Authenticated | View employee profile |
| `POST` | `/employees` | Admin | Create employee record |
| `PUT` | `/employees/{id}` | Admin | Update employee record |
| `DELETE` | `/employees/{id}` | Admin | Delete employee & linked records |
| `GET` | `/employees/export` | Authenticated | Download directory as CSV |
| `PUT` | `/profile` | Authenticated | Update own contact details |
| `GET` | `/attendance` | Authenticated | List/filter attendance logs |
| `POST` | `/attendance` | Authenticated | Mark attendance (Admin any; Employee self) |
| `POST` | `/attendance/check-in` | Authenticated | Self check-in for today |
| `POST` | `/attendance/check-out` | Authenticated | Self check-out for today |
| `GET` | `/leaves` | Authenticated | List/filter leave requests |
| `POST` | `/leaves` | Authenticated | Apply for leave |
| `PUT` | `/leaves/{id}/decision` | Admin | Approve or reject leave with comment |
| `PUT` | `/leaves/{id}/cancel` | Authenticated | Cancel pending leave request |
| `GET` | `/announcements` | Authenticated | List announcements & holidays |
| `POST` | `/announcements` | Admin | Publish announcement |
| `DELETE` | `/announcements/{id}` | Admin | Delete announcement |

---

## Project Structure

```text
EmployeeManagementSystem/
├── .github/workflows/ci.yml        # GitHub Actions CI pipeline
├── docs/schema.sql                 # Reference MySQL 8 DDL
├── Dockerfile                      # Multi-stage container build
├── docker-compose.yml              # MySQL 8 + App stack
├── pom.xml                         # Maven dependencies & plugins
└── src/
    ├── main/
    │   ├── java/com/genc/ems/
    │   │   ├── config/             # SecurityConfig
    │   │   ├── controller/         # REST controllers & ApiExceptionHandler
    │   │   ├── dto/                # Validated Java record DTOs
    │   │   ├── model/              # JPA entities & enums
    │   │   ├── repository/         # JPA repositories & DashboardJdbcRepository
    │   │   └── service/            # Business logic services
    │   └── resources/
    │       ├── static/             # Frontend (index.html, styles.css, app.js)
    │       └── application.properties
    └── test/
        ├── java/com/genc/ems/      # JUnit 5 unit & MockMvc integration tests
        └── resources/application-test.properties
```
