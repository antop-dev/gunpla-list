-- 판매제품 수집 배치 설정 — 관리자 대시보드에서 배치를 켜고 끌 수 있도록 단일 행(id=1)으로 보관한다
-- enabled: 1=수집 동작, 0=수집 중지 (서버 재시작 후에도 유지)
CREATE TABLE IF NOT EXISTS on_sale_sync_setting
(
    id      INTEGER PRIMARY KEY,
    enabled INTEGER NOT NULL DEFAULT 1
);

INSERT OR IGNORE INTO on_sale_sync_setting (id, enabled) VALUES (1, 1);
