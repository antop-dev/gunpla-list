package ai.antop.gunpla.manual.service

import org.slf4j.LoggerFactory
import org.springframework.http.MediaType
import org.springframework.stereotype.Service
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter
import java.util.concurrent.CopyOnWriteArrayList

// 관리자 메뉴얼 화면의 SSE 연결 관리 및 이벤트 브로드캐스트 (메뉴얼 등록 결과 전달)
@Service
class ManualSseService {
    private val log = LoggerFactory.getLogger(javaClass)

    private val emitters = CopyOnWriteArrayList<SseEmitter>()

    fun connect(): SseEmitter {
        val emitter = SseEmitter(Long.MAX_VALUE)
        emitters.add(emitter)
        emitter.onCompletion { emitters.remove(emitter) }
        emitter.onTimeout { emitters.remove(emitter) }
        emitter.onError { emitters.remove(emitter) }
        // 응답 헤더는 첫 전송 때 나가므로, 브라우저가 연결(open)을 바로 알 수 있게 주석을 하나 보낸다
        emitter.send(SseEmitter.event().comment("connected"))
        return emitter
    }

    fun sendToAll(
        eventName: String,
        data: Any,
    ) {
        val dead = mutableListOf<SseEmitter>()
        emitters.forEach { emitter ->
            try {
                emitter.send(SseEmitter.event().name(eventName).data(data, MediaType.APPLICATION_JSON))
            } catch (e: Exception) {
                log.debug("SSE 전송 실패, emitter 제거. message={}", e.message)
                dead.add(emitter)
            }
        }
        emitters.removeAll(dead.toSet())
    }
}
