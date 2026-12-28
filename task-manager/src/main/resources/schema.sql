CREATE TABLE IF NOT EXISTS data_source (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    type VARCHAR(20) NOT NULL,
    location VARCHAR(2048) NOT NULL,
    created_at DATETIME(6) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS collection_task (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    data_source_id BIGINT NOT NULL,
    name VARCHAR(100) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    FOREIGN KEY (data_source_id) REFERENCES data_source(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS task_run (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    task_id BIGINT NOT NULL,
    trigger_type VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL,
    started_at DATETIME(6) NOT NULL,
    finished_at DATETIME(6),
    row_count INT NOT NULL DEFAULT 0,
    elapsed_millis BIGINT,
    result_path VARCHAR(2048),
    error_code VARCHAR(50),
    error_message VARCHAR(2000),
    FOREIGN KEY (task_id) REFERENCES collection_task(id),
    INDEX idx_task_run_task_id (task_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS run_log (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    run_id BIGINT NOT NULL,
    logged_at DATETIME(6) NOT NULL,
    level VARCHAR(20) NOT NULL,
    message TEXT NOT NULL,
    FOREIGN KEY (run_id) REFERENCES task_run(id),
    INDEX idx_run_log_run_id (run_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
