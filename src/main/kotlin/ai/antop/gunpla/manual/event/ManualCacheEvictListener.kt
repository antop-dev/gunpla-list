package ai.antop.gunpla.manual.event

import ai.antop.gunpla.common.cache.CacheName
import org.slf4j.LoggerFactory
import org.springframework.cache.annotation.CacheEvict
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component

// ManualChangedEvent 를 받아 메뉴얼 조회 캐시와 PDF 리소스 캐시를 비운다
// 썸네일 리소스 캐시는 키가 "manualId:page" 라 메뉴얼 단위로 지울 수 없으므로 전체를 비운다
@Component
class ManualCacheEvictListener {
    private val log = LoggerFactory.getLogger(javaClass)

    @CacheEvict(cacheNames = [CacheName.MANUAL, CacheName.MANUAL_RESOURCE], key = "#event.manualId")
    @EventListener
    fun handle(event: ManualChangedEvent) {
        log.debug("evict manual caches. manualId={}", event.manualId)
    }

    @CacheEvict(cacheNames = [CacheName.THUMBNAIL_RESOURCE], allEntries = true)
    @EventListener
    fun handleThumbnail(event: ManualChangedEvent) {
        log.debug("evict thumbnail caches. manualId={}", event.manualId)
    }
}
