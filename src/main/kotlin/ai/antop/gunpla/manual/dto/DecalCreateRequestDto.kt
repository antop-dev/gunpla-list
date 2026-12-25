package ai.antop.gunpla.manual.dto

import ai.antop.gunpla.manual.entity.DecalShape

// 데칼 등록 요청 — x, y 는 페이지 기준 백분율(0~100)
data class DecalCreateRequestDto(
    val pageNumber: Int,
    val decalNumber: String,
    val x: Double,
    val y: Double,
    val color: String = "#ffffff",
    val shape: DecalShape = DecalShape.CIRCLE,
)
