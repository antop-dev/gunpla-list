-- 발매번호 컬럼 제거
ALTER TABLE product DROP COLUMN release_no;
-- JAN: 제품 바코드 코드 (13자리 예: 4573102630551)
ALTER TABLE product ADD COLUMN jan TEXT;
