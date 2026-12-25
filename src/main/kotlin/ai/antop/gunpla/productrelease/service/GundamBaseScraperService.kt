package ai.antop.gunpla.productrelease.service

import io.github.oshai.kotlinlogging.KotlinLogging
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.springframework.http.HttpHeaders
import org.springframework.stereotype.Service
import java.math.BigDecimal
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse.BodyHandlers
import java.text.Normalizer
import java.time.Duration
import java.util.concurrent.Callable
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

private val log = KotlinLogging.logger {}

// THE GUNDAM BASE(gundam-base.net, 일본 건담베이스) 상품 목록에서 등급별 상품을 수집 — 페이지네이션 전체를 병렬로 순회
// 목록은 페이지당 24개이고 "商品一覧 全N件" 의 전체 건수로 페이지 수를 계산한다
// (마지막 페이지를 넘는 paging 값을 주면 빈 목록이 아니라 다른 제품이 나오므로 반드시 전체 건수 기준으로 끊어야 함)
// 같은 페이지에 다른 추천 영역도 있어 div.itemresultCol 안의 li[id^=gbsitem] 만 상품으로 본다
// 일본어 이름만 제공하므로 gunpla.fyi 와 같이 nameKo 는 빈 문자열, nameJp 에 등급/스케일을 뗀 이름을 담는다
// 발매일은 "2026年12月26日" 또는 "2026年3月発売" 형식, 가격은 "価格:6,930円(税込)"(엔화, 세금 포함)
// 이미지는 CloudFront 서명 URL(약 5분 후 만료, 서명 없이는 403)이라 조회 직후에만 열린다
@Service
class GundamBaseScraperService : ProductScraperService {
    override fun scrapeAll(): List<ScrapedProductRow> {
        val firstDoc = fetchDoc(listUrl(1))
        val firstRows = parseRows(firstDoc)
        val totalPages = totalPages(firstDoc)
        if (totalPages <= 1) {
            log.info { "gundam base: found ${firstRows.size} graded items" }
            return firstRows
        }

        val executor: ExecutorService = Executors.newFixedThreadPool(FETCH_CONCURRENCY)
        val rows =
            try {
                val restRows =
                    (2..totalPages)
                        .map { page -> executor.submit(Callable { parseRows(fetchDoc(listUrl(page))) }) }
                        .flatMap { it.get() }
                (firstRows + restRows).distinctBy { it.sourceUrl }
            } finally {
                executor.shutdown()
            }
        log.info { "gundam base: found ${rows.size} graded items across $totalPages pages" }
        return rows
    }

    // "商品一覧 全431件" → ceil(431 / 24) = 18
    private fun totalPages(doc: Document): Int {
        val totalCount =
            TOTAL_COUNT_PATTERN
                .find(doc.selectFirst("p.result")?.text().orEmpty())
                ?.groupValues
                ?.get(1)
                ?.replace(",", "")
                ?.toIntOrNull() ?: return 1
        return ((totalCount + PAGE_SIZE - 1) / PAGE_SIZE).coerceAtLeast(1)
    }

    private fun parseRows(doc: Document): List<ScrapedProductRow> =
        doc.select("div.itemresultCol li[id^=gbsitem]").mapNotNull { li ->
            val a = li.selectFirst("a[href]") ?: return@mapNotNull null
            val url = a.attr("abs:href").takeUnless { it.isBlank() } ?: return@mapNotNull null
            val rawName = a.selectFirst("p.name")?.text().orEmpty()
            val (grade, name) = splitGradeAndName(rawName) ?: return@mapNotNull null
            ScrapedProductRow(
                grade = grade,
                source = SOURCE_NAME,
                nameKo = "",
                nameJp = name,
                modelNumber = null,
                dateText = parseDate(a.selectFirst("p.date")?.text()),
                series = null,
                sourceUrl = url,
                imageUrl = a.selectFirst("img.itemphoto")?.attr("abs:src")?.takeUnless { it.isBlank() },
                price = parsePrice(a.select("div.specWrap p").map { it.text().trim() }),
            )
        }

    // "MG 1/100 ガンダムベース限定 ガンダムヴィダール [クリアカラー]" → grade="MG", name="ガンダムベース限定 ガンダムヴィダール [クリアカラー]"
    // 전각 표기("ＭＧ")도 있어 NFKC 로 반각 정규화한 뒤 판정한다
    // 첫 단어가 MGSD/MGEX 면 그대로, RE/100 이면 RE, 그 외에는 앞 두 글자(HGUC/HGBD → HG 등)가 등급이어야 인정
    // (ENTRY GRADE/FULL MECHANICS/굿즈/과자 등은 건너뜀) 등급 다음의 축척 표기(1/144, 1/100, 1/60)는 제품명에서 제외
    private fun splitGradeAndName(rawName: String): Pair<String, String>? {
        val normalized = Normalizer.normalize(rawName, Normalizer.Form.NFKC).trim()
        if (normalized.isBlank()) return null
        val firstWord = normalized.substringBefore(' ')
        val upperFirstWord = firstWord.uppercase()
        val grade =
            GRADE_ALIASES[upperFirstWord]
                ?: if (upperFirstWord in EXACT_GRADES) upperFirstWord else upperFirstWord.take(2)
        if (grade !in GRADES) return null
        val rest = normalized.removePrefix(firstWord).trim()
        val scale = SCALES.find { rest.startsWith("$it ") || rest == it }
        val withoutScale = scale?.let { rest.removePrefix(it).trim() } ?: rest
        return grade to withoutScale.ifBlank { normalized }
    }

    // "発売日: 2026年12月26日" / "発売日: 2026年3月発売" → "2026.12" / "2026.3" (ProductReleaseService 의 파싱 형식에 맞춤)
    private fun parseDate(text: String?): String? {
        val match = text?.let { DATE_PATTERN.find(it) } ?: return null
        val (year, month) = match.destructured
        return "$year.${month.toInt()}"
    }

    // "価格:6,930円(税込)" → 6930 (엔화 금액)
    private fun parsePrice(specTexts: List<String>): BigDecimal? =
        specTexts
            .firstOrNull { it.startsWith(PRICE_LABEL) }
            ?.let { PRICE_DIGITS_PATTERN.find(it)?.value?.replace(",", "")?.toBigDecimalOrNull() }

    private fun listUrl(page: Int): String = "$LIST_URL?paging=$page"

    private fun fetchDoc(url: String): Document {
        val request =
            HttpRequest
                .newBuilder(URI(url))
                .header(HttpHeaders.USER_AGENT, USER_AGENT)
                .header(HttpHeaders.ACCEPT, "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header(HttpHeaders.ACCEPT_LANGUAGE, "ja,en;q=0.9")
                .timeout(Duration.ofSeconds(20))
                .build()
        val response = HTTP_CLIENT.send(request, BodyHandlers.ofString())
        check(response.statusCode() == 200) { "gundam base fetch failed: HTTP ${response.statusCode()} from $url" }
        return Jsoup.parse(response.body(), url)
    }

    companion object {
        private const val SOURCE_NAME = "건담베이스"
        private const val LIST_URL = "https://www.gundam-base.net/products/index.php"
        private const val PAGE_SIZE = 24
        private const val FETCH_CONCURRENCY = 4
        private const val USER_AGENT =
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"

        // 앞 두 글자만 떼면 MG 가 되어버리는 MG 계열 파생 등급 — 첫 단어 완전 일치로 먼저 판정해야 함
        private val EXACT_GRADES = setOf("MGSD", "MGEX")

        // 제품명 첫 단어가 축척까지 붙은 형태로 나오는 등급 — 첫 단어 전체를 앱 등급값으로 바꿔서 사용
        private val GRADE_ALIASES = mapOf("RE/100" to "RE")
        private val GRADES = setOf("HG", "RG", "MG", "PG") + EXACT_GRADES + GRADE_ALIASES.values
        private val SCALES = setOf("1/144", "1/100", "1/60")

        private const val PRICE_LABEL = "価格"
        private val TOTAL_COUNT_PATTERN = Regex("""全\s*([\d,]+)\s*件""")
        private val DATE_PATTERN = Regex("""(\d{4})年\s*(\d{1,2})月""")
        private val PRICE_DIGITS_PATTERN = Regex("""[\d,]+""")

        private val HTTP_CLIENT: HttpClient =
            HttpClient
                .newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(10))
                .build()
    }
}
