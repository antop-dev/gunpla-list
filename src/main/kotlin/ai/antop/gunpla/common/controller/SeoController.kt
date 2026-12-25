package ai.antop.gunpla.common.controller

import ai.antop.gunpla.common.config.AppProperties
import ai.antop.gunpla.manual.service.ManualAssemblyService
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.MediaType
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController
import java.time.format.DateTimeFormatter

@RestController
class SeoController(
    private val appProperties: AppProperties,
    private val manualAssemblyService: ManualAssemblyService,
    @Value("\${server.servlet.context-path:}") private val contextPath: String,
) {
    // app.base-url 은 context-path 까지 포함한 값이므로 contextPath 를 다시 붙이지 않는다
    private val baseUrl get() = appProperties.baseUrl.trimEnd('/')

    @GetMapping("/robots.txt", produces = [MediaType.TEXT_PLAIN_VALUE])
    fun robots(): String =
        """
        User-agent: *
        Disallow: $contextPath/admin
        Disallow: $contextPath/admin/
        Disallow: $contextPath/api/admin/

        Sitemap: $baseUrl/sitemap.xml

        # RSS / Atom Feed (메뉴얼)
        Feed: $baseUrl/manuals/rss.xml
        Feed: $baseUrl/manuals/atom.xml
        """.trimIndent()

    // 제품 목록 + 메뉴얼 목록 + 공개 메뉴얼 각각의 뷰어 페이지
    @GetMapping("/sitemap.xml", produces = [MediaType.APPLICATION_XML_VALUE])
    fun sitemap(): String {
        val manualUrls =
            manualAssemblyService.getManuals(onlyPublished = true).joinToString("") { manual ->
                """
            <url>
                <loc>$baseUrl/manuals/${manual.id}</loc>
                <lastmod>${manual.updatedAt.format(DateTimeFormatter.ISO_LOCAL_DATE)}</lastmod>
                <changefreq>daily</changefreq>
                <priority>0.5</priority>
            </url>"""
            }
        return """
            <?xml version="1.0" encoding="UTF-8"?>
            <urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">
                <url>
                    <loc>$baseUrl/</loc>
                    <changefreq>daily</changefreq>
                    <priority>1.0</priority>
                </url>
                <url>
                    <loc>$baseUrl/manuals</loc>
                    <changefreq>daily</changefreq>
                    <priority>0.8</priority>
                </url>
            """.trimIndent() + manualUrls + "\n</urlset>"
    }
}
