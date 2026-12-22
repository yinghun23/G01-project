-- =====================================================================
-- G01 智能工单分派助手（T09） 建表脚本
-- MySQL 8.0，字符集 utf8mb4
-- 执行方式：mysql -u root -p < schema.sql
-- 说明：脚本可在空库重复执行（先 DROP 再 CREATE），不依赖已有数据
-- =====================================================================

CREATE DATABASE IF NOT EXISTS `g01_ticket`
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

USE `g01_ticket`;

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

DROP TABLE IF EXISTS `sys_notification`;
DROP TABLE IF EXISTS `ticket_attachment`;
DROP TABLE IF EXISTS `sys_user_audit_log`;
DROP TABLE IF EXISTS `engineer_assessment_log`;
DROP TABLE IF EXISTS `ai_suggestion`;
DROP TABLE IF EXISTS `ticket_status_log`;
DROP TABLE IF EXISTS `ticket_record`;
DROP TABLE IF EXISTS `ticket`;
DROP TABLE IF EXISTS `engineer`;
DROP TABLE IF EXISTS `ticket_category`;
DROP TABLE IF EXISTS `sys_user`;

SET FOREIGN_KEY_CHECKS = 1;

-- ---------------------------------------------------------------------
-- 1. 用户表
-- ---------------------------------------------------------------------
CREATE TABLE `sys_user` (
    `id`          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    `username`    varchar(50)     NOT NULL COMMENT '登录名，唯一',
    `password`    varchar(100)    NOT NULL COMMENT 'BCrypt 哈希，禁止明文',
    `real_name`   varchar(50)     NOT NULL COMMENT '姓名（模拟数据）',
    `phone`       varchar(20)              DEFAULT NULL COMMENT '手机号（模拟数据）',
    `role_code`   varchar(20)     NOT NULL COMMENT 'REPORTER / ENGINEER / DISPATCHER',
    `dept`        varchar(50)              DEFAULT NULL COMMENT '部门或院系',
    `status`      tinyint         NOT NULL DEFAULT 1 COMMENT '1 启用，0 禁用，2 待审核',
    `create_time` datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time` datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_username` (`username`),
    KEY `idx_role_status` (`role_code`, `status`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='用户表';

-- ---------------------------------------------------------------------
-- 1.1 用户注册审核留痕（工程师注册后由调度员审核）
-- ---------------------------------------------------------------------
CREATE TABLE `sys_user_audit_log` (
    `id`            bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`       bigint unsigned NOT NULL COMMENT '被审核用户 sys_user.id',
    `username`      varchar(50)     NOT NULL COMMENT '被审核用户名',
    `operator_id`   bigint unsigned NOT NULL COMMENT '审核人 sys_user.id',
    `operator_name` varchar(50)     NOT NULL COMMENT '审核人姓名',
    `action`        varchar(20)     NOT NULL COMMENT 'APPROVE 通过 / REJECT 拒绝',
    `reason`        varchar(255)              DEFAULT NULL COMMENT '拒绝原因或备注',
    `create_time`   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_user_id` (`user_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='用户注册审核留痕';

-- ---------------------------------------------------------------------
-- 2. 工单分类（主数据）
-- ---------------------------------------------------------------------
CREATE TABLE `ticket_category` (
    `id`            bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    `code`          varchar(30)     NOT NULL COMMENT '分类编码，如 AC',
    `name`          varchar(50)     NOT NULL COMMENT '分类名称',
    `default_group` varchar(50)              DEFAULT NULL COMMENT '默认处理组',
    `sla_hours`     int             NOT NULL DEFAULT 24 COMMENT '承诺处理时长（小时）',
    `keywords`      varchar(255)    NOT NULL DEFAULT '' COMMENT '匹配关键词，逗号分隔',
    `sort_no`       int             NOT NULL DEFAULT 0 COMMENT '排序号',
    `enabled`       tinyint         NOT NULL DEFAULT 1 COMMENT '1 启用，0 停用',
    `create_time`   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_code` (`code`),
    KEY `idx_enabled` (`enabled`, `sort_no`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='工单分类（主数据）';

-- ---------------------------------------------------------------------
-- 3. 工程师档案（主数据）
-- ---------------------------------------------------------------------
CREATE TABLE `engineer` (
    `id`           bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`      bigint unsigned NOT NULL COMMENT '关联 sys_user.id',
    `name`         varchar(50)     NOT NULL COMMENT '姓名（冗余，便于建议理由生成）',
    `group_name`   varchar(50)              DEFAULT NULL COMMENT '所属班组',
    `skills`       varchar(255)    NOT NULL DEFAULT '' COMMENT '技能编码，逗号分隔',
    `capacity`     int             NOT NULL DEFAULT 5 COMMENT '可同时处理工单上限',
    `current_load` int             NOT NULL DEFAULT 0 COMMENT '当前在处理工单数',
    `on_duty`      tinyint         NOT NULL DEFAULT 1 COMMENT '1 在岗，0 离岗',
    `avg_score`    decimal(3, 2)   NOT NULL DEFAULT 0.00 COMMENT '该类历史平均评分',
    `experience_years` int         NOT NULL DEFAULT 0 COMMENT '从业年限',
    `skill_level`  varchar(20)     NOT NULL DEFAULT 'JUNIOR' COMMENT '能力等级 JUNIOR/MIDDLE/SENIOR/EXPERT',
    `evaluation`   varchar(500)    NOT NULL DEFAULT '' COMMENT '调度员评语',
    `assessment_score` decimal(3,2) NOT NULL DEFAULT 3.00 COMMENT '调度员能力评价分 0-5，参与 AI 候选打分',
    `assessment_time` datetime     NULL COMMENT '最近一次评估时间',
    `create_time`  datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time`  datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_id` (`user_id`),
    KEY `idx_duty_load` (`on_duty`, `current_load`),
    CONSTRAINT `fk_engineer_user` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='工程师档案（主数据）';

-- ---------------------------------------------------------------------
-- 3.1 工程师能力评估留痕
-- ---------------------------------------------------------------------
CREATE TABLE `engineer_assessment_log` (
    `id`           bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    `engineer_id`  bigint unsigned NOT NULL COMMENT '工程师档案 id',
    `operator_id`  bigint unsigned NOT NULL COMMENT '操作人 sys_user.id',
    `operator_name` varchar(50)   NOT NULL DEFAULT '' COMMENT '操作人姓名',
    `skill_level_before` varchar(20)      DEFAULT NULL,
    `skill_level_after`  varchar(20)      DEFAULT NULL,
    `assessment_score_before` decimal(3,2) DEFAULT NULL,
    `assessment_score_after`  decimal(3,2) DEFAULT NULL,
    `experience_years_before` int          DEFAULT NULL,
    `experience_years_after`  int          DEFAULT NULL,
    `skills_before` varchar(255)           DEFAULT NULL,
    `skills_after`  varchar(255)           DEFAULT NULL,
    `evaluation`   varchar(500)            DEFAULT NULL COMMENT '本次评语',
    `change_summary` varchar(500) NOT NULL DEFAULT '' COMMENT '变更摘要',
    `create_time`  datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_engineer_time` (`engineer_id`, `create_time`),
    CONSTRAINT `fk_assessment_engineer` FOREIGN KEY (`engineer_id`) REFERENCES `engineer` (`id`)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='工程师能力评估留痕';

-- ---------------------------------------------------------------------
-- 4. 工单（业务单据）
-- ---------------------------------------------------------------------
CREATE TABLE `ticket` (
    `id`           bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    `ticket_no`    varchar(32)     NOT NULL COMMENT '业务单号',
    `title`        varchar(100)    NOT NULL COMMENT '标题',
    `description`  text            NOT NULL COMMENT '问题描述',
    `location`     varchar(100)    NOT NULL COMMENT '地点',
    `category_id`  bigint unsigned NOT NULL COMMENT '工单分类',
    `priority`     tinyint         NOT NULL DEFAULT 2 COMMENT '1 低 2 中 3 高',
    `reporter_id`  bigint unsigned NOT NULL COMMENT '提交人',
    `assignee_id`  bigint unsigned          DEFAULT NULL COMMENT '当前处理工程师',
    `status`       varchar(32)     NOT NULL DEFAULT 'SUBMITTED' COMMENT '状态：SUBMITTED/AI_SUGGESTED/ASSIGNED/PROCESSING/CLOSED',
    `rework_count` int             NOT NULL DEFAULT 0 COMMENT '返工次数',
    `score`        tinyint                  DEFAULT NULL COMMENT '验收评分 1-5（提交人验收时打分）',
    `request_id`   varchar(64)     NOT NULL COMMENT '前端幂等键',
    `version`      int             NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    `submit_time`  datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '提交时间',
    `assign_time`  datetime                 DEFAULT NULL COMMENT '派单时间',
    `accept_time`  datetime                 DEFAULT NULL COMMENT '接单时间',
    `finish_time`  datetime                 DEFAULT NULL COMMENT '完工时间',
    `close_time`   datetime                 DEFAULT NULL COMMENT '关闭时间',
    `create_time`  datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time`  datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_ticket_no` (`ticket_no`),
    UNIQUE KEY `uk_request_id` (`request_id`),
    KEY `idx_status` (`status`),
    KEY `idx_reporter` (`reporter_id`),
    KEY `idx_assignee` (`assignee_id`),
    KEY `idx_create_time` (`create_time`),
    KEY `idx_submit_time` (`submit_time`),
    KEY `idx_category_status` (`category_id`, `status`),
    CONSTRAINT `fk_ticket_category` FOREIGN KEY (`category_id`) REFERENCES `ticket_category` (`id`)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT `fk_ticket_reporter` FOREIGN KEY (`reporter_id`) REFERENCES `sys_user` (`id`)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT `fk_ticket_assignee` FOREIGN KEY (`assignee_id`) REFERENCES `sys_user` (`id`)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='工单（业务单据）';

-- ---------------------------------------------------------------------
-- 5. 处理记录
-- ---------------------------------------------------------------------
CREATE TABLE `ticket_record` (
    `id`          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    `ticket_id`   bigint unsigned NOT NULL COMMENT '所属工单',
    `action`      varchar(32)     NOT NULL COMMENT 'SUBMIT/CONFIRM/REJECT/ASSIGN/ACCEPT/FINISH/VERIFY/REWORK/CLOSE',
    `operator_id` bigint unsigned NOT NULL COMMENT '操作人',
    `content`     varchar(500)             DEFAULT NULL COMMENT '处理说明',
    `create_time` datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_ticket_time` (`ticket_id`, `create_time`),
    CONSTRAINT `fk_record_ticket` FOREIGN KEY (`ticket_id`) REFERENCES `ticket` (`id`)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT `fk_record_operator` FOREIGN KEY (`operator_id`) REFERENCES `sys_user` (`id`)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='处理记录';

-- ---------------------------------------------------------------------
-- 6. 状态变更日志
-- ---------------------------------------------------------------------
CREATE TABLE `ticket_status_log` (
    `id`            bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    `ticket_id`     bigint unsigned NOT NULL COMMENT '所属工单',
    `from_status`   varchar(32)              DEFAULT NULL COMMENT '变更前状态，创建时为空',
    `to_status`     varchar(32)     NOT NULL COMMENT '变更后状态',
    `operator_id`   bigint unsigned NOT NULL COMMENT '处理人',
    `operator_role` varchar(20)     NOT NULL COMMENT '处理人角色',
    `remark`        varchar(255)             DEFAULT NULL COMMENT '备注/原因',
    `create_time`   datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_ticket_time` (`ticket_id`, `create_time`),
    KEY `idx_to_status` (`to_status`, `create_time`),
    CONSTRAINT `fk_log_ticket` FOREIGN KEY (`ticket_id`) REFERENCES `ticket` (`id`)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT `fk_log_operator` FOREIGN KEY (`operator_id`) REFERENCES `sys_user` (`id`)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='状态变更日志';

-- ---------------------------------------------------------------------
-- 7. 分派建议
-- ---------------------------------------------------------------------
CREATE TABLE `ai_suggestion` (
    `id`                     bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    `ticket_id`              bigint unsigned NOT NULL COMMENT '所属工单',
    `suggested_category_id`  bigint unsigned          DEFAULT NULL COMMENT '建议分类',
    `suggested_engineer_id`  bigint unsigned          DEFAULT NULL COMMENT '建议工程师',
    `confidence`             decimal(4, 3)    NOT NULL DEFAULT 0.000 COMMENT '置信度 0-1',
    `reason`                 varchar(500)    NOT NULL COMMENT '可解释理由',
    `adopted`                tinyint         NOT NULL DEFAULT 0 COMMENT '1 采纳 0 未采纳',
    `reject_reason`          varchar(255)             DEFAULT NULL COMMENT '驳回原因',
    `created_at`             datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_ticket` (`ticket_id`),
    KEY `idx_adopted` (`adopted`, `created_at`),
    CONSTRAINT `fk_suggestion_ticket` FOREIGN KEY (`ticket_id`) REFERENCES `ticket` (`id`)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT `fk_suggestion_category` FOREIGN KEY (`suggested_category_id`) REFERENCES `ticket_category` (`id`)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT `fk_suggestion_engineer` FOREIGN KEY (`suggested_engineer_id`) REFERENCES `engineer` (`id`)
        ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='AI 分派建议留痕';

-- ---------------------------------------------------------------------
-- 8. 工单附件（报修图片/文件）
-- ---------------------------------------------------------------------
CREATE TABLE `ticket_attachment` (
    `id`           bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    `ticket_id`    bigint unsigned NOT NULL COMMENT '工单 id',
    `file_name`    varchar(255)    NOT NULL COMMENT '原始文件名',
    `stored_name`  varchar(255)    NOT NULL COMMENT '磁盘存储名（UUID）',
    `content_type` varchar(100)              DEFAULT NULL COMMENT 'MIME 类型',
    `file_size`    bigint          NOT NULL DEFAULT 0 COMMENT '字节数',
    `uploader_id`  bigint unsigned NOT NULL COMMENT '上传人 sys_user.id',
    `upload_time`  datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_ticket_id` (`ticket_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='工单附件（报修图片/文件）';

-- ---------------------------------------------------------------------
-- 9. 站内通知与超时预警
-- ---------------------------------------------------------------------
CREATE TABLE `sys_notification` (
    `id`          bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`     bigint unsigned NOT NULL COMMENT '接收人 sys_user.id',
    `type`        varchar(30)     NOT NULL COMMENT '事件类型',
    `title`       varchar(100)    NOT NULL COMMENT '消息标题',
    `content`     varchar(500)              DEFAULT NULL COMMENT '消息内容',
    `ticket_id`   bigint unsigned           DEFAULT NULL COMMENT '关联工单（可空）',
    `is_read`     tinyint         NOT NULL DEFAULT 0 COMMENT '1 已读，0 未读',
    `create_time` datetime        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_user_read` (`user_id`, `is_read`),
    KEY `idx_ticket_type` (`ticket_id`, `type`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT ='站内通知与超时预警';
