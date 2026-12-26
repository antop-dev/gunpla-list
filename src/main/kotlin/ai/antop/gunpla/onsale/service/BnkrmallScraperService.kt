package ai.antop.gunpla.onsale.service

import ai.antop.gunpla.onsale.dto.OnSaleProductDto
import io.github.oshai.kotlinlogging.KotlinLogging
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.springframework.core.annotation.Order
import org.springframework.http.HttpHeaders
import org.springframework.stereotype.Service
import java.math.BigDecimal
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse.BodyHandlers
import java.time.Duration

private val log = KotlinLogging.logger {}

// 반다이남코코리아몰(bnkrmall.co.kr)에서 건프라 목록을 수집 — 프리미엄반다이 건프라 목록 페이지를 스크래핑해
// 등급/제품명/상태/판매가격/링크를 추출한 순서 그대로 반환(중복 제거/DB 비교는 하지 않음)
// 프리미엄반다이는 여러 등급이 섞여 있어 제품명 앞의 EG/HG/RG/MG/MGSD/MGEX/PG/RE/100 표기를 등급으로 파싱한다
// (그 외 표기는 건프라가 아닌 것으로 보고 건너뜀)
@Service
@Order(1)
class BnkrmallScraperService : OnSaleScraperService {
    override val sourceName = SOURCE_NAME

    override fun scrapeAll(): List<OnSaleProductDto> {
        val rows = scrapePremium()
        log.info { "bnkrmall: found ${rows.size} items" }
        return rows
    }

    // 프리미엄반다이 — 등급이 여러 개 섞여 있어 제품명 앞의 EG/HG/RG/MG/MGSD/MGEX/PG/RE/100 표기를 등급으로 분리
    private fun scrapePremium(): List<OnSaleProductDto> {
        val doc = fetchDoc(PREMIUM_URL)
        return doc.select("div.list a").mapNotNull { a ->
            val url = a.attr("abs:href").takeUnless { it.isBlank() } ?: return@mapNotNull null
            val rawName = a.selectFirst("div.text_box p.name")?.text()?.trim().orEmpty()
            val (grade, name) = splitGradeAndName(rawName) ?: return@mapNotNull null
            OnSaleProductDto(
                source = SOURCE_NAME,
                grade = grade,
                name = name,
                status = classifyStatus(a.selectFirst("div.info_area p.text")?.text()),
                price = parsePrice(a.selectFirst("div.text_box p.price")?.text()),
                url = url,
                imageUrl = extractImageUrl(a.selectFirst("div.area")?.attr("style")),
            )
        }
    }

    // "HG 지라인 라이트 아머 [프리미엄 반다이]" → grade="HG", name="지라인 라이트 아머 [프리미엄 반다이]"
    // "RE/100 ..." 처럼 축척이 붙은 표기는 GRADE_ALIASES 로 앱 등급값(RE)으로 바꾼다
    // 첫 단어가 GRADES 에 없으면(건프라 외 제품 등) 건너뜀
    // SD 계열(SD건담/SDW/레전드BB/BB전사 등)은 앞 표기가 등급 코드가 아니라 제품 라인명이므로 떼지 않고 원래 제품명을 그대로 사용
    private fun splitGradeAndName(rawName: String): Pair<String, String>? {
        if (rawName.isBlank()) return null
        if (SD_PATTERN.containsMatchIn(rawName)) return SD_GRADE to rawName
        val firstWord = rawName.substringBefore(' ')
        val grade = GRADE_ALIASES[firstWord] ?: firstWord
        if (grade !in GRADES) return null
        val rest = rawName.removePrefix(firstWord).trim()
        return grade to rest.ifBlank { rawName }
    }

    // info_area 텍스트에서 상태를 분류 — 판매중/품절 두 가지만 사용(예약·구매진행중·상시구매진행중 등은 모두 판매중으로 취급)
    private fun classifyStatus(text: String?): String {
        val t = text?.trim().orEmpty()
        return if (SOLD_OUT_KEYWORDS.any { t.contains(it) }) OnSaleProductDto.STATUS_SOLD_OUT else OnSaleProductDto.STATUS_ON_SALE
    }

    // "31,200원" → 31200
    private fun parsePrice(text: String?): BigDecimal? =
        text?.let { PRICE_DIGITS_PATTERN.find(it)?.value?.replace(",", "")?.toBigDecimalOrNull() }

    // style="background-image:url('//cdn.bnkrmall.co.kr/...')" 에서 이미지 URL 추출 — 프로토콜 생략(//) 표기는 https 로 보정
    private fun extractImageUrl(styleAttr: String?): String? {
        val raw = styleAttr?.let { BACKGROUND_IMAGE_PATTERN.find(it)?.groupValues?.get(1) }?.takeUnless { it.isBlank() }
        return raw?.let { if (it.startsWith("//")) "https:$it" else it }
    }

    private fun fetchDoc(url: String): Document {
        val request =
            HttpRequest
                .newBuilder(URI(url))
                .header(HttpHeaders.USER_AGENT, USER_AGENT)
                .header(HttpHeaders.ACCEPT, "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header(HttpHeaders.ACCEPT_LANGUAGE, "ko,en;q=0.9")
                .timeout(Duration.ofSeconds(20))
                .build()
        val response = HTTP_CLIENT.send(request, BodyHandlers.ofString())
        check(response.statusCode() == 200) { "bnkrmall fetch failed: HTTP ${response.statusCode()} from $url" }
        return Jsoup.parse(response.body(), url)
    }

    companion object {
        private const val SOURCE_NAME = "반다이남코코리아몰"

        private const val PREMIUM_URL = "https://www.bnkrmall.co.kr/premium/p_category.do?gun=Y"
        private const val USER_AGENT =
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"

        // SD 계열 제품명 — "SD건담 ...", "SD 건담월드 ..." 외에 SD 로 시작하지 않는 "레전드BB ...", "BB전사 ..." 도 SD 로 본다
        private const val SD_GRADE = "SD"
        private val SD_PATTERN = Regex("""^(SD|레전드\s*BB|BB\s*전사)""", RegexOption.IGNORE_CASE)

        // 제품명 앞 표기 → 앱 등급값 (프리미엄반다이 목록에서 사용)
        private val GRADE_ALIASES = mapOf("RE/100" to "RE")
        private val GRADES = setOf("EG", "HG", "RG", "MG", "MGSD", "MGEX", "PG") + GRADE_ALIASES.values

        private val PRICE_DIGITS_PATTERN = Regex("""[\d,]+""")
        private val BACKGROUND_IMAGE_PATTERN = Regex("""url\(['"]?([^'")]+)['"]?\)""")
        private val SOLD_OUT_KEYWORDS = listOf("SOLD OUT", "품절", "종료")

        private val HTTP_CLIENT: HttpClient =
            HttpClient
                .newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(10))
                .build()
    }
}
