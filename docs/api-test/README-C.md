# C 接口测试集合（补充）

> 本文件保留 C 分支阶段说明；当前提交与全量回归以 `docs/api-test/README.md` 和 `G01-ALL-API.postman_collection.json` 为准。

## 文件

| 文件 | 说明 |
|---|---|
| `G01-C-API.postman_collection.json` | Postman / Apifox 可导入，当前 25 个请求，覆盖查询、统计、建议引擎及角色越权、分页、校验与边界场景 |

## 导入与运行

1. 启动当前 main 后端并确认数据库可用（`GET /api/health` 返回 `db=UP`）
2. 导入集合，将集合变量 `baseUrl` 改为服务地址（默认 `http://localhost:8080`）
3. 顺序执行：先执行 01–03 三个登录请求（会写入 `dispatcherToken`、`engineerToken`、`reporterToken`），再执行后续请求
4. 使用 Collection Runner 运行，查看断言结果

集合依赖当前 C seed 数据（15 张工单、11 条采纳、未采纳 4 = 明确驳回 2 + 待确认 1 + 空建议 1、2 张返工工单），并复用 A 的登录接口作为前置步骤。C 的接口请求为只读；`POST /api/ai/suggest` 只做预览，不写库。

## 覆盖范围

- 工单分页列表：pageSize 收口为 50、总计 15 条、5 状态分布
- 我的工单：工程师只看到派给自己的 3 条、提交人只看到自己提交的 7 条
- 工单详情：手机号脱敏、提交人查看他人工单返回 403
- 状态日志（8 条）与处理记录（返工动作顺序）
- 建议预览、低置信待确认建议、引擎降级空建议、工程师越权
- 统计概览、采纳率/驳回率、平均处理时长、提交人越权
- 非法状态筛选 400、按 CLOSED 筛选

## 结果记录

- 运行环境：JDK 21 + Spring Boot 3.3.5 + 腾讯云 MySQL 8.0.30
- 历史实测：C 分支阶段已对照运行中的服务逐项核对集合断言（含 73.33% / 26.67%、平均 211.22 分钟、11 条采纳）；当前全量回归另见 `docs/api-test/README.md`
- 集合说明与结果以 `docs/api-test/README.md` 为最终口径
