package com.workflowx.employee;

import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/employees")
public class EmployeeController {
    private final EmployeeService employees;

    public EmployeeController(EmployeeService employees) {
        this.employees = employees;
    }

    @GetMapping
    public Page<EmployeeResponse> findAll(
            @PageableDefault(size = 20, sort = "id") Pageable pageable) {
        return employees.findAll(pageable);
    }

    @GetMapping("/{id}")
    public EmployeeResponse findById(@PathVariable Long id) {
        return employees.findById(id);
    }

    @PostMapping
    public ResponseEntity<EmployeeResponse> create(@Valid @RequestBody EmployeeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(employees.create(request));
    }

    @PutMapping("/{id}")
    public EmployeeResponse update(@PathVariable Long id,
                                   @Valid @RequestBody EmployeeRequest request) {
        return employees.update(id, request);
    }

    @PatchMapping("/{id}/role")
    public ResponseEntity<Void> assignRole(@PathVariable Long id,
                                           @Valid @RequestBody RoleAssignmentRequest request) {
        employees.assignRole(id, request.role());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}/role/{role}")
    public ResponseEntity<Void> removeRole(@PathVariable Long id,
                                           @PathVariable com.workflowx.auth.RoleName role) {
        employees.removeRole(id, role);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        employees.delete(id);
        return ResponseEntity.noContent().build();
    }
}
