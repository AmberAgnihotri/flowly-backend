
package com.flowly.flowlybackend.controller;

import com.flowly.flowlybackend.dto.CreateSubtaskRequest;
import com.flowly.flowlybackend.dto.SubtaskResponse;
import com.flowly.flowlybackend.dto.UpdateSubtaskRequest;
import com.flowly.flowlybackend.service.SubtaskService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/project-boards/{projectBoardId}/tasks/{taskId}/subtasks")
public class SubtaskController {

    private final SubtaskService subtaskService;

    public SubtaskController(SubtaskService subtaskService) {
        this.subtaskService = subtaskService;
    }

    @GetMapping
    public List<SubtaskResponse> getSubtasks(
            @PathVariable Long projectBoardId,
            @PathVariable Long taskId,
            Authentication authentication) {

        return subtaskService.getSubtasks(
                projectBoardId,
                taskId,
                authentication.getName()
        );
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SubtaskResponse createSubtask(
            @PathVariable Long projectBoardId,
            @PathVariable Long taskId,
            @Valid @RequestBody CreateSubtaskRequest request,
            Authentication authentication) {

        return subtaskService.createSubtask(
                projectBoardId,
                taskId,
                authentication.getName(),
                request
        );
    }

    @PutMapping("/{subtaskId}")
    public SubtaskResponse updateSubtask(
            @PathVariable Long projectBoardId,
            @PathVariable Long taskId,
            @PathVariable Long subtaskId,
            @Valid @RequestBody UpdateSubtaskRequest request,
            Authentication authentication) {

        return subtaskService.updateSubtask(
                projectBoardId,
                taskId,
                subtaskId,
                authentication.getName(),
                request
        );
    }

    @DeleteMapping("/{subtaskId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteSubtask(
            @PathVariable Long projectBoardId,
            @PathVariable Long taskId,
            @PathVariable Long subtaskId,
            Authentication authentication) {

        subtaskService.deleteSubtask(
                projectBoardId,
                taskId,
                subtaskId,
                authentication.getName()
        );
    }
}
