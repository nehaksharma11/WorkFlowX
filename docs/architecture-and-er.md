# WorkFlowX architecture and data model

## Application architecture

```mermaid
flowchart LR
    Client["Browser, curl, or API client"] -->|HTTP + JWT| Security["Spring Security<br/>stateless JWT validation"]
    Security --> Controllers["REST controllers<br/>auth, employees, departments,<br/>tasks, leave, reporting"]
    Controllers --> Services["Application services<br/>validation, authorization,<br/>workflow rules, transactions"]
    Services --> Repositories["Spring Data JPA repositories"]
    Repositories --> PostgreSQL[("PostgreSQL")]
    Flyway["Flyway migrations"] --> PostgreSQL
    Springdoc["Springdoc OpenAPI<br/>Swagger UI + /v3/api-docs"] -. documents .-> Controllers
    Compose["Docker Compose<br/>API + PostgreSQL"] -. runs .-> Controllers
    Compose -. runs .-> PostgreSQL
```

The API is a stateless Spring Boot application. Controllers expose HTTP contracts,
services enforce business rules and transaction boundaries, and repositories persist
entities in PostgreSQL. Flyway owns schema creation and upgrades. Authentication uses
short-lived HS256 bearer tokens; authorization is enforced by Spring Security and service
rules. Workflow changes write related notifications and audit entries in the same
transaction.

## Entity relationship diagram

```mermaid
erDiagram
    DEPARTMENTS ||--o{ EMPLOYEES : contains
    EMPLOYEES o|--o{ EMPLOYEES : manages
    EMPLOYEES o|--o| USER_ACCOUNTS : "has login"
    USER_ACCOUNTS ||--o{ USER_ROLES : assigned
    ROLES ||--o{ USER_ROLES : grants
    USER_ACCOUNTS ||--o{ TASKS : creates
    EMPLOYEES ||--o{ TASKS : assigned
    TASKS ||--o{ TASK_COMMENTS : has
    USER_ACCOUNTS ||--o{ TASK_COMMENTS : authors
    TASKS ||--o{ TASK_HISTORY : records
    USER_ACCOUNTS ||--o{ TASK_HISTORY : changes
    EMPLOYEES ||--o{ LEAVE_BALANCES : owns
    EMPLOYEES ||--o{ LEAVE_REQUESTS : requests
    EMPLOYEES ||--o{ LEAVE_REQUESTS : approves
    LEAVE_REQUESTS ||--o{ APPROVAL_HISTORY : records
    USER_ACCOUNTS ||--o{ APPROVAL_HISTORY : decides
    USER_ACCOUNTS ||--o{ NOTIFICATIONS : receives
    USER_ACCOUNTS ||--o{ AUDIT_LOGS : acts

    DEPARTMENTS {
        bigint id PK
        string name UK
        timestamp created_at
        timestamp updated_at
    }
    EMPLOYEES {
        bigint id PK
        string employee_number UK
        string email UK
        string first_name
        string last_name
        string status
        bigint department_id FK
        bigint manager_id FK
    }
    USER_ACCOUNTS {
        bigint id PK
        string email UK
        string password_hash
        bigint employee_id FK,UK
        boolean enabled
    }
    ROLES {
        bigint id PK
        string name UK
    }
    USER_ROLES {
        bigint user_id PK,FK
        bigint role_id PK,FK
    }
    TASKS {
        bigint id PK
        string title
        string priority
        string status
        date due_date
        bigint created_by FK
        bigint assignee_id FK
    }
    TASK_COMMENTS {
        bigint id PK
        bigint task_id FK
        bigint author_id FK
        text content
        timestamp created_at
    }
    TASK_HISTORY {
        bigint id PK
        bigint task_id FK
        bigint actor_id FK
        string from_status
        string to_status
        timestamp changed_at
    }
    LEAVE_BALANCES {
        bigint id PK
        bigint employee_id FK
        string leave_type
        int leave_year
        int allocated_days
        int used_days
    }
    LEAVE_REQUESTS {
        bigint id PK
        bigint employee_id FK
        bigint approver_id FK
        string leave_type
        date start_date
        date end_date
        string status
    }
    APPROVAL_HISTORY {
        bigint id PK
        bigint leave_request_id FK
        bigint actor_id FK
        string decision
        timestamp created_at
    }
    NOTIFICATIONS {
        bigint id PK
        bigint recipient_id FK
        string entity_type
        bigint entity_id
        timestamp read_at
    }
    AUDIT_LOGS {
        bigint id PK
        bigint actor_id FK
        string action
        string entity_type
        bigint entity_id
        timestamp created_at
    }
```

`USER_ACCOUNTS.employee_id` is nullable for administrator accounts created by the
bootstrap configuration. An employee may have at most one account. The application
enforces additional workflow constraints (such as manager eligibility, leave overlap
checks, and task status transitions) beyond the foreign keys and checks shown here.
Database definitions are maintained in `src/main/resources/db/migration`.
