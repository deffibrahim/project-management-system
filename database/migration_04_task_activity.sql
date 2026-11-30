-- Review 2: task history. Safe to re-run; existing tasks start with empty history.
USE pms_db;

CREATE TABLE IF NOT EXISTS task_activity (
    activity_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    task_id INT NOT NULL,
    actor_id INT NULL,
    actor_name VARCHAR(100) NOT NULL,
    action VARCHAR(40) NOT NULL,
    detail VARCHAR(1000) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_activity_task (task_id, activity_id),
    CONSTRAINT fk_activity_task FOREIGN KEY (task_id) REFERENCES tasks(task_id) ON DELETE CASCADE,
    CONSTRAINT fk_activity_actor FOREIGN KEY (actor_id) REFERENCES users(user_id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
