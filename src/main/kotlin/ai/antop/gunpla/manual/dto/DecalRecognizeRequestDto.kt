package ai.antop.gunpla.manual.dto

// 데칼 인식 요청 — 클릭 지점 주변을 프론트에서 캡처한 PNG 이미지(base64, prefix 없음)
data class DecalRecognizeRequestDto(
    val image: String,
)
