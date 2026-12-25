package ai.antop.gunpla.manual.dto

import ai.antop.gunpla.manual.entity.ManualGrade

// 메뉴얼 정보 수정 요청 — link 가 null·빈 문자열이면 링크를 제거한다
data class ManualUpdateRequestDto(
    val grade: ManualGrade,
    val modelNumber: String,
    val productName: String,
    val link: String? = null,
)
