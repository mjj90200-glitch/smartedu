package com.smartedu.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.smartedu.agent.mcp.McpSessionContext;
import com.smartedu.agent.runtime.XiaozhiRuntime;
import com.smartedu.entity.XiaozhiSession;
import com.smartedu.mapper.XiaozhiSessionMapper;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Set;

@Service
public class XiaozhiSessionService {

    /** P0 只允许这三个工具；发布/删除不在内 */
    private static final Set<String> BATCH_TOOLS = Set.of(
            "news_list_source_items", "news_fetch_article", "news_save_published_html");
    private static final Set<String> CHAT_TOOLS = Set.of(
            "news_fetch_article", "search_web", "news_save_pending_html", "news_save_preference");
    private static final Set<String> DEFAULT_TOOLS = Set.of(
            "news_list_source_items", "news_fetch_article", "news_save_draft");

    private static final SecureRandom RANDOM = new SecureRandom();

    private final XiaozhiSessionMapper sessionMapper;
    private final XiaozhiRuntime runtime;

    public XiaozhiSessionService(XiaozhiSessionMapper sessionMapper, XiaozhiRuntime runtime) {
        this.sessionMapper = sessionMapper;
        this.runtime = runtime;
    }

    public record CreateSessionCommand(String title, String mode, Long actorId, String instructions) {
    }

    public record CreateSessionResult(Long sessionId, String mcpToken) {
    }

    public CreateSessionResult createSession(CreateSessionCommand command) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        XiaozhiSession session = new XiaozhiSession();
        session.setTitle(command.title());
        session.setMode(command.mode() == null ? "manual" : command.mode());
        session.setActorId(command.actorId());
        session.setMcpTokenHash(sha256(token));
        session.setStatus("CREATED");
        session.setCreatedAt(LocalDateTime.now());
        sessionMapper.insert(session);
        try {
            String runtimeId = runtime.createSession(
                    new XiaozhiRuntime.SessionSpec(session.getTitle(), command.instructions(),
                            session.getMode(), token));
            session.setRuntimeSessionId(runtimeId);
            session.setStatus("RUNNING");
            session.setStartedAt(LocalDateTime.now());
            sessionMapper.updateById(session);
        } catch (RuntimeException e) {
            session.setStatus("FAILED");
            session.setErrorMessage(e.getMessage());
            sessionMapper.updateById(session);
            throw new com.smartedu.common.exception.BusinessException(500, "启动小智失败：" + e.getMessage());
        }
        return new CreateSessionResult(session.getId(), token);
    }

    public XiaozhiSession getById(Long id) {
        XiaozhiSession session = sessionMapper.selectById(id);
        if (session == null) {
            throw new com.smartedu.common.exception.BusinessException(404, "会话不存在");
        }
        return session;
    }

    public java.util.List<XiaozhiSession> listSessions() {
        return sessionMapper.selectList(new LambdaQueryWrapper<XiaozhiSession>()
                .orderByDesc(XiaozhiSession::getId).last("LIMIT 50"));
    }

    public void sendMessage(Long id, String text) {
        XiaozhiSession session = getById(id);
        if (session.getRuntimeSessionId() == null) {
            throw new com.smartedu.common.exception.BusinessException(400, "会话尚未启动");
        }
        runtime.sendMessage(session.getRuntimeSessionId(), text);
        session.setStatus("RUNNING");
        session.setStartedAt(LocalDateTime.now());
        sessionMapper.updateById(session);
    }

    public void cancel(Long id) {
        XiaozhiSession session = getById(id);
        try {
            if (session.getRuntimeSessionId() != null) {
                runtime.cancel(session.getRuntimeSessionId());
            }
        } catch (RuntimeException ignored) {
            // sidecar 可能已不在；仍然把会话标记为取消
        } finally {
            session.setStatus("CANCELLED");
            session.setEndedAt(LocalDateTime.now());
            sessionMapper.updateById(session);
        }
    }

    public void updateStatus(Long id, String status) {
        XiaozhiSession session = getById(id);
        session.setStatus(status);
        if ("IDLE".equals(status) || "FAILED".equals(status)) {
            session.setEndedAt(LocalDateTime.now());
        }
        sessionMapper.updateById(session);
    }

    public McpSessionContext resolve(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        XiaozhiSession session = sessionMapper.selectOne(new LambdaQueryWrapper<XiaozhiSession>()
                .eq(XiaozhiSession::getMcpTokenHash, sha256(token))
                .in(XiaozhiSession::getStatus, "CREATED", "RUNNING")
                .last("LIMIT 1"));
        if (session == null) {
            return null;
        }
        return new McpSessionContext(session.getId(), session.getActorId(), session.getMode(),
                toolsFor(session.getMode()));
    }

    private static Set<String> toolsFor(String mode) {
        if ("batch".equals(mode)) {
            return BATCH_TOOLS;
        }
        if ("chat".equals(mode)) {
            return CHAT_TOOLS;
        }
        return DEFAULT_TOOLS;
    }

    static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
