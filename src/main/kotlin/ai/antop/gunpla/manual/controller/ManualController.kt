package ai.antop.gunpla.manual.controller

import ai.antop.gunpla.manual.dto.ManualAssemblyDto
import ai.antop.gunpla.manual.dto.ManualSummaryDto
import ai.antop.gunpla.manual.service.ManualAssemblyService
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

// 사용자 메뉴얼 뷰어용 공개 API (비로그인 허용)
@RestController
@RequestMapping("/api/manuals")
class ManualController(
    private val manualAssemblyService: ManualAssemblyService,
) {
    // 공개 메뉴얼 목록 — q 가 있으면 등급명·형식번호·제품명으로 검색
    @GetMapping
    fun list(
        @RequestParam(required = false) q: String?,
    ): List<ManualSummaryDto> = manualAssemblyService.getManuals(q, true)

    // 공개 메뉴얼 단건 (데칼·썸네일 포함) — 없으면 404, 비공개면 403
    @GetMapping("/{manualId}")
    fun get(
        @PathVariable manualId: String,
    ): ManualAssemblyDto = manualAssemblyService.getManual(manualId, onlyPublished = true, useCache = true)
}
