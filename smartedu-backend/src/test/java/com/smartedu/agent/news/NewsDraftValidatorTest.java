package com.smartedu.agent.news;

import com.smartedu.common.exception.BusinessException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class NewsDraftValidatorTest {

    private final NewsDraftValidator validator = new NewsDraftValidator();

    @Test
    void acceptsValidDraft() {
        assertDoesNotThrow(() -> validator.validate(valid()));
    }

    @Test
    void rejectsMissingSource() {
        NewsDraftPayload p = new NewsDraftPayload("https://www.ithome.com/1.htm", "这是一个足够长的测试标题", "这是一段足够长的测试摘要内容，用于验证新闻草稿的摘要长度校验能够正常通过，至少需要四十个字符。", valid().blocks(), List.of(), List.of(), 0.8);
        assertThrows(BusinessException.class, () -> validator.validate(p));
    }

    @Test
    void rejectsSingleBlock() {
        NewsDraftPayload p = new NewsDraftPayload("https://www.ithome.com/1.htm", "这是一个足够长的测试标题", "这是一段足够长的测试摘要内容，用于验证新闻草稿的摘要长度校验能够正常通过，至少需要四十个字符。", List.of(valid().blocks().get(0)), List.of(), valid().sources(), 0.8);
        assertThrows(BusinessException.class, () -> validator.validate(p));
    }

    @Test
    void rejectsHtmlInBlock() {
        NewsDraftPayload.Block block = new NewsDraftPayload.Block("paragraph", "<script>alert(1)</script>", null, null, null);
        NewsDraftPayload p = new NewsDraftPayload("https://www.ithome.com/1.htm", "这是一个足够长的测试标题", "这是一段足够长的测试摘要内容，用于验证新闻草稿的摘要长度校验能够正常通过，至少需要四十个字符。", List.of(block, valid().blocks().get(1)), List.of(), valid().sources(), 0.8);
        assertThrows(BusinessException.class, () -> validator.validate(p));
    }

    static NewsDraftPayload valid() {
        return new NewsDraftPayload(
                "https://www.ithome.com/1.htm",
                "这是一个足够长的测试标题",
                "这是一段足够长的测试摘要内容，用于验证新闻草稿的摘要长度校验能够正常通过，至少需要四十个字符。",
                List.of(new NewsDraftPayload.Block("paragraph", "第一段正文", null, null, null),
                        new NewsDraftPayload.Block("paragraph", "第二段正文", null, null, null)),
                List.of("AI"), List.of(new NewsDraftPayload.Source("原文", "https://www.ithome.com/1.htm")), 0.8);
    }

    @Test
    void rejectsHtmlInTitle() {
        NewsDraftPayload p = new NewsDraftPayload("https://www.ithome.com/1.htm", "<b>这是一个足够长的测试标题</b>", valid().summary(), valid().blocks(), List.of(), valid().sources(), 0.8);
        assertThrows(BusinessException.class, () -> validator.validate(p));
    }

    @Test
    void rejectsUnknownBlockType() {
        NewsDraftPayload.Block block = new NewsDraftPayload.Block("script", "x", null, null, null);
        NewsDraftPayload p = new NewsDraftPayload("https://www.ithome.com/1.htm", valid().title(), valid().summary(), List.of(block, valid().blocks().get(1)), List.of(), valid().sources(), 0.8);
        assertThrows(BusinessException.class, () -> validator.validate(p));
    }

    @Test
    void rejectsJavascriptSourceUrl() {
        NewsDraftPayload p = new NewsDraftPayload("javascript:alert(1)", valid().title(), valid().summary(), valid().blocks(), List.of(),
                List.of(new NewsDraftPayload.Source("x", "javascript:alert(1)")), 0.8);
        assertThrows(BusinessException.class, () -> validator.validate(p));
    }
}
