package ai.antop.gunpla.manual.service

import ai.antop.gunpla.manual.dto.ManualFailedEventDto
import ai.antop.gunpla.manual.entity.ManualGrade
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Async
import org.springframework.stereotype.Service
import java.nio.file.Files

// 메뉴얼 등록 비동기 작업 — PDF 저장·정규화·썸네일 생성을 하나의 작업으로 처리하고 결과를 SSE 로 브로드캐스트한다
@Service
class ManualTaskService(
    private val manualService: ManualService,
    private val pdfJpxNormalizationService: PdfJpxNormalizationService,
    private val thumbnailService: ThumbnailService,
    private val manualSseService: ManualSseService,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Async("manualTaskExecutor")
    fun createManual(
        grade: ManualGrade,
        modelNumber: String,
        productName: String,
        pdfBytes: ByteArray?,
        pdfUrl: String?,
        pdfNumbers: List<String>?,
        link: String?,
    ) {
        log.info("[메뉴얼 등록] 시작. grade={}, modelNumber={}, productName={}", grade, modelNumber, productName)
        try {
            log.info("[1/5] PDF 파일 저장 시작")
            val pdfPath = manualService.savePdfFile(pdfBytes, pdfUrl, pdfNumbers)
            log.info("[1/5] PDF 파일 저장 완료. path={}", pdfPath)

            log.info("[2/5] JPX 이미지 검증/정규화 시작")
            val converted =
                try {
                    pdfJpxNormalizationService.normalize(pdfPath)
                } catch (e: Exception) {
                    Files.deleteIfExists(pdfPath)
                    throw e
                }
            log.info("[2/5] JPX 이미지 검증/정규화 완료. converted={}", converted)

            log.info("[3/5] 썸네일 렌더링 시작")
            val pageCount = thumbnailService.renderThumbnailFiles(pdfPath.toString())
            log.info("[3/5] 썸네일 렌더링 완료. pageCount={}", pageCount)

            log.info("[4/5] 메뉴얼 DB 저장 시작")
            val manual =
                manualService.saveManualRecord(grade, modelNumber, productName, pdfPath.fileName.toString(), pageCount, link)
            log.info("[4/5] 메뉴얼 DB 저장 완료. manualId={}, pageCount={}", manual.id, pageCount)

            log.info("[5/5] SSE 이벤트 발송. manualId={}", manual.id)
            manualSseService.sendToAll("manual-created", manual)
            log.info("[메뉴얼 등록] 완료. manualId={}", manual.id)
        } catch (e: Exception) {
            val message = e.message ?: "등록에 실패했습니다"
            log.error("[메뉴얼 등록] 실패. message={}", message, e)
            manualSseService.sendToAll("manual-failed", ManualFailedEventDto(message))
        }
    }
}
