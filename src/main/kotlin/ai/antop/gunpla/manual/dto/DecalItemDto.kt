package ai.antop.gunpla.manual.dto

import ai.antop.gunpla.manual.entity.DecalShape

// 데칼 조회 응답 — x, y 는 페이지 기준 백분율(0~100)
data class DecalItemDto(
    val id: String,
    val page: Int,
    val decalNumber: String,
    val x: Double,
    val y: Double,
    val color: String,
    val shape: DecalShape,
)
