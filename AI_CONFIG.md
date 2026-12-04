# AI 配置说明

项目通过 OpenAI 兼容接口调用大模型，默认配置为 **DeepSeek 官方 API**。
Key 只放在本地环境变量里，**不要提交到仓库**。

## 环境变量

| 变量 | 默认值 | 说明 |
|---|---|---|
| `AI_API_KEY` | 空 | DeepSeek API Key |
| `AI_BASE_URL` | `https://api.deepseek.com` | Spring AI（智能体对话）使用 |
| `AI_ENDPOINT` | `https://api.deepseek.com/v1/chat/completions` | `AIGradeService` / `HomeworkAnalysisService` / `AIAnalysisService` 的 RestTemplate 调用 |
| `AI_MODEL` | `deepseek-chat` | 模型名 |

## 本地配置

写在 `.vscode/backend.env`（已被 gitignore）：

```dotenv
AI_API_KEY=sk-...
AI_BASE_URL=https://api.deepseek.com
AI_ENDPOINT=https://api.deepseek.com/v1/chat/completions
AI_MODEL=deepseek-chat
```

或直接导出环境变量：

```bash
export AI_API_KEY=sk-...
cd smartedu-backend && mvn spring-boot:run
```

Docker 部署时写在 `.env`，`docker-compose.yml` 会把四个变量透传给后端。

## 用到 AI 的功能

| 功能 | 代码 |
|---|---|
| 智学助手对话 | `service/ai/AgentOrchestratorService` + Spring AI `ChatClient` |
| 主观题自动批改 | `service/AIGradeService` |
| 作业文档解析（AI 解析） | `service/HomeworkAnalysisService` |
| 班级/学生学情分析、教学建议、资源推荐 | `service/AIAnalysisService` |

## 没配 Key 会怎样

- 应用照常启动（`spring.main.lazy-initialization=true`）
- 调用 AI 的接口返回错误或降级结果；登录、作业、课程、问答大厅、新闻等不受影响
- `AIGradeService` 在无 Key 时会返回满分并提示"AI 批改功能未配置 API Key"
