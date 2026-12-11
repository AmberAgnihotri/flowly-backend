
package com.flowly.flowlybackend;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
class FlowlyIntegrationTest {

    @Container
    static final PostgreSQLContainer postgres =
            new PostgreSQLContainer("postgres:17")
                    .withDatabaseName("flowly_test")
                    .withUsername("flowly_test")
                    .withPassword("flowly_test");

    @Autowired
    private MockMvc mockMvc;

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    private String uniqueUsername() {
        return "test-" + UUID.randomUUID();
    }

    private MockHttpSession registerAndLogin(String username) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "username": "%s",
                                    "password": "TestPassword123!"
                                }
                                """.formatted(username)))
                .andExpect(status().isCreated());

        var loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "username": "%s",
                                    "password": "TestPassword123!"
                                }
                                """.formatted(username)))
                .andExpect(status().isNoContent())
                .andReturn();

        MockHttpSession session =
                (MockHttpSession) loginResult.getRequest().getSession(false);

        assertNotNull(session);
        return session;
    }

    private long createProjectBoard(
            MockHttpSession session,
            String name) throws Exception {

        String escapedName = name.replace("\\", "\\\\")
                .replace("\"", "\\\"");

        String response = mockMvc.perform(post("/api/project-boards")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "%s"
                                }
                                """.formatted(escapedName)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        int idKeyIndex = response.indexOf("\"id\"");

        if (idKeyIndex == -1) {
            throw new IllegalStateException(
                    "Project board ID was not found in the response: " + response
            );
        }

        int colonIndex = response.indexOf(':', idKeyIndex);
        int valueStart = colonIndex + 1;

        while (valueStart < response.length()
                && Character.isWhitespace(response.charAt(valueStart))) {
            valueStart++;
        }

        int valueEnd = valueStart;

        while (valueEnd < response.length()
                && Character.isDigit(response.charAt(valueEnd))) {
            valueEnd++;
        }

        return Long.parseLong(response.substring(valueStart, valueEnd));
    }

    // FR-03 helper: Create a task and return its ID

    private long createTask(
            MockHttpSession session,
            long projectBoardId,
            String title,
            String description) throws Exception {

        String escapedTitle = title.replace("\\", "\\\\")
                .replace("\"", "\\\"");

        String escapedDescription = description.replace("\\", "\\\\")
                .replace("\"", "\\\"");

        String response = mockMvc.perform(
                        post("/api/project-boards/{projectBoardId}/tasks",
                                projectBoardId)
                                .session(session)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "title": "%s",
                                            "description": "%s"
                                        }
                                        """.formatted(
                                        escapedTitle,
                                        escapedDescription
                                )))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        int idKeyIndex = response.indexOf("\"id\"");

        if (idKeyIndex == -1) {
            throw new IllegalStateException(
                    "Task ID was not found in the response: " + response
            );
        }

        int colonIndex = response.indexOf(':', idKeyIndex);
        int valueStart = colonIndex + 1;

        while (valueStart < response.length()
                && Character.isWhitespace(response.charAt(valueStart))) {
            valueStart++;
        }

        int valueEnd = valueStart;

        while (valueEnd < response.length()
                && Character.isDigit(response.charAt(valueEnd))) {
            valueEnd++;
        }

        return Long.parseLong(response.substring(valueStart, valueEnd));
    }

    // FR-01: Authentication tests

    @Test
    void applicationStartsWithTestDatabase() {
        assertTrue(postgres.isRunning());
    }

    @Test
    void registerUserSuccessfully() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "username": "test-register",
                                    "password": "TestPassword123!"
                                }
                                """))
                .andExpect(status().isCreated());
    }

    @Test
    void registerExistingUsernameReturnsConflict() throws Exception {
        String username = uniqueUsername();

        String request = """
                {
                    "username": "%s",
                    "password": "TestPassword123!"
                }
                """.formatted(username);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isConflict());
    }

    @Test
    void registerWithBlankUsernameReturnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "username": "",
                                    "password": "TestPassword123!"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void registerWithShortPasswordReturnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "username": "test-short-password",
                                    "password": "short"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void loginWithInvalidPasswordReturnsUnauthorized() throws Exception {
        String username = uniqueUsername();

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "username": "%s",
                                    "password": "TestPassword123!"
                                }
                                """.formatted(username)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "username": "%s",
                                    "password": "WrongPassword123!"
                                }
                                """.formatted(username)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginCreatesSessionAndAllowsAccessToCurrentUser() throws Exception {
        String username = uniqueUsername();

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "username": "%s",
                                    "password": "TestPassword123!"
                                }
                                """.formatted(username)))
                .andExpect(status().isCreated());

        var loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "username": "%s",
                                    "password": "TestPassword123!"
                                }
                                """.formatted(username)))
                .andExpect(status().isNoContent())
                .andReturn();

        MockHttpSession session =
                (MockHttpSession) loginResult.getRequest().getSession(false);

        assertNotNull(session);

        mockMvc.perform(get("/api/auth/me")
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(username));

        mockMvc.perform(post("/api/auth/logout")
                        .session(session))
                .andExpect(status().isNoContent());
    }

    @Test
    void currentUserWithoutSessionReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
    }

    // FR-02: Project board tests

    @Test
    void createProjectBoardSuccessfully() throws Exception {
        MockHttpSession session = registerAndLogin(uniqueUsername());

        mockMvc.perform(post("/api/project-boards")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "My Project"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("My Project"));
    }

    @Test
    void getOwnProjectBoardsSuccessfully() throws Exception {
        MockHttpSession session = registerAndLogin(uniqueUsername());

        createProjectBoard(session, "My First Project");

        mockMvc.perform(get("/api/project-boards")
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("My First Project"));
    }

    @Test
    void updateOwnProjectBoardSuccessfully() throws Exception {
        MockHttpSession session = registerAndLogin(uniqueUsername());
        long projectBoardId = createProjectBoard(session, "Old Name");

        mockMvc.perform(put("/api/project-boards/{id}", projectBoardId)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "Updated Name"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated Name"));
    }

    @Test
    void deleteOwnProjectBoardSuccessfully() throws Exception {
        MockHttpSession session = registerAndLogin(uniqueUsername());
        long projectBoardId = createProjectBoard(session, "Project To Delete");

        mockMvc.perform(delete("/api/project-boards/{id}", projectBoardId)
                        .session(session))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/project-boards")
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void createProjectBoardWithBlankNameReturnsBadRequest() throws Exception {
        MockHttpSession session = registerAndLogin(uniqueUsername());

        mockMvc.perform(post("/api/project-boards")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "   "
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createProjectBoardWithNameLongerThan100CharactersReturnsBadRequest()
            throws Exception {
        MockHttpSession session = registerAndLogin(uniqueUsername());
        String longName = "A".repeat(101);

        mockMvc.perform(post("/api/project-boards")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "%s"
                                }
                                """.formatted(longName)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateProjectBoardWithBlankNameReturnsBadRequest() throws Exception {
        MockHttpSession session = registerAndLogin(uniqueUsername());
        long projectBoardId = createProjectBoard(session, "Original Name");

        mockMvc.perform(put("/api/project-boards/{id}", projectBoardId)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": ""
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateProjectBoardWithNameLongerThan100CharactersReturnsBadRequest()
            throws Exception {
        MockHttpSession session = registerAndLogin(uniqueUsername());
        long projectBoardId = createProjectBoard(session, "Original Name");
        String longName = "A".repeat(101);

        mockMvc.perform(put("/api/project-boards/{id}", projectBoardId)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "%s"
                                }
                                """.formatted(longName)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateNonExistingProjectBoardReturnsNotFound() throws Exception {
        MockHttpSession session = registerAndLogin(uniqueUsername());

        mockMvc.perform(put("/api/project-boards/{id}", 999999L)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "Updated Name"
                                }
                                """))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteNonExistingProjectBoardReturnsNotFound() throws Exception {
        MockHttpSession session = registerAndLogin(uniqueUsername());

        mockMvc.perform(delete("/api/project-boards/{id}", 999999L)
                        .session(session))
                .andExpect(status().isNotFound());
    }

    @Test
    void userCannotUpdateAnotherUsersProjectBoard() throws Exception {
        MockHttpSession ownerSession = registerAndLogin(uniqueUsername());
        MockHttpSession otherSession = registerAndLogin(uniqueUsername());

        long projectBoardId =
                createProjectBoard(ownerSession, "Private Project");

        mockMvc.perform(put("/api/project-boards/{id}", projectBoardId)
                        .session(otherSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "Changed By Another User"
                                }
                                """))
                .andExpect(status().isNotFound());
    }

    @Test
    void userCannotDeleteAnotherUsersProjectBoard() throws Exception {
        MockHttpSession ownerSession = registerAndLogin(uniqueUsername());
        MockHttpSession otherSession = registerAndLogin(uniqueUsername());

        long projectBoardId =
                createProjectBoard(ownerSession, "Private Project");

        mockMvc.perform(delete("/api/project-boards/{id}", projectBoardId)
                        .session(otherSession))
                .andExpect(status().isNotFound());
    }

    @Test
    void getProjectBoardsWithoutSessionReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/project-boards"))
                .andExpect(status().isUnauthorized());
    }

    // FR-03: Task tests

    @Test
    void createTaskSuccessfully() throws Exception {
        MockHttpSession session = registerAndLogin(uniqueUsername());
        long projectBoardId = createProjectBoard(session, "Task Project");

        mockMvc.perform(post(
                        "/api/project-boards/{projectBoardId}/tasks",
                        projectBoardId)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "title": "My First Task",
                                    "description": "Task description"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.projectBoardId").value(projectBoardId))
                .andExpect(jsonPath("$.title").value("My First Task"))
                .andExpect(jsonPath("$.description").value("Task description"))
                .andExpect(jsonPath("$.status").value("BACKLOG"));
    }

    @Test
    void getOwnTasksSuccessfully() throws Exception {
        MockHttpSession session = registerAndLogin(uniqueUsername());
        long projectBoardId = createProjectBoard(session, "Task Project");

        createTask(session, projectBoardId, "My Task", "Description");

        mockMvc.perform(get(
                        "/api/project-boards/{projectBoardId}/tasks",
                        projectBoardId)
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("My Task"))
                .andExpect(jsonPath("$[0].status").value("BACKLOG"));
    }

    @Test
    void createTaskWithBlankTitleReturnsBadRequest() throws Exception {
        MockHttpSession session = registerAndLogin(uniqueUsername());
        long projectBoardId = createProjectBoard(session, "Task Project");

        mockMvc.perform(post(
                        "/api/project-boards/{projectBoardId}/tasks",
                        projectBoardId)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "title": "   ",
                                    "description": "Description"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createTaskWithTitleLongerThan100CharactersReturnsBadRequest()
            throws Exception {
        MockHttpSession session = registerAndLogin(uniqueUsername());
        long projectBoardId = createProjectBoard(session, "Task Project");
        String longTitle = "A".repeat(101);

        mockMvc.perform(post(
                        "/api/project-boards/{projectBoardId}/tasks",
                        projectBoardId)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "title": "%s",
                                    "description": "Description"
                                }
                                """.formatted(longTitle)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createTaskWithDescriptionLongerThan300CharactersReturnsBadRequest()
            throws Exception {
        MockHttpSession session = registerAndLogin(uniqueUsername());
        long projectBoardId = createProjectBoard(session, "Task Project");
        String longDescription = "A".repeat(301);

        mockMvc.perform(post(
                        "/api/project-boards/{projectBoardId}/tasks",
                        projectBoardId)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "title": "My Task",
                                    "description": "%s"
                                }
                                """.formatted(longDescription)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createTaskWithMaximumAllowedLengthsSuccessfully() throws Exception {
        MockHttpSession session = registerAndLogin(uniqueUsername());
        long projectBoardId = createProjectBoard(session, "Task Project");
        String title = "A".repeat(100);
        String description = "B".repeat(300);

        mockMvc.perform(post(
                        "/api/project-boards/{projectBoardId}/tasks",
                        projectBoardId)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "title": "%s",
                                    "description": "%s"
                                }
                                """.formatted(title, description)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value(title))
                .andExpect(jsonPath("$.description").value(description));
    }

    @Test
    void updateOwnTaskSuccessfully() throws Exception {
        MockHttpSession session = registerAndLogin(uniqueUsername());
        long projectBoardId = createProjectBoard(session, "Task Project");
        long taskId = createTask(
                session, projectBoardId, "Old Task", "Old description");

        mockMvc.perform(put(
                        "/api/project-boards/{projectBoardId}/tasks/{taskId}",
                        projectBoardId, taskId)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "title": "Updated Task",
                                    "description": "Updated description",
                                    "status": "IN_PROGRESS"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated Task"))
                .andExpect(jsonPath("$.description").value("Updated description"))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
    }

    @Test
    void updateTaskWithEveryValidStatusSuccessfully() throws Exception {
        MockHttpSession session = registerAndLogin(uniqueUsername());
        long projectBoardId = createProjectBoard(session, "Task Project");
        long taskId = createTask(session, projectBoardId, "My Task", "Description");

        String[] statuses = {
                "BACKLOG",
                "DUE_TODAY",
                "IN_PROGRESS",
                "COMPLETED"
        };

        for (String taskStatus : statuses) {
            mockMvc.perform(put(
                            "/api/project-boards/{projectBoardId}/tasks/{taskId}",
                            projectBoardId, taskId)
                            .session(session)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                        "title": "My Task",
                                        "description": "Description",
                                        "status": "%s"
                                    }
                                    """.formatted(taskStatus)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value(taskStatus));
        }
    }

    @Test
    void updateTaskWithoutStatusReturnsBadRequest() throws Exception {
        MockHttpSession session = registerAndLogin(uniqueUsername());
        long projectBoardId = createProjectBoard(session, "Task Project");
        long taskId = createTask(session, projectBoardId, "My Task", "Description");

        mockMvc.perform(put(
                        "/api/project-boards/{projectBoardId}/tasks/{taskId}",
                        projectBoardId, taskId)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "title": "Updated Task",
                                    "description": "Description"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateNonExistingTaskReturnsNotFound() throws Exception {
        MockHttpSession session = registerAndLogin(uniqueUsername());
        long projectBoardId = createProjectBoard(session, "Task Project");

        mockMvc.perform(put(
                        "/api/project-boards/{projectBoardId}/tasks/{taskId}",
                        projectBoardId, 999999L)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "title": "Updated Task",
                                    "description": "Description",
                                    "status": "BACKLOG"
                                }
                                """))
                .andExpect(status().isNotFound());
    }

    @Test
    void userCannotUpdateTaskFromAnotherProjectBoard() throws Exception {
        MockHttpSession session = registerAndLogin(uniqueUsername());

        long firstBoardId = createProjectBoard(session, "First Project");
        long secondBoardId = createProjectBoard(session, "Second Project");

        long taskId = createTask(
                session, firstBoardId, "Original Task", "Original description");

        mockMvc.perform(put(
                        "/api/project-boards/{projectBoardId}/tasks/{taskId}",
                        secondBoardId, taskId)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "title": "Updated Task",
                                    "description": "Updated description",
                                    "status": "COMPLETED"
                                }
                                """))
                .andExpect(status().isNotFound());

        mockMvc.perform(get(
                        "/api/project-boards/{projectBoardId}/tasks",
                        firstBoardId)
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Original Task"))
                .andExpect(jsonPath("$[0].status").value("BACKLOG"));
    }

    @Test
    void deleteOwnTaskSuccessfully() throws Exception {
        MockHttpSession session = registerAndLogin(uniqueUsername());
        long projectBoardId = createProjectBoard(session, "Task Project");
        long taskId = createTask(
                session, projectBoardId, "Task To Delete", "Description");

        mockMvc.perform(delete(
                        "/api/project-boards/{projectBoardId}/tasks/{taskId}",
                        projectBoardId, taskId)
                        .session(session))
                .andExpect(status().isNoContent());

        mockMvc.perform(get(
                        "/api/project-boards/{projectBoardId}/tasks",
                        projectBoardId)
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void deleteNonExistingTaskReturnsNotFound() throws Exception {
        MockHttpSession session = registerAndLogin(uniqueUsername());
        long projectBoardId = createProjectBoard(session, "Task Project");

        mockMvc.perform(delete(
                        "/api/project-boards/{projectBoardId}/tasks/{taskId}",
                        projectBoardId, 999999L)
                        .session(session))
                .andExpect(status().isNotFound());
    }

    @Test
    void userCannotAccessAnotherUsersTasks() throws Exception {
        MockHttpSession ownerSession = registerAndLogin(uniqueUsername());
        MockHttpSession otherSession = registerAndLogin(uniqueUsername());

        long projectBoardId = createProjectBoard(ownerSession, "Private Project");

        mockMvc.perform(get(
                        "/api/project-boards/{projectBoardId}/tasks",
                        projectBoardId)
                        .session(otherSession))
                .andExpect(status().isNotFound());
    }

    @Test
    void getTasksWithoutSessionReturnsUnauthorized() throws Exception {
        mockMvc.perform(get(
                        "/api/project-boards/{projectBoardId}/tasks",
                        1L))
                .andExpect(status().isUnauthorized());
    }
}
