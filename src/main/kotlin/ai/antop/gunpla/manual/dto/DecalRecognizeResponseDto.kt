package ai.antop.gunpla.manual.dto

import ai.antop.gunpla.manual.entity.DecalShape

// 데칼 번호 인식 결과 — found=false 이면 character 는 null, shape 는 ONNX 인식에서만 채워진다
data class DecalRecognizeResponseDto(
    val found: Boolean,
    val character: String?,
    val shape: DecalShape? = null,
)
