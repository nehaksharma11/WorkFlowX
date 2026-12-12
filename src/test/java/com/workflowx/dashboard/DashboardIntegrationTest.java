package com.workflowx.dashboard;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.workflowx.department.DepartmentRequest;
import com.workflowx.department.DepartmentService;
import com.workflowx.employee.EmployeeRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "app.bootstrap-admin.email=admin@example.com",
        "app.bootstrap-admin.password=secure-admin-password"
})
@AutoConfigureMockMvc
@DirtiesContext
class DashboardIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private DepartmentService departmentService;

    @Autowired
    private EmployeeRepository employees;

    @Test
    void summaryAndDepartmentReportsRespectRoleScope() throws Exception {
        Long departmentId = departmentService
                .create(new DepartmentRequest("Design")).id();
        String employeeToken = registerEmployee(departmentId);
        String adminToken = loginAdmin();
        Long employeeId = employees.findByEmailIgnoreCase("taylor@example.com")
                .orElseThrow().getId();
        Long taskId = createTask(adminToken, employeeId, "Delayed task");
        Long completedTaskId = createTask(adminToken, employeeId, "Finished task");
        mockMvc.perform(patch("/api/tasks/" + completedTaskId + "/status")
                        .header("Authorization", bearer(employeeToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"COMPLETED"}
                                """))
                .andExpect(status().isOk());

        MvcResult adminSummaryResult = mockMvc.perform(get("/api/dashboard/summary")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode adminSummary = objectMapper.readTree(
                adminSummaryResult.getResponse().getContentAsString());
        assertThat(adminSummary.path("totalEmployees").asLong()).isEqualTo(1);
        assertThat(adminSummary.path("activeEmployees").asLong()).isEqualTo(1);
        assertThat(adminSummary.path("totalTasks").asLong()).isEqualTo(2);
        assertThat(adminSummary.path("todoTasks").asLong()).isEqualTo(1);
        assertThat(adminSummary.path("completedTasks").asLong()).isEqualTo(1);
        assertThat(adminSummary.path("overdueTasks").asLong()).isEqualTo(1);
        assertThat(adminSummary.path("pendingApprovals").asLong()).isZero();

        MvcResult departments = mockMvc.perform(get("/api/dashboard/departments")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode departmentSummary = objectMapper
                .readTree(departments.getResponse().getContentAsString()).get(0);
        assertThat(departmentSummary.path("departmentId").asLong()).isEqualTo(departmentId);
        assertThat(departmentSummary.path("employeeCount").asLong()).isEqualTo(1);
        assertThat(departmentSummary.path("activeEmployeeCount").asLong()).isEqualTo(1);
        assertThat(departmentSummary.path("taskCount").asLong()).isEqualTo(2);
        assertThat(departmentSummary.path("completedTaskCount").asLong()).isEqualTo(1);

        MvcResult employeeSummaryResult = mockMvc.perform(get("/api/dashboard/summary")
                        .header("Authorization", bearer(employeeToken)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode employeeSummary = objectMapper.readTree(
                employeeSummaryResult.getResponse().getContentAsString());
        assertThat(employeeSummary.path("totalEmployees").asLong()).isEqualTo(1);
        assertThat(employeeSummary.path("totalTasks").asLong()).isEqualTo(2);
        assertThat(employeeSummary.path("completedTasks").asLong()).isEqualTo(1);
        assertThat(employeeSummary.path("overdueTasks").asLong()).isEqualTo(1);

        mockMvc.perform(get("/api/dashboard/departments")
                        .header("Authorization", bearer(employeeToken)))
                .andExpect(status().isForbidden());
    }

    private String registerEmployee(Long departmentId) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "employeeNumber":"EMP-600",
                                  "firstName":"Taylor",
                                  "lastName":"Morgan",
                                  "email":"taylor@example.com",
                                  "password":"secure-employee-password",
                                  "departmentId":%d
                                }
                                """.formatted(departmentId)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("accessToken").asText();
    }

    private String loginAdmin() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@example.com","password":"secure-admin-password"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("accessToken").asText();
    }

    private Long createTask(String adminToken, Long employeeId, String title) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/tasks")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title":"%s",
                                  "priority":"MEDIUM",
                                  "assigneeId":%d,
                                  "dueDate":"2020-01-01"
                                }
                                """.formatted(title, employeeId)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("id").asLong();
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
