# G01 智能工单分派助手（T09）

JavaWeb 期末综合项目 · 前后端分离 · 本仓库为**后端**。

在“提交工单”和“人工派单”之间加一个**分派建议引擎**：根据工单文本给出分类建议与工程师建议，并给出可解释理由；建议只是建议，必须由调度员确认后才真正派单，采纳率可统计。3.0 已扩展账号审核与管理、站内通知与 SLA 预警、验收评分、工单附件、调度员编辑和 CSV 报表导出。

---

## 技术栈

| 项 | 版本 |
|---|---|
| Java | 21 |
| Spring Boot | 3.3.5 |
| MyBatis-Plus | 3.5.9 |
| MySQL | 8.0 |
| JWT | jjwt 0.12.6 |
| 密码 | BCrypt（spring-security-crypto） |
| 接口文档 | Knife4j 4.5.0 |
| 构建 | Maven 3.9+ |

---

## 目录

```
backend/
├── pom.xml
├── Dockerfile
└── src/main/
    ├── java/com/g01/ticket/
    │   ├── TicketApplication.java
    │   ├── common/          Result、PageResult、BizException、全局异常
    │   ├── config/          JWT/MyBatis-Plus/Knife4j/Web 配置
    │   ├── security/        JwtUtil、拦截器、@RequireRole、越权校验
    │   ├── modules/auth/    注册、登录、当前用户、账号审核与管理
    │   ├── modules/master/  工单分类、工程师档案与能力评估
    │   ├── modules/ticket/  工单写流程、查询、附件
    │   ├── modules/ai/      分派建议引擎
    │   ├── modules/stats/   统计、看板与报表导出
    │   ├── modules/notify/  站内通知与 SLA 预警
    │   ├── modules/export/  CSV 导出
    │   └── modules/system/  健康检查
    └── resources/
        ├── application.yml
        ├── application-dev.yml
        └── application-prod.yml
```

---

## 快速启动

### 1. 准备数据库

```bash
mysql -u root -p < ../database/schema.sql
mysql -u root -p < ../database/seed.sql
```

### 2. 配置环境变量

| 变量 | 说明 | 默认值（仅 dev） |
|---|---|---|
| `DB_HOST` | 数据库地址 | `localhost` |
| `DB_PORT` | 端口 | `3306` |
| `DB_NAME` | 库名 | `g01_ticket` |
| `DB_USER` | 账号 | `root` |
| `DB_PASSWORD` | 密码 | 空 |
| `JWT_SECRET` | 签名密钥，**至少 32 字节** | dev 内置占位值 |
| `JWT_EXPIRE` | 有效期（毫秒） | `7200000` |
| `SERVER_PORT` | 服务端口 | `8080` |

> 仓库内不包含任何真实密码或密钥；生产 profile 不提供默认值，缺变量会直接启动失败。

### 3. 启动

```bash
# 开发环境（默认 dev）
mvn spring-boot:run

# 或打包运行
mvn clean package -DskipTests
java -jar target/ticket.jar

# 生产环境
java -jar target/ticket.jar --spring.profiles.active=prod
```

### 4. 验证

| 地址 | 说明 |
|---|---|
| `GET http://localhost:8080/api/health` | 健康检查，返回 `status` 与 `db` |
| `http://localhost:8080/doc.html` | Knife4j 接口文档 |

---

## 演示账号

| 账号 | 密码 | 角色 | 用途 |
|---|---|---|---|
| `dispatcher01` | `Test@1234` | 调度员 | 确认/驳回建议、派单、主数据维护 |
| `engineer01` | `Test@1234` | 工程师 | 接单、提交处理结果 |
| `reporter01` | `Test@1234` | 提交人 | 提交工单、验收 |
| `engineer04` | `Test@1234` | 工程师 | 已离岗，用于演示候选池过滤 |

> 密码在库中为 BCrypt 哈希；上表明文仅供演示。全部为模拟数据。

---

## 认证方式

1. `POST /api/auth/login` 获取 `token`；
2. 后续请求加请求头 `Authorization: Bearer {token}`；
3. 白名单：`/api/auth/login`、`/api/auth/register`、`/api/health`、`/doc.html`、`/v3/api-docs/**`。

角色通过 `@RequireRole` 注解限制，数据归属通过 `DataOwnerChecker` 在 Service 层校验。

---

## 连接云数据库（可选）

联调时全组共用一个腾讯云 MySQL 8，**代码不变，只通过环境变量切换**（不设 `DB_HOST` 默认连本地）：

```powershell
$env:DB_HOST="gz-cdb-4lpay8vd.sql.tencentcdb.com"
$env:DB_PORT="24687"
$env:DB_NAME="g01_ticket"
$env:DB_USER="yuanfeng"
$env:DB_PASSWORD="<群聊获取，不写入仓库>"
$env:JWT_SECRET="<32 位以上任意串>"
mvn spring-boot:run
```

详见 `docs/cloud-db.md`；验证方法：`/api/health` 返回 `db=UP`，并用一条数据对照两边库。

---

## 多环境

| 文件 | 用途 | 特点 |
|---|---|---|
| `application.yml` | 公共配置 | 全部通过 `${ENV:默认值}` 读取 |
| `application-dev.yml` | 本地开发 | 提供 JWT 占位密钥，SQL 日志打开 |
| `application-prod.yml` | 生产 | 无默认值，缺变量启动失败 |

---

## Docker

```bash
docker build -t g01-ticket:1.0 .
docker run -p 8080:8080 \
  -e DB_HOST=host.docker.internal \
  -e DB_USER=g01 -e DB_PASSWORD=*** \
  -e JWT_SECRET=*** \
  g01-ticket:1.0
```

---

## 当前进度

- [x] 工程骨架、统一响应、全局异常、配置外置
- [x] JWT 认证、BCrypt、拦截器、角色注解、越权校验
- [x] 工单分类、工程师主数据、健康检查
- [x] schema.sql（11 张表）与 seed.sql 基础数据
- [x] 接口测试集合（Postman，94 个请求）与接口文档导出（57 个操作）
- [x] 工单主流程与状态机（5 状态、12 条规则）
- [x] 分派建议引擎、查询统计与 AI 建议同义词优化
- [x] 3.0 扩展：账号审核/管理、通知、验收评分、附件、编辑与导出
- [x] Vue 3 前端三端界面、Vue 3 构建与答辩材料
- [x] 单元测试 29 个全部通过；全量接口回归 94 / 94 请求、120 / 120 断言通过
