package ai.antop.gunpla.onsale.controller

import ai.antop.gunpla.onsale.dto.OnSaleScrapeLogDto
import ai.antop.gunpla.onsale.dto.OnSaleScrapeStatusResponseDto
import ai.antop.gunpla.onsale.dto.OnSaleSyncSettingDto
import ai.antop.gunpla.onsale.dto.OnSaleSyncSettingUpdateRequestDto
import ai.antop.gunpla.onsale.service.OnSaleScrapeStatusService
import ai.antop.gunpla.onsale.service.OnSaleSyncSettingService
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

// 판매제품 수집 상태 API — 어드민 대시보드의 출처별 수집 상태 카드/이력 팝업/수집 설정 팝업에서 사용 (어드민 필터체인, ROLE_ADMIN 필요)
@RestController
@RequestMapping("/api/admin/on-sale")
class AdminOnSaleController(
    private val onSaleScrapeStatusService: OnSaleScrapeStatusService,
    private val onSaleSyncSettingService: OnSaleSyncSettingService,
) {
    @GetMapping("/status")
    fun status(): OnSaleScrapeStatusResponseDto = onSaleScrapeStatusService.status()

    @GetMapping("/logs")
    fun logs(
        @RequestParam source: String,
    ): List<OnSaleScrapeLogDto> = onSaleScrapeStatusService.logs(source)

    @GetMapping("/sync-setting")
    fun syncSetting(): OnSaleSyncSettingDto = onSaleSyncSettingService.get()

    // 수집 배치 설정 변경(켜기/끄기, 주기) — 다음 트리거부터 반영된다 (이미 진행 중인 수집은 끝까지 진행)
    @PutMapping("/sync-setting")
    fun updateSyncSetting(
        @RequestBody request: OnSaleSyncSettingUpdateRequestDto,
    ): OnSaleSyncSettingDto = onSaleSyncSettingService.update(request)
}
