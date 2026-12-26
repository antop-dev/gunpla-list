package ai.antop.gunpla.manual.service

import ai.antop.gunpla.common.config.AppProperties
import com.rometools.rome.feed.synd.SyndContentImpl
import com.rometools.rome.feed.synd.SyndEntryImpl
import com.rometools.rome.feed.synd.SyndFeedImpl
import com.rometools.rome.io.SyndFeedOutput
import org.springframework.stereotype.Service
import java.time.ZoneId
import java.util.Date

// 공개 메뉴얼 목록으로 RSS / Atom 피드 문자열을 만든다
@Service
class ManualFeedService(
    private val appProperties: AppProperties,
    private val manualAssemblyService: ManualAssemblyService,
) {
    // feedType: rss_2.0 / atom_1.0
    fun buildFeed(feedType: String): String {
        // app.base-url 은 context-path 까지 포함한 값
        val baseUrl = appProperties.baseUrl.trimEnd('/')
        val feed =
            SyndFeedImpl().apply {
                this.feedType = feedType
                title = FEED_TITLE
                link = "$baseUrl/manuals"
                description = FEED_DESCRIPTION
                entries =
                    manualAssemblyService.getManuals(onlyPublished = true).map { manual ->
                        val text = "[${manual.grade.label}] ${manual.modelNumber} ${manual.productName}"
                        SyndEntryImpl().apply {
                            title = text
                            link = "$baseUrl/manuals/${manual.id}"
                            publishedDate = Date.from(manual.createdAt.atZone(ZoneId.systemDefault()).toInstant())
                            description =
                                SyndContentImpl().apply {
                                    type = "text/plain"
                                    value = text
                                }
                        }
                    }
            }
        return SyndFeedOutput().outputString(feed)
    }

    companion object {
        private const val FEED_TITLE = "건담프라 데칼 메뉴얼"
        private const val FEED_DESCRIPTION = "건담프라 데칼 메뉴얼 목록"
    }
}
