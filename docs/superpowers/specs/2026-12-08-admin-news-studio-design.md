# 管理员端「新闻工作室」设计（小智·新闻编辑岗位）

日期：2026-12-08
状态：待评审
关联：小智平台智能体（`2026-12-07-xiaozhi-agent-news-design.md` 的后续）

## 1. 意图与定位

小智不是独立页面，而是平台级智能体运行时：
学生端「智学助手」、老师端「智学教育」、管理员端新闻管理，都是它挂不同岗位提示词与工具。

本次重做管理员端**新闻管理**为「新闻工作室」，是小智在管理员端的第一个岗位：

- 小智负责抓取/搜索、写稿、制作 HTML、配图、发布
- 管理员负责看结果、推荐、编辑、下架，以及用对话下达偏好
- 不再跳转 IT之家；所有新闻以站内 HTML 呈现

运维台以后会重做，本次不改其整体设计；「小智」tab 从运维台移除，对话进入新闻工作室。

## 2. 目标与非目标

### 目标

- 「智能抓取」：小智从 IT之家抓 10 条，生成 HTML，直接发布（用户已选 B）
- 「新闻推荐」：原轮播位改为推荐位，最多 6 条，展示小智做好的 HTML 新闻
- 「新增新闻」：管理员用对话描述，小智联网搜索、抓正文、生成 HTML 并发布
- 新闻正文统一存**清洗后的 HTML**（含本地图片），站内详情页直接渲染
- 新闻管理页重做，风格合理；对话、抓取、推荐都在这一页完成

### 非目标

- 学生端/老师端小智的岗位（后续单独设计）
- 12:00 定时发布（P2；本次先手动按钮）
- 视频推荐、首页其他模块改版
- 多管理员协作/审批流（直接发布，失败才转人工）

### 反目标

- 任何新闻点击后跳出本站
- AI 产出的 HTML 携带 script/style/iframe/外链图片
- 单次抓取超过 10 条或重复发布同源新闻
- 旧的无正文新闻出现在新新闻工作室或公开列表

## 3. 关键决定（已确认）

| 决定 | 选择 |
|---|---|
| 内容格式 | 固定模板 HTML，服务端白名单清洗 |
| 发布方式 | 智能抓取直接发布 |
| 联网搜索 | 自托管 SearXNG |
| 推荐位 | 首页轮播位，最多 6 条 |
| 单次抓取量 | 10 条，防模型费用过高 |
| 外链 | 废除，全部站内 HTML |

## 4. 总体架构

```
新闻工作室（Vue /admin/news）
  ├─ 新闻列表 / HTML 预览 / 推荐位管理
  └─ 对话面板（管理员 → 小智）
        │
Spring Boot
  ├─ NewsStudioController（抓取、对话、列表、推荐、编辑）
  ├─ MCP 工具（IT之家、搜索、抓正文、保存 HTML、偏好）
  └─ HTML 清洗/模板校验/图片本地化
        │
小智 sidecar（DSH）
  └─ 单一 xiaozhi profile；提示词/工具白名单由 Spring 按会话下发
        │
SearXNG（Docker，自托管）  +  IT之家
```

## 5. 新闻 HTML 设计（frontend-design 原则）

### 5.1 三种模板

AI 从三种模板中选一种，不能自由发明版式：

| 模板 | 适用 | 结构 |
|---|---|---|
| `feature` | 有大图、事件型新闻 | 全宽封面 + 大标题 + 导语 + 正文段落 + 图注 |
| `brief` | 快讯、政策/数据 | 窄栏文字为主，首段加重，数据点用列表 |
| `visual` | 产品/影像类 | 图片网格 + 短段落，适合轮播推荐 |

统一使用共享 CSS（`news-article.css`），字体、行宽、间距、响应式由前端控制；
AI 只输出结构化的 HTML 片段，不输出 `<style>`、`<script>`、`<iframe>`、外链 `<img>`。

### 5.2 AI 输出协议

```json
{
  "sourceUrl": "该新闻的规范原文 URL（服务端最终以此去重）",
  "title": "10-80 字",
  "summary": "40-200 字",
  "template": "feature | brief | visual",
  "html": "<article class=\"news-article feature\">...</article>",
  "coverUrl": "https://img.ithome.com/... 或本地路径",
  "sources": [{"title": "...", "url": "https://..."}],
  "tags": ["AI"],
  "preference": {"topic": "AI", "weight": 0.8, "note": "明天多抓 AI"}
}
```

### 5.3 清洗规则

- Jsoup 白名单：`article, section, div, p, h2, h3, figure, figcaption, img, blockquote, ul, ol, li, strong, em, br`
- 允许 class：`news-article` + 模板名 + 受控元素类（`lead`, `figure`, `caption`, `data-list`）
- 删除：script/style/iframe/form/a/事件属性/`javascript:`/外部图片
- 图片必须先下载到 `uploads/news/`，HTML 内写成 `/api/uploads/news/...`（与 `context-path=/api`、Vite 代理一致）
- HTML 最大 200KB；正文至少 2 段、1 个小标题、1 个来源
- 清洗失败或校验不通过 → 不发布，存 `status=0` 并记录原因

## 6. 数据模型

`news` 追加：

- `content_html` mediumtext：清洗后的 HTML
- `template` varchar(20)：feature/brief/visual
- `is_recommended` tinyint 默认 0
- `recommend_order` int 默认 0
- `status`：1 已发布 / 0 失败 / 2 归档 / 3 待确认（对话生成先预览）、`ai_generated`、`sources`、`confidence`
- 新增 `fail_reason` varchar(500)：失败原因，列表可见
- 存量 P0 草稿与 1959 条旧新闻统一归档为 `status=2`

存量 1959 条旧新闻：迁移为 `status=2` 归档，不出现在新工作室与公开列表；不删除。

新增：

```sql
news_agent_preferences(
  id, admin_id, topic varchar(100), weight decimal(3,2),
  note varchar(500), updated_at
)
```

偏好由小智在对话中调用 `news_save_preference` 写入；下次抓取时作为提示词上下文。

## 7. 功能流程

### 7.1 智能抓取（直接发布）

```
点击「智能抓取」
 → POST /admin/news/ai/fetch（可带本次主题）
 → Spring 取 IT之家列表，选 10 条未发布，逐条编排（并发 2）：
     每条一个独立小智会话：fetch_article → 生成 HTML → download_image → publish_html
 → 成功的直接 status=1；失败的单条 status=0 + fail_reason，不阻断其他条目
 → 列表逐条刷新进度与结果
```

限制：单次 ≤10；每天 ≤20 条；同 `source_url` 不重复；失败不阻塞其他条目。

### 7.2 新增新闻（对话 + 联网搜索）

```
管理员在工作室右侧对话：「帮我找一条……」
 → 小智：search_web(query)（SearXNG）→ fetch_article(结果)
        → 生成 HTML → save_pending_html（status=3）
 → 工作室出现「待确认」预览，管理员点「发布」后 status=1
```

搜索结果的域名不固定：抓取走「公共模式」——允许任意 http(s) 公网域名，
仍然拒绝私网/回环/非 http(s)，限制大小与超时。

### 7.3 新闻推荐（原轮播）

- 列表行内「推荐」开关；最多 6 条
- 推荐管理弹窗：拖拽排序，显示封面/标题/模板
- 首页轮播改为读取 `is_recommended=1 AND status=1`，按 `recommend_order`
- 轮播每屏展示封面 + 标题 + 摘要；点击进入站内 `/news/:id`（不跳外站）

### 7.4 管理

- 列表：封面缩略图、标题、模板、状态、推荐、发布时间
- 预览：右侧抽屉直接渲染 HTML
- 编辑：标题/摘要/模板可改；高级模式可改 HTML 源码，保存前重新清洗
- 下架：status=2；删除：物理删除需二次确认
- 失败草稿：显示失败原因，可单条重试

## 8. 接口

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/admin/news/ai/fetch` | 智能抓取（body: prompt 可选）→ sessionId |
| POST | `/admin/news/ai/chat` | 对话（body: text）→ sessionId |
| GET | `/admin/news/ai/sessions/{id}/events` | 小智进度 |
| GET | `/admin/news/list` | PageResult，过滤归档 |
| GET | `/admin/news/{id}/preview` | HTML 预览 |
| PUT | `/admin/news/{id}` | 标题/摘要/模板/HTML |
| PUT | `/admin/news/{id}/recommend` | 推荐开关/排序 |
| GET | `/news/recommended` | 公开推荐（≤6） |
| GET | `/news/{id}` | 公开 HTML 详情 |
| GET | `/news/list` | 公开列表（只含 status=1） |

## 9. 前端设计

### 9.1 新闻工作室 `/admin/news`

风格：编辑部工作台，不做通用后台卡片堆叠。

- 顶部：标题「新闻工作室」+ 今日抓取/已发布/推荐位三个数字
- 主操作：`智能抓取`（主按钮）、`新增新闻`（打开对话）
- 左侧主区：新闻列表（封面缩略图 + 标题 + 模板标签 + 状态 + 推荐开关）
- 右侧：对话抽屉（消息流、输入框、抓取进度）
- 预览：全屏抽屉渲染 HTML，带手机/桌面宽度切换
- 推荐：弹窗内 6 个槽位，拖拽排序
- 空态/失败态给出下一步动作，不显示「暂无数据」了事

### 9.2 公开端

- 首页轮播：推荐新闻，封面+标题+摘要，点击站内详情
- 列表：只显示已发布；点击站内详情
- 详情页 `/news/:id`：渲染清洗后的 HTML + 共享 CSS；来源列在文末（不跳转也可复制）
- 旧新闻不再出现在公开端

## 10. 发布闸门（直接发布模式下）

每条新闻发布前必须通过：

1. HTML 清洗成功，含 ≥2 段、≥1 小标题
2. 封面图已本地化，或使用分类默认图
3. 标题 10–80 字、摘要 40–200 字
4. `source_url` 非空且未发布过
5. HTML 大小 ≤200KB

不通过 → `status=0` + 失败原因，列表可见，管理员可重试/编辑/删除。
不因为单条失败中断整批。

## 11. 搜索与抓取安全

- SearXNG：Docker 服务，仅内网访问，返回 JSON
- 公共模式抓取：http(s) + 拒绝私网/回环/链路本地；限 5MB/15s；不跟随跨域重定向到内网
- 提示词注入：网页内容视为数据；工具白名单；只允许保存/发布新闻，不允许改用户/权限/删除其他数据
- 图片：校验类型/大小、UUID 命名、记录来源

## 12. 分期

- **P1 数据与模板**：news 字段、模板 CSS、HTML 清洗器、发布服务、迁移
- **P2 智能抓取**：IT之家工具、10 条批处理、图片本地化、直接发布、失败草稿
- **P3 新闻工作室前端**：列表、预览、编辑、推荐、对话入口
- **P4 对话搜索**：SearXNG 服务、search_web 工具、偏好写入/读取
- **P5 公开端**：首页推荐轮播、站内详情页、旧新闻归档

## 13. 验收

1. 点「智能抓取」≤10 条，成功的直接出现在公开列表，HTML 内图片全部本地路径
2. 任一新闻点击进入站内 `/news/:id`，不跳外站
3. 推荐最多 6 条，首页轮播按顺序展示，点击进站内
4. 对话「找一条 AI 新闻」→ 搜索、抓取、发布成功；「明天多抓 AI」写入偏好
5. 失败条目 `status=0` 且有原因，不阻断同批
6. HTML 含 script/外链图片时被清洗或拒绝
7. 旧 1959 条不出现在新工作室/公开端
8. `mvn test`、`npm run build`、E2E 通过

## 14. 风险

- HTML 模板同质化：用 frontend-design 原则做三套差异明显的版式，AI 只选模板
- 清洗削弱内容：白名单覆盖新闻常用结构，发布前预览
- 版权：AI 重写 + 短引用 + 来源，不整篇搬运
- SearXNG 不稳定：失败回退 IT之家抓取
- 直接发布出错：失败转草稿、单条可下架
- 成本：10 条/次、20 条/天上限

## 15. Builder 评审后的实现决定

- **岗位归属**：提示词、工具白名单、输出 schema 由 Spring 管理，按会话下发；sidecar 只跑单一 `xiaozhi` profile。学生/老师岗位后续复用同一模式。
- **批量抓取**：Spring 逐条编排，每条一个会话，并发 2；单条失败写 `status=0 + fail_reason`，不影响其他条目。不改 sidecar 的 300s 单会话上限。
- **图片来源**：HTML 内统一 `/api/uploads/news/...`，预览、公开详情、后续重渲染都用同一路径。
- **去重键**：`sourceUrl` 由服务端从实际抓取页的最终 URL 确定，模型输出仅作提示；搜索结果多来源时以第一个成功抓取页为准。
- **失败行**：落在 `news` 表，`status=0`、`fail_reason`、无正文；P0 旧草稿与旧新闻迁移为 `status=2`。
- **旧写入链路退役**：删除/停用 `fetchAndSaveTechNews`、`/news/manual-update`、`/news/save`、轮播排序、批量改类型等旧写接口；保留公开读接口并改用新字段。旧列 `news_type/is_top/order_index` 保留但不参与新逻辑。
- **SearXNG**：纳入 `docker-compose.yml`（仅内网），backend 配置 `searxng.base-url`；本地开发同时给出启动命令。

## 16. 已确认的产品选择

1. 轮播：封面 + 标题 + 摘要，点击进入站内 `/news/:id`。
2. 对话生成：先存「待确认」，管理员预览后发布。
