package ai.antop.gunpla.manual.entity

// 데칼 도형 타입 — ONNX 모델의 모양 출력 인덱스와 순서가 같아야 한다
enum class DecalShape {
    // 동그라미
    CIRCLE,

    // 네모(정사각형)
    SQUARE,

    // 다이아(45도 회전한 정사각형)
    DIAMOND,
}
