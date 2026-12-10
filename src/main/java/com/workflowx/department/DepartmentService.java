package com.workflowx.department;

import com.workflowx.common.exception.DuplicateResourceException;
import com.workflowx.common.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class DepartmentService {
    private final DepartmentRepository departments;

    public DepartmentService(DepartmentRepository departments) {
        this.departments = departments;
    }

    @Transactional(readOnly = true)
    public List<DepartmentResponse> findAll() {
        return departments.findAll().stream().map(DepartmentResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public DepartmentResponse findById(Long id) {
        return DepartmentResponse.from(getDepartment(id));
    }

    @Transactional
    public DepartmentResponse create(DepartmentRequest request) {
        if (departments.existsByNameIgnoreCase(request.name())) {
            throw new DuplicateResourceException("Department name already exists");
        }
        Department department = new Department(request.name().trim());
        return DepartmentResponse.from(departments.save(department));
    }

    @Transactional
    public DepartmentResponse update(Long id, DepartmentRequest request) {
        Department department = getDepartment(id);
        departments.findByNameIgnoreCase(request.name().trim()).ifPresent(existing -> {
            if (!existing.getId().equals(id)) {
                throw new DuplicateResourceException("Department name already exists");
            }
        });
        department.setName(request.name().trim());
        return DepartmentResponse.from(departments.save(department));
    }

    @Transactional
    public void delete(Long id) {
        Department department = getDepartment(id);
        departments.delete(department);
    }

    private Department getDepartment(Long id) {
        return departments.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found: " + id));
    }
}
