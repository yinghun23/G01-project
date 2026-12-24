# 云数据库接入说明（腾讯云 CDB · MySQL 8.0）

> 这是给全组开发联调用的共享库。**密码只发在群里，不写进本文件、不写进代码**。
> 维护人：C。需要重置演示数据时才在确认无人使用的情况下执行 `schema.sql` + `seed.sql`（会 DROP 重建）。

## 1. 实例信息

| 项 | 值 |
|---|---|
| 引擎 | MySQL 8.0.30（txsql） |
| 外网地址 | `gz-cdb-4lpay8vd.sql.tencentcdb.com` |
| 外网端口 | `24687` |
| 内网地址 | `172.16.0.2:3306`（同 VPC 云服务器用） |
| 区域 | 广州（ap-guangzhou） |
| 库名 | `g01_ticket` |
| 账号 | `yuanfeng`（应用用）、`xionghaojun`、`root`（管理员） |

密码：见群聊，不落盘。

## 2. 项目里怎么连

连接哪个库只由环境变量决定，**代码不用改**。在启动前设置：

```powershell
$env:DB_HOST="gz-cdb-4lpay8vd.sql.tencentcdb.com"
$env:DB_PORT="24687"
$env:DB_NAME="g01_ticket"
$env:DB_USER="yuanfeng"
$env:DB_PASSWORD="<群里的密码>"
$env:JWT_SECRET="<32 位以上任意串>"
```

```bash
mvn spring-boot:run
```

cmd 写法把 `$env:X="Y"` 换成 `set X=Y`。

IDEA：运行配置 `TicketApplicationCloud` 已内置上述变量（`.run/` 目录，**已加入 .gitignore，不会提交**）。
想连回本地库，选回 `TicketApplication` 运行即可。

## 3. 怎么确认连的是云库

1. `GET http://localhost:8080/api/health` 返回 `"db":"UP"`（说明配置的库连得上，但不区分库）。
2. 更硬的证据：用接口新建一条分类（`POST /api/categories`，code 唯一），然后分别查两边数据库：

```sql
SELECT COUNT(*) FROM ticket_category WHERE code = '你的测试code';
```

本地 0、云端 1 → 当前连的是云库。验证完用接口删掉。

3. 也可以看会话：

```sql
SELECT USER, HOST, DB, COMMAND, TIME
FROM information_schema.PROCESSLIST
WHERE DB = 'g01_ticket';
```

云库出现 `user=yuanfeng` 的连接 → 应用连的就是云库。

## 4. 数据现状（2026-12-24 核对）

| 表 | 行数 | 说明 |
|---|---|---|
| sys_user | 16 | 4 个提交人（其中 1 个禁用）、10 个工程师、2 个调度员 |
| ticket_category | 10 | 空调、水电、网络等 10 类 |
| engineer | 10 | 含离岗、满载演示数据 |
| engineer_assessment_log | 10 | 每位工程师 1 条能力评估留痕 |
| ticket | 15 | 5 种状态：CLOSED 9 / PROCESSING 3 / ASSIGNED 1 / AI_SUGGESTED 1 / SUBMITTED 1 |
| ticket_record | 52 | 主流程与异常流程处理记录 |
| ticket_status_log | 78 | 5 状态流转时间线 |
| ai_suggestion | 15 | 采纳、驳回与降级空建议 |
| sys_user_audit_log | 0 | 3.0 运行时审核产生 |
| ticket_attachment | 0 | 3.0 运行时上传附件产生 |
| sys_notification | 0 | 3.0 运行时通知产生；SLA 扫描后会生成提示 |

## 5. 注意事项

- 白名单只放行已添加的 IP；换网络/换地点连不上时，找 C 加白名单。
- 启动时连不上就检查：`DB_HOST` 是否拼对、端口 24687、是否在当前终端窗口设置过。
- 不要把密码写进 `application-*.yml`、README 或任何会提交的文件。
- 答辩结束后果断销毁实例，避免继续计费。
