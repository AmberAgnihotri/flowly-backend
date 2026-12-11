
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
class FlowlySubtaskIntegrationTest {

    @Container
    static final PostgreSQLContainer postgres =
            new PostgreSQLContainer("postgres:17")
                    .withDatabaseName("flowly_subtask_test")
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
        return "subtask-test-" + UUID.randomUUID();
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

        String response = mockMvc.perform(post("/api/project-boards")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "%s"
                                }
                                """.formatted(name)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return extractId(response);
    }

    private long createTask(
            MockHttpSession session,
            long projectBoardId,
            String title) throws Exception {

        String response = mockMvc.perform(
                        post("/api/project-boards/{projectBoardId}/tasks",
                                projectBoardId)
                                .session(session)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "title": "%s",
                                            "description": "Test description"
                                        }
                                        """.formatted(title)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return extractId(response);
    }

    private long createSubtask(
            MockHttpSession session,
            long projectBoardId,
            long taskId,
            String title,
            int stepOrder) throws Exception {

        String response = mockMvc.perform(post(
                        "/api/project-boards/{projectBoardId}/tasks/{taskId}/subtasks",
                        projectBoardId, taskId)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "title": "%s",
                                    "stepOrder": %d
                                }
                                """.formatted(title, stepOrder)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return extractId(response);
    }

    private long extractId(String response) {
        int idKeyIndex = response.indexOf("\"id\"");

        if (idKeyIndex == -1) {
            throw new IllegalStateException(
                    "ID was not found in the response: " + response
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

    // FR-05: Subtask tests

    @Test
    void createSubtaskSuccessfully() throws Exception {
        MockHttpSession session = registerAndLogin(uniqueUsername());
        long boardId = createProjectBoard(session, "Subtask Project");
        long taskId = createTask(session, boardId, "My Task");

        mockMvc.perform(post(
                        "/api/project-boards/{projectBoardId}/tasks/{taskId}/subtasks",
                        boardId, taskId)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "title": "Design homepage",
                                    "stepOrder": 1
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.taskId").value(taskId))
                .andExpect(jsonPath("$.title").value("Design homepage"))
                .andExpect(jsonPath("$.isCompleted").value(false))
                .andExpect(jsonPath("$.stepOrder").value(1));
    }

    @Test
    void getSubtasksSuccessfullyInStepOrder() throws Exception {
        MockHttpSession session = registerAndLogin(uniqueUsername());
        long boardId = createProjectBoard(session, "Subtask Project");
        long taskId = createTask(session, boardId, "My Task");

        createSubtask(session, boardId, taskId, "Second step", 2);
        createSubtask(session, boardId, taskId, "First step", 1);

        mockMvc.perform(get(
                        "/api/project-boards/{projectBoardId}/tasks/{taskId}/subtasks",
                        boardId, taskId)
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].title").value("First step"))
                .andExpect(jsonPath("$[1].title").value("Second step"));
    }

    @Test
    void updateSubtaskSuccessfully() throws Exception {
        MockHttpSession session = registerAndLogin(uniqueUsername());
        long boardId = createProjectBoard(session, "Subtask Project");
        long taskId = createTask(session, boardId, "My Task");

        long subtaskId = createSubtask(
                session, boardId, taskId, "Original title", 1);

        mockMvc.perform(put(
                        "/api/project-boards/{projectBoardId}/tasks/{taskId}/subtasks/{subtaskId}",
                        boardId, taskId, subtaskId)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "title": "Updated title",
                                    "isCompleted": true,
                                    "stepOrder": 2
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated title"))
                .andExpect(jsonPath("$.isCompleted").value(true))
                .andExpect(jsonPath("$.stepOrder").value(2));
    }

    @Test
    void deleteSubtaskSuccessfully() throws Exception {
        MockHttpSession session = registerAndLogin(uniqueUsername());
        long boardId = createProjectBoard(session, "Subtask Project");
        long taskId = createTask(session, boardId, "My Task");

        long subtaskId = createSubtask(
                session, boardId, taskId, "Task step", 1);

        mockMvc.perform(delete(
                        "/api/project-boards/{projectBoardId}/tasks/{taskId}/subtasks/{subtaskId}",
                        boardId, taskId, subtaskId)
                        .session(session))
                .andExpect(status().isNoContent());

        mockMvc.perform(get(
                        "/api/project-boards/{projectBoardId}/tasks/{taskId}/subtasks",
                        boardId, taskId)
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void createSubtaskWithBlankTitleReturnsBadRequest() throws Exception {
        MockHttpSession session = registerAndLogin(uniqueUsername());
        long boardId = createProjectBoard(session, "Subtask Project");
        long taskId = createTask(session, boardId, "My Task");

        mockMvc.perform(post(
                        "/api/project-boards/{projectBoardId}/tasks/{taskId}/subtasks",
                        boardId, taskId)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "title": "   ",
                                    "stepOrder": 1
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createSubtaskWithTitleLongerThan100CharactersReturnsBadRequest()
            throws Exception {
        MockHttpSession session = registerAndLogin(uniqueUsername());
        long boardId = createProjectBoard(session, "Subtask Project");
        long taskId = createTask(session, boardId, "My Task");

        String longTitle = "A".repeat(101);

        mockMvc.perform(post(
                        "/api/project-boards/{projectBoardId}/tasks/{taskId}/subtasks",
                        boardId, taskId)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "title": "%s",
                                    "stepOrder": 1
                                }
                                """.formatted(longTitle)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createSubtaskWithoutStepOrderReturnsBadRequest() throws Exception {
        MockHttpSession session = registerAndLogin(uniqueUsername());
        long boardId = createProjectBoard(session, "Subtask Project");
        long taskId = createTask(session, boardId, "My Task");

        mockMvc.perform(post(
                        "/api/project-boards/{projectBoardId}/tasks/{taskId}/subtasks",
                        boardId, taskId)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "title": "Task step"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateSubtaskWithoutCompletionStatusReturnsBadRequest()
            throws Exception {
        MockHttpSession session = registerAndLogin(uniqueUsername());
        long boardId = createProjectBoard(session, "Subtask Project");
        long taskId = createTask(session, boardId, "My Task");
        long subtaskId = createSubtask(
                session, boardId, taskId, "Task step", 1);

        mockMvc.perform(put(
                        "/api/project-boards/{projectBoardId}/tasks/{taskId}/subtasks/{subtaskId}",
                        boardId, taskId, subtaskId)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "title": "Task step",
                                    "stepOrder": 1
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void userCannotAccessAnotherUsersSubtasks() throws Exception {
        MockHttpSession ownerSession = registerAndLogin(uniqueUsername());
        MockHttpSession otherSession = registerAndLogin(uniqueUsername());

        long boardId = createProjectBoard(ownerSession, "Private Project");
        long taskId = createTask(ownerSession, boardId, "Private Task");

        createSubtask(ownerSession, boardId, taskId, "Private step", 1);

        mockMvc.perform(get(
                        "/api/project-boards/{projectBoardId}/tasks/{taskId}/subtasks",
                        boardId, taskId)
                        .session(otherSession))
                .andExpect(status().isNotFound());
    }

    @Test
    void userCannotUpdateSubtaskUsingAnotherTaskId() throws Exception {
        MockHttpSession session = registerAndLogin(uniqueUsername());
        long boardId = createProjectBoard(session, "Subtask Project");

        long firstTaskId = createTask(session, boardId, "First Task");
        long secondTaskId = createTask(session, boardId, "Second Task");

        long subtaskId = createSubtask(
                session, boardId, firstTaskId, "Original step", 1);

        mockMvc.perform(put(
                        "/api/project-boards/{projectBoardId}/tasks/{taskId}/subtasks/{subtaskId}",
                        boardId, secondTaskId, subtaskId)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "title": "Changed step",
                                    "isCompleted": true,
                                    "stepOrder": 1
                                }
                                """))
                .andExpect(status().isNotFound());
    }

    @Test
    void getSubtasksWithoutSessionReturnsUnauthorized() throws Exception {
        mockMvc.perform(get(
                        "/api/project-boards/{projectBoardId}/tasks/{taskId}/subtasks",
                        1L, 1L))
                .andExpect(status().isUnauthorized());
    }

    // FR-06: Progress tests

    @Test
    void taskWithoutSubtasksHasZeroProgress() throws Exception {
        MockHttpSession session = registerAndLogin(uniqueUsername());
        long boardId = createProjectBoard(session, "Progress Project");
        createTask(session, boardId, "Task without subtasks");

        mockMvc.perform(get(
                        "/api/project-boards/{projectBoardId}/tasks",
                        boardId)
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].completedSubtasks").value(0))
                .andExpect(jsonPath("$[0].totalSubtasks").value(0))
                .andExpect(jsonPath("$[0].progressPercentage").value(0));
    }

    @Test
    void taskProgressUpdatesWhenSubtasksAreCompleted() throws Exception {
        MockHttpSession session = registerAndLogin(uniqueUsername());
        long boardId = createProjectBoard(session, "Progress Project");
        long taskId = createTask(session, boardId, "Progress Task");

        long firstSubtaskId = createSubtask(
                session, boardId, taskId, "First step", 1);

        long secondSubtaskId = createSubtask(
                session, boardId, taskId, "Second step", 2);

        // Initially, neither subtask is completed.
        mockMvc.perform(get(
                        "/api/project-boards/{projectBoardId}/tasks",
                        boardId)
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].completedSubtasks").value(0))
                .andExpect(jsonPath("$[0].totalSubtasks").value(2))
                .andExpect(jsonPath("$[0].progressPercentage").value(0));

        // Complete the first subtask.
        mockMvc.perform(put(
                        "/api/project-boards/{projectBoardId}/tasks/{taskId}/subtasks/{subtaskId}",
                        boardId, taskId, firstSubtaskId)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "title": "First step",
                                    "isCompleted": true,
                                    "stepOrder": 1
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get(
                        "/api/project-boards/{projectBoardId}/tasks",
                        boardId)
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].completedSubtasks").value(1))
                .andExpect(jsonPath("$[0].totalSubtasks").value(2))
                .andExpect(jsonPath("$[0].progressPercentage").value(50));

        // Complete the second subtask.
        mockMvc.perform(put(
                        "/api/project-boards/{projectBoardId}/tasks/{taskId}/subtasks/{subtaskId}",
                        boardId, taskId, secondSubtaskId)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "title": "Second step",
                                    "isCompleted": true,
                                    "stepOrder": 2
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get(
                        "/api/project-boards/{projectBoardId}/tasks",
                        boardId)
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].completedSubtasks").value(2))
                .andExpect(jsonPath("$[0].totalSubtasks").value(2))
                .andExpect(jsonPath("$[0].progressPercentage").value(100));
    }

    @Test
    void taskProgressUpdatesWhenCompletedSubtaskIsDeleted() throws Exception {
        MockHttpSession session = registerAndLogin(uniqueUsername());
        long boardId = createProjectBoard(session, "Progress Project");
        long taskId = createTask(session, boardId, "Progress Task");

        long firstSubtaskId = createSubtask(
                session, boardId, taskId, "First step", 1);

        createSubtask(session, boardId, taskId, "Second step", 2);

        mockMvc.perform(put(
                        "/api/project-boards/{projectBoardId}/tasks/{taskId}/subtasks/{subtaskId}",
                        boardId, taskId, firstSubtaskId)
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "title": "First step",
                                    "isCompleted": true,
                                    "stepOrder": 1
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(delete(
                        "/api/project-boards/{projectBoardId}/tasks/{taskId}/subtasks/{subtaskId}",
                        boardId, taskId, firstSubtaskId)
                        .session(session))
                .andExpect(status().isNoContent());

        mockMvc.perform(get(
                        "/api/project-boards/{projectBoardId}/tasks",
                        boardId)
                        .session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].completedSubtasks").value(0))
                .andExpect(jsonPath("$[0].totalSubtasks").value(1))
                .andExpect(jsonPath("$[0].progressPercentage").value(0));
    }
}
