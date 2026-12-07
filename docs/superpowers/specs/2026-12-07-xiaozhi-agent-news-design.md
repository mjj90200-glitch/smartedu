# 小智：系统智能体与新闻业务 设计

日期：2026-12-07
状态：待评审
取代：`2026-12-07-agent-foundation-news-skill-design.md`（被本文覆盖）

## 1. 意图

平台需要一个**系统级员工「小智」**：它有自己的岗位、权限、记忆和工作台，
能接收目标、拆解任务、调用系统能力、按策略自主执行，只在越权或高风险时找人。

第一版**接入 DSH SDK** 作为智能体内核；未来用自研 SDK 替换。
新闻模块是小智的第一份工作，用来验证整条链路。

## 2. 目标与非目标

### 目标

- 小智可在管理端对话派活，也可被定时/事件触发
- 业务能力通过 MCP 暴露给智能体，权限与审批留在 Spring Boot
- 新闻：IT之家 → 小智生成站内结构化新闻 → 12:00 自动发布（带闸门）
- 站内详情页，不跳外站；图片落本地
- 全过程可回放、可审批、可下架

### 非目标

- 自研 SDK（后期替换，见 §9）
- 多员工/子智能体团队（P3 之后）
- 搜索 API、通用 RSS 订阅系统
- 视频/用户/课程等其他能力（只留扩展位）

### 反目标

- 智能体绕过 Spring Boot 直接写数据库
- 网页内容能改变工具权限或触发删除/改角色
- 同一篇新闻重复发布或覆盖人工编辑

## 3. 约束

- 后端 Spring Boot 3.2 / Java 17；前端 Vue 3；MySQL 8
- DSH SDK：Python 3.10+，MIT，当前 `0.2.0-rc.2`（RC，须锁定版本）
- 运行时以**独立 sidecar** 部署；不嵌入 Java 进程
- 业务工具走 MCP `streamable-http`；DSH `dsh-mcp-client` 支持该传输
- 新表/字段必须进 `database/schema.sql`，并提供幂等迁移脚本
- 只允许 IT之家一个来源（P1 再扩）

## 4. 总体架构

```
Vue 管理端
  ├─ 小智对话 / 任务 / 审批收件箱
  └─ 新闻草稿 / 详情页
        │ HTTPS
Spring Boot（控制平面）
  ├─ /mcp            业务能力（MCP streamable-http）
  ├─ /admin/xiaozhi  会话、事件、审批
  ├─ 新闻/权限/审计   业务与策略
  └─ XiaozhiRuntimeClient ──HTTP──> 小智 sidecar（Python + DSH SDK）
                                        ├─ agent-loop / session
                                        ├─ mcp-client → /mcp
                                        └─ DeepSeek
```

**关键边界**：智能体永远不碰数据库，只通过 MCP 工具调用业务接口；
Spring Boot 决定「这个工具能不能执行、要不要审批」。

## 5. 可替换的 SDK 边界

Java 侧只依赖一个接口：

```java
public interface XiaozhiRuntime {
    String createSession(String title, Long operatorId);
    String sendMessage(String sessionId, String text);
    void cancel(String sessionId);
    List<RuntimeEvent> events(String sessionId, long afterSeq);
}
```

第一版实现 `DshRuntimeClient`（HTTP 调 sidecar）。
未来自研 SDK 只需实现同一个 HTTP 契约，Spring Boot、MCP 工具、前端全部不动。

sidecar 对外 API（自研 SDK 也要实现）：

```
POST /v1/sessions                     {title} → {sessionId}
POST /v1/sessions/{id}/messages       {text}  → {messageId}
GET  /v1/sessions/{id}/events?after=  SSE / JSON 事件流
POST /v1/sessions/{id}/cancel
GET  /health
```

## 6. sidecar 设计

**形态：Node 进程 supervisor + 每个会话一个 `dsh` 子进程。**

`dsh --profile sdk` 才是真正的运行时（stdio JSON-RPC）；Python SDK 只是该协议的客户端，
且不在当前打包里。因此 sidecar 自己管理子进程更可控。

- sidecar 依赖固定版本的 `@deepseek-ai/dsh`
- `POST /v1/sessions` 时 `spawn dsh --profile xiaozhi`，每个会话一个子进程
- 子进程环境：`DEEPSEEK_API_KEY`、`MCP_URL`（`http://backend:8080/api/mcp`）、
  `MCP_TOKEN`（本会话专用）、`DSH_SYSTEM_PROMPT`（岗位提示词）、`DSH_HOME`、临时 workspace
- sidecar 说换行分帧 JSON-RPC：`initialize` → `session/prompt` → 收 `session.event` / `session.status`
- 子进程崩溃/超时：标记会话失败，保留已产生的事件，不自动重跑
- 空闲超时回收子进程；并发上限 2；不暴露公网
- `xiaozhi` profile = sdk-minimal 之上打 patch：禁用 shell、挂 `dsh-mcp-client`、
  只保留 MCP 工具；提示词由 `DSH_SYSTEM_PROMPT` 注入（不支持时降级为首条 developer 消息）
- 版本锁定在镜像里，升级需回归

## 7. 权限与审批

工具元数据：

| 字段 | 说明 |
|---|---|
| `module` | news / user / video / course |
| `risk` | READ / WRITE / PUBLISH / DELETE |
| `approval` | AUTO / CONFIRM |
| `idempotent` | 是否可安全重试 |

默认策略：

- READ、草稿写入：自动
- 发布：满足闸门自动；否则进审批
- 删除、改角色、对外通知：必须审批
- 任何工具都不提供「执行 SQL / 命令 / 改权限」

MCP 服务端做二次校验：角色、参数、资源归属、频率、每日配额。

## 8. 新闻模块

### 8.1 流程（每天 12:00）

```
Spring 定时任务
  → 给「新闻编辑」session 发消息：执行今日新闻任务
  → 小智：
      list_ithome_items(limit=20)
      → 选 3~5 条（避开已发布/已草稿）
      → fetch_article(url) × N
      → check_duplicate × N
      → download_image(封面)
      → 生成结构化稿
      → save_news_draft × N
      → publish_news × N（门禁在服务端）
  → 结果汇报：发布几条、待审几条、失败原因
```

### 8.2 结构化内容

AI 输出 JSON，服务端校验后入库：

```json
{
  "title": "10-80 字",
  "summary": "40-200 字",
  "blocks": [
    {"type":"paragraph","text":"..."},
    {"type":"heading","text":"..."},
    {"type":"image","localPath":"/uploads/news/x.jpg","caption":"..."},
    {"type":"quote","text":"≤200 字"},
    {"type":"list","items":["..."]}
  ],
  "tags": ["AI"],
  "sources": [{"title":"...","url":"..."}],
  "confidence": 0.82
}
```

禁止原始 HTML；至少 1 来源、2 内容块；校验失败给模型一次修复机会。

### 8.3 发布闸门

自动发布需同时满足：来源 ≥1、封面本地化成功、blocks ≥2、
标题/摘要长度合规、无重复、敏感词通过、`confidence ≥ 0.75`。
否则 `save_news_draft` 成功但 `publish_news` 返回 `PENDING_APPROVAL`，
在管理端收件箱等人工处理。每日自动发布上限 8 条。

### 8.4 图片

优先级：原文 OG/首图 → 分类默认图。下载校验 Content-Type/大小（≤5MB）、
禁私网、UUID 命名、记录来源。失败不阻塞发布，但会降低置信度。

### 8.5 站内展示

- 首页轮播/列表改为 `/news/:id` 内部跳转
- 详情页渲染 blocks；来源列表在文末
- 存量 1959 条无 blocks：降级为摘要 + 封面 + 「阅读原文」，不回填
- 公共接口只返回 `status=1`

### 8.6 管理端

- 小智 tab：会话列表、对话、事件时间线、取消/重试
- 新闻草稿：预览、编辑、发布、丢弃
- 审批收件箱：待发布/待操作，一键通过/拒绝
- 运行失败与配额告警

## 9. 数据模型

新增：

```sql
xiaozhi_sessions(id, title, runtime_session_id, status, created_by,
                 started_at, ended_at, error_message)
xiaozhi_events(id, session_id, seq, type, payload_json, created_at)
xiaozhi_approvals(id, session_id, action, payload_json, status,
                  created_at, decided_by, decided_at, decision_note)
```

`news` 追加：`status`(0 草稿/1 发布/2 下架，默认 1)、`ai_generated`、
`sources`、`confidence`、`content_blocks`、`agent_run_id`。

迁移：`database/migrations/2026-12-07-xiaozhi-news.sql`（幂等），同步更新 baseline。

## 10. 安全

- MCP `/mcp` 需要共享 Token，仅内网/本机可访问
- 工具参数强校验；资源归属校验；每日配额
- 提示词注入：抓取内容视为数据，系统提示明确边界；工具白名单
- SSRF：域名白名单（ithome.com/img.ithome.com）、禁私网、限重定向
- 审计：所有工具调用写 `xiaozhi_events`，保留 90 天
- 密钥只在 sidecar 环境变量，不进库、不进日志

## 11. 分期

**P0 打通链路**
sidecar + MCP + 3 个工具（list/fetch/save）+ 管理端手动「试运行」→ 一条草稿

**P1 新闻可用**
图片下载、去重、发布工具、详情页、草稿/审批页

**P2 自动**
12:00 定时、发布闸门、收件箱、一键下架

**P3 扩展**
更多能力（视频审核、用户管理、学情报告）；自研 SDK 替换

## 12. 验收

1. 管理端对小智说「跑一次新闻」，产生 ≥1 条草稿，事件时间线完整
2. 草稿含 ≥2 块内容、本地封面、来源链接；公开列表不出现草稿
3. 12:00 任务能自动发布通过闸门的新闻，低置信度进审批
4. 未注册工具、越权参数、私网 URL 均被拒绝
5. 网页中的注入文本不改变工具序列、不产生越权动作
6. 存量新闻详情页降级展示，不白屏
7. `mvn test` 通过；sidecar 有健康检查与超时

## 13. 风险

- DSH SDK RC 版本变化：锁定版本 + 适配层隔离
- Python sidecar 运维：健康检查、日志、重启、资源限制
- 版权：只存 AI 重写 + 短引用 + 来源
- 模型幻觉：来源校验 + 置信度 + 人工收件箱
- 成本：单次运行 token 上限、每日配额
- IT之家改版/RSS 变动：监控与告警

## 14. 部署前

- sidecar 镜像化与版本锁定
- MCP Token 轮换
- 运行/成本看板
- 失败告警接入


## 15. Builder check 收敛

### 15.1 运行形态（对应 Q1）

采用 **Node supervisor + 每会话一个 `dsh` 子进程**，不用 Python SDK、不在 Java 里嵌运行时。
事件只认 JSON-RPC 的 `session.event` / `session.status`，不依赖 tail JSONL 当主来源；
JSONL 仅作为排障备份。

### 15.2 会话身份与 MCP（对应 Q2）

- Spring 创建会话时生成 **一次性 MCP Token**，只存哈希；同时落 `actor_id`、`mode`（manual/scheduled）、
  配额与会话 ID
- sidecar 把 Token 注入子进程环境；`dsh-mcp-client` 以 `Authorization: Bearer` 调 `/api/mcp`
- MCP 服务端按 Token 解析会话上下文：`tools/list` 只返回该会话允许的工具，
  工具调用按 actor/mode 做权限判断
- 工具参数里**不出现** sessionId/actor/mode，避免模型伪造；身份只来自 Token

### 15.3 审批语义（对应 Q3）

- `publish_news` 被闸门拦下时，写 `xiaozhi_approvals`，固定 `tool + args + draft revision hash`
- 人工通过后由 **Spring 自己执行**发布，不重新唤醒智能体
- 草稿在审批后被编辑 → revision 不匹配，审批失效，需重新提交
- 人工审批可以突破每日自动发布上限，但会记审计；其余硬限制（来源、图片、重复）不绕过
- 一次运行结束时，「待审 N 条」= 本次产生的 pending approvals 数；草稿保持草稿状态

### 15.4 旧 RSS 任务（对应 Q4）

- 停用 02:00 `NewsUpdateTask`（`news.legacy-fetch.enabled=false` 默认关闭），不做回退抓取
- 12:00 任务失败即无新闻，通过告警暴露，不引入第二套入库路径
- 存量 1959 条 `status=1`，作为已发布历史保留

### 15.5 会话生命周期（对应 Q5）

- 新闻任务：**每次运行一个新会话**，不跨天记忆；去重与配额以数据库为准
- 交互对话：会话在 sidecar 存活期间保持；sidecar 重启后标记失败，用户开新会话
- `xiaozhi_sessions.runtime_session_id` 记录运行时 ID，便于排障

### 15.6 提示词与工具白名单归属（对应 Q6）

- 岗位提示词、允许工具、输出 schema 都由 **Spring 管理**（DB 或配置文件），随 `POST /v1/sessions` 下发
- sidecar 只负责注入与执行，不内置业务提示词；这样未来换 SDK 时行为不变
- sidecar 通过 `DSH_SYSTEM_PROMPT` 注入；若该 profile 不支持，降级为首条 developer 消息
- MCP 侧再按 Token 做一次工具白名单，双保险

### 15.7 并发、重试与预算（对应 Q7）

- 当前单后端实例；12:00 任务用 MySQL `GET_LOCK('xiaozhi_news', 0)` 防重入
- `news.source_url` 加唯一索引（已核对：1959 条无重复、无空值）
- `save_news_draft` 按 `source_url` 幂等：已存在同源草稿则更新
- 预算分工：sidecar 管单会话墙钟超时（300s）与步数；Spring 管每日运行次数、每日发布上限、
  token 汇总（从 `session.status`/usage 事件累计）
- 失败重试只允许人工触发；自动重试会导致重复草稿

### 15.8 其他修正

- MCP 端点因 `context-path` 实际为 `/api/mcp`
- `news` 增加唯一索引 `uk_news_source_url`
- `xiaozhi_approvals` 增加 `args_hash`、`news_revision`
- `xiaozhi_sessions` 增加 `mode`、`actor_id`、`mcp_token_hash`
