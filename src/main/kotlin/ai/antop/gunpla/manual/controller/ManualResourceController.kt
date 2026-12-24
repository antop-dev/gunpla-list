package ai.antop.gunpla.manual.controller

import ai.antop.gunpla.manual.service.ManualResourceService
import org.springframework.core.io.Resource
import org.springframework.http.CacheControl
import org.springframework.http.ContentDisposition
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.concurrent.TimeUnit

// 메뉴얼 PDF·썸네일 파일 제공 (관리자/사용자 공통, 인증 불필요)
// URL 에 ?v={resourceVersion} 을 붙여 파일이 바뀌면 캐시를 무효화하므로 1년 동안 캐시한다
@RestController
@RequestMapping("/resource")
class ManualResourceController(
    private val manualResourceService: ManualResourceService,
) {
    @GetMapping("/{manualId}")
    fun pdf(
        @PathVariable manualId: String,
    ): ResponseEntity<Resource> {
        val disposition = ContentDisposition.builder("inline").filename("$manualId.pdf").build()
        return ResponseEntity
            .ok()
            .cacheControl(CacheControl.maxAge(365, TimeUnit.DAYS).cachePublic())
            .contentType(MediaType.APPLICATION_PDF)
            .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
            .body(manualResourceService.getManual(manualId))
    }

    @GetMapping("/{manualId}/thumbnails/{pageNumber}")
    fun thumbnail(
        @PathVariable manualId: String,
        @PathVariable pageNumber: Int,
    ): ResponseEntity<Resource> =
        ResponseEntity
            .ok()
            .cacheControl(CacheControl.maxAge(365, TimeUnit.DAYS).cachePublic())
            .contentType(MediaType.IMAGE_PNG)
            .body(manualResourceService.getThumbnail(manualId, pageNumber))
}
