package ai.antop.gunpla.manual.dto

import ai.antop.gunpla.manual.entity.DecalShape

// ONNX 분류기의 데칼 번호·모양 인식 결과 — 각 값은 신뢰도가 임계값 미만이면 null
data class DecalOnnxResultDto(
    val number: String?,
    // 모양 출력이 없는 예전 모델이면 항상 null
    val shape: DecalShape?,
)
