package ai.antop.gunpla.manual.dto

// 데칼 색상 인식 결과 — hex 는 # 없이 6자리 대문자, found=false 이면 null
data class DecalColorRecognizeResponseDto(
    val found: Boolean,
    val hex: String?,
)
