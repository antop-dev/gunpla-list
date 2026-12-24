package ai.antop.gunpla.manual.controller

import ai.antop.gunpla.manual.service.AdminManualService
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.RequestMapping

// 어드민 "메뉴얼 관리" 화면 — 목록과 편집 탭을 한 페이지에서 처리한다
@Controller
@RequestMapping("/admin/manuals")
class AdminManualPageController(
    private val adminManualService: AdminManualService,
) {
    // AI·ONNX 기능이 설정되어 있을 때만 관련 버튼을 보여준다
    @ModelAttribute("hasAi")
    fun hasAi(): Boolean = adminManualService.hasAi()

    @ModelAttribute("hasOnnx")
    fun hasOnnx(): Boolean = adminManualService.hasOnnx()

    @ModelAttribute("hasOnnxDetect")
    fun hasOnnxDetect(): Boolean = adminManualService.hasOnnxDetect()

    @GetMapping("", "/")
    fun list() = "admin-manuals"

    // 편집 탭 직접 진입 URL — 탭 구성은 프론트에서 처리하므로 목록과 같은 템플릿을 반환한다
    @GetMapping("/{manualId:[0-9A-Za-z]+}")
    fun edit() = "admin-manuals"
}
