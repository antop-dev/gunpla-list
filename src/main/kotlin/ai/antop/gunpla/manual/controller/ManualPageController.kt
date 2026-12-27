package ai.antop.gunpla.manual.controller

import ai.antop.gunpla.common.config.AppProperties
import ai.antop.gunpla.manual.entity.ManualGrade
import ai.antop.gunpla.manual.service.ManualAssemblyService
import org.springframework.context.MessageSource
import org.springframework.context.i18n.LocaleContextHolder
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import tools.jackson.databind.ObjectMapper

// 사용자 메뉴얼 뷰어 화면 — /manuals 는 목록, /manuals/{id} 는 해당 메뉴얼을 연 상태로 시작한다
@Controller
@RequestMapping("/manuals")
class ManualPageController(
    private val appProperties: AppProperties,
    private val manualAssemblyService: ManualAssemblyService,
    private val objectMapper: ObjectMapper,
    private val messageSource: MessageSource,
) {
    // app.base-url 은 context-path 까지 포함한 값 (canonical/og URL 용)
    private val baseUrl get() = appProperties.baseUrl.trimEnd('/')

    @ModelAttribute("baseUrl")
    fun baseUrl(): String = baseUrl

    @ModelAttribute("ga4")
    fun ga4(): String? = appProperties.ga4

    @ModelAttribute("gtmId")
    fun gtmId(): String? = appProperties.gtmId

    // 기본 JSON-LD: 메뉴얼 목록용 WebSite 스키마
    @ModelAttribute("jsonLd")
    fun defaultJsonLd(): String =
        objectMapper.writeValueAsString(
            mapOf(
                "@context" to "https://schema.org",
                "@type" to "WebSite",
                "name" to message("manualViewer.site.title"),
                "description" to message("manualViewer.site.desc.list"),
                "url" to "$baseUrl/manuals",
            ),
        )

    @GetMapping("", "/")
    fun index() = "manual-viewer"

    // 메뉴얼 직접 링크 진입 — SEO 메타 태그를 넣어 두고 JS 가 같은 메뉴얼을 연다
    // 없거나 비공개인 메뉴얼이어도 페이지는 열리고 JS 가 "찾을 수 없음 / 준비중" 을 표시한다
    @GetMapping("/{manualId:[0-9A-Za-z]+}")
    fun indexWithManual(
        @PathVariable manualId: String,
        model: Model,
    ): String {
        runCatching { manualAssemblyService.getManual(manualId, onlyPublished = true) }
            .onSuccess { manual ->
                val gradeLabel =
                    when (manual.grade) {
                        ManualGrade.FM -> message("grade.fm")
                        ManualGrade.OTHER -> message("grade.other")
                        else -> manual.grade.name
                    }
                model.addAttribute("manual", manual)
                model.addAttribute("gradeLabel", gradeLabel)
                model.addAttribute(
                    "jsonLd",
                    objectMapper.writeValueAsString(
                        mapOf(
                            "@context" to "https://schema.org",
                            "@type" to "Article",
                            "name" to "${manual.productName} | ${message("manualViewer.site.title")}",
                            "description" to
                                "$gradeLabel ${manual.modelNumber} ${manual.productName} ${message(
                                    "manualViewer.site.desc.suffix",
                                )}",
                            "url" to "$baseUrl/manuals/${manual.id}",
                        ),
                    ),
                )
            }
        return "manual-viewer"
    }

    private fun message(code: String): String = messageSource.getMessage(code, null, code, LocaleContextHolder.getLocale()) ?: code
}
