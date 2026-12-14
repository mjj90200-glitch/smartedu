-- 新闻来源名回填（幂等）
UPDATE `news`
SET `source_name` = LEFT(JSON_UNQUOTE(JSON_EXTRACT(`sources`, '$[0].title')), 50)
WHERE `source_name` IS NULL
  AND `sources` IS NOT NULL
  AND JSON_VALID(`sources`)
  AND JSON_LENGTH(`sources`) > 0;
