package ai.antop.gunpla.onsale.dto

// 관리자 대시보드 — 판매제품 수집 배치 설정 (켜기/끄기, 주기)
data class OnSaleSyncSettingDto(
    val enabled: Boolean,
    val intervalMinutes: Int,
)

// 값이 있는 항목만 변경한다
data class OnSaleSyncSettingUpdateRequestDto(
    val enabled: Boolean? = null,
    val intervalMinutes: Int? = null,
)
