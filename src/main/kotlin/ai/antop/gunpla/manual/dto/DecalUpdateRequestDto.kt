package ai.antop.gunpla.manual.dto

import ai.antop.gunpla.manual.entity.DecalShape

// 데칼 수정 요청 (번호·색상·도형)
data class DecalUpdateRequestDto(
    val id: String,
    val page: Int,
    val decalNumber: String,
    val color: String,
    val shape: DecalShape,
)
