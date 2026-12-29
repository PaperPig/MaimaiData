-- 每个查看授权独立记录冷却，同个上游账号共享完整成绩刷新锁。
ALTER TABLE viewer_grants ADD COLUMN records_next_refresh_at INTEGER NOT NULL DEFAULT 0;
ALTER TABLE grants ADD COLUMN records_refresh_lock TEXT;
ALTER TABLE grants ADD COLUMN records_refresh_until INTEGER NOT NULL DEFAULT 0;
