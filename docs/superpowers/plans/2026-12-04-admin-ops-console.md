# 管理员运维台 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 为管理员提供「运维台」——平台概览、用户管理、系统错误日志，先本地可用、后续可部署。

**Architecture:** 后端新增 `AdminController`（类级 ADMIN 权限）与三个服务：统计聚合、错误日志读写、用户管理；未处理异常改为 HTTP 500 并异步落 `app_error_logs`。前端新增 `/admin/console` 单页三 tab，复用现有 `Result`/`PageResult`/Element Plus/ECharts。

**Tech Stack:** Spring Boot 3.2、MyBatis-Plus、MySQL 8、Vue 3、Element Plus、ECharts、JUnit 5 + Mockito。

**Spec:** `docs/superpowers/specs/2026-12-04-admin-ops-console-design.md`

## Global Constraints

- 仅 `ADMIN` 可访问 `/admin/**`（`@PreAuthorize("hasRole('ADMIN')")`）
- 任何响应都不得包含 `password` 字段
- 用户只禁用不删除（`users` 逻辑删除 + 用户名唯一键的已知冲突）
- 不能修改自己的角色/状态；至少保留一个启用状态的 ADMIN（服务层守卫）
- 错误日志不得包含请求体、参数、Header、Token；`message` ≤1000、`stack_trace` ≤8000
- 分页统一 `PageResult<T>`；响应统一 `Result<T>`
- 数据库以 `database/schema.sql` 为唯一 baseline
- 公开注册只允许 `STUDENT` / `TEACHER`

## File Structure

**后端（新增）**

| 文件 | 职责 |
|---|---|
| `entity/AppErrorLog.java` | 错误日志实体 |
| `mapper/AppErrorLogMapper.java` | 错误日志持久化 |
| `service/ErrorLogRecorder.java` | 异步落库、截断、30 天清理 |
| `service/AdminStatsService.java` | 概览聚合（只读） |
| `service/AdminErrorService.java` | 错误日志分页/详情 |
| `service/AdminUserService.java` | 用户列表/创建/角色/状态/密码 + 守卫 |
| `controller/AdminController.java` | `/admin/**` 入口，类级 ADMIN 权限 |
| `vo/AdminOverviewVO.java`、`vo/AdminUserVO.java`、`vo/AppErrorLogVO.java` | 响应模型 |
| `dto/AdminCreateUserRequest.java` | 新建用户请求 |

**后端（修改）**

| 文件 | 改动 |
|---|---|
| `common/exception/GlobalExceptionHandler.java` | 未处理异常 → 500 + recorder |
| `service/UserService.java` | 注册角色白名单 |
| `database/schema.sql` | 追加 `app_error_logs` |

**前端（新增/修改）**

| 文件 | 改动 |
|---|---|
| `api/admin.ts`（新） | 运维台 API |
| `views/admin/AdminConsole.vue`（新） | 三个 tab 的运维台页面 |
| `router/index.ts` | 新增 `/admin/console` |
| `utils/request.ts` | 5xx 优先展示后端 message |

**测试**

| 文件 | 覆盖 |
|---|---|
| `ErrorLogRecorderTest` | 截断、异常吞掉、清理 |
| `UnhandledExceptionCaptureTest` | 500 + recorder 调用 |
| `AdminStatsServiceTest` | 概览口径与趋势分组 |
| `AdminErrorServiceTest` | 列表无堆栈、详情有堆栈 |
| `UserServiceRegisterTest` | 注册角色白名单 |
| `AdminUserServiceTest` | 列表/创建 |
| `AdminUserGuardTest` | 自锁、最后 ADMIN、角色/状态校验 |

## Review Focus

| 输入/条件 | 合理预期 | 归属任务 |
|---|---|---|
| 已禁用管理员持旧 token 访问 `/admin/**` | 被拒绝（JWT 过滤器每次重载用户） | Task 3 |
| 超长异常消息/堆栈 | 截断后入库，不报错、不撑爆 | Task 2 |
| 错误日志表不存在（旧库未执行 baseline） | 概览/日志接口降级为空并记录告警，页面不白屏 | Task 4/5 |
| 两个 ADMIN、其中一个已禁用 | 「最后一个启用 ADMIN」判断只数启用者 | Task 11 |
| 非法日期筛选 `from=abc` | 返回 400，不被当成系统错误记录 | Task 5 |

---

## Phase 1：错误采集 + 概览 + 错误日志（只读）

### Task 1: 新增 app_error_logs 表、实体与 Mapper

**Files:**
- Modify: `database/schema.sql`（文件末尾追加建表）
- Create: `smartedu-backend/src/main/java/com/smartedu/entity/AppErrorLog.java`
- Create: `smartedu-backend/src/main/java/com/smartedu/mapper/AppErrorLogMapper.java`

**Interfaces:**
- Produces: `AppErrorLog`（字段：`Long id, LocalDateTime occurredAt, String method, String path, Integer status, String exceptionClass, String message, String stackTrace, Long userId, LocalDateTime createdAt`）
- Produces: `AppErrorLogMapper extends BaseMapper<AppErrorLog>`

- [ ] **Step 1: 在 `database/schema.sql` 末尾追加表**

使用设计文档 §5.1 的 DDL（`CREATE TABLE IF NOT EXISTS app_error_logs ...`，含 `idx_occurred_at`、`idx_path`）。

- [ ] **Step 2: 创建实体**

`AppErrorLog` 使用 `@Data`、`@TableName("app_error_logs")`、`@TableId(type = IdType.AUTO)`；其余字段与列同名驼峰。

- [ ] **Step 3: 创建 Mapper**

```java
@Mapper
public interface AppErrorLogMapper extends BaseMapper<AppErrorLog> {
}
```

- [ ] **Step 4: 在测试库验证表结构**

Run: `mysql -u root -p < database/schema.sql`（已有库执行应幂等，`SHOW TABLES LIKE 'app_error_logs'` 有结果）
Expected: 表存在，再次执行不报错。

- [ ] **Step 5: Commit**

```bash
git add database/schema.sql smartedu-backend/src/main/java/com/smartedu/entity/AppErrorLog.java smartedu-backend/src/main/java/com/smartedu/mapper/AppErrorLogMapper.java
git commit -m "feat: add app_error_logs table, entity and mapper"
```

### Task 2: ErrorLogRecorder（异步落库 + 截断 + 清理）

**Files:**
- Create: `smartedu-backend/src/main/java/com/smartedu/service/ErrorLogRecorder.java`
- Test: `smartedu-backend/src/test/java/com/smartedu/service/ErrorLogRecorderTest.java`

**Interfaces:**
- Consumes: `AppErrorLogMapper`、`AppErrorLog`
- Produces:
  - `@Async void record(String method, String path, Integer status, Throwable error, Long userId)`
  - `static String truncate(String value, int max)`
  - `@Scheduled(cron = "0 30 3 * * ?") void purgeOldLogs()`

- [ ] **Step 1: 写失败测试**

```java
@ExtendWith(MockitoExtension.class)
class ErrorLogRecorderTest {
    @Mock AppErrorLogMapper mapper;
    @InjectMocks ErrorLogRecorder recorder;

    @Test void recordsTruncatedMessageAndStack() {
        String longMessage = "x".repeat(2000);
        recorder.record("GET", "/api/x", 500, new RuntimeException(longMessage), 7L);

        ArgumentCaptor<AppErrorLog> captor = ArgumentCaptor.forClass(AppErrorLog.class);
        verify(mapper).insert(captor.capture());
        assertEquals(1000, captor.getValue().getMessage().length());
        assertTrue(captor.getValue().getStackTrace().length() <= 8000);
        assertEquals(7L, captor.getValue().getUserId());
    }

    @Test void neverThrowsWhenInsertFails() {
        when(mapper.insert(any())).thenThrow(new RuntimeException("db down"));
        assertDoesNotThrow(() -> recorder.record("GET", "/api/x", 500, new RuntimeException("boom"), null));
    }

    @Test void truncateKeepsShortText() {
        assertEquals("abc", ErrorLogRecorder.truncate("abc", 10));
        assertEquals("abcde", ErrorLogRecorder.truncate("abcdef", 5));
    }
}
```

- [ ] **Step 2: 运行，确认失败**

Run: `cd smartedu-backend && mvn -B -q test -Dtest=ErrorLogRecorderTest`
Expected: 编译失败（`ErrorLogRecorder` 不存在）。

- [ ] **Step 3: 实现**

`record` 内 `try/catch (Exception ignored)`；`occurredAt=now`、`createdAt=now`；`exceptionClass=error.getClass().getName()`；`stackTrace` 用 `StringWriter/PrintWriter`，再 `truncate(..., 8000)`。
`purgeOldLogs` 删除 `occurredAt < now-30d`，失败只记 warn。

- [ ] **Step 4: 运行通过**

Run: `cd smartedu-backend && mvn -B -q test -Dtest=ErrorLogRecorderTest`
Expected: `Tests run: 3, Failures: 0, Errors: 0`。

- [ ] **Step 5: Commit**

```bash
git add smartedu-backend/src/main/java/com/smartedu/service/ErrorLogRecorder.java smartedu-backend/src/test/java/com/smartedu/service/ErrorLogRecorderTest.java
git commit -m "feat: add async error log recorder with truncation and retention"
```

### Task 3: 未处理异常返回 HTTP 500 并记录

**Files:**
- Modify: `smartedu-backend/src/main/java/com/smartedu/common/exception/GlobalExceptionHandler.java`
- Test: `smartedu-backend/src/test/java/com/smartedu/common/exception/UnhandledExceptionCaptureTest.java`

**Interfaces:**
- Consumes: `ErrorLogRecorder.record(...)`
- Produces: `ResponseEntity<Result<?>> handleException(Exception e, HttpServletRequest request)`

- [ ] **Step 1: 写失败测试（@WebMvcTest + 测试专有 controller）**

```java
@WebMvcTest(controllers = UnhandledExceptionCaptureTest.BoomController.class)
@AutoConfigureMockMvc(addFilters = false)
class UnhandledExceptionCaptureTest {
    @Autowired MockMvc mockMvc;
    @MockBean ErrorLogRecorder recorder;

    @RestController static class BoomController {
        @GetMapping("/test/boom") void boom() { throw new IllegalStateException("boom"); }
    }

    @Test void returns500AndRecords() throws Exception {
        mockMvc.perform(get("/test/boom"))
            .andExpect(status().isInternalServerError())
            .andExpect(jsonPath("$.code").value(500));
        verify(recorder).record(eq("GET"), contains("/test/boom"), eq(500), any(IllegalStateException.class), isNull());
    }
}
```

- [ ] **Step 2: 运行，确认得到 200（失败）**

Run: `cd smartedu-backend && mvn -B -q test -Dtest=UnhandledExceptionCaptureTest`
Expected: FAIL，实际状态 200。

- [ ] **Step 3: 实现**

`handleException` 签名加 `HttpServletRequest`，改为返回 `ResponseEntity.status(500).body(Result.error("系统繁忙，请稍后重试"))`；调用 `recorder.record(request.getMethod(), request.getRequestURI(), 500, e, currentUserId())`。`currentUserId()` 从 `SecurityContextHolder` 的 `JwtAuthenticationToken` 取，取不到返回 `null`。

- [ ] **Step 4: 同步前端错误提示**

`smartedu-ui/src/utils/request.ts` 的 `error` 分支 `case 500:` 改为优先 `error.response?.data?.message`：

```ts
case 500:
  ElMessage.error(error.response?.data?.message || '服务器错误')
  break
```

- [ ] **Step 5: 运行通过**

Run: `cd smartedu-backend && mvn -B -q test -Dtest=UnhandledExceptionCaptureTest`
Expected: PASS。

- [ ] **Step 6: 回归既有测试**

Run: `cd smartedu-backend && mvn -B test`
Expected: 全部通过（含原有 6 个）。

- [ ] **Step 7: Commit**

```bash
git add smartedu-backend/src/main/java/com/smartedu/common/exception/GlobalExceptionHandler.java smartedu-backend/src/test/java/com/smartedu/common/exception/UnhandledExceptionCaptureTest.java smartedu-ui/src/utils/request.ts
git commit -m "feat: return HTTP 500 for unhandled exceptions and record them"
```

### Task 4: 概览统计服务与 VO

**Files:**
- Create: `smartedu-backend/src/main/java/com/smartedu/vo/AdminOverviewVO.java`
- Create: `smartedu-backend/src/main/java/com/smartedu/service/AdminStatsService.java`
- Test: `smartedu-backend/src/test/java/com/smartedu/service/AdminStatsServiceTest.java`

**Interfaces:**
- Consumes: `UserMapper`、`HomeworkMapper`、`HomeworkSubmissionMapper`、`VideoPostMapper`、`NewsMapper`、`AppErrorLogMapper`
- Produces: `AdminOverviewVO getOverview()`

`AdminOverviewVO` 嵌套 `UserStats/HomeworkStats/VideoStats/NewsStats/TrendPoint`，字段按设计 §5.3、口径按 §5.5。

- [ ] **Step 1: 写失败测试**

Mock 六个 mapper，`selectCount(any())` 依次返回固定值；断言：
- `userStats.total == 10`、`newToday == 2`
- `homeworkStats.published == 3`（`status IN (1,2,3)`）
- `pendingGrading == 1`
- `trend` 长度为 7，最后一天 `newUsers` 与 `submissions` 与 mock 一致
（对 `selectList` 返回构造好的 `User`/`HomeworkSubmission`，只填 `createdAt`/`submitTime`）

- [ ] **Step 2: 运行，确认失败**

Run: `cd smartedu-backend && mvn -B -q test -Dtest=AdminStatsServiceTest`
Expected: 编译失败。

- [ ] **Step 3: 实现**

聚合用 `LambdaQueryWrapper`：
- 用户：`selectCount` 分组（total/enabled/disabled/role/newToday）
- 作业：total、`status.in(1,2,3)`、`status.eq(1)`
- 提交：`grade_status.eq(1)`
- 视频：`status.eq(0)` / `eq(1)`
- 新闻：total、`createdAt >= todayStart`
- 趋势：`selectList` 取近 7 天 `created_at` / `submit_time`，Java 侧按 `LocalDate` 分组补零
- 最近错误：`selectList` 按 `occurred_at desc limit 5`，映射为 `AppErrorLogVO`（无堆栈）

- [ ] **Step 4: 运行通过**

Run: `cd smartedu-backend && mvn -B -q test -Dtest=AdminStatsServiceTest`
Expected: PASS。

- [ ] **Step 5: Commit**

```bash
git add smartedu-backend/src/main/java/com/smartedu/vo/AdminOverviewVO.java smartedu-backend/src/main/java/com/smartedu/service/AdminStatsService.java smartedu-backend/src/test/java/com/smartedu/service/AdminStatsServiceTest.java
git commit -m "feat: add admin overview statistics service"
```

### Task 5: 错误日志查询服务与接口

**Files:**
- Create: `smartedu-backend/src/main/java/com/smartedu/vo/AppErrorLogVO.java`
- Create: `smartedu-backend/src/main/java/com/smartedu/service/AdminErrorService.java`
- Create: `smartedu-backend/src/main/java/com/smartedu/controller/AdminController.java`
- Test: `smartedu-backend/src/test/java/com/smartedu/service/AdminErrorServiceTest.java`

**Interfaces:**
- Produces:
  - `PageResult<AppErrorLogVO> list(int pageNum, int pageSize, String path, LocalDate from, LocalDate to)`
  - `AppErrorLogVO detail(Long id)`（含 `stackTrace`；不存在抛 `BusinessException`）

- [ ] **Step 1: 写失败测试**

Mock `AppErrorLogMapper`：`selectPage` 返回一条记录，断言列表 VO **不含堆栈**（`stackTrace == null`）；`detail` 返回含堆栈；`detail(404L)` 抛 `BusinessException`。

- [ ] **Step 2: 运行失败**

Run: `cd smartedu-backend && mvn -B -q test -Dtest=AdminErrorServiceTest`
Expected: 编译失败。

- [ ] **Step 3: 实现服务与控制器**

`AdminController` 类级 `@RequestMapping("/admin")` + `@PreAuthorize("hasRole('ADMIN')")`：

```java
@GetMapping("/overview") Result<AdminOverviewVO> overview()
@GetMapping("/errors") Result<PageResult<AppErrorLogVO>> errors(
    @RequestParam(defaultValue="1") Integer pageNum,
    @RequestParam(defaultValue="20") Integer pageSize,
    @RequestParam(required=false) String path,
    @RequestParam(required=false) @DateTimeFormat(iso=DATE) LocalDate from,
    @RequestParam(required=false) @DateTimeFormat(iso=DATE) LocalDate to)
@GetMapping("/errors/{id}") Result<AppErrorLogVO> errorDetail(@PathVariable Long id)
```

`list` 按 `occurred_at desc`；`path` 用 `like`；`from/to` 转当天起止时间。

- [ ] **Step 4: 运行通过**

Run: `cd smartedu-backend && mvn -B -q test -Dtest=AdminErrorServiceTest`
Expected: PASS。

- [ ] **Step 5: 接口冒烟**

启动后端后：`GET /api/admin/overview` 与 `/api/admin/errors` 带 admin token 返回 200；教师 token 返回 403；`/admin/errors?from=abc` 返回 400。

- [ ] **Step 6: Commit**

```bash
git add smartedu-backend/src/main/java/com/smartedu/{vo/AppErrorLogVO.java,service/AdminErrorService.java,controller/AdminController.java} smartedu-backend/src/test/java/com/smartedu/service/AdminErrorServiceTest.java
git commit -m "feat: add admin overview and error log endpoints"
```

### Task 6: 前端运维台（概览 + 错误日志）

**Files:**
- Create: `smartedu-ui/src/api/admin.ts`
- Create: `smartedu-ui/src/views/admin/AdminConsole.vue`
- Modify: `smartedu-ui/src/router/index.ts`（`/admin` children 最前面）

**Interfaces:**
- Consumes: `GET /admin/overview`、`GET /admin/errors`、`GET /admin/errors/{id}`
- Produces: `AdminConsole.vue`；路由 name `AdminConsole`、path `/admin/console`

- [ ] **Step 1: 写 API 模块**

`getOverview()`、`getErrors(params)`、`getErrorDetail(id)`，类型与后端 VO 对齐。

- [ ] **Step 2: 路由**

在 `/admin` children 首位插入：

```ts
{ path: 'console', name: 'AdminConsole', component: () => import('@/views/admin/AdminConsole.vue'), meta: { title: '运维台', icon: 'Monitor' } }
```

- [ ] **Step 3: 页面**

`el-tabs` 两个 tab：
- 概览：6 个统计卡片、7 天趋势（`echarts` 折线）、最近错误表
- 错误日志：路径/日期筛选、表格、`@expand-change` 时调用 `getErrorDetail` 渲染 `<pre>`
空态、加载态、错误提示齐全；写操作无（本期只读）。

- [ ] **Step 4: 类型检查与构建**

Run: `cd smartedu-ui && npx vue-tsc --noEmit && npm run build`
Expected: 0 类型错误、构建成功。

- [ ] **Step 5: 浏览器验证**

用 admin 登录，确认菜单出现「运维台」、两个 tab 有数据；用 teacher 登录确认无入口且直接访问 `/admin/console` 被重定向。

- [ ] **Step 6: Commit**

```bash
git add smartedu-ui/src/api/admin.ts smartedu-ui/src/views/admin/AdminConsole.vue smartedu-ui/src/router/index.ts
git commit -m "feat: add admin ops console page (overview and error logs)"
```

### Task 7: Phase 1 端到端回归

**Files:**
- Modify: `scripts/e2e-smoke.py`

- [ ] **Step 1: 管理员登录兼容**

`login()` 对 admin 依次尝试 `admin`、`admin001`。

- [ ] **Step 2: 增加只读检查**

```python
call("运维台概览", "GET", "/admin/overview", admin)
call("错误日志分页", "GET", "/admin/errors?pageNum=1&pageSize=5", admin)
call("错误日志详情", "GET", f"/admin/errors/{first_id}", admin)  # 无数据时跳过
call("教师访问管理接口", "GET", "/admin/overview", teacher)  # 期望 403
```

- [ ] **Step 3: 运行**

Run: 启动后端后 `python3 scripts/e2e-smoke.py`
Expected: 全部通过，教师访问返回 403（脚本需把 403 视为预期，新增 `expect_forbidden` 辅助）。

- [ ] **Step 4: Commit**

```bash
git add scripts/e2e-smoke.py
git commit -m "test: extend e2e with admin overview and error log checks"
```

---

## Phase 2：用户管理 + 注册角色白名单

### Task 8: 公开注册角色白名单

**Files:**
- Modify: `smartedu-backend/src/main/java/com/smartedu/service/UserService.java`
- Test: `smartedu-backend/src/test/java/com/smartedu/service/UserServiceRegisterTest.java`

**Interfaces:**
- Consumes: 现有 `register(RegisterRequest)`
- Produces: 角色非 `STUDENT/TEACHER` 时抛 `BusinessException("不允许注册该角色")`

- [ ] **Step 1: 写失败测试**（mock `UserMapper`、`PasswordEncoder`、`JwtUtil`）

`role=ADMIN` → `assertThrows(BusinessException.class)`；`role=STUDENT` → 正常插入且密码被 encode。

- [ ] **Step 2: 运行失败**（当前 ADMIN 会通过）

Run: `cd smartedu-backend && mvn -B -q test -Dtest=UserServiceRegisterTest`

- [ ] **Step 3: 实现白名单并重建 UserService 的构造器 mock 依赖**

- [ ] **Step 4: 运行通过 + `mvn -B test`**

- [ ] **Step 5: Commit**

```bash
git add smartedu-backend/src/main/java/com/smartedu/service/UserService.java smartedu-backend/src/test/java/com/smartedu/service/UserServiceRegisterTest.java
git commit -m "fix: restrict public registration to student and teacher roles"
```

### Task 9: 用户列表与创建

**Files:**
- Create: `smartedu-backend/src/main/java/com/smartedu/vo/AdminUserVO.java`
- Create: `smartedu-backend/src/main/java/com/smartedu/dto/AdminCreateUserRequest.java`
- Create: `smartedu-backend/src/main/java/com/smartedu/service/AdminUserService.java`
- Test: `smartedu-backend/src/test/java/com/smartedu/service/AdminUserServiceTest.java`

**Interfaces:**
- Produces:
  - `PageResult<AdminUserVO> list(int pageNum, int pageSize, String keyword, String role, Integer status)`
  - `Long create(AdminCreateUserRequest request)`

- [ ] **Step 1: 写失败测试**

- `list`：keyword 匹配用户名或姓名（`like` 组合为 `(username like ? or real_name like ?)`），VO 不含 password
- `create`：密码被 `PasswordEncoder.encode`；用户名重复抛 `BusinessException`；`role=ADMIN` 允许

- [ ] **Step 2: 运行失败**

- [ ] **Step 3: 实现**

`AdminUserVO` 字段：id、username、realName、email、phone、role、grade、major、className、department、title、status、lastLoginTime、createdAt。查询用 `LambdaQueryWrapper` + `Page`。

- [ ] **Step 4: 运行通过**

- [ ] **Step 5: Commit**

```bash
git add smartedu-backend/src/main/java/com/smartedu/{vo/AdminUserVO.java,dto/AdminCreateUserRequest.java,service/AdminUserService.java} smartedu-backend/src/test/java/com/smartedu/service/AdminUserServiceTest.java
git commit -m "feat: add admin user listing and creation"
```

### Task 10: 改角色 / 启禁用 / 重置密码 + 守卫

**Files:**
- Modify: `smartedu-backend/src/main/java/com/smartedu/service/AdminUserService.java`
- Modify: `smartedu-backend/src/main/java/com/smartedu/controller/AdminController.java`
- Modify: `smartedu-backend/src/main/java/com/smartedu/dto/AdminCreateUserRequest.java`（如复用校验）
- Test: `smartedu-backend/src/test/java/com/smartedu/service/AdminUserGuardTest.java`

**Interfaces:**
- Produces:
  - `void changeRole(Long id, String role, Long operatorId)`
  - `void changeStatus(Long id, Integer status, Long operatorId)`
  - `void resetPassword(Long id, String newPassword)`

- [ ] **Step 1: 写失败测试**

覆盖：
- 修改自己 → `BusinessException`
- 降级唯一启用 ADMIN → `BusinessException`
- 存在两个启用 ADMIN 时降级其一 → 成功
- 非法角色 / 非法状态 → `BusinessException`
- 重置密码写入的是 encode 后的值

- [ ] **Step 2: 运行失败**

- [ ] **Step 3: 实现守卫**

`assertNotSelf(id, operatorId)`；`assertNotLastEnabledAdmin(target)`：统计 `role=ADMIN AND status=1 AND id<>target`，为 0 则拒绝。控制器从 `JwtAuthenticationToken` 取 operatorId。

- [ ] **Step 4: 运行通过 + 全量测试**

Run: `cd smartedu-backend && mvn -B test`
Expected: 全部通过。

- [ ] **Step 5: Commit**

```bash
git add smartedu-backend/src/main/java/com/smartedu/service/AdminUserService.java smartedu-backend/src/main/java/com/smartedu/controller/AdminController.java smartedu-backend/src/test/java/com/smartedu/service/AdminUserGuardTest.java
git commit -m "feat: add admin user role/status/password management with guards"
```

### Task 11: 前端用户管理 tab

**Files:**
- Modify: `smartedu-ui/src/api/admin.ts`
- Modify: `smartedu-ui/src/views/admin/AdminConsole.vue`

- [ ] **Step 1: API**

`getUsers`、`createUser`、`changeRole`、`changeStatus`、`resetPassword`。

- [ ] **Step 2: 页面**

新增「用户」tab：搜索、角色/状态筛选、表格、新建弹窗、行内操作（改角色下拉、启用/禁用、重置密码弹窗）、二次确认；当前登录用户所在行禁用改角色/禁用按钮。

- [ ] **Step 3: 类型检查与构建**

Run: `cd smartedu-ui && npx vue-tsc --noEmit && npm run build`

- [ ] **Step 4: 浏览器验证**

新建 `e2e_probe` 教师 → 登录成功 → 禁用 → 登录提示禁用 → 重置密码 → 新密码登录。验证完禁用账号，不删除。

- [ ] **Step 5: Commit**

```bash
git add smartedu-ui/src/api/admin.ts smartedu-ui/src/views/admin/AdminConsole.vue
git commit -m "feat: add admin user management tab"
```

### Task 12: Phase 2 端到端回归与收尾

**Files:**
- Modify: `scripts/e2e-smoke.py`
- Modify: `docs/superpowers/specs/2026-12-04-admin-ops-console-design.md`（如需记录偏差）

- [ ] **Step 1: 增加管理员流程**

- 复用/创建 `e2e_probe`（TEACHER）
- 禁用 → 断言登录被拒；重置密码 → 断言新密码可登录
- 尝试 `role=ADMIN` 公开注册 → 断言失败
- 教师访问 `/admin/users` → 403
- 最后禁用 `e2e_probe`

- [ ] **Step 2: 运行全量 E2E**

Run: 启动后端后 `python3 scripts/e2e-smoke.py`
Expected: 全部通过。

- [ ] **Step 3: 浏览器三端导航回归**

按既有 `scripts`（或手工）验证 teacher/student/admin 菜单切换内容正常（沿用上一次的 22 项检查）。

- [ ] **Step 4: Commit**

```bash
git add scripts/e2e-smoke.py
git commit -m "test: extend e2e with admin user management flows"
```

---

## 交付顺序

1. Phase 1（Task 1–7）：只读能力，可独立上线
2. Phase 2（Task 8–12）：写操作，完成运维闭环

每个 Task 结束跑一次 `mvn -B test`（涉及前端时加 `npm run build`），
每期结束按 `finishing-a-development-branch` 流程提交 PR。
