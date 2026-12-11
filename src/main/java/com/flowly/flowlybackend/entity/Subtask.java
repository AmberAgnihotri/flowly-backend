
package com.flowly.flowlybackend.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "subtasks")
public class Subtask {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "task_id", nullable = false)
    private Task task;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(name = "is_completed", nullable = false)
    private boolean isCompleted = false;

    @Column(name = "step_order", nullable = false)
    private Integer stepOrder;

    protected Subtask() {
    }

    public Subtask(Task task, String title, Integer stepOrder) {
        this.task = task;
        this.title = title;
        this.stepOrder = stepOrder;
    }

    public Long getId() {
        return id;
    }

    public Task getTask() {
        return task;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public boolean isCompleted() {
        return isCompleted;
    }

    public void setCompleted(boolean completed) {
        isCompleted = completed;
    }

    public Integer getStepOrder() {
        return stepOrder;
    }

    public void setStepOrder(Integer stepOrder) {
        this.stepOrder = stepOrder;
    }
}
