#!/usr/bin/env python3
"""SmartEdu 端到端冒烟测试。

用法：
    python3 scripts/e2e-smoke.py
    E2E_BASE_URL=http://localhost:18080/api python3 scripts/e2e-smoke.py

会创建 E2E- 前缀的课程/作业/帖子/视频等测试数据；需要后端已启动并配置好 AI Key。
验证「错误采集」时后端需以 --app.diagnostics.enabled=true 启动（默认关闭）。
"""
import json
import os
import subprocess
import time
import urllib.error
import urllib.request

BASE = os.environ.get("E2E_BASE_URL", "http://localhost:8080/api")
RESULTS = []


def http(method, path, token=None, body=None, timeout=60):
    url = BASE + path
    data = None
    headers = {}
    if body is not None:
        data = json.dumps(body).encode()
        headers["Content-Type"] = "application/json"
    if token:
        headers["Authorization"] = "Bearer " + token
    req = urllib.request.Request(url, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=timeout) as r:
            raw = r.read()
            status = r.status
    except urllib.error.HTTPError as e:
        raw = e.read()
        status = e.code
    except Exception as e:
        return 0, None, str(e).encode()
    try:
        js = json.loads(raw)
    except Exception:
        js = None
    return status, js, raw


def record(name, status, js, note=""):
    code = js.get("code") if isinstance(js, dict) else None
    ok = status == 200 and code in (200, None)
    msg = note or (js.get("message") if isinstance(js, dict) else "")
    RESULTS.append({"name": name, "status": status, "code": code, "ok": ok, "msg": msg})
    return js


def call(name, method, path, token=None, body=None, timeout=60):
    status, js, _ = http(method, path, token, body, timeout)
    return record(name, status, js)


def call_status(name, method, path, token, expected, body=None, timeout=60):
    status, js, _ = http(method, path, token, body, timeout)
    ok = status == expected
    RESULTS.append({"name": name, "status": status, "code": js.get("code") if isinstance(js, dict) else None,
                    "ok": ok, "msg": f"expected {expected}, got {status}"})
    return js


def call_biz_error(name, method, path, token=None, body=None):
    status, js, _ = http(method, path, token, body)
    code = js.get("code") if isinstance(js, dict) else None
    ok = status == 200 and code not in (200, None)
    RESULTS.append({"name": name, "status": status, "code": code, "ok": ok,
                    "msg": f"expected business error, got code {code}"})
    return js


def upload(name, path, token, fields, files, timeout=180):
    cmd = ["curl", "-s", "-w", "\n%{http_code}", "--max-time", str(timeout),
           "-X", "POST", BASE + path, "-H", "Authorization: Bearer " + token]
    for k, v in fields.items():
        cmd += ["-F", f"{k}={v}"]
    for k, f in files.items():
        cmd += ["-F", f"{k}=@{f}"]
    out = subprocess.run(cmd, capture_output=True, text=True).stdout
    body, _, status = out.rpartition("\n")
    try:
        js = json.loads(body)
    except Exception:
        js = None
    return record(name, int(status or 0), js)


def login(user, pwd="123456"):
    status, js, _ = http("POST", "/auth/login", body={"username": user, "password": pwd})
    if status == 200 and js and js.get("code") == 200:
        return js["data"]["token"]
    return None


# ---------------- 登录 ----------------
admin = login("admin") or login("admin001")
teacher = login("teacher001")
student = login("student001")
record("登录 admin", 200 if admin else 500, {"code": 200 if admin else 0}, "admin")
record("登录 teacher001", 200 if teacher else 500, {"code": 200 if teacher else 0}, "teacher")
record("登录 student001", 200 if student else 500, {"code": 200 if student else 0}, "student")

call("当前用户信息", "GET", "/auth/info", teacher)
call("用户资料", "GET", "/user/info", student)

# ---------------- 课程 ----------------
call("课程列表", "GET", "/course/list", student)
course = call("创建 E2E 课程", "POST", "/course/create", teacher, {
    "courseName": "E2E-数据结构", "courseCode": "E2E" + str(int(time.time()))[-6:],
    "description": "端到端测试课程", "credit": 3, "semester": "2026-2027-1",
    "grade": "2023 级", "major": "计算机科学与技术"})
course_id = (course or {}).get("data")
call("教师课程", "GET", "/course/teacher", teacher)
if course_id:
    call("课程详情", "GET", f"/course/{course_id}", teacher)
    call("绑定课程", "POST", "/course/teacher/assign", teacher, {"courseIds": [course_id]})

# ---------------- 作业链路 ----------------
with open("/tmp/e2e_homework.txt", "w", encoding="utf-8") as f:
    f.write("E2E 作业：\n1. 简述二叉树的前序遍历。\n2. 说明哈希冲突的两种解决方法。\n")

pub = upload("发布作业（上传文档）", "/teacher/homework/quick-publish", teacher,
             {"title": "E2E-作业", "courseId": str(course_id or 1), "description": "端到端验证"},
             {"file": "/tmp/e2e_homework.txt"})
homework_id = ((pub or {}).get("data") or {}).get("id")
call("教师作业列表", "GET", f"/teacher/homework/list?pageNum=1&pageSize=10", teacher)
if homework_id:
    call("作业详情", "GET", f"/teacher/homework/{homework_id}", teacher)
    print("等待 AI 解析...")
    for _ in range(20):
        st, js, _ = http("GET", f"/teacher/homework/{homework_id}/ai-analysis", teacher)
        if js and js.get("code") == 200:
            status_val = (js.get("data") or {}).get("aiAnalysisStatus")
            if status_val in (2, 3, 4):
                record("作业 AI 解析", 200, js, f"status={status_val}")
                break
        time.sleep(4)
    else:
        record("作业 AI 解析", 200, {"code": 500}, "超时未完成")

# 学生提交
sub = upload("学生提交作业", "/student/homework/submit", student,
             {"homeworkId": str(homework_id or 1), "content": "E2E 学生答案：前序是根左右。"}, {})
call("学生作业列表", "GET", "/student/homework/list?pageNum=1&pageSize=10", student)
if homework_id:
    call("学生作业详情", "GET", f"/student/homework/{homework_id}", student)
    sub_list = call("教师查看提交", "GET", f"/teacher/homework/{homework_id}/submissions?pageNum=1&pageSize=10", teacher)
    rows = ((sub_list or {}).get("data") or {}).get("list") or []
    if rows:
        sid = rows[0].get("id") or rows[0].get("submissionId")
        call("教师手动批改", "POST", f"/teacher/homework/{sid}/grade?score=88&comment=E2E%E6%89%B9%E6%94%B9", teacher)
    call("AI 自动批改", "POST", f"/teacher/homework/{homework_id}/auto-grade", teacher, timeout=180)
    call("作业统计", "GET", f"/teacher/homework/analysis/overview?courseId={course_id}", teacher)
    call("学生学情（教师视角）", "GET", f"/teacher/homework/analysis/student/1?courseId={course_id}", teacher)
    call("提醒学生", "POST", "/teacher/homework/analysis/remind", teacher,
         {"courseId": course_id, "studentIds": [1], "message": "E2E 提醒：注意作业截止时间"})

# ---------------- 学生看板与学习 ----------------
call("学习看板", "GET", f"/student/learning/dashboard?userId=1&days=28", student)
call("保存学习笔记", "POST", "/student/learning/dashboard/note?userId=1", student, {
    "date": time.strftime("%Y-%m-%d"), "completedSummary": "E2E 完成任务",
    "pendingSummary": "E2E 待办", "aiToolSummary": "E2E AI 使用", "reflection": "E2E 复盘"})
call("读取学习笔记", "GET", f"/student/learning/dashboard/note?userId=1&date={time.strftime('%Y-%m-%d')}", student)
if course_id:
    call("知识图谱", "GET", f"/student/learning/knowledge-graph?courseId={course_id}", student)
call("错题分析", "GET", "/student/learning/error-analysis?courseId=" + str(course_id or 1), student)
call("错题列表", "GET", "/student/learning/error-questions?courseId=" + str(course_id or 1), student)
call("推荐题目", "GET", "/student/learning/recommend-questions?count=5", student)
call("学情分析", "GET", f"/student/learning/analysis?studentId=1&courseId={course_id}", student)
call("学生课程", "GET", "/student/learning/courses", student)
call("学习提醒", "GET", "/student/learning/reminders", student)

# ---------------- 问答大厅 ----------------
call("帖子列表", "GET", "/question-hall/topics?pageNum=1&pageSize=10", student)
topic = upload("发帖", "/question-hall/topics", student,
               {"title": "E2E-提问：什么是红黑树", "content": "端到端测试内容", "category": "QUESTION"}, {})
topic_id = (topic or {}).get("data")
if topic_id:
    call("帖子详情", "GET", f"/question-hall/topics/{topic_id}", student)
    call("点赞帖子", "POST", f"/question-hall/topics/{topic_id}/like", student)
    reply = upload("回复帖子", f"/question-hall/topics/{topic_id}/replies", teacher,
                   {"content": "E2E 教师回复"}, {})
    reply_id = (reply or {}).get("data")
    if reply_id:
        call("点赞回复", "POST", f"/question-hall/replies/{reply_id}/like", student)
        call("采纳回复", "POST", f"/question-hall/topics/{topic_id}/accept/{reply_id}", student)

# ---------------- 视频 ----------------
video = call("视频首页", "GET", "/video/home", student)
video_list = call("视频列表", "GET", "/video/list?page=1&size=10", student)
call("视频投稿", "POST", "/video/submit", student, {
    "title": "E2E-视频投稿", "coverUrl": "https://example.com/e2e.jpg",
    "videoUrl": "https://www.bilibili.com/video/BV1xx411c7mD", "description": "端到端测试"})
call("待审核视频", "GET", "/video/pending?page=1&size=10", admin)
call("收藏视频", "POST", "/video/1/collect", student)
call("我的收藏", "GET", "/video/collections?page=1&size=10", student)

# ---------------- 首页推荐 ----------------
call("推荐列表", "GET", "/home-recommend/list", student)
call("按位置查询", "GET", "/home-recommend/position/1", admin)
call("可推荐视频", "GET", "/home-recommend/unrecommended?page=1&size=10", admin)

# ---------------- 新闻 ----------------
call("新闻轮播", "GET", "/news/carousel", student)
news_list = call("新闻列表", "GET", "/news/list?page=1&size=5", student)
call("新闻管理列表", "GET", "/news/admin/list?pageNum=1&pageSize=5", admin)
news = call("创建新闻", "POST", "/news/save", admin, {
    "title": "E2E-测试新闻", "summary": "端到端测试", "content": "内容",
    "newsType": 2, "isTop": 0, "isManual": 1})
news_id = (news or {}).get("data", {}).get("id") if isinstance((news or {}).get("data"), dict) else None
if news_id:
    call("新闻置顶", "PUT", f"/news/{news_id}/top", admin, {"isTop": 1})
    call("删除新闻", "DELETE", f"/news/{news_id}", admin)

# ---------------- 课堂评估 ----------------
if course_id:
    call("课堂评估总览", "GET", f"/teacher/class-evaluation/overview?courseId={course_id}", teacher)
    eval_payload = {
        "courseId": course_id, "sessionDate": time.strftime("%Y-%m-%d"),
        "sessionTitle": "E2E 课堂评估", "teachingTopic": "二叉树",
        "startTime": "08:00:00", "endTime": "09:40:00", "weekNumber": 3,
        "students": [{"studentId": 1, "studentName": "张三", "attendanceStatus": "PRESENT",
                      "performanceLevel": "优", "answerCount": 2, "questionCount": 1,
                      "participationScore": 90}]}
    call("保存课堂评估", "POST", "/teacher/class-evaluation/save", teacher, eval_payload)
    # 回归：重复保存不能撞 uk_session_student（逻辑删除 + 唯一键问题）
    call("重复保存课堂评估", "POST", "/teacher/class-evaluation/save", teacher, eval_payload)

# ---------------- 通用上传 ----------------
upload("通用上传", "/common/upload", teacher, {"type": "e2e"}, {"file": "/tmp/e2e.png"})

# ---------------- AI ----------------
call("AI 聊天", "POST", "/ai/chat", student, {"message": "用一句话解释什么是二叉树", "history": []}, timeout=90)
if course_id:
    call("AI 班级学情", "GET", f"/ai/analysis/class/{course_id}", teacher, timeout=120)
    call("AI 学生学情", "GET", f"/ai/analysis/student/1?courseId={course_id}", teacher, timeout=120)
    call("AI 学习预警", "GET", f"/ai/analysis/warnings?courseId={course_id}", teacher, timeout=120)
    call("AI 教学建议", "POST", "/ai/analysis/teaching-suggestion", teacher,
         {"homeworkId": homework_id, "courseId": course_id}, timeout=120)
    call("AI 资源推荐", "GET", f"/ai/analysis/resource-recommend?studentId=1&courseId={course_id}", teacher, timeout=120)
    call("AI 知识图谱", "GET", f"/ai/analysis/knowledge-map/1?courseId={course_id}", teacher, timeout=120)

# ---------------- 管理员运维台（Phase 1 只读） ----------------
call("运维台概览", "GET", "/admin/overview", admin)
err_page = call("错误日志分页", "GET", "/admin/errors?pageNum=1&pageSize=5", admin)
err_rows = ((err_page or {}).get("data") or {}).get("list") or []
if err_rows:
    call("错误日志详情（含堆栈）", "GET", f"/admin/errors/{err_rows[0]['id']}", admin)
call_status("教师访问管理接口（期望 403）", "GET", "/admin/overview", teacher, 403)

before_page = call("错误日志分页（诊断前）", "GET", "/admin/errors?pageNum=1&pageSize=1", admin)
before_total = ((before_page or {}).get("data") or {}).get("total") or 0
call_status("诊断接口触发 500（期望 500）", "POST", "/admin/diagnostics/throw", admin, 500)
time.sleep(2)
after_page = call("错误日志分页（诊断后）", "GET", "/admin/errors?pageNum=1&pageSize=1", admin)
after_total = ((after_page or {}).get("data") or {}).get("total") or 0
RESULTS.append({"name": "诊断异常已落库", "status": 200, "code": 200,
                "ok": after_total > before_total, "msg": f"{before_total} -> {after_total}"})
diag_rows = ((after_page or {}).get("data") or {}).get("list") or []
if diag_rows:
    detail = call("诊断错误详情", "GET", f"/admin/errors/{diag_rows[0]['id']}", admin)
    stack = ((detail or {}).get("data") or {}).get("stackTrace") or ""
    RESULTS.append({"name": "堆栈不含敏感信息", "status": 200, "code": 200,
                    "ok": "IllegalStateException" in stack and "password" not in stack.lower(),
                    "msg": "stack checked"})

# ---------------- 管理员用户管理 ----------------
users_page = call("用户列表", "GET", "/admin/users?pageNum=1&pageSize=100", admin)
user_rows = ((users_page or {}).get("data") or {}).get("list") or []
probe = next((u for u in user_rows if u.get("username") == "e2e_probe"), None)
if probe is None:
    created = call("创建探针账号", "POST", "/admin/users", admin, {
        "username": "e2e_probe", "password": "probe123", "realName": "E2E 探针",
        "role": "TEACHER", "department": "测试"})
    probe_id = (created or {}).get("data")
else:
    probe_id = probe["id"]

if probe_id:
    call("重置探针密码", "PUT", f"/admin/users/{probe_id}/password", admin, {"newPassword": "probe123"})
    call("启用探针账号", "PUT", f"/admin/users/{probe_id}/status", admin, {"status": 1})
    probe_token = login("e2e_probe", "probe123")
    RESULTS.append({"name": "探针账号可登录", "status": 200, "code": 200 if probe_token else 500,
                    "ok": bool(probe_token), "msg": "login"})

    call("禁用探针账号", "PUT", f"/admin/users/{probe_id}/status", admin, {"status": 0})
    status, js, _ = http("POST", "/auth/login", body={"username": "e2e_probe", "password": "probe123"})
    RESULTS.append({"name": "禁用后无法登录", "status": status,
                    "code": js.get("code") if isinstance(js, dict) else None,
                    "ok": not (status == 200 and isinstance(js, dict) and js.get("code") == 200),
                    "msg": (js or {}).get("message", "")})

    call("重置探针新密码", "PUT", f"/admin/users/{probe_id}/password", admin, {"newPassword": "probe456"})
    call("重新启用探针", "PUT", f"/admin/users/{probe_id}/status", admin, {"status": 1})
    new_token = login("e2e_probe", "probe456")
    RESULTS.append({"name": "重置后的新密码可登录", "status": 200, "code": 200 if new_token else 500,
                    "ok": bool(new_token), "msg": "login"})
    call("结束禁用探针", "PUT", f"/admin/users/{probe_id}/status", admin, {"status": 0})

call_biz_error("公开注册 ADMIN 被拒", "POST", "/auth/register", None, {
    "username": "hacker" + str(int(time.time())), "password": "123456",
    "realName": "越权", "role": "ADMIN"})
call_status("教师访问用户接口（期望 403）", "GET", "/admin/users", teacher, 403)

# ---------------- 健康检查 ----------------
call("Actuator 健康", "GET", "/actuator/health", None)

# ---------------- 汇总 ----------------
fails = [r for r in RESULTS if not r["ok"]]
print("\n========== E2E 结果 ==========")
print(f"总计 {len(RESULTS)} 项，通过 {len(RESULTS) - len(fails)}，失败 {len(fails)}")
for r in fails:
    print(f"  FAIL {r['name']}: http={r['status']} code={r['code']} msg={r['msg']}")
with open("/tmp/e2e_report.json", "w", encoding="utf-8") as f:
    json.dump({"results": RESULTS, "homeworkId": homework_id, "courseId": course_id,
               "topicId": topic_id}, f, ensure_ascii=False, indent=2)
