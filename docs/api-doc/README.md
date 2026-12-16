# 接口文档（A 负责部分）

本目录保存 A（认证 + 主数据 + 健康检查）的接口定义导出。

## 文件

| 文件 | 说明 |
|---|---|
| `openapi.json` | 从运行中的服务 `GET /v3/api-docs` 导出的 OpenAPI 3 描述（11 条 path，14 个操作） |

## 接口清单

| 模块 | 方法 | 路径 | 角色 |
|---|---|---|---|
| 认证 | POST | `/api/auth/register` | 公开 |
| 认证 | POST | `/api/auth/login` | 公开 |
| 认证 | GET | `/api/auth/me` | 已登录 |
| 认证 | POST | `/api/auth/logout` | 已登录 |
| 分类 | GET | `/api/categories` | 已登录 |
| 分类 | GET | `/api/categories/{id}` | 已登录 |
| 分类 | POST | `/api/categories` | 调度员 |
| 分类 | PUT | `/api/categories/{id}` | 调度员 |
| 分类 | DELETE | `/api/categories/{id}` | 调度员 |
| 工程师 | GET | `/api/engineers` | 已登录 |
| 工程师 | GET | `/api/engineers/{id}` | 已登录 |
| 工程师 | PUT | `/api/engineers/{id}/duty` | 调度员 |
| 工程师 | PUT | `/api/engineers/{id}/capacity` | 调度员 |
| 系统 | GET | `/api/health` | 公开 |

## 如何重新导出

```powershell
# 启动服务后
curl.exe -o docs/api-doc/openapi.json http://localhost:8080/v3/api-docs
```

或在 PowerShell：

```powershell
$doc = Invoke-WebRequest "http://localhost:8080/v3/api-docs" -UseBasicParsing
[System.IO.File]::WriteAllText("docs/api-doc/openapi.json", $doc.Content, (New-Object System.Text.UTF8Encoding($false)))
```

## Knife4j 页面

启动服务后访问 `http://localhost:8080/doc.html`，可看到分组好的接口、请求参数与在线调试入口。

> 提交要求是"接口文档导出或截图"。`openapi.json` 已经是导出物；答辩前再补 1–2 张 `/doc.html` 的截图放进本目录即可。
> 截图时务必隐藏真实密码（示例请求里的 `Test@1234` 是课程模拟数据，可保留）。
