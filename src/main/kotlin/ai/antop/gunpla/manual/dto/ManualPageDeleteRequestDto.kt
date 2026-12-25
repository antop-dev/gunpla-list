package ai.antop.gunpla.manual.dto

// 메뉴얼 페이지 삭제 요청 — 삭제할 페이지 번호 목록 (1-based)
data class ManualPageDeleteRequestDto(
    val pages: List<Int>,
)
