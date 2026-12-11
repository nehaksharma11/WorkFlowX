ALTER TABLE employees ADD COLUMN manager_id BIGINT;

ALTER TABLE employees
    ADD CONSTRAINT fk_employee_manager FOREIGN KEY (manager_id) REFERENCES employees(id);

CREATE INDEX idx_employees_manager_id ON employees(manager_id);

CREATE TABLE leave_balances (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    employee_id BIGINT NOT NULL,
    leave_type VARCHAR(30) NOT NULL,
    leave_year INTEGER NOT NULL,
    allocated_days INTEGER NOT NULL,
    used_days INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_leave_balance_employee FOREIGN KEY (employee_id) REFERENCES employees(id),
    CONSTRAINT uq_leave_balance_employee_type_year UNIQUE (employee_id, leave_type, leave_year),
    CONSTRAINT chk_leave_balance_allocated CHECK (allocated_days >= 0),
    CONSTRAINT chk_leave_balance_used CHECK (used_days >= 0 AND used_days <= allocated_days)
);

CREATE TABLE leave_requests (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    employee_id BIGINT NOT NULL,
    approver_id BIGINT NOT NULL,
    leave_type VARCHAR(30) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    reason VARCHAR(2000) NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_leave_request_employee FOREIGN KEY (employee_id) REFERENCES employees(id),
    CONSTRAINT fk_leave_request_approver FOREIGN KEY (approver_id) REFERENCES employees(id),
    CONSTRAINT chk_leave_request_dates CHECK (start_date <= end_date),
    CONSTRAINT chk_leave_request_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED'))
);

CREATE INDEX idx_leave_requests_employee_dates ON leave_requests(employee_id, start_date, end_date);
CREATE INDEX idx_leave_requests_approver_status ON leave_requests(approver_id, status);

CREATE TABLE approval_history (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    leave_request_id BIGINT NOT NULL,
    actor_id BIGINT NOT NULL,
    decision VARCHAR(20) NOT NULL,
    comment VARCHAR(2000),
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_approval_history_request FOREIGN KEY (leave_request_id)
        REFERENCES leave_requests(id) ON DELETE CASCADE,
    CONSTRAINT fk_approval_history_actor FOREIGN KEY (actor_id) REFERENCES user_accounts(id)
);

CREATE INDEX idx_approval_history_request_id ON approval_history(leave_request_id, created_at);
