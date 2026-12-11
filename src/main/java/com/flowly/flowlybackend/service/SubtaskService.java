
package com.flowly.flowlybackend.service;

import com.flowly.flowlybackend.dto.CreateSubtaskRequest;
import com.flowly.flowlybackend.dto.SubtaskResponse;
import com.flowly.flowlybackend.dto.UpdateSubtaskRequest;
import com.flowly.flowlybackend.entity.ProjectBoard;
import com.flowly.flowlybackend.entity.Subtask;
import com.flowly.flowlybackend.entity.Task;
import com.flowly.flowlybackend.repository.ProjectBoardRepository;
import com.flowly.flowlybackend.repository.SubtaskRepository;
import com.flowly.flowlybackend.repository.TaskRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class SubtaskService {

    private final SubtaskRepository subtaskRepository;
    private final TaskRepository taskRepository;
    private final ProjectBoardRepository projectBoardRepository;

    public SubtaskService(
            SubtaskRepository subtaskRepository,
            TaskRepository taskRepository,
            ProjectBoardRepository projectBoardRepository) {
        this.subtaskRepository = subtaskRepository;
        this.taskRepository = taskRepository;
        this.projectBoardRepository = projectBoardRepository;
    }

    @Transactional
    public SubtaskResponse createSubtask(
            Long projectBoardId,
            Long taskId,
            String username,
            CreateSubtaskRequest request) {

        Task task = findOwnedTask(projectBoardId, taskId, username);

        Subtask subtask = new Subtask(
                task,
                request.title().trim(),
                request.stepOrder()
        );

        return toResponse(subtaskRepository.save(subtask));
    }

    @Transactional(readOnly = true)
    public List<SubtaskResponse> getSubtasks(
            Long projectBoardId,
            Long taskId,
            String username) {

        findOwnedTask(projectBoardId, taskId, username);

        return subtaskRepository
                .findByTaskIdOrderByStepOrderAsc(taskId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public SubtaskResponse updateSubtask(
            Long projectBoardId,
            Long taskId,
            Long subtaskId,
            String username,
            UpdateSubtaskRequest request) {

        findOwnedTask(projectBoardId, taskId, username);

        Subtask subtask = findSubtask(taskId, subtaskId);

        subtask.setTitle(request.title().trim());
        subtask.setCompleted(request.isCompleted());
        subtask.setStepOrder(request.stepOrder());

        return toResponse(subtaskRepository.save(subtask));
    }

    @Transactional
    public void deleteSubtask(
            Long projectBoardId,
            Long taskId,
            Long subtaskId,
            String username) {

        findOwnedTask(projectBoardId, taskId, username);

        Subtask subtask = findSubtask(taskId, subtaskId);

        subtaskRepository.delete(subtask);
    }

    private Task findOwnedTask(
            Long projectBoardId,
            Long taskId,
            String username) {

        ProjectBoard projectBoard = projectBoardRepository
                .findById(projectBoardId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Project board not found."
                ));

        if (!projectBoard.getOwner().getUsername().equals(username)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Project board not found."
            );
        }

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Task not found."
                ));

        if (!task.getProjectBoard().getId().equals(projectBoardId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Task not found."
            );
        }

        return task;
    }

    private Subtask findSubtask(Long taskId, Long subtaskId) {

        Subtask subtask = subtaskRepository.findById(subtaskId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Subtask not found."
                ));

        if (!subtask.getTask().getId().equals(taskId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Subtask not found."
            );
        }

        return subtask;
    }

    private SubtaskResponse toResponse(Subtask subtask) {
        return new SubtaskResponse(
                subtask.getId(),
                subtask.getTask().getId(),
                subtask.getTitle(),
                subtask.isCompleted(),
                subtask.getStepOrder()
        );
    }
}
