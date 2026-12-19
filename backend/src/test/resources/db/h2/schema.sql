-- G01-T09 智能工单分派助手 - 数据库结构
-- H2 2.x MySQL 模式测试库结构。与 database/schema.sql 同源，仅按 H2 要求重命名了重复索引名。
-- 使用前请先创建并使用数据库（见 database/init_database.sql）。
-- 字段、索引、外键以本文件为唯一执行源；修改后同步 docs/database-design.md。

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

DROP TABLE IF EXISTS sys_notification;
DROP TABLE IF EXISTS ticket_attachment;
DROP TABLE IF EXISTS sys_user_audit_log;
DROP TABLE IF EXISTS ai_suggestion;
DROP TABLE IF EXISTS ticket_status_log;
DROP TABLE IF EXISTS ticket_record;
DROP TABLE IF EXISTS ticket;
DROP TABLE IF EXISTS engineer_assessment_log;
DROP TABLE IF EXISTS engineer;
DROP TABLE IF EXISTS ticket_category;
DROP TABLE IF EXISTS sys_user;

SET FOREIGN_KEY_CHECKS = 1;

-- 1. 用户表
CREATE TABLE sys_user (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    username VARCHAR(50) NOT NULL,
    password VARCHAR(100) NOT NULL,
    real_name VARCHAR(50) NOT NULL,
    phone VARCHAR(20) NULL,
    role_code VARCHAR(20) NOT NULL,
    dept VARCHAR(50) NULL,
    status TINYINT NOT NULL DEFAULT 1,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_username (username),
    KEY idx_role_status (role_code, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 1.1 用户注册审核留痕
CREATE TABLE sys_user_audit_log (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id BIGINT UNSIGNED NOT NULL,
    username VARCHAR(50) NOT NULL,
    operator_id BIGINT UNSIGNED NOT NULL,
    operator_name VARCHAR(50) NOT NULL,
    action VARCHAR(20) NOT NULL,
    reason VARCHAR(255) NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_user_id (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 2. 工单分类（主数据）
CREATE TABLE ticket_category (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    code VARCHAR(30) NOT NULL,
    name VARCHAR(50) NOT NULL,
    default_group VARCHAR(50) NULL,
    sla_hours INT NOT NULL DEFAULT 24,
    keywords VARCHAR(255) NOT NULL DEFAULT '',
    sort_no INT NOT NULL DEFAULT 0,
    enabled TINYINT NOT NULL DEFAULT 1,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_code (code),
    KEY idx_enabled (enabled, sort_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 3. 工程师档案（主数据）
CREATE TABLE engineer (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id BIGINT UNSIGNED NOT NULL,
    name VARCHAR(50) NOT NULL,
    group_name VARCHAR(50) NULL,
    skills VARCHAR(255) NOT NULL DEFAULT '',
    capacity INT NOT NULL DEFAULT 5,
    current_load INT NOT NULL DEFAULT 0,
    on_duty TINYINT NOT NULL DEFAULT 1,
    avg_score DECIMAL(3,2) NOT NULL DEFAULT 0.00,
    experience_years INT NOT NULL DEFAULT 0,
    skill_level VARCHAR(20) NOT NULL DEFAULT 'JUNIOR',
    evaluation VARCHAR(500) NOT NULL DEFAULT '',
    assessment_score DECIMAL(3,2) NOT NULL DEFAULT 3.00,
    assessment_time DATETIME NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_id (user_id),
    KEY idx_duty_load (on_duty, current_load),
    CONSTRAINT fk_engineer_user FOREIGN KEY (user_id) REFERENCES sys_user (id)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 3.1 工程师能力评估留痕
CREATE TABLE engineer_assessment_log (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    engineer_id BIGINT UNSIGNED NOT NULL,
    operator_id BIGINT UNSIGNED NOT NULL,
    operator_name VARCHAR(50) NOT NULL DEFAULT '',
    skill_level_before VARCHAR(20) NULL,
    skill_level_after VARCHAR(20) NULL,
    assessment_score_before DECIMAL(3,2) NULL,
    assessment_score_after DECIMAL(3,2) NULL,
    experience_years_before INT NULL,
    experience_years_after INT NULL,
    skills_before VARCHAR(255) NULL,
    skills_after VARCHAR(255) NULL,
    evaluation VARCHAR(500) NULL,
    change_summary VARCHAR(500) NOT NULL DEFAULT '',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_engineer_time (engineer_id, create_time),
    CONSTRAINT fk_assessment_engineer FOREIGN KEY (engineer_id) REFERENCES engineer (id)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 4. 工单（业务单据）
CREATE TABLE ticket (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ticket_no VARCHAR(32) NOT NULL,
    title VARCHAR(100) NOT NULL,
    description TEXT NOT NULL,
    location VARCHAR(100) NOT NULL,
    category_id BIGINT UNSIGNED NOT NULL,
    priority TINYINT NOT NULL DEFAULT 2,
    reporter_id BIGINT UNSIGNED NOT NULL,
    assignee_id BIGINT UNSIGNED NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'SUBMITTED',
    rework_count INT NOT NULL DEFAULT 0,
    score TINYINT NULL,
    request_id VARCHAR(64) NOT NULL,
    version INT NOT NULL DEFAULT 0,
    submit_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    assign_time DATETIME NULL,
    accept_time DATETIME NULL,
    finish_time DATETIME NULL,
    close_time DATETIME NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_ticket_no (ticket_no),
    UNIQUE KEY uk_request_id (request_id),
    KEY idx_status (status),
    KEY idx_reporter (reporter_id),
    KEY idx_assignee (assignee_id),
    KEY idx_create_time (create_time),
    KEY idx_submit_time (submit_time),
    KEY idx_category_status (category_id, status),
    CONSTRAINT fk_ticket_category FOREIGN KEY (category_id) REFERENCES ticket_category (id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_ticket_reporter FOREIGN KEY (reporter_id) REFERENCES sys_user (id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_ticket_assignee FOREIGN KEY (assignee_id) REFERENCES sys_user (id)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 5. 处理记录
CREATE TABLE ticket_record (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ticket_id BIGINT UNSIGNED NOT NULL,
    action VARCHAR(32) NOT NULL,
    operator_id BIGINT UNSIGNED NOT NULL,
    content VARCHAR(500) NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_record_ticket_time (ticket_id, create_time),
    CONSTRAINT fk_record_ticket FOREIGN KEY (ticket_id) REFERENCES ticket (id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_record_operator FOREIGN KEY (operator_id) REFERENCES sys_user (id)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 6. 状态变更日志
CREATE TABLE ticket_status_log (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ticket_id BIGINT UNSIGNED NOT NULL,
    from_status VARCHAR(32) NULL,
    to_status VARCHAR(32) NOT NULL,
    operator_id BIGINT UNSIGNED NOT NULL,
    operator_role VARCHAR(20) NOT NULL,
    remark VARCHAR(255) NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_ticket_time (ticket_id, create_time),
    KEY idx_to_status (to_status, create_time),
    CONSTRAINT fk_status_log_ticket FOREIGN KEY (ticket_id) REFERENCES ticket (id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_status_log_operator FOREIGN KEY (operator_id) REFERENCES sys_user (id)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 7. AI 分派建议留痕
CREATE TABLE ai_suggestion (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ticket_id BIGINT UNSIGNED NOT NULL,
    suggested_category_id BIGINT UNSIGNED NULL,
    suggested_engineer_id BIGINT UNSIGNED NULL,
    confidence DECIMAL(4,3) NOT NULL DEFAULT 0.000,
    reason VARCHAR(500) NOT NULL,
    adopted TINYINT NOT NULL DEFAULT 0,
    reject_reason VARCHAR(255) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_ticket (ticket_id),
    KEY idx_adopted (adopted, created_at),
    CONSTRAINT fk_suggestion_ticket FOREIGN KEY (ticket_id) REFERENCES ticket (id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_suggestion_category FOREIGN KEY (suggested_category_id) REFERENCES ticket_category (id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_suggestion_engineer FOREIGN KEY (suggested_engineer_id) REFERENCES engineer (id)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 8. 工单附件
CREATE TABLE ticket_attachment (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ticket_id BIGINT UNSIGNED NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    stored_name VARCHAR(255) NOT NULL,
    content_type VARCHAR(100) NULL,
    file_size BIGINT NOT NULL DEFAULT 0,
    uploader_id BIGINT UNSIGNED NOT NULL,
    upload_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_ticket_id (ticket_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 9. 站内通知
CREATE TABLE sys_notification (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id BIGINT UNSIGNED NOT NULL,
    type VARCHAR(30) NOT NULL,
    title VARCHAR(100) NOT NULL,
    content VARCHAR(500) NULL,
    ticket_id BIGINT UNSIGNED NULL,
    is_read TINYINT NOT NULL DEFAULT 0,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_user_read (user_id, is_read),
    KEY idx_ticket_type (ticket_id, type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
