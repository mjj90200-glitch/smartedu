package com.smartedu.agent.news;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class IthomeFeedClientTest {

    @Test
    void parsesFeedItems() throws Exception {
        String xml = Files.readString(Path.of("src/test/resources/ithome-feed.xml"));

        List<IthomeFeedClient.SourceItem> items = IthomeFeedClient.parse(xml, 2);

        assertEquals(2, items.size());
        assertEquals("第一条新闻", items.get(0).title());
        assertEquals("https://www.ithome.com/0/001/001.htm", items.get(0).url());
    }
}
