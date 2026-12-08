# DSH SDK 接入 Spike 结论（2026-12-07）

## 可用的启动方式

```bash
DSH_HOME=/path/to/home DEEPSEEK_API_KEY=sk-... \
  node <app>/node_modules/@deepseek-ai/dsh/lib/bin.js --profile sdk-minimal
```

- `--profile sdk` 是完整 coding profile（带 bash/read/write/web）
- `--profile sdk-minimal` 只带持久 shell，适合做业务智能体底座
- 模型调用**不要**把 `DEEPSEEK_BASE_URL` 设成 `https://api.deepseek.com`：
  适配器走 Anthropic Messages 根路径，默认是 `https://api.deepseek.com/anthropic`；
  覆盖时必须带 `/anthropic`，否则 404

## JSON-RPC 事实

- `initialize` 参数：`{provider:"deepseek-official", model:"deepseek-chat", cwd, maxTokens?}`
- `session/prompt` 参数：`{sessionId, contentBlocks:[{type:"text", text:"..."}]}`
- 事件：`session.event`（带 `seq/type/data`）、`session.status`（`running`/`idle`）
- `assistant/message` 里带 `usage`（input/output/total tokens）
- sessionId 在同一 DSH_HOME 下持久；重复使用会报 `session already exists`
- `shutdown` 正常退出

## MCP 事实

- `dsh-mcp-client` 支持 `streamable-http`，配置项是 `serverName/transport/url/headers`
- 工具在模型侧的名字是 `mcp__<serverName>__<tool>`
- 客户端先尝试 `server/discover`；**服务端必须对它返回 -32601**，客户端才会回退到
  `initialize`（DeepWiki 也是这么做的）
- 响应必须是 `text/event-stream`：`event: message` + `data: {...}`；普通 JSON 会被判定断连
- 支持 `initialize` → `notifications/initialized`(202) → `tools/list` → `tools/call`
- `tools/call` 结果：`{"content":[{"type":"text","text":"..."}],"isError":false}`
- GET /mcp 可以返回 405，不影响握手
- 用公开的 DeepWiki MCP 验证成功：`mcp__xiaozhi__ask_wiki_question` 等工具出现在模型工具表里

## 未解决 / 必须处理

- `sdk-minimal` 默认仍暴露 `bash` 工具；`--patch` 里 `disabled: true` 对
  `persistent-bash` / `terminal` / `subprocess` 未生效（dump 显示 disabled 但工具仍在）
  → P0 的 sidecar 必须提供**自定义 bundle**（复制 sdk-minimal 的 cordis.patch，
  去掉 subprocess/pty/terminal/persistent-bash 行），不能只靠 patch
- 系统提示词：`DSH_SYSTEM_PROMPT` 在 sdk-minimal 上生效；sidecar 每会话用环境变量注入
- Task 2 已改为**手写 Spring MVC MCP 服务端**，不引 Java SDK：
  SSE + `server/discover` 回 -32601 + 工具注册表，已用本地 stub 验证能调通 `ping_tool`

## 复现

`probe2.mjs` 会起 dsh、发 initialize/prompt、打印工具表与事件；`mcp-stub.mjs` 是
不完整 stub（仅用于说明握手，不要用于生产）；`min.patch.yml` 是 patch 尝试。
