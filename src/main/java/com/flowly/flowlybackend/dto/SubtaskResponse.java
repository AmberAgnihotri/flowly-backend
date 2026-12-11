
package com.flowly.flowlybackend.dto;

public record SubtaskResponse(
        Long id,
        Long taskId,
        String title,
        boolean isCompleted,
        Integer stepOrder
) {
}
