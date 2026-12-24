# 演示账号清单（工程师 / 调度员）

> 数据库：`gz-cdb-4lpay8vd.sql.tencentcdb.com:24687 / g01_ticket`（云数据库）
> **密码统一：`Test@1234`**（16 个 `sys_user` 账号的 BCrypt 哈希完全一致，与登录页「演示账号」提示一致）
> 账号状态以 `sys_user.status` 为准；其中 `reporter03` 为禁用演示账号，`engineer04` 已启用但在岗状态为离岗。工程师档案由 `engineer.user_id` 关联 `sys_user.id`。

## 调度员（DISPATCHER，2 个）

| 用户名 | 姓名 | 部门 | 可用功能 |
|---|---|---|---|
| `dispatcher01` | 李调度 | 后勤保障中心 | 采纳/驳回建议、人工派单、**回收订单**、强制关闭、统计看板、主数据 |
| `dispatcher02` | 何调度 | 后勤保障中心 | 同上 |

## 工程师（ENGINEER，10 个）

| 用户名 | 姓名 | 工程师档案 id | 组别 | 技能标签 | 容量 | 当前负载 | 在岗 |
|---|---|---|---|---|---|---|---|
| `engineer01` | 张工 | 1 | 制冷组 | AC,ELEC | 5 | 2 | 是 |
| `engineer02` | 王工 | 2 | 水电组 | ELEC,AC,DESK | 2 | 2 | 是 |
| `engineer03` | 刘工 | 3 | 网络组 | NET,PROJ | 4 | 0 | 是 |
| `engineer04` | 陈工 | 4 | 综合组 | LOCK,DESK,CLEAN | 5 | 0 | 否 |
| `engineer05` | 李工 | 5 | 网络组 | NET,PROJ | 5 | 0 | 是 |
| `engineer06` | 赵工 | 6 | 制冷组 | AC,ELEC | 5 | 0 | 是 |
| `engineer07` | 周工 | 7 | 综合组 | LOCK,DESK,CLEAN | 5 | 0 | 是 |
| `engineer08` | 吴工 | 8 | 综合组 | ELEV,FIRE | 5 | 0 | 是 |
| `engineer09` | 郑工 | 9 | 制冷组 | AC,ELEC,OTHER | 5 | 0 | 是 |
| `engineer10` | 孙工 | 10 | 网络组 | NET,DESK,OTHER | 5 | 0 | 是 |

说明：
- `engineer04`（陈工）此前 `status=0` 被禁用，现已启用，可正常登录；`on_duty=0`（不在岗）保留，用于演示派单时「在岗且未满负荷」的过滤规则，不会被自动派单。
- 派单接口传的是 `sys_user.id`（即上表的用户 id），不是工程师档案 id。
- 「我的任务」页以当前登录账号的 `sys_user.id` 匹配 `ticket.assignee_id`。

## 附：提交人演示账号（REPORTER，4 个）

`reporter01` 赵同学、`reporter02` 钱同学、`reporter03` 孙同学（`status=0` 禁用，用于演示禁用账号）、`reporter04` 周同学，密码同为 `Test@1234`。

## 能力评估模块（本次新增）

- 工程师登录后左侧「我的能力档案」：能力等级、从业年限、技能、调度员评语、历史验收评分、累计接单/已完成/进行中、评估留痕时间线（只读）。
- 调度员在「主数据 → 工程师档案」点「能力评估」：可改能力等级（初级/中级/高级/专家）、从业年限、技能编码、能力评价分（0-5）、评语，并查看历史评估记录；每次改动写入 `engineer_assessment_log`（前后值 + 操作人 + 摘要）。
- 能力评价分参与 AI 候选打分（权重 20%），改分数会立即改变候选排序与综合得分；AI 建议卡片候选表新增「能力等级 / 能力评价」两列。
- 接口：`GET /api/engineers/me`（仅工程师）、`GET /api/engineers/{id}/assessments`（调度员全部 / 工程师仅自己）、`PUT /api/engineers/{id}/assessment`（仅调度员）。

## 回收订单（本次新增）

调度员在工单详情可对 `ASSIGNED`（已派单）/ `PROCESSING`（处理中）执行「回收订单」：
`ASSIGNED/PROCESSING → SUBMITTED`，清空 `assignee_id` 与派单/接单/完成时间，原因必填，
并写入 `ticket_status_log`（含操作码与原因）与 `ticket_record`（`action=RECALL`，前端显示「回收订单」）。
回收后工单重新进入待派单池，可再次人工派单；与「强制关闭」（终态 CLOSED）区分。
接口：`POST /api/tickets/{id}/recall`。

## 工程师注册审核（本次新增）

- 注册页可选「提交人」（直接启用）或「工程师」；工程师注册后 `sys_user.status=2` 待审核，登录返回 403「账号待审核」，登录页显示「账号待审核」提示。
- 调度员左侧「账号审核」页：待审核列表状态显示「待审核」标签，可「通过」（可选填班组/技能/初始能力等级，通过后自动建立工程师档案进入 AI 候选池）或「拒绝」（账号禁用，可填原因）；「审核记录」tab 查看 `sys_user_audit_log` 留痕。
- 接口（仅调度员）：`GET /api/users/pending`、`POST /api/users/{id}/approve`、`POST /api/users/{id}/reject`、`GET /api/users/audit-logs`。
- 演示账号：`eng_audit01`（已通过）、`eng_audit02`（已拒绝）、`eng_audit03`（保留待审核，用于界面演示），密码均为 `Test@1234`。

## 通知、评分与附件（本次新增）

- 站内通知：顶栏铃铛显示未读角标（30 秒轮询），抽屉可查看消息、单条/全部已读，点击带工单的消息直接跳详情。派单、完工待验收、验收/返工、回收、强制关闭、新工单、注册待审核、审核结果都会自动产生消息；定时任务按 `ticket_category.sla_hours` 每分钟扫描超时未关闭工单，给调度员与处理人发「工单超时预警」，同一工单 24 小时内去重。接口：`/api/notifications`、`/unread-count`、`/{id}/read`、`/read-all`。
- 验收评分闭环：提交人验收时打 1-5 分，写入 `ticket.score` 并按该工程师所有已评分工单重算 `engineer.avg_score`，AI 候选打分（历史评分权重）随真实表现变化。接口：`POST /api/tickets/{id}/verify` 增加可选 `score`。
- 工单附件：提交页可暂存现场照片/文件，提交后自动上传；工程师提交处理结果时也可在弹窗中选择上传现场图片；详情页可预览图片、下载、追加上传与删除（上传者或调度员）；本地磁盘存 UUID 文件名，经 JWT 与工单归属校验后按 blob 返回。接口：`/api/tickets/{ticketId}/attachments` 的 GET/POST、`/{attachmentId}` 的 GET/DELETE。

## 账号管理与报表导出（本次新增）

- 调度员左侧「账号管理」：全部账号列表（关键词/状态/角色筛选），可启用/禁用、改角色、重置密码；改为工程师时自动补建工程师档案；不能操作自己或待审核账号，且保护最后一个启用中的调度员。每次变更写入 `sys_user_audit_log` 并给本人发站内通知，「变更留痕」tab 可查。接口：`GET /api/users`、`PUT /api/users/{id}`。
- 所有角色可在顶栏用户下拉点「修改密码」，校验原密码后更新，写留痕。接口：`POST /api/auth/password`。
- 报表导出：调度员在「工单调度」点「导出 CSV」按当前筛选导出工单明细（含 AI 置信度、验收评分、SLA 超时判定等 19 列），在「统计看板」点「导出报表 CSV」导出概览/采纳率/平均处理时长三段汇总。CSV 为 UTF-8 BOM，Excel 双击可直接打开。接口：`GET /api/exports/tickets`、`GET /api/exports/stats`（单次最多 5000 条）。
- 当前最终全量接口以 `docs/api-doc/openapi-full.json`（50 条路径 / 57 个操作）为准；`openapi.json`、`openapi-c.json` 是早期分支快照。测试集合以 `G01-ALL-API.postman_collection.json`（94 个请求、120 个断言）为准。
