package com.smartedu.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.smartedu.agent.mcp.McpSessionContext;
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
    private static final Set<String> P0_TOOLS = Set.of(
            "news_list_source_items", "news_fetch_article", "news_save_draft");

    private static final SecureRandom RANDOM = new SecureRandom();

    private final XiaozhiSessionMapper sessionMapper;

    public XiaozhiSessionService(XiaozhiSessionMapper sessionMapper) {
        this.sessionMapper = sessionMapper;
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
        return new CreateSessionResult(session.getId(), token);
    }

    public McpSessionContext resolve(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        XiaozhiSession session = sessionMapper.selectOne(new LambdaQueryWrapper<XiaozhiSession>()
                .eq(XiaozhiSession::getMcpTokenHash, sha256(token))
                .last("LIMIT 1"));
        if (session == null) {
            return null;
        }
        return new McpSessionContext(session.getId(), session.getActorId(), session.getMode(), P0_TOOLS);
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
