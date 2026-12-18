# 前端（静态页面）

零依赖的静态单页应用，不需要 Node、不需要构建，直接用任意静态服务器托管即可。

## 启动

方式一：Python 自带静态服务器（本机已装 Python）

```powershell
cd frontend
python -m http.server 5173
```

浏览器打开 `http://localhost:5173`。

方式二：Docker

```powershell
docker build -t g01-frontend .
docker run -p 5173:80 g01-frontend
```

> 后端允许的跨域来源是 `http://localhost:5173` 和 `http://localhost:3000`（见 `WebMvcConfig`），
> 所以前端端口建议用 **5173**。

## 登录

登录页"后端地址"默认 `http://localhost:8080`，后端换了端口就改这里（保存在浏览器本地）。

演示账号（密码均为 `Test@1234`）：

| 账号 | 角色 | 能干什么 |
|---|---|---|
| `reporter01` | 提交人 | 提交工单、查看自己的工单、验收 |
| `engineer01` / `engineer06` | 工程师 | 接单、提交处理结果、追加记录 |
| `dispatcher01` | 调度员 | 采纳/驳回 AI 建议、人工派单、统计看板 |

## 页面

- **工单列表**：按角色自动限定数据范围（提交人只看自己的、工程师只看派给自己的、调度员看全部），支持按状态筛选、关键字搜索、分页
- **工单详情**：分类、提交人/处理人、时间线、处理记录、状态日志、AI 建议；按当前角色与状态显示可执行按钮
- **提交工单**：填写标题、地点、分类、优先级、描述，提交后自动生成 AI 建议
- **统计看板**（调度员）：工单总数/今日新增/超时、建议采纳率、平均处理时长（GROUP BY 分类）

## 文件

```
frontend/
├── index.html      页面结构
├── style.css       样式
├── app.js          交互逻辑（原生 JS + fetch）
├── Dockerfile      nginx 托管
└── README.md
```

## 说明

- 没有使用任何 CDN，断网也能跑
- Token 存在 `localStorage`，请求头为 `Authorization: Bearer <token>`
- 状态流转与后端一致：`已提交 → AI 建议 → 已派单 → 处理中 → 已关闭`，驳回建议回退到"已提交"，验收不通过回到"处理中"
