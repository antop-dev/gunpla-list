-- 제품 스케일(1/144, 1/100, 1/60) — 스케일이 없거나 알 수 없는 제품은 NULL
ALTER TABLE product ADD COLUMN scale TEXT;
-- 등록/수정 요청도 스케일을 함께 보관한다
ALTER TABLE product_request ADD COLUMN scale TEXT;

-- 기존 제품은 등급별 기본 스케일로 채운다 (MG% = MG/MGSD/MGEX, 그 외 등급은 NULL)
UPDATE product
SET scale =
    CASE
        WHEN grade IN ('HG', 'RG') THEN '1/144'
        WHEN grade = 'RE' OR grade LIKE 'MG%' THEN '1/100'
        WHEN grade = 'PG' THEN '1/60'
    END;

-- 기존 요청도 같은 기준으로 채운다 — NULL 로 두면 대기 중인 수정 요청을 승인할 때 제품의 스케일이 지워진다
UPDATE product_request
SET scale =
    CASE
        WHEN grade IN ('HG', 'RG') THEN '1/144'
        WHEN grade = 'RE' OR grade LIKE 'MG%' THEN '1/100'
        WHEN grade = 'PG' THEN '1/60'
    END;
