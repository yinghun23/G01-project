# 小组任务交接单（G01 · T09 智能工单分派助手）

## 共同约定

- 仓库：`https://github.com/yinghun23/G01-project`
- 每人一个分支，**不直接推 main**：
  - A：`feature/auth`
  - B：`feature/ticket`
  - C：`feature/ai-stats`
- 提交前先设置**自己的** Git 身份：`git config user.name` / `git config user.email`
- 每个功能一次小提交，提交信息用 `feat(模块): 描述` 格式
- 不删除、不修改别人负责的类；需要公共能力找 A 加
- 合并由 A 执行，合并前先 rebase main

## 公共能力（已由 A 提供，直接用）

| 能力 | 位置 | 用法 |
|---|---|---|
| 统一响应 | `common.result.Result` | `Result.ok(data)` / `Result.fail(...)` |
| 分页参数/结果 | `common.page.PageQuery`、`common.result.PageResult` | Controller 加 `@Valid PageQuery query` |
| 业务异常 | `common.exception.BizException` | `throw new BizException(400, "原因")` |
| 全局异常 | `common.exception.GlobalExceptionHandler` | 已注册，无需处理 |
| 当前登录用户 | `security.UserContext` | `UserContext.getUserId()` / `getRole()` |
| 角色注解 | `security.RequireRole` | 方法或类上加 `@RequireRole(RoleCode.DISPATCHER)` |
| 角色枚举 | `security.RoleCode` | `REPORTER` / `ENGINEER` / `DISPATCHER` |
| 越权校验 | `security.DataOwnerChecker` | `checkOwner(ownerId, "查看该工单")` |
| 分页插件、乐观锁插件 | `config.MybatisPlusConfig` | 已注册 |

## B：工单主流程

| 项 | 内容 |
|---|---|
| 分支 | `feature/ticket` |
| 包 | `com.g01.ticket.modules.ticket` |
| 类 | `TicketStatus`、`TicketOperation`、`TicketStateMachine`、`IllegalTransitionException`、`TicketServiceImpl`、`TicketController`、相关 Entity / Mapper / DTO |
| 状态模型 | 5 态：`SUBMITTED` → `AI_SUGGESTED` → `ASSIGNED` → `PROCESSING` → `CLOSED`（以 B 已上传的状态机为准，A 的文档已同步） |
| 角色 | 必须用 A 的 `RoleCode`，删除自建的 `TicketRole`（ADMIN 并入 DISPATCHER） |
| 接口 | 提交、采纳建议、驳回建议、人工派单、接单、提交处理结果、验收、强制关闭、追加处理记录（约 9 个写接口） |
| 表 | `ticket`、`ticket_record`、`ticket_status_log` |
| 必做 | 状态日志每次流转一条；非法流转抛 400；乐观锁；`request_id` 幂等；多表写入用 `@Transactional` |
| 当前问题 | 已上传的 5 个文件在 `backend/工单状态机/`，**位置和包名都不对**，需要移入源码目录并改包名后重新提交 |

## C：建议引擎 + 查询统计 + 数据

| 项 | 内容 |
|---|---|
| 分支 | `feature/ai-stats` |
| 包 | `com.g01.ticket.modules.ai`、`modules.stats`、`modules.ticket.query` |
| 类 | `DispatchAdvisor` 实现、`AiSuggestion` 相关、`TicketQueryController`、`TicketDetailVO`、`TicketMapper.xml`、`StatsMapper.xml` |
| 接口 | 工单分页（多条件）、详情（联表 VO）、我的工单、状态日志、处理记录、建议预览、建议查询、统计 3 个（约 10 个） |
| 表 | `ai_suggestion`（读/写建议）、全部 `seed.sql` 业务数据 |
| 必做 | 采纳率/平均处理时长/驳回率 3 条 SQL（`GROUP BY`）；详情用一条 join，禁止 N+1；seed 覆盖全部 8 张表且每张 ≥10 条 |
| 云数据库 | 实例已建好，由 C 维护；连接信息只在群里，不写入仓库；验收标准：三人可连，分类表 10 行 |

## 时间线

| 时间 | A | B | C |
|---|---|---|---|
| 第 1 周 | 测试集合、接口文档、合并 | 状态机修正 + 写接口 | 查询 + 统计 + seed |
| 第 2 周 | 合并 + 联调 + 修文档 | 联调 | 联调 |
| 第 3 周 | 冻结、打 tag、报告、视频 | 答辩准备 | 答辩准备 |

## 验收（每次合并前）

```powershell
git checkout feature/xxx
git pull --rebase origin main
mvn -f backend/pom.xml clean package -DskipTests
# 启动后至少跑一遍自己的接口
```

A 合并后必须保证 `main` 能编译、能启动。
