-- ============================================================
-- SmartEdu-Platform 数据库 baseline
-- 由线上库结构导出（2026-12-04），共 19 张表 + 演示账号
--
-- 用法：mysql -u root -p < database/schema.sql
-- 脚本可重复执行：表已存在时跳过（IF NOT EXISTS）
-- ============================================================

CREATE DATABASE IF NOT EXISTS `smartedu_platform`
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE `smartedu_platform`;

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

CREATE TABLE IF NOT EXISTS `class_evaluation_records` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `session_id` bigint NOT NULL,
  `student_id` bigint DEFAULT NULL,
  `student_no` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `student_name` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `class_name` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `performance_level` varchar(20) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `attendance_status` varchar(20) COLLATE utf8mb4_unicode_ci DEFAULT 'UNMARKED',
  `answer_count` int DEFAULT '0',
  `question_count` int DEFAULT '0',
  `participation_score` int DEFAULT '0',
  `teacher_comment` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `absent_reason` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_session_student` (`session_id`,`student_id`),
  KEY `idx_session_id` (`session_id`),
  KEY `idx_student_id` (`student_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='课堂评估学生记录表';
CREATE TABLE IF NOT EXISTS `class_evaluation_sessions` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `teacher_id` bigint NOT NULL,
  `course_id` bigint NOT NULL,
  `week_number` int DEFAULT NULL,
  `session_date` date NOT NULL,
  `session_title` varchar(200) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `teaching_topic` varchar(200) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `source_file_name` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `start_time` time DEFAULT NULL,
  `end_time` time DEFAULT NULL,
  `total_students` int DEFAULT '0',
  `present_count` int DEFAULT '0',
  `absent_count` int DEFAULT '0',
  `leave_count` int DEFAULT '0',
  `late_count` int DEFAULT '0',
  `answer_count` int DEFAULT '0',
  `question_count` int DEFAULT '0',
  `interaction_count` int DEFAULT '0',
  `high_interaction_count` int DEFAULT '0',
  `average_participation_score` decimal(5,2) DEFAULT '0.00',
  `analysis_summary` text COLLATE utf8mb4_unicode_ci,
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_teacher_course_date` (`teacher_id`,`course_id`,`session_date`),
  KEY `idx_course_id` (`course_id`),
  KEY `idx_session_date` (`session_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='课堂评估场次表';
CREATE TABLE IF NOT EXISTS `courses` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '课程 ID',
  `course_name` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '课程名称',
  `course_code` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '课程代码',
  `description` text COLLATE utf8mb4_unicode_ci COMMENT '课程描述',
  `credit` decimal(3,1) DEFAULT '0.0' COMMENT '学分',
  `teacher_id` bigint NOT NULL COMMENT '授课教师 ID',
  `semester` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '学期',
  `grade` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '适用年级',
  `major` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '适用专业',
  `status` tinyint DEFAULT '1' COMMENT '状态：0-停用，1-启用',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint DEFAULT '0' COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_course_code` (`course_code`),
  KEY `idx_grade` (`grade`),
  KEY `idx_semester` (`semester`),
  KEY `idx_teacher_id` (`teacher_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='课程表';
CREATE TABLE IF NOT EXISTS `error_logs` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '错题记录 ID',
  `user_id` bigint NOT NULL COMMENT '学生 ID',
  `question_id` bigint NOT NULL COMMENT '题目 ID',
  `course_id` bigint DEFAULT NULL COMMENT '所属课程 ID',
  `knowledge_point_ids` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '涉及知识点 ID 列表',
  `user_answer` text COLLATE utf8mb4_unicode_ci COMMENT '学生答案',
  `correct_answer` text COLLATE utf8mb4_unicode_ci COMMENT '正确答案',
  `error_type` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '错误类型',
  `error_reason` text COLLATE utf8mb4_unicode_ci COMMENT '错误原因分析',
  `score_obtained` decimal(5,2) DEFAULT '0.00' COMMENT '得分',
  `score_total` decimal(5,2) DEFAULT '0.00' COMMENT '总分',
  `source_type` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '来源类型',
  `source_id` bigint DEFAULT NULL COMMENT '来源 ID',
  `review_status` tinyint DEFAULT '0' COMMENT '复习状态',
  `review_count` int DEFAULT '0' COMMENT '复习次数',
  `last_review_time` datetime DEFAULT NULL COMMENT '最后复习时间',
  `next_review_time` datetime DEFAULT NULL COMMENT '下次复习时间',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_course_id` (`course_id`),
  KEY `idx_next_review` (`next_review_time`),
  KEY `idx_question_id` (`question_id`),
  KEY `idx_review_status` (`review_status`),
  KEY `idx_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='错题记录表';
CREATE TABLE IF NOT EXISTS `home_recommend_video` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键 ID',
  `video_post_id` bigint NOT NULL COMMENT '关联的视频 ID',
  `position_type` tinyint NOT NULL DEFAULT '1' COMMENT '位置类型',
  `sort_order` int NOT NULL DEFAULT '0' COMMENT '排序值',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_video_position` (`video_post_id`,`position_type`),
  KEY `idx_position_sort` (`position_type`,`sort_order`),
  KEY `idx_video_id` (`video_post_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='首页推荐视频配置表';
CREATE TABLE IF NOT EXISTS `homework` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '作业 ID',
  `title` varchar(200) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '作业标题',
  `description` text COLLATE utf8mb4_unicode_ci COMMENT '作业描述',
  `course_id` bigint DEFAULT NULL COMMENT '课程 ID',
  `teacher_id` bigint DEFAULT NULL COMMENT '布置教师 ID',
  `question_ids` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '题目 ID 列表',
  `attachment_url` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '作业文档路径',
  `attachment_name` varchar(200) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '作业文档名称',
  `content` text COLLATE utf8mb4_unicode_ci COMMENT '作业内容',
  `total_score` decimal(10,2) DEFAULT '100.00' COMMENT '总分',
  `pass_score` decimal(10,2) DEFAULT '60.00' COMMENT '及格分',
  `start_time` datetime DEFAULT NULL COMMENT '开始时间',
  `end_time` datetime DEFAULT NULL COMMENT '截止时间',
  `submit_limit` int DEFAULT '0' COMMENT '提交次数限制',
  `time_limit_minutes` int DEFAULT NULL COMMENT '答题时长限制',
  `auto_grade` tinyint DEFAULT '1' COMMENT '是否自动批改',
  `status` tinyint DEFAULT '0' COMMENT '状态',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint DEFAULT '0' COMMENT '逻辑删除',
  `ai_analysis_content` text COLLATE utf8mb4_unicode_ci COMMENT 'AI 解析内容',
  `ai_analysis_status` tinyint DEFAULT '0' COMMENT 'AI 解析状态',
  `teacher_edited_analysis` text COLLATE utf8mb4_unicode_ci COMMENT '老师修改后的最终解析',
  PRIMARY KEY (`id`),
  KEY `idx_ai_analysis_status` (`ai_analysis_status`),
  KEY `idx_course_id` (`course_id`),
  KEY `idx_created_at` (`created_at`),
  KEY `idx_status` (`status`),
  KEY `idx_teacher_id` (`teacher_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='作业表';
CREATE TABLE IF NOT EXISTS `homework_submissions` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '提交 ID',
  `homework_id` bigint NOT NULL COMMENT '作业 ID',
  `user_id` bigint NOT NULL COMMENT '学生 ID',
  `student_name` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `submission_content` text COLLATE utf8mb4_unicode_ci,
  `submission_type` tinyint DEFAULT '1' COMMENT '提交类型',
  `answers` json DEFAULT NULL COMMENT '答案内容',
  `attachment_url` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '提交附件 URL',
  `attachment_name` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '提交附件名称',
  `score` decimal(5,2) DEFAULT NULL COMMENT '得分',
  `comment` text COLLATE utf8mb4_unicode_ci COMMENT '教师评语',
  `grade_status` tinyint DEFAULT '0' COMMENT '批改状态',
  `submit_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '提交时间',
  `grade_time` datetime DEFAULT NULL COMMENT '批改时间',
  `grade_user_id` bigint DEFAULT NULL COMMENT '批改人 ID',
  `is_late` tinyint DEFAULT '0' COMMENT '是否迟交',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `ai_score` decimal(5,2) DEFAULT NULL COMMENT 'AI 评分',
  `ai_feedback` text COLLATE utf8mb4_unicode_ci COMMENT 'AI 评语',
  `knowledge_point_mastery` json DEFAULT NULL COMMENT '知识点掌握度',
  `error_analysis` json DEFAULT NULL COMMENT '错误分析',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_homework_user` (`homework_id`,`user_id`),
  KEY `idx_status` (`grade_status`),
  KEY `idx_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='作业提交表';
CREATE TABLE IF NOT EXISTS `knowledge_points` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '知识点 ID',
  `course_id` bigint NOT NULL COMMENT '所属课程 ID',
  `parent_id` bigint DEFAULT NULL COMMENT '父知识点 ID',
  `name` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '知识点名称',
  `code` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '知识点编码',
  `description` text COLLATE utf8mb4_unicode_ci COMMENT '知识点描述',
  `difficulty_level` tinyint DEFAULT '1' COMMENT '难度等级',
  `importance_level` tinyint DEFAULT '1' COMMENT '重要程度',
  `prerequisite_ids` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '前置知识点 ID 列表',
  `learning_objectives` text COLLATE utf8mb4_unicode_ci COMMENT '学习目标',
  `estimated_hours` decimal(5,2) DEFAULT '0.00' COMMENT '预计学习时长',
  `order_num` int DEFAULT '0' COMMENT '排序号',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint DEFAULT '0' COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_code` (`code`),
  KEY `idx_course_id` (`course_id`),
  KEY `idx_parent_id` (`parent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='知识点表';
CREATE TABLE IF NOT EXISTS `learning_plans` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '学习计划 ID',
  `user_id` bigint NOT NULL COMMENT '学生 ID',
  `course_id` bigint DEFAULT NULL COMMENT '课程 ID',
  `title` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '计划标题',
  `description` text COLLATE utf8mb4_unicode_ci COMMENT '计划描述',
  `goal_type` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '目标类型',
  `target_score` decimal(5,2) DEFAULT NULL COMMENT '目标分数',
  `start_date` date NOT NULL COMMENT '开始日期',
  `end_date` date NOT NULL COMMENT '结束日期',
  `daily_study_hours` decimal(3,2) DEFAULT '2.00' COMMENT '每日学习时长',
  `knowledge_point_ids` varchar(1000) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '目标知识点 ID 列表',
  `plan_items` json DEFAULT NULL COMMENT '详细计划项',
  `progress` decimal(5,2) DEFAULT '0.00' COMMENT '完成进度',
  `status` tinyint DEFAULT '1' COMMENT '状态',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_course_id` (`course_id`),
  KEY `idx_status` (`status`),
  KEY `idx_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='学习计划表';
CREATE TABLE IF NOT EXISTS `news` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '新闻 ID',
  `title` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '新闻标题',
  `summary` varchar(1000) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '摘要',
  `content` text COLLATE utf8mb4_unicode_ci COMMENT '详细内容',
  `image_url` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '封面图片 URL',
  `source_url` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '原文链接',
  `source_name` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '来源名称',
  `news_type` tinyint DEFAULT '2' COMMENT '新闻类型',
  `is_top` tinyint DEFAULT '0' COMMENT '是否置顶',
  `is_manual` tinyint DEFAULT '0' COMMENT '是否手动添加',
  `order_index` int DEFAULT '0' COMMENT '排序序号',
  `publish_time` datetime DEFAULT NULL COMMENT '发布时间',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `status` tinyint DEFAULT '1' COMMENT '1=已发布 0=草稿 2=已下架',
  `ai_generated` tinyint DEFAULT '0' COMMENT '是否 AI 生成',
  `sources` text COMMENT '来源列表 JSON',
  `confidence` decimal(3,2) DEFAULT NULL COMMENT 'AI 置信度',
  `content_blocks` mediumtext COMMENT '结构化内容 JSON',
  `agent_run_id` bigint DEFAULT NULL COMMENT '关联小智会话',
  `content_html` mediumtext COMMENT '清洗后的新闻 HTML',
  `template` varchar(20) DEFAULT NULL COMMENT 'feature/brief/visual',
  `is_recommended` tinyint DEFAULT '0' COMMENT '是否推荐',
  `recommend_order` int DEFAULT '0' COMMENT '推荐排序',
  `fail_reason` varchar(500) DEFAULT NULL COMMENT '失败原因',
  PRIMARY KEY (`id`),
  KEY `idx_create_time` (`create_time`),
  KEY `idx_type_time` (`news_type`,`is_top`,`publish_time`),
  UNIQUE KEY `uk_news_source_url` (`source_url`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='新闻表';
CREATE TABLE IF NOT EXISTS `question_like` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `target_type` tinyint NOT NULL,
  `target_id` bigint NOT NULL,
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_target` (`user_id`,`target_type`,`target_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE IF NOT EXISTS `question_reply` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '回复 ID',
  `topic_id` bigint NOT NULL COMMENT '主帖 ID',
  `user_id` bigint NOT NULL COMMENT '回复人 ID',
  `parent_reply_id` bigint DEFAULT NULL COMMENT '父回复 ID',
  `content` text COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '回复内容',
  `user_role` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '回复人角色',
  `user_name` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '回复人姓名',
  `user_avatar` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '回复人头像',
  `like_count` int DEFAULT '0' COMMENT '点赞数量',
  `is_accepted` tinyint DEFAULT '0' COMMENT '是否被采纳',
  `status` tinyint DEFAULT '1' COMMENT '状态',
  `attachment_url` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '附件 URL',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint DEFAULT '0' COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  KEY `idx_created_at` (`created_at`),
  KEY `idx_parent_reply_id` (`parent_reply_id`),
  KEY `idx_topic_id` (`topic_id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_user_role` (`user_role`),
  CONSTRAINT `fk_reply_topic` FOREIGN KEY (`topic_id`) REFERENCES `question_topic` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='答疑大厅 - 回帖表';
CREATE TABLE IF NOT EXISTS `question_topic` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '帖子 ID',
  `user_id` bigint NOT NULL COMMENT '发帖人 ID',
  `title` varchar(200) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '帖子标题',
  `content` text COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '帖子内容',
  `category` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT 'QUESTION' COMMENT '帖子分类',
  `view_count` int DEFAULT '0' COMMENT '浏览次数',
  `reply_count` int DEFAULT '0' COMMENT '回复数量',
  `like_count` int DEFAULT '0' COMMENT '点赞数量',
  `status` tinyint DEFAULT '1' COMMENT '状态',
  `is_solved` tinyint DEFAULT '0' COMMENT '是否已解决',
  `accepted_reply_id` bigint DEFAULT NULL COMMENT '采纳的答案 ID',
  `attachment_url` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '附件 URL',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint DEFAULT '0' COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  KEY `idx_category` (`category`),
  KEY `idx_created_at` (`created_at` DESC),
  KEY `idx_is_solved` (`is_solved`),
  KEY `idx_status` (`status`),
  KEY `idx_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='答疑大厅 - 主帖表';
CREATE TABLE IF NOT EXISTS `student_ai_usage_logs` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `feature` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `model_name` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `action_summary` varchar(200) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `prompt_excerpt` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `result_excerpt` varchar(1000) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint DEFAULT '0',
  PRIMARY KEY (`id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_created_at` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='学生 AI 使用日志';
CREATE TABLE IF NOT EXISTS `student_learning_notes` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `note_date` date NOT NULL,
  `completed_summary` text COLLATE utf8mb4_unicode_ci,
  `pending_summary` text COLLATE utf8mb4_unicode_ci,
  `ai_tool_summary` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `reflection` text COLLATE utf8mb4_unicode_ci,
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_note_date` (`user_id`,`note_date`),
  KEY `idx_note_date` (`note_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='学生学习笔记';
CREATE TABLE IF NOT EXISTS `teacher_reminders` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `course_id` bigint NOT NULL COMMENT '课程 ID',
  `teacher_id` bigint NOT NULL COMMENT '教师 ID',
  `student_id` bigint NOT NULL COMMENT '学生 ID',
  `title` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '提醒标题',
  `content` varchar(500) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '提醒内容',
  `read_status` tinyint DEFAULT '0' COMMENT '是否已读：0-未读，1-已读',
  `read_time` datetime DEFAULT NULL COMMENT '已读时间',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint DEFAULT '0' COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  KEY `idx_student_id` (`student_id`),
  KEY `idx_course_id` (`course_id`),
  KEY `idx_teacher_id` (`teacher_id`),
  KEY `idx_read_status` (`read_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='教师提醒表';
CREATE TABLE IF NOT EXISTS `users` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '用户 ID',
  `username` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '用户名',
  `password` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '密码',
  `real_name` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '真实姓名',
  `email` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '邮箱',
  `phone` varchar(20) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '手机',
  `avatar` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '头像 URL',
  `role` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '角色',
  `grade` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '年级',
  `major` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '专业',
  `class_name` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '班级',
  `department` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '院系',
  `title` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '职称',
  `status` tinyint DEFAULT '1' COMMENT '状态',
  `last_login_time` datetime DEFAULT NULL COMMENT '最后登录时间',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint DEFAULT '0' COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_username` (`username`),
  KEY `idx_department` (`department`),
  KEY `idx_grade` (`grade`),
  KEY `idx_major` (`major`),
  KEY `idx_role` (`role`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户表';
CREATE TABLE IF NOT EXISTS `video_collection` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '收藏 ID',
  `user_id` bigint NOT NULL COMMENT '用户 ID',
  `video_id` bigint NOT NULL COMMENT '视频 ID',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '收藏时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_video` (`user_id`,`video_id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_video_id` (`video_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='视频收藏表';
CREATE TABLE IF NOT EXISTS `video_post` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '视频 ID',
  `user_id` bigint NOT NULL COMMENT '投稿人 ID',
  `title` varchar(200) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '视频标题',
  `cover_url` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '封面图 URL',
  `video_url` varchar(500) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '视频链接',
  `course_id` bigint DEFAULT NULL COMMENT '所属课程',
  `duration_seconds` int DEFAULT NULL COMMENT '视频时长（秒）',
  `description` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '视频简介',
  `status` tinyint DEFAULT '0' COMMENT '状态',
  `reject_reason` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '拒绝理由',
  `view_count` int DEFAULT '0' COMMENT '浏览次数',
  `collection_count` int DEFAULT '0' COMMENT '收藏次数',
  `sort_order` int DEFAULT '0' COMMENT '排序序号',
  `deleted` tinyint DEFAULT '0' COMMENT '逻辑删除',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_created_at` (`created_at` DESC),
  KEY `idx_deleted` (`deleted`),
  KEY `idx_status` (`status`),
  KEY `idx_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='视频投稿表';

SET FOREIGN_KEY_CHECKS = 1;

-- ------------------------------------------------------------
-- 演示账号（密码均为 123456，BCrypt）
-- 只插入不存在的用户名，可重复执行
-- ------------------------------------------------------------
INSERT INTO `users`
  (`username`, `password`, `real_name`, `email`, `role`, `grade`, `major`, `class_name`, `department`, `title`, `status`)
VALUES
  ('student001', '$2b$10$Dt7GrFJ/PT/CpRYRro08C.CnZv0uVOvnN7QFzQqy2ie8T1wjOJVqS', '张三', 'zhangsan@example.com', 'STUDENT', '2023 级', '计算机科学与技术', '计算机 1 班', NULL, NULL, 1),
  ('student002', '$2b$10$Dt7GrFJ/PT/CpRYRro08C.CnZv0uVOvnN7QFzQqy2ie8T1wjOJVqS', '李四', 'lisi@example.com', 'STUDENT', '2023 级', '计算机科学与技术', '计算机 1 班', NULL, NULL, 1),
  ('teacher001', '$2b$10$Dt7GrFJ/PT/CpRYRro08C.CnZv0uVOvnN7QFzQqy2ie8T1wjOJVqS', '王老师', 'wang@example.com', 'TEACHER', NULL, NULL, NULL, '计算机学院', '副教授', 1),
  ('admin001',  '$2b$10$Dt7GrFJ/PT/CpRYRro08C.CnZv0uVOvnN7QFzQqy2ie8T1wjOJVqS', '管理员', 'admin@example.com', 'ADMIN', NULL, NULL, NULL, NULL, NULL, 1)
ON DUPLICATE KEY UPDATE `username` = `username`;
-- ------------------------------------------------------------
-- 系统错误日志（管理员运维台）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `app_error_logs` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `occurred_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发生时间',
  `method` varchar(10) DEFAULT NULL COMMENT 'HTTP 方法',
  `path` varchar(500) DEFAULT NULL COMMENT '请求路径',
  `status` int DEFAULT NULL COMMENT 'HTTP 状态码',
  `exception_class` varchar(255) DEFAULT NULL COMMENT '异常类名',
  `message` varchar(1000) DEFAULT NULL COMMENT '异常消息（截断）',
  `stack_trace` text COMMENT '堆栈（截断）',
  `user_id` bigint DEFAULT NULL COMMENT '用户 ID',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '入库时间',
  PRIMARY KEY (`id`),
  KEY `idx_occurred_at` (`occurred_at`),
  KEY `idx_path` (`path`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统错误日志';


-- ------------------------------------------------------------
-- 小智会话与事件
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `xiaozhi_sessions` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `title` varchar(200) NOT NULL,
  `runtime_session_id` varchar(100) DEFAULT NULL,
  `mode` varchar(20) NOT NULL DEFAULT 'manual',
  `actor_id` bigint DEFAULT NULL,
  `mcp_token_hash` varchar(64) DEFAULT NULL,
  `status` varchar(20) NOT NULL DEFAULT 'CREATED',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  `started_at` datetime DEFAULT NULL,
  `ended_at` datetime DEFAULT NULL,
  `error_message` varchar(1000) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_xiaozhi_sessions_status` (`status`),
  KEY `idx_xiaozhi_sessions_created` (`created_at`),
  UNIQUE KEY `uk_xiaozhi_token` (`mcp_token_hash`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='小智会话';

CREATE TABLE IF NOT EXISTS `xiaozhi_events` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `session_id` bigint NOT NULL,
  `seq` bigint NOT NULL,
  `type` varchar(64) DEFAULT NULL,
  `payload_json` mediumtext,
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_xiaozhi_event_seq` (`session_id`, `seq`),
  KEY `idx_xiaozhi_events_session` (`session_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='小智会话事件';

CREATE TABLE IF NOT EXISTS `news_agent_preferences` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `admin_id` bigint DEFAULT NULL,
  `topic` varchar(100) NOT NULL,
  `weight` decimal(3,2) DEFAULT '0.50',
  `note` varchar(500) DEFAULT NULL,
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_news_pref_admin` (`admin_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='小智新闻偏好';

CREATE TABLE IF NOT EXISTS `video_progress` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `video_id` bigint NOT NULL,
  `position_seconds` int DEFAULT '0',
  `duration_seconds` int DEFAULT '0',
  `completed` tinyint DEFAULT '0',
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_video` (`user_id`,`video_id`),
  KEY `idx_video_id` (`video_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='视频学习进度';
