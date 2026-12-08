-- 新闻工作室迁移（幂等）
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

SET @sql = (SELECT IF(COUNT(*)=0,
  'ALTER TABLE `news` ADD COLUMN `content_html` mediumtext COMMENT ''清洗后的新闻 HTML''',
  'SELECT 1') FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='news' AND COLUMN_NAME='content_html');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*)=0,
  'ALTER TABLE `news` ADD COLUMN `template` varchar(20) DEFAULT NULL COMMENT ''feature/brief/visual''',
  'SELECT 1') FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='news' AND COLUMN_NAME='template');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*)=0,
  'ALTER TABLE `news` ADD COLUMN `is_recommended` tinyint DEFAULT 0',
  'SELECT 1') FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='news' AND COLUMN_NAME='is_recommended');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*)=0,
  'ALTER TABLE `news` ADD COLUMN `recommend_order` int DEFAULT 0',
  'SELECT 1') FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='news' AND COLUMN_NAME='recommend_order');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @sql = (SELECT IF(COUNT(*)=0,
  'ALTER TABLE `news` ADD COLUMN `fail_reason` varchar(500) DEFAULT NULL',
  'SELECT 1') FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='news' AND COLUMN_NAME='fail_reason');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 旧新闻 / P0 草稿统一归档，不再出现在新工作室与公开端
UPDATE `news` SET `status` = 2 WHERE `content_html` IS NULL OR `content_html` = '';
