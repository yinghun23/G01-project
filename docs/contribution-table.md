# 组件与任务分工表

> 提交前用 `git shortlog -sne --all` 的真实数字替换"提交数"一列。
> 截止日期：提交冻结（打 tag）前。

## 角色分工

| 成员 | 角色 | 负责模块 | 主要类 / 文件 | 接口数 | 提交数 |
|---|---|---|---|---|---|
| A（组长，yinghun / yinghun23） | 认证与权限 + 主数据 + 基础设施 | `common`、`config`、`security`、`modules/auth`、`modules/master`、`modules/system`、`database/schema.sql`、`docs` | `JwtUtil`、`JwtInterceptor`、`UserContext`、`RequireRole`、`DataOwnerChecker`、`AuthServiceImpl`、`CategoryServiceImpl`、`EngineerServiceImpl`、`GlobalExceptionHandler`、`Result` | 14 | 待填 |
| B（Duke721） | 工单主流程 | `modules/ticket`（状态机、写接口） | `TicketStatus`、`TicketOperation`、`TicketStateMachine`、`TicketServiceImpl`、`TicketController` | 9 | 待填 |
| C（待补） | 分派建议 + 查询统计 + 数据 | `modules/ai`、`modules/stats`、`modules/ticket/query`、`resources/mapper` | `DispatchAdvisor`、`RuleDispatchAdvisor`、`TicketQueryController`、`StatsMapper.xml` | 10 | 待填 |

## 共同事项

| 事项 | 负责人 | 说明 |
|---|---|---|
| Git 仓库与协作者 | A | 仓库 `yinghun23/G01-project`，B、C 已加 Write |
| 分支管理 | A | `feature/auth` / `feature/ticket` / `feature/ai-stats`，合并由 A 执行 |
| 云数据库 | C | 实例已建好，A 已验收连接；连接信息见群，**不写入仓库** |
| Knife4j / 接口文档 | A | `docs/api-doc/` |
| 测试集合 | A | `docs/api-test/` |
| 需求与数据库文档 | A | `docs/requirements.md`、`docs/database-design.md` |
| 贡献表与本说明 | A | 本文件 |
| AI 使用说明 | 全体 | `docs/ai-usage-statement.md` |
| 打 tag | A | `v1.0-submit`，冻结后不再改 main |

## 提交记录（截至填写时）

| 提交 | 作者 | 内容 |
|---|---|---|
| `c685362` | yinghun23 | Initial commit（README） |
| `f6c26f6` | yinghun | 导入后端框架与数据库脚本（A） |
| `2495f62` | Duke721 | Add files via upload（B 的状态机文件，**已在 main 撤销**） |
| `947d191` | yinghun | docs: 状态机对齐 5 状态，补充测试集合、接口文档与分工文档 |
| `49c38fc` | yinghun | revert: 移除位置错误的状态机文件，由 B 在 feature/ticket 重新提交 |

> 说明：B 的状态机初版误放在 `backend/工单状态机/`、包名 `modules.ticket`，不在源码目录内、不参与编译，已在 main 上 revert。B 需在 `feature/ticket` 分支按 `backend/src/main/java/com/g01/ticket/modules/ticket/` 和正确包名重新提交。

## 统计口径

```powershell
git shortlog -sne --all
git log --author="姓名" --oneline | Measure-Object
```

以冻结时的 `main` + 已合并分支为准，未合并的分支不计入。
