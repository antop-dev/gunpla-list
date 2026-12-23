package ai.antop.gunpla.common.service

import ai.antop.gunpla.common.config.LocaleConfig
import ai.antop.gunpla.common.exception.NotFoundException
import org.springframework.context.MessageSource
import org.springframework.core.io.ClassPathResource
import org.springframework.core.io.support.PropertiesLoaderUtils
import org.springframework.stereotype.Service
import tools.jackson.databind.ObjectMapper
import java.util.Locale

// 화면 스크립트(JS)용 문구 — messages*.properties 의 문구를 언어별 JS 파일(/js/i18n/{lang}.js)로 만들어 준다
// 문구는 서버(messages*.properties)에서만 관리하고, JS 는 window.I18N_MESSAGES 에서 키로 꺼내 쓴다 (common.js 의 t())
@Service
class I18nMessageService(
    private val messageSource: MessageSource,
    private val objectMapper: ObjectMapper,
) {
    // 기본 파일(messages.properties)에 모든 키가 있다 — 언어별 파일도 같은 키를 갖도록 관리한다
    private val keys: List<String> by lazy {
        PropertiesLoaderUtils
            .loadProperties(ClassPathResource("messages.properties"))
            .stringPropertyNames()
            .sorted()
    }

    // 지원하지 않는 언어면 404 — 언어 파일에 없는 문구는 MessageSource 가 기본 파일(영어)로 대신한다
    // 자리표시자({0} …)는 그대로 내려보내고 JS 의 t() 가 채운다 (인자 없이 조회하면 MessageFormat 을 거치지 않는다)
    fun script(lang: String): String {
        if (lang !in LocaleConfig.SUPPORTED_LANGUAGES) throw NotFoundException("Unsupported language: $lang")
        val locale = Locale.forLanguageTag(lang)
        val messages = keys.associateWith { messageSource.getMessage(it, null, it, locale) }
        return "window.I18N_MESSAGES = ${objectMapper.writeValueAsString(messages)};\n"
    }
}
