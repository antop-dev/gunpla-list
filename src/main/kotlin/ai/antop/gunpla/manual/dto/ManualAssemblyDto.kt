package ai.antop.gunpla.manual.dto

import ai.antop.gunpla.manual.entity.ManualGrade

// 메뉴얼 단건 조회 응답 (데칼·썸네일 목록 포함)
data class ManualAssemblyDto(
    val id: String,
    val grade: ManualGrade,
    val modelNumber: String,
    val productName: String,
    // 데칼 번호 오름차순
    val decals: List<DecalItemDto>,
    // 썸네일 URL 목록 (페이지 번호 오름차순, context-path 제외)
    val thumbnails: List<String> = emptyList(),
    val link: String? = null,
    val published: Boolean = false,
    // PDF·썸네일 URL 의 브라우저 캐시 무효화용 버전 (manual.resource_version)
    val version: Int = 0,
)
