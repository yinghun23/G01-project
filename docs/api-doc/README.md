# 接口文档

本目录保存接口定义导出。**最终全量接口文档为 `openapi-full.json`**，当前 3.0 共 **50 条路径 / 57 个操作**；`openapi.json` 与 `openapi-c.json` 是早期 A / C 分支的阶段快照，仅作历史参考。

## 文件

| 文件 | 说明 |
|---|---|
| `openapi-full.json` | 当前 3.0 全量 OpenAPI 导出（50 条路径 / 57 个操作），提交和运行测试以本文件为准 |
| `openapi.json` | 早期 A 部分导出快照（11 条路径 / 14 个操作），保留作历史对照 |
| `openapi-c.json` | 早期 C 分支导出快照（21 条路径 / 24 个操作），保留作历史对照 |
| `README-C.md` | C 分支阶段接口补充说明 |

## 当前接口分组概览

| 分组 | 操作数 | 代表接口 |
|---|---|---|
| 认证 | 5 | 登录、注册、当前用户、登出、改密 |
| 主数据 | 12 | 分类 5 个、工程师 7 个 |
| 工单查询 | 5 | 列表、我的工单、详情、状态日志、处理记录 |
| 工单写流程 | 13 | submit、adopt、reject、assign、accept、finish、verify、rework、recall、close、actions、编辑 |
| 建议 | 2 | 建议预览、最新建议与候选评分 |
| 统计 | 3 | 概览、采纳率、平均处理时长 |
| 用户审核与管理 | 6 | 待审列表、审核通过/拒绝、审核日志、账号列表/修改 |
| 通知 | 4 | 消息列表、未读数、单条已读、全部已读 |
| 导出 | 2 | 工单明细 CSV、统计报表 CSV |
| 附件 | 4 | 上传、列表、下载、删除 |
| 系统 | 1 | 健康检查 |
| **合计** | **57** | 50 条去重路径 |

## 如何重新导出

```powershell
# 启动服务后
curl.exe -o docs/api-doc/openapi-full.json http://localhost:8080/v3/api-docs
```

或在 PowerShell：

```powershell
$doc = Invoke-WebRequest "http://localhost:8080/v3/api-docs" -UseBasicParsing
[System.IO.File]::WriteAllText("docs/api-doc/openapi-full.json", $doc.Content, (New-Object System.Text.UTF8Encoding($false)))
```

## Knife4j 页面

启动服务后访问 `http://localhost:8080/doc.html`，可看到分组好的接口、请求参数与在线调试入口。

> 提交以 `openapi-full.json` 为准；需要截图时请从当前服务重新截取，旧版 `openapi.json` / `openapi-c.json` 快照不再代表最终接口清单。
