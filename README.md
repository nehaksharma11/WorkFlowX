# WorkFlowX

Enterprise workflow and approval management platform built with Java 17 and Spring Boot.

## Current milestone

Employee and department CRUD APIs are implemented with validation, transactional services,
global error handling and PostgreSQL/Flyway persistence.

## Run

```bash
export DB_URL=jdbc:postgresql://localhost:5432/workflowx
export DB_USERNAME=workflowx
export DB_PASSWORD=workflowx
export JWT_SECRET='replace-with-a-random-secret-at-least-32-bytes-long'
# Optional: provision an initial administrator account.
export BOOTSTRAP_ADMIN_EMAIL=admin@example.com
export BOOTSTRAP_ADMIN_PASSWORD='use-a-unique-password-at-least-12-characters'
./mvnw spring-boot:run
```

The health endpoint is available at `http://localhost:8080/actuator/health`.
Keep all environment values out of source control. The bootstrap administrator is created
only when both `BOOTSTRAP_ADMIN_EMAIL` and `BOOTSTRAP_ADMIN_PASSWORD` are configured.

## Authentication

`POST /api/auth/register` creates an active employee account with the `EMPLOYEE` role;
registration never accepts a caller-selected role. `POST /api/auth/login` authenticates
email/password credentials and returns a 15-minute HS256 bearer token.

Send the token as `Authorization: Bearer <accessToken>`. Employee listing and mutations,
and department mutations, require `ADMIN`. Manager access to employee records remains
restricted until manager/employee reporting relationships are implemented.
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
