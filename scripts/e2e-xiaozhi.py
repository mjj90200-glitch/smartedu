#!/usr/bin/env python3
"""小智 P0 端到端：一条 IT之家链接 → 一条草稿。

前置：
  - 后端已启动（xiaozhi.runtime-url 指向 sidecar）
  - sidecar 已启动，且能访问 DSH + DeepSeek
用法：
  E2E_BASE_URL=http://127.0.0.1:18080/api python3 scripts/e2e-xiaozhi.py
"""
import json
import os
import sys
import time
import urllib.error
import urllib.request

BASE = os.environ.get("E2E_BASE_URL", "http://127.0.0.1:18080/api")
ARTICLE = "https://www.ithome.com/1/038/541.htm"


def http(method, path, token=None, body=None, timeout=60):
    data = None
    headers = {}
    if body is not None:
        data = json.dumps(body).encode()
        headers["Content-Type"] = "application/json"
    if token:
        headers["Authorization"] = "Bearer " + token
    req = urllib.request.Request(BASE + path, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=timeout) as resp:
            return resp.status, json.loads(resp.read() or b"{}")
    except urllib.error.HTTPError as e:
        return e.code, json.loads(e.read() or b"{}")


def main():
    _, login = http("POST", "/auth/login", body={"username": "admin", "password": "123456"})
    token = login["data"]["token"]

    _, created = http("POST", "/admin/xiaozhi/sessions", token, {"title": "E2E P0"})
    session_id = created["data"]["sessionId"]
    print(f"session={session_id}")

    source_url = f"{ARTICLE}?e2e={int(time.time())}"
    _, sent = http("POST", f"/admin/xiaozhi/sessions/{session_id}/messages", token,
                   {"text": f"抓取这条新闻并生成一条草稿：{source_url}"})
    assert sent.get("code") == 200, sent

    events = []
    for _ in range(36):
        time.sleep(5)
        _, payload = http("GET", f"/admin/xiaozhi/sessions/{session_id}/events?after=0", token)
        events = payload.get("data") or []
        types = [e["type"] for e in events]
        print(f"events={len(events)} last={types[-1] if types else '-'}")
        if "turn/end" in types:
            break

    assert any(e["type"] == "tool/call" and "news_save_draft" in (e["payloadJson"] or "")
               for e in events), "模型没有调用 news_save_draft"

    # 工具表回归：不允许出现 shell / 文件写入类工具
    header = next((e for e in events if e["type"] == "request/header"), None)
    assert header, "缺少 request/header 事件"
    tools = [t["name"] for t in json.loads(header["payloadJson"])["header"]["tools"]]
    forbidden = {"bash", "write", "edit", "read"}
    assert not (forbidden & set(tools)), f"出现了不该暴露的工具：{forbidden & set(tools)}"
    print(f"tools={tools}")

    _, drafts = http("GET", "/admin/xiaozhi/drafts", token)
    rows = [d for d in drafts.get("data") or [] if d["sourceUrl"].startswith(ARTICLE)]
    assert rows, f"没有找到草稿：{drafts}"
    draft = rows[0]
    print(f"draft={draft['id']} title={draft['title']}")

    status, detail = http("GET", f"/news/{draft['id']}")
    assert status == 200 and detail.get("code") != 200, "草稿不应出现在公开详情"
    print("public detail hidden: ok")

    http("DELETE", f"/news/{draft['id']}", token)
    http("POST", f"/admin/xiaozhi/sessions/{session_id}/cancel", token)
    print("PASS")


if __name__ == "__main__":
    try:
        main()
    except AssertionError as e:
        print(f"FAIL: {e}")
        sys.exit(1)
