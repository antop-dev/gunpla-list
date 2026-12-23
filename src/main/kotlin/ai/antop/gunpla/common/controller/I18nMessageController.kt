package ai.antop.gunpla.common.controller

import ai.antop.gunpla.common.service.I18nMessageService
import org.springframework.http.CacheControl
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RestController

// 화면 스크립트(JS)용 문구 파일 — 페이지가 화면 언어에 맞춰 /js/i18n/{ko|ja|en}.js 를 common.js 보다 먼저 불러온다
// (templates/fragments/i18n-script.html) — 문구가 바뀌면 배포 직후 바로 반영되도록 매번 재검증하게 한다
@RestController
class I18nMessageController(
    private val i18nMessageService: I18nMessageService,
) {
    @GetMapping("/js/i18n/{lang}.js", produces = ["text/javascript;charset=UTF-8"])
    fun script(
        @PathVariable lang: String,
    ): ResponseEntity<String> =
        ResponseEntity
            .ok()
            .cacheControl(CacheControl.noCache())
            .body(i18nMessageService.script(lang))
}
