package ai.antop.gunpla.common.jitter

import io.github.oshai.kotlinlogging.KotlinLogging
import org.aspectj.lang.ProceedingJoinPoint
import org.aspectj.lang.annotation.Around
import org.aspectj.lang.annotation.Aspect
import org.springframework.stereotype.Component
import java.time.Duration
import java.util.concurrent.ThreadLocalRandom

private val log = KotlinLogging.logger {}

// @Scheduled 와 @Jitter 가 함께 붙은 메서드를 0~maxSeconds 초 랜덤 지연 후 실행한다 — @Jitter 만 있으면 적용하지 않는다
@Aspect
@Component
class JitterAspect {
    @Around("@annotation(org.springframework.scheduling.annotation.Scheduled) && @annotation(jitter)")
    fun around(
        joinPoint: ProceedingJoinPoint,
        jitter: Jitter,
    ): Any? {
        val maxMillis = Duration.ofSeconds(jitter.maxSeconds).toMillis()
        val jitterMillis = ThreadLocalRandom.current().nextLong(maxMillis + 1)
        log.info { "${joinPoint.signature.toShortString()} delayed by jitter=${jitterMillis}ms" }
        Thread.sleep(jitterMillis)
        return joinPoint.proceed()
    }
}
