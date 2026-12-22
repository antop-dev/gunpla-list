package ai.antop.gunpla.common.jitter

// @Scheduled 메서드에 함께 붙이면 실행 전에 0~maxSeconds 초 사이 랜덤 지연(jitter)을 준다 — 배치가 매번 같은 시각에 몰리지 않게 할 때 사용
// @Scheduled 없이 @Jitter 만 붙이면 동작하지 않는다 (JitterAspect 참고)
// 스케줄러 스레드에서 대기하므로 지연 동안 스케줄러 스레드를 점유한다
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class Jitter(
    val maxSeconds: Long,
)
