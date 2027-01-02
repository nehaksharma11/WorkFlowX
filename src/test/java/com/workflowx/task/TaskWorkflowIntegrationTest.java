package com.workflowx.task;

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
class TaskWorkflowIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private DepartmentService departmentService;

    @Autowired
    private EmployeeRepository employees;

    @Test
    void taskAssignmentStatusCommentsAndHistoryAreRestrictedToParticipants() throws Exception {
        Long departmentId = departmentService
                .create(new DepartmentRequest("Engineering")).id();
        String employeeToken = registerEmployee("EMP-400", "owner@example.com", departmentId);
        String outsiderToken = registerEmployee("EMP-401", "outsider@example.com", departmentId);
        String adminToken = loginAdmin();
        Long assigneeId = employees.findByEmailIgnoreCase("owner@example.com")
                .orElseThrow().getId();

        MvcResult created = mockMvc.perform(post("/api/tasks")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title":"Prepare release",
                                  "description":"Complete release checklist",
                                  "priority":"HIGH",
                                  "assigneeId":%d,
                                  "dueDate":"2027-01-15"
                                }
                                """.formatted(assigneeId)))
                .andExpect(status().isCreated())
                .andReturn();
        Long taskId = objectMapper.readTree(created.getResponse().getContentAsString())
                .path("id").asLong();

        MvcResult notifications = mockMvc.perform(get("/api/notifications")
                        .header("Authorization", bearer(employeeToken)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode taskNotification = objectMapper
                .readTree(notifications.getResponse().getContentAsString())
                .path("content").get(0);
        assertThat(taskNotification.path("title").asText()).isEqualTo("Task assigned");
        Long notificationId = taskNotification.path("id").asLong();
        mockMvc.perform(patch("/api/notifications/" + notificationId + "/read")
                        .header("Authorization", bearer(outsiderToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/notifications/" + notificationId + "/read")
                        .header("Authorization", bearer(employeeToken)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/tasks/" + taskId)
                        .header("Authorization", bearer(outsiderToken)))
                .andExpect(status().isForbidden());

        MvcResult outsiderTasks = mockMvc.perform(get("/api/tasks")
                        .header("Authorization", bearer(outsiderToken)))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(objectMapper.readTree(outsiderTasks.getResponse().getContentAsString())
                .path("content").size()).isZero();

        MvcResult assignedTasks = mockMvc.perform(get("/api/tasks?priority=HIGH&size=1")
                        .header("Authorization", bearer(employeeToken)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode assignedTaskPage = objectMapper.readTree(
                assignedTasks.getResponse().getContentAsString());
        assertThat(assignedTaskPage.path("content").size()).isEqualTo(1);
        assertThat(assignedTaskPage.path("page").path("totalElements").asLong()).isEqualTo(1);

        mockMvc.perform(patch("/api/tasks/" + taskId + "/status")
                        .header("Authorization", bearer(employeeToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"IN_PROGRESS"}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/tasks/" + taskId + "/comments")
                        .header("Authorization", bearer(employeeToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"content":"Started work"}
                                """))
                .andExpect(status().isCreated());

        MvcResult comments = mockMvc.perform(get("/api/tasks/" + taskId + "/comments")
                        .header("Authorization", bearer(employeeToken)))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(objectMapper.readTree(comments.getResponse().getContentAsString()).size())
                .isEqualTo(1);

        MvcResult history = mockMvc.perform(get("/api/tasks/" + taskId + "/history")
                        .header("Authorization", bearer(employeeToken)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode entries = objectMapper.readTree(history.getResponse().getContentAsString());
        assertThat(entries.size()).isEqualTo(2);
        assertThat(entries.get(1).path("toStatus").asText()).isEqualTo("IN_PROGRESS");

        mockMvc.perform(patch("/api/tasks/" + taskId + "/status")
                        .header("Authorization", bearer(employeeToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"COMPLETED"}
                                """))
                .andExpect(status().isOk());
        mockMvc.perform(patch("/api/tasks/" + taskId + "/status")
                        .header("Authorization", bearer(employeeToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"TODO"}
                                """))
                .andExpect(status().isConflict());

        MvcResult auditLogs = mockMvc.perform(get("/api/audit-logs?entityType=TASK&entityId="
                        + taskId)
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(objectMapper.readTree(auditLogs.getResponse().getContentAsString())
                .path("content").size()).isEqualTo(4);
        mockMvc.perform(get("/api/audit-logs")
                        .header("Authorization", bearer(employeeToken)))
                .andExpect(status().isForbidden());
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

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
