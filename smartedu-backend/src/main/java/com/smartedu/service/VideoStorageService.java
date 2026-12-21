package com.smartedu.service;

import com.smartedu.common.exception.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * 站内视频/封面存储。第一版本机磁盘，后续可替换为对象存储。
 */
@Service
public class VideoStorageService {

    private static final Set<String> COVER_EXTENSIONS = Set.of(".jpg", ".jpeg", ".png", ".webp");

    private final Path uploadRoot;
    private final long maxVideoBytes;

    public VideoStorageService(@Value("${file.upload-dir:uploads}") String uploadDir,
                               @Value("${video.max-size-mb:500}") long maxVideoMb) {
        this.uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
        this.maxVideoBytes = maxVideoMb * 1024 * 1024;
    }

    public String storeVideo(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(400, "请选择视频文件");
        }
        if (file.getSize() > maxVideoBytes) {
            throw new BusinessException(400, "视频超过 " + (maxVideoBytes / 1024 / 1024) + "MB 限制");
        }
        String extension = extension(file.getOriginalFilename());
        if (!".mp4".equals(extension)) {
            throw new BusinessException(400, "第一版只支持 MP4（H.264 + AAC）");
        }
        String contentType = file.getContentType();
        if (contentType != null && !contentType.startsWith("video/") && !contentType.equals("application/octet-stream")) {
            throw new BusinessException(400, "文件不是视频格式");
        }
        return save(file, "videos", "video_" + UUID.randomUUID() + extension);
    }

    public String storeCover(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(400, "封面不能为空");
        }
        if (file.getSize() > 10L * 1024 * 1024) {
            throw new BusinessException(400, "封面不能超过 10MB");
        }
        String extension = extension(file.getOriginalFilename());
        if (!COVER_EXTENSIONS.contains(extension)) {
            throw new BusinessException(400, "封面只支持 JPG/PNG/WEBP");
        }
        String contentType = file.getContentType();
        if (contentType != null && !contentType.startsWith("image/")) {
            throw new BusinessException(400, "封面不是图片");
        }
        return save(file, "videos/covers", "cover_" + UUID.randomUUID() + extension);
    }

    public void delete(String url) {
        if (url == null || !url.startsWith("/uploads/videos/")) {
            return;
        }
        try {
            Path target = uploadRoot.resolve(url.substring("/uploads/".length())).normalize();
            if (target.startsWith(uploadRoot.resolve("videos").normalize())) {
                Files.deleteIfExists(target);
            }
        } catch (IOException ignored) {
            // 文件清理失败不影响逻辑删除
        }
    }

    private String save(MultipartFile file, String subdir, String filename) {
        try {
            Path dir = uploadRoot.resolve(subdir).normalize();
            if (!dir.startsWith(uploadRoot)) {
                throw new BusinessException(400, "非法存储路径");
            }
            Files.createDirectories(dir);
            Path target = dir.resolve(filename);
            file.transferTo(target);
            return "/uploads/" + subdir + "/" + filename;
        } catch (IOException e) {
            throw new BusinessException(500, "保存文件失败：" + e.getMessage());
        }
    }

    private static String extension(String filename) {
        if (filename == null || filename.isBlank()) {
            return "";
        }
        int dot = filename.lastIndexOf('.');
        return dot < 0 ? "" : filename.substring(dot).toLowerCase(Locale.ROOT);
    }
}
