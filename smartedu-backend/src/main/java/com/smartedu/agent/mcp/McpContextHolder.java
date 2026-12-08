package com.smartedu.agent.mcp;

public final class McpContextHolder {

    private static final ThreadLocal<McpSessionContext> CURRENT = new ThreadLocal<>();

    private McpContextHolder() {
    }

    public static void set(McpSessionContext context) {
        CURRENT.set(context);
    }

    public static McpSessionContext get() {
        return CURRENT.get();
    }

    public static void clear() {
        CURRENT.remove();
    }
}
