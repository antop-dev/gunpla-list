package ai.antop.gunpla.manual.service

import ai.antop.gunpla.common.cache.CacheName
import ai.antop.gunpla.common.exception.ForbiddenException
import ai.antop.gunpla.common.exception.NotFoundException
import ai.antop.gunpla.manual.dto.ManualAssemblyDto
import ai.antop.gunpla.manual.dto.ManualSummaryDto
import org.springframework.cache.annotation.Cacheable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

// 메뉴얼·데칼·썸네일을 조합해 응답 DTO 를 만드는 조회 전용 서비스
@Service
class ManualAssemblyService(
    private val manualService: ManualService,
    private val decalService: DecalService,
) {
    // 메뉴얼 요약 목록 — onlyPublished=true 이면 공개 메뉴얼만
    @Transactional(readOnly = true)
    fun getManuals(
        q: String? = null,
        onlyPublished: Boolean = true,
    ): List<ManualSummaryDto> = manualService.getAllManuals(q, onlyPublished)

    // 메뉴얼 단건 조회 (데칼·썸네일 포함)
    // useCache=true(사용자)이면 캐시를 쓰고, false(관리자)이면 항상 DB 를 조회한다
    // onlyPublished=true 이면 없는 메뉴얼은 404, 비공개 메뉴얼은 403
    @Cacheable(cacheNames = [CacheName.MANUAL], key = "#manualId", condition = "#useCache")
    @Transactional(readOnly = true)
    fun getManual(
        manualId: String,
        onlyPublished: Boolean = false,
        useCache: Boolean = true,
    ): ManualAssemblyDto {
        val manual = manualService.findManualEntity(manualId) ?: throw NotFoundException("메뉴얼을 찾을 수 없습니다: $manualId")
        if (onlyPublished && !manual.published) {
            throw ForbiddenException("준비 중인 메뉴얼입니다")
        }
        // PDF·썸네일은 365일 캐시로 서빙되므로 파일이 바뀌면 버전 값으로 브라우저 캐시를 무효화한다
        val version = manual.resourceVersion
        return ManualAssemblyDto(
            id = manual.id,
            grade = manual.grade,
            modelNumber = manual.modelNumber,
            productName = manual.productName,
            published = manual.published,
            decals = decalService.getDecalsByManualId(manual.id),
            thumbnails = (1..manual.pageCount).map { "/resource/${manual.id}/thumbnails/$it?v=$version" },
            link = manual.link,
            version = version,
        )
    }
}
