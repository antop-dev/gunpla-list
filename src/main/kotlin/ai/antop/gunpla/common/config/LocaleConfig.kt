package ai.antop.gunpla.common.config

import jakarta.servlet.http.HttpServletRequest
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.web.servlet.LocaleResolver
import org.springframework.web.servlet.i18n.AcceptHeaderLocaleResolver
import java.util.Locale

// 화면 언어 결정 — 사용자 페이지만 다국어(한국어/일본어/영어)를 지원한다
// 브라우저가 보내는 Accept-Language 헤더(브라우저 언어 설정)로 정하고, 지원하지 않는 언어면 영어로 보여준다
// 어드민 화면/API 는 한국어 전용이므로 헤더와 상관없이 언제나 한국어로 정한다
@Configuration
class LocaleConfig {
    // 빈 이름이 localeResolver 여야 DispatcherServlet 이 사용한다
    @Bean
    fun localeResolver(): LocaleResolver = UserPageLocaleResolver()

    class UserPageLocaleResolver : AcceptHeaderLocaleResolver() {
        init {
            supportedLocales = SUPPORTED_LANGUAGES.map { Locale.forLanguageTag(it) }
            defaultLocale = Locale.ENGLISH
        }

        override fun resolveLocale(request: HttpServletRequest): Locale {
            val path = request.servletPath
            if (path.startsWith("/admin") || path.startsWith("/api/admin")) return Locale.KOREAN
            // ko-KR, ja-JP 처럼 국가가 붙어 와도 언어만 남긴다 (메시지 파일/제품명 선택은 언어 기준)
            return Locale.forLanguageTag(super.resolveLocale(request).language)
        }
    }

    companion object {
        // 지원 화면 언어 — 화면 문구 파일(messages*.properties)과 JS 문구(/js/i18n/{lang}.js)도 이 언어만 제공한다
        val SUPPORTED_LANGUAGES = listOf("ko", "ja", "en")
    }
}
