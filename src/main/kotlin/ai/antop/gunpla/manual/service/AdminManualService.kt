package ai.antop.gunpla.manual.service

import ai.antop.gunpla.common.exception.BadRequestException
import ai.antop.gunpla.manual.dto.DecalCreateRequestDto
import ai.antop.gunpla.manual.dto.DecalItemDto
import ai.antop.gunpla.manual.dto.DecalOnnxResultDto
import ai.antop.gunpla.manual.dto.DecalUpdateRequestDto
import ai.antop.gunpla.manual.dto.DetectedDecalDto
import ai.antop.gunpla.manual.dto.ManualAssemblyDto
import ai.antop.gunpla.manual.dto.ManualSummaryDto
import ai.antop.gunpla.manual.dto.ManualUpdateRequestDto
import ai.antop.gunpla.manual.entity.ManualGrade
import ai.antop.gunpla.manual.event.ManualChangedEvent
import ai.antop.gunpla.product.service.ProductManualService
import org.springframework.context.ApplicationEventPublisher
import org.springframework.core.io.Resource
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

// 관리자 메뉴얼 관리 — 메뉴얼·데칼·썸네일 CRUD 와 AI/ONNX 인식을 조율한다
@Service
class AdminManualService(
    private val manualAssemblyService: ManualAssemblyService,
    private val manualService: ManualService,
    private val decalService: DecalService,
    private val thumbnailService: ThumbnailService,
    private val openAiService: OpenAiService,
    private val onnxDecalService: OnnxDecalService,
    private val onnxDetectService: OnnxDetectService,
    private val productManualService: ProductManualService,
    private val eventPublisher: ApplicationEventPublisher,
) {
    // 메뉴얼 목록 검색 (미공개 포함) — 각 조건은 null·빈 값이면 무시
    @Transactional(readOnly = true)
    fun searchManuals(
        grade: ManualGrade?,
        published: Boolean?,
        modelNumber: String?,
        productName: String?,
    ): List<ManualSummaryDto> = manualService.searchManuals(grade, published, modelNumber, productName)

    fun getPdfResource(manualId: String): Resource = manualService.getPdfResource(manualId)

    fun getPdfFileName(manualId: String): String = manualService.getPdfFileName(manualId)

    // 메뉴얼 단건 조회 (미공개 포함, 캐시 미적용)
    @Transactional(readOnly = true)
    fun getManual(manualId: String): ManualAssemblyDto =
        manualAssemblyService.getManual(manualId = manualId, onlyPublished = false, useCache = false)

    // 메뉴얼 정보 수정 — 링크는 짧은 URL 로 저장되므로 저장된 결과를 반환한다
    @Transactional
    fun updateManual(
        manualId: String,
        request: ManualUpdateRequestDto,
    ): ManualSummaryDto {
        val summary = manualService.updateManual(manualId, request)
        eventPublisher.publishEvent(ManualChangedEvent(manualId))
        return summary
    }

    @Transactional
    fun updatePublished(
        manualId: String,
        published: Boolean,
    ) {
        manualService.updatePublished(manualId, published)
    }

    // 메뉴얼 삭제 — 데칼·썸네일·PDF·제품 연결을 함께 정리한다
    @Transactional
    fun deleteManual(manualId: String) {
        decalService.deleteDecals(manualId)
        thumbnailService.deleteThumbnails(manualId)
        productManualService.deleteByManualId(manualId)
        manualService.deleteManual(manualId)
        eventPublisher.publishEvent(ManualChangedEvent(manualId))
    }

    // 선택한 페이지 삭제 — 메뉴얼을 미게시로 전환한 뒤 썸네일·데칼·PDF 를 순서대로 정리한다
    // 썸네일 정리는 pageCount 가 갱신되기 전의 페이지 수를 써야 하므로 PDF 편집보다 먼저 수행한다
    @Transactional
    fun deleteManualPages(
        manualId: String,
        pages: List<Int>,
    ): ManualSummaryDto {
        val manual = manualService.getManualEntity(manualId)
        val targets = pages.distinct().sorted()
        if (targets.isEmpty()) {
            throw BadRequestException("삭제할 페이지를 선택해주세요")
        }
        if (targets.any { it !in 1..manual.pageCount }) {
            throw BadRequestException("존재하지 않는 페이지입니다")
        }
        if (targets.size >= manual.pageCount) {
            throw BadRequestException("모든 페이지를 삭제할 수 없습니다")
        }

        manual.published = false
        thumbnailService.deletePageThumbnails(manual.pdfPath, manual.pageCount, targets)
        decalService.deleteDecalsByPages(manualId, targets)
        val summary = manualService.deletePdfPages(manualId, targets)
        eventPublisher.publishEvent(ManualChangedEvent(manualId))
        return summary
    }

    fun addDecals(
        manualId: String,
        requests: List<DecalCreateRequestDto>,
    ): List<DecalItemDto> = decalService.addDecals(manualId, requests)

    fun updateDecals(requests: List<DecalUpdateRequestDto>): List<DecalItemDto> = decalService.updateDecals(requests)

    fun deleteDecal(decalId: String) {
        decalService.deleteDecal(decalId)
    }

    fun getJapaneseTop20(): List<String> = decalService.getJapaneseTop20()

    // GPT-4o mini 로 크롭 이미지에서 데칼 번호 인식 — 실패 또는 형식 불일치면 null
    fun recognizeDecalNumber(imageBytes: ByteArray): String? = openAiService.recognizeDecalNumber(imageBytes)

    // ONNX 분류 모델로 크롭 이미지에서 데칼 번호·모양 인식 — 모델 미로드 또는 실패면 null
    fun recognizeDecalOnnx(imageBytes: ByteArray): DecalOnnxResultDto? = onnxDecalService.recognizeDecal(imageBytes)

    // ONNX 탐지 모델로 페이지 이미지에서 데칼 위치 탐지 — 모델 미로드 또는 실패면 빈 목록
    fun detectDecals(imageBytes: ByteArray): List<DetectedDecalDto> = onnxDetectService.detect(imageBytes)

    // GPT-4o mini 로 크롭 이미지에서 주요 색상(HEX) 인식 — 실패면 null
    fun recognizeDecalColor(imageBytes: ByteArray): String? = openAiService.recognizeDecalColor(imageBytes)

    fun hasAi(): Boolean = openAiService.isAvailable

    fun hasOnnx(): Boolean = onnxDecalService.isAvailable

    fun hasOnnxDetect(): Boolean = onnxDetectService.isAvailable
}
