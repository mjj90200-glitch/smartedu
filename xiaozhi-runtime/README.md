# xiaozhi-runtime

小智 sidecar：每个会话启动一个 `dsh` 子进程，对 Spring Boot 暴露 `/v1` HTTP API。

## 运行

```bash
npm install
PORT=8090 \
MCP_URL=http://127.0.0.1:8080/api/mcp \
DSH_HOME=/tmp/xiaozhi-dsh \
DEEPSEEK_API_KEY=sk-... \
DSH_MODEL=deepseek-chat \
npm start
```

## API

- `POST /v1/sessions` `{title,instructions,mode,mcpToken}` → `{sessionId}`
- `POST /v1/sessions/{id}/messages` `{text}`
- `GET /v1/sessions/{id}/events?after=N` → `{events:[{seq,type,payload}]}`
- `POST /v1/sessions/{id}/cancel`
- `GET /health`

## 注意

- sidecar 把 `mcpToken` 放进子进程环境，MCP 服务端据此识别会话
- `profile/mcp.patch.yml` 用于关闭 shell 类工具并挂 MCP；spike 发现 patch 的
  `disabled` 对部分条目可能无效，生产镜像应改为自定义 bundle（见计划 Task 6 备注）
- `DEEPSEEK_BASE_URL` 不要设成裸域名；默认走 `/anthropic`
