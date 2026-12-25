package ai.antop.gunpla.manual.controller

import ai.antop.gunpla.manual.dto.DecalColorRecognizeResponseDto
import ai.antop.gunpla.manual.dto.DecalCreateRequestDto
import ai.antop.gunpla.manual.dto.DecalItemDto
import ai.antop.gunpla.manual.dto.DecalRecognizeRequestDto
import ai.antop.gunpla.manual.dto.DecalRecognizeResponseDto
import ai.antop.gunpla.manual.dto.DecalUpdateRequestDto
import ai.antop.gunpla.manual.dto.DetectedDecalDto
import ai.antop.gunpla.manual.dto.ManualAssemblyDto
import ai.antop.gunpla.manual.dto.ManualPageDeleteRequestDto
import ai.antop.gunpla.manual.dto.ManualSummaryDto
import ai.antop.gunpla.manual.dto.ManualUpdateRequestDto
import ai.antop.gunpla.manual.entity.ManualGrade
import ai.antop.gunpla.manual.service.AdminManualService
import ai.antop.gunpla.manual.service.ManualSseService
import ai.antop.gunpla.manual.service.ManualTaskService
import org.springframework.core.io.Resource
import org.springframework.http.ContentDisposition
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter
import java.nio.charset.StandardCharsets
import java.util.Base64

// 메뉴얼 관리 API — /api/admin/** (어드민 필터체인, ROLE_ADMIN 필요)
@RestController
@RequestMapping("/api/admin")
class AdminManualController(
    private val adminManualService: AdminManualService,
    private val manualSseService: ManualSseService,
    private val manualTaskService: ManualTaskService,
) {
    // SSE 연결 — 메뉴얼 등록 결과를 실시간으로 받는다
    @GetMapping("/manuals/sse", produces = [MediaType.TEXT_EVENT_STREAM_VALUE])
    fun sse(): SseEmitter = manualSseService.connect()

    // 메뉴얼 목록 — 등급·게시여부·형식번호·제품명 조건은 서버에서 필터링한다
    @GetMapping("/manuals")
    fun list(
        @RequestParam(required = false) grade: ManualGrade?,
        @RequestParam(required = false) published: Boolean?,
        @RequestParam(required = false) modelNumber: String?,
        @RequestParam(required = false) productName: String?,
    ): List<ManualSummaryDto> = adminManualService.searchManuals(grade, published, modelNumber, productName)

    // 메뉴얼 등록 — 요청을 받으면 바로 202 를 반환하고, PDF 저장·썸네일 생성은 비동기로 진행해 결과를 SSE 로 알린다
    @PostMapping("/manuals", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @ResponseStatus(HttpStatus.ACCEPTED)
    fun create(
        @RequestParam grade: ManualGrade,
        @RequestParam modelNumber: String,
        @RequestParam productName: String,
        @RequestParam("pdf", required = false) pdf: MultipartFile?,
        @RequestParam("pdfUrl", required = false) pdfUrl: String?,
        @RequestParam("pdfNumbers", required = false) pdfNumbers: List<String>?,
        @RequestParam(required = false) link: String?,
    ) {
        val pdfBytes = pdf?.takeIf { !it.isEmpty }?.bytes
        manualTaskService.createManual(grade, modelNumber, productName, pdfBytes, pdfUrl, pdfNumbers, link)
    }

    // 메뉴얼 정보 수정 — 링크는 짧은 URL 로 저장되므로 저장된 결과를 응답한다
    @PutMapping("/manuals/{manualId}")
    fun update(
        @PathVariable manualId: String,
        @RequestBody request: ManualUpdateRequestDto,
    ): ManualSummaryDto = adminManualService.updateManual(manualId, request)

    // 메뉴얼 단건 조회 (미공개 포함)
    @GetMapping("/manuals/{manualId}")
    fun get(
        @PathVariable manualId: String,
    ): ManualAssemblyDto = adminManualService.getManual(manualId)

    // PDF 다운로드 — 브라우저는 Content-Disposition 의 filename 을 <a download> 보다 우선하므로 여기서 "[등급] 형식번호 제품명.pdf" 로 지정한다
    @GetMapping("/manuals/{manualId}/download")
    fun download(
        @PathVariable manualId: String,
    ): ResponseEntity<Resource> {
        val disposition =
            ContentDisposition
                .builder("attachment")
                .filename(adminManualService.getPdfFileName(manualId), StandardCharsets.UTF_8)
                .build()
        return ResponseEntity
            .ok()
            .contentType(MediaType.APPLICATION_PDF)
            .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
            .body(adminManualService.getPdfResource(manualId))
    }

    // 게시 여부 설정
    @PatchMapping("/manuals/{manualId}/published")
    fun updatePublished(
        @PathVariable manualId: String,
        @RequestParam published: Boolean,
    ) = adminManualService.updatePublished(manualId, published)

    // 메뉴얼 삭제 (데칼·PDF·썸네일·제품 연결 함께 제거)
    @DeleteMapping("/manuals/{manualId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(
        @PathVariable manualId: String,
    ) = adminManualService.deleteManual(manualId)

    // 선택한 페이지 삭제 — PDF·썸네일·데칼을 함께 정리하고 미게시로 전환한 뒤 갱신된 요약을 반환한다
    @DeleteMapping("/manuals/{manualId}/pages")
    fun deletePages(
        @PathVariable manualId: String,
        @RequestBody request: ManualPageDeleteRequestDto,
    ): ManualSummaryDto = adminManualService.deleteManualPages(manualId, request.pages)

    // 데칼 여러 개 등록 — 요청 순서대로 등록된 데칼을 반환한다
    @PostMapping("/manuals/{manualId}/decals")
    @ResponseStatus(HttpStatus.CREATED)
    fun addDecals(
        @PathVariable manualId: String,
        @RequestBody requests: List<DecalCreateRequestDto>,
    ): List<DecalItemDto> = adminManualService.addDecals(manualId, requests)

    // 데칼 여러 개 수정 (번호·색상·도형) — 요청 순서대로 수정된 데칼을 반환한다
    @PutMapping("/decals")
    fun updateDecals(
        @RequestBody requests: List<DecalUpdateRequestDto>,
    ): List<DecalItemDto> = adminManualService.updateDecals(requests)

    @DeleteMapping("/decals/{decalId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun deleteDecal(
        @PathVariable decalId: String,
    ) = adminManualService.deleteDecal(decalId)

    // 많이 사용된 일본어 문자 상위 20개 (1~10위: 굵은 빨강, 11~20위: 빨강)
    @GetMapping("/decals/japanese-usage/top20")
    fun getJapaneseTop20(): List<String> = adminManualService.getJapaneseTop20()

    // AI(GPT-4o mini)로 크롭 이미지에서 데칼 번호 인식
    @PostMapping("/manuals/{manualId}/recognize")
    fun recognize(
        @PathVariable manualId: String,
        @RequestBody request: DecalRecognizeRequestDto,
    ): DecalRecognizeResponseDto {
        val character = adminManualService.recognizeDecalNumber(Base64.getDecoder().decode(request.image))
        return DecalRecognizeResponseDto(character != null, character)
    }

    // ONNX 모델로 크롭 이미지에서 데칼 번호·모양 인식
    @PostMapping("/manuals/{manualId}/recognize-onnx")
    fun recognizeOnnx(
        @PathVariable manualId: String,
        @RequestBody request: DecalRecognizeRequestDto,
    ): DecalRecognizeResponseDto {
        val result = adminManualService.recognizeDecalOnnx(Base64.getDecoder().decode(request.image))
        return DecalRecognizeResponseDto(result?.number != null, result?.number, result?.shape)
    }

    // ONNX 탐지 모델로 페이지 이미지에서 데칼 위치 탐지
    @PostMapping("/manuals/{manualId}/detect-decals")
    fun detectDecals(
        @PathVariable manualId: String,
        @RequestBody request: DecalRecognizeRequestDto,
    ): List<DetectedDecalDto> = adminManualService.detectDecals(Base64.getDecoder().decode(request.image))

    // AI(GPT-4o mini)로 크롭 이미지에서 데칼 주요 색상 인식
    @PostMapping("/manuals/{manualId}/recognize-color")
    fun recognizeColor(
        @PathVariable manualId: String,
        @RequestBody request: DecalRecognizeRequestDto,
    ): DecalColorRecognizeResponseDto {
        val hex = adminManualService.recognizeDecalColor(Base64.getDecoder().decode(request.image))
        return DecalColorRecognizeResponseDto(hex != null, hex)
    }
}
