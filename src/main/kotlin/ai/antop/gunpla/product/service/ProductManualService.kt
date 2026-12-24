package ai.antop.gunpla.product.service

import ai.antop.gunpla.common.exception.BadRequestException
import ai.antop.gunpla.manual.service.ManualService
import ai.antop.gunpla.product.dto.ProductManualDto
import ai.antop.gunpla.product.entity.ProductManual
import ai.antop.gunpla.product.repository.ProductManualRepository
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

// 제품 ↔ 메뉴얼 N:M 연결 관리 — 메뉴얼 정보는 ManualService 에서 따로 조회해 DTO 로 조합한다
@Service
class ProductManualService(
    private val productManualRepository: ProductManualRepository,
    private val manualService: ManualService,
    // 메뉴얼 뷰어 URL 앞에 붙인다 (nginx 리버스 프록시 하위 경로 지원)
    @Value("\${server.servlet.context-path:}") private val contextPath: String,
) {
    // 제품 하나의 연결 메뉴얼 (연결 순서대로)
    @Transactional(readOnly = true)
    fun getManuals(
        productId: Long,
        onlyPublished: Boolean = false,
    ): List<ProductManualDto> {
        val links = productManualRepository.findAllByProductIdOrderBySortOrderAsc(productId)
        return toManualMap(links, onlyPublished)[productId].orEmpty()
    }

    // 전체 제품의 연결 메뉴얼 — 제품 수에 비해 연결 수가 적으므로 IN 절 대신 전체를 읽는다 (SQLite 바인딩 변수 개수 제한 회피)
    @Transactional(readOnly = true)
    fun getAllManualMap(onlyPublished: Boolean = false): Map<Long, List<ProductManualDto>> =
        toManualMap(productManualRepository.findAllByOrderBySortOrderAsc(), onlyPublished)

    @Transactional(readOnly = true)
    fun getManualMap(
        productIds: Collection<Long>,
        onlyPublished: Boolean = false,
    ): Map<Long, List<ProductManualDto>> {
        if (productIds.isEmpty()) {
            return emptyMap()
        }
        return toManualMap(productManualRepository.findAllByProductIdInOrderBySortOrderAsc(productIds), onlyPublished)
    }

    // 제품의 연결 메뉴얼을 manualIds 순서대로 통째로 갈아끼운다 — 중복 id 는 한 번만 연결
    @Transactional
    fun replaceManuals(
        productId: Long,
        manualIds: List<String>,
    ) {
        val ids = manualIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val existing = manualService.getSummariesByIds(ids).map { it.id }.toSet()
        val missing = ids.firstOrNull { it !in existing }
        if (missing != null) {
            throw BadRequestException("존재하지 않는 메뉴얼입니다: $missing")
        }
        productManualRepository.deleteAllByProductIdQuery(productId)
        productManualRepository.saveAll(
            ids.mapIndexed { index, manualId -> ProductManual(productId = productId, manualId = manualId, sortOrder = index) },
        )
    }

    // 메뉴얼 삭제 시 모든 제품과의 연결을 끊는다
    @Transactional
    fun deleteByManualId(manualId: String) {
        productManualRepository.deleteAllByManualIdQuery(manualId)
    }

    private fun toManualMap(
        links: List<ProductManual>,
        onlyPublished: Boolean,
    ): Map<Long, List<ProductManualDto>> {
        if (links.isEmpty()) {
            return emptyMap()
        }
        val manualMap = manualService.getSummariesByIds(links.map { it.manualId }.distinct()).associateBy { it.id }
        return links
            .mapNotNull { link ->
                val manual = manualMap[link.manualId] ?: return@mapNotNull null
                if (onlyPublished && !manual.published) {
                    return@mapNotNull null
                }
                link.productId to
                    ProductManualDto(
                        id = manual.id,
                        grade = manual.grade.name,
                        modelNumber = manual.modelNumber,
                        productName = manual.productName,
                        published = manual.published,
                        url = "${contextPath.trimEnd('/')}/manuals/${manual.id}",
                    )
            }.groupBy({ it.first }, { it.second })
    }
}
