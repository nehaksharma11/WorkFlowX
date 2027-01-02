# WorkFlowX

Enterprise workflow and approval management platform built with Java 17 and Spring Boot.
This repository prepares the WorkFlowX 1.0.0 release; see
[`docs/releases/v1.0.0.md`](docs/releases/v1.0.0.md) for notes.

## Current milestone

The backend platform is implemented with employee and department management, JWT
authentication, task and leave workflows, notifications, audit logs, dashboards, and
OpenAPI documentation. Docker Compose deployment and GitHub Actions verification are
configured. See the [architecture and ER diagrams](docs/architecture-and-er.md) and
[project demonstration runbook](docs/demo.md).

## Run

```bash
export DB_URL=jdbc:postgresql://localhost:5432/workflowx
export DB_USERNAME=workflowx
read -rsp 'Database password: ' DB_PASSWORD; echo
export DB_PASSWORD
export JWT_SECRET="$(openssl rand -base64 48)"
# Optional: provision an initial administrator account.
export BOOTSTRAP_ADMIN_EMAIL=admin@example.com
read -rsp 'Bootstrap administrator password: ' BOOTSTRAP_ADMIN_PASSWORD; echo
export BOOTSTRAP_ADMIN_PASSWORD
./mvnw spring-boot:run
```

The health endpoint is available at `http://localhost:8080/actuator/health`.
Keep all environment values out of source control. The bootstrap administrator is created
only when both `BOOTSTRAP_ADMIN_EMAIL` and `BOOTSTRAP_ADMIN_PASSWORD` are configured.

## Docker Compose

Install Docker Engine and Compose, then create local environment settings and start the
PostgreSQL database and API:

```bash
cp .env.example .env
# Replace DB_PASSWORD and JWT_SECRET with unique local values.
docker compose up --build -d
docker compose ps
curl http://localhost:8080/actuator/health
```

The API is bound to localhost on port 8080 and PostgreSQL on port 5432 by default.
Change `APP_PORT` or `DB_PORT` in `.env` if those ports are already in use. PostgreSQL
data is retained in the `postgres_data` named volume. Stop the services with
`docker compose down`; this keeps the database volume. `.env` is ignored by Git and
must not contain production secrets in shared environments.

GitHub Actions runs `./mvnw verify` for pushes to `main` and pull requests targeting
`main`. The Docker image runs as a non-root user and has an Actuator health check.

### Builds behind a TLS-inspecting proxy

The Docker build accepts an optional trusted root CA as a BuildKit secret. It adds that
certificate to the builder's operating-system CA bundle and Java truststore before Maven
downloads dependencies. The certificate is not copied into the runtime image or committed
to the repository. Obtain the CA from your organization or system administrator; do not
disable certificate verification.

```bash
docker build \
  --secret id=build_ca_cert,src=/path/to/approved-root-ca.crt \
  -t workflowx:local .
DB_PASSWORD='use-a-unique-local-password' \
JWT_SECRET='use-a-random-secret-at-least-32-bytes-long' \
docker-compose up --no-build -d
```

The Compose file uses the `workflowx:local` image tag for this prebuilt-image path. Without
a custom CA, the usual `docker compose up --build -d` flow remains available.

## Authentication

`POST /api/auth/register` creates an active employee account with the `EMPLOYEE` role;
registration never accepts a caller-selected role. `POST /api/auth/login` authenticates
email/password credentials and returns a 15-minute HS256 bearer token.

Send the token as `Authorization: Bearer <accessToken>`. Employee listing and mutations,
and department mutations, require `ADMIN`. Manager reporting relationships can be set
for leave approvals, but employee listing remains admin-only.
Department reads and the health endpoints are public.

Example registration request:

```json
{
  "employeeNumber": "EMP-100",
  "firstName": "Rahul",
  "lastName": "Sharma",
  "email": "rahul@example.com",
  "password": "a-unique-password",
  "departmentId": 1
}
```

## REST endpoints

Interactive API documentation is available at `http://localhost:8080/swagger-ui.html`;
the OpenAPI JSON is at `/v3/api-docs`. Public registration/login and department reads
are documented without authentication; protected operations expose the JWT bearer
authorization control in Swagger UI.

| Area | Key endpoints |
|---|---|
| Authentication | `POST /api/auth/register`, `POST /api/auth/login` |
| Employees and departments | `/api/employees`, `/api/departments` |
| Tasks | `/api/tasks`, `/api/tasks/{id}/status`, `/api/tasks/{id}/comments`, `/api/tasks/{id}/history` |
| Leave | `/api/leave-balances`, `/api/leave-requests`, `/api/leave-requests/{id}/history` |
| Notifications and audit | `/api/notifications`, `/api/audit-logs` |
| Dashboards | `/api/dashboard/summary`, `/api/dashboard/departments` |

| Method | Endpoint | Purpose |
|---|---|---|
| GET | `/api/departments` | List departments |
| POST | `/api/departments` | Create department |
| GET | `/api/departments/{id}` | Get department |
| PUT | `/api/departments/{id}` | Update department |
| DELETE | `/api/departments/{id}` | Delete department |
| GET | `/api/employees?page=0&size=20` | List employees |
| POST | `/api/employees` | Create employee |
| GET | `/api/employees/{id}` | Get employee |
| PUT | `/api/employees/{id}` | Update employee |
| PATCH | `/api/employees/{id}/role` | Assign a role to an employee |
| DELETE | `/api/employees/{id}/role/{role}` | Remove an employee role |
| DELETE | `/api/employees/{id}` | Delete employee |
| POST | `/api/tasks` | Create and assign a task (admin/manager) |
| GET | `/api/tasks` | List visible tasks with filters and pagination |
| GET | `/api/tasks/{id}` | Get a visible task |
| PATCH | `/api/tasks/{id}/status` | Change status of a visible task |
| POST | `/api/tasks/{id}/comments` | Add a comment |
| GET | `/api/tasks/{id}/comments` | List comments |
| GET | `/api/tasks/{id}/history` | List status history |

Task lists support `status`, `priority`, `assigneeId`, `dueBefore` (ISO date), `q`
(title substring), and Spring pagination parameters such as `page` and `size`.
Administrators can view all tasks; other users can only see tasks they created or that
are assigned to their own employee profile. Status changes follow explicit transitions;
completed tasks cannot be reopened.

## Leave requests and approvals

Administrators can assign a user the `MANAGER` role with
`PATCH /api/employees/{id}/role`, then set an employee's `managerId` with
`PUT /api/employees/{id}`. Manager assignments require an active employee account with
the manager role; direct and indirect reporting cycles are rejected. Users should log in
again after a role change to receive a token with updated roles.

Administrators configure annual leave allocations with
`PUT /api/leave-balances/{employeeId}/{leaveType}/{year}`, for example:

```json
{"allocatedDays": 20}
```

Employees can check their balances at `GET /api/leave-balances/my` and submit requests
to `POST /api/leave-requests`. Leave types are `VACATION`, `SICK`, and `PERSONAL`.
Requested days are counted as inclusive calendar days (weekends and holidays are not
excluded). A single request cannot exceed 366 calendar days. Requests need an assigned
manager and configured balance for each calendar year they cover. Pending or approved
date ranges cannot overlap. Approval, request status,
approval history, and annual balance deductions are committed in one transaction; only
the assigned manager or an administrator can decide, and self-approval is forbidden.

Key endpoints are `GET /api/leave-requests/my`, `GET /api/leave-requests/pending`,
`POST /api/leave-requests/{id}/approve`, `POST /api/leave-requests/{id}/reject`, and
`GET /api/leave-requests/{id}/history`. Request lists are paginated.

## Notifications and audit logs

Task assignments and changes, and leave submissions and decisions, create in-app
notifications and audit records in the same database transaction as the business change.
Notifications are private to the recipient; use `GET /api/notifications`,
`PATCH /api/notifications/{id}/read`, and `PATCH /api/notifications/read-all`.
Audit history is admin-only and paginated at `GET /api/audit-logs`; filter with
`action`, `entityType`, `entityId`, or `actorId`. Audit entries record workflow identifiers
and state changes, not task descriptions, leave reasons, or comment bodies.

## Dashboards and reports

`GET /api/dashboard/summary` returns employee, task, overdue-task, leave-status, and
pending-approval counts scoped to the signed-in user. Administrators receive organization
totals; managers receive department employee totals plus their visible task/leave counts
and assigned approvals; employees receive their own employee, task, and leave counts.
`GET /api/dashboard/departments` returns department-level employee, task, and pending-leave
aggregates to administrators. Managers receive only their own department; employees are
not authorized for department reports.

## Architecture and demonstration

The [architecture and ER diagrams](docs/architecture-and-er.md) describe the application
layers and persisted relationships. Follow the [demonstration runbook](docs/demo.md) to
start the stack, verify Swagger/OpenAPI, and walk through authentication, task tracking,
notifications, and reporting.
