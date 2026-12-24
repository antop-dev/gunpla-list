package ai.antop.gunpla.manual.dto

// 탐지 모델이 찾은 데칼 위치 후보 — x, y 는 페이지 기준 백분율(0~100), score 는 탐지 신뢰도(0~1)
data class DetectedDecalDto(
    val x: Double,
    val y: Double,
    val score: Double,
)
