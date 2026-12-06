-- AI 辅助生成（S3）：仅非敏感分类基础数据；不包含默认用户、口令或商业图片。
-- 由连接显式选择已执行 schema.sql 的新数据库。
SET NAMES utf8mb4;
SET SESSION time_zone = '+00:00';
INSERT INTO taxonomy_terms (name, type, sort_order, created_at) VALUES
    ('动作', 0, 10, UTC_TIMESTAMP(6)),
    ('角色扮演', 0, 20, UTC_TIMESTAMP(6)),
    ('冒险', 0, 30, UTC_TIMESTAMP(6)),
    ('模拟经营', 0, 40, UTC_TIMESTAMP(6)),
    ('策略', 0, 50, UTC_TIMESTAMP(6)),
    ('开放世界', 1, 10, UTC_TIMESTAMP(6)),
    ('独立游戏', 1, 20, UTC_TIMESTAMP(6)),
    ('剧情丰富', 1, 30, UTC_TIMESTAMP(6));
