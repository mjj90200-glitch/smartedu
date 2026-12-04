# AI 配置说明

项目通过两种方式调用大模型，配置都通过环境变量注入，**不要把 Key 写进仓库**。

## 实际使用的端点

| 配置项 | 默认值 | 使用方 |
|---|---|---|
| `AI_API_KEY` | 空 | 全部 AI 功能 |
| `AI_BASE_URL` | `https://ark.cn-beijing.volces.com/api/coding/v3` | `spring.ai.openai`（智能体对话） |
| `AI_MODEL` | `doubao-seed-2.0-pro` | 同上 + `ai.bailian.model` |
| `ai.bailian.endpoint` | `https://ark.cn-beijing.volces.com/api/coding/v3` | `AIGradeService`、`HomeworkAnalysisService`、`AIAnalysisService` 的 RestTemplate 调用 |

## 本地怎么配

写在 `.vscode/backend.env`（已被 gitignore）：

```dotenv
AI_API_KEY=你的key
AI_MODEL=doubao-seed-2.0-pro
```

也可以直接导出环境变量后启动：

```bash
export AI_API_KEY=...
cd smartedu-backend && mvn spring-boot:run
```

## 没配 Key 会怎样

- 应用照常启动（`spring.main.lazy-initialization=true`）
- 调用 AI 的接口返回错误；登录、作业、课程、问答大厅、新闻等非 AI 功能不受影响

## 相关代码位置

- `service/AIGradeService.java` — 主观题批改
- `service/HomeworkAnalysisService.java` — 作业文档解析
- `service/AIAnalysisService.java` — 班级/学生学情分析
- `service/ai/AgentOrchestratorService.java` + `agent/HomeworkAgentTools.java` — 智能体工具调用
- `src/main/resources/application.yml` 的 `spring.ai.openai` 与 `ai.bailian` 两段
