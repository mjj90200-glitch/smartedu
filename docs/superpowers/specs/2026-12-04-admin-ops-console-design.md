# 管理员运维台 设计文档

日期：2026-12-04
状态：待评审（已过 builder check，问题已收敛）
范围：管理员端「运维台」——概览、用户管理、错误日志

## 1. 背景与意图

平台目前由项目作者本人以 `admin` 身份维护。管理员端只有新闻、视频、首页推荐三个内容管理页，
缺少维护者日常最需要的三件事：

1. **平台现在正常吗**——没有任何汇总数据
2. **这个账号怎么回事**——没有用户列表，无法改角色、禁用、重置密码
3. **刚才那个 500 是什么**——没有系统错误日志（`error_logs` 实际是学生错题表，且无写入方）

本次目标是把这三件事做成一个「运维台」页面，先本地可用，后续部署到服务器时能直接复用。

## 2. 目标与非目标

### 目标

- 管理员登录后能在一个页面看到平台关键指标与最近错误
- 管理员能搜索用户、新建账号、改角色、启用/禁用、重置密码
- 未处理异常自动落库，管理员可分页查看并展开堆栈
- 全程仅 ADMIN 可访问；不暴露密码哈希；不能把自己锁在门外

### 非目标

- 课程管理、问答内容管理、视频站内预览、系统配置（后续单独做）
- 邮件通知、短信、单点登录
- 操作审计表（部署到公网前再补，见 §8）

### 反目标（即使能跑也算失败）

- 管理员能在界面上看到或导出任何人的密码哈希
- 唯一的管理员把自己降级/禁用后无法恢复
- 错误日志把请求体、密码、Token 落库
- 错误日志无限增长撑爆数据库

## 3. 约束与前置改动

- 后端 Spring Boot 3.2 + MyBatis-Plus；前端 Vue 3 + Element Plus
- 统一响应 `Result<T>`；分页统一 `PageResult<T>`
- 权限用方法级 `@PreAuthorize("hasRole('ADMIN')")`（项目现有做法）
- `users` 表有 `deleted` 字段且全局逻辑删除开启；用户名唯一键不含 deleted
  → **用户不做删除，只做禁用**，避免重建同名账号撞唯一键
- 数据库以 `database/schema.sql` 为唯一 baseline，新表必须同步进去
- 本地运行，暂时没有邮件/短信通道

### 前置改动 1：未处理异常改回 HTTP 500

当前 `GlobalExceptionHandler.handleException` 返回 `Result.error(...)`，HTTP 状态仍是 **200**，
只有 body 的 `code=500`。这会让错误日志的 `status` 字段失去意义，也无法用状态码做监控。

本期改为 `ResponseEntity.status(500)`，并：

- 前端 `utils/request.ts` 的错误分支优先展示 `error.response.data.message`
- `scripts/e2e-smoke.py` 把「HTTP 200 且 code 200」的通过标准保持住，
  同时把真正的 5xx 视为失败（当前 66 项在修复后应无 5xx）

这是本期唯一影响既有接口契约的改动，`BusinessException` / 参数校验 / 404 / 405 的行为不变。

### 前置改动 2：公开注册禁止自选 ADMIN

`/auth/register` 直接把请求里的 `role` 写库，任何人都能注册成 ADMIN。
本期改为只允许 `STUDENT` / `TEACHER`；管理员建号走新的 `/admin/users`（可建 ADMIN）。
前端注册页当前只提供学生/教师两个选项，无需改动。

### 前置改动 3：权限拒绝改为 HTTP 403

`@PreAuthorize` 拒绝时原本被 `GlobalExceptionHandler` 兜成 HTTP 200 + body `code=403`，
与真实的 404/405 语义不一致，也让 E2E 无法用状态码断言。本期改为真正的 `403`；
前端 `request.ts` 的 `case 403` 已存在，用户可见提示不变（仍是「权限不足」）。

这是本期第二个影响既有接口契约的改动（第一个是 500）。

## 4. 方案与取舍

### 方案 A：只做只读看板

一个 overview 页面 + 聚合查询。快、安全，但解决不了账号问题和排查问题。

### 方案 B：运维台（选定）

概览 + 用户管理 + 系统错误日志，一个页面三个 tab。覆盖维护者最高频的三类动作。

### 方案 C：全面管理后台

B 再加课程/问答/视频增强/系统配置。范围过大，低频功能多，暂不做。

**选择 B，分两期交付**：

- 第一期（只读）：异常改 500 + 错误采集 + 概览 + 错误日志页
- 第二期（写操作）：用户管理 + 注册角色白名单

## 5. 详细设计

### 5.1 数据模型

新增一张表（追加到 `database/schema.sql`，`CREATE TABLE IF NOT EXISTS`）：

```sql
CREATE TABLE IF NOT EXISTS `app_error_logs` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `occurred_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `method` VARCHAR(10) NULL,
  `path` VARCHAR(500) NULL,
  `status` INT NULL,
  `exception_class` VARCHAR(255) NULL,
  `message` VARCHAR(1000) NULL,
  `stack_trace` TEXT NULL,
  `user_id` BIGINT NULL,
  `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_occurred_at` (`occurred_at`),
  KEY `idx_path` (`path`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统错误日志';
```

不存请求体、请求参数、Header、Token。`message` 截断 1000 字符，`stack_trace` 截断 8000 字符。
`status` 记录真实的 HTTP 状态（前置改动后未处理异常为 500）。

### 5.2 错误采集

- 新增 `AppErrorLog` 实体 + `AppErrorLogMapper`
- 新增 `ErrorLogRecorder` 组件，`@Async` 方法 `record(method, path, status, exception, userId)`，
  内部 try/catch 吞掉写入异常（记录失败不能影响响应）
- `GlobalExceptionHandler.handleException(Exception)` 中调用 recorder
- 业务异常（`BusinessException`）、参数校验、401/403/404/405 **不记录**
- 保留策略：`@Scheduled(cron = "0 30 3 * * ?")` 删除 30 天前的记录
- 验证方式：`MockMvc` 测试里放一个会抛 `RuntimeException` 的测试专有 controller，
  断言返回 500 且 recorder 被调用、落库一条记录；**不在生产代码里加"故意抛错"的接口**

### 5.3 后端接口

新增 `AdminController`，类级 `@PreAuthorize("hasRole('ADMIN')")`，统一前缀 `/admin`。

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/admin/overview` | 概览指标 |
| GET | `/admin/errors` | 错误日志分页（`pageNum/pageSize/path/from/to`），不含堆栈 |
| GET | `/admin/errors/{id}` | 错误详情，含堆栈 |
| GET | `/admin/users` | 用户分页（`pageNum/pageSize/keyword/role/status`） |
| POST | `/admin/users` | 新建账号 |
| PUT | `/admin/users/{id}/role` | 改角色 |
| PUT | `/admin/users/{id}/status` | 启用/禁用 |
| PUT | `/admin/users/{id}/password` | 重置密码 |

**概览返回 `AdminOverviewVO`**（口径见 §5.5）。

**用户相关约束**：

- 角色只接受 `STUDENT/TEACHER/ADMIN`
- 不能修改自己的角色或状态（返回 400「不能修改当前登录账号」）
- 至少保留一个启用状态的 ADMIN：该守卫作为服务层防御保留，
  通过单元测试直接调用 `AdminUserService` 验证（API 层因"不能改自己"无法触发，见 §6 说明）
- 新建账号：用户名唯一、密码 6–20 位、BCrypt 加密、`status=1`
- 重置密码：管理员传新密码，接口不回显；密码不入日志
- 用户列表返回 `AdminUserVO`，**不含 password 字段**

**错误日志**：列表 `AppErrorLogVO` 不含堆栈；详情接口才返回 `stackTrace`。

### 5.4 前端

- 新路由 `/admin/console`，名称 `AdminConsole`，`meta: { title: '运维台', roles: ['ADMIN'], icon: 'Monitor' }`
- 管理员菜单第一项（在新闻管理之前）
- 页面内 `el-tabs`：
  - **概览**：4 组统计卡片 + 7 天趋势（ECharts）+ 最近 5 条错误摘要
  - **用户**：搜索、角色/状态筛选、表格、新建、行内操作（改角色/启用禁用/重置密码）
  - **错误日志**：路径筛选、日期范围、表格；展开行时按 id 拉详情再渲染堆栈
- 所有写操作二次确认；重置密码弹窗要求输入并确认新密码
- 非 ADMIN 访问由现有路由守卫重定向

### 5.5 指标口径（避免"看起来对"）

| 指标 | 口径 |
|---|---|
| `userStats.total / byRole` | 未删除用户，含禁用；另给 `enabledCount` / `disabledCount` |
| `userStats.newToday` | `created_at` 为今天 |
| `homeworkStats.total` | 全部未删除作业 |
| `homeworkStats.published` | `status IN (1,2,3)`（0=草稿，1=进行中，2=已截止，3=已批阅） |
| `homeworkStats.pendingGrading` | `homework_submissions.grade_status = 1` |
| `videoStats.pending / approved` | `video_post.status = 0 / 1` |
| `newsStats.total` | 全部新闻 |
| `newsStats.today` | `created_at` 为今天（抓取入库时间，不是来源发布时间） |
| `trend` | 最近 7 天按天：新增用户数、作业提交数 |

### 5.6 文件清单

后端新增：

- `entity/AppErrorLog.java`、`mapper/AppErrorLogMapper.java`
- `controller/AdminController.java`
- `service/AdminStatsService.java`、`service/AdminUserService.java`、`service/ErrorLogRecorder.java`
- `vo/AdminOverviewVO.java`、`vo/AdminUserVO.java`、`vo/AppErrorLogVO.java`
- `dto/AdminCreateUserRequest.java`、`dto/AdminResetPasswordRequest.java` 等

后端修改：

- `GlobalExceptionHandler`：异常 → HTTP 500 + recorder
- `UserService.register`：角色白名单
- `database/schema.sql`：追加表

前端新增：

- `views/admin/AdminConsole.vue`、`api/admin.ts`

前端修改：

- `router/index.ts`：新增路由
- `utils/request.ts`：5xx 时优先展示后端 message

### 5.7 E2E 与测试数据策略

- E2E 使用固定探测账号 `e2e_probe`（TEACHER）：不存在则创建，存在则复用；
  每轮结束**禁用**而不是删除，避免唯一键与残留问题
- 管理员登录改为依次尝试 `admin` → `admin001`（baseline 只种了 `admin001`）
- **不重置** `student001` / `teacher001` / `admin001` 这些演示账号的密码
- E2E 新增：概览、错误日志分页、用户列表、创建/禁用/重置 `e2e_probe`、非管理员访问返回 403

## 6. 验收标准

1. `admin` 能看到「运维台」，`teacher001` / `student001` 访问 `/admin/console` 被重定向，
   调用 `/admin/**` 返回 403
2. 概览数字与 §5.5 口径的直接 SQL 一致
3. `MockMvc` 测试证明：抛出 `RuntimeException` → HTTP 500 → `app_error_logs` 新增一条，
   且日志中不含密码/Token/请求体
4. 管理员新建教师账号可登录；禁用后登录提示「账号已被禁用」；重置密码后旧密码失效
5. 修改自己的角色/状态返回 400
6. 单元测试直接调用 `AdminUserService`，证明「最后一个启用 ADMIN 不能被降级/禁用」
   （注：API 层因禁止改自己无法构造该场景，验收以服务层单测为准）
7. 用户列表响应中不存在 `password` 字段
8. 公开注册传 `role=ADMIN` 被拒绝
9. `mvn test` 全绿；`npm run build` 通过；E2E 新增管理员流程通过

## 7. 风险

- **改 HTTP 500**：影响前端错误提示与 E2E 判定，已在 §3 同步处理；需要回归所有既有接口
- **异步写日志**：线程池满时丢弃日志。可接受，记录失败不影响业务
- **错误日志打爆**：30 天清理 + 单条截断
- **管理员误操作**：自锁保护 + 二次确认；部署前再加操作审计
- **逻辑删除/唯一键**：用户只禁用不删除
- **概览聚合性能**：数据量小；后续可加缓存

## 8. 部署前需要补的（本期不做）

- 管理员操作审计表（谁改了谁的角色/密码）
- 错误日志脱敏增强（URL query、message 中的敏感信息）
- 密码重置改为一次性链接或邮件验证码
- 接口限流与登录失败锁定

## 9. 分期交付

- **第一期**：HTTP 500 + 错误采集 + 概览接口/页面 + 错误日志接口/页面
- **第二期**：用户管理接口/页面 + 注册角色白名单 + 约束测试

每期一个 PR，附验证证据。
