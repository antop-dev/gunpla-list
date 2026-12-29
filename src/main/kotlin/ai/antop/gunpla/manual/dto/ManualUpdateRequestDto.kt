package ai.antop.gunpla.manual.dto

import ai.antop.gunpla.manual.entity.ManualGrade

// 메뉴얼 정보 수정 요청
data class ManualUpdateRequestDto(
    val grade: ManualGrade,
    val modelNumber: String,
    val productName: String,
)
