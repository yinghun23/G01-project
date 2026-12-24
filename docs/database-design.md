# 数据库设计说明

| 项 | 内容 |
|---|---|
| 项目 | G01 智能工单分派助手（T09） |
| 版本 | v1.1 |
| 日期 | 2026-12-19 |
| 对应脚本 | `database/schema.sql`、`database/seed.sql` |
| 数据库 | MySQL 8.0，字符集 `utf8mb4`，排序规则 `utf8mb4_0900_ai_ci` |
| 关联文档 | `requirements.md`、`api-doc/` |

---

## 1. 设计原则

| 项 | 约定 | 理由 |
|---|---|---|
| 表命名 | 小写下划线；业务表统一前缀（`ticket_`、`ai_`） | 一眼看出属于哪个模块，避免 `user`、`order` 这类保留字冲突 |
| 主键 | `bigint unsigned auto_increment`，字段名统一 `id` | 单库自增简单可靠；不用 UUID 是为了聚簇索引顺序写入 |
| 时间字段 | `datetime`，`create_time` / `update_time` 由 MyBatis-Plus 自动填充 | 统一时区处理，避免各表写法不一致 |
| 逻辑删除 | **不启用** | 工单是业务凭证，只改状态不删除；用户用 `status` 禁用。少一个 `del_flag` 就少一类"查询忘了带条件"的 bug |
| 状态字段 | `varchar(32)` 存枚举名（如 `SUBMITTED`） | 可读性优先。工单表量级在万级，多占的字节可忽略；排查问题时 `SELECT` 出来直接能看懂 |
| 外键 | 全部显式声明，`ON DELETE RESTRICT ON UPDATE CASCADE` | 有外键才能画出真正的 ER 关系，也是评分点；RESTRICT 防止误删主数据把单据挂空 |
| 布尔 | `tinyint(1)`，0/1 | MySQL 没有原生 boolean |
| 比率 | `decimal(4,3)`（置信度）、`decimal(3,2)`（评分） | 不用 float，避免 0.1+0.2 这类精度问题 |

---

## 2. ER 图

![ER 图](images/er-diagram.png)

同一张图的可编辑版本（Gitee / GitHub / Typora 可直接渲染）：

```mermaid
erDiagram
    sys_user          ||--o{ ticket            : "提交人 reporter_id"
    sys_user          ||--o{ ticket            : "处理人 assignee_id（可空）"
    ticket_category   ||--o{ ticket            : "归属分类"
    sys_user          ||--o| engineer          : "工程师档案"
    engineer          ||--o{ engineer_assessment_log : "评估留痕"
    sys_user          ||--o{ engineer_assessment_log : "操作人（逻辑）"
    ticket            ||--o{ ticket_record     : "处理记录"
    sys_user          ||--o{ ticket_record     : "操作人"
    ticket            ||--o{ ticket_status_log : "状态日志"
    sys_user          ||--o{ ticket_status_log : "操作人"
    ticket            ||--o{ ai_suggestion     : "分派建议"
    ticket_category   ||--o{ ai_suggestion     : "建议分类"
    engineer          ||--o{ ai_suggestion     : "建议工程师"
    %% 以下为逻辑引用（schema 未建物理外键）
    sys_user          ||--o{ sys_user_audit_log : "被审核用户/审核人（逻辑）"
    ticket            ||--o{ ticket_attachment : "附件（逻辑）"
    sys_user          ||--o{ ticket_attachment : "上传人（逻辑）"
    sys_user          ||--o{ sys_notification  : "接收人（逻辑）"
    ticket            ||--o{ sys_notification  : "关联工单（可空，逻辑）"
```

### 2.1 关系说明

| 关系 | 基数 | 说明 |
|---|---|---|
| `sys_user` → `ticket` | 1 : N | 一个用户可提交多张工单（`reporter_id`），也可被派多张（`assignee_id`），两条关系共用一张用户表 |
| `ticket_category` → `ticket` | 1 : N | 一张工单归属一个分类；分类删除受 RESTRICT 保护 |
| `sys_user` → `engineer` | 1 : 1 | 工程师是用户的一种扩展档案，`user_id` 唯一 |
| `ticket` → `ticket_record` | 1 : N | 每张工单多条处理记录 |
| `ticket` → `ticket_status_log` | 1 : N | 每次状态流转一条日志，只增不改 |
| `ticket` → `ai_suggestion` | 1 : N | 一张工单可有多条建议（驳回后重新生成时），常规情况一条 |
| `ticket_category` → `ai_suggestion` | 1 : N | 建议分类为可空外键，指向 `ticket_category(id)` |
| `engineer` → `ai_suggestion` | 1 : N | 一条建议推荐一名工程师 |
| `engineer` → `engineer_assessment_log` | 1 : N | 每次调整能力等级/评分/从业年限/技能/评语写一条留痕，只增不改 |
| `sys_user` → `engineer_assessment_log` | 1 : N | `operator_id` 逻辑引用操作人，未建物理外键 |
| `sys_user` → `ticket_record` / `ticket_status_log` | 1 : N | `operator_id` 外键引用操作人 |
| `sys_user` → `sys_user_audit_log` | 1 : N | `user_id` 为被审核用户、`operator_id` 为审核人，二者均为逻辑引用 |
| `ticket` → `ticket_attachment` | 1 : N | 一张工单可上传多份附件，逻辑引用 `ticket_id` |
| `sys_user` → `ticket_attachment` | 1 : N | `uploader_id` 逻辑引用上传人 |
| `sys_user` → `sys_notification` | 1 : N | `user_id` 逻辑引用接收人 |
| `ticket` → `sys_notification` | 1 : N（可空） | `ticket_id` 仅在有工单上下文时填写，逻辑引用 |

> 当前 ER 图包含 11 张表（核心 8 张 + 扩展 3 张）；物理外键 12 条，逻辑引用 7 处。逻辑引用在 schema 中不建物理外键，避免审计记录或附件被主数据删除牵连。

---

## 3. 表清单

| # | 表名 | 类型 | 预估行数 | 职责 |
|---|---|---|---|---|
| 1 | `sys_user` | 用户表 | 万级 | 账号、密码哈希、角色、启用状态 |
| 2 | `ticket_category` | 主数据 | 十级 | 工单分类、SLA、匹配关键词 |
| 3 | `engineer` | 主数据 | 百级 | 工程师技能、容量、当前负载、在岗 |
| 4 | `engineer_assessment_log` | 能力评估留痕 | 万级 | 工程师能力等级、评分、年限、技能、评语的调整记录 |
| 5 | `ticket` | 业务单据 | 万级 | 工单主体与状态 |
| 6 | `ticket_record` | 处理记录 | 十万级 | 人工动作留痕 |
| 7 | `ticket_status_log` | 状态变更日志 | 十万级 | 状态流转审计 |
| 8 | `ai_suggestion` | 建议留痕 | 万级 | 建议内容、置信度、是否采纳 |
| 9 | `sys_user_audit_log` | 账号审核留痕 | 万级 | 注册审核与账号变更记录 |
| 10 | `ticket_attachment` | 工单附件 | 万级 | 工单文件元数据与存储名 |
| 11 | `sys_notification` | 站内通知 | 十万级 | 站内消息、未读状态与关联工单 |

11 张表覆盖课程要求的五类基础表（用户、主数据、业务单据、处理记录、状态变更日志），并包含建议留痕（`ai_suggestion`）、能力评估留痕（`engineer_assessment_log`）、账号审核留痕（`sys_user_audit_log`）、工单附件（`ticket_attachment`）和站内通知（`sys_notification`）五张扩展表。

---

## 4. 表结构明细

### 4.1 `sys_user` 用户表

| 字段 | 类型 | 空 | 默认 | 键 | 说明 |
|---|---|---|---|---|---|
| `id` | bigint unsigned | N | 自增 | PK | 主键 |
| `username` | varchar(50) | N | — | UK | 登录名，唯一 |
| `password` | varchar(100) | N | — | | BCrypt 哈希，形如 `$2a$10$...`，**永不出现在日志与接口返回中** |
| `real_name` | varchar(50) | N | — | | 显示名（模拟数据） |
| `phone` | varchar(20) | Y | NULL | | 仅用于展示，接口返回时中间四位打码 |
| `role_code` | varchar(20) | N | — | IDX | `REPORTER` / `ENGINEER` / `DISPATCHER` |
| `dept` | varchar(50) | Y | NULL | | 所属部门/院系 |
| `status` | tinyint | N | 1 | IDX | 1 启用，0 禁用 |
| `create_time` | datetime | N | CURRENT_TIMESTAMP | | 创建时间 |
| `update_time` | datetime | N | CURRENT_TIMESTAMP | | 更新时间（自动填充） |

索引：`uk_username(username)`、`idx_role_status(role_code, status)`。
说明：登录按用户名查，走唯一索引；调度员按角色筛人走联合索引，两列顺序与查询条件一致。

### 4.2 `ticket_category` 工单分类（主数据）

| 字段 | 类型 | 空 | 默认 | 键 | 说明 |
|---|---|---|---|---|---|
| `id` | bigint unsigned | N | 自增 | PK | 主键 |
| `code` | varchar(30) | N | — | UK | 分类编码，如 `AC`（空调）、`NET`（网络） |
| `name` | varchar(50) | N | — | | 分类名称 |
| `default_group` | varchar(50) | Y | NULL | | 默认处理组，派单时参考 |
| `sla_hours` | int | N | 24 | | 承诺处理时长（小时），用于计算超时标记 |
| `keywords` | varchar(255) | N | '' | | 匹配关键词，逗号分隔，如 `空调,不制冷,漏水` |
| `sort_no` | int | N | 0 | | 排序 |
| `enabled` | tinyint | N | 1 | | 是否启用 |
| `create_time` | datetime | N | CURRENT_TIMESTAMP | | |

索引：`uk_code(code)`、`idx_enabled(enabled, sort_no)`。

### 4.3 `engineer` 工程师档案（主数据）

| 字段 | 类型 | 空 | 默认 | 键 | 说明 |
|---|---|---|---|---|---|
| `id` | bigint unsigned | N | 自增 | PK | 主键 |
| `user_id` | bigint unsigned | N | — | FK/UK | 关联 `sys_user.id`，一人一档 |
| `name` | varchar(50) | N | — | | 姓名（冗余自用户表，避免建议理由生成时再查一次） |
| `group_name` | varchar(50) | Y | NULL | | 所属班组 |
| `skills` | varchar(255) | N | '' | | 技能编码，逗号分隔，如 `AC,ELEC` |
| `capacity` | int | N | 5 | | 可同时处理的工单上限 |
| `current_load` | int | N | 0 | IDX | 当前在处理工单数，**冗余计数器** |
| `on_duty` | tinyint | N | 1 | IDX | 1 在岗，0 离岗 |
| `avg_score` | decimal(3,2) | N | 0.00 | | 该类历史平均评分，来自模拟数据 |
| `experience_years` | int | N | 0 | | 从业年限 |
| `skill_level` | varchar(20) | N | `JUNIOR` | | 能力等级：`JUNIOR` / `MIDDLE` / `SENIOR` / `EXPERT` |
| `evaluation` | varchar(500) | N | '' | | 调度员评语 |
| `assessment_score` | decimal(3,2) | N | 3.00 | | 调度员能力评价分 0–5，参与 AI 候选打分 |
| `assessment_time` | datetime | Y | NULL | | 最近一次评估时间 |
| `create_time` | datetime | N | CURRENT_TIMESTAMP | | |
| `update_time` | datetime | N | CURRENT_TIMESTAMP | | |

索引：`uk_user_id(user_id)`、`idx_duty_load(on_duty, current_load)`。

> 为什么冗余 `current_load` 而不是每次 `COUNT(*)`：派单、回收、关闭时在同事务内用一条 `UPDATE current_load = GREATEST(current_load + delta, 0)` 增减计数；派单前在 Service 校验目标工程师存在、在岗且未满载。`COUNT(*)` 需要扫 `ticket` 的索引，且在高并发下与判满不是一个原子操作。

### 4.4 `engineer_assessment_log` 工程师能力评估留痕

| 字段 | 类型 | 空 | 默认 | 键 | 说明 |
|---|---|---|---|---|---|
| `id` | bigint unsigned | N | 自增 | PK | 主键 |
| `engineer_id` | bigint unsigned | N | — | FK | 被评估的工程师档案 `engineer.id` |
| `operator_id` | bigint unsigned | N | — | | 操作人 `sys_user.id`（逻辑关联，未建外键） |
| `operator_name` | varchar(50) | N | '' | | 操作人姓名快照 |
| `skill_level_before` / `skill_level_after` | varchar(20) | Y | NULL | | 评估前后能力等级 |
| `assessment_score_before` / `assessment_score_after` | decimal(3,2) | Y | NULL | | 评估前后评价分 |
| `experience_years_before` / `experience_years_after` | int | Y | NULL | | 评估前后从业年限 |
| `skills_before` / `skills_after` | varchar(255) | Y | NULL | | 评估前后技能编码 |
| `evaluation` | varchar(500) | Y | NULL | | 本次评语 |
| `change_summary` | varchar(500) | N | '' | | 变更摘要（哪些字段变了） |
| `create_time` | datetime | N | CURRENT_TIMESTAMP | | 评估时间 |

索引：`idx_engineer_time(engineer_id, create_time)`；外键 `fk_assessment_engineer(engineer_id)` → `engineer(id)`。
说明：评估是只增不改的审计记录；`engineer` 表上的 `skill_level` / `assessment_score` / `experience_years` / `skills` / `evaluation` / `assessment_time` 保存最近一次结果，本表保存每次调整的前后值。

### 4.5 `ticket` 工单（业务单据）

| 字段 | 类型 | 空 | 默认 | 键 | 说明 |
|---|---|---|---|---|---|
| `id` | bigint unsigned | N | 自增 | PK | 主键 |
| `ticket_no` | varchar(32) | N | — | UK | 业务单号，如 `T20261210001` |
| `title` | varchar(100) | N | — | | 标题 |
| `description` | text | N | — | | 问题描述 |
| `location` | varchar(100) | N | — | | 地点，如 `3 号教学楼 502` |
| `category_id` | bigint unsigned | N | — | FK | 分类 |
| `priority` | tinyint | N | 2 | | 1 低 / 2 中 / 3 高 |
| `reporter_id` | bigint unsigned | N | — | FK | 提交人 |
| `assignee_id` | bigint unsigned | Y | NULL | FK | 当前处理工程师，未派单为空 |
| `status` | varchar(32) | N | `SUBMITTED` | IDX | `SUBMITTED` / `AI_SUGGESTED` / `ASSIGNED` / `PROCESSING` / `CLOSED` |
| `rework_count` | int | N | 0 | | 返工次数，验收不通过时 +1 |
| `request_id` | varchar(64) | N | — | UK | 前端幂等键 |
| `version` | int | N | 0 | | 乐观锁版本号 |
| `submit_time` | datetime | N | CURRENT_TIMESTAMP | | 提交时间 |
| `assign_time` | datetime | Y | NULL | | 派单时间，用于算处理时长 |
| `accept_time` | datetime | Y | NULL | | 接单时间 |
| `finish_time` | datetime | Y | NULL | | 完工时间 |
| `close_time` | datetime | Y | NULL | | 关闭时间 |
| `create_time` | datetime | N | CURRENT_TIMESTAMP | | |
| `update_time` | datetime | N | CURRENT_TIMESTAMP | | |

索引：

| 索引名 | 字段 | 支撑的查询 |
|---|---|---|
| `uk_ticket_no` | `ticket_no` | 按单号精确查、对外展示 |
| `uk_request_id` | `request_id` | 幂等：重复提交直接撞唯一键 |
| `idx_status` | `status` | 看板按状态统计、调度台默认筛「AI 建议」 |
| `idx_reporter` | `reporter_id` | 提交人「我的工单」 |
| `idx_assignee` | `assignee_id` | 工程师「我的任务」 |
| `idx_create_time` | `create_time` | 按时间倒序分页 |
| `idx_category_status` | `category_id, status` | 统计按分类分组时的覆盖索引 |

> 索引不是越多越好：`ticket` 是写入最频繁的表，上面 7 个索引已覆盖全部查询路径，再加就是给每次 `INSERT` 增加成本。

### 4.6 `ticket_record` 处理记录

| 字段 | 类型 | 空 | 默认 | 键 | 说明 |
|---|---|---|---|---|---|
| `id` | bigint unsigned | N | 自增 | PK | 主键 |
| `ticket_id` | bigint unsigned | N | — | FK | 所属工单 |
| `action` | varchar(32) | N | — | | `SUBMIT` / `ADOPT` / `REJECT` / `ASSIGN` / `ACCEPT` / `SUBMIT_RESULT` / `APPEND_RECORD` / `ACCEPTANCE_PASS` / `ACCEPTANCE_REJECT` / `FORCE_CLOSE` / `RECALL`（seed 中另含 `CONFIRM` 等演示用历史值） |
| `operator_id` | bigint unsigned | N | — | FK | 操作人 |
| `content` | varchar(500) | Y | NULL | | 处理说明；驳回、返工、强制关闭时必填 |
| `create_time` | datetime | N | CURRENT_TIMESTAMP | | 操作时间 |

索引：`idx_ticket_time(ticket_id, create_time)`。

### 4.7 `ticket_status_log` 状态变更日志

| 字段 | 类型 | 空 | 默认 | 键 | 说明 |
|---|---|---|---|---|---|
| `id` | bigint unsigned | N | 自增 | PK | 主键 |
| `ticket_id` | bigint unsigned | N | — | FK | 所属工单 |
| `from_status` | varchar(32) | Y | NULL | | 变更前状态；创建工单时为空 |
| `to_status` | varchar(32) | N | — | IDX | 变更后状态 |
| `operator_id` | bigint unsigned | N | — | FK | 处理人 |
| `operator_role` | varchar(20) | N | — | | 处理人角色，便于统计「谁在什么环节卡住」 |
| `remark` | varchar(255) | Y | NULL | | 备注（驳回原因、返工原因等） |
| `create_time` | datetime | N | CURRENT_TIMESTAMP | | 时间 |

索引：`idx_ticket_time(ticket_id, create_time)`、`idx_to_status(to_status, create_time)`。

> 这张表只增不改不删，是状态机的"黑匣子"。答辩时打开工单详情的时间线，就是查这张表。

### 4.8 `ai_suggestion` 分派建议

| 字段 | 类型 | 空 | 默认 | 键 | 说明 |
|---|---|---|---|---|---|
| `id` | bigint unsigned | N | 自增 | PK | 主键 |
| `ticket_id` | bigint unsigned | N | — | FK | 所属工单 |
| `suggested_category_id` | bigint unsigned | Y | NULL | FK | 建议分类 |
| `suggested_engineer_id` | bigint unsigned | Y | NULL | FK | 建议工程师 |
| `confidence` | decimal(4,3) | N | 0 | | 置信度 0–1，三位小数 |
| `reason` | varchar(500) | N | — | | 可解释理由，直接展示给调度员 |
| `adopted` | tinyint | N | 0 | IDX | 1 采纳 / 0 未采纳（含驳回、未处理） |
| `reject_reason` | varchar(255) | Y | NULL | | 驳回原因，驳回时必填 |
| `created_at` | datetime | N | CURRENT_TIMESTAMP | | 生成时间 |

索引：`idx_ticket(ticket_id)`、`idx_adopted(adopted, created_at)`。

> 采纳率统计直接走 `idx_adopted` 做覆盖扫描，不碰主表。

### 4.9 `sys_user_audit_log` 账号审核留痕

| 字段 | 类型 | 空 | 默认 | 键 | 说明 |
|---|---|---|---|---|---|
| `id` | bigint unsigned | N | 自增 | PK | 主键 |
| `user_id` | bigint unsigned | N | — | IDX | 被审核用户 `sys_user.id`（逻辑关联） |
| `username` | varchar(50) | N | — | | 被审核用户名快照 |
| `operator_id` | bigint unsigned | N | — | | 审核人 `sys_user.id`（逻辑关联） |
| `operator_name` | varchar(50) | N | — | | 审核人姓名快照 |
| `action` | varchar(20) | N | — | | `APPROVE` 通过 / `REJECT` 拒绝 |
| `reason` | varchar(255) | Y | NULL | | 拒绝原因或备注 |
| `create_time` | datetime | N | CURRENT_TIMESTAMP | | 审核时间 |

索引：`idx_user_id(user_id)`。该表只增不改，用于追溯注册审核和账号变更。

### 4.10 `ticket_attachment` 工单附件

| 字段 | 类型 | 空 | 默认 | 键 | 说明 |
|---|---|---|---|---|---|
| `id` | bigint unsigned | N | 自增 | PK | 主键 |
| `ticket_id` | bigint unsigned | N | — | IDX | 所属工单（逻辑关联） |
| `file_name` | varchar(255) | N | — | | 原始文件名 |
| `stored_name` | varchar(255) | N | — | | 磁盘存储名（UUID） |
| `content_type` | varchar(100) | Y | NULL | | MIME 类型 |
| `file_size` | bigint | N | 0 | | 文件字节数（单文件不超过 10MB） |
| `uploader_id` | bigint unsigned | N | — | | 上传人 `sys_user.id` |
| `upload_time` | datetime | N | CURRENT_TIMESTAMP | | 上传时间 |

索引：`idx_ticket_id(ticket_id)`。文件本体保存在 `UPLOAD_DIR` 指定的本地目录，数据库只存元数据。

### 4.11 `sys_notification` 站内通知

| 字段 | 类型 | 空 | 默认 | 键 | 说明 |
|---|---|---|---|---|---|
| `id` | bigint unsigned | N | 自增 | PK | 主键 |
| `user_id` | bigint unsigned | N | — | IDX | 接收人 `sys_user.id` |
| `type` | varchar(30) | N | — | | 事件类型，如 `TASK_ASSIGNED`、`OVERDUE` |
| `title` | varchar(100) | N | — | | 消息标题 |
| `content` | varchar(500) | Y | NULL | | 消息内容 |
| `ticket_id` | bigint unsigned | Y | NULL | IDX | 关联工单，可空 |
| `is_read` | tinyint | N | 0 | IDX | 1 已读，0 未读 |
| `create_time` | datetime | N | CURRENT_TIMESTAMP | | 创建时间 |

索引：`idx_user_read(user_id, is_read)`、`idx_ticket_type(ticket_id, type)`。

---

## 5. 索引设计说明

| 索引 | 类型 | 设计理由 |
|---|---|---|
| `sys_user.uk_username` | 唯一 | 登录入口，必须唯一且等值查询 |
| `sys_user.idx_role_status` | 普通 | 联合索引遵循最左前缀：按角色查人，再按状态过滤 |
| `ticket.uk_request_id` | 唯一 | **防重复提交**：不靠先查后插（有并发窗口），直接让数据库兜底 |
| `ticket.idx_status` | 普通 | 工单列表默认按状态筛，选择性高 |
| `ticket.idx_reporter` / `idx_assignee` | 普通 | 「我的工单」两类入口，避免全表扫 |
| `ticket.idx_category_status` | 联合 | 统计"按分类看各状态数量"时，两列都在索引里，减少回表 |
| 从表 `idx_ticket_time` | 联合 | 详情页按时间线展示，`ticket_id` 定位 + `create_time` 排序，一次索引扫描完成 |
| `engineer.idx_duty_load` | 联合 | 候选池筛选条件是「在岗 且 未满」，两列正好命中 |
| `engineer_assessment_log.idx_engineer_time` | 联合 | 按工程师查评估时间线，一次索引扫描完成 |
| `sys_user_audit_log.idx_user_id` | 普通 | 按被审核用户查审核留痕 |
| `ticket_attachment.idx_ticket_id` | 普通 | 按工单查附件列表 |
| `sys_notification.idx_user_read` | 联合 | 按接收人查消息和未读数 |
| `sys_notification.idx_ticket_type` | 联合 | 按工单和事件类型去重/查预警 |

反例说明（答辩可讲）：不给 `description`、`reason` 这类长文本建索引，没意义还拖慢写入；不给低基数的 `priority` 单独建索引，选择性太差，MySQL 优化器多半也不会用。

---

## 6. 外键与删除策略

| 外键 | 引用 | 删除策略 | 说明 |
|---|---|---|---|
| `engineer.user_id` | `sys_user.id` | RESTRICT | 用户被删则工程师档案失去意义 |
| `ticket.category_id` | `ticket_category.id` | RESTRICT | 分类被引用时不允许删，只能停用 |
| `ticket.reporter_id` / `assignee_id` | `sys_user.id` | RESTRICT | 单据不能挂空 |
| `ticket_record.ticket_id` | `ticket.id` | RESTRICT | 记录不能脱离工单存在 |
| `ticket_status_log.ticket_id` | `ticket.id` | RESTRICT | 日志是审计证据，不允许级联删除 |
| `ai_suggestion.ticket_id` / `engineer_id` | `ticket.id` / `engineer.id` | RESTRICT | 建议留痕同样不可丢 |
| `engineer_assessment_log.engineer_id` | `engineer.id` | RESTRICT | 评估留痕不能脱离工程师档案 |

统一 `ON UPDATE CASCADE`：主键是自增，实际不会变，写上是为了语义完整。

3.0 新增的 `sys_user_audit_log`、`ticket_attachment`、`sys_notification` 三张扩展表在 schema 中不建物理外键，使用逻辑关联（`user_id` / `operator_id` / `ticket_id` / `uploader_id`）；这样做便于审计表保留历史快照，避免用户或工单删除时牵连审计记录。

---

## 7. 关键设计取舍

**Q1：为什么 `ai_suggestion` 单独建表，不把建议字段塞进 `ticket`？**

三个原因：一是一张工单可能有多条建议（驳回后重新分析），塞进主表就只能存最新一条，历史丢失；二是采纳率统计需要独立的分母，单独成表可以直接 `COUNT`；三是建议是"系统产出"，工单是"人工产出"，混在一起会让 `ticket` 表既承担业务又承担审计。

**Q2：为什么不为三种角色单独建 `sys_role` 表？**

角色是固定的三个枚举，权限规则写死在代码里（注解 + 枚举），建一张三行的表只是为了"看起来像 RBAC"，实际没有任何一张表引用它，答辩时反而解释不清。如果将来角色可配置，再引入 `sys_role` + `sys_user_role` 才是合理的。

**Q3：`request_id` 唯一索引能解决重复提交，为什么还要乐观锁 `version`？**

两者解决不同问题：`request_id` 防的是**同一次提交被发两遍**（网络重试、用户连点），结果是只产生一张单；`version` 防的是**两个人同时改同一张单**（两个调度员同时确认），结果是后到者失败而不是覆盖。混为一谈是常见错误。

**Q4：为什么不用悲观锁 `SELECT ... FOR UPDATE`？**

派单冲突概率低，悲观锁会持有行锁到事务结束，期间其他请求排队，吞吐下降。乐观锁只在提交时校验，冲突才失败，更适合这个场景。如果冲突率真的很高（比如秒杀），才考虑悲观锁或队列。

**Q5：`current_load` 会不会和 `ticket` 表不一致？**

会，所以它只在**同一个事务**里与工单状态一起更新：采纳/派单时 +1，回收、验收关闭、强制关闭时 -1（SQL 用 `GREATEST(current_load + delta, 0)` 防止减成负数）。派单前先在 Service 校验目标工程师存在、在岗且 `current_load < capacity`。另外提供一条校准 SQL（按 `assignee_id` 和状态重算），写进 `business-flow-record.md` 的运维小节。

**Q6：状态为什么用字符串而不是数字？**

工单表万级，`varchar(32)` 与 `tinyint` 的空间差异可忽略；换来的是排查问题时不用查字典表，日志、接口、数据库三处看到的是同一个值。如果将来日志表到千万级，会考虑把 `ticket_status_log` 的状态改成 `tinyint` 并配字典。

---

## 8. 容量估算

| 表 | 年增量 | 单行估算 | 年增空间 |
|---|---|---|---|
| `ticket` | 1 万 | ~600 B | ~6 MB |
| `ticket_record` | 5 万 | ~200 B | ~10 MB |
| `ticket_status_log` | 6 万 | ~150 B | ~9 MB |
| `ai_suggestion` | 1 万 | ~300 B | ~3 MB |
| `engineer_assessment_log` | 1 万 | ~300 B | ~3 MB |
| `sys_user_audit_log` / `ticket_attachment` / `sys_notification` | 按业务量增长 | — | 暂估 < 10 MB |
| 其他 | — | — | < 1 MB |

含索引总容量约 50 MB/年，单机 MySQL 完全够用，不需要分库分表——这也是"不引入课外技术"的依据之一。

---

## 9. 初始化数据规划（`seed.sql`）

8 张基础表每张不少于 10 条，3 张扩展表初始为空、由运行时操作产生数据；实际规划如下，且刻意覆盖各种状态，保证演示时不缺素材：

| 表 | 条数 | 覆盖场景 |
|---|---|---|
| `sys_user` | 16 | 4 个提交人（其中 1 个禁用）、10 个工程师、2 个调度员 |
| `ticket_category` | 10 | 空调、水电、网络、门锁、桌椅、投影、电梯、保洁、消防、其他 |
| `engineer` | 10 | 含 1 名离岗、1 名满负荷（用于演示派单被拒） |
| `engineer_assessment_log` | 10 | 每位工程师 1 条能力评估留痕，含能力等级/评分/年限前后值 |
| `ticket` | 15 | 5 种状态各有分布：CLOSED 9、PROCESSING 3、ASSIGNED 1、AI_SUGGESTED 1、SUBMITTED 1；含返工、低置信度和空建议场景 |
| `ticket_record` | 52 | 每张工单 2–4 条，含提交、派单、驳回、返工、关闭等记录 |
| `ticket_status_log` | 78 | 完整时间线，含驳回、返工、回收、关闭等流转 |
| `ai_suggestion` | 15 | 11 条采纳、3 条驳回（带原因）、1 条空建议（引擎降级场景） |
| `sys_user_audit_log` | 0 | 运行时注册审核、账号变更产生 |
| `ticket_attachment` | 0 | 运行时上传报修附件或处理结果图片产生 |
| `sys_notification` | 0 | 运行时派单、审核、超时预警等事件产生 |

统计数据可直接由这批数据算出，`business-flow-record.md` 中的统计截图与之一致。

**演示账号（全部为模拟数据）：**

| 账号 | 密码 | 角色 | 用途 |
|---|---|---|---|
| `reporter01` | `Test@1234` | 提交人 | 主流程演示 |
| `engineer01` | `Test@1234` | 工程师 | 接单、处理 |
| `dispatcher01` | `Test@1234` | 调度员 | 采纳/驳回/派单 |
| `engineer02` | `Test@1234` | 工程师 | 越权演示（用 engineer01 的工单 id 调接口） |

> 密码在库中为 BCrypt 哈希，`seed.sql` 里存的是哈希值而非明文；上述明文仅出现在本文档，供演示使用。

---

## 10. 文档与脚本一致性

- `database/schema.sql` 必须能在空库一次执行成功，包含 `DROP TABLE IF EXISTS` 与建表、索引、外键。
- `database/seed.sql` 依赖 `schema.sql`，执行顺序不可颠倒。
- 本文档与两个脚本同源，**改字段必须三处一起改**，提交前用 `git diff` 核对。
- 表结构变更后，`docs/api-doc/` 中涉及该字段的响应示例需同步更新。
