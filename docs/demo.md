# WorkFlowX project demonstration

This runbook demonstrates the deployed API using the Docker Compose stack and a local
API client. It requires Docker Compose, `curl`, and `jq`.

## Start the application

Copy `.env.example` to `.env`, then set unique local values for `DB_PASSWORD` and
`JWT_SECRET`. Configure both bootstrap admin values before starting the API:

```dotenv
BOOTSTRAP_ADMIN_EMAIL=admin@example.com
BOOTSTRAP_ADMIN_PASSWORD=replace-with-a-unique-password
```

The bootstrap password must be at least 12 characters. Start the stack and set a base
URL for the requests below:

```bash
docker compose up --build -d
docker compose ps
export API=http://localhost:8080
```

Check application readiness and confirm the API description and Swagger UI are served:

```bash
curl --fail "$API/actuator/health" | jq .
curl --fail "$API/v3/api-docs" | jq -e '.info.title == "WorkFlowX API"'
curl --fail --silent --output /dev/null "$API/swagger-ui/index.html"
```

## Demonstrate an authenticated workflow

Log in as the bootstrapped administrator and save the token:

```bash
export ADMIN_EMAIL=admin@example.com
export ADMIN_PASSWORD=replace-with-a-unique-password
export ADMIN_TOKEN=$(
  curl --fail --silent "$API/api/auth/login" \
    -H 'Content-Type: application/json' \
    -d "{\"email\":\"$ADMIN_EMAIL\",\"password\":\"$ADMIN_PASSWORD\"}" |
  jq -r .accessToken
)
```

Create a department, then register an employee in it. Registration returns a bearer token
for the new employee, while the administrator can look up the employee ID:

```bash
export DEMO_SUFFIX=$(date +%s)
export DEPARTMENT_ID=$(
  curl --fail --silent "$API/api/departments" \
    -H "Authorization: Bearer $ADMIN_TOKEN" \
    -H 'Content-Type: application/json' \
    -d "{\"name\":\"Demo-$DEMO_SUFFIX\"}" | jq -r .id
)
export EMPLOYEE_EMAIL="employee-$DEMO_SUFFIX@example.com"
export EMPLOYEE_TOKEN=$(
  curl --fail --silent "$API/api/auth/register" \
  -H 'Content-Type: application/json' \
  -d "{\"employeeNumber\":\"DEMO-$DEMO_SUFFIX\",\"firstName\":\"Taylor\",\"lastName\":\"Example\",\"email\":\"$EMPLOYEE_EMAIL\",\"password\":\"Demo-password-$DEMO_SUFFIX\",\"departmentId\":$DEPARTMENT_ID}" |
  jq -r .accessToken
)
export EMPLOYEE_ID=$(
  curl --fail --silent "$API/api/employees?page=0&size=100" \
    -H "Authorization: Bearer $ADMIN_TOKEN" |
  jq -r --arg email "$EMPLOYEE_EMAIL" '.content[] | select(.email == $email) | .id'
)
```

Create a task for the new employee, add a comment, and move it through its status workflow:

```bash
export TASK_ID=$(
  curl --fail --silent "$API/api/tasks" \
    -H "Authorization: Bearer $ADMIN_TOKEN" \
    -H 'Content-Type: application/json' \
    -d "{\"title\":\"Demonstration task\",\"description\":\"Track this work in WorkFlowX\",\"priority\":\"MEDIUM\",\"assigneeId\":$EMPLOYEE_ID}" |
  jq -r .id
)
curl --fail --silent -X POST "$API/api/tasks/$TASK_ID/comments" \
    -H "Authorization: Bearer $ADMIN_TOKEN" \
    -H 'Content-Type: application/json' \
    -d '{"content":"Starting the demonstration task."}' | jq .
curl --fail --silent -X PATCH "$API/api/tasks/$TASK_ID/status" \
  -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"status":"IN_PROGRESS"}' | jq .
curl --fail --silent -X PATCH "$API/api/tasks/$TASK_ID/status" \
  -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"status":"COMPLETED"}' | jq .
curl --fail --silent "$API/api/tasks/$TASK_ID/history" \
  -H "Authorization: Bearer $ADMIN_TOKEN" | jq .
curl --fail --silent "$API/api/notifications" \
  -H "Authorization: Bearer $EMPLOYEE_TOKEN" | jq .
curl --fail --silent "$API/api/dashboard/summary" \
  -H "Authorization: Bearer $EMPLOYEE_TOKEN" | jq .
curl --fail --silent "$API/api/audit-logs?page=0&size=10" \
  -H "Authorization: Bearer $ADMIN_TOKEN" | jq .
```

The task status history, notification list, dashboard summary, and admin audit log can be
used to demonstrate the resulting workflow records. To stop the local stack while keeping
its database volume, run `docker compose down`.
