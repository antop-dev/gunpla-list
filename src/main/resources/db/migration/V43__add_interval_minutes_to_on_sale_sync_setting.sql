-- 판매제품 수집 배치 주기(분) — 관리자 대시보드에서 설정, 기본 1분
ALTER TABLE on_sale_sync_setting ADD COLUMN interval_minutes INTEGER NOT NULL DEFAULT 1;
