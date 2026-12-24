# 건담 목록 (Gunpla List)

건담 프라모델(건프라) 목록을 조회하고 보유 현황을 기록하는 웹 애플리케이션입니다.

## 기술 스택

| 분류 | 기술 |
|------|------|
| Language | Kotlin 2.3 |
| Framework | Spring Boot 4.1 |
| ORM | Spring Data JPA (Hibernate) |
| Database | SQLite |
| Migration | Flyway |
| Security | Spring Security + Google OAuth2 |
| Template | Thymeleaf |
| Frontend | AG Grid Community, Font Awesome |
| CAPTCHA | pig4cloud captcha-core 2.2.5 (덧셈 문제) |
| PDF / AI | PDFBox 3, ONNX Runtime, OpenAI (데칼 인식) |
| Build | Gradle (Kotlin DSL), ktlint |

## 주요 기능

### 사용자 페이지 (`/`)
- 건프라 제품 목록 조회 (AG Grid)
- 구분 / 등급 / 형식번호 / 제품명 검색 및 필터
- Google 계정으로 로그인 (OAuth2)
- 로그인 후 제품 보유 여부 토글
- 로그인 후 구매일시 / 구매처 / 구매가격 / 데칼 기록
- 제품 상세 팝업 (박스아트, 매뉴얼 링크 등)
- 박스아트 이미지 라이트박스
- **메뉴얼 뷰어** (`/manuals`, `/manuals/{id}`) — 공개된 메뉴얼 PDF 를 보며 데칼 번호 위치를 마커로 확인 (제품 목록의 매뉴얼 아이콘으로 이동)

### 관리자 페이지 (`/admin`)
- ID / 비밀번호 + **CAPTCHA 이미지 인증** 로그인 (별도 세션)
- 제품 등록 / 수정 / 삭제 (소프트 딜리트)
- 박스아트 이미지 업로드 또는 URL로 등록 (썸네일 자동 생성)
- 카테고리 관리 (이름, 색상, 정렬 순서)
- **메뉴얼 관리** (`/admin/manuals`) — 메뉴얼 PDF 등록(파일 / URL / 반다이 메뉴얼 번호) · 수정 · 삭제 · 게시, 페이지 삭제, 데칼 위치·번호·색상·모양 입력 (AI / ONNX 인식 지원)
- 제품 수정 팝업에서 등록된 메뉴얼을 검색 팝업으로 골라 여러 개 연결
- **제품 출시 정보** (`/admin/product-release-info`) — gunpla.fyi, 반다이 하비 글로벌(global.bandai-hobby.net) 발매 스케줄을 스크래핑해 등급별 제품 출시 정보를 보여줌 (일반 HTTP 클라이언트로 수집, 브라우저 자동화 불필요). 항목을 "확인완료"로 표시하면 해시로 저장되어 다음 조회 때도 확인 상태 유지, 그대로 제품 등록 팝업에 이어서 사용 가능

## 프로젝트 구조

```
src/main/kotlin/ai/antop/gunpla/
├── admin/
│   ├── controller/   # AdminPageController, AdminAccountController, CaptchaController
│   ├── entity/
│   ├── filter/       # CaptchaFilter (로그인 전 CAPTCHA 검증)
│   ├── repository/
│   └── service/
├── category/         # 카테고리
├── common/
│   ├── cache/        # CacheName (Spring Cache 캐시 이름)
│   ├── config/       # SecurityConfig, AppProperties, CaptchaProperties, CacheConfig, WebMvcConfig
│   ├── exception/
│   └── util/
├── manual/           # 메뉴얼(PDF)·데칼 (gunpla-decal 통합) — 관리자 메뉴얼 관리, 사용자 메뉴얼 뷰어
├── product/          # 제품 (제품 ↔ 메뉴얼 N:M 연결: product_manual)
├── productrelease/   # 제품 출시 정보 (gunpla.fyi + 반다이 하비 글로벌 스크래핑)
│   └── service/       # ProductScraperService(인터페이스), GunplaFyiScraperService, BandaiScheduleScraperService
└── user/             # 사용자 계정, 보유 제품
```

## 설정값

`application.yml` 기준 환경변수:

| 환경변수 | 설명 | 기본값 |
|----------|------|--------|
| `DB_PATH` | SQLite DB 파일 경로 | `./data/gunpla-list.db` |
| `BASE_URL` | 서비스 베이스 URL | `http://localhost:8080` |
| `GOOGLE_CLIENT_ID` | Google OAuth2 Client ID | - |
| `GOOGLE_CLIENT_SECRET` | Google OAuth2 Client Secret | - |
| `BOX_ART_ORIGINAL_DIRECTORY` | 박스아트 원본 저장 경로 | `./data/boxart/original` |
| `BOX_ART_THUMBNAIL_DIRECTORY` | 박스아트 썸네일 저장 경로 | `./data/boxart/thumbnail` |
| `BOX_ART_MEDIUM_DIRECTORY` | 박스아트 중간 크기(가로 400px) 저장 경로 | `./data/boxart/medium` |
| `CAPTCHA_SESSION_KEY` | CAPTCHA 정답 세션 키 이름 | `CAPTCHA_ANSWER` |
| `MANUAL_UPLOAD_DIR` | 메뉴얼 PDF·썸네일 저장 경로 | `./data/manual` |
| `OPENAI_KEY` | 데칼 번호/색상 AI 인식용 OpenAI API 키 (비우면 AI 버튼 숨김) | - |
| `ONNX_MODEL` / `ONNX_LABELS` | 데칼 번호·모양 분류 ONNX 모델 / 레이블 JSON 경로 (비우면 비활성) | - |
| `ONNX_THRESHOLD` | 분류 신뢰도 임계값 | `0.9` |
| `ONNX_DETECT_MODEL` | 데칼 위치 탐지 ONNX 모델 경로 (비우면 '찾기' 비활성) | - |
| `ONNX_DETECT_THRESHOLD` | 탐지 신뢰도 임계값 | `0.3` |

## CAPTCHA 동작 방식

관리자 로그인 폼에는 [captcha-core](https://github.com/pig-mesh/easy-captcha) (pig4cloud) 라이브러리 기반 덧셈 문제 이미지 CAPTCHA가 적용되어 있습니다.

```
GET /admin/captcha
  → ArithmeticCaptcha 로 덧셈 문제 이미지 생성 (예: 3+5=?, png)
  → 정답을 세션(CAPTCHA_SESSION_KEY)에 저장
  → 이미지 반환 (Cache-Control: no-cache)

POST /admin/login
  → CaptchaFilter (UsernamePasswordAuthenticationFilter 앞에서 실행)
  → 세션 정답 vs 입력값 비교
  → 불일치: /admin/login?captchaError 리다이렉트 (세션 정답 즉시 삭제)
  → 일치:  Spring Security 자격증명 검증으로 진행
```

- 로그인 폼에서 CAPTCHA 이미지를 클릭하면 새 이미지를 요청합니다.
- `?error` — 아이디/비밀번호 오류, `?captchaError` — 덧셈 결과 오류로 에러를 구분합니다.

## 실행

### 로컬 개발

```bash
./gradlew bootRun --args='--spring.profiles.active=local'
```

### 빌드

```bash
./gradlew build
```

### 코드 스타일 검사 / 자동 포맷

```bash
./gradlew ktlintCheck
./gradlew ktlintFormat
```

## 박스아트 이미지 제공 경로

| 경로 | 설명 |
|------|------|
| `/box-art/original/**` | 원본 이미지 |
| `/box-art/thumbnail/**` | 썸네일 이미지 |
| `/box-art/medium/**` | 중간 크기 이미지 (공유 페이지 카드, 상세 팝업) |

## 무지개 효과

| 설정 | 마킹 |
|------|------|
| 글자 무지개 | `class="rainbow-text"` |
| 테두리 무지개 | `class="rainbow-border"` |
| 한 번만 보여주기 | `data-hint="이름"` 추가 |

```html
<a class="rainbow-text">Donate</a>

<button class="rainbow-border">버튼</button>

<button class="rainbow-border" data-hint="product-request">제품 등록</button>
```
