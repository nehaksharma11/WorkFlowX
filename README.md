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
./mvnw spring-boot:run
```

The health endpoint is available at `http://localhost:8080/actuator/health`.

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
