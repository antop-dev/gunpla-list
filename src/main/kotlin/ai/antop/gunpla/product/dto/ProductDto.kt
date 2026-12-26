package ai.antop.gunpla.product.dto

import ai.antop.gunpla.category.dto.CategoryResponseDto
import java.time.LocalDateTime

// 제품 조회 응답 DTO
// boxArtUrl / boxArtThumbUrl / boxArtMediumUrl 은 대표(첫 번째) 박스아트 — DB 의 파일명을 서비스 계층에서 HTTP 서빙 URL 로 변환한 값
// boxArts 는 등록된 박스아트 전체 (정렬 순서대로)
data class ProductResponseDto(
    val id: Long,
    val grade: String,
    val scale: String? = null,
    val boxArtUrl: String?,
    val boxArtThumbUrl: String?,
    // 중간 크기(가로 400 px) — 아직 만들지 않았으면 원본 URL
    val boxArtMediumUrl: String?,
    val boxArts: List<ProductBoxArtResponseDto> = emptyList(),
    val modelNumber: String?,
    // 한국어 제품명 (원본 값 — 어드민 편집/요청 폼에서 사용)
    val name: String,
    val nameEn: String? = null,
    val nameJa: String? = null,
    // 요청 언어(Locale)에 맞춰 고른 화면 표시용 제품명 — 사용자 화면은 이 값을 보여준다
    val displayName: String = name,
    val productNo: String? = null,
    val jan: String? = null,
    val releaseYear: Int?,
    val releaseMonth: Int?,
    val currency: String?,
    val price: Long?,
    // 연결된 메뉴얼 (연결 순서대로) — 사용자 화면 조회에서는 공개 메뉴얼만 담는다
    val manuals: List<ProductManualDto> = emptyList(),
    val sourceUrls: List<String>,
    val series: String?,
    val category: CategoryResponseDto?,
    val createdAt: LocalDateTime,
    val updatedAt: LocalDateTime,
    // 바리에이션 구성도 보드 ID — 보드에 올라가 있지 않으면 null (사용자 그리드의 구성도 아이콘 표시 여부)
    val variationId: String? = null,
)

// Create / Update 요청 DTO 를 분리 유지 — 향후 필드 차이가 생길 경우를 대비
data class ProductCreateRequestDto(
    val grade: String,
    val scale: String? = null,
    val modelNumber: String?,
    val name: String,
    // 영어/일본어 제품명 — 입력하지 않으면 null
    val nameEn: String? = null,
    val nameJa: String? = null,
    val productNo: String? = null,
    val jan: String? = null,
    val releaseYear: Int?,
    val releaseMonth: Int?,
    val currency: String?,
    val price: Long?,
    // 연결할 메뉴얼 id 목록 (보여줄 순서대로)
    val manualIds: List<String> = emptyList(),
    val sourceUrls: List<String> = emptyList(),
    val series: String? = null,
    val categoryId: Long? = null,
)

data class ProductUpdateRequestDto(
    val grade: String,
    val scale: String? = null,
    val modelNumber: String?,
    val name: String,
    // 영어/일본어 제품명 — 입력하지 않으면 null
    val nameEn: String? = null,
    val nameJa: String? = null,
    val productNo: String? = null,
    val jan: String? = null,
    val releaseYear: Int?,
    val releaseMonth: Int?,
    val currency: String?,
    val price: Long?,
    // 연결할 메뉴얼 id 목록 (보여줄 순서대로) — null 이면 기존 연결을 그대로 둔다
    val manualIds: List<String>? = null,
    val sourceUrls: List<String> = emptyList(),
    val series: String? = null,
    val categoryId: Long? = null,
)

// 박스아트 한 장 — url / thumbUrl / mediumUrl 은 HTTP 서빙 URL (mediumUrl 은 아직 만들지 않았으면 원본 URL)
data class ProductBoxArtResponseDto(
    val id: Long,
    val url: String,
    val thumbUrl: String?,
    val mediumUrl: String,
)

// 박스아트 외부 URL 등록 요청 DTO (URL 에서 이미지를 다운로드하여 로컬에 저장함)
data class BoxArtUrlRequestDto(
    val url: String,
)

// 박스아트 순서 변경 요청 DTO — 제품의 박스아트 id 를 보여줄 순서대로 나열한다
data class BoxArtOrderRequestDto(
    val ids: List<Long>,
)
