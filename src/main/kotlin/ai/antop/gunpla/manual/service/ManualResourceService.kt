package ai.antop.gunpla.manual.service

import ai.antop.gunpla.common.cache.CacheName
import org.springframework.cache.annotation.Cacheable
import org.springframework.core.io.Resource
import org.springframework.stereotype.Service

// 메뉴얼 PDF·썸네일 파일 리소스를 캐시해서 제공
@Service
class ManualResourceService(
    private val manualService: ManualService,
    private val thumbnailService: ThumbnailService,
) {
    @Cacheable(cacheNames = [CacheName.MANUAL_RESOURCE], key = "#manualId")
    fun getManual(manualId: String): Resource = manualService.getPdfResource(manualId)

    @Cacheable(cacheNames = [CacheName.THUMBNAIL_RESOURCE], key = "#manualId + ':' + #pageNumber")
    fun getThumbnail(
        manualId: String,
        pageNumber: Int,
    ): Resource = thumbnailService.getThumbnailResource(manualId, pageNumber)
}
