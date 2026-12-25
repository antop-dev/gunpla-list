-- gunpla-decal 프로젝트의 메뉴얼·데칼 기능 통합 (admin 테이블은 가져오지 않는다 — 어드민 계정은 admin_account 사용)
-- 컬럼 구성은 gunpla-decal 의 최종 스키마(V20)와 같고, PK 만 AUTOINCREMENT 대신 ULID(26자 문자열)를 애플리케이션에서 발급한다
-- 데이터 이관은 별도로 직접 수행한다

-- 메뉴얼 (PDF 1개 단위)
CREATE TABLE IF NOT EXISTS manual
(
    id               TEXT     PRIMARY KEY,
    grade            TEXT     NOT NULL DEFAULT 'HG',
    model_number     TEXT     NOT NULL DEFAULT '',
    product_name     TEXT     NOT NULL,
    -- 업로드 디렉터리(app.manual.upload-dir) 기준 PDF 파일명
    pdf_path         TEXT     NOT NULL,
    page_count       INTEGER  NOT NULL DEFAULT 0,
    file_size        INTEGER  NOT NULL DEFAULT 0,
    link             TEXT,
    published        INTEGER  NOT NULL DEFAULT 0,
    -- PDF·썸네일 파일이 바뀔 때마다 증가 (브라우저 캐시 무효화용)
    resource_version INTEGER  NOT NULL DEFAULT 0,
    created_at       DATETIME NOT NULL,
    updated_at       DATETIME NOT NULL
);

-- 메뉴얼 페이지 위의 데칼 위치 (x, y 는 페이지 기준 0~100 %)
CREATE TABLE IF NOT EXISTS decal
(
    id           TEXT     PRIMARY KEY,
    manual_id    TEXT     NOT NULL,
    page_number  INTEGER  NOT NULL,
    decal_number TEXT     NOT NULL,
    x            REAL     NOT NULL,
    y            REAL     NOT NULL,
    color        TEXT     NOT NULL DEFAULT '#ffffff',
    shape        TEXT     NOT NULL DEFAULT 'CIRCLE',
    created_at   DATETIME NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_decal_manual_id ON decal (manual_id);

-- 데칼 번호로 사용된 일본어(히라가나·가타카나) 문자별 사용 횟수 — 데칼 입력 팝업의 자주 쓰는 문자 목록용
CREATE TABLE IF NOT EXISTS japanese_char_usage
(
    id        TEXT    PRIMARY KEY,
    character TEXT    NOT NULL UNIQUE,
    count     INTEGER NOT NULL DEFAULT 0
);

-- 제품 ↔ 메뉴얼 N:M 연결 — sort_order 는 제품 화면에 보여줄 메뉴얼 순서
-- product.manual_url 컬럼은 이 테이블로 이관하기 위해 아직 삭제하지 않는다 (코드에서는 더 이상 사용하지 않음)
CREATE TABLE IF NOT EXISTS product_manual
(
    id         TEXT    PRIMARY KEY,
    product_id INTEGER NOT NULL,
    manual_id  TEXT    NOT NULL,
    sort_order INTEGER NOT NULL DEFAULT 0,
    UNIQUE (product_id, manual_id)
);

CREATE INDEX IF NOT EXISTS idx_product_manual_manual_id ON product_manual (manual_id);
