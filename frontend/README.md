# G01 智能工单分派助手 · 前端

Vue 3 单页应用，对应后端「提交 → AI 建议 → 调度确认 → 处理 → 验收关闭」三屏流程：
**提交端（REPORTER）/ 调度台（DISPATCHER）/ 处理台（ENGINEER）**。

> 课程评分只看后端；前端用于演示闭环与答辩展示。
> 界面风格参考另一项目的浅色青绿主题（白色可折叠侧栏 + 顶栏面包屑/时钟/角色标签 + 细线卡片 + 青绿主色 `#00a8a0`，Element Plus 主题通过 CSS 变量桥接，见 `src/styles/main.css`）。

## 技术栈

| 项 | 版本 |
|---|---|
| Vue | ^3.5 |
| Vite | ^6.0 |
| Vue Router | ^4.5（history 模式） |
| Pinia | ^2.3 |
| Axios | ^1.7 |
| Element Plus + Icons | ^2.9 / ^2.3 |

## 快速启动

```bash
cd frontend
npm install
npm run dev        # http://localhost:5173 ，/api 代理到 http://localhost:8080
```

- 开发前先按 `backend/README.md` 启动后端（默认 8080）；代理地址在 `vite.config.js` 的 `server.proxy` 中修改。
- 构建：`npm run build`（产物在 `dist/`），本地预览：`npm run preview`。
- 生产构建按依赖分包（`vite.config.js` 的 `manualChunks`）：业务入口主包约 9kB，`vue-vendor` / `vendor` / `element-plus` / `element-icons` 独立成可长期缓存的 chunk，避免 1MB+ 单包；Element Plus 自身仍是唯一的大依赖（约 800kB），如需进一步瘦身要改为按需引入组件。
- 如需直连其它后端地址，修改 `.env.production` 的 `VITE_API_BASE_URL`（默认 `/api`，走同源 Nginx 代理）。

## 演示账号（来自 seed.sql，密码统一 `Test@1234`）

| 账号 | 角色 | 登录后落地页 |
|---|---|---|
| `reporter01` | 提交人（赵同学） | `/reporter/submit` 提交工单 |
| `dispatcher01` | 调度员（李调度） | `/dispatcher/tickets` 工单调度 |
| `engineer01` | 工程师（张工） | `/engineer/tickets` 我的任务 |
| `engineer04` | 工程师（离岗） | 用于演示离岗不进入候选池 |

登录页内置「一键填充」三个演示账号；也支持自助注册（注册后默认 REPORTER）。

## 页面清单

| 路由 | 角色 | 说明 |
|---|---|---|
| `/login`、`/register` | 公开 | 登录 / 注册，已登录访问会按角色重定向 |
| `/reporter/submit` | REPORTER | 填写工单 → 「预览 AI 建议」→ 可一键采用为分类 → 提交（成功后跳「我的工单」） |
| `/reporter/tickets` | REPORTER | 我提交的工单（状态/关键词/时间筛选 + 分页） |
| `/dispatcher/tickets` | DISPATCHER | 工单调度列表：状态统计 chips 可点筛选、按分类/优先级/关键词/时间筛选 |
| `/dispatcher/stats` | DISPATCHER | 统计看板：4 张指标卡、状态分布、建议采纳率、平均处理时长（含时间区间筛选） |
| `/dispatcher/master` | DISPATCHER | 主数据：工单分类 CRUD、工程师在岗开关与处理容量调整 |
| `/engineer/tickets` | ENGINEER | 我的任务：全部 / 已派单 / 处理中 / 已关闭 标签页 |
| `/tickets/:id` | 登录用户 | 工单详情：基本信息、AI 建议与候选评分、处理记录、状态日志、操作按钮 |
| `/403` | — | 越权访问提示页 |

路由守卫按 `meta.roles` 拦截，越权跳 `/403`；未登录跳 `/login?redirect=...`，登录后回到原页面（目标页当前角色无权访问时回落到角色首页，不会落到 403）。
**B 合并后后端「提交工单」仅 `REPORTER` 可调用**，因此已移除调度员的「代报工单」入口。

## 目录结构

```
frontend/
├── src/
│   ├── api/            auth / master / tickets / stats / ticketWrite
│   ├── components/     StatusTag、PriorityTag、TicketTable
│   ├── constants/      dict.js（角色、状态、优先级、操作名映射）
│   ├── layouts/        MainLayout.vue（白色可折叠侧栏 + 面包屑顶栏，按角色渲染菜单）
│   ├── router/         路由 + 角色守卫
│   ├── stores/         auth.js（token + 用户信息，localStorage 持久化）
│   ├── styles/         main.css（青绿主题令牌 + Element Plus 桥接 + 通用卡片/筛选样式）
│   ├── utils/          request.js（axios 封装）、format.js、permission.js（操作矩阵 canDo）
│   └── views/          LoginView、RegisterView、Forbidden、reporter/*、dispatcher/*、engineer/*、TicketDetail
├── nginx.conf          生产容器配置（/api 反代 + history 回退）
└── Dockerfile          多阶段构建：node build → nginx
```

## 接口对接说明（对齐 main 合并后真实契约）

后端 `main` 已合并 A（认证/用户/分类/工程师）、B（工单写流程）、C（查询/统计/建议引擎）。前端直接对接真实接口：

| 操作 | 方法与路径 | 请求体 / 说明 |
|---|---|---|
| 提交工单 | `POST /api/tickets/submit` | `{requestId, title, description, location, categoryId, priority}`，仅 REPORTER；返回 `Result<Void>`（无 ticketId），成功后跳「我的工单」 |
| 采纳建议 | `POST /api/tickets/{id}/adopt` | `{requestId, engineerId}`，`engineerId` 传建议工程师 **userId**（由候选的 `engineerId → userId` 映射得到） |
| 驳回建议 | `POST /api/tickets/{id}/reject` | `{requestId, reason}` |
| 人工派单 | `POST /api/tickets/{id}/assign` | `{requestId, engineerId, reason?}`，`engineerId` 传被派工程师 **userId** |
| 接单 | `POST /api/tickets/{id}/accept` | `{requestId}` |
| 提交处理结果 | `POST /api/tickets/{id}/finish` | `{requestId, content}` |
| 追加处理记录 | `POST /api/tickets/{id}/records` | `{requestId, content}` |
| 验收通过 | `POST /api/tickets/{id}/verify` | `{requestId}` |
| 验收不通过（返工） | `POST /api/tickets/{id}/rework` | `{requestId, reason}` |
| 强制关闭 | `POST /api/tickets/{id}/close` | `{requestId, reason}` |
| 可用操作 | `GET /api/tickets/{id}/actions` | `TicketOperation[]`，详情页按钮 = 本地矩阵（含归属校验）∩ 后端返回 |

约定与注意事项：

- 身份来自 JWT：请求头 `Authorization: Bearer <token>`（不是 `X-User-Id`）；所有写接口的幂等键 `requestId` 放在请求体（不是 `X-Request-Id` 头）。
- 写接口统一返回 `Result<Void>`，操作成功后前端重新拉取详情、建议详情与可用操作。
- 后端业务规则失败返回 HTTP 200 + `code=1000`；401/403/404 等为 HTTP 状态码但响应体仍是 `Result`，`utils/request.js` 已统一判断并 `ElMessage` 提示。
- 所有写接口集中在 `src/api/ticketWrite.js`，读接口在 `src/api/{auth,master,tickets,stats}.js`，页面不直接写 URL。
- 提交工单时若请求失败会保留同一 `requestId`，重试复用同一幂等键；提交成功后重置并生成新的 `requestId`。

## 构建与部署

```bash
# 本地构建
npm run build

# Docker 镜像（构建阶段用 node:20-alpine，运行阶段 nginx:1.27-alpine）
docker build -t g01-frontend ./frontend
```

`nginx.conf` 约定后端服务名为 `backend:8080`（同 Docker 网络，或 `docker run --add-host=backend:<后端IP>`）；容器对外暴露 80 端口，`/api/` 反代到后端，其余路径回退 `index.html` 以支持 Vue Router history 模式。

## 界面说明

- 主色 `--c-primary: #00a8a0`（Element Plus 的 primary/success/warning/danger/info 及文本、边框、背景变量都在 `main.css` 的 `:root` 中通过 `color-mix` 由主色派生，换色只改一处）。
- 侧边栏可折叠（66px / 226px），菜单按角色渲染；顶栏含折叠按钮、面包屑、实时时钟、角色标签、头像下拉（含退出登录）。
- 工单状态：`SUBMITTED` 已提交、`AI_SUGGESTED` 已生成建议、`ASSIGNED` 已派单、`PROCESSING` 处理中、`CLOSED` 已关闭；优先级 `1 低 / 2 中 / 3 高`。
- 操作按钮由 `utils/permission.js` 的 `canDo`（角色 + 状态 + 归属）与后端 `/actions` 共同判定，后端仍会二次校验，前端隐藏按钮仅用于体验优化。
- 详情页采纳建议时，若建议缺少工程师或无法映射到系统账号，「采纳建议」按钮置灰并提示改走「人工派单」。
- `screenshots/` 目录为本地 Mock 数据下截取的各页面预览图（用于汇报 / 答辩展示，非真实后端数据）；`screenshots/real/` 为对接真实后端 + 腾讯云 CDB 联调时截取的页面。

## 本地联调实测（2026-12-18 · 腾讯云 CDB）

前后端已在本地跑通真实接口（后端 `main@8a80d20`，数据库为腾讯云 CDB `g01_ticket`，JDK 21 + Maven 3.9.16 + Node 22）：

```powershell
# 1) 后端（backend 目录，密码通过环境变量注入，不要写进任何文件）
$env:DB_HOST="gz-cdb-4lpay8vd.sql.tencentcdb.com"; $env:DB_PORT="24687"
$env:DB_NAME="g01_ticket"; $env:DB_USER="yuanfeng"; $env:DB_PASSWORD="<群里的密码>"
$env:JWT_SECRET="<32 位以上任意串>"
# 后端默认 CORS 只允许 http://localhost:5173 与 http://localhost:3000
# （用 http://127.0.0.1:5173 打开时，Vite 开发代理会把 Origin 改写为 http://localhost:5173，无需再手动配置；只有绕过代理直连后端才需要设置 CORS_ORIGINS）
$env:CORS_ORIGINS="http://localhost:5173,http://127.0.0.1:5173"   # 可选
java -jar target/ticket.jar            # 或 mvn spring-boot:run

# 2) 前端（frontend 目录，访问 http://localhost:5173）
npm run dev
```

实测通过的真实闭环（数据已落云库）：

1. `reporter01` 提交工单 → `/api/ai/suggest` 预览（置信度 49.2%，建议分类 水电照明 / 赵工）→ `POST /api/tickets/submit` 成功。
2. `dispatcher01` 工单调度列表看到新工单 → 详情页「采纳建议」→ `POST /api/tickets/{id}/adopt`，状态变为 `ASSIGNED`，处理人变为赵工。
3. `engineer06`（赵工）「我的任务」看到工单 → 接单（`ACCEPT`）→ 追加处理记录（`APPEND_RECORD`）→ 提交处理结果（`SUBMIT_RESULT`）。
4. `reporter01` 验收通过（`ACCEPTANCE_PASS`）→ 工单 `CLOSED`；状态日志 7 条完整记录全流程。
5. 统计看板、主数据（工单分类 / 工程师档案）读取真实数据正常；浏览器控制台无 Vue 报错。

已知后端行为（非前端问题）：本轮联调工单的 `ticket_record` 只有工程师追加记录与提交结果 2 条，`submit / adopt / accept / verify` 未写处理记录，但 `ticket_status_log` 完整。

## Bug 排查与修复（2026-12-18）

对接真实后端 + 云库逐页排查后修复的前端问题：

| 问题 | 影响 | 修复位置 |
|---|---|---|
| 用 `http://127.0.0.1:5173` 打开时 POST 被后端 CORS 拦截（403） | 登录 / 提交等写请求全部失败，只能用 `localhost:5173` | `vite.config.js`：开发代理把 `Origin / Referer` 统一改写为白名单内的 `http://localhost:5173`（实测直连后端 403、经代理 200，后端用默认 `CORS_ORIGINS` 即可） |
| 工单调度页只在首次挂载读取 `?status=` | 从看板点状态进入后再点侧栏「工单调度」，URL 已无参数但筛选仍停留在旧状态 | `views/dispatcher/TicketList.vue`：`watch(() => route.query.status)` 同步筛选并重新查询 |
| 详情页 `ticketId` 只在初始化取一次，且异步响应没有过期保护 | 同路由从 `/tickets/14` 切到 `/tickets/18` 不重新加载；快速切换时旧响应可能覆盖新工单 | `views/TicketDetail.vue`：按当前路由参数加载 + `watch(route.params.id)` 重置重拉 + 返回时比对 id |
| 引擎降级 / 无有效建议时，后端给出的原因被隐藏、标签显示「待确认」 | 例：工单 15（seed 内置降级建议）调度员看不到「建议引擎降级…」原因；提交人 / 工程师只看到「暂无 AI 建议」 | `TicketDetail.vue`：无效建议 alert 的 description 展示原因、标签显示「无效建议」；提交人 / 工程师视图展示降级说明，并补充调度员驳回原因展示 |
| 写操作网络异常 / 超时后界面停在旧状态 | 服务端可能已执行成功，用户重复点击只会收到「非法流转」等报错 | `TicketDetail.vue`：写操作失败后统一 `refreshAll()`；无服务端响应（结果不确定）时关闭弹窗并提示核对；拿到服务端明确响应前同一操作复用同一 `requestId` |
| 提交页修改标题 / 描述后旧预览仍可「采用为工单分类」 | 过期建议会被套用到新内容 | `reporter/SubmitTicket.vue`：记录预览对应的输入快照，输入变化后提示「预览已过期」并禁用「采用为工单分类」 |
| 登录后的 `redirect` 回跳不校验角色 | 打开别人的链接（如调度页）用提交人账号登录后直接落 `/403` | `LoginView.vue`：`resolveAfterLogin()` 校验目标路由 `meta.roles`，无权限回落角色首页；同时防止回车重复提交 |
| 主数据「调整容量」输入上限 100，后端 `EngineerCapacityDTO` 上限 50 | 填 51–100 保存必报「容量不能超过 50」 | `MasterData.vue`：输入上限改为 50 |
| 分类搜索框提示「分类名称 / 编码 / 关键词」，后端 `CategoryServiceImpl.page` 只匹配 `name / code` | 按关键词搜不到，提示误导 | `MasterData.vue`：提示改为「分类名称 / 编码」 |
| 注册表单手机号 / 部门含首尾空格会原样提交；登录 / 注册按钮无防重入 | 带空格的手机号触发格式校验失败；快速双击可能重复请求 | `RegisterView.vue`：提交前 `trim()`，支持回车提交并防重入；`LoginView.vue` 同样防重入；两页移除「模拟数据」字样 |

验证：`npm run build` 通过；真实环境回归（后端不设 `CORS_ORIGINS`、默认配置）：从 `http://127.0.0.1:5173` 用 `reporter01` 登录并点「预览 AI 建议」成功；`/dispatcher/tickets?status=CLOSED`（共 10 条）点侧栏「工单调度」后清空为全部 16 条；工单 15 正确展示降级原因与「人工派单 / 强制关闭」按钮；提交页修改标题后出现过期提示且按钮置灰；浏览器控制台无 warn / error。

留给后端同学（前端未改后端代码，仅记录）：

1. **幂等只对提交生效**：`TicketWriteService.execute` 只在 `SUBMIT` 分支按 `requestId` 回放；`adopt / assign / accept / finish / records / verify / rework / close` 的 `requestId` 既没落库（`buildPatch` 未写 `request_id`）也没回放，网络重试只能靠前端失败刷新兜底。
2. **`ticket_record` 缺行**：`needRecord()` 只对 `SUBMIT_RESULT / APPEND_RECORD / ACCEPTANCE_REJECT / REJECT` 写处理记录，`SUBMIT / ADOPT / ACCEPT / ACCEPTANCE_PASS / FORCE_CLOSE` 不写（seed 的工单 15 有一条 `SUBMIT` 记录，但新提交的工单 18 在处理前是 0 条）。
3. **分类搜索不搜关键词**：`GET /api/categories?keyword=` 只模糊匹配 `name / code`，不含 `keywords` 列。
4. **后端默认 CORS 白名单**：只有 `http://localhost:5173,http://localhost:3000`，建议补上 `http://127.0.0.1:5173`（前端开发代理已兜底，不阻塞）。