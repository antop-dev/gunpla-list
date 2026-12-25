package ai.antop.gunpla.manual.event

// 메뉴얼 상태 변경 이벤트 — 공개 전환·삭제·페이지 삭제 시 발행되어 캐시 무효화를 트리거한다
data class ManualChangedEvent(
    val manualId: String,
)
