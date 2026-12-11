
package com.flowly.flowlybackend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateSubtaskRequest(

        @NotBlank(message = "Subtask title cannot be empty.")
        @Size(max = 100, message = "Subtask title cannot exceed 100 characters.")
        String title,

        @NotNull(message = "Completion status cannot be empty.")
        Boolean isCompleted,

        @NotNull(message = "Step order cannot be empty.")
        Integer stepOrder

) {
}
