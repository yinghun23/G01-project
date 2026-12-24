# 业务流程与测试记录

> 项目：G01/T09 智能工单分派助手  
> 记录日期：2026-12-24  
> 环境：JDK 21、Spring Boot 3.3.5、MySQL 8.0（腾讯云）、Maven 3.9、Newman/Apifox  
> 测试集合：`docs/api-test/G01-ALL-API.postman_collection.json`（94 个请求，顺序 C → A → B → 第 04 组新特性）  
> 最近一次接口测试：**94 / 94 请求通过，120 / 120 断言通过，0 失败**

---

## 1. 测试数据（seed）

数据库使用 `database/schema.sql` + `database/seed.sql`，共 11 张表（8 张基础表 + 3 张 3.0 扩展表）：

| 表 | 行数 | 关键测试数据 |
|---|---|---|
| `sys_user` | 16 | `dispatcher01`(id=1)、`engineer01` 张工(userId=2)、`engineer02` 王工(userId=3)、`reporter01` 赵同学(userId=6)、`reporter02` 钱同学(userId=7) 等 |
| `ticket_category` | 10 | 空调制冷、水电照明、网络通信…… |
| `engineer` | 10 | 张工 capacity=5/load=2；王工 capacity=2/load=2（满负荷）；陈工 onDuty=0（离岗）；刘工 load=0 |
| `engineer_assessment_log` | 10 | 每位工程师 1 条评估留痕 |
| `ticket` | 15 | 10 号 ASSIGNED（张工）；11、12、13 号 PROCESSING；14 号 AI_SUGGESTED（低置信）；15 号 SUBMITTED（建议引擎降级示例） |
| `ticket_record` | 52 | 包含提交、派单、处理、验收等记录 |
| `ticket_status_log` | 78 | 完整的 5 状态流转时间线 |
| `ai_suggestion` | 15 | 11 条已采纳、3 条驳回、1 条空建议（降级） |
| `sys_user_audit_log` | 0 | 运行时注册审核、账号变更产生 |
| `ticket_attachment` | 0 | 运行时上传报修附件或处理结果图片产生 |
| `sys_notification` | 0 | 运行时派单、审核、超时预警等事件产生 |

演示账号密码均为 `Test@1234`（库中为 BCrypt 哈希）。

---

## 2. 主流程（正常路径）

操作顺序对应全量集合中的 **03-B · 工单写流程**（主流程步骤 10–19）：

| 步骤 | 请求 | 预期 / 实测结果 |
|---|---|---|
| 1 | `POST /api/tickets/submit`（reporter01，body 带唯一 `requestId`） | 200，返回新工单 id；状态 `SUBMITTED → AI_SUGGESTED` |
| 2 | 用同一个 `requestId` 再提交一次 | 200，返回**同一个工单 id**（幂等回放，不重复建单、不重复生成建议） |
| 3 | `GET /api/tickets/{id}`（dispatcher01） | `status = AI_SUGGESTED` |
| 4 | `POST /api/tickets/{id}/assign`，`engineerId=2`（张工） | 200，状态 `AI_SUGGESTED → ASSIGNED`，`assigneeName=张工` |
| 5 | `POST /api/tickets/{id}/accept`（engineer01） | 200，`ASSIGNED → PROCESSING` |
| 6 | `POST /api/tickets/{id}/records`（engineer01） | 200，追加处理记录 |
| 7 | `POST /api/tickets/{id}/finish`（engineer01） | 200，写 `finish_time`，仍为 `PROCESSING` |
| 8 | `POST /api/tickets/{id}/verify`（reporter01） | 200，`PROCESSING → CLOSED` |
| 9 | 再次查看详情 | `status = CLOSED`，`closeTime` 非空；处理记录包含 `SUBMIT`、`ASSIGN`、`APPEND_RECORD`、`SUBMIT_RESULT`、`ACCEPTANCE_PASS`；`SUBMIT` 只有一条（证明重复提交没有产生重复记录） |

状态日志由后端在每次流转时写入，包含 `from_status / to_status / operator_id / operator_role / remark / create_time`。

---

## 3. 异常流程与校验

| 场景 | 请求 / 数据 | 预期 / 实测 |
|---|---|---|
| 终态再次接单 | `POST /api/tickets/{已关闭}/{accept}`（engineer01） | 400 `终态 CLOSED 不允许再流转` |
| 终态再次派单 | 对已强制关闭的 15 号工单执行 `assign` | 400，状态机拒绝 |
| 驳回 AI 建议 | `POST /api/tickets/14/reject`，reason 必填 | 200，14 号回到 `SUBMITTED`，建议记录 `adopted=0` 并保存驳回原因 |
| 回收订单 RECALL | `POST /api/tickets/10/recall`，reason 必填 | 200，10 号 `ASSIGNED → SUBMITTED`，`assignee_id/assign_time/accept_time/finish_time` 清空 |
| 回收后重新派单 | `POST /api/tickets/10/assign`，`engineerId=2` | 200，重新回到 `ASSIGNED`，处理人张工 |
| 验收不通过（返工） | `POST /api/tickets/12/rework`（reporter01） | 200，仍为 `PROCESSING`，`rework_count + 1` |
| 调度员强制关闭 | `POST /api/tickets/15/close`，reason 必填 | 200，`CLOSED` |
| 派单给满载工程师 | 对 14 号执行 `assign`，`engineerId=3`（王工 2/2） | 400 `目标工程师已满载（2/2），无法派单` |
| 派单给离岗工程师 | 对 14 号执行 `assign`，`engineerId=5`（陈工 onDuty=0） | 400 `目标工程师当前不在岗，无法派单` |
| 派单给不存在的工程师 | `engineerId=9999` | 400 `目标工程师不存在：9999` |
| 非法状态筛选 | `GET /api/tickets?status=NOT_A_STATUS` | 400（参数校验拒绝） |

相关处理记录/状态日志在对应请求之后可立即通过 `GET /api/tickets/{id}/records`、`/status-logs` 查到（例如 10 号的 `RECALL` 记录、15 号关闭后的 `FORCE_CLOSE` 日志）。

---

## 4. 越权与角色校验

| 场景 | 请求 | 预期 / 实测 |
|---|---|---|
| 非被派工程师接单 | engineer02（王工）× `POST /api/tickets/10/accept`（10 号派给张工） | 403 `该工单未派给你，无权执行「ACCEPT」` |
| 非提交人验收 | reporter01 × `POST /api/tickets/11/verify`（11 号提交人钱同学） | 403 `只有提交人本人可以验收该工单` |
| 工程师调用建议预览 | engineer01 × `POST /api/ai/suggest` | 403 |
| 提交人访问统计 | reporter01 × `GET /api/stats/overview` | 403 |
| 提交人新增分类 | reporter01 × `POST /api/categories` | 403 |
| 提交人查看他人工单详情 | reporter01 × `GET /api/tickets/2` | 200，但仅返回简略信息：`fullDetail=false`，无 `description`、电话、处理记录、状态日志、AI 建议 |
| 工程师修改能力评估 | engineer01 × `PUT /api/engineers/1/assessment` | 403 |
| 调度员评分越界 | `PUT /api/engineers/1/assessment`，`assessmentScore=6` | 400 `评价分不能大于 5` |
| 未登录访问受保护接口 | 不带 token 访问 `/api/categories` | 401 |

---

## 5. 统计结果（seed 初始数据）

| 接口 | 结果 |
|---|---|
| `GET /api/stats/overview` | `totalTickets=15`，`statusCounts`: SUBMITTED=1、AI_SUGGESTED=1、ASSIGNED=1、PROCESSING=3、CLOSED=9，`overdueCount=5` |
| `GET /api/stats/adoption` | `totalCount=15`，`adoptedCount=11`，`adoptionRate=73.33`，`rejectedCount=4`，`rejectionRate=26.67`，`groups.length=10`；空调制冷分类 total=4 / adopted=3 / adoptionRate=75 |
| `GET /api/stats/duration` | `closedCount=9`，`avgMinutes=211.22`，`groups.length=10` |

统计 SQL（`backend/src/main/resources/mapper/StatsMapper.xml`）使用 `GROUP BY` 聚合；工单列表/详情使用 `TicketQueryMapper.xml` 多表 JOIN 一次返回，避免 N+1。以上数字与 `seed.sql` 一致，也是全量集合中 C 部分的断言值。

---

## 6. 幂等、并发与工程师负载

| 机制 | 实现 | 验证结果 |
|---|---|---|
| 重复提交幂等 | `ticket.request_id` 唯一索引；重复提交先查 `request_id` 回放首次结果，不重复生成建议 | 同一 `requestId` 连续提交两次返回同一工单 id；处理记录只有一条 `SUBMIT` |
| 乐观锁 | `ticket.version` CAS：`UPDATE ... WHERE id=? AND version=?`，影响行数为 0 抛冲突 | `TicketWriteServiceTest` 覆盖「读出旧版本后并发更新被拒」 |
| 事务 | `TicketWriteFacadeImpl` 的 `submitAndSuggest`、`write`、`adopt`、`reject` 都标注 `@Transactional(rollbackFor = Exception.class)` | 见第 7 节 |
| 工程师负载 | 采纳/派单 +1；回收、验收关闭、强制关闭 -1；SQL `GREATEST(current_load + delta, 0)` | 回收 10 号张工 2→1，重派后 1→2；主流程派单 +1、验收关闭 -1 |
| 派单前校验 | 目标工程师必须存在、在岗、`current_load < capacity` | 满载/离岗/不存在工程师均 400 |

---

## 7. 事务与回滚场景

- **提交工单**：`submitAndSuggest` 在同一事务里完成「插入工单 → 生成并插入 AI 建议 → 写入 AI_SUGGESTED 状态日志/处理记录 → 推进状态」。其中任何一步抛异常（例如建议引擎异常、数据库写入失败）都会整体回滚，不会出现「工单已建但没有建议」或「状态停在中间态」的半成品。
- **采纳/驳回建议**：`adopt` 在一个事务内同时完成「更新 `ai_suggestion`（采纳/驳回）→ 更新工单状态/处理人 → 写状态日志/处理记录 → 调整负载」；`reject` 同理。任一环节失败，建议记录和工单状态一起回滚。
- **其他写操作**：接单、提交结果、追加记录、验收/返工、回收、强制关闭都在同一事务内更新工单（含版本 CAS）、状态日志、处理记录和工程师负载。
- 业务异常由 `GlobalExceptionHandler` 统一转成 `Result`（400/401/403/404）；非法流转、归属校验、参数校验都不会破坏数据。

> 说明：本次验证通过业务异常路径（非法流转、越权、乐观锁冲突、满载/离岗校验）检查了事务内的前置校验逻辑。数据库级故障注入（如强制让建议表插入失败）未在课程环境执行，回滚能力由 Spring 声明式事务保证，`TicketWriteFacadeImpl` 的事务边界与异常传播路径可在代码中直接核对。

---

## 8. 工程师负载校准 SQL（运维）

`current_load` 是冗余计数器，正常由业务事务维护；如怀疑不一致，可用下面的 SQL 按 `assignee_id` 与未结束状态重算：

```sql
UPDATE engineer e
SET current_load = (
    SELECT COUNT(*)
    FROM ticket t
    WHERE t.assignee_id = e.user_id
      AND t.status IN ('ASSIGNED', 'PROCESSING')
);
```

执行后用 `GET /api/engineers` 或 `SELECT id, name, capacity, current_load FROM engineer;` 核对。

---

## 9. 单元测试

```bash
cd backend
mvn test
```

最近一次结果：

```
Tests run: 29, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

覆盖的测试类：

- `TicketWriteServiceTest`：5 状态主流程、驳回/返工/强关异常分支、幂等、越权、归属校验、工程师负载、派单在岗/满载校验、乐观锁、处理记录（回收由接口测试覆盖）
- `RuleDispatchAdvisorTest`：建议引擎分类/候选打分
- `SuggestionServiceTest`：建议生成、采纳、驳回、降级
- `CPartApiIntegrationTest`：查询/统计/建议接口集成测试（H2 内存库）
- `SuggestionPersistenceIntegrationTest`：建议持久化集成测试

> 集成测试使用 `backend/src/test/resources/application-h2.yml` 的 H2 内存库，不会连接或修改云数据库。

---

## 10. 复现步骤

1. 恢复数据库：`mysql -u root -p < database/schema.sql` 然后执行 `database/seed.sql`
2. 启动后端（默认 `dev` profile，环境变量见根目录 README / `backend/README.md`）
3. 在 Apifox 或 Postman 导入 `docs/api-test/G01-ALL-API.postman_collection.json`
4. Apifox 运行前关闭「自动化测试」的响应校验（负向用例返回 400/401/403 属于预期）
5. 按集合内顺序 **01 C → 02 A → 03 B → 04 新特性** 运行，得到 94 / 94 通过、120 / 120 断言通过
6. 如需再次运行，先重复第 1 步恢复 seed 数据

---

## 11. 3.0 扩展功能验证补充

- 第 04 组接口测试共 21 个请求，覆盖能力评估、账号审核与管理、站内通知、工单附件、验收评分、调度员编辑和 CSV 报表导出；全量回归中全部通过。
- 验收/评分仅允许提交人本人操作；调度员调用验收或返工接口返回 403。
- 工程师提交处理结果时可选择上传现场图片，图片通过附件接口写入 `ticket_attachment`；附件读取和删除按归属人与调度员范围校验。
- 3.0 前端为 Vue 3 + Vite 三端界面；AI 建议在同义词归一化后对“上不了网”“空调不凉”等口语描述也能命中对应分类。
