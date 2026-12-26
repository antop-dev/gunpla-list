package ai.antop.gunpla.manual.service

import ai.antop.gunpla.common.config.AppProperties
import ai.antop.gunpla.common.exception.BadRequestException
import ai.antop.gunpla.common.exception.NotFoundException
import ai.antop.gunpla.common.shorty.UrlShortenerService
import ai.antop.gunpla.manual.dto.ManualSummaryDto
import ai.antop.gunpla.manual.dto.ManualUpdateRequestDto
import ai.antop.gunpla.manual.entity.Manual
import ai.antop.gunpla.manual.entity.ManualGrade
import ai.antop.gunpla.manual.event.ManualChangedEvent
import ai.antop.gunpla.manual.repository.ManualRepository
import jakarta.annotation.PostConstruct
import org.apache.pdfbox.io.MemoryUsageSetting
import org.apache.pdfbox.multipdf.PDFMergerUtility
import org.springframework.context.ApplicationEventPublisher
import org.springframework.core.io.FileSystemResource
import org.springframework.core.io.Resource
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.net.HttpURLConnection
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardCopyOption
import java.util.UUID

// 메뉴얼 CRUD 및 PDF 파일 처리
@Service
class ManualService(
    private val manualRepository: ManualRepository,
    private val appProperties: AppProperties,
    private val eventPublisher: ApplicationEventPublisher,
    private val urlShortenerService: UrlShortenerService,
    private val pdfPageRemovalService: PdfPageRemovalService,
) {
    private val uploadDir get() = appProperties.manual.uploadDir

    // 애플리케이션 시작 시 PDF 업로드 디렉터리가 없으면 생성
    @PostConstruct
    fun init() {
        Files.createDirectories(Paths.get(uploadDir))
    }

    // 메뉴얼 목록 — q 가 있으면 등급명·형식번호·제품명으로 필터링 (대소문자 무시), onlyPublished=true 이면 공개 메뉴얼만
    @Transactional(readOnly = true)
    fun getAllManuals(
        q: String? = null,
        onlyPublished: Boolean = false,
    ): List<ManualSummaryDto> {
        val all = manualRepository.findAllByOrderByIdDesc()
        val base = if (onlyPublished) all.filter { it.published } else all
        if (q.isNullOrBlank()) {
            return base.map { it.toSummary() }
        }
        return base
            .filter { m ->
                m.grade.name.contains(q, ignoreCase = true) ||
                    m.modelNumber.contains(q, ignoreCase = true) ||
                    m.productName.contains(q, ignoreCase = true)
            }.map { it.toSummary() }
    }

    // 관리자 목록 검색 (미공개 포함) — 각 조건은 null·빈 값이면 무시하고, 형식번호·제품명은 부분 일치(대소문자 무시)
    @Transactional(readOnly = true)
    fun searchManuals(
        grade: ManualGrade?,
        published: Boolean?,
        modelNumber: String?,
        productName: String?,
    ): List<ManualSummaryDto> =
        manualRepository
            .findAllByOrderByIdDesc()
            .filter { m ->
                (grade == null || m.grade == grade) &&
                    (published == null || m.published == published) &&
                    (modelNumber.isNullOrBlank() || m.modelNumber.contains(modelNumber.trim(), ignoreCase = true)) &&
                    (productName.isNullOrBlank() || m.productName.contains(productName.trim(), ignoreCase = true))
            }.map { it.toSummary() }

    // 제품 화면에서 연결된 메뉴얼 정보를 조합할 때 사용 — 없는 id 는 결과에서 빠진다
    @Transactional(readOnly = true)
    fun getSummariesByIds(ids: Collection<String>): List<ManualSummaryDto> {
        if (ids.isEmpty()) {
            return emptyList()
        }
        return manualRepository.findAllByIdIn(ids).map { it.toSummary() }
    }

    // 공개 여부 설정 — 공개로 바뀌면 캐시를 무효화한다
    @Transactional
    fun updatePublished(
        manualId: String,
        published: Boolean,
    ) {
        val manual = getManualEntity(manualId)
        manual.published = published
        if (manual.published) {
            eventPublisher.publishEvent(ManualChangedEvent(manualId))
        }
    }

    // PDF 를 디스크에만 저장하고 경로를 반환 (DB 레코드는 만들지 않는다)
    fun savePdfFile(
        pdfBytes: ByteArray?,
        pdfUrl: String?,
        pdfNumbers: List<String>? = null,
    ): Path {
        val dest = Paths.get(uploadDir, "${UUID.randomUUID()}.pdf").toAbsolutePath()
        when {
            pdfBytes?.isNotEmpty() == true -> Files.write(dest, pdfBytes)
            !pdfUrl.isNullOrBlank() -> downloadFromUrl(pdfUrl, dest)
            !pdfNumbers.isNullOrEmpty() -> downloadAndMergeByNumbers(pdfNumbers, dest)
            else -> throw BadRequestException("PDF 파일 또는 URL을 입력해주세요")
        }
        return dest
    }

    // 메뉴얼 레코드 저장 — PDF 파일은 이미 디스크에 있어야 한다
    @Transactional
    fun saveManualRecord(
        grade: ManualGrade,
        modelNumber: String,
        productName: String,
        pdfPath: String,
        pageCount: Int,
        link: String?,
    ): ManualSummaryDto {
        val manual =
            Manual(
                grade = grade,
                modelNumber = modelNumber,
                productName = productName,
                pdfPath = pdfPath,
                pageCount = pageCount,
                fileSize = pdfFileSize(pdfPath),
                link = urlShortenerService.shorten(link),
            )
        return manualRepository.save(manual).toSummary()
    }

    // URL 에서 PDF 를 내려받아 dest 에 저장 — HTTP 오류는 400
    private fun downloadFromUrl(
        url: String,
        dest: Path,
    ) {
        val conn =
            try {
                URI(url).toURL().openConnection() as HttpURLConnection
            } catch (_: Exception) {
                throw BadRequestException("유효하지 않은 URL입니다")
            }
        try {
            conn.connect()
            val code = conn.responseCode
            if (code == 404) {
                throw BadRequestException("PDF URL이 존재하지 않습니다 (404)")
            }
            if (code !in 200..299) {
                throw BadRequestException("PDF 다운로드 실패 (HTTP $code)")
            }
            conn.inputStream.use { Files.copy(it, dest) }
        } catch (e: BadRequestException) {
            throw e
        } catch (_: Exception) {
            throw BadRequestException("PDF 다운로드 중 오류가 발생했습니다")
        } finally {
            conn.disconnect()
        }
    }

    // 번호 목록으로 반다이 하비 메뉴얼 PDF 를 각각 내려받아 하나로 병합한 뒤 dest 에 저장
    private fun downloadAndMergeByNumbers(
        numbers: List<String>,
        dest: Path,
    ) {
        val invalid = numbers.firstOrNull { !MANUAL_NUMBER_REGEX.matches(it) }
        if (invalid != null) {
            throw BadRequestException("$invalid: 번호는 숫자와 '_'만 입력할 수 있습니다")
        }
        val tempFiles = numbers.map { Files.createTempFile("manual-pdf-", ".pdf") }
        try {
            numbers.zip(tempFiles).forEach { (number, tempFile) -> downloadPdfByNumber(number, tempFile) }
            val merger = PDFMergerUtility()
            tempFiles.forEach { merger.addSource(it.toFile()) }
            merger.destinationFileName = dest.toString()
            merger.mergeDocuments(MemoryUsageSetting.setupTempFileOnly().streamCache)
        } finally {
            tempFiles.forEach { Files.deleteIfExists(it) }
        }
    }

    // 반다이 하비 메뉴얼 사이트에서 번호에 해당하는 PDF 를 내려받는다 — 실제 PDF 가 아니면(존재하지 않는 번호) 400
    private fun downloadPdfByNumber(
        number: String,
        dest: Path,
    ) {
        val url = "$BANDAI_MANUAL_PDF_URL/$number.pdf"
        val conn =
            try {
                URI(url).toURL().openConnection() as HttpURLConnection
            } catch (_: Exception) {
                throw BadRequestException("$number: 유효하지 않은 번호입니다")
            }
        try {
            conn.connect()
            val code = conn.responseCode
            if (code !in 200..299) {
                throw BadRequestException("$number: PDF를 찾을 수 없습니다 (HTTP $code)")
            }
            conn.inputStream.use { Files.copy(it, dest, StandardCopyOption.REPLACE_EXISTING) }
        } catch (e: BadRequestException) {
            throw e
        } catch (_: Exception) {
            throw BadRequestException("$number: PDF 다운로드 중 오류가 발생했습니다")
        } finally {
            conn.disconnect()
        }
        if (!isPdfFile(dest)) {
            throw BadRequestException("$number: 존재하지 않는 메뉴얼 번호입니다")
        }
    }

    // 파일 앞부분의 매직 바이트(%PDF-)로 실제 PDF 여부를 판별 — 존재하지 않는 번호는 HTML 안내 페이지가 200 으로 내려온다
    private fun isPdfFile(path: Path): Boolean {
        val header = ByteArray(PDF_MAGIC.size)
        val read = Files.newInputStream(path).use { it.read(header) }
        return read == PDF_MAGIC.size && header.contentEquals(PDF_MAGIC)
    }

    // PDF 에서 지정한 페이지들을 삭제하고 페이지 수·파일 크기를 반영한 요약을 반환 (썸네일·데칼 동기화는 AdminManualService 담당)
    @Transactional
    fun deletePdfPages(
        manualId: String,
        pages: List<Int>,
    ): ManualSummaryDto {
        val manual = getManualEntity(manualId)
        val pdfPath = Paths.get(uploadDir, manual.pdfPath).toAbsolutePath()
        manual.pageCount = pdfPageRemovalService.removePages(pdfPath, pages)
        manual.fileSize = pdfFileSize(manual.pdfPath)
        // PDF·썸네일 파일이 실제로 바뀌었으므로 버전을 올려 브라우저 캐시를 무효화한다
        manual.resourceVersion++
        return manual.toSummary()
    }

    private fun pdfFileSize(pdfPath: String): Long = Files.size(Paths.get(uploadDir, pdfPath))

    // 메뉴얼 레코드와 PDF 파일 삭제 (썸네일 삭제는 AdminManualService 담당)
    @Transactional
    fun deleteManual(manualId: String) {
        val manual = getManualEntity(manualId)
        Files.deleteIfExists(Paths.get(uploadDir, manual.pdfPath))
        manualRepository.delete(manual)
    }

    // PDF 파일 리소스 — 파일이 없으면 404
    @Transactional(readOnly = true)
    fun getPdfResource(manualId: String): Resource {
        val manual = getManualEntity(manualId)
        val path = Paths.get(uploadDir, manual.pdfPath)
        if (!Files.exists(path)) {
            throw NotFoundException("PDF 파일이 없습니다")
        }
        return FileSystemResource(path)
    }

    // 다운로드용 PDF 파일명 "[등급] 형식번호 제품명.pdf" — 파일명에 쓸 수 없는 문자는 _ 로 바꾼다
    @Transactional(readOnly = true)
    fun getPdfFileName(manualId: String): String {
        val manual = getManualEntity(manualId)
        val name =
            "[${manual.grade.label}] ${manual.modelNumber} ${manual.productName}"
                .replace(Regex("\\s+"), " ")
                .trim()
                .replace(Regex("""[\\/:*?"<>|]"""), "_")
        return "$name.pdf"
    }

    // 메뉴얼 정보 수정 — 링크가 바뀌면 짧은 URL 로 저장하고, 비우면 제거한다
    @Transactional
    fun updateManual(
        manualId: String,
        request: ManualUpdateRequestDto,
    ): ManualSummaryDto {
        val newLink = request.link?.trim()?.takeIf { it.isNotEmpty() }
        if (newLink != null && !newLink.startsWith("https://")) {
            throw BadRequestException("링크는 https://로 시작해야 합니다.")
        }
        val manual = getManualEntity(manualId)
        manual.grade = request.grade
        manual.modelNumber = request.modelNumber
        manual.productName = request.productName
        if (newLink != manual.link) {
            manual.link = urlShortenerService.shorten(newLink)
        }
        return manual.toSummary()
    }

    // 서비스 간 호출용 엔티티 단건 조회 — 없으면 404
    @Transactional(readOnly = true)
    fun getManualEntity(manualId: String): Manual =
        manualRepository.findById(manualId).orElseThrow { NotFoundException("메뉴얼을 찾을 수 없습니다: $manualId") }

    @Transactional(readOnly = true)
    fun findManualEntity(manualId: String): Manual? = manualRepository.findById(manualId).orElse(null)

    private fun Manual.toSummary() =
        ManualSummaryDto(
            id = id,
            grade = grade,
            modelNumber = modelNumber,
            productName = productName,
            pageCount = pageCount,
            fileSize = fileSize,
            link = link,
            published = published,
            resourceVersion = resourceVersion,
            createdAt = createdAt,
            updatedAt = updatedAt,
        )

    companion object {
        private const val BANDAI_MANUAL_PDF_URL = "https://manual.bandai-hobby.net/pdf"
        private val MANUAL_NUMBER_REGEX = Regex("^[0-9_]+$")
        private val PDF_MAGIC = "%PDF-".toByteArray()
    }
}
