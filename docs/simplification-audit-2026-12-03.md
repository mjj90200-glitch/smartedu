# SmartEdu 精简审计（2026-12-03）

> 方法：按 `dsh-find-simplifications` 的判定标准执行——每个候选项必须给出**生产调用点证据**，区分「有消费者」「只有测试/文档消费者」「零消费者」，并量化删除收益。本仓库没有 `.agents/notes` 约定，故以单份审计归档，未逐条拆分 Agent Note。

## 0. 一句话诊断

这个项目的代码写得不算少（后端 18 460 行 Java + 前端 18 977 行 Vue/TS），但**同一个事实存在多个副本**：同一业务能力有 2~3 套接口，同一个数据库有 33 个互相覆盖的 SQL 脚本 + 4 处启动时 `CREATE TABLE`，同一套部署在 7 个文档里各讲一遍而真正的 `docker-compose.yml` 不存在，同一台机器路径写死在 `.bat` 里。结构问题不是"分层不对"，而是**没有单一事实来源**。

---

## 1. 结构诊断（四条主线）

### 1.1 横向：同一能力多套实现并存

| 业务能力 | 实现副本 | 实际被使用 |
|---|---|---|
| 学生作业 | `QuickHomeworkController`（5 端点）/ `StudentHomeworkController`（4 端点）/ `TeacherHomeworkController` | 学生端只用 `/student/homework/*`；`/homework/teacher/quick-publish` 一个端点 |
| 问答 / 题库 | `QAController`（`/qa`，7 端点）/ `QuestionHallController`（`/question-hall`）/ `QuestionController`（`/question`，3 端点）/ `QuestionImportController` | 只有 `/question-hall` 被页面调用；`/qa` 与 `/question*` 的 4 个前端函数引用数为 0 |
| AI 分析 | `AIAnalysisService` 729 行 / `HomeworkAnalysisService` 586 行 / `AIGradeService` 290 行 / `StudentLearningAnalysisService` 477 行 | 四个都在用，但各自手写 prompt、各自 `new RestTemplate()` |
| 学生看板 | `StudentDashboardService` 493 行 / `StudentLearningDashboardService` 509 行 / `StudentLearningAnalysisService` 477 行 | 同一个 `StudentLearningController` 同时注入三个 |
| AI 助手 UI | `components/ai/AIChatAssistant.vue` 1135 行 / `views/shared/SmartAssistant.vue` 940 行 | 两者都渲染：layout 全局挂了 AIChatAssistant，`/student/assistant` 和 `/teacher/assistant` 又各挂一份 SmartAssistant |

### 1.2 纵向：分层被穿透

- `CourseController`（18 处 Mapper 调用）、`QuestionController`（7 处）、`AIController`（7 处）直接注入 Mapper 写查询，service 层被绕过。
- 128 个端点方法中，46 个返回裸 `Result<Map<String,Object>>`（25 个）或 `Result<Object>`（21 个），只有 24 个用上了 `vo/` 下的 VO —— Entity / VO / Map 三种表示同时描述同一份数据。
- `LessonPrepController` 7 个端点全部 `// TODO` + `return Result.success("获取成功", null)`，Swagger 却对外宣称"智能推荐备课资源/生成教案"。

### 1.3 数据：schema 没有真相

- `database/` 33 个 `.sql`、3552 行、84 条 `CREATE TABLE` 却只有 26 张不同的表（平均每表 3.2 份定义，`homework` 被 7 个文件分别建表）。
- 另有 4 个 service 在 `@PostConstruct` 里建表 / `ALTER TABLE`：`StudentLearningDashboardService:68`、`StudentLearningAnalysisService:62`、`ClassEvaluationService:88`、`StudentAiUsageLogService:24`。
- 结果：5 张表（`class_evaluation_sessions`、`class_evaluation_records`、`teacher_reminders`、`student_learning_notes`、`student_ai_usage_logs`）只存在于 Java 代码里，任何 SQL 脚本都建不出来（已逐表 grep 确认出现 0 次）。
- 测试账号密码被 5 个脚本以不同 hash 反复覆盖，其中 3 个是伪造的占位串。

### 1.4 工程：构建与部署不可复现

- `smartedu-backend/run.bat` 硬编码 `C:\Users\mjj\.cursor\extensions\redhat.java-1.53.0\...\java.exe`，主类还写成 `com.smartedu.Application`（实际是 `SmartEduApplication`）——在任何机器上都跑不起来。
- `smartedu-backend/build.bat` 硬编码 `C:\Users\mjj\.jdks\ms-17.0.17` 与 `D:\develop\apache-maven-3.9.10\bin\mvn.cmd`。
- `DEPLOYMENT.md` / `README-Docker.md` / `DEPLOYMENT_GUIDE.md` 共 9 处引用 `docker-compose.yml`、`Dockerfile`、`deploy.sh`、`.env`，这些文件**在仓库里不存在**，且被 `.gitignore` 排除。
- `smartedu-backend/org/springframework/ai/**` 下 5 个 `.class` 被提交进 git，又不在 Maven 源码路径内，属于既不影响构建也无任何作用的残留。

---

## 2. 强候选（有证据、可删除/可合并）

### S1 删除整个 `/qa` 问答模块 —— 零生产消费者

**证据**
- 后端：`controller/QAController.java`（175 行，7 端点）→ `service/QaItemService.java`（255 行）→ `mapper/QaItemMapper.java`（14 行）→ `entity/QaItem.java`（119 行）。
- 前端：`api/student.ts:67` 的 `qaApi`（8 个函数）、`api/teacher.ts:57` 的 `qaApi`（同 8 个函数，逐字重复）。
- 调用点：`askQuestion / getQAList / getQADetail / answerQuestion / adoptAnswer / getMyQuestions / getHotQuestions / likeQA` 在 `views/`、`components/`、`layout/` 中出现 **0 次**。
- 数据：`qa_items` 表只被 `init.sql`、`real.sql`、`schema.sql` 顺带创建，无业务写入方。

**动作**：删除上述 4 个 Java 类 + 2 处 `qaApi` 块 + `qa_items` 建表语句；现有社区问答由 `/question-hall` 承担，能力不缺失。

**收益**：约 640 行 Java + 约 60 行 TS（含重复块），少一张表、少一个 Controller 进入安全配置。

### S1b 题库只读/导入 API 在 UI 上不可达（需产品确认后再删）

**证据**
- 后端：`QuestionController`（84 行，3 端点）、`QuestionImportController`（64 行）、`QuestionImportService`（105 行）。
- 前端：`api/teacher.ts:19-56` 的 `questionApi` 四个成员 `getList / getDetail / getByIds / import` 在 `views/`、`components/` 中引用 **0 次**；`teacher.ts:45` 的导入调用就在这个死对象内部。
- 但 `questions` 表仍可能由 SQL 种子数据提供，作业详情可能间接依赖题目记录 —— 因此这条不是纯删除，需要先确认题目数据来源。

**动作**：若确认题目只由种子 SQL 提供，删除 253 行 Java + 38 行 TS；若要保留题库能力，则必须补上 UI（当前状态是"后端有、前端没有入口"）。

---

### S2 合并作业双实现（`QuickHomework` 的 4/5 端点无消费者）

**证据**
- `controller/QuickHomeworkController.java` 5 个端点。前端唯一下游是 `api/teacher.ts:103` 的 `fetch('/api/homework/teacher/quick-publish')`。
- `/homework/student/list`、`/homework/student/detail/{id}`、`/homework/student/submit`、`/homework/student/submission/{homeworkId}` 在前端 **0 次**出现。
- 它们调用的 `QuickHomeworkService.getStudentHomeworkList`（:187）、`getHomeworkDetail`（:266）、`submitWithFile`（:129）与 `StudentHomeworkService`（344 行）职责完全重叠；学生端页面 `views/student/Homework.vue` 实际调用 `/student/homework/*`。

**动作**：保留 `quick-publish`（或把它并入 `TeacherHomeworkController`），删除其余 4 端点及其 service 方法；`QuickHomeworkService` 从 344 行收敛到 publish 一条路径。

**收益**：约 300 行；若把 `quick-publish` 并入 `HomeworkService`，作业链路可从 4 个 service（合计 2048 行）收敛为 3 个。

---

### S3 备课模块是空壳，要么实现要么删

**证据**
- `controller/LessonPrepController.java`：7 个 `@GetMapping/@PostMapping`，7 处 `return Result.success(..., null)`，7 处 `// TODO`。
- 前端 `api/teacher.ts:221` 的 `lessonPrepApi` 在 `views/` 中引用 **0 次**。
- 没有对应 service 类（`grep LessonPrep` 仅命中 controller 自身）。

**动作**：二选一——删除 7 个端点与 `lessonPrepApi`（106 + 20 行），或真正接入 service 并在 UI 落地。当前状态是最差的：对外宣称有、对内无人用。

---

### S4 三个"学生看板/学情"服务的边界合并

**证据**
- `StudentLearningController` 构造器一次注入三个 service：`StudentDashboardService`（493 行）、`StudentLearningDashboardService`（509 行）、`StudentLearningAnalysisService`（477 行）。
- `/student/learning/dashboard/stats` 走第一个（:64），`/student/learning/dashboard` 走第二个（:86），`/student/learning/analysis` 走第三个（:475）——同属一个页面族。
- 两个 dashboard 服务各自做一遍"取作业 + 取课程 + 取提交 + 算统计"，且共用 `DashboardStatsVO` / `StudentLearningDashboardVO` 两个近似 VO。

**动作**：保留一个 `StudentLearningQueryService`，以"看板快照"为唯一入口；分析类查询独立成 `StudentAnalysisService`。预计合并 300~500 行重复的取数与聚合逻辑。

---

### S5 用一套迁移取代「33 个 SQL + 4 处启动 DDL」

**证据**
- `database/*.sql` 84 条 `CREATE TABLE` / 26 张表；`homework` 被 7 个文件建表、`homework_submissions` 被 6 个文件建表。
- 启动时 DDL：`StudentLearningDashboardService:68-87`（建 `student_learning_notes`）、`StudentLearningAnalysisService:62`（建 `teacher_reminders`）、`ClassEvaluationService:88-159`（建 2 表 + 6 条 `ALTER`）、`StudentAiUsageLogService:24`（建 `student_ai_usage_logs`）。
- 这 5 张表不出现在任何 `.sql` 中，说明 SQL 目录已经不是 schema 的全部真相。

**动作**：引入 Flyway（pom 里已有 spring-boot-starter 生态，成本低），落一份 `V1__baseline.sql` 覆盖 26 张表；删除 33 个脚本里被 baseline 吸收的部分；删除 4 个 `@PostConstruct` 方法。保留一次性修数据脚本时统一前缀 `R__` 并在 README 写明执行顺序。

**收益**：`database/` 从 3552 行降到一份可 review 的 baseline（约 600 行）+ 少量 data 脚本；启动期 DDL 约 120 行消失；"新环境跑不起来"这类问题根除。

---

### S6 删除构建残留与死配置

| 对象 | 证据 | 收益 |
|---|---|---|
| `config/DataInitializer.java` | 106 行中 79 行是注释，唯一的 `@Bean` 在 `:21` 被注释，类体为空 | 106 行 |
| `service/impl/NewsServiceImpl.java.bak` | git 已跟踪的编辑器备份文件（真正的 `NewsServiceImpl` 是 `NewsService` 的唯一实现并被 `NewsController:45` 注入，`.bak` 无人引用） | 757 行 |
| `smartedu-backend/org/**/*.class` | 5 个 `.class` 不在 Maven source root，`run.bat`/`build.bat` 未引用，`mvn compile` 不依赖它们 | 二进制垃圾，删后构建仍通过（已验证） |
| `build.bat` / `run.bat` 中的本机绝对路径 | `C:\Users\mjj\...`、`D:\develop\...` | 改为 `mvn spring-boot:run` 一行，或直接删除 |

---

### S7 前端助手组件二选一

**证据**
- `components/ai/AIChatAssistant.vue`（1135 行）与 `views/shared/SmartAssistant.vue`（940 行）共享 19 个同名成员（`sendMessage`、`clearHistory`、`handleFileSelect`、`formatTime`、`scrollToBottom`、`useAiChatStore`…），各自独有 11 / 13 个。
- 两者同时出现在页面上：`layout/index.vue:4` 全局渲染 AIChatAssistant，`router/index.ts:65` 和 `:97` 又把 SmartAssistant 作为 `/student/assistant`、`/teacher/assistant` 页面。

**动作**：保留一个组件，把差异（页面内嵌 vs 悬浮）抽成 prop；删除另一份以及它的路由页。

**收益**：约 900~1000 行，且消除"同一页面两个 AI 入口"的交互歧义。

---

## 3. 中等候选（真实成本，但需要产品决策）

- **AI 四套分析服务共用一套调用封装**：`AIAnalysisService`、`HomeworkAnalysisService`、`AIGradeService`、`StudentLearningAnalysisService` 合计 2082 行，各自 `new RestTemplate()`（`AIGradeService:38`、`HomeworkAnalysisService:72`）绕过 `RestTemplateConfig` 的超时配置，prompt 与 JSON 解析各写一遍。建议抽 `AiGateway` + 共享 prompt 模板，预计收敛 400 行。
- **文件解析重复**：`ClassEvaluationService`（POI 读 xlsx）、`HomeworkAnalysisService`（POI/PDFBox）、`QuestionImportService`（PDFBox 读 pdf）三处都做"取文本 → 清洗"，可合并 `DocumentTextExtractor`，约 150 行。
- **前端巨型单文件**：`views/home/Index.vue` 1613 行、`question-hall/Detail.vue` 1218 行、`student/Dashboard.vue` 1170 行、`auth/Login.vue` 816 + `Register.vue` 960 行（同构表单与样式）。拆组件是纯收益，但属于重构而非删除。
- **文档收敛**：根目录 7 个 `.md`（1396 行）+ `docs/archive/` 14 个（3970 行）。`DEPLOYMENT.md`（376 行）、`README-Docker.md`（277 行）、`DEPLOYMENT_GUIDE.md`（119 行）讲同一件不存在的事；`PROJECT_SETUP.md` 与 `TESTING_GUIDE.md` 内容重叠。建议合并为 1 份 `DEPLOYMENT.md`，归档其余。

---

## 4. 顺带发现的真实缺陷（不是精简，但结构问题的直接后果）

1. **`AIAnalysisController` 路径双前缀**：`@RequestMapping("/api/ai/analysis")` 叠加 `context-path: /api`，实际暴露为 `/api/api/ai/analysis/**`；而前端 `api/teacher.ts:242-254` 请求 `/api/ai/analysis/**` → 教师端分析页 5 个接口全部 404。
2. **测试账号哈希是伪造的**：`database/schema.sql` 的 4 个种子 hash 与 `123456` 不匹配（实测 bcrypt 校验 false），`fix_users_password.sql` 同样是假 hash；只有 `database/update_password.sql` 的 `$2b$10$uVAfGG...` 有效。README 的"开箱即用"不成立。
3. **CORS 全开 + 凭证**：`SecurityConfig` `allowedOriginPatterns("*")` 与 `allowCredentials(true)` 并存；`/ai/**`、`/actuator/**`、`/news/manual-update-dev` 均 `permitAll`。
4. **构建门禁失效**：`npm run build`（含 `vue-tsc`）因 77 个类型错误失败，仓库靠 `build:skiptypes` 绕过，等于没有类型检查。
5. **测试为零**：`src/test/java` 只有 `PasswordGenerator`、`UploadDirTest` 两个 `main()` 小工具，没有一条断言。

---

## 5. 建议的推进顺序

1. **第一周（低风险、纯删除）**：S1 `/qa` 模块、S2 作业孤儿端点、S6 残留文件与 `.bat`、S7 助手二选一。合计可直接删除约 **2 700 行**，不改变任何在用的产品行为。
2. **第二周（收敛边界）**：S4 看板服务合并、S3 备课模块决策、AI 四服务抽 `AiGateway`；同步修 1.1 的 `/api/api` 404 与测试账号 hash。
3. **第三周（重建真相）**：S5 迁移体系 + baseline SQL；删除 4 处启动 DDL；补回 `docker-compose.yml`/`Dockerfile`；把 `npm run build` 恢复为门禁。

每一步的验收标准都可以机械判定：被删符号在全仓 grep 为 0、`mvn compile` 与 `vite build` 通过、单条 SQL 能在空库建出全部 26 张表。

---

## 6. 执行记录（第一周，已落地）

| 项 | 动作 | 命令级验证 |
|---|---|---|
| S1 `/qa` 模块 | 删除 `QAController`(175)、`QaItemService`(255)、`QaItem`(119)、`QaItemMapper`(14)；删除 `student.ts` 与 `teacher.ts` 两处 `qaApi`（含 8 个重复函数） | 全仓 grep `QaItem\|qaApi` = 0 |
| S2 作业双实现 | `QuickHomeworkController` 138 → 67 行（删 4 个孤儿端点）；`QuickHomeworkService` 344 → 138 行（删 `submitWithFile`、`getStudentHomeworkList`、`getHomeworkDetail`，构造器去掉 3 个 Mapper） | `grep quickHomeworkService\.` 只剩 quick-publish 两处 |
| S6 残留 | 删除 `DataInitializer`(106)、`NewsServiceImpl.java.bak`(373)、`org/**` 5 个 `.class`、`smartedu-backend/build.bat`、`run.bat` | `mvn compile` 通过 |
| S6 脚本可移植 | `START_BACKEND.bat` 去掉 `C:\Users\mjj\.cursor\...` 硬编码，改为 `call mvn spring-boot:run` | diff 仅 2 增 5 删 |
| S7 助手二选一 | 保留全局 `AIChatAssistant`；删除 `views/shared/SmartAssistant.vue`(940) 与 `/student/assistant`、`/teacher/assistant` 两条路由（侧边栏"智学助手"入口随之消失） | `vite build` 通过，`components.d.ts` 自动重生成 |

**回归结果**：`mvn compile` exit 0；`vite build` exit 0；`vue-tsc` 错误 77 → 73（其余均为既有错误，与本次删除无关）。`git diff` 合计 **-2459 / +125** 行。

**刻意留到第三周**：`database/*.sql` 里 `qa_items` 的建表语句（要随 baseline 一起处理，避免现在改坏已有库）；`docs/` 与 README 中 `/qa` 的残留描述；`npm run build` 的类型门禁（本周不碰，仍需先修 73 个错误）。

---

## 7. 执行记录（第二批，PR #2）

- 删除 `/qa` 遗留的 `QARequest`、`QADetailVO`
- 删除 0 引用的 `NewsVO`、`HomeworkSubmitDTO`、`StudentAnalysisVO`
- 删除无人注入的 `KnowledgeRelation` / `LearningAnalytics` / `LearningResource` 三对 entity + mapper
- 删除备课空壳 `LessonPrepController`（7 端点全 `return null`）与 `lessonPrepApi`，连带 `LearningResourceVO`
- 删除前端 14 个零调用函数
- 删除 `deploy.ps1` / `redeploy*.ps1` 与 `database/*.bat` 8 个一次性脚本、`HashGenerator.java`

回归：`mvn compile` 通过，`vite build` 通过，`vue-tsc` 73（与删除前一致）。

## 8. 执行记录（第三批，本轮）

- 删除题库读写/导入链路：`QuestionController`、`QuestionImportController`、`QuestionImportService`、
  `QuestionMapper`、`Question` 实体、`questionApi`（`questions` 表 0 行、前端 0 调用）
- 删除从未被赋值的 `HomeworkDetailVO.questions` / `questionCount` / `QuestionBrief`
- `types/student.ts` 从 20 个类型收敛到 6 个在用的 Learning 类型
- 文档收敛：删除 `docs/archive/`（13 个）、`DEPLOYMENT.md`、`DEPLOYMENT_GUIDE.md`、
  `README-Docker.md`、`PROJECT_SETUP.md`、`TESTING_GUIDE.md`、`smartedu-ui/AI_AGENT_README.md`、
  `database/README_*.md`（共 20 个，约 4800 行）
- README 修正：前端端口 3000、可用账号（admin / mjj / mjj1）、VS Code F5 启动说明

刻意未动：`database/` 下 33 个 SQL 脚本（是当前唯一的建库来源，需先有 baseline 才能删）、
三个学生看板服务的合并（属于重构，需要先定数据口径）。

## 9. 执行记录（第四批，本轮）

- 删除未使用的 `api/index.ts`（全仓 `from '@/api'` 引用为 0）
- 删除 `src/test` 下的 `PasswordGenerator.java`（一次性 main 工具）与
  `UploadDirTest.java`（`@SpringBootTest` 但只有 println、无断言）
- 修正 favicon：`index.html` 指向不存在的 `/favicon.ico`，改为 `/logo.svg`
- 删除 `application.yml` 中指向不存在 XML 目录的 `mapper-locations`
- 移除未使用前端依赖：`dayjs`、`lodash-es`、`vue-echarts`（引用数均为 0）
- 重写 `AI_CONFIG.md`：原文教阿里云百炼 `qwen-coder-plus`，与实际使用的
  火山方舟 `doubao-seed-2.0-pro` 不符
- 删除 `smartedu-ui/nginx.conf`（无引用、仓库无 Dockerfile）
- `.vscode/tasks.json` 的后端启动检查增加 8080 端口占用检测，
  避免重复 F5 时只看到 Spring 的 "Port 8080 was already in use"

回归：`mvn compile` 通过；`vite build` 通过。

## 10. 执行记录（第五批：数据库 baseline）

- 用线上库结构导出 19 张在用表的 `CREATE TABLE IF NOT EXISTS`，生成
  `database/schema.sql`（423 行，含 4 个演示账号，可重复执行）
- 排除 11 张无实体、0 行、代码零引用的历史表（`ai_grade_log`、`ai_question_bank`、
  `forum_posts`、`forum_replies`、`knowledge_relations`、`learning_analytics`、
  `learning_analytics_detail`、`learning_resources`、`learning_warning`、`qa_items`、`questions`）
- 删除 `database/` 下 32 个互相覆盖的 SQL、`smartedu-backend` 下 3 个迁移/测试 SQL
  （合计 3552 行 → 423 行）
- 删除 4 个 service 的 `@PostConstruct` 运行时建表/改表（`ClassEvaluationService`、
  `StudentAiUsageLogService`、`StudentLearningAnalysisService`、`StudentLearningDashboardService`），
  schema 不再由 Java 在启动时补
- README 数据库段改为单条命令

验证：在空库 `smartedu_fresh_test` 上执行两次（幂等）→ 19 张表、演示账号 id 从 1 开始；
以该库冷启动后端 → 登录 200，`/student/learning/dashboard`、`/student/learning/reminders`、
`/news/list` 均 200；`mvn compile` 通过。

## 11. 执行记录（第六批：前端类型与 store）

- 新增 `src/vite-env.d.ts`（`/// <reference types="vite/client" />`），修复 `import.meta.env` 未声明
- `utils/request.ts`：拦截器早已解包 `response.data`，但默认导出仍被推断为 axios 实例，
  调用方普遍把 `AxiosResponse` 当 `ApiResponse` 用。给默认导出补 `ApiClient` 签名后，
  约 40 处 `.code` / `.message` 报错一次性消失
- 修复 `MarkdownIt` 回调自引用导致的隐式 any（`AIChatAssistant`、`SmartAssistant`）
- 清理各页面未使用的导入/变量/函数，补 `TagType`、`TabPaneName`、`number | null` 守卫
- `stores/aiChat.ts` 迁入 `store/modules/`，删除第二套 store 目录
- 移除 `build:safe`、`build:skiptypes` 两个绕过类型检查的脚本

验证：`npx vue-tsc --noEmit` **0 错误**；`npm run build`（vue-tsc + vite build）通过。

## 12. 执行记录（第七批：部署补齐）

- `smartedu-backend/Dockerfile`：多阶段构建（maven:3.9-temurin-17 → eclipse-temurin:17-jre）
- `smartedu-ui/Dockerfile` + `nginx.conf`：node:20-alpine 构建 → nginx 托管，
  `/api` 与 `/uploads` 反代到 `backend:8080`，其余路径 SPA 回退
- `docker-compose.yml`：mysql:8.0（挂载 `database/schema.sql` 自动初始化，带 healthcheck）
  + backend + frontend；端口可用环境变量覆盖（MYSQL_PORT/BACKEND_PORT/FRONTEND_PORT）
- `.env.example` 重写为 compose 实际读取的变量
- `.gitignore` 不再忽略 Dockerfile/docker-compose/.dockerignore（之前把部署资产也忽略了）
- `package.json` 移除失效的 `lint` 脚本（仓库没有 eslint 依赖与配置）
- README 增加 Docker 一键启动

验证：`docker compose config` 通过；两个镜像构建成功；测试栈（13000/18081/13307）内
前端 200、nginx 代理 `/api` 200、`student001/123456` 登录 200、`/login` SPA 回退 200；
测试后 `docker compose down -v` 清理。

## 13. 执行记录（第八批：AI 调用与依赖小项）

- `AIGradeService`、`AIAnalysisService`、`HomeworkAnalysisService` 改为注入
  `RestTemplateConfig` 的共享 Bean，不再各自 `new RestTemplate()` ——
  后者的连接/读取超时不受配置控制
- 移除 `@types/highlight.js`（v9 类型包，与 highlight.js v11 自带类型冲突；
  本地 prune 后 `npm run build` 仍通过）

验证：`mvn compile` 通过；`npm run build` 通过；启动后 `/api/ai/analysis/class/1` 返回 200

## 14. 执行记录（第九批：「快速作业」并入作业主服务）

- `QuickHomeworkService.quickPublish` 迁移为 `HomeworkService.publishWithDocument`
  （文件保存、时间解析、AI 解析触发一并搬入）
- 端点 `/homework/teacher/quick-publish` → `/teacher/homework/quick-publish`，
  并入 `TeacherHomeworkController`
- 增加角色校验：仅 TEACHER / ADMIN 可发布（原 `/homework/**` 规则对 STUDENT 也开放）
- `HomeworkAgentTools`（智能体的"发布作业"工具）改为注入 `HomeworkService`
- 删除 `QuickHomeworkService`、`QuickHomeworkController`
- 前端 `homeworkApi.quickPublish` 的 URL 同步

验证：教师发布 → 200 且作业 id=11；教师列表/学生列表均可见；学生调用返回
`403 只有教师可以发布作业`；附件 URL 200；旧 URL 返回 404；测试作业已删除。

## 15. 执行记录（第十批：删除学生看板统计死服务）

- 删除 `StudentDashboardService`（493 行）与 `DashboardStatsVO`（121 行）
- 移除 `GET /student/learning/dashboard/stats`（前端唯一的调用函数
  `getDashboardStats` 早前因 0 引用已被删除，全仓无调用）
- `StudentLearningController` 去掉对应依赖与端点
- 保留 `StudentLearningDashboardService`（看板 + 每日笔记）与
  `StudentLearningAnalysisService`（学情 + 提醒），职责不变

验证：`/dashboard/stats` 返回 404；`/dashboard`、`/dashboard/note`、`/analysis`、
`/reminders`、`/knowledge-graph` 均 200。

## 16. 执行记录（第十一批：调试端点、分页统一、后端测试）

- 删除 5 个调试/测试端点：`/news/test-api`、`/news/test-parse`、
  `/news/manual-update-dev`、`/teacher/homework/{id}/ai-analysis/test|debug`
- 收紧安全规则：`/news/manual-update-dev` 与 `/ai/**` 不再 `permitAll`
- 新增 `common/result/PageResult<T>`，4 个列表接口统一返回
  `list/total/pageNum/pageSize`；`/news/admin/list` 仍是 `records`，保持前端契约不变
- `GlobalExceptionHandler` 增加 `MethodArgumentTypeMismatchException`（400）与
  `HttpRequestMethodNotSupportedException`（405），不再被兜底成 500
- 新增后端测试：`PageResultTest`、`JwtUtilTest`、`HomeworkServicePublishTest`
  （Mockito subclass mock maker，不依赖 Spring 上下文与数据库）

验证：`mvn test` 6/6 通过；隔离副本实测分页字段、405/400、匿名访问 `/ai/**` 返回 403。

## 17. 执行记录（第十二批：扁平响应转 VO）

把「控制器自己拼 Map」的 8 个扁平分页/结果端点改为 VO，JSON 字段保持不变：

- `HomeworkPublishVO`：quick-publish
- `AutoGradeResultVO`：auto-grade
- `HomeworkAiAnalysisVO`：AI 解析内容
- `RemindResultVO`：学习提醒
- `NewsUpdateResultVO` / `NewsSaveResultVO`：新闻抓取 / 保存
- `LikeResultVO`：帖子、回复点赞

保留 Map 的端点及原因：
- 课堂评估 overview/save/import：返回 `course/session/summary/students/insights` 嵌套结构，
  转换需要一套嵌套 VO，收益低于风险
- 教师学情 overview / 学生详情：同上（嵌套且字段随统计口径变化）
- 学生端 error-questions / recommend-questions / analysis / courses / reminders：
  服务层返回 `List<Map>` 或动态键集合，硬套 VO 是伪精确
- AI 对话与分析（8 个）：返回由模型生成，结构不稳定

验证：`mvn test` 6/6；隔离副本实测 quick-publish / ai-analysis / 点赞的响应字段与改造前一致。

## 18. 执行记录（第十三批：DeepSeek 接入 + 全链路 E2E）

- AI 默认配置切换到 DeepSeek（`AI_BASE_URL` / `AI_ENDPOINT` / `AI_MODEL` 环境变量），
  `AIGradeService` 从阿里云原生格式改为 OpenAI 兼容格式
- 修复 `/auth/info`：原实现把 username 当用户 ID 解析，真实账号全部报「用户 ID 格式错误」
- 修复 `AIAnalysisController`、`NewsController` 中 `(Long)/(Integer)` 强转 JSON 数字导致的
  `ClassCastException`（教学建议、批量改新闻类型）
- `GlobalExceptionHandler` 增加缺少必填参数 → 400
- 新增 `scripts/e2e-smoke.py`：覆盖 66 项端到端检查（登录、课程、作业发布/提交/AI 批改/
  AI 解析、学情、问答大厅、视频、新闻、课堂评估、AI 分析、Actuator）
- 文档：`AI_CONFIG.md` 改为 DeepSeek 说明，README 增加 E2E 用法

E2E 结果：66/66 通过；DeepSeek 实际生成了作业解析内容与批改评语。
测试数据保留一套 `E2E-` 前缀数据（课程、作业、提交、帖子、视频）。

## 19. 执行记录（第十四批：课堂评估导致路由不切换）

**现象**：教师端点过「课堂评估」后，其他菜单 URL 会变但页面内容不换（看起来像跳转不了）。

**根因（两个叠加）**：
1. `ClassEvaluation.vue` 的 `el-time-picker`（`value-format` + 空/异常值）在渲染阶段抛
   `Cannot read properties of undefined (reading 'hour')`；
2. 该错误连带卸载阶段 `setRef` 报 `Cannot read properties of null (reading 'exposed')`，
   使 Vue 的 router-view 补丁中断，旧页面 DOM 不卸载。

**修复**：
- 两个 `el-time-picker` 换成 `el-time-select`（字符串 HH:mm），保存时补 `:00`，
  加载时截取前 5 位
- 顺带修复重复保存课堂评估时 `Duplicate entry ... uk_session_student`：
  `class_evaluation_records` 有 `deleted` 字段（全局逻辑删除），但唯一键不含 deleted，
  `delete()` 只是 UPDATE。新增 `deleteBySessionIdPhysically` 改为物理删除

**验证**：Chrome 无头自动化遍历三端 22 个页面切换，全部成功且 0 页面错误；
课堂评估连续保存两次均 200；点赞↔取消↔再点赞、收藏↔取消、同日笔记两次保存均正常。
E2E 脚本加入“重复保存课堂评估”回归步骤。
