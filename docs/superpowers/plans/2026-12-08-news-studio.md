# 管理员端新闻工作室 实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 把 `/admin/news` 重做成「新闻工作室」：小智抓取/搜索、生成清洗后的 HTML 新闻并发布，管理员预览、推荐（6 条）、编辑，首页与详情全部站内呈现。

**Architecture:** Spring 管理岗位提示词/工具/发布策略；小智 sidecar 仍是通用运行时。智能抓取由 Spring 逐条编排（每条一个会话，并发 2）；对话生成先存 `status=3` 待确认。HTML 由 AI 按三套模板生成，服务端 Jsoup 清洗、图片本地化后入库。

**Tech Stack:** Spring Boot 3.2、MyBatis-Plus、jsoup、SearXNG（Docker）、DSH sidecar、Vue 3 + Element Plus、frontend-design skill。

**Spec:** `docs/superpowers/specs/2026-12-08-admin-news-studio-design.md`

## Global Constraints

- 新闻正文只存清洗后的 HTML；禁止 script/style/iframe/外链图片/事件属性
- 图片统一 `/api/uploads/news/...`；不跳外站
- `status`：1 已发布 / 0 失败 / 2 归档 / 3 待确认
- 智能抓取单次 ≤10、每天 ≤20；并发 2；单条失败不阻断
- 智能抓取直接发布；对话生成先 `status=3`，管理员确认后发布
- 推荐位最多 6 条，按 `recommend_order`
- 旧新闻与 P0 草稿归档 `status=2`，不出现在新工作室/公开端
- 旧写接口（manual-update、save、carousel order、batch type、legacy task）退役
- 运维台只移除「小智」tab，其他不动

## Review Focus

| 输入/条件 | 合理预期 | 归属任务 |
|---|---|---|
| HTML 含 `<script>` / `onerror` / 外链图 | 清洗或整条拒绝，不入库 | Task 2 |
| 模型返回的 HTML 结构不符合模板 | 拒绝发布，status=0 + fail_reason | Task 3 |
| 同一 sourceUrl 重复抓取/对话 | 不重复发布，返回冲突提示 | Task 3 |
| 10 条中第 3 条抓取失败 | 其余 9 条正常发布，失败行可重试 | Task 5 |
| SearXNG 不可用 | 对话明确提示，回退 IT之家或失败，不挂起 | Task 7 |
| 推荐第 7 条 | 拒绝或提示先移除 | Task 3/8 |
| 旧新闻 | 不出现在新列表/公开端 | Task 1/10 |
| 未授权用户 | 所有 /admin/news/** 仅 ADMIN | Task 8 |

---

### Task 1: 数据迁移与实体

**Files:**
- Create: `database/migrations/2026-12-08-news-studio.sql`
- Modify: `database/schema.sql`
- Modify: `smartedu-backend/src/main/java/com/smartedu/entity/News.java`
- Create: `smartedu-backend/src/main/java/com/smartedu/entity/NewsAgentPreference.java`
- Create: `smartedu-backend/src/main/java/com/smartedu/mapper/NewsAgentPreferenceMapper.java`

**Interfaces:**
- Produces: `news.content_html/template/is_recommended/recommend_order/fail_reason`；表 `news_agent_preferences`

- [ ] Step 1: 幂等迁移

`content_html mediumtext`, `template varchar(20)`, `is_recommended tinyint default 0`,
`recommend_order int default 0`, `fail_reason varchar(500)`；
`UPDATE news SET status=2 WHERE status<>1`（旧新闻/P0 草稿归档）；
`CREATE TABLE IF NOT EXISTS news_agent_preferences(...)`。

- [ ] Step 2: baseline 同步 + 空库导入验证

Run: `mysql -u root -p < database/schema.sql`（新库）；迁移连续执行两次。
Expected: 无语法错误，字段/表存在。

- [ ] Step 3: 实体

`News` 加字段；`NewsAgentPreference` 字段 `id/adminId/topic/weight/note/updatedAt`。

- [ ] Step 4: Commit

```bash
git add database/migrations/2026-12-08-news-studio.sql database/schema.sql smartedu-backend/src/main/java/com/smartedu/entity/News.java smartedu-backend/src/main/java/com/smartedu/entity/NewsAgentPreference.java smartedu-backend/src/main/java/com/smartedu/mapper/NewsAgentPreferenceMapper.java
git commit -m "feat: add news studio schema and preferences"
```

---

### Task 2: 三套模板 + HTML 清洗器

**Files:**
- Create: `smartedu-ui/src/styles/news-article.css`
- Create: `smartedu-backend/src/main/java/com/smartedu/agent/news/NewsHtmlSanitizer.java`
- Create: `smartedu-backend/src/main/java/com/smartedu/agent/news/NewsTemplate.java`
- Test: `smartedu-backend/src/test/java/com/smartedu/agent/news/NewsHtmlSanitizerTest.java`

**Interfaces:**
- `enum NewsTemplate { FEATURE, BRIEF, VISUAL }`
- `String sanitize(String html)`：返回纯净 HTML，保留允许标签/class，图片必须 `/api/uploads/news/`
- `void validate(String html)`：至少 2 段、1 个 `h2`、≤200KB，否则抛 `BusinessException`

- [ ] Step 1: 用 frontend-design skill 产出三套 CSS 与骨架

`feature`：全宽封面 + 大标题 + 导语；`brief`：窄栏、首段加重、数据列表；
`visual`：图片网格 + 短段落。共享 CSS 变量、响应式、行宽 ≤75ch；在浏览器截图检查。

- [ ] Step 2: 写失败测试

- 含 `<script>alert(1)</script>` → 输出不含 script
- `<img src="https://evil.com/a.jpg">` → 被移除或拒绝
- `<p onclick="x()">` → 属性被清除
- 单段落 HTML → `validate` 抛异常

- [ ] Step 3: 运行失败

Run: `cd smartedu-backend && mvn -B test -Dtest=NewsHtmlSanitizerTest`
Expected: 编译失败。

- [ ] Step 4: 实现清洗器

jsoup `Safelist` 白名单 + 自定义 class 过滤；图片 src 必须以 `/api/uploads/news/` 开头；
去除 `a` 或强制 `rel=nofollow`（来源链接放文末，不在正文内跳转）。

- [ ] Step 5: 运行通过 + Commit

Run: `mvn -B test -Dtest=NewsHtmlSanitizerTest`
Expected: PASS。

---

### Task 3: 发布/待确认/推荐服务

**Files:**
- Create: `smartedu-backend/src/main/java/com/smartedu/agent/news/NewsStudioService.java`
- Create: `smartedu-backend/src/main/java/com/smartedu/agent/news/NewsHtmlPayload.java`
- Test: `smartedu-backend/src/test/java/com/smartedu/agent/news/NewsStudioServiceTest.java`

**Interfaces:**
- `record NewsHtmlPayload(String sourceUrl, String title, String summary, String template, String html, String coverUrl, List<Source> sources, Double confidence)`
- `Long publish(NewsHtmlPayload p, Long sessionId)` → status=1
- `Long savePending(NewsHtmlPayload p, Long sessionId)` → status=3
- `void publishPending(Long id)`
- `void setRecommended(Long id, boolean recommended, Integer order)`

- [ ] Step 1: 写失败测试

- 已发布同 sourceUrl → 抛 409
- `publish` 存 status=1、content_html、template
- `savePending` 存 status=3，不出现在公开查询
- 第 7 条推荐 → 抛 400

- [ ] Step 2: 实现 + 通过 + Commit

清洗 → 校验 → upsert（sourceUrl 唯一）；推荐数 <6；记录 `agent_run_id`。

---

### Task 4: MCP 新闻工具

**Files:**
- Create: `smartedu-backend/src/main/java/com/smartedu/agent/tools/SaveNewsHtmlTool.java`
- Create: `smartedu-backend/src/main/java/com/smartedu/agent/tools/SearchWebTool.java`
- Create: `smartedu-backend/src/main/java/com/smartedu/agent/tools/SavePreferenceTool.java`
- Modify: `smartedu-backend/src/main/java/com/smartedu/service/XiaozhiSessionService.java`（工具白名单）
- Test: `.../SaveNewsHtmlToolTest.java`

**Interfaces:**
- `news_save_published_html(payload)`、`news_save_pending_html(payload)`、`search_web(query,limit)`、`news_save_preference(topic,weight,note)`
- 白名单：P0 三工具 + 上述四个

- [ ] Step 1: 工具测试（schema、参数校验、sessionId 传递）
- [ ] Step 2: 实现工具并注册；MCP `tools/list` 能看到
- [ ] Step 3: 运行 + Commit

---

### Task 5: 智能抓取编排（10 条、并发 2）

**Files:**
- Create: `smartedu-backend/src/main/java/com/smartedu/agent/news/NewsFetchOrchestrator.java`
- Create: `.../dto/NewsFetchRequest.java`
- Test: `NewsFetchOrchestratorTest.java`

**Interfaces:**
- `List<Long> start(String topic, Long adminId)` → 会话 ID 列表
- 内部：取 IT之家 20 条 → 去重 → 取 10 → 固定线程池 2 → 每条创建会话并发送任务
- 单条失败写 `status=0 + fail_reason`；不抛出中断整批
- 每日计数（`status=1 AND DATE(publish_time)=today`）≥20 拒绝

- [ ] Step 1: 测试挑选/去重/上限/单条失败
- [ ] Step 2: 实现 + 通过 + Commit

---

### Task 6: 对话生成（待确认）

**Files:**
- Create: `smartedu-backend/src/main/java/com/smartedu/controller/NewsStudioController.java`（chat/create）
- Test: `NewsStudioControllerTest.java`

**Interfaces:**
- `POST /admin/news/ai/chat {text}` → `{sessionId}`，提示词为新闻编辑岗位 + 搜索/待确认工具
- `POST /admin/news/ai/fetch {topic?}` → `{sessions:[...]}`

- [ ] Step 1: 控制器测试（ADMIN、参数、会话创建）
- [ ] Step 2: 实现 + 通过 + Commit

---

### Task 7: SearXNG 集成

**Files:**
- Modify: `docker-compose.yml`
- Create: `searxng/settings.yml`
- Create: `smartedu-backend/src/main/java/com/smartedu/agent/news/SearchClient.java`
- Create: `.../SearchWebTool.java`
- Test: `SearchClientTest.java`

**Interfaces:**
- `List<SearchResult> search(String query, int limit)`；JSON `/search?q=&format=json`
- 配置 `searxng.base-url`；不可用时抛业务异常，工具返回明确错误

- [ ] Step 1: compose 服务（仅内网，`format: json`）
- [ ] Step 2: 客户端测试（JDK HttpServer fixture）
- [ ] Step 3: 实现 + 通过 + Commit

---

### Task 8: 工作室管理 API

**Files:**
- Create: `.../controller/NewsStudioController.java`
- Create: `.../vo/NewsStudioItemVO.java`
- Test: `NewsStudioControllerTest.java`

**Interfaces:**
- `GET /admin/news/list?status&keyword&pageNum&pageSize` → PageResult（不含归档）
- `GET /admin/news/{id}/preview` → `{html, template, title}`
- `PUT /admin/news/{id}` 标题/摘要/HTML（重新清洗）
- `PUT /admin/news/{id}/recommend {recommended, order}`
- `POST /admin/news/{id}/publish`（待确认→发布）
- `POST /admin/news/{id}/archive`、`DELETE /admin/news/{id}`

- [ ] Step 1: 测试权限/状态转换/推荐上限
- [ ] Step 2: 实现 + 通过 + Commit

---

### Task 9: 前端新闻工作室

**Files:**
- Rewrite: `smartedu-ui/src/views/admin/NewsManage.vue`
- Modify: `smartedu-ui/src/api/news.ts`（或新建 studio api）
- Create: `smartedu-ui/src/views/news/NewsDetail.vue`（Task 10）

**Interfaces:**
- 顶部统计（今日抓取/已发布/推荐位）+ 智能抓取 + 新增新闻
- 列表：封面/标题/模板/状态/推荐开关/操作
- 对话抽屉：消息流、输入、进度
- 预览抽屉：HTML + 桌面/手机宽度
- 推荐弹窗：6 槽拖拽排序

- [ ] Step 1: 按 frontend-design skill 做设计计划（颜色/字体/布局）
- [ ] Step 2: 实现页面与 API 对接
- [ ] Step 3: `vue-tsc` + `npm run build` + 浏览器截图自检
- [ ] Step 4: Commit

---

### Task 10: 公开端改造

**Files:**
- Modify: `smartedu-ui/src/views/home/Index.vue`
- Create: `smartedu-ui/src/views/news/NewsDetail.vue`
- Modify: `smartedu-ui/src/router/index.ts`
- Modify: `smartedu-backend/.../NewsController.java`

**Interfaces:**
- `GET /news/recommended` → 最多 6 条
- `GET /news/{id}` → `contentHtml`（只 status=1）
- 首页轮播封面+标题+摘要；点击 `/news/:id`
- 详情页 `v-html` 渲染（后端已清洗）

- [ ] Step 1: 后端推荐/详情
- [ ] Step 2: 前端轮播/详情/路由
- [ ] Step 3: 验证无外跳 + Commit

---

### Task 11: 退役旧写链路

**Files:**
- Modify: `NewsController.java`（删除 manual-update/save/carousel/order/batch）
- Modify: `task/NewsUpdateTask.java`（删除或保持 disabled）
- Modify: `AdminConsole.vue`（移除小智 tab）
- Modify: `api/news.ts`（移除旧方法）

- [ ] Step 1: 删除/停用旧接口，编译
- [ ] Step 2: 搜索前端旧调用，清理
- [ ] Step 3: 全量测试 + Commit

---

### Task 12: 端到端与验收

**Files:**
- Create: `scripts/e2e-news-studio.py`
- Modify: `README.md`

- [ ] Step 1: 智能抓取 ≤10 → 发布 → 首页推荐/详情
- [ ] Step 2: 对话 → 待确认 → 发布
- [ ] Step 3: 失败条目、推荐第 7 条、旧新闻隐藏
- [ ] Step 4: 全量测试 + 独立 review + PR

## 分期交付

1. Task 1–4：数据/HTML/发布/工具
2. Task 5–8：抓取/对话/搜索/API
3. Task 9–10：工作室前端 + 公开端
4. Task 11–12：清理 + 验收
