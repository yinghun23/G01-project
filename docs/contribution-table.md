# 组件与任务分工表

> 提交数按 `git shortlog -sne main` 统计（合并提交也计入作者），统计截至提交 `0e5f62b`；本次文档同步提交不计入该静态数字。
> 截止日期：提交冻结（打 tag）前。

## 角色分工

| 成员 | 角色 | 负责模块 | 主要类 / 文件 | 接口数 | 提交数 |
|---|---|---|---|---|---|
| 熊浩珺（A，组长，yinghun / yinghun23） | 认证与权限 + 主数据 + 基础设施 + 3.0 扩展支撑 | `common`、`config`、`security`、`modules/auth`、`modules/master`、`modules/notify`、`modules/export`、`modules/system`、`modules/ticket/attachment`、`database`、`docs` | `JwtUtil`、`JwtInterceptor`、`UserContext`、`RequireRole`、`AuthServiceImpl`、`UserAuditController`、`UserManageController`、`NotificationController`、`ExportController`、`TicketAttachmentController`、`CategoryServiceImpl`、`EngineerServiceImpl`、`EngineerAssessmentServiceImpl`、`HealthController`、`GlobalExceptionHandler`、`Result` | 34 | 34 |
| 袁烽（B，Duke721） | 工单主流程 | `modules/ticket/write`（状态机、写接口、持久化） | `TicketStatus`、`TicketOperation`、`TicketStateMachine`、`TicketWriteService`、`TicketWriteFacadeImpl`、`TicketWriteController`、`TicketWriteStore`、`MyBatisTicketWriteStore` | 13 | 4 |
| 唐睿（C，wohuiainikilo） | 分派建议 + 查询统计 + 数据 | `modules/ai`、`modules/stats`、`modules/ticket/query`、`resources/mapper` | `RuleDispatchAdvisor`、`CandidateScorer`、`SuggestionServiceImpl`、`SuggestionController`、`TicketQueryController`、`TicketQueryServiceImpl`、`StatsController`、`StatsServiceImpl`、`StatsMapper.xml` | 10 | 8 |

## 共同事项

| 事项 | 负责人 | 说明 |
|---|---|---|
| Git 仓库与协作者 | 熊浩珺 | 仓库 `yinghun23/G01-project`，袁烽、唐睿已加 Write |
| 分支管理 | 熊浩珺 | `feature/auth` / `feature/ticket` / `feature/ai-stats`，合并由熊浩珺执行 |
| 云数据库 | 唐睿 | 实例已建好，熊浩珺已验收连接；连接信息见群，**不写入仓库** |
| Knife4j / 接口文档 | 熊浩珺 | `docs/api-doc/`（`openapi-full.json`） |
| 测试集合 | 熊浩珺 | `docs/api-test/` |
| 需求与数据库文档 | 熊浩珺 | `docs/requirements.md`、`docs/database-design.md` |
| 贡献表与本说明 | 熊浩珺 | 本文件 |
| AI 使用说明 | 全体 | `docs/ai-usage-statement.md` |
| 打 tag | 熊浩珺 | `v1.0-submit`，冻结后不再改 main |

## 关键提交记录（节选）

| 提交 | 作者 | 内容 |
|---|---|---|
| `c685362` | yinghun23 | Initial commit（README） |
| `f6c26f6` | yinghun | 导入后端框架与数据库脚本（A） |
| `2495f62` | Duke721 | Add files via upload（B 的状态机文件，**已在 main 撤销**） |
| `947d191` | yinghun | docs: 状态机对齐 5 状态，补充测试集合、接口文档与分工文档 |
| `49c38fc` | yinghun | revert: 移除位置错误的状态机文件，由 B 在 feature/ticket 重新提交 |
| `b40e831` | yinghun | merge: C 查询统计与建议引擎（feature/ai-stats） |
| `30a201a` | yinghun | merge: B 工单写流程（feature/ticket） |
| `8a80d20` | yinghun | fix(ticket): 写流程补充数据归属校验，防止越权操作他人单据 |
| `d48b7fe` | yinghun | feat: 补全前端静态页面与 docker compose 三服务；提交工单返回工单 id |
| `b5370ba` | yinghun | feat(backend): 整合回收订单 RECALL、工程师能力评估等后端改动 |
| `05f9b6f` | yinghun | fix(ticket): 修复提交幂等、工程师负载不更新、T1/T8/T10 处理记录缺行 |
| `eab5a19` | yinghun | docs(api): 导出全量 OpenAPI（35 条路径） |
| `256ed17` | yinghun | fix(ticket): 派单/采纳前校验目标工程师存在、在岗且未满载 |
| `e839c5d` | yinghun | docs: 贡献表 A/B/C 改为熊浩珺/袁烽/唐睿，并更新主要类、接口数与提交数 |
| `7356a87` | yinghun | fix(common): 请求方法不支持/参数类型错误返回 400，不再落到系统异常 500 |
| `0e5f62b` | yinghun | feat: 优化 AI 分派建议的同义表达与过期提示 |

> 说明：袁烽（B）的状态机初版误放在 `backend/工单状态机/`、包名 `modules.ticket`，不在源码目录内、不参与编译，已在 main 上 revert；后续在 `feature/ticket` 分支按正确包名重新提交并已合并。
> 后续 3.0 集成与交付整理提交见 `git log`；本表重点保留早期关键修复记录。

## 提交数统计（截至 `0e5f62b`）

| 成员 | Git 作者 | 提交数 |
|---|---|---|
| 熊浩珺 | `yinghun`（33）+ `yinghun23`（1） | 34 |
| 袁烽 | `Duke721` | 4 |
| 唐睿 | `wohuiainikilo` | 8 |

> 口径：`git shortlog -sne main`（含合并提交），统计截至提交 `0e5f62b`。
> Vue3 前端已在 main 中；本次文档同步提交未重复计入。

## 统计口径

```powershell
git shortlog -sne main
git log --author="姓名" --oneline | Measure-Object
```

以冻结时的 `main` + 已合并分支为准，未合并的分支不计入。
