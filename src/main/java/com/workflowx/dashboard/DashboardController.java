package com.workflowx.dashboard;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {
    private final DashboardService dashboard;

    public DashboardController(DashboardService dashboard) {
        this.dashboard = dashboard;
    }

    @GetMapping("/summary")
    public DashboardSummaryResponse summary(Authentication authentication) {
        return dashboard.summary(authentication.getName());
    }

    @GetMapping("/departments")
    public List<DepartmentSummaryResponse> departmentSummaries(Authentication authentication) {
        return dashboard.departmentSummaries(authentication.getName());
    }
}
