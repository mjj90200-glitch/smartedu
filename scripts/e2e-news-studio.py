#!/usr/bin/env python3
"""新闻工作室 P1 端到端：对话 → 待确认 HTML → 发布 → 站内详情。"""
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
    url = f"{ARTICLE}?newsstudio={int(time.time())}"

    _, created = http("POST", "/admin/news/ai/chat", token,
                      {"text": f"抓取这条新闻，用 brief 模板生成 HTML，调用 news_save_pending_html 保存待确认：{url}"})
    session_id = created["data"]["sessionId"]
    print(f"session={session_id}")

    events = []
    for _ in range(40):
        time.sleep(5)
        _, payload = http("GET", f"/admin/xiaozhi/sessions/{session_id}/events?after=0", token)
        events = payload.get("data") or []
        types = [e["type"] for e in events]
        print(f"events={len(events)} last={types[-1] if types else '-'}")
        if "turn/end" in types:
            break

    assert any("news_save_pending_html" in (e["payloadJson"] or "")
               for e in events if e["type"] == "tool/call"), "没有调用待确认工具"

    _, listing = http("GET", "/admin/news/list?status=3&pageSize=50", token)
    rows = [r for r in listing["data"]["list"] if r.get("sourceUrl", "").startswith(ARTICLE)]
    assert rows, f"没有待确认新闻：{listing}"
    news = rows[0]
    print(f"pending={news['id']}")

    _, preview = http("GET", f"/admin/news/{news['id']}/preview", token)
    html = preview["data"]["html"]
    assert "<article" in html and "news-article" in html, "HTML 模板不正确"

    http("POST", f"/admin/news/{news['id']}/publish", token)
    status, detail = http("GET", f"/news/{news['id']}")
    assert status == 200 and detail["data"].get("contentHtml"), "发布后详情为空"

    http("DELETE", f"/admin/news/{news['id']}", token)
    print("PASS")


if __name__ == "__main__":
    try:
        main()
    except AssertionError as e:
        print(f"FAIL: {e}")
        sys.exit(1)
