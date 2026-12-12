package com.workflowx.leave;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.workflowx.department.DepartmentRequest;
import com.workflowx.department.DepartmentService;
import com.workflowx.employee.Employee;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "app.bootstrap-admin.email=admin@example.com",
        "app.bootstrap-admin.password=secure-admin-password"
})
@AutoConfigureMockMvc
@DirtiesContext
class LeaveWorkflowIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private DepartmentService departmentService;

    @Autowired
    private EmployeeRepository employees;

    @Test
    void assignedManagerApprovesLeaveAndBalanceIsDeductedOnce() throws Exception {
        Long departmentId = departmentService
                .create(new DepartmentRequest("People Operations")).id();
        registerEmployee("EMP-500", "manager@example.com", departmentId);
        String employeeToken = registerEmployee("EMP-501", "employee@example.com", departmentId);
        String adminToken = login("admin@example.com", "secure-admin-password");

        Long managerId = findEmployee("manager@example.com").getId();
        Employee employee = findEmployee("employee@example.com");
        mockMvc.perform(patch("/api/employees/" + managerId + "/role")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"role":"MANAGER"}
                                """))
                .andExpect(status().isNoContent());

        mockMvc.perform(put("/api/employees/" + employee.getId())
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "employeeNumber":"EMP-501",
                                  "firstName":"Test",
                                  "lastName":"User",
                                  "email":"employee@example.com",
                                  "status":"ACTIVE",
                                  "departmentId":%d,
                                  "managerId":%d
                                }
                                """.formatted(departmentId, managerId)))
                .andExpect(status().isOk());

        String managerToken = login("manager@example.com", "secure-employee-password");
        mockMvc.perform(put("/api/leave-balances/" + employee.getId() + "/VACATION/2027")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"allocatedDays":10}
                                """))
                .andExpect(status().isOk());

        MvcResult submitted = mockMvc.perform(post("/api/leave-requests")
                        .header("Authorization", bearer(employeeToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "leaveType":"VACATION",
                                  "startDate":"2027-01-10",
                                  "endDate":"2027-01-12",
                                  "reason":"Family trip"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode request = objectMapper.readTree(submitted.getResponse().getContentAsString());
        Long requestId = request.path("id").asLong();
        assertThat(request.path("status").asText()).isEqualTo("PENDING");
        assertThat(request.path("requestedDays").asInt()).isEqualTo(3);

        MvcResult managerNotifications = mockMvc.perform(get("/api/notifications")
                        .header("Authorization", bearer(managerToken)))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(objectMapper.readTree(managerNotifications.getResponse().getContentAsString())
                .path("content").get(0).path("title").asText())
                .isEqualTo("Leave request pending");

        MvcResult pending = mockMvc.perform(get("/api/leave-requests/pending")
                        .header("Authorization", bearer(managerToken)))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(objectMapper.readTree(pending.getResponse().getContentAsString())
                .path("content").size()).isEqualTo(1);

        mockMvc.perform(post("/api/leave-requests/" + requestId + "/approve")
                        .header("Authorization", bearer(employeeToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"comment":"I approve my own request"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/leave-requests/" + requestId + "/approve")
                        .header("Authorization", bearer(managerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"comment":"Approved"}
                                """))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/leave-requests/" + requestId + "/approve")
                        .header("Authorization", bearer(managerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"comment":"Duplicate approval attempt"}
                                """))
                .andExpect(status().isConflict());

        MvcResult history = mockMvc.perform(get("/api/leave-requests/" + requestId + "/history")
                        .header("Authorization", bearer(managerToken)))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(objectMapper.readTree(history.getResponse().getContentAsString()).size())
                .isEqualTo(1);

        MvcResult balances = mockMvc.perform(get("/api/leave-balances/my?year=2027")
                        .header("Authorization", bearer(employeeToken)))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(objectMapper.readTree(balances.getResponse().getContentAsString())
                .get(0).path("availableDays").asInt()).isEqualTo(7);

        MvcResult employeeNotifications = mockMvc.perform(get("/api/notifications")
                        .header("Authorization", bearer(employeeToken)))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(objectMapper.readTree(employeeNotifications.getResponse().getContentAsString())
                .path("content").get(0).path("title").asText())
                .isEqualTo("Leave request approved");

        MvcResult leaveAuditLogs = mockMvc.perform(get("/api/audit-logs?entityType=LEAVE_REQUEST&entityId="
                        + requestId)
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(objectMapper.readTree(leaveAuditLogs.getResponse().getContentAsString())
                .path("content").size()).isEqualTo(2);

        mockMvc.perform(post("/api/leave-requests")
                        .header("Authorization", bearer(employeeToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "leaveType":"VACATION",
                                  "startDate":"2027-01-11",
                                  "endDate":"2027-01-13",
                                  "reason":"Overlapping trip"
                                }
                                """))
                .andExpect(status().isConflict());
    }

    private String registerEmployee(String employeeNumber, String email, Long departmentId)
            throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "employeeNumber":"%s",
                                  "firstName":"Test",
                                  "lastName":"User",
                                  "email":"%s",
                                  "password":"secure-employee-password",
                                  "departmentId":%d
                                }
                                """.formatted(employeeNumber, email, departmentId)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("accessToken").asText();
    }

    private Employee findEmployee(String email) {
        return employees.findByEmailIgnoreCase(email).orElseThrow();
    }

    private String login(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("accessToken").asText();
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
