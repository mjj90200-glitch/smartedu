-- 更新所有测试用户的密码为 BCrypt 哈希（密码：123456）
USE `smartedu_platform`;

-- BCrypt hash for "123456"
-- $2b$10$Dt7GrFJ/PT/CpRYRro08C.CnZv0uVOvnN7QFzQqy2ie8T1wjOJVqS

UPDATE users SET password = '$2b$10$Dt7GrFJ/PT/CpRYRro08C.CnZv0uVOvnN7QFzQqy2ie8T1wjOJVqS';

-- 验证更新
SELECT username, SUBSTRING(password, 1, 10) as hash_prefix FROM users;
