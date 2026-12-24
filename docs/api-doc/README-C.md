# C 接口导出（补充）

本文件保留 C 分支的阶段导出说明；最终全量接口文档以 `openapi-full.json` 为准（50 条路径 / 57 个操作）。

## 文件

| 文件 | 说明 |
|---|---|
| `openapi-c.json` | 从运行中的 `feature/ai-stats` 服务 `GET /v3/api-docs` 导出（OpenAPI 3.0.1），共 21 条 path / 24 个操作，包含当前分支的 A + C 接口 |

## C 负责的 10 个接口

| 模块 | 方法 | 路径 | 角色 |
|---|---|---|---|
| 工单查询 | GET | `/api/tickets` | 提交人 / 工程师 / 调度员（按角色限定数据范围） |
| 工单查询 | GET | `/api/tickets/mine` | 提交人 / 工程师 |
| 工单查询 | GET | `/api/tickets/{id}` | 调度员 / 工单相关人 |
| 工单查询 | GET | `/api/tickets/{id}/status-logs` | 调度员 / 工单相关人 |
| 工单查询 | GET | `/api/tickets/{id}/records` | 调度员 / 工单相关人 |
| 建议引擎 | POST | `/api/ai/suggest` | 提交人 / 调度员 |
| 建议引擎 | GET | `/api/tickets/{id}/suggestion` | 调度员 |
| 统计 | GET | `/api/stats/overview` | 调度员 |
| 统计 | GET | `/api/stats/adoption` | 调度员 |
| 统计 | GET | `/api/stats/duration` | 调度员 |

## 重新导出

```powershell
# 启动服务后
curl.exe -o docs/api-doc/openapi-c.json http://localhost:8080/v3/api-docs
```

Knife4j 页面：`http://localhost:8080/doc.html`。

本次导出使用的数据为 C 的 5 状态云库 seed：15 张工单（CLOSED 9 / PROCESSING 3 / ASSIGNED 1 / AI_SUGGESTED 1 / SUBMITTED 1）、15 条建议（采纳 11；未采纳 4 = 明确驳回 2 + 待确认 1 + 降级空建议 1）。
