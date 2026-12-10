package com.workflowx.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.workflowx.department.DepartmentRequest;
import com.workflowx.department.DepartmentService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "app.bootstrap-admin.email=admin@example.com",
        "app.bootstrap-admin.password=secure-admin-password"
})
@AutoConfigureMockMvc
@DirtiesContext
class AuthSecurityIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private DepartmentService departmentService;

    @Test
    void registrationCreatesEmployeeAndTokenCannotReadAdminOnlyEmployeeList() throws Exception {
        Long departmentId = departmentService
                .create(new DepartmentRequest("Engineering")).id();
        String registerBody = """
                {
                  "employeeNumber": "EMP-300",
                  "firstName": "Sam",
                  "lastName": "Lee",
                  "email": "sam@example.com",
                  "password": "secure-employee-password",
                  "departmentId": %d
                }
                """.formatted(departmentId);

        MvcResult registration = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode response = objectMapper.readTree(registration.getResponse().getContentAsString());
        assertThat(response.path("roles").get(0).asText()).isEqualTo("EMPLOYEE");
        String token = response.path("accessToken").asText();

        mockMvc.perform(get("/api/employees").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/employees"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginIssuesTokenAndRejectsBadCredentials() throws Exception {
        String validLogin = """
                {"email":"admin@example.com","password":"secure-admin-password"}
                """;
        MvcResult login = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validLogin))
                .andExpect(status().isOk())
                .andReturn();
        String token = objectMapper.readTree(login.getResponse().getContentAsString())
                .path("accessToken").asText();
        assertThat(token).isNotBlank();

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@example.com","password":"incorrect-password"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminTokenCanCreateDepartment() throws Exception {
        MvcResult login = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@example.com","password":"secure-admin-password"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        String token = objectMapper.readTree(login.getResponse().getContentAsString())
                .path("accessToken").asText();

        mockMvc.perform(post("/api/departments")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Product"}
                                """))
                .andExpect(status().isCreated());
    }
}
