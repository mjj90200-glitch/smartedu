package com.smartedu.agent.news;

import com.smartedu.agent.http.SafeHttpClient;
import com.smartedu.common.exception.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

/**
 * 把新闻图片下载到本地 uploads/news，返回 /api/uploads/news/... 路径。
 */
@Component
public class MediaStorage {

    private static final int MAX_BYTES = 5 * 1024 * 1024;

    private final SafeHttpClient httpClient;
    private final String uploadDir;

    public MediaStorage(SafeHttpClient httpClient,
                        @Value("${file.upload-dir:uploads}") String uploadDir) {
        this.httpClient = httpClient;
        this.uploadDir = uploadDir;
    }

    public String downloadToLocal(String imageUrl) {
        if (imageUrl == null || imageUrl.isBlank()) {
            return null;
        }
        if (imageUrl.startsWith("/api/uploads/news/")) {
            return imageUrl;
        }
        byte[] bytes = httpClient.getBytesPublic(imageUrl);
        if (bytes.length > MAX_BYTES) {
            throw new BusinessException(400, "图片超过 5MB");
        }
        String ext = extension(imageUrl);
        String filename = UUID.randomUUID() + ext;
        try {
            Path dir = Paths.get(uploadDir, "news");
            Files.createDirectories(dir);
            Files.write(dir.resolve(filename), bytes);
        } catch (Exception e) {
            throw new BusinessException(500, "保存图片失败");
        }
        return "/api/uploads/news/" + filename;
    }

    private static String extension(String url) {
        String path = url.split("\\?")[0].toLowerCase();
        if (path.endsWith(".png")) {
            return ".png";
        }
        if (path.endsWith(".gif")) {
            return ".gif";
        }
        if (path.endsWith(".webp")) {
            return ".webp";
        }
        return ".jpg";
    }
}
