package ai.antop.gunpla.admin.controller

import ai.antop.gunpla.common.config.CaptchaProperties
import com.pig4cloud.captcha.ArithmeticCaptcha
import jakarta.servlet.http.HttpServletResponse
import jakarta.servlet.http.HttpSession
import org.springframework.http.HttpHeaders
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController
import java.io.ByteArrayOutputStream

@RestController
class CaptchaController(
    private val captchaProperties: CaptchaProperties,
) {
    // 한 자리 숫자 두 개를 더하는 문제 이미지 (예: 3+5=?) — 정답만 세션에 저장한다
    @GetMapping("/admin/captcha")
    fun captcha(
        session: HttpSession,
        resp: HttpServletResponse,
    ): ByteArray {
        val captcha =
            ArithmeticCaptcha(CAPTCHA_WIDTH, CAPTCHA_HEIGHT).apply {
                // 숫자 2개, 2 = 덧셈만 출제
                setLen(2)
                supportAlgorithmSign(2)
            }
        // 정답을 세션에 저장 — CaptchaFilter 가 로그인 요청 시 꺼내 비교
        session.setAttribute(captchaProperties.sessionKey, captcha.text())

        resp.contentType = captcha.contentType
        // 브라우저가 이전 이미지를 캐싱하면 새로고침해도 동일 문제가 표시되므로 캐시 금지
        resp.setHeader(HttpHeaders.CACHE_CONTROL, "no-cache, no-store")
        resp.setHeader(HttpHeaders.PRAGMA, "no-cache")
        val time = System.currentTimeMillis()
        resp.setDateHeader(HttpHeaders.LAST_MODIFIED, time)
        resp.setDateHeader(HttpHeaders.DATE, time)
        resp.setDateHeader(HttpHeaders.EXPIRES, time)

        return ByteArrayOutputStream().also { captcha.out(it) }.toByteArray()
    }

    companion object {
        private const val CAPTCHA_WIDTH = 130
        private const val CAPTCHA_HEIGHT = 48
    }
}
