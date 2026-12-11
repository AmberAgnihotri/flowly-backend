
package com.flowly.flowlybackend.repository;

import com.flowly.flowlybackend.entity.Subtask;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SubtaskRepository extends JpaRepository<Subtask, Long> {

    List<Subtask> findByTaskIdOrderByStepOrderAsc(Long taskId);
}
