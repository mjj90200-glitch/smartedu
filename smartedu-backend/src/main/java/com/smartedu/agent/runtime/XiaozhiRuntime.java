package com.smartedu.agent.runtime;

import java.util.List;

/**
 * 小智运行时边界。第一版是 DSH sidecar，未来自研 SDK 实现同一契约。
 */
public interface XiaozhiRuntime {

    record SessionSpec(String title, String instructions, String mode, String mcpToken) {
    }

    String createSession(SessionSpec spec);

    void sendMessage(String runtimeSessionId, String text);

    List<RuntimeEvent> events(String runtimeSessionId, long afterSeq);

    void cancel(String runtimeSessionId);
}
