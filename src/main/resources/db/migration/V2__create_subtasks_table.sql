CREATE TABLE subtasks (
                          id BIGSERIAL PRIMARY KEY,
                          task_id BIGINT NOT NULL REFERENCES tasks (id) ON DELETE CASCADE,
                          title VARCHAR(100) NOT NULL,
                          is_completed BOOLEAN NOT NULL DEFAULT FALSE,
                          step_order INTEGER NOT NULL
);

CREATE INDEX idx_subtasks_task ON subtasks (task_id);