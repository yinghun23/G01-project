# G01 智能工单分派助手（T09）

JavaWeb 期末综合项目 · 前后端分离。在「提交工单」和「人工派单」之间加入**分派建议引擎**：根据工单文本给出分类建议与工程师建议，并给出可解释的理由；建议必须由调度员确认后才真正派单，采纳率、处理时长等可统计。

---

## 功能概览

- 注册 / 登录 / JWT 认证，密码 BCrypt 存储；白名单、拦截器、角色注解 `@RequireRole`
- 三角色：提交人 `REPORTER`、工程师 `ENGINEER`、调度员 `DISPATCHER`
- 工单主流程：提交 → AI 建议 → 派单/采纳 → 接单 → 处理 → 验收 → 关闭
- 异常分支：驳回建议、验收不通过返工、回收订单（RECALL）、强制关闭
- 3.0 扩展：工程师注册审核与账号管理、站内通知与 SLA 预警、验收评分、工单附件（含工程师提交处理结果时上传现场图片）、调度员编辑、CSV 报表导出
- 权限边界：验收与评分仅提交人本人可操作；调度员负责派单、改派、回收、强关和统计
- 能力评估：调度员调整工程师能力等级 / 评分 / 从业年限 / 技能 / 评语，并写入评估留痕
- 查询统计：工单分页、我的工单、联表详情、状态日志、处理记录、建议预览、统计看板
- AI 建议：支持常见口语同义词归一化、低置信提示，以及调度员编辑工单后的“建议可能已过期”提示
- 并发与幂等：`request_id` 唯一索引 + 幂等回放、`version` 乐观锁、工程师负载同事务增减、派单前在岗/容量校验
- 统一响应 `Result`、全局异常处理、`/api/health` 健康检查、Knife4j 接口文档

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

## 目录结构

```
G01-project/
├── backend/                后端源码、pom.xml、Dockerfile（也可 IDEA 直接运行）
├── database/               schema.sql、seed.sql（空库可重复执行）
├── docs/
│   ├── requirements.md             需求说明：角色、功能、状态流转图
│   ├── database-design.md          ER 图、表结构、索引说明
│   ├── api-doc/                    OpenAPI 导出（openapi-full.json 为全量 57 个操作 / 50 条路径）
│   ├── api-test/                   Postman / Apifox 测试集合与结果截图
│   ├── business-flow-record.md     主流程、异常流程、统计的测试数据与结果
│   ├── contribution-table.md       成员分工与提交数
│   └── ai-usage-statement.md       AI 使用说明
├── frontend/                Vue 3 + Vite 前端
├── docker-compose.yml       MySQL + 后端 + 前端 三服务编排（可选）
└── README.md                本文件
```

## 快速开始

### 1. 准备数据库

需要 MySQL 8。空库/已有库均可，脚本会先 DROP 再建表：

```bash
mysql -u root -p < database/schema.sql
mysql -u root -p < database/seed.sql
```

### 2. 配置环境变量

数据库地址、账号、密码、JWT 密钥都通过环境变量注入，仓库不包含真实密码：

| 变量 | 说明 | 默认值（仅 dev） |
|---|---|---|
| `DB_HOST` | 数据库地址 | `localhost` |
| `DB_PORT` | 端口 | `3306` |
| `DB_NAME` | 库名 | `g01_ticket` |
| `DB_USER` | 账号 | `root` |
| `DB_PASSWORD` | 密码 | 空 |
| `JWT_SECRET` | 签名密钥，至少 32 字节；生产必须显式设置 | dev 有本地占位值 |
| `JWT_EXPIRE` | 有效期（毫秒） | `7200000` |
| `SERVER_PORT` | 服务端口 | `8080` |
| `SPRING_PROFILES_ACTIVE` | profile | `dev` |

> 生产 profile（`prod`）不提供任何默认值，缺 `DB_*` / `JWT_SECRET` 会直接启动失败。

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

也可以直接用 IDEA 运行 `com.g01.ticket.TicketApplication`，或用 `docker compose up -d --build` 启动三服务（前端 5173、后端 8080、MySQL 3306）。

前端单独启动：

```bash
cd frontend
npm install
npm run dev
```

### 4. 验证

| 地址 | 说明 |
|---|---|
| `GET http://localhost:8080/api/health` | 健康检查，返回 `status` 与 `db` |
| `http://localhost:8080/doc.html` | Knife4j 接口文档 |
| `http://localhost:8080/v3/api-docs` | OpenAPI JSON |

## 演示账号

| 账号 | 密码 | 角色 |
|---|---|---|
| `reporter01` | `Test@1234` | 提交人 |
| `engineer01` | `Test@1234` | 工程师（张工） |
| `engineer02` | `Test@1234` | 工程师（王工） |
| `dispatcher01` | `Test@1234` | 调度员 |

> 全部为模拟数据，库中密码是 BCrypt 哈希。完整账号见 `docs/accounts.md`。

## 接口与测试

- 接口共 **57 个操作**（50 条路径，覆盖认证与账号、主数据、工单查询/写流程、建议、统计、通知、附件、导出和健康检查）
- 全量接口定义：`docs/api-doc/openapi-full.json`
- 全量接口测试集合：`docs/api-test/G01-ALL-API.postman_collection.json`（94 个请求，按 **C → A → B → 第 04 组新特性** 顺序运行）
- 最近一次全量回归：**94 / 94 请求通过，120 / 120 断言通过**（2026-12-24，Newman；Apifox 可导入同一集合）

运行接口测试前：

1. 把数据库恢复为 `schema.sql` + `seed.sql` 初始状态（测试会改数据）
2. 用 Postman（Collection Runner）或 Apifox 导入全量集合
3. Apifox 需在「项目设置 → 功能设置 → 响应校验设置」关闭自动化测试的校验响应，否则 400/401/403 负向用例会被契约校验按“应当返回 200”误判

单元测试（使用 H2 内存库，不连真实数据库）：

```bash
cd backend
mvn test
```

最近结果：**29 个测试全部通过**（`TicketWriteServiceTest`、`RuleDispatchAdvisorTest`、`SuggestionServiceTest`、`CPartApiIntegrationTest`、`SuggestionPersistenceIntegrationTest`）。

## 文档索引

- 需求与状态机：`docs/requirements.md`
- 数据库设计与 ER 图：`docs/database-design.md`、`docs/images/er-diagram.png`
- 接口文档：`docs/api-doc/`（`openapi-full.json` 为全量）
- 接口测试与结果：`docs/api-test/README.md`
- 业务流程与测试记录：`docs/business-flow-record.md`
- 分工与提交数：`docs/contribution-table.md`
- AI 使用说明：`docs/ai-usage-statement.md`
- 课程设计报告：`docs/G01-课程设计报告.docx`
- 后端详细说明：`backend/README.md`

## 说明

- 数据库密码不写入仓库，联调时通过环境变量注入；`docs/cloud-db.md` 只有地址/账号说明
- `application-dev.yml` 保留一个仅供本地开发的 JWT 默认密钥，生产配置强制从环境变量读取
- `frontend/` 是 Vue 3 + Vite 前端，`docker-compose.yml` 用于三服务演示
