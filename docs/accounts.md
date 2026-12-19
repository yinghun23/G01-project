# 演示账号清单（工程师 / 调度员）

> 数据库：`gz-cdb-4lpay8vd.sql.tencentcdb.com:24687 / g01_ticket`（云数据库）
> **密码统一：`Test@1234`**（16 个 `sys_user` 账号的 BCrypt 哈希完全一致，与登录页「演示账号」提示一致）
> 状态均为 `status=1`（启用）。工程师档案由 `engineer.user_id` 关联 `sys_user.id`。

## 调度员（DISPATCHER，2 个）

| 用户名 | 姓名 | 部门 | 可用功能 |
|---|---|---|---|
| `dispatcher01` | 李调度 | 后勤保障中心 | 采纳/驳回建议、人工派单、**回收订单**、强制关闭、统计看板、主数据、验收 |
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
