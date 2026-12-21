package com.smartedu.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.smartedu.common.exception.BusinessException;
import com.smartedu.common.result.Result;
import com.smartedu.entity.Course;
import com.smartedu.entity.User;
import com.smartedu.entity.VideoPost;
import com.smartedu.entity.VideoProgress;
import com.smartedu.mapper.CourseMapper;
import com.smartedu.mapper.UserMapper;
import com.smartedu.mapper.VideoPostMapper;
import com.smartedu.mapper.VideoProgressMapper;
import com.smartedu.security.JwtAuthenticationToken;
import com.smartedu.service.VideoStorageService;
import com.smartedu.vo.VideoPostVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/video")
@Tag(name = "课程视频学习", description = "课程视频上传、播放、学习进度")
public class VideoLearningController {

    private final VideoPostMapper videoPostMapper;
    private final VideoProgressMapper progressMapper;
    private final CourseMapper courseMapper;
    private final VideoStorageService storageService;
    private final UserMapper userMapper;

    public VideoLearningController(VideoPostMapper videoPostMapper, VideoProgressMapper progressMapper,
                                   CourseMapper courseMapper, VideoStorageService storageService,
                                   UserMapper userMapper) {
        this.videoPostMapper = videoPostMapper;
        this.progressMapper = progressMapper;
        this.courseMapper = courseMapper;
        this.storageService = storageService;
        this.userMapper = userMapper;
    }

    @PostMapping("/course/upload")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    @Operation(summary = "上传课程视频（站内存储）")
    public Result<Map<String, Object>> uploadCourseVideo(
            @RequestParam Long courseId,
            @RequestParam String title,
            @RequestParam(required = false) String description,
            @RequestParam(required = false, defaultValue = "0") Integer sortOrder,
            @RequestParam(required = false) Integer durationSeconds,
            @RequestParam("video") MultipartFile video,
            @RequestParam("cover") MultipartFile cover) {
        Long userId = currentUserId();
        if (userId == null) {
            throw new BusinessException(401, "请先登录");
        }
        Course course = courseMapper.selectById(courseId);
        if (course == null) {
            throw new BusinessException(404, "课程不存在");
        }
        if (!"ADMIN".equals(currentRole()) && !userId.equals(course.getTeacherId())) {
            throw new BusinessException(403, "只能给自己负责的课程上传视频");
        }
        if (title == null || title.isBlank() || title.length() > 200) {
            throw new BusinessException(400, "视频标题 1-200 字");
        }
        String videoUrl = storageService.storeVideo(video);
        String coverUrl = storageService.storeCover(cover);

        VideoPost post = new VideoPost();
        post.setUserId(userId);
        post.setCourseId(courseId);
        post.setTitle(title.trim());
        post.setDescription(description);
        post.setCoverUrl(coverUrl);
        post.setVideoUrl(videoUrl);
        post.setDurationSeconds(durationSeconds);
        post.setStatus(VideoPost.STATUS_APPROVED);
        post.setViewCount(0);
        post.setCollectionCount(0);
        post.setSortOrder(sortOrder == null ? 0 : sortOrder);
        post.setCreatedAt(LocalDateTime.now());
        post.setUpdatedAt(LocalDateTime.now());
        videoPostMapper.insert(post);
        return Result.success(Map.of("id", post.getId(), "videoUrl", videoUrl, "coverUrl", coverUrl));
    }

    @GetMapping("/course/{courseId}")
    @Operation(summary = "课程视频列表（含当前用户进度）")
    public Result<List<VideoPostVO>> listCourseVideos(@PathVariable Long courseId) {
        Course course = courseMapper.selectById(courseId);
        if (course == null) {
            throw new BusinessException(404, "课程不存在");
        }
        Long userId = currentUserId();
        List<VideoPost> videos = videoPostMapper.selectList(new LambdaQueryWrapper<VideoPost>()
                .eq(VideoPost::getCourseId, courseId)
                .eq(VideoPost::getStatus, VideoPost.STATUS_APPROVED)
                .orderByAsc(VideoPost::getSortOrder)
                .orderByAsc(VideoPost::getId));
        List<VideoPostVO> result = new ArrayList<>();
        for (VideoPost video : videos) {
            result.add(toVO(video, course, userId));
        }
        return Result.success(result);
    }

    @PostMapping("/progress")
    @Operation(summary = "保存学习进度")
    public Result<Map<String, Object>> saveProgress(@RequestBody Map<String, Object> body) {
        Long userId = currentUserId();
        if (userId == null) {
            throw new BusinessException(401, "请先登录");
        }
        Long videoId = body.get("videoId") instanceof Number number ? number.longValue() : null;
        if (videoId == null || videoPostMapper.selectById(videoId) == null) {
            throw new BusinessException(404, "视频不存在");
        }
        int position = body.get("positionSeconds") instanceof Number number ? Math.max(0, number.intValue()) : 0;
        int duration = body.get("durationSeconds") instanceof Number number ? Math.max(0, number.intValue()) : 0;
        boolean completed = Boolean.TRUE.equals(body.get("completed"))
                || (duration > 0 && position >= duration * 0.95);
        VideoProgress progress = progressMapper.selectOne(new LambdaQueryWrapper<VideoProgress>()
                .eq(VideoProgress::getUserId, userId).eq(VideoProgress::getVideoId, videoId).last("LIMIT 1"));
        if (progress == null) {
            progress = new VideoProgress();
            progress.setUserId(userId);
            progress.setVideoId(videoId);
        }
        progress.setPositionSeconds(position);
        progress.setDurationSeconds(duration);
        progress.setCompleted(completed ? 1 : 0);
        progress.setUpdatedAt(LocalDateTime.now());
        if (progress.getId() == null) {
            progressMapper.insert(progress);
        } else {
            progressMapper.updateById(progress);
        }
        return Result.success(Map.of("positionSeconds", position, "completed", completed));
    }

    @GetMapping("/continue")
    @Operation(summary = "继续学习")
    public Result<VideoPostVO> continueLearning() {
        Long userId = currentUserId();
        if (userId == null) {
            throw new BusinessException(401, "请先登录");
        }
        VideoProgress progress = progressMapper.selectOne(new LambdaQueryWrapper<VideoProgress>()
                .eq(VideoProgress::getUserId, userId).orderByDesc(VideoProgress::getUpdatedAt).last("LIMIT 1"));
        if (progress == null) {
            return Result.<VideoPostVO>success((VideoPostVO) null);
        }
        VideoPost video = videoPostMapper.selectById(progress.getVideoId());
        if (video == null || video.getDeleted() != null && video.getDeleted() == 1) {
            return Result.<VideoPostVO>success((VideoPostVO) null);
        }
        Course course = courseMapper.selectById(video.getCourseId());
        return Result.success(toVO(video, course, userId));
    }

    @GetMapping("/course/{courseId}/stats")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    @Operation(summary = "课程视频观看/完成统计")
    public Result<List<Map<String, Object>>> courseStats(@PathVariable Long courseId) {
        Long userId = currentUserId();
        Course course = courseMapper.selectById(courseId);
        if (course == null) {
            throw new BusinessException(404, "课程不存在");
        }
        if (!"ADMIN".equals(currentRole()) && !userId.equals(course.getTeacherId())) {
            throw new BusinessException(403, "只能查看自己课程的数据");
        }
        java.util.Set<Long> studentIds = userMapper.selectList(new LambdaQueryWrapper<User>()
                        .eq(User::getRole, "STUDENT"))
                .stream().map(User::getId).collect(java.util.stream.Collectors.toSet());
        List<VideoPost> videos = videoPostMapper.selectList(new LambdaQueryWrapper<VideoPost>()
                .eq(VideoPost::getCourseId, courseId)
                .eq(VideoPost::getStatus, VideoPost.STATUS_APPROVED)
                .orderByAsc(VideoPost::getSortOrder).orderByAsc(VideoPost::getId));
        List<Map<String, Object>> result = new ArrayList<>();
        for (VideoPost video : videos) {
            List<VideoProgress> progress = progressMapper.selectList(new LambdaQueryWrapper<VideoProgress>()
                    .eq(VideoProgress::getVideoId, video.getId()));
            long viewers = progress.stream().map(VideoProgress::getUserId).filter(studentIds::contains).distinct().count();
            long completed = progress.stream().filter(p -> Integer.valueOf(1).equals(p.getCompleted()))
                    .map(VideoProgress::getUserId).filter(studentIds::contains).distinct().count();
            Map<String, Object> row = new java.util.LinkedHashMap<>();
            row.put("videoId", video.getId());
            row.put("title", video.getTitle());
            row.put("viewers", viewers);
            row.put("completed", completed);
            result.add(row);
        }
        return Result.success(result);
    }

    @DeleteMapping("/course-video/{id}")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    @Operation(summary = "删除课程视频")
    public Result<Void> deleteCourseVideo(@PathVariable Long id) {
        VideoPost video = videoPostMapper.selectById(id);
        if (video == null) {
            throw new BusinessException(404, "视频不存在");
        }
        Long userId = currentUserId();
        Course course = video.getCourseId() == null ? null : courseMapper.selectById(video.getCourseId());
        if (!"ADMIN".equals(currentRole()) && (course == null || !userId.equals(course.getTeacherId()))) {
            throw new BusinessException(403, "无权删除该视频");
        }
        videoPostMapper.updateDeleted(id);
        storageService.delete(video.getVideoUrl());
        storageService.delete(video.getCoverUrl());
        return Result.success();
    }

    private VideoPostVO toVO(VideoPost video, Course course, Long userId) {
        VideoPostVO vo = new VideoPostVO();
        vo.setId(video.getId());
        vo.setTitle(video.getTitle());
        vo.setDescription(video.getDescription());
        vo.setVideoUrl(video.getVideoUrl());
        vo.setCoverUrl(video.getCoverUrl());
        vo.setCourseId(video.getCourseId());
        vo.setCourseName(course == null ? null : course.getCourseName());
        vo.setDurationSeconds(video.getDurationSeconds());
        vo.setStatus(video.getStatus());
        vo.setViewCount(video.getViewCount());
        vo.setUserId(video.getUserId());
        if (video.getCreatedAt() != null) {
            vo.setCreatedAt(video.getCreatedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
        }
        if (userId != null) {
            VideoProgress progress = progressMapper.selectOne(new LambdaQueryWrapper<VideoProgress>()
                    .eq(VideoProgress::getUserId, userId).eq(VideoProgress::getVideoId, video.getId()).last("LIMIT 1"));
            if (progress != null) {
                vo.setPositionSeconds(progress.getPositionSeconds());
                vo.setCompleted(Integer.valueOf(1).equals(progress.getCompleted()));
            }
        }
        return vo;
    }

    private Long currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken token) {
            return token.getUserId();
        }
        return null;
    }

    private String currentRole() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth == null ? "" : auth.getAuthorities().stream().findFirst()
                .map(Object::toString).orElse("").replace("ROLE_", "");
    }
}
