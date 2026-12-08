package com.smartedu.agent.news;

import com.smartedu.agent.http.SafeHttpClient;
import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * IT之家文章列表。RSS 只作为数据管道，不对外暴露 RSS 概念。
 */
@Component
public class IthomeFeedClient {

    private static final String FEED_URL = "https://www.ithome.com/rss/";

    private final SafeHttpClient httpClient;

    public IthomeFeedClient(SafeHttpClient httpClient) {
        this.httpClient = httpClient;
    }

    public record SourceItem(String title, String url, String publishedAt) {
    }

    public List<SourceItem> list(int limit) {
        String xml = httpClient.get(FEED_URL);
        return parse(xml, limit);
    }

    static List<SourceItem> parse(String xml, int limit) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setXIncludeAware(false);
            factory.setNamespaceAware(false);
            Document doc = factory.newDocumentBuilder()
                    .parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
            NodeList items = doc.getElementsByTagName("item");
            List<SourceItem> result = new ArrayList<>();
            for (int i = 0; i < items.getLength() && result.size() < limit; i++) {
                Node node = items.item(i);
                if (!(node instanceof Element element)) {
                    continue;
                }
                String title = tag(element, "title");
                String link = tag(element, "link");
                String pubDate = tag(element, "pubDate");
                if (!title.isBlank() && !link.isBlank()) {
                    result.add(new SourceItem(title, link, pubDate));
                }
            }
            return result;
        } catch (Exception e) {
            throw new IllegalStateException("解析 IT之家 feed 失败", e);
        }
    }

    private static String tag(Element element, String name) {
        NodeList nodes = element.getElementsByTagName(name);
        if (nodes.getLength() == 0) {
            return "";
        }
        Node node = nodes.item(0);
        return node.getTextContent() == null ? "" : node.getTextContent().trim();
    }
}
