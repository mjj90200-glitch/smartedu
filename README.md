# SmartEdu-Platform 智慧教育平台

> 前后端分离的智慧教育平台项目

## 项目结构

```
SmartEdu-Platform/
├── database/                 # 数据库脚本
│   └── schema.sql           # MySQL DDL 语句
├── smartedu-backend/        # Spring Boot 后端
│   ├── src/main/java/com/smartedu/
│   │   ├── controller/      # 控制器层
│   │   ├── service/         # 服务层
│   │   ├── mapper/          # 数据访问层
│   │   ├── entity/          # 实体类
│   │   ├── dto/             # 数据传输对象
│   │   ├── vo/              # 视图对象
│   │   ├── common/          # 公共类
│   │   │   ├── result/      # 统一响应
│   │   │   └── exception/   # 异常处理
│   │   ├── config/          # 配置类
│   │   └── SmartEduApplication.java
│   ├── src/main/resources/
│   │   ├── application.yml  # 配置文件
│   │   └── mapper/          # MyBatis XML
│   └── pom.xml
└── smartedu-ui/             # Vue 3 前端
    ├── src/
    │   ├── api/             # API 接口
    │   ├── assets/          # 静态资源
    │   ├── components/      # 组件
    │   ├── layout/          # 布局
    │   ├── router/          # 路由
    │   ├── store/           # 状态管理
    │   ├── styles/          # 样式
    │   ├── utils/           # 工具
    │   ├── views/           # 页面
    │   ├── App.vue
    │   └── main.ts
    ├── index.html
    ├── package.json
    ├── vite.config.js
    └── tsconfig.json
```

## 技术栈

### 后端
- Spring Boot 3.2
- Spring Security
- MyBatis-Plus
- MySQL 8.0
- JWT
- Swagger/OpenAPI

### 前端
- Vue 3
- Vite
- TypeScript
- Element Plus
- Pinia
- Vue Router
- Axios
- ECharts

## 快速开始

### 数据库
从零初始化执行一份脚本即可（19 张表 + 4 个演示账号，可重复执行）：

```bash
mysql -u root -p < database/schema.sql
```

本机已有 `smartedu_platform` 库时跳过这一步。连接信息通过环境变量注入，
本地写在 `.vscode/backend.env`（`SPRING_DATASOURCE_USERNAME` / `SPRING_DATASOURCE_PASSWORD`）。

### 后端启动
```bash
cd smartedu-backend
mvn spring-boot:run
```
访问 http://localhost:8080/api/swagger-ui.html 查看 API 文档

### 前端启动
```bash
cd smartedu-ui
npm install
npm run dev
```
访问 http://localhost:3000

### 在 VS Code 里一键启动
打开项目后按 `F5` 启动前端；需要后端时在 Run and Debug 里选
「后端 · Spring Boot」或「全栈 · 后端 + 前端」。

### Docker 一键启动
```bash
cp .env.example .env        # 可选：改密码、端口、AI Key
docker compose up -d --build
```
- 前端：http://localhost:3000（nginx 托管构建产物，`/api` 反代到后端）
- 后端：http://localhost:8080/api
- MySQL：宿主映射 3307（避免和本机 3306 冲突），首次启动自动执行 `database/schema.sql`
- 停止：`docker compose down`（加 `-v` 会连同数据库数据一起删除）

## 端到端测试

```bash
python3 scripts/e2e-smoke.py
# 指定后端地址：
E2E_BASE_URL=http://localhost:18080/api python3 scripts/e2e-smoke.py
```

脚本会用 `admin` / `teacher001` / `student001`（密码均 `123456`）跑通登录、课程、
作业发布与提交、AI 批改与解析、学情分析、问答大厅、视频、新闻、课堂评估等约 66 项检查，
并创建 `E2E-` 前缀的测试数据。需要后端已启动并配置好 AI Key（见 `AI_CONFIG.md`）。

## 核心功能

### 学生端
- 知识图谱可视化
- 个性化学习计划生成
- 错题智能分析
- 虚拟答疑大厅

### 教师端
- 作业自动批改
- 学情分析报告
- 课堂效果评估

## 测试账号

| 用户名 | 密码 | 角色 |
|--------|------|------|
| admin | 123456 | 管理员 |
| mjj | 123456 | 教师 |
| mjj1 | 123456 | 学生 |

> 初始导入的 `student001` / `teacher001` / `admin001` 密码哈希无效，暂不可登录。

## 开发团队

SmartEdu Team

## 小智（P0）

小智是平台级系统智能体：Node sidecar 跑 DSH 运行时，通过 MCP 调用 Spring Boot 的业务工具。

```bash
# 1) 后端（MCP 在 /api/mcp，每会话 Token 鉴权）
cd smartedu-backend
mvn spring-boot:run -Dspring-boot.run.arguments="--xiaozhi.runtime-url=http://127.0.0.1:8090"

# 2) sidecar
cd xiaozhi-runtime
PORT=8090 \
MCP_URL=http://127.0.0.1:8080/api/mcp \
DSH_HOME=/tmp/xiaozhi-dsh \
DSH_NODE_MODULES="$(pwd)/node_modules" \
DEEPSEEK_API_KEY=sk-... \
node src/server.mjs
```

sidecar 启动时会生成 `xiaozhi` profile，只挂载 MCP 工具（不含 shell/文件工具）。
管理端「运维台 → 小智」可新建会话、发指令、查看事件与草稿；P0 只会生成新闻草稿，
不会发布或删除。端到端脚本：

```bash
E2E_BASE_URL=http://127.0.0.1:8080/api python3 scripts/e2e-xiaozhi.py
```

## 新闻工作室（小智 · 新闻编辑）

管理员端 `/admin/news` 已重做为新闻工作室：

- 「智能抓取」由小智从 IT之家 抓取（单次 ≤10 条），生成站内 HTML 并直接发布
- 「新增新闻」用对话描述，小智通过 SearXNG 联网搜索、生成 HTML，先存「待确认」
- 新闻推荐位 6 条，首页轮播直接展示；点击进入站内 `/news/:id`
- 新闻正文为清洗后的 HTML，图片下载到 `uploads/news/`，不再跳转外站

启动 SearXNG（可选，仅对话搜索需要）：

```bash
docker compose up -d searxng
```

已有库需要执行：

```bash
mysql -u root -p < database/migrations/2026-12-08-news-studio.sql
```

## 开发计划

跨模块的长期目标与待重做功能记录在 [docs/DEVELOPMENT_PLAN.md](docs/DEVELOPMENT_PLAN.md)。
