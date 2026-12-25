package ai.antop.gunpla.manual.controller

import ai.antop.gunpla.manual.service.ManualFeedService
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

// 공개 메뉴얼 RSS 2.0 / Atom 1.0 피드
@RestController
@RequestMapping("/manuals")
class ManualFeedController(
    private val manualFeedService: ManualFeedService,
) {
    @GetMapping("/rss.xml", produces = ["application/rss+xml;charset=UTF-8"])
    fun rss(): String = manualFeedService.buildFeed("rss_2.0")

    @GetMapping("/atom.xml", produces = ["application/atom+xml;charset=UTF-8"])
    fun atom(): String = manualFeedService.buildFeed("atom_1.0")
}
