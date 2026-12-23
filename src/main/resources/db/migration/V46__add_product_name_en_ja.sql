-- 제품명 다국어 — 기존 name 컬럼은 한국어 제품명으로 그대로 쓰고 영어/일본어 제품명을 추가한다 (입력하지 않으면 NULL)
ALTER TABLE product ADD COLUMN name_en TEXT;
ALTER TABLE product ADD COLUMN name_ja TEXT;
